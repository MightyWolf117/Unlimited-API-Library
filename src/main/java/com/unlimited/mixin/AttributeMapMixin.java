package com.unlimited.mixin;

import com.unlimited.api.entity.IUnlimitedAttributeMap;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Map;

/**
 * Enables attaching new {@link AttributeInstance}s to any {@link AttributeMap} at runtime.
 */
@Mixin(AttributeMap.class)
public abstract class AttributeMapMixin implements IUnlimitedAttributeMap {

    @Shadow
    @Final
    private Map<Holder<Attribute>, AttributeInstance> attributes;

    /**
     * Shadowed lookup for an attribute instance on this map.
     *
     * @param attribute attribute holder
     * @return attribute instance or {@code null}
     */
    @Shadow
    public abstract AttributeInstance getInstance(Holder<Attribute> attribute);

    /**
     * Shadowed dirty-tracking callback invoked when an attribute instance changes.
     *
     * @param attributeInstance modified attribute instance
     */
    @Shadow
    protected abstract void onAttributeModified(AttributeInstance attributeInstance);

    /** Mixin class constructor (not instantiated directly). */
    protected AttributeMapMixin() {
    }

    @Override
    public AttributeInstance unlimited$ensureAttribute(Holder<Attribute> attribute, double defaultBase) {
        AttributeInstance existing = this.getInstance(attribute);
        if (existing != null) {
            return existing;
        }
        AttributeInstance created = new AttributeInstance(attribute, this::onAttributeModified);
        created.setBaseValue(defaultBase);
        this.attributes.put(attribute, created);
        this.onAttributeModified(created);
        return created;
    }
}
