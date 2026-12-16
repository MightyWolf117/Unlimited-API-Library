package com.unlimited.api.entity;

import com.unlimited.api.sanitization.VanillaSanitizer;
import com.unlimited.handler.EntityStatsHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Standardized, sanitized physical specification for an entity.
 * <p>
 * All numeric fields are clamped and validated on construction and via {@link #sanitize()}
 * so translating physics to Minecraft attributes cannot introduce {@code NaN}, negative sizes,
 * or unstable collision behavior.
 *
 * @param scale               visual and hitbox scale multiplier ({@code >= 0.0625})
 * @param stepHeight          max step-up block height ({@code >= 0})
 * @param gravity             gravity acceleration ({@code [-1.0, 1.0]})
 * @param airDrag             air drag modifier ({@code >= 0})
 * @param movementSpeed       base ground movement speed ({@code >= 0})
 * @param flyingSpeed         base flying speed ({@code >= 0})
 * @param jumpStrength        base jump impulse ({@code >= 0})
 * @param knockbackResistance knockback resistance ({@code [-2.0, 1.0]})
 * @param safeFallDistance    safe fall distance in blocks
 * @param bounciness          restitution coefficient ({@code [0.0, 1.0]})
 */
public record EntityPhysicsProfile(
        double scale,
        double stepHeight,
        double gravity,
        double airDrag,
        double movementSpeed,
        double flyingSpeed,
        double jumpStrength,
        double knockbackResistance,
        double safeFallDistance,
        double bounciness
) implements ISanitizable<EntityPhysicsProfile> {

    /** Default vanilla-aligned humanoid physics profile. */
    public static final EntityPhysicsProfile DEFAULT = builder().build();

    /**
     * Enforces sanitized bounds immediately on record construction.
     */
    public EntityPhysicsProfile {
        scale = VanillaSanitizer.scale(scale);
        stepHeight = VanillaSanitizer.clampFinite(stepHeight, 0.0D, 32.0D, 0.6D);
        gravity = VanillaSanitizer.clampFinite(gravity, -1.0D, 1.0D, 0.08D);
        airDrag = VanillaSanitizer.clampFinite(airDrag, 0.0D, 2048.0D, 1.0D);
        movementSpeed = VanillaSanitizer.speed(movementSpeed, 0.25D);
        flyingSpeed = VanillaSanitizer.speed(flyingSpeed, 0.4D);
        jumpStrength = VanillaSanitizer.clampFinite(jumpStrength, 0.0D, 32.0D, 0.42D);
        knockbackResistance = VanillaSanitizer.clampFinite(knockbackResistance, -2.0D, 1.0D, 0.0D);
        safeFallDistance = VanillaSanitizer.clampFinite(safeFallDistance, -1024.0D, 1024.0D, 3.0D);
        bounciness = VanillaSanitizer.clampFinite(bounciness, 0.0D, 1.0D, 0.0D);
    }

    @Override
    public EntityPhysicsProfile sanitize() {
        return new EntityPhysicsProfile(
                this.scale,
                this.stepHeight,
                this.gravity,
                this.airDrag,
                this.movementSpeed,
                this.flyingSpeed,
                this.jumpStrength,
                this.knockbackResistance,
                this.safeFallDistance,
                this.bounciness
        );
    }

    /**
     * Applies this sanitized physics profile onto a {@link LivingEntity}'s base attributes
     * and safely refreshes its bounding dimensions.
     *
     * @param entity target living entity
     */
    public void applyTo(LivingEntity entity) {
        if (entity == null) {
            return;
        }
        EntityPhysicsProfile safe = this.sanitize();
        EntityStatsHandler.setBaseValue(entity, Attributes.SCALE, safe.scale);
        EntityStatsHandler.setBaseValue(entity, Attributes.STEP_HEIGHT, safe.stepHeight);
        EntityStatsHandler.setBaseValue(entity, Attributes.GRAVITY, safe.gravity);
        EntityStatsHandler.setBaseValue(entity, Attributes.AIR_DRAG_MODIFIER, safe.airDrag);
        EntityStatsHandler.setBaseValue(entity, Attributes.MOVEMENT_SPEED, safe.movementSpeed);
        EntityStatsHandler.setBaseValue(entity, Attributes.FLYING_SPEED, safe.flyingSpeed);
        EntityStatsHandler.setBaseValue(entity, Attributes.JUMP_STRENGTH, safe.jumpStrength);
        EntityStatsHandler.setBaseValue(entity, Attributes.KNOCKBACK_RESISTANCE, safe.knockbackResistance);
        EntityStatsHandler.setBaseValue(entity, Attributes.SAFE_FALL_DISTANCE, safe.safeFallDistance);
        EntityStatsHandler.setBaseValue(entity, Attributes.BOUNCINESS, safe.bounciness);
        entity.refreshDimensions();
    }

    /**
     * Creates a new {@link Builder} initialized with vanilla-safe defaults.
     *
     * @return new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Fluent builder for {@link EntityPhysicsProfile}.
     */
    public static final class Builder {
        private double scale = 1.0D;
        private double stepHeight = 0.6D;
        private double gravity = 0.08D;
        private double airDrag = 1.0D;
        private double movementSpeed = 0.25D;
        private double flyingSpeed = 0.4D;
        private double jumpStrength = 0.42D;
        private double knockbackResistance = 0.0D;
        private double safeFallDistance = 3.0D;
        private double bounciness = 0.0D;

        private Builder() {
        }

        /**
         * Sets entity scale multiplier.
         *
         * @param scale scale factor
         * @return this builder
         */
        public Builder scale(double scale) {
            this.scale = scale;
            return this;
        }

        /**
         * Sets max step-up height.
         *
         * @param stepHeight step height in blocks
         * @return this builder
         */
        public Builder stepHeight(double stepHeight) {
            this.stepHeight = stepHeight;
            return this;
        }

        /**
         * Sets gravity acceleration.
         *
         * @param gravity gravity value
         * @return this builder
         */
        public Builder gravity(double gravity) {
            this.gravity = gravity;
            return this;
        }

        /**
         * Sets air drag modifier.
         *
         * @param airDrag air drag factor
         * @return this builder
         */
        public Builder airDrag(double airDrag) {
            this.airDrag = airDrag;
            return this;
        }

        /**
         * Sets ground movement speed.
         *
         * @param movementSpeed base speed
         * @return this builder
         */
        public Builder movementSpeed(double movementSpeed) {
            this.movementSpeed = movementSpeed;
            return this;
        }

        /**
         * Sets flying speed.
         *
         * @param flyingSpeed flying speed
         * @return this builder
         */
        public Builder flyingSpeed(double flyingSpeed) {
            this.flyingSpeed = flyingSpeed;
            return this;
        }

        /**
         * Sets jump strength.
         *
         * @param jumpStrength jump impulse
         * @return this builder
         */
        public Builder jumpStrength(double jumpStrength) {
            this.jumpStrength = jumpStrength;
            return this;
        }

        /**
         * Sets knockback resistance.
         *
         * @param knockbackResistance resistance ratio
         * @return this builder
         */
        public Builder knockbackResistance(double knockbackResistance) {
            this.knockbackResistance = knockbackResistance;
            return this;
        }

        /**
         * Sets safe fall distance.
         *
         * @param safeFallDistance distance in blocks
         * @return this builder
         */
        public Builder safeFallDistance(double safeFallDistance) {
            this.safeFallDistance = safeFallDistance;
            return this;
        }

        /**
         * Sets restitution bounciness.
         *
         * @param bounciness bounciness factor
         * @return this builder
         */
        public Builder bounciness(double bounciness) {
            this.bounciness = bounciness;
            return this;
        }

        /**
         * Builds a sanitized {@link EntityPhysicsProfile}.
         *
         * @return sanitized profile
         */
        public EntityPhysicsProfile build() {
            return new EntityPhysicsProfile(
                    this.scale,
                    this.stepHeight,
                    this.gravity,
                    this.airDrag,
                    this.movementSpeed,
                    this.flyingSpeed,
                    this.jumpStrength,
                    this.knockbackResistance,
                    this.safeFallDistance,
                    this.bounciness
            );
        }
    }
}
