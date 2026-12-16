package com.unlimited.api.entity;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;

/**
 * Internal capability interface mixed into {@link net.minecraft.world.entity.ai.attributes.AttributeMap}
 * allowing Unlimited to attach new attributes to entities dynamically at runtime.
 */
public interface IUnlimitedAttributeMap {

    /**
     * Returns an existing {@link AttributeInstance} or creates and attaches a new one
     * with {@code defaultBase} when the entity's {@code AttributeSupplier} omitted it.
     *
     * @param attribute   attribute holder
     * @param defaultBase base value assigned if created dynamically
     * @return attribute instance
     */
    AttributeInstance unlimited$ensureAttribute(Holder<Attribute> attribute, double defaultBase);
}
