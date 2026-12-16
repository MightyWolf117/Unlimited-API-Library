package com.unlimited.client.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom {@link GuiElementRenderState} capable of submitting arbitrary 2D colored quads
 * and triangles (via degenerate quads) into Minecraft 26.3's GUI render pipeline.
 * <p>
 * Automatically normalizes vertex winding for Y-down GUI coordinates so polygons remain
 * front-facing regardless of vertex input order.
 */
public final class PolygonRenderState implements GuiElementRenderState {

    /**
     * Single 2D colored vertex in pose-local coordinates.
     *
     * @param x     X coordinate
     * @param y     Y coordinate
     * @param color ARGB color
     */
    public record Vertex(float x, float y, int color) {
    }

    private final RenderPipeline pipeline;
    private final TextureSetup textureSetup;
    private final Matrix3x2fc pose;
    private final List<Vertex> quadVertices;
    private final @Nullable ScreenRectangle scissorArea;
    private final @Nullable ScreenRectangle bounds;

    private PolygonRenderState(
            RenderPipeline pipeline,
            TextureSetup textureSetup,
            Matrix3x2fc pose,
            List<Vertex> quadVertices,
            @Nullable ScreenRectangle scissorArea,
            @Nullable ScreenRectangle bounds
    ) {
        this.pipeline = pipeline;
        this.textureSetup = textureSetup;
        this.pose = pose;
        this.quadVertices = quadVertices;
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    /**
     * Begins building a batched {@link PolygonRenderState} using {@link RenderPipelines#GUI}.
     *
     * @param pose        current GUI matrix pose
     * @param scissorArea active scissor rectangle or {@code null}
     * @return new batch builder
     */
    public static BatchBuilder builder(Matrix3x2fc pose, @Nullable ScreenRectangle scissorArea) {
        return new BatchBuilder(new Matrix3x2f(pose), scissorArea);
    }

    @Override
    public void buildVertices(VertexConsumer vertexConsumer) {
        for (Vertex v : this.quadVertices) {
            vertexConsumer.addVertexWith2DPose(this.pose, v.x(), v.y()).setColor(v.color());
        }
    }

    @Override
    public RenderPipeline pipeline() {
        return this.pipeline;
    }

    @Override
    public TextureSetup textureSetup() {
        return this.textureSetup;
    }

    @Override
    public @Nullable ScreenRectangle scissorArea() {
        return this.scissorArea;
    }

    @Override
    public @Nullable ScreenRectangle bounds() {
        return this.bounds;
    }

    /**
     * Builder accumulating quads and triangles into a single GPU submission.
     */
    public static final class BatchBuilder {
        private final Matrix3x2fc pose;
        private final @Nullable ScreenRectangle scissorArea;
        private final List<Vertex> vertices = new ArrayList<>();
        private float minX = Float.POSITIVE_INFINITY;
        private float minY = Float.POSITIVE_INFINITY;
        private float maxX = Float.NEGATIVE_INFINITY;
        private float maxY = Float.NEGATIVE_INFINITY;

        private BatchBuilder(Matrix3x2fc pose, @Nullable ScreenRectangle scissorArea) {
            this.pose = pose;
            this.scissorArea = scissorArea;
        }

        /**
         * Adds a filled quad, ensuring counter-clockwise Y-down winding.
         *
         * @param x0 vertex 0 X
         * @param y0 vertex 0 Y
         * @param c0 vertex 0 ARGB
         * @param x1 vertex 1 X
         * @param y1 vertex 1 Y
         * @param c1 vertex 1 ARGB
         * @param x2 vertex 2 X
         * @param y2 vertex 2 Y
         * @param c2 vertex 2 ARGB
         * @param x3 vertex 3 X
         * @param y3 vertex 3 Y
         * @param c3 vertex 3 ARGB
         * @return this builder
         */
        public BatchBuilder addQuad(
                float x0, float y0, int c0,
                float x1, float y1, int c1,
                float x2, float y2, int c2,
                float x3, float y3, int c3
        ) {
            // In Y-down GUI coordinates, vanilla ColoredRectangleRenderState winds (p1-p0)x(p2-p0) <= 0.
            float cross = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0);
            if (cross > 0.0F) {
                pushVertex(x0, y0, c0);
                pushVertex(x3, y3, c3);
                pushVertex(x2, y2, c2);
                pushVertex(x1, y1, c1);
            } else {
                pushVertex(x0, y0, c0);
                pushVertex(x1, y1, c1);
                pushVertex(x2, y2, c2);
                pushVertex(x3, y3, c3);
            }
            return this;
        }

        /**
         * Adds a filled triangle encoded as a degenerate quad for {@code PrimitiveTopology.QUADS}.
         *
         * @param x0 vertex 0 X
         * @param y0 vertex 0 Y
         * @param c0 vertex 0 ARGB
         * @param x1 vertex 1 X
         * @param y1 vertex 1 Y
         * @param c1 vertex 1 ARGB
         * @param x2 vertex 2 X
         * @param y2 vertex 2 Y
         * @param c2 vertex 2 ARGB
         * @return this builder
         */
        public BatchBuilder addTriangle(
                float x0, float y0, int c0,
                float x1, float y1, int c1,
                float x2, float y2, int c2
        ) {
            float cross = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0);
            if (cross > 0.0F) {
                pushVertex(x0, y0, c0);
                pushVertex(x2, y2, c2);
                pushVertex(x1, y1, c1);
                pushVertex(x1, y1, c1);
            } else {
                pushVertex(x0, y0, c0);
                pushVertex(x1, y1, c1);
                pushVertex(x2, y2, c2);
                pushVertex(x2, y2, c2);
            }
            return this;
        }

        private void pushVertex(float x, float y, int color) {
            this.vertices.add(new Vertex(x, y, color));
            if (x < this.minX) this.minX = x;
            if (y < this.minY) this.minY = y;
            if (x > this.maxX) this.maxX = x;
            if (y > this.maxY) this.maxY = y;
        }

        /**
         * Builds the {@link PolygonRenderState}, or returns {@code null} if empty.
         *
         * @return render state or {@code null}
         */
        public @Nullable PolygonRenderState build() {
            if (this.vertices.isEmpty()) {
                return null;
            }
            int x0 = (int) Math.floor(this.minX) - 1;
            int y0 = (int) Math.floor(this.minY) - 1;
            int w = Math.max(1, (int) Math.ceil(this.maxX) - x0 + 1);
            int h = Math.max(1, (int) Math.ceil(this.maxY) - y0 + 1);
            ScreenRectangle raw = new ScreenRectangle(x0, y0, w, h).transformMaxBounds(this.pose);
            ScreenRectangle clipped = this.scissorArea != null ? this.scissorArea.intersection(raw) : raw;
            return new PolygonRenderState(
                    RenderPipelines.GUI,
                    TextureSetup.noTexture(),
                    this.pose,
                    List.copyOf(this.vertices),
                    this.scissorArea,
                    clipped
            );
        }
    }
}
