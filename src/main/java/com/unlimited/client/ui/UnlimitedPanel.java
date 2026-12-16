package com.unlimited.client.ui;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Default reusable implementation of {@link IVisualPanel}.
 */
public class UnlimitedPanel implements IVisualPanel {

    private final Identifier panelId;
    private UiRect bounds;
    private Component title;
    private UiTheme theme;
    private boolean visible = true;
    private final List<IVisualComponent> children = new ArrayList<>();

    /**
     * Creates a panel with explicit bounds, optional title, and theme.
     *
     * @param panelId unique panel identifier
     * @param bounds  panel screen bounds
     * @param title   optional title (may be {@code null})
     * @param theme   visual theme
     */
    public UnlimitedPanel(Identifier panelId, UiRect bounds, Component title, UiTheme theme) {
        this.panelId = Objects.requireNonNull(panelId, "panelId must not be null");
        this.bounds = Objects.requireNonNull(bounds, "bounds must not be null");
        this.title = title;
        this.theme = Objects.requireNonNull(theme, "theme must not be null");
    }

    @Override
    public Identifier getPanelId() {
        return this.panelId;
    }

    @Override
    public UiRect getBounds() {
        return this.bounds;
    }

    /**
     * Updates panel screen bounds.
     *
     * @param bounds new bounds
     */
    public void setBounds(UiRect bounds) {
        this.bounds = Objects.requireNonNull(bounds, "bounds must not be null");
    }

    @Override
    public Component getTitle() {
        return this.title;
    }

    /**
     * Updates panel header title.
     *
     * @param title new title or {@code null}
     */
    public void setTitle(Component title) {
        this.title = title;
    }

    @Override
    public UiTheme getTheme() {
        return this.theme;
    }

    /**
     * Updates panel theme.
     *
     * @param theme new theme
     */
    public void setTheme(UiTheme theme) {
        this.theme = Objects.requireNonNull(theme, "theme must not be null");
    }

    @Override
    public boolean isVisible() {
        return this.visible;
    }

    @Override
    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    @Override
    public List<IVisualComponent> getChildren() {
        return Collections.unmodifiableList(this.children);
    }

    @Override
    public void addChild(IVisualComponent child) {
        Objects.requireNonNull(child, "child must not be null");
        this.children.add(child);
    }

    /**
     * Removes all child components from this panel.
     */
    public void clearChildren() {
        this.children.clear();
    }
}
