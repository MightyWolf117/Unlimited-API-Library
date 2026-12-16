package com.unlimited.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Contract for framed UI containers ("cuadros" / panels) capable of hosting child {@link IVisualComponent}s.
 */
public interface IVisualPanel extends IVisualComponent {

    /**
     * Returns the unique identifier of this panel.
     *
     * @return panel identifier
     */
    Identifier getPanelId();

    /**
     * Returns the optional panel header title, or {@code null} for a frameless header.
     *
     * @return panel title or {@code null}
     */
    Component getTitle();

    /**
     * Returns the visual theme used to draw this panel.
     *
     * @return panel {@link UiTheme}
     */
    UiTheme getTheme();

    /**
     * Returns an unmodifiable view of child components contained inside this panel.
     *
     * @return child components
     */
    List<IVisualComponent> getChildren();

    /**
     * Adds a child component to this panel.
     *
     * @param child component to add
     */
    void addChild(IVisualComponent child);

    /**
     * Renders the panel frame and all visible children.
     *
     * @param graphics    graphics context
     * @param font        text font
     * @param mouseX      cursor X
     * @param mouseY      cursor Y
     * @param partialTick partial tick delta
     */
    default void renderPanel(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, float partialTick) {
        if (!isVisible()) {
            return;
        }
        UiTheme theme = getTheme();
        Component title = getTitle();
        if (title != null) {
            theme.drawHeaderBox(graphics, font, getBounds(), title, 16);
        } else {
            theme.drawFramedBox(graphics, getBounds());
        }
        for (IVisualComponent child : getChildren()) {
            if (child.isVisible()) {
                child.render(graphics, mouseX, mouseY, partialTick);
            }
        }
    }

    @Override
    default void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        renderPanel(graphics, null, mouseX, mouseY, partialTick);
    }
}
