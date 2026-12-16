package com.unlimited.api.modifier;

import com.unlimited.api.entity.EntityPhysicsProfile;
import com.unlimited.api.sanitization.VanillaSanitizer;
import com.unlimited.handler.EntityStatsHandler;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.Objects;

/**
 * Execution context passed to {@link IEntityModifier} implementations, providing
 * sanitized helpers for attaching attributes, modifying values, updating physics,
 * and contributing custom scalar stats.
 */
public final class EntityModifierContext {

    private final LivingEntity entity;
    private final Identifier modifierId;
    private final boolean firstApplication;
    private final EntityStatsHandler.EntityStatSheet statSheet;

    /**
     * Creates a new modifier context.
     *
     * @param entity           target living entity
     * @param modifierId       modifier identifier
     * @param firstApplication {@code true} when first applied to this entity
     * @param statSheet        entity's stat sheet
     */
    public EntityModifierContext(
            LivingEntity entity,
            Identifier modifierId,
            boolean firstApplication,
            EntityStatsHandler.EntityStatSheet statSheet
    ) {
        this.entity = Objects.requireNonNull(entity, "entity must not be null");
        this.modifierId = Objects.requireNonNull(modifierId, "modifierId must not be null");
        this.firstApplication = firstApplication;
        this.statSheet = Objects.requireNonNull(statSheet, "statSheet must not be null");
    }

    /**
     * Returns the target living entity.
     *
     * @return entity
     */
    public LivingEntity getEntity() {
        return this.entity;
    }

    /**
     * Returns the owning modifier identifier.
     *
     * @return modifier id
     */
    public Identifier getModifierId() {
        return this.modifierId;
    }

    /**
     * Returns {@code true} if this is the first application for this entity.
     *
     * @return first-application flag
     */
    public boolean isFirstApplication() {
        return this.firstApplication;
    }

    /**
     * Returns the entity's mutable custom stat sheet.
     *
     * @return stat sheet
     */
    public EntityStatsHandler.EntityStatSheet getStatSheet() {
        return this.statSheet;
    }

    /**
     * Ensures the entity has an {@link AttributeInstance} for {@code attribute},
     * dynamically attaching one if omitted from its {@code AttributeSupplier}.
     *
     * @param attribute   attribute holder
     * @param defaultBase fallback base value
     * @return attribute instance
     */
    public AttributeInstance ensureAttribute(Holder<Attribute> attribute, double defaultBase) {
        double safe = VanillaSanitizer.finite(defaultBase, attribute.value().getDefaultValue());
        return EntityStatsHandler.ensureAttribute(this.entity, attribute, safe);
    }

    /**
     * Sets the base value of an attribute, attaching it dynamically if missing.
     *
     * @param attribute attribute holder
     * @param value     new base value
     */
    public void setAttributeBase(Holder<Attribute> attribute, double value) {
        double safe = VanillaSanitizer.finite(value, attribute.value().getDefaultValue());
        AttributeInstance instance = ensureAttribute(attribute, safe);
        if (instance != null) {
            instance.setBaseValue(safe);
        }
    }

    /**
     * Applies or replaces a scoped {@link AttributeModifier} owned by this modifier.
     *
     * @param attribute  attribute holder
     * @param keySuffix  unique suffix per attribute/operation
     * @param amount     modifier value
     * @param operation  modifier operation
     * @param persistent whether modifier persists across saves
     */
    public void applyAttributeModifier(
            Holder<Attribute> attribute,
            String keySuffix,
            double amount,
            AttributeModifier.Operation operation,
            boolean persistent
    ) {
        double safeAmount = VanillaSanitizer.finite(amount, 0.0D);
        ensureAttribute(attribute, attribute.value().getDefaultValue());
        EntityStatsHandler.applyModifier(
                this.entity,
                attribute,
                scopedId(this.modifierId, keySuffix),
                safeAmount,
                operation,
                persistent
        );
    }

    /**
     * Removes a scoped {@link AttributeModifier} previously added under {@code keySuffix}.
     *
     * @param attribute attribute holder
     * @param keySuffix unique suffix
     */
    public void removeAttributeModifier(Holder<Attribute> attribute, String keySuffix) {
        EntityStatsHandler.removeModifier(this.entity, attribute, scopedId(this.modifierId, keySuffix));
    }

    /**
     * Applies a sanitized {@link EntityPhysicsProfile} onto the target entity.
     *
     * @param profile physics profile
     */
    public void applyPhysics(EntityPhysicsProfile profile) {
        if (profile != null) {
            profile.sanitize().applyTo(this.entity);
        }
    }

    /**
     * Adds a flat contribution to a custom scalar stat.
     *
     * @param statId stat identifier
     * @param amount flat value
     */
    public void addStatFlat(Identifier statId, double amount) {
        this.statSheet.addFlat(statId, VanillaSanitizer.finite(amount, 0.0D));
    }

    /**
     * Adds a percentage contribution to a custom scalar stat.
     *
     * @param statId     stat identifier
     * @param percentage additive percentage
     */
    public void addStatPercent(Identifier statId, double percentage) {
        this.statSheet.addPercent(statId, VanillaSanitizer.finite(percentage, 0.0D));
    }

    /**
     * Multiplies a custom scalar stat.
     *
     * @param statId     stat identifier
     * @param multiplier multiplier factor
     */
    public void multiplyStat(Identifier statId, double multiplier) {
        this.statSheet.multiply(statId, VanillaSanitizer.finite(multiplier, 1.0D));
    }

    /**
     * Overrides a custom scalar stat.
     *
     * @param statId stat identifier
     * @param value  override value
     */
    public void overrideStat(Identifier statId, double value) {
        this.statSheet.setOverride(statId, VanillaSanitizer.finite(value, 0.0D));
    }

    /**
     * Builds a valid namespaced {@link Identifier} scoped under {@code baseId}.
     *
     * @param baseId base modifier identifier
     * @param suffix key suffix
     * @return valid scoped {@link Identifier}
     */
    public static Identifier scopedId(Identifier baseId, String suffix) {
        String cleanSuffix = suffix == null ? "mod" : suffix.toLowerCase().replaceAll("[^a-z0-9_./-]", "_");
        return Identifier.fromNamespaceAndPath(baseId.getNamespace(), baseId.getPath() + "/" + cleanSuffix);
    }
}
