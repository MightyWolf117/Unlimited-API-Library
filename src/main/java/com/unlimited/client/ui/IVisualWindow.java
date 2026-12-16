package com.unlimited.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Contract for custom or wrapped UI windows ("ventanas") composed of {@link IVisualPanel}s.
 */
public interface IVisualWindow {

    /**
     * Returns the unique identifier of this window.
     *
     * @return window identifier
     */
    Identifier getWindowId();

    /**
     * Returns the display title of this window.
     *
     * @return window title
     */
    Component getWindowTitle();

    /**
     * Returns the panels registered within this window.
     *
     * @return list of {@link IVisualPanel}
     */
    List<IVisualPanel> getPanels();

    /**
     * Invoked during window initialization to construct panels and widgets.
     */
    default void onWindowInit() {
    }

    /**
     * Invoked once per client tick while this window is open.
     */
    default void onWindowTick() {
    }

    /**
     * Invoked when this window is closed.
     */
    default void onWindowClose() {
    }

    /**
     * Renders all visible panels managed by this window.
     *
     * @param graphics    graphics context
     * @param font        text font
     * @param mouseX      cursor X
     * @param mouseY      cursor Y
     * @param partialTick partial tick delta
     */
    default void renderPanels(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, float partialTick) {
        for (IVisualPanel panel : getPanels()) {
            if (panel.isVisible()) {
                panel.renderPanel(graphics, font, mouseX, mouseY, partialTick);
            }
        }
    }
}
