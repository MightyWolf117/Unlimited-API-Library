package com.unlimited.client.renderer.item;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Provides runtime scalar animation drivers, accent colors, and diegetic readout text
 * for a rendered item stack.
 */
@FunctionalInterface
public interface IItemAnimationProvider {

    /**
     * Builds the current frame's {@link ModernItemRenderContext}.
     *
     * @param stack          item stack being rendered
     * @param displayContext Minecraft item display context (GUI, 1st person, 3rd person, ground, etc.)
     * @param level          active client level (may be {@code null} in isolated menus)
     * @param owner          entity or frame holding the item (may be {@code null})
     * @param timeSeconds    continuous client animation clock in seconds
     * @return immutable render context snapshot
     */
    ModernItemRenderContext buildContext(
            ItemStack stack,
            ItemDisplayContext displayContext,
            @Nullable ClientLevel level,
            @Nullable ItemOwner owner,
            float timeSeconds
    );

    /**
     * Default fallback animation provider suitable for generic tools, relics, and static shooter props.
     */
    IItemAnimationProvider DEFAULT = (stack, displayContext, level, owner, timeSeconds) -> {
        float swing = 0.0F;
        float aim = 0.0F;
        float heading = 0.0F;
        if (owner != null && owner.asLivingEntity() instanceof LivingEntity living) {
            swing = living.getSwingAnimation(1.0F);
            if (living.isUsingItem() && living.getUseItem() == stack) {
                aim = 1.0F;
            }
            heading = (living.getYRot() % 360.0F + 360.0F) % 360.0F;
        }
        int maxDmg = stack.getMaxDamage();
        float durabilityRatio = maxDmg > 0 ? Math.clamp(1.0F - (float) stack.getDamageValue() / maxDmg, 0.0F, 1.0F) : 1.0F;
        return new ModernItemRenderContext(
                stack,
                displayContext,
                level,
                owner,
                timeSeconds,
                0.0F,
                0.0F,
                0.0F,
                maxDmg > 0 ? Math.max(0, maxDmg - stack.getDamageValue()) : 1,
                Math.max(1, maxDmg),
                durabilityRatio,
                aim,
                swing,
                0xFF38BDF8,
                0xFFFACC15,
                maxDmg > 0 ? String.valueOf(Math.max(0, maxDmg - stack.getDamageValue())) : "",
                heading
        );
    };
}
