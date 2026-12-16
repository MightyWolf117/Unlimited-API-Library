package com.unlimited.client.ui;

/**
 * Immutable axis-aligned UI rectangle in screen pixel coordinates.
 *
 * @param x      left X coordinate
 * @param y      top Y coordinate
 * @param width  non-negative width in pixels
 * @param height non-negative height in pixels
 */
public record UiRect(int x, int y, int width, int height) {

    /**
     * Clamps width and height to non-negative values.
     */
    public UiRect {
        width = Math.max(0, width);
        height = Math.max(0, height);
    }

    /**
     * Creates a rectangle from position and dimensions.
     *
     * @param x      left X
     * @param y      top Y
     * @param width  width in pixels
     * @param height height in pixels
     * @return {@link UiRect}
     */
    public static UiRect of(int x, int y, int width, int height) {
        return new UiRect(x, y, width, height);
    }

    /**
     * Returns right X edge ({@code x + width}).
     *
     * @return right edge
     */
    public int right() {
        return this.x + this.width;
    }

    /**
     * Returns bottom Y edge ({@code y + height}).
     *
     * @return bottom edge
     */
    public int bottom() {
        return this.y + this.height;
    }

    /**
     * Returns horizontal center coordinate.
     *
     * @return center X
     */
    public int centerX() {
        return this.x + this.width / 2;
    }

    /**
     * Returns vertical center coordinate.
     *
     * @return center Y
     */
    public int centerY() {
        return this.y + this.height / 2;
    }

    /**
     * Tests whether the given cursor coordinates lie inside this rectangle.
     *
     * @param mouseX cursor X
     * @param mouseY cursor Y
     * @return {@code true} if inside bounds
     */
    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= this.x && mouseX < right() && mouseY >= this.y && mouseY < bottom();
    }

    /**
     * Returns a new rectangle inset uniformly on all four sides.
     *
     * @param padding inset padding in pixels
     * @return inset {@link UiRect}
     */
    public UiRect inset(int padding) {
        return new UiRect(this.x + padding, this.y + padding, this.width - padding * 2, this.height - padding * 2);
    }

    /**
     * Returns a new rectangle translated by {@code (dx, dy)}.
     *
     * @param dx horizontal offset
     * @param dy vertical offset
     * @return translated {@link UiRect}
     */
    public UiRect translate(int dx, int dy) {
        return new UiRect(this.x + dx, this.y + dy, this.width, this.height);
    }
}
