package com.unlimited.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Contract for any modular visual UI component (widgets, meters, badges, text blocks, panels).
 */
public interface IVisualComponent {

    /**
     * Returns the current screen-space bounds of this component.
     *
     * @return component bounds
     */
    UiRect getBounds();

    /**
     * Returns whether this component should be rendered.
     *
     * @return {@code true} if visible
     */
    boolean isVisible();

    /**
     * Updates visibility state.
     *
     * @param visible {@code true} to show
     */
    void setVisible(boolean visible);

    /**
     * Renders this component using Minecraft 26.3's {@link GuiGraphicsExtractor}.
     *
     * @param graphics    graphics context
     * @param mouseX      cursor X position
     * @param mouseY      cursor Y position
     * @param partialTick partial tick delta
     */
    void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick);
}
