package com.unlimited.client.ui;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.gui.GuiLayer;

/**
 * Contract for HUD overlays and in-world visual layers that can be registered,
 * layered above/below vanilla HUD elements, or replace vanilla layers.
 */
public interface IVisualOverlay {

    /**
     * Returns the unique identifier of this HUD overlay layer.
     *
     * @return overlay identifier
     */
    Identifier getOverlayId();

    /**
     * Returns whether this overlay should currently render.
     *
     * @return {@code true} if visible
     */
    default boolean isOverlayVisible() {
        return true;
    }

    /**
     * Renders the HUD overlay.
     *
     * @param graphics     graphics context
     * @param deltaTracker frame delta tracker
     */
    void renderOverlay(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker);

    /**
     * Adapts this overlay into a NeoForge {@link GuiLayer}.
     *
     * @return {@link GuiLayer} adapter
     */
    default GuiLayer toGuiLayer() {
        return (graphics, deltaTracker) -> {
            if (isOverlayVisible()) {
                renderOverlay(graphics, deltaTracker);
            }
        };
    }
}
