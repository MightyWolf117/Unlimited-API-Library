package com.unlimited.api.entity;

import net.minecraft.world.entity.LivingEntity;

/**
 * Contract for standardized entity AI and behavior initialization and runtime validation.
 */
@FunctionalInterface
public interface IEntityBehaviorContract {

    /** No-op behavior contract. */
    IEntityBehaviorContract NONE = entity -> {};

    /**
     * Applies behavior rules (such as goals, targets, tags, or state invariants) to a living entity.
     *
     * @param entity target entity
     */
    void applyBehavior(LivingEntity entity);

    /**
     * Validates or repairs runtime behavior invariants on an entity.
     *
     * @param entity target entity
     * @return {@code true} if behavior state is valid
     */
    default boolean validateBehaviorState(LivingEntity entity) {
        return entity != null && entity.isAlive();
    }
}
