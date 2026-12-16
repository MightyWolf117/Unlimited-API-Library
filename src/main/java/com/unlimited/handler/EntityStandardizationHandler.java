package com.unlimited.handler;

import com.unlimited.api.entity.EntityPhysicsProfile;
import com.unlimited.api.entity.EntityStandardizationSpec;
import com.unlimited.api.entity.IStandardizedEntity;
import com.unlimited.api.sanitization.VanillaSanitizer;
import com.unlimited.engine.PrioritizedRuleRegistry;
import com.unlimited.engine.RulePriority;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Handler responsible for registering, sanitizing, and applying standardized entity
 * contracts ({@link EntityStandardizationSpec}, {@link IStandardizedEntity}, and dynamic rules).
 * <p>
 * Guarantees that stats, physics, dimensions, and behavior are validated prior to vanilla
 * world insertion so new or modified entities cannot fail due to invalid engine values.
 */
public final class EntityStandardizationHandler {

    private static final String TAG_STANDARDIZED = "unlimited_standardized";

    private static final Map<EntityType<?>, EntityStandardizationSpec> TYPE_SPECS = new ConcurrentHashMap<>();
    private static final PrioritizedRuleRegistry<StandardizationRule> STANDARDIZATION_RULES = new PrioritizedRuleRegistry<>();

    private EntityStandardizationHandler() {
    }

    /**
     * Dynamic rule invoked during entity standardization to apply conditional specs or adjustments.
     */
    @FunctionalInterface
    public interface StandardizationRule {
        /**
         * Applies conditional standardization logic to a living entity.
         *
         * @param entity     target living entity
         * @param firstSpawn {@code true} if this entity has not yet been standardized
         */
        void standardize(LivingEntity entity, boolean firstSpawn);
    }

    /**
     * Registers a default {@link EntityStandardizationSpec} for an {@link EntityType}.
     *
     * @param entityType target entity type
     * @param spec       standardization specification
     */
    public static void registerSpec(EntityType<?> entityType, EntityStandardizationSpec spec) {
        Objects.requireNonNull(entityType, "entityType must not be null");
        Objects.requireNonNull(spec, "spec must not be null");
        TYPE_SPECS.put(entityType, spec.sanitize());
    }

    /**
     * Removes any registered {@link EntityStandardizationSpec} for an {@link EntityType}.
     *
     * @param entityType target entity type
     * @return {@code true} if removed
     */
    public static boolean unregisterSpec(EntityType<?> entityType) {
        return entityType != null && TYPE_SPECS.remove(entityType) != null;
    }

    /**
     * Registers a dynamic standardization rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerRule(Identifier id, StandardizationRule rule) {
        STANDARDIZATION_RULES.register(id, rule);
    }

    /**
     * Registers a dynamic standardization rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerRule(Identifier id, int priority, StandardizationRule rule) {
        STANDARDIZATION_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a dynamic standardization rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterRule(Identifier id) {
        return STANDARDIZATION_RULES.unregister(id);
    }

    /**
     * Clears all registered entity type specs and dynamic standardization rules.
     */
    public static void clearAll() {
        TYPE_SPECS.clear();
        STANDARDIZATION_RULES.clear();
    }

    /**
     * Applies standardization contracts to a living entity safely:
     * <ol>
     *     <li>If the entity implements {@link IStandardizedEntity}, applies its spec.</li>
     *     <li>Applies any registered {@link EntityStandardizationSpec} for its {@link EntityType}.</li>
     *     <li>Runs registered {@link StandardizationRule}s in priority order.</li>
     *     <li>Validates final health and movement vector against {@code NaN}/infinity.</li>
     * </ol>
     *
     * @param entity target living entity
     */
    public static void standardize(LivingEntity entity) {
        if (entity == null) {
            return;
        }
        boolean firstSpawn = !entity.getPersistentData().getBooleanOr(TAG_STANDARDIZED, false);

        if (entity instanceof IStandardizedEntity standardized) {
            standardized.applyStandardization();
        }

        EntityStandardizationSpec typeSpec = TYPE_SPECS.get(entity.getType());
        if (typeSpec != null) {
            typeSpec.applyTo(entity);
        }

        STANDARDIZATION_RULES.forEach(rule -> rule.standardize(entity, firstSpawn));
        sanitizeRuntimeState(entity);

        if (firstSpawn) {
            entity.getPersistentData().putBoolean(TAG_STANDARDIZED, true);
        }
    }

    /**
     * Spawns and standardizes an entity at the given position with an optional customizer before world insertion.
     *
     * @param entityType target entity type
     * @param level      server level
     * @param pos        spawn block position
     * @param reason     spawn reason
     * @param customizer optional pre-spawn customizer (may be {@code null})
     * @param <T>        entity type
     * @return spawned and standardized entity, or {@code null} if creation failed
     */
    public static <T extends LivingEntity> T spawnStandardized(
            EntityType<T> entityType,
            ServerLevel level,
            BlockPos pos,
            EntitySpawnReason reason,
            Consumer<T> customizer
    ) {
        Objects.requireNonNull(entityType, "entityType must not be null");
        Objects.requireNonNull(level, "level must not be null");
        Objects.requireNonNull(pos, "pos must not be null");
        Objects.requireNonNull(reason, "reason must not be null");

        T entity = entityType.create(level, null, pos, reason, false, false);
        if (entity == null) {
            return null;
        }
        if (customizer != null) {
            customizer.accept(entity);
        }
        standardize(entity);
        level.addFreshEntity(entity);
        return entity;
    }

    /**
     * Applies a sanitized {@link EntityPhysicsProfile} directly to any living entity.
     *
     * @param entity  target living entity
     * @param profile physics profile
     */
    public static void applyPhysics(LivingEntity entity, EntityPhysicsProfile profile) {
        if (entity != null && profile != null) {
            profile.sanitize().applyTo(entity);
            sanitizeRuntimeState(entity);
        }
    }

    /**
     * Validates and repairs an entity's runtime health and velocity vectors against non-finite values.
     *
     * @param entity target living entity
     */
    public static void sanitizeRuntimeState(LivingEntity entity) {
        if (entity == null) {
            return;
        }
        float maxHp = VanillaSanitizer.finite(entity.getMaxHealth(), 20.0F);
        if (maxHp < VanillaSanitizer.MIN_POSITIVE_HEALTH) {
            maxHp = VanillaSanitizer.MIN_POSITIVE_HEALTH;
        }
        float hp = VanillaSanitizer.finite(entity.getHealth(), maxHp);
        if (hp < 0.0F || hp > maxHp) {
            entity.setHealth(Math.clamp(hp, 0.0F, maxHp));
        }

        Vec3 vel = entity.getDeltaMovement();
        if (!Double.isFinite(vel.x) || !Double.isFinite(vel.y) || !Double.isFinite(vel.z)) {
            entity.setDeltaMovement(Vec3.ZERO);
        }
    }

    static boolean hasRegistrations() {
        return !TYPE_SPECS.isEmpty() || !STANDARDIZATION_RULES.isEmpty();
    }
}
