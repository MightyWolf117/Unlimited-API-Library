package com.unlimited.handler;

import com.unlimited.engine.AttributeBounds;
import com.unlimited.engine.EnginePolicy;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Governs minimum and maximum value bounds for vanilla and modded {@link RangedAttribute} instances.
 * <p>
 * When {@link EnginePolicy#isUnlockAttributeLimits()} is enabled, vanilla upper caps (such as
 * 1024 health, 30 armor, 20 toughness, or 2048 attack damage) are dynamically lifted unless
 * explicit bounds are registered for an attribute.
 */
public final class AttributeLimitHandler {

    private static final Map<Attribute, AttributeBounds> ATTRIBUTE_OVERRIDES =
            Collections.synchronizedMap(new IdentityHashMap<>());
    private static final Map<String, AttributeBounds> DESCRIPTION_OVERRIDES =
            new ConcurrentHashMap<>();

    private AttributeLimitHandler() {
    }

    /**
     * Sets explicit {@code [min, max]} bounds for the given attribute holder.
     *
     * @param attribute attribute holder
     * @param min       minimum allowed value
     * @param max       maximum allowed value
     */
    public static void setBounds(Holder<Attribute> attribute, double min, double max) {
        Objects.requireNonNull(attribute, "attribute must not be null");
        setBounds(attribute.value(), min, max);
    }

    /**
     * Sets explicit {@code [min, max]} bounds for the given attribute instance.
     *
     * @param attribute attribute instance
     * @param min       minimum allowed value
     * @param max       maximum allowed value
     */
    public static void setBounds(Attribute attribute, double min, double max) {
        Objects.requireNonNull(attribute, "attribute must not be null");
        ATTRIBUTE_OVERRIDES.put(attribute, AttributeBounds.of(min, max));
    }

    /**
     * Sets explicit {@code [min, max]} bounds by attribute description key
     * (for example {@code "attribute.name.max_health"}).
     *
     * @param descriptionId attribute translation/description id
     * @param min           minimum allowed value
     * @param max           maximum allowed value
     */
    public static void setBoundsByDescription(String descriptionId, double min, double max) {
        Objects.requireNonNull(descriptionId, "descriptionId must not be null");
        DESCRIPTION_OVERRIDES.put(descriptionId, AttributeBounds.of(min, max));
    }

    /**
     * Unlocks the upper cap of an attribute while preserving non-negativity.
     *
     * @param attribute attribute holder
     */
    public static void unlimit(Holder<Attribute> attribute) {
        unlimit(attribute, false);
    }

    /**
     * Unlocks bounds for an attribute, optionally allowing negative values.
     *
     * @param attribute     attribute holder
     * @param allowNegative whether negative values are allowed
     */
    public static void unlimit(Holder<Attribute> attribute, boolean allowNegative) {
        Objects.requireNonNull(attribute, "attribute must not be null");
        Attribute attr = attribute.value();
        if (allowNegative) {
            ATTRIBUTE_OVERRIDES.put(attr, AttributeBounds.unbounded());
            return;
        }
        double min = (attr instanceof RangedAttribute ranged) ? Math.min(0.0D, ranged.getMinValue()) : 0.0D;
        ATTRIBUTE_OVERRIDES.put(attr, AttributeBounds.atLeast(min));
    }

    /**
     * Removes any explicit bound override for the given attribute.
     *
     * @param attribute attribute holder
     */
    public static void resetBounds(Holder<Attribute> attribute) {
        if (attribute != null) {
            Attribute value = attribute.value();
            ATTRIBUTE_OVERRIDES.remove(value);
            DESCRIPTION_OVERRIDES.remove(value.getDescriptionId());
        }
    }

    /**
     * Clears all per-attribute bound overrides.
     */
    public static void clearOverrides() {
        ATTRIBUTE_OVERRIDES.clear();
        DESCRIPTION_OVERRIDES.clear();
    }

    /**
     * Resolves the effective bounds for a {@link RangedAttribute} given its original vanilla bounds.
     *
     * @param attribute  target ranged attribute
     * @param vanillaMin original minimum declared at construction
     * @param vanillaMax original maximum declared at construction
     * @return effective {@link AttributeBounds}
     */
    public static AttributeBounds resolveEffectiveBounds(RangedAttribute attribute, double vanillaMin, double vanillaMax) {
        AttributeBounds byInstance = ATTRIBUTE_OVERRIDES.get(attribute);
        if (byInstance != null) {
            return byInstance;
        }

        AttributeBounds byDesc = DESCRIPTION_OVERRIDES.get(attribute.getDescriptionId());
        if (byDesc != null) {
            return byDesc;
        }

        if (!EnginePolicy.isUnlockAttributeLimits()) {
            return AttributeBounds.of(vanillaMin, vanillaMax);
        }

        double effectiveMin = EnginePolicy.isAllowNegativeAttributes()
                ? Math.min(vanillaMin, EnginePolicy.getDefaultUnlockedMin())
                : vanillaMin;
        double effectiveMax = Math.max(vanillaMax, EnginePolicy.getDefaultUnlockedMax());
        return AttributeBounds.of(effectiveMin, effectiveMax);
    }

    /**
     * Sanitizes an attribute value using its effective Unlimited bounds.
     *
     * @param attribute  target ranged attribute
     * @param value      raw computed value
     * @param vanillaMin original minimum
     * @param vanillaMax original maximum
     * @return sanitized value
     */
    public static double sanitize(RangedAttribute attribute, double value, double vanillaMin, double vanillaMax) {
        return resolveEffectiveBounds(attribute, vanillaMin, vanillaMax).sanitize(value);
    }

    /**
     * Ensures the given attribute on an entity can hold at least {@code requiredMax}
     * by widening its override bounds if the current effective maximum is lower.
     *
     * @param entity      living entity
     * @param attribute   attribute holder
     * @param requiredMax required capacity
     */
    public static void ensureCapacity(LivingEntity entity, Holder<Attribute> attribute, double requiredMax) {
        if (entity == null || attribute == null) {
            return;
        }
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null || !(attribute.value() instanceof RangedAttribute ranged)) {
            return;
        }
        double currentMax = ranged.getMaxValue();
        if (requiredMax > currentMax) {
            setBounds(attribute, ranged.getMinValue(), requiredMax);
        }
    }
}
