package com.unlimited.client.renderer.item;

import com.unlimited.client.texture.TextureAnimationEffect;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Immutable per-frame render &amp; animation snapshot for a modern 3D item stack.
 * Drives {@code Pseudo3dAnimationChannel}s, {@link com.unlimited.client.texture.ComplexTextureComposer}
 * shader passes, and 3D {@link IDiegeticSurfaceRenderer} panels simultaneously.
 *
 * @param stack               rendered item stack
 * @param displayContext      Minecraft display context
 * @param level               client level (may be {@code null})
 * @param owner               item holder/entity (may be {@code null})
 * @param timeSeconds         continuous animation clock in seconds
 * @param recoil              recoil impulse {@code [0..1]}
 * @param reload              reload progress {@code [0..1]}
 * @param heat                thermal load {@code [0..1]}
 * @param ammo                current magazine ammo count
 * @param maxAmmo             maximum magazine capacity
 * @param charge              weapon/tool charge {@code [0..1]}
 * @param aim                 aim-down-sights blend {@code [0..1]}
 * @param swing               attack swing progress {@code [0..1]}
 * @param primaryAccentArgb   primary ARGB accent color
 * @param secondaryAccentArgb secondary ARGB accent color
 * @param displayLabel        text shown on diegetic screens
 * @param headingDegrees      viewer compass yaw in degrees
 */
public record ModernItemRenderContext(
        ItemStack stack,
        ItemDisplayContext displayContext,
        @Nullable ClientLevel level,
        @Nullable ItemOwner owner,
        float timeSeconds,
        float recoil,
        float reload,
        float heat,
        int ammo,
        int maxAmmo,
        float charge,
        float aim,
        float swing,
        int primaryAccentArgb,
        int secondaryAccentArgb,
        String displayLabel,
        float headingDegrees
) {
    /**
     * Normalized remaining ammo fraction {@code [0..1]}.
     *
     * @return ammo ratio
     */
    public float ammoRatio() {
        return this.maxAmmo > 0 ? Math.clamp((float) this.ammo / this.maxAmmo, 0.0F, 1.0F) : 1.0F;
    }

    /**
     * Converts scalar channels into a texture frame context for {@code ComplexTextureComposer}.
     *
     * @return texture frame context
     */
    public TextureAnimationEffect.FrameContext toTextureFrameContext() {
        return new TextureAnimationEffect.FrameContext(
                this.timeSeconds,
                this.heat,
                this.charge,
                ammoRatio(),
                this.recoil,
                this.reload,
                this.primaryAccentArgb,
                this.secondaryAccentArgb
        );
    }

    /**
     * Cache bucket key for dynamic GPU textures so GUI vs hand or major states update crisply.
     *
     * @return variant cache key
     */
    public String textureVariantKey() {
        int heatBucket = Math.round(this.heat * 8.0F);
        int ammoBucket = Math.round(ammoRatio() * 8.0F);
        return this.displayContext.getSerializedName() + "_h" + heatBucket + "_a" + ammoBucket;
    }
}
