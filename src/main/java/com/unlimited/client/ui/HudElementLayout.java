package com.unlimited.client.ui;

import com.unlimited.api.sanitization.VanillaSanitizer;

/**
 * Persistent layout configuration for a single configurable HUD overlay element.
 */
public final class HudElementLayout {

    /** Minimum allowed scale multiplier ({@code 50%}). */
    public static final float MIN_SCALE = 0.50F;

    /** Maximum allowed scale multiplier ({@code 175%}). */
    public static final float MAX_SCALE = 1.75F;

    private double offsetX;
    private double offsetY;
    private float scale;
    private boolean visible;

    /**
     * Creates a default layout with zero offset, {@code 1.0x} scale, and visible state.
     */
    public HudElementLayout() {
        this(0.0D, 0.0D, 1.0F, true);
    }

    /**
     * Creates a layout with explicit sanitized values.
     *
     * @param offsetX horizontal offset from default position
     * @param offsetY vertical offset from default position
     * @param scale   per-element scale multiplier
     * @param visible visibility toggle
     */
    public HudElementLayout(double offsetX, double offsetY, float scale, boolean visible) {
        this.offsetX = VanillaSanitizer.finite(offsetX, 0.0D);
        this.offsetY = VanillaSanitizer.finite(offsetY, 0.0D);
        this.scale = clampScale(scale);
        this.visible = visible;
    }

    /**
     * Clamps a HUD scale value into {@code [MIN_SCALE, MAX_SCALE]}.
     *
     * @param rawScale candidate scale
     * @return clamped scale
     */
    public static float clampScale(float rawScale) {
        return VanillaSanitizer.clampFinite(rawScale, MIN_SCALE, MAX_SCALE, 1.0F);
    }

    /**
     * Returns horizontal pixel offset from the element's default anchor.
     *
     * @return horizontal offset
     */
    public double getOffsetX() {
        return this.offsetX;
    }

    /**
     * Sets horizontal pixel offset.
     *
     * @param offsetX horizontal offset
     */
    public void setOffsetX(double offsetX) {
        this.offsetX = VanillaSanitizer.finite(offsetX, 0.0D);
    }

    /**
     * Returns vertical pixel offset from the element's default anchor.
     *
     * @return vertical offset
     */
    public double getOffsetY() {
        return this.offsetY;
    }

    /**
     * Sets vertical pixel offset.
     *
     * @param offsetY vertical offset
     */
    public void setOffsetY(double offsetY) {
        this.offsetY = VanillaSanitizer.finite(offsetY, 0.0D);
    }

    /**
     * Returns this element's individual scale multiplier.
     *
     * @return scale multiplier
     */
    public float getScale() {
        return this.scale;
    }

    /**
     * Sets this element's individual scale multiplier (clamped to {@code [MIN_SCALE, MAX_SCALE]}).
     *
     * @param scale scale multiplier
     */
    public void setScale(float scale) {
        this.scale = clampScale(scale);
    }

    /**
     * Returns whether this HUD element is enabled.
     *
     * @return {@code true} if visible
     */
    public boolean isVisible() {
        return this.visible;
    }

    /**
     * Sets visibility state.
     *
     * @param visible {@code true} to show
     */
    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    /**
     * Resets offset, scale, and visibility back to defaults.
     */
    public void reset() {
        this.offsetX = 0.0D;
        this.offsetY = 0.0D;
        this.scale = 1.0F;
        this.visible = true;
    }
}
