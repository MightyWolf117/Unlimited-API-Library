package com.unlimited.api.entity;

import com.unlimited.api.sanitization.VanillaSanitizer;
import com.unlimited.handler.EntityStatsHandler;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Declarative, sanitized blueprint for creating and standardizing entities.
 * <p>
 * Combines base vanilla attributes, custom scalar stats, {@link EntityPhysicsProfile},
 * and an {@link IEntityBehaviorContract}, guaranteeing every value is finite and valid
 * before applying it to the Minecraft engine.
 *
 * @param specId           unique specification identifier
 * @param baseAttributes   sanitized vanilla base attributes
 * @param customStats      sanitized custom scalar stats
 * @param physicsProfile   sanitized physics specification
 * @param behaviorContract standardized behavior initializer
 * @param healToMaxOnApply whether to set entity health to max health when applied
 */
public record EntityStandardizationSpec(
        Identifier specId,
        Map<Holder<Attribute>, Double> baseAttributes,
        Map<Identifier, Double> customStats,
        EntityPhysicsProfile physicsProfile,
        IEntityBehaviorContract behaviorContract,
        boolean healToMaxOnApply
) implements ISanitizable<EntityStandardizationSpec>, IEntityPhysicsProvider {

    /**
     * Validates and sanitizes all spec components upon construction.
     */
    public EntityStandardizationSpec {
        Objects.requireNonNull(specId, "specId must not be null");
        baseAttributes = sanitizeAttributes(baseAttributes);
        customStats = sanitizeStats(customStats);
        physicsProfile = (physicsProfile != null ? physicsProfile : EntityPhysicsProfile.DEFAULT).sanitize();
        behaviorContract = behaviorContract != null ? behaviorContract : IEntityBehaviorContract.NONE;
    }

    @Override
    public EntityStandardizationSpec sanitize() {
        return new EntityStandardizationSpec(
                this.specId,
                this.baseAttributes,
                this.customStats,
                this.physicsProfile.sanitize(),
                this.behaviorContract,
                this.healToMaxOnApply
        );
    }

    @Override
    public EntityPhysicsProfile getPhysicsProfile() {
        return this.physicsProfile;
    }

    /**
     * Applies this sanitized specification (physics, attributes, custom stats, and behavior)
     * onto the target {@link LivingEntity}.
     *
     * @param entity target living entity
     */
    public void applyTo(LivingEntity entity) {
        if (entity == null) {
            return;
        }

        // 1. Apply physics profile first (scale, speed, gravity, step height, etc.)
        this.physicsProfile.applyTo(entity);

        // 2. Apply sanitized base attributes (after physics so explicit attribute overrides win)
        for (Map.Entry<Holder<Attribute>, Double> entry : this.baseAttributes.entrySet()) {
            EntityStatsHandler.setBaseValue(entity, entry.getKey(), entry.getValue());
        }

        // 3. Ensure health is finite and valid (or healed to new max)
        float maxHp = Math.max(VanillaSanitizer.MIN_POSITIVE_HEALTH, entity.getMaxHealth());
        if (this.healToMaxOnApply) {
            entity.setHealth(maxHp);
        } else {
            float current = VanillaSanitizer.finite(entity.getHealth(), maxHp);
            entity.setHealth(Math.clamp(current, 0.0F, maxHp));
        }

        // 4. Populate custom scalar stat base values
        if (!this.customStats.isEmpty()) {
            EntityStatsHandler.EntityStatSheet sheet = EntityStatsHandler.getStats(entity);
            for (Map.Entry<Identifier, Double> entry : this.customStats.entrySet()) {
                sheet.setBase(entry.getKey(), entry.getValue());
            }
        }

        // 5. Apply standardized behavior contract
        this.behaviorContract.applyBehavior(entity);
    }

    private static Map<Holder<Attribute>, Double> sanitizeAttributes(Map<Holder<Attribute>, Double> raw) {
        if (raw == null || raw.isEmpty()) {
            return Map.of();
        }
        Map<Holder<Attribute>, Double> clean = new LinkedHashMap<>();
        for (Map.Entry<Holder<Attribute>, Double> entry : raw.entrySet()) {
            Holder<Attribute> holder = entry.getKey();
            Double rawVal = entry.getValue();
            if (holder == null || rawVal == null) {
                continue;
            }
            double val = holder.equals(Attributes.MAX_HEALTH)
                    ? VanillaSanitizer.maxHealth(rawVal)
                    : VanillaSanitizer.finite(rawVal, holder.value().getDefaultValue());
            if (holder.value() instanceof RangedAttribute ranged) {
                val = ranged.sanitizeValue(val);
            }
            clean.put(holder, val);
        }
        return Collections.unmodifiableMap(clean);
    }

    private static Map<Identifier, Double> sanitizeStats(Map<Identifier, Double> raw) {
        if (raw == null || raw.isEmpty()) {
            return Map.of();
        }
        Map<Identifier, Double> clean = new LinkedHashMap<>();
        for (Map.Entry<Identifier, Double> entry : raw.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                clean.put(entry.getKey(), VanillaSanitizer.finite(entry.getValue(), 0.0D));
            }
        }
        return Collections.unmodifiableMap(clean);
    }

    /**
     * Creates a new {@link Builder} for the given spec identifier.
     *
     * @param specId unique specification identifier
     * @return new builder
     */
    public static Builder builder(Identifier specId) {
        return new Builder(specId);
    }

    /**
     * Fluent builder for {@link EntityStandardizationSpec}.
     */
    public static final class Builder {
        private final Identifier specId;
        private final Map<Holder<Attribute>, Double> baseAttributes = new LinkedHashMap<>();
        private final Map<Identifier, Double> customStats = new LinkedHashMap<>();
        private EntityPhysicsProfile physicsProfile = EntityPhysicsProfile.DEFAULT;
        private IEntityBehaviorContract behaviorContract = IEntityBehaviorContract.NONE;
        private boolean healToMaxOnApply = true;

        private Builder(Identifier specId) {
            this.specId = Objects.requireNonNull(specId, "specId must not be null");
        }

        /**
         * Sets a base vanilla attribute value.
         *
         * @param attribute attribute holder
         * @param value     base value
         * @return this builder
         */
        public Builder baseAttribute(Holder<Attribute> attribute, double value) {
            Objects.requireNonNull(attribute, "attribute must not be null");
            this.baseAttributes.put(attribute, value);
            return this;
        }

        /**
         * Sets a custom scalar stat base value.
         *
         * @param statId stat identifier
         * @param value  base value
         * @return this builder
         */
        public Builder customStat(Identifier statId, double value) {
            Objects.requireNonNull(statId, "statId must not be null");
            this.customStats.put(statId, value);
            return this;
        }

        /**
         * Sets the entity physics profile.
         *
         * @param physicsProfile physics profile
         * @return this builder
         */
        public Builder physics(EntityPhysicsProfile physicsProfile) {
            this.physicsProfile = Objects.requireNonNull(physicsProfile, "physicsProfile must not be null");
            return this;
        }

        /**
         * Sets the standardized behavior contract.
         *
         * @param behaviorContract behavior initializer
         * @return this builder
         */
        public Builder behavior(IEntityBehaviorContract behaviorContract) {
            this.behaviorContract = Objects.requireNonNull(behaviorContract, "behaviorContract must not be null");
            return this;
        }

        /**
         * Controls whether entity health is filled to max health when applied.
         *
         * @param healToMax {@code true} to heal to max health
         * @return this builder
         */
        public Builder healToMaxOnApply(boolean healToMax) {
            this.healToMaxOnApply = healToMax;
            return this;
        }

        /**
         * Builds the sanitized {@link EntityStandardizationSpec}.
         *
         * @return validated spec
         */
        public EntityStandardizationSpec build() {
            return new EntityStandardizationSpec(
                    this.specId,
                    this.baseAttributes,
                    this.customStats,
                    this.physicsProfile,
                    this.behaviorContract,
                    this.healToMaxOnApply
            );
        }
    }
}
