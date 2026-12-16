package com.unlimited.handler;

import com.unlimited.Unlimited;
import com.unlimited.api.entity.IStandardizedEntity;
import com.unlimited.engine.PrioritizedRuleRegistry;
import com.unlimited.engine.RulePriority;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Objects;

/**
 * Coordinates entity lifecycle, attribute registration, equipment updates, ticks, and player transitions.
 * <p>
 * Automatically invokes {@link EntityStatsHandler#recalculate(LivingEntity)} on join,
 * equipment change, login, and respawn whenever stat rules are registered.
 */
@EventBusSubscriber(modid = Unlimited.MODID)
public final class EntityLifecycleHandler {

    private static final PrioritizedRuleRegistry<AttributeModificationRule> ATTRIBUTE_MOD_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<JoinLevelRule> JOIN_LEVEL_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<PreTickRule> PRE_TICK_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<PostTickRule> POST_TICK_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<EquipmentChangeRule> EQUIPMENT_CHANGE_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<DeathRule> DEATH_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<PlayerLoginRule> PLAYER_LOGIN_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<PlayerRespawnRule> PLAYER_RESPAWN_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<PlayerDimensionChangeRule> PLAYER_DIMENSION_RULES = new PrioritizedRuleRegistry<>();

    private EntityLifecycleHandler() {
    }

    /** Rule invoked during {@link EntityAttributeModificationEvent} on the mod bus. */
    @FunctionalInterface
    public interface AttributeModificationRule {
        /**
         * Registers or attaches attributes to entity types.
         *
         * @param event attribute modification event
         */
        void onModifyAttributes(EntityAttributeModificationEvent event);
    }

    /** Rule invoked when an entity joins a level. */
    @FunctionalInterface
    public interface JoinLevelRule {
        /**
         * Handles entity level entry.
         *
         * @param event join level event
         */
        void onJoinLevel(EntityJoinLevelEvent event);
    }

    /** Rule invoked before an entity performs its tick logic. */
    @FunctionalInterface
    public interface PreTickRule {
        /**
         * Handles pre-tick execution for an entity.
         *
         * @param event pre-tick event
         */
        void onPreTick(EntityTickEvent.Pre event);
    }

    /** Rule invoked after an entity performs its tick logic. */
    @FunctionalInterface
    public interface PostTickRule {
        /**
         * Handles post-tick execution for an entity.
         *
         * @param event post-tick event
         */
        void onPostTick(EntityTickEvent.Post event);
    }

    /** Rule invoked when a living entity's equipped item changes. */
    @FunctionalInterface
    public interface EquipmentChangeRule {
        /**
         * Handles equipment change on a living entity.
         *
         * @param event equipment change event
         */
        void onEquipmentChange(LivingEquipmentChangeEvent event);
    }

    /** Rule invoked when a living entity dies. */
    @FunctionalInterface
    public interface DeathRule {
        /**
         * Handles living entity death.
         *
         * @param event living death event
         */
        void onDeath(LivingDeathEvent event);
    }

    /** Rule invoked when a player logs in. */
    @FunctionalInterface
    public interface PlayerLoginRule {
        /**
         * Handles player login.
         *
         * @param event player login event
         */
        void onLogin(PlayerEvent.PlayerLoggedInEvent event);
    }

    /** Rule invoked when a player respawns. */
    @FunctionalInterface
    public interface PlayerRespawnRule {
        /**
         * Handles player respawn.
         *
         * @param event player respawn event
         */
        void onRespawn(PlayerEvent.PlayerRespawnEvent event);
    }

