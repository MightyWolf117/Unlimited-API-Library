package com.unlimited.api.modifier;

import com.unlimited.engine.RulePriority;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/**
 * Contract for entity modifiers capable of augmenting attributes, physics, custom stats,
 * AI, and conditional dynamic behaviors on any {@link LivingEntity}.
 */
public interface IEntityModifier {

    /**
     * Returns the unique identifier of this entity modifier.
     *
     * @return modifier identifier
     */
    Identifier getModifierId();

    /**
     * Returns execution priority (higher runs earlier).
     *
     * @return priority integer
     */
    default int getPriority() {
        return RulePriority.NORMAL;
    }

    /**
     * Returns whether this modifier currently applies to {@code entity}.
     *
     * @param entity candidate entity
     * @return {@code true} if matching and active
     */
    boolean matches(LivingEntity entity);

    /**
     * Applies this modifier's attribute, physics, stat, and AI mutations.
     *
     * @param context execution context
     */
    void apply(EntityModifierContext context);

    /**
     * Reverts non-permanent mutations when this modifier is removed or its condition turns {@code false}.
     *
     * @param entity target entity
     */
    default void remove(LivingEntity entity) {
    }

    /**
     * Returns the staggered dynamic re-evaluation interval in ticks.
     * <p>
     * {@code 0} means static (evaluated on entity join / explicit standardization);
     * values {@code > 0} trigger staggered tick checks distributed across entity IDs.
     *
     * @return tick interval ({@code 0} for static)
     */
    default int getEvaluationIntervalTicks() {
        return 0;
    }

    /**
     * Returns the maximum player proximity radius in blocks required for dynamic tick evaluation,
     * or {@code <= 0} to evaluate regardless of player distance.
     *
     * @return active radius in blocks
     */
    default double getActiveRadius() {
        return 0.0D;
    }

    /**
     * Returns whether dynamic tick evaluations should be skipped when a {@code Mob} has {@code isNoAi()}.
     *
     * @return {@code true} to skip inactive AI mobs
     */
    default boolean skipWhenNoAi() {
        return true;
    }

    /**
     * Computes a lightweight state token used for dirty-diff skipping during dynamic ticks.
     * <p>
     * If the returned token equals the previous tick's token (via {@link java.util.Objects#equals}),
     * re-application is skipped with zero overhead.
     *
     * @param entity target entity
     * @return immutable state token (defaults to active boolean)
     */
    default Object computeStateToken(LivingEntity entity) {
        return Boolean.valueOf(matches(entity));
    }
}
