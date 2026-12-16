package com.unlimited.client.renderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.unlimited.client.model.item.DiegeticSurfaceSpec;
import net.minecraft.client.renderer.SubmitNodeCollector;

/**
 * Custom 3D diegetic UI renderer attached to a {@link DiegeticSurfaceSpec} mounted on a
 * pseudo-3D item model (for example, live digital ammo counters, compass indicators,
 * charge rings, or target telemetry on a weapon shroud).
 */
@FunctionalInterface
public interface IDiegeticSurfaceRenderer {

    /**
     * Submits 3D geometry and/or 3D text onto the local surface plane where {@code (0, 0, 0)} is the
     * center of {@code surface}, {@code +X} is right, {@code +Y} is up, and {@code +Z} faces outward.
     *
     * @param pose        pose positioned and oriented at {@code surface}
     * @param collector   node collector for custom quads and text
     * @param surface     declarative diegetic screen specification
     * @param renderCtx   runtime item animation and state context
     * @param packedLight ambient lightmap coordinates
     */
    void renderSurface(
            PoseStack pose,
            SubmitNodeCollector collector,
            DiegeticSurfaceSpec surface,
            ModernItemRenderContext renderCtx,
            int packedLight
    );
}