    /** Rule invoked when a player changes dimensions. */
    @FunctionalInterface
    public interface PlayerDimensionChangeRule {
        /**
         * Handles player dimension change.
         *
         * @param event dimension change event
         */
        void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event);
    }

    // =========================================================================
    // Registration API
    // =========================================================================

    /**
     * Registers an attribute modification rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerAttributeModificationRule(Identifier id, AttributeModificationRule rule) {
        ATTRIBUTE_MOD_RULES.register(id, rule);
    }

    /**
     * Registers an attribute modification rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerAttributeModificationRule(Identifier id, int priority, AttributeModificationRule rule) {
        ATTRIBUTE_MOD_RULES.register(id, priority, rule);
    }

    /**
     * Registers a join-level rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerJoinLevelRule(Identifier id, JoinLevelRule rule) {
        JOIN_LEVEL_RULES.register(id, rule);
    }

    /**
     * Registers a join-level rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerJoinLevelRule(Identifier id, int priority, JoinLevelRule rule) {
        JOIN_LEVEL_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a join-level rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterJoinLevelRule(Identifier id) {
        return JOIN_LEVEL_RULES.unregister(id);
    }

    /**
     * Registers a pre-tick rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerPreTickRule(Identifier id, PreTickRule rule) {
        PRE_TICK_RULES.register(id, rule);
    }

    /**
     * Registers a pre-tick rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerPreTickRule(Identifier id, int priority, PreTickRule rule) {
        PRE_TICK_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a pre-tick rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterPreTickRule(Identifier id) {
        return PRE_TICK_RULES.unregister(id);
    }

    /**
     * Registers a post-tick rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerPostTickRule(Identifier id, PostTickRule rule) {
        POST_TICK_RULES.register(id, rule);
    }

    /**
     * Registers a post-tick rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerPostTickRule(Identifier id, int priority, PostTickRule rule) {
        POST_TICK_RULES.register(id, priority, rule);
    }

    /**
     * Registers a post-tick rule that executes every {@code intervalTicks} ticks per entity.
     *
     * @param id            unique rule identifier
     * @param priority      execution priority
     * @param intervalTicks tick interval ({@code >= 1})
     * @param rule          post-tick callback
     */
    public static void registerPostTickRule(Identifier id, int priority, int intervalTicks, PostTickRule rule) {
        Objects.requireNonNull(rule, "rule must not be null");
        if (intervalTicks < 1) {
            throw new IllegalArgumentException("intervalTicks must be >= 1");
        }
        if (intervalTicks == 1) {
            POST_TICK_RULES.register(id, priority, rule);
            return;
        }
        POST_TICK_RULES.register(id, priority, event -> {
            Entity entity = event.getEntity();
            if (entity.tickCount % intervalTicks == 0) {
                rule.onPostTick(event);
            }
        });
    }

    /**
     * Unregisters a post-tick rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterPostTickRule(Identifier id) {
        return POST_TICK_RULES.unregister(id);
    }

    /**
     * Registers an equipment change rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerEquipmentChangeRule(Identifier id, EquipmentChangeRule rule) {
        EQUIPMENT_CHANGE_RULES.register(id, rule);
    }

    /**
     * Registers an equipment change rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerEquipmentChangeRule(Identifier id, int priority, EquipmentChangeRule rule) {
        EQUIPMENT_CHANGE_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters an equipment change rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterEquipmentChangeRule(Identifier id) {
        return EQUIPMENT_CHANGE_RULES.unregister(id);
    }

    /**
     * Registers a death rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerDeathRule(Identifier id, DeathRule rule) {
        DEATH_RULES.register(id, rule);
    }

    /**
     * Registers a death rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerDeathRule(Identifier id, int priority, DeathRule rule) {
        DEATH_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a death rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterDeathRule(Identifier id) {
        return DEATH_RULES.unregister(id);
    }

    /**
     * Registers a player login rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerPlayerLoginRule(Identifier id, PlayerLoginRule rule) {
        PLAYER_LOGIN_RULES.register(id, rule);
    }

    /**
     * Registers a player respawn rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerPlayerRespawnRule(Identifier id, PlayerRespawnRule rule) {
        PLAYER_RESPAWN_RULES.register(id, rule);
    }

    /**
     * Registers a player dimension-change rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerPlayerDimensionChangeRule(Identifier id, PlayerDimensionChangeRule rule) {
        PLAYER_DIMENSION_RULES.register(id, rule);
    }

    /**
     * Clears all registered lifecycle rules.
     */
    public static void clearAll() {
        ATTRIBUTE_MOD_RULES.clear();
        JOIN_LEVEL_RULES.clear();
        PRE_TICK_RULES.clear();
        POST_TICK_RULES.clear();
        EQUIPMENT_CHANGE_RULES.clear();
        DEATH_RULES.clear();
        PLAYER_LOGIN_RULES.clear();
        PLAYER_RESPAWN_RULES.clear();
        PLAYER_DIMENSION_RULES.clear();
    }

    // =========================================================================
    // Mod & Game Bus Listeners
    // =========================================================================

    /**
     * Mod-bus listener invoked during entity attribute setup.
     *
     * @param event attribute modification event
     */
    public static void onAttributeModification(EntityAttributeModificationEvent event) {
        ATTRIBUTE_MOD_RULES.forEach(rule -> rule.onModifyAttributes(event));
    }

    /**
     * NeoForge listener recalculating stats on entity join and dispatching {@link JoinLevelRule}s.
     *
     * @param event join level event
     */
    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity living) {
            if (living instanceof IStandardizedEntity || EntityStandardizationHandler.hasRegistrations()) {
                EntityStandardizationHandler.standardize(living);
            }
        }
        if (event.getEntity() instanceof LivingEntity living && EntityStatsHandler.hasStatRules()) {
            EntityStatsHandler.recalculate(living);
        }
        JOIN_LEVEL_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onJoinLevel(event));
    }

    /**
     * NeoForge listener dispatching {@link PreTickRule}s.
     *
     * @param event pre-tick event
     */
    @SubscribeEvent
    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        PRE_TICK_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onPreTick(event));
    }

    /**
     * NeoForge listener dispatching {@link PostTickRule}s.
     *
     * @param event post-tick event
     */
    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        POST_TICK_RULES.forEach(rule -> rule.onPostTick(event));
    }

    /**
     * NeoForge listener recalculating stats on equipment changes and dispatching {@link EquipmentChangeRule}s.
     *
     * @param event equipment change event
     */
    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (EntityStatsHandler.hasStatRules()) {
            EntityStatsHandler.recalculate(event.getEntity());
        }
        EQUIPMENT_CHANGE_RULES.forEach(rule -> rule.onEquipmentChange(event));
    }

    /**
     * NeoForge listener dispatching {@link DeathRule}s and cleaning up dead entity stat sheets.
     *
     * @param event living death event
     */
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        DEATH_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onDeath(event));
        if (!event.isCanceled()) {
            EntityStatsHandler.clearEntity(event.getEntity());
        }
    }

    /**
     * NeoForge listener recalculating stats on player login and dispatching {@link PlayerLoginRule}s.
     *
     * @param event player login event
     */
    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (EntityStatsHandler.hasStatRules()) {
            EntityStatsHandler.recalculate(event.getEntity());
        }
        PLAYER_LOGIN_RULES.forEach(rule -> rule.onLogin(event));
    }

    /**
     * NeoForge listener recalculating stats on player respawn and dispatching {@link PlayerRespawnRule}s.
     *
     * @param event player respawn event
     */
    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (EntityStatsHandler.hasStatRules()) {
            EntityStatsHandler.recalculate(event.getEntity());
        }
        PLAYER_RESPAWN_RULES.forEach(rule -> rule.onRespawn(event));
    }

    /**
     * NeoForge listener dispatching {@link PlayerDimensionChangeRule}s.
     *
     * @param event player dimension change event
     */
    @SubscribeEvent
    public static void onPlayerDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        PLAYER_DIMENSION_RULES.forEach(rule -> rule.onDimensionChange(event));
    }
}
