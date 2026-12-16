package com.unlimited.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Base {@link AbstractContainerScreen} implementing {@link IVisualWindow} for inventory/container
 * windows with customizable {@link UiTheme}s and {@link IVisualPanel}s.
 *
 * @param <T> container menu type
 */
public abstract class UnlimitedContainerScreen<T extends AbstractContainerMenu>
        extends AbstractContainerScreen<T>
        implements IVisualWindow {

    private final Identifier windowId;
    private final List<IVisualPanel> panels = new ArrayList<>();
    private UiTheme windowTheme = UiTheme.VANILLA_DARK;

    /**
     * Creates a container screen with default vanilla dimensions ({@code 176x166}).
     *
     * @param windowId        unique window identifier
     * @param menu            container menu
     * @param playerInventory player inventory
     * @param title           window title
     */
    protected UnlimitedContainerScreen(Identifier windowId, T menu, Inventory playerInventory, Component title) {
        this(windowId, menu, playerInventory, title, DEFAULT_IMAGE_WIDTH, DEFAULT_IMAGE_HEIGHT);
    }

    /**
     * Creates a container screen with explicit width and height.
     *
     * @param windowId        unique window identifier
     * @param menu            container menu
     * @param playerInventory player inventory
     * @param title           window title
     * @param imageWidth      container width in pixels
     * @param imageHeight     container height in pixels
     */
    protected UnlimitedContainerScreen(
            Identifier windowId,
            T menu,
            Inventory playerInventory,
            Component title,
            int imageWidth,
            int imageHeight
    ) {
        super(menu, playerInventory, Objects.requireNonNull(title, "title must not be null"), imageWidth, imageHeight);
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
     * Returns the base frame theme drawn behind the container slots.
     *
     * @return current {@link UiTheme}
     */
    public UiTheme getWindowTheme() {
        return this.windowTheme;
    }

    /**
     * Sets the base frame theme drawn behind the container slots.
     *
     * @param windowTheme new {@link UiTheme}
     */
    protected void setWindowTheme(UiTheme windowTheme) {
        this.windowTheme = Objects.requireNonNull(windowTheme, "windowTheme must not be null");
    }

    /**
     * Adds a visual panel to this container window.
     *
     * @param panel panel to add
     * @param <P>   panel type
     * @return added panel
     */
    protected <P extends IVisualPanel> P addPanel(P panel) {
        Objects.requireNonNull(panel, "panel must not be null");
        this.panels.add(panel);
        return panel;
    }

    /**
     * Clears all registered panels.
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
    protected void containerTick() {
        super.containerTick();
        onWindowTick();
    }

    @Override
    public void onClose() {
        onWindowClose();
        super.onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.windowTheme.drawFramedBox(graphics, UiRect.of(this.leftPos, this.topPos, this.imageWidth, this.imageHeight));
        renderPanels(graphics, this.font, mouseX, mouseY, partialTick);
    }
}
