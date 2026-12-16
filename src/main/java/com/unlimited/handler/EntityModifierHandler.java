package com.unlimited.handler;

import com.unlimited.Unlimited;
import com.unlimited.api.modifier.EntityAiProfile;
import com.unlimited.api.modifier.EntityModifier;
import com.unlimited.api.modifier.EntityModifierContext;
import com.unlimited.api.modifier.IEntityModifier;
import com.unlimited.engine.EnginePolicy;
import com.unlimited.engine.PrioritizedRuleRegistry;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Coordinates registration, staggered dynamic evaluation, and budgeted asynchronous execution
 * of {@link IEntityModifier}s without saturating the main server thread.
 */
@EventBusSubscriber(modid = Unlimited.MODID)
public final class EntityModifierHandler {

    private static final PrioritizedRuleRegistry<IEntityModifier> MODIFIERS = new PrioritizedRuleRegistry<>();
    private static volatile List<IEntityModifier> DYNAMIC_MODIFIERS = List.of();

    private static final Map<UUID, Map<Identifier, Object>> ENTITY_STATE_TOKENS = new ConcurrentHashMap<>();
    private static final Queue<Runnable> MAIN_THREAD_APPLY_QUEUE = new ConcurrentLinkedQueue<>();

    private static final AtomicInteger WORKER_SEQ = new AtomicInteger(1);
    private static final ExecutorService ASYNC_EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "unlimited-modifier-worker-" + WORKER_SEQ.getAndIncrement());
        thread.setDaemon(true);
        thread.setPriority(Math.max(Thread.MIN_PRIORITY, Thread.NORM_PRIORITY - 1));
        return thread;
    });

    private EntityModifierHandler() {
    }

    /**
     * Registers or replaces an {@link IEntityModifier} ordered by {@link IEntityModifier#getPriority()}.
     *
     * @param modifier entity modifier implementation
     */
    public static synchronized void registerModifier(IEntityModifier modifier) {
        Objects.requireNonNull(modifier, "modifier must not be null");
        MODIFIERS.register(modifier.getModifierId(), modifier.getPriority(), modifier);
        rebuildDynamicCache();
    }

    /**
     * Unregisters an {@link IEntityModifier} by identifier.
     *
     * @param modifierId modifier identifier
     * @return {@code true} if removed
     */
    public static synchronized boolean unregisterModifier(Identifier modifierId) {
        boolean removed = MODIFIERS.unregister(modifierId);
        if (removed) {
            rebuildDynamicCache();
        }
        return removed;
    }

    /**
     * Applies all matching modifiers (both static and currently matching dynamic modifiers)
     * to {@code entity}, updating cached state tokens and sanitizing runtime state.
     *
     * @param entity target living entity
     */
    public static void applyModifiers(LivingEntity entity) {
        if (entity == null || MODIFIERS.isEmpty()) {
            return;
        }
        EntityStatsHandler.EntityStatSheet sheet = EntityStatsHandler.getStats(entity);
        Map<Identifier, Object> tokenMap = ENTITY_STATE_TOKENS.computeIfAbsent(entity.getUUID(), id -> new ConcurrentHashMap<>());

        MODIFIERS.forEach(modifier -> {
            Identifier modId = modifier.getModifierId();
            boolean active = modifier.matches(entity);
            Object previous = tokenMap.get(modId);

            if (active) {
                boolean first = (previous == null || Boolean.FALSE.equals(previous));
                EntityModifierContext ctx = new EntityModifierContext(entity, modId, first, sheet);
                modifier.apply(ctx);
                tokenMap.put(modId, modifier.computeStateToken(entity));
            } else if (previous != null && !Boolean.FALSE.equals(previous)) {
                modifier.remove(entity);
                tokenMap.remove(modId);
            }
        });

        EntityStandardizationHandler.sanitizeRuntimeState(entity);
    }

    /**
     * Submits a heavy pure-data computation to run asynchronously off the main server thread,
     * queuing {@code mainThreadApply} to execute within {@link EnginePolicy}'s per-tick budget
     * once the result completes (and only if {@code entity} is still alive and in-world).
     * <p>
     * Callers must capture all world/entity snapshot inputs before returning from {@code backgroundWork}
     * so {@code backgroundWork} never touches non-thread-safe Minecraft state.
     *
     * @param entity          target living entity
     * @param backgroundWork  thread-safe off-thread calculation
     * @param mainThreadApply main-thread application callback receiving {@code (entity, result)}
     * @param <T>             computed payload type
     * @return future representing the scheduled work
     */
    public static <T> CompletableFuture<Void> submitAsyncCalculation(
            LivingEntity entity,
            Supplier<T> backgroundWork,
            BiConsumer<LivingEntity, T> mainThreadApply
    ) {
        Objects.requireNonNull(entity, "entity must not be null");
        Objects.requireNonNull(backgroundWork, "backgroundWork must not be null");
        Objects.requireNonNull(mainThreadApply, "mainThreadApply must not be null");

        WeakReference<LivingEntity> entityRef = new WeakReference<>(entity);
        return CompletableFuture.supplyAsync(backgroundWork, ASYNC_EXECUTOR)
                .thenAccept(result -> MAIN_THREAD_APPLY_QUEUE.offer(() -> {
                    LivingEntity target = entityRef.get();
                    if (target != null && target.isAlive() && !target.isRemoved()) {
                        mainThreadApply.accept(target, result);
                        EntityStandardizationHandler.sanitizeRuntimeState(target);
                    }
                }))
                .exceptionally(ex -> {
                    Unlimited.LOGGER.error("Async entity modifier calculation failed for entity {}", entity.getUUID(), ex);
                    return null;
                });
    }

    /**
     * Returns the current number of queued async modifier updates awaiting main-thread application.
     *
     * @return pending apply count
     */
    public static int getPendingAsyncApplyCount() {
        return MAIN_THREAD_APPLY_QUEUE.size();
    }

    /**
     * Clears all registered modifiers, cached state tokens, AI tracking state, and pending async tasks.
     */
    public static synchronized void clearAll() {
        MODIFIERS.clear();
        DYNAMIC_MODIFIERS = List.of();
        ENTITY_STATE_TOKENS.clear();
        MAIN_THREAD_APPLY_QUEUE.clear();
        EntityAiProfile.clearAll();
    }

    private static void rebuildDynamicCache() {
        DYNAMIC_MODIFIERS = MODIFIERS.snapshot().stream()
                .map(PrioritizedRuleRegistry.Entry::rule)
                .filter(mod -> mod.getEvaluationIntervalTicks() > 0)
                .toList();
    }

    private static void cleanupEntity(LivingEntity entity) {
        if (entity != null) {
            UUID id = entity.getUUID();
            ENTITY_STATE_TOKENS.remove(id);
            EntityAiProfile.clearEntity(id);
        }
    }

    // =========================================================================
    // Mod & Game Bus Listeners
    // =========================================================================

    /**
     * Mod-bus listener attaching ensured attributes for explicit {@link EntityModifier} target types.
     *
     * @param event attribute modification event
     */
    @SuppressWarnings("unchecked")
    public static void onAttributeModification(EntityAttributeModificationEvent event) {
        MODIFIERS.forEach(modifier -> {
            if (modifier instanceof EntityModifier em) {
                Set<EntityType<?>> targets = em.getTargetTypes();
                Map<Holder<Attribute>, Double> ensured = em.getEnsuredAttributes();
                if (targets.isEmpty() || ensured.isEmpty()) {
                    return;
                }
                for (EntityType<?> rawType : targets) {
                    if (event.getTypes().contains(rawType)) {
                        EntityType<? extends LivingEntity> livingType = (EntityType<? extends LivingEntity>) rawType;
                        for (Map.Entry<Holder<Attribute>, Double> entry : ensured.entrySet()) {
                            if (!event.has(livingType, entry.getKey())) {
                                event.add(livingType, entry.getKey(), entry.getValue());
                            }
                        }
                    }
                }
            }
        });
    }

    /**
     * Applies matching modifiers when a living entity joins a server level.
     *
     * @param event join level event
     */
    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof LivingEntity living)) {
            return;
        }
        applyModifiers(living);
    }

    /**
     * Evaluates dynamic entity modifiers using staggered intervals, proximity checks,
     * and dirty-diff token comparison so unchanged entities consume near-zero CPU.
     *
     * @param event entity post-tick event
     */
    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        List<IEntityModifier> dynamicList = DYNAMIC_MODIFIERS;
        if (dynamicList.isEmpty()) {
            return;
        }
        if (!(event.getEntity() instanceof LivingEntity living) || living.level().isClientSide() || !living.isAlive()) {
            return;
        }
        if (!(living.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        int entityPhase = living.tickCount + living.getId();
        boolean isNoAiMob = living instanceof Mob mob && mob.isNoAi();
        Map<Identifier, Object> tokenMap = ENTITY_STATE_TOKENS.computeIfAbsent(living.getUUID(), id -> new ConcurrentHashMap<>());
        EntityStatsHandler.EntityStatSheet sheet = null;
        boolean modifiedAny = false;

        for (IEntityModifier modifier : dynamicList) {
            int interval = modifier.getEvaluationIntervalTicks();
            if (interval > 1 && Math.floorMod(entityPhase, interval) != 0) {
                continue;
            }
            if (isNoAiMob && modifier.skipWhenNoAi()) {
                continue;
            }
            double radius = modifier.getActiveRadius();
            if (radius > 0.0D && serverLevel.getNearestPlayer(living, radius) == null) {
                continue;
            }

            Identifier modId = modifier.getModifierId();
            Object previousToken = tokenMap.get(modId);
            Object nextToken = modifier.computeStateToken(living);

            if (Objects.equals(previousToken, nextToken)) {
                continue;
            }

            boolean wasActive = previousToken != null && !Boolean.FALSE.equals(previousToken);
            boolean isActive = nextToken != null && !Boolean.FALSE.equals(nextToken);

            if (isActive) {
                if (sheet == null) {
                    sheet = EntityStatsHandler.getStats(living);
                }
                modifier.apply(new EntityModifierContext(living, modId, !wasActive, sheet));
                tokenMap.put(modId, nextToken);
                modifiedAny = true;
            } else if (wasActive) {
                modifier.remove(living);
                tokenMap.remove(modId);
                modifiedAny = true;
            }
        }

        if (modifiedAny) {
            EntityStandardizationHandler.sanitizeRuntimeState(living);
        }
    }

    /**
     * Drains queued asynchronous entity modifier updates within the per-tick CPU budget.
     *
     * @param event server post-tick event
     */
    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (MAIN_THREAD_APPLY_QUEUE.isEmpty()) {
            return;
        }
        int maxApplies = EnginePolicy.getMaxModifierAppliesPerTick();
        long maxNanos = EnginePolicy.getMaxModifierApplyNanosPerTick();
        long start = System.nanoTime();
        int applied = 0;

        while (applied < maxApplies) {
            if (applied > 0 && (!event.hasTime() || (System.nanoTime() - start) >= maxNanos)) {
                break;
            }
            Runnable task = MAIN_THREAD_APPLY_QUEUE.poll();
            if (task == null) {
                break;
            }
            task.run();
            applied++;
        }
    }

    /**
     * Releases modifier tracking data when a living entity dies.
     *
     * @param event living death event
     */
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!event.isCanceled()) {
            cleanupEntity(event.getEntity());
        }
    }

    /**
     * Releases transient modifier tracking data when an entity leaves a level or unloads.
     *
     * @param event entity leave level event
     */
    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof LivingEntity living) {
            cleanupEntity(living);
            EntityStatsHandler.clearEntity(living);
        }
    }
}
