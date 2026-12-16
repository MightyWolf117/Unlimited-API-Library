package com.unlimited.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Vector geometry and complex non-rectangular UI drawing primitives built on
 * {@link PolygonRenderState} and Minecraft 26.3's {@link GuiGraphicsExtractor}.
 * <p>
 * Supports skewed parallelograms, chamfered octagonal frames, regular polygons (hexagons,
 * octagons, diamonds), curved radial arcs/rings, and thick vector outlines without external textures.
 */
public final class UiShapes {

    private UiShapes() {
    }

    /**
     * Submits a built {@link PolygonRenderState.BatchBuilder} if non-empty.
     *
     * @param g       graphics context
     * @param builder batch builder
     */
    public static void submit(GuiGraphicsExtractor g, PolygonRenderState.BatchBuilder builder) {
        PolygonRenderState state = builder.build();
        if (state != null) {
            g.submitGuiElementRenderState(state);
        }
    }

    /**
     * Creates a new batch builder bound to {@code g}'s current matrix pose and scissor stack.
     *
     * @param g graphics context
     * @return batch builder
     */
    public static PolygonRenderState.BatchBuilder batch(GuiGraphicsExtractor g) {
        return PolygonRenderState.builder(g.pose(), g.peekScissorStack());
    }

    /**
     * Draws a slanted parallelogram (useful for angled Battle Royale / HUD meters).
     *
     * @param g          graphics context
     * @param x          top-left X (shifted by {@code skewX} relative to bottom-left)
     * @param y          top Y
     * @param width      horizontal width
     * @param height     vertical height
     * @param skewX      horizontal slant offset at top edge relative to bottom edge
     * @param leftColor  left ARGB color
     * @param rightColor right ARGB color
     */
    public static void fillParallelogram(
            GuiGraphicsExtractor g,
            float x,
            float y,
            float width,
            float height,
            float skewX,
            int leftColor,
            int rightColor
    ) {
        if (width <= 0.0F || height <= 0.0F) {
            return;
        }
        PolygonRenderState.BatchBuilder b = batch(g);
        b.addQuad(
                x + skewX, y, leftColor,
                x, y + height, leftColor,
                x + width, y + height, rightColor,
                x + width + skewX, y, rightColor
        );
        submit(g, b);
    }

    /**
     * Outlines a slanted parallelogram with uniform stroke thickness.
     *
     * @param g         graphics context
     * @param x         bottom-left X
     * @param y         top Y
     * @param width     horizontal width
     * @param height    vertical height
     * @param skewX     top-edge slant offset
     * @param thickness stroke thickness in pixels
     * @param color     ARGB color
     */
    public static void strokeParallelogram(
            GuiGraphicsExtractor g,
            float x,
            float y,
            float width,
            float height,
            float skewX,
            float thickness,
            int color
    ) {
        float[] xs = {x + skewX, x + width + skewX, x + width, x};
        float[] ys = {y, y, y + height, y + height};
        strokePolygon(g, xs, ys, thickness, color);
    }

