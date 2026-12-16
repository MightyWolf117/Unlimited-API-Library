package com.unlimited.api.entity;

/**
 * Contract for entities or definitions that supply a sanitized {@link EntityPhysicsProfile}.
 */
@FunctionalInterface
public interface IEntityPhysicsProvider {

    /**
     * Returns the physics specification governing this entity or definition.
     *
     * @return physics profile
     */
    EntityPhysicsProfile getPhysicsProfile();
}
