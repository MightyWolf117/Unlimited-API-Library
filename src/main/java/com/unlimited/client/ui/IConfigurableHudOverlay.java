package com.unlimited.client.ui;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Extended {@link IVisualOverlay} contract for HUD components that support
 * persistent scaling, mouse drag repositioning, visibility toggling, and live
 * editor previews inside {@link HudLayoutEditorScreen}.
 */
public interface IConfigurableHudOverlay extends IVisualOverlay {

    /**
     * Returns the human-readable name displayed in the HUD layout editor.
     *
     * @return display name component
     */
    Component getDisplayName();

    /**
     * Returns the natural unscaled bounding box of this overlay at {@code (offsetX=0, offsetY=0)}
     * for the given logical screen dimensions.
     *
     * @param screenWidth  logical GUI width
     * @param screenHeight logical GUI height
     * @return unscaled default bounds
     */
    UiRect getDefaultBounds(int screenWidth, int screenHeight);

    /**
     * Returns whether this element can be dragged with the mouse in the HUD editor.
     *
     * @return {@code true} if movable
     */
    default boolean isMovable() {
        return true;
    }

    /**
     * Returns whether this element supports individual scaling.
     *
     * @return {@code true} if resizable
     */
    default boolean isResizable() {
        return true;
    }

    /**
     * Returns whether this element can be hidden/shown by the user.
     *
     * @return {@code true} if toggleable
     */
    default boolean isToggleable() {
        return true;
    }

    /**
     * Renders a live preview of this element inside {@link HudLayoutEditorScreen},
     * including when no world/player is active. Defaults to {@link #renderOverlay}.
     *
     * @param graphics     graphics context
     * @param deltaTracker frame delta tracker
     */
    default void renderPreview(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        renderOverlay(graphics, deltaTracker);
    }
}