    /**
     * Draws a filled chamfered (cut-corner octagonal) panel with top-to-bottom gradient and angled outline.
     *
     * @param g           graphics context
     * @param x           left X
     * @param y           top Y
     * @param width       width
     * @param height      height
     * @param chamfer     corner cut size in pixels
     * @param topColor    top ARGB color
     * @param bottomColor bottom ARGB color
     * @param borderColor border ARGB color (0 to omit border)
     */
    public static void fillChamferedPanel(
            GuiGraphicsExtractor g,
            float x,
            float y,
            float width,
            float height,
            float chamfer,
            int topColor,
            int bottomColor,
            int borderColor
    ) {
        if (width <= 0.0F || height <= 0.0F) {
            return;
        }
        float c = Math.max(0.0F, Math.min(chamfer, Math.min(width, height) * 0.45F));
        float[] xs = {
                x + c, x + width - c, x + width, x + width,
                x + width - c, x + c, x, x
        };
        float[] ys = {
                y, y, y + c, y + height - c,
                y + height, y + height, y + height - c, y + c
        };
        int centerColor = UiAnimator.lerpColor(topColor, bottomColor, 0.5F);

        PolygonRenderState.BatchBuilder b = batch(g);
        float cx = x + width * 0.5F;
        float cy = y + height * 0.5F;
        for (int i = 0; i < xs.length; i++) {
            int next = (i + 1) % xs.length;
            int colA = UiAnimator.lerpColor(topColor, bottomColor, (ys[i] - y) / height);
            int colB = UiAnimator.lerpColor(topColor, bottomColor, (ys[next] - y) / height);
            b.addTriangle(cx, cy, centerColor, xs[i], ys[i], colA, xs[next], ys[next], colB);
        }
        submit(g, b);

        if (borderColor != 0) {
            strokePolygon(g, xs, ys, 1.25F, borderColor);
        }
    }

    /**
     * Draws a filled regular polygon (triangle, diamond, hexagon, octagon, circle approximation).
     *
     * @param g           graphics context
     * @param cx          center X
     * @param cy          center Y
     * @param radius      outer radius
     * @param sides       number of sides ({@code >= 3})
     * @param rotationRad rotation angle in radians
     * @param centerColor center ARGB color
     * @param edgeColor   edge ARGB color
     */
    public static void fillRegularPolygon(
            GuiGraphicsExtractor g,
            float cx,
            float cy,
            float radius,
            int sides,
            float rotationRad,
            int centerColor,
            int edgeColor
    ) {
        if (sides < 3 || radius <= 0.0F) {
            return;
        }
        PolygonRenderState.BatchBuilder b = batch(g);
        double step = (Math.PI * 2.0D) / sides;
        for (int i = 0; i < sides; i++) {
            double a0 = rotationRad + i * step;
            double a1 = rotationRad + (i + 1) * step;
            float x0 = cx + (float) Math.cos(a0) * radius;
            float y0 = cy + (float) Math.sin(a0) * radius;
            float x1 = cx + (float) Math.cos(a1) * radius;
            float y1 = cy + (float) Math.sin(a1) * radius;
            b.addTriangle(cx, cy, centerColor, x0, y0, edgeColor, x1, y1, edgeColor);
        }
        submit(g, b);
    }

    /**
     * Outlines a regular polygon with uniform thickness.
     *
     * @param g           graphics context
     * @param cx          center X
     * @param cy          center Y
     * @param radius      outer radius
     * @param sides       number of sides ({@code >= 3})
     * @param rotationRad rotation angle in radians
     * @param thickness   stroke thickness in pixels
     * @param color       ARGB stroke color
     */
    public static void strokeRegularPolygon(
            GuiGraphicsExtractor g,
            float cx,
            float cy,
            float radius,
            int sides,
            float rotationRad,
            float thickness,
            int color
    ) {
        if (sides < 3 || radius <= 0.0F) {
            return;
        }
        float[] xs = new float[sides];
        float[] ys = new float[sides];
        double step = (Math.PI * 2.0D) / sides;
        for (int i = 0; i < sides; i++) {
            double a = rotationRad + i * step;
            xs[i] = cx + (float) Math.cos(a) * radius;
            ys[i] = cy + (float) Math.sin(a) * radius;
        }
        strokePolygon(g, xs, ys, thickness, color);
    }

