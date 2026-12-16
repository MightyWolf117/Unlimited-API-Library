package com.unlimited.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Base {@link Screen} implementing {@link IVisualWindow} for creating standardized
 * modular windows with framed panels and automatic lifecycle hooks.
 */
public abstract class UnlimitedScreen extends Screen implements IVisualWindow {

    private final Identifier windowId;
    private final List<IVisualPanel> panels = new ArrayList<>();

    /**
     * Creates a new {@link UnlimitedScreen}.
     *
     * @param windowId unique window identifier
     * @param title    window title component
     */
    protected UnlimitedScreen(Identifier windowId, Component title) {
        super(Objects.requireNonNull(title, "title must not be null"));
        this.windowId = Objects.requireNonNull(windowId, "windowId must not be null");
    }

    @Override
    public Identifier getWindowId() {
        return this.windowId;
    }

    @Override
    public Component getWindowTitle() {
        return this.title;
    }

    @Override
    public List<IVisualPanel> getPanels() {
        return Collections.unmodifiableList(this.panels);
    }

    /**
     * Adds a visual panel to this window.
     *
     * @param panel panel to add
     * @param <P>   panel type
     * @return the added panel
     */
    protected <P extends IVisualPanel> P addPanel(P panel) {
        Objects.requireNonNull(panel, "panel must not be null");
        this.panels.add(panel);
        return panel;
    }

    /**
     * Clears all registered panels before rebuilding layout.
     */
    protected void clearPanels() {
        this.panels.clear();
    }

    @Override
    protected void init() {
        super.init();
        this.panels.clear();
        onWindowInit();
    }

    @Override
    public void tick() {
        super.tick();
        onWindowTick();
    }

    @Override
    public void onClose() {
        onWindowClose();
        super.onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        renderPanels(graphics, this.font, mouseX, mouseY, partialTick);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }
}
