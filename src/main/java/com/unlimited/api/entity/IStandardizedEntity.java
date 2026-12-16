package com.unlimited.api.entity;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/**
 * Unified entity contract for standardized mod entities.
 * <p>
 * Entities implementing this interface declare an {@link EntityStandardizationSpec}
 * whose physics, base attributes, custom stats, and behavior rules are sanitized
 * and applied automatically when entering the world or when explicitly standardized.
 */
public interface IStandardizedEntity extends IEntityPhysicsProvider {

    /**
     * Returns the unique specification identifier for this entity.
     *
     * @return specification identifier
     */
    default Identifier getEntitySpecId() {
        return getStandardizationSpec().specId();
    }

    /**
     * Returns the standardized specification governing this entity's stats, physics, and behavior.
     *
     * @return entity standardization spec
     */
    EntityStandardizationSpec getStandardizationSpec();

    @Override
    default EntityPhysicsProfile getPhysicsProfile() {
        return getStandardizationSpec().getPhysicsProfile();
    }

    /**
     * Hook invoked after the {@link EntityStandardizationSpec} has been sanitized and applied.
     */
    default void onStandardizedInit() {
    }

    /**
     * Convenience helper applying {@link #getStandardizationSpec()} if {@code this} is a {@link LivingEntity}.
     */
    default void applyStandardization() {
        if (this instanceof LivingEntity living) {
            getStandardizationSpec().sanitize().applyTo(living);
            onStandardizedInit();
        }
    }
}