    /**
     * Draws a smooth curved ring/arc gauge between {@code innerRadius} and {@code outerRadius}.
     *
     * @param g             graphics context
     * @param cx            center X
     * @param cy            center Y
     * @param innerRadius   inner radius in pixels
     * @param outerRadius   outer radius in pixels
     * @param startAngleDeg starting angle in degrees ({@code 0} = right, {@code -90} = top)
     * @param sweepAngleDeg angular sweep in degrees (positive = clockwise in screen coords)
     * @param segments      tessellation segment count ({@code >= 1})
     * @param startColor    ARGB color at start of arc
     * @param endColor      ARGB color at end of arc
     */
    public static void fillArcRing(
            GuiGraphicsExtractor g,
            float cx,
            float cy,
            float innerRadius,
            float outerRadius,
            float startAngleDeg,
            float sweepAngleDeg,
            int segments,
            int startColor,
            int endColor
    ) {
        if (segments < 1 || Math.abs(sweepAngleDeg) < 0.01F || outerRadius <= innerRadius) {
            return;
        }
        PolygonRenderState.BatchBuilder b = batch(g);
        for (int i = 0; i < segments; i++) {
            float t0 = (float) i / segments;
            float t1 = (float) (i + 1) / segments;
            double a0 = Math.toRadians(startAngleDeg + sweepAngleDeg * t0);
            double a1 = Math.toRadians(startAngleDeg + sweepAngleDeg * t1);

            float cos0 = (float) Math.cos(a0);
            float sin0 = (float) Math.sin(a0);
            float cos1 = (float) Math.cos(a1);
            float sin1 = (float) Math.sin(a1);

            int col0 = UiAnimator.lerpColor(startColor, endColor, t0);
            int col1 = UiAnimator.lerpColor(startColor, endColor, t1);

            b.addQuad(
                    cx + cos0 * innerRadius, cy + sin0 * innerRadius, col0,
                    cx + cos0 * outerRadius, cy + sin0 * outerRadius, col0,
                    cx + cos1 * outerRadius, cy + sin1 * outerRadius, col1,
                    cx + cos1 * innerRadius, cy + sin1 * innerRadius, col1
            );
        }
        submit(g, b);
    }

    /**
     * Outlines any closed polygon given vertex coordinate arrays.
     *
     * @param g         graphics context
     * @param xs        vertex X array
     * @param ys        vertex Y array
     * @param thickness stroke thickness in pixels
     * @param color     ARGB stroke color
     */
    public static void strokePolygon(
            GuiGraphicsExtractor g,
            float[] xs,
            float[] ys,
            float thickness,
            int color
    ) {
        int n = Math.min(xs.length, ys.length);
        if (n < 2 || thickness <= 0.0F) {
            return;
        }
        PolygonRenderState.BatchBuilder b = batch(g);
        for (int i = 0; i < n; i++) {
            int next = (i + 1) % n;
            appendLineSegment(b, xs[i], ys[i], xs[next], ys[next], thickness, color, color);
        }
        submit(g, b);
    }

    /**
     * Draws a thick colored line segment between two points.
     *
     * @param g         graphics context
     * @param x0        start X
     * @param y0        start Y
     * @param x1        end X
     * @param y1        end Y
     * @param thickness line thickness in pixels
     * @param c0        start ARGB color
     * @param c1        end ARGB color
     */
    public static void drawLine(
            GuiGraphicsExtractor g,
            float x0,
            float y0,
            float x1,
            float y1,
            float thickness,
            int c0,
            int c1
    ) {
        if (thickness <= 0.0F) {
            return;
        }
        PolygonRenderState.BatchBuilder b = batch(g);
        appendLineSegment(b, x0, y0, x1, y1, thickness, c0, c1);
        submit(g, b);
    }

    private static void appendLineSegment(
            PolygonRenderState.BatchBuilder b,
            float x0,
            float y0,
            float x1,
            float y1,
            float thickness,
            int c0,
            int c1
    ) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.001F) {
            return;
        }
        float half = thickness * 0.5F;
        float nx = (-dy / len) * half;
        float ny = (dx / len) * half;
        b.addQuad(
                x0 + nx, y0 + ny, c0,
                x0 - nx, y0 - ny, c0,
                x1 - nx, y1 - ny, c1,
                x1 + nx, y1 + ny, c1
        );
    }
}
