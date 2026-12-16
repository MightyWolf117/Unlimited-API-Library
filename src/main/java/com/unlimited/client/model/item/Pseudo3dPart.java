package com.unlimited.client.model.item;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Hierarchical articulated node in a pseudo-3D item model tree.
 * <p>
 * Each part holds a local transform pivot/rotation/translation/scale, material &amp; texture layer
 * assignment, arbitrary {@link Pseudo3dShape} geometry, reactive {@link Pseudo3dAnimationChannel}s,
 * mounted {@link DiegeticSurfaceSpec} interfaces, and nested child parts.
 */
public final class Pseudo3dPart {

    private final String id;
    private final Vector3f pivot;
    private final Vector3f rotationDeg;
    private final Vector3f translation;
    private final Vector3f scale;
    private final Pseudo3dMaterialMode materialMode;
    private final String textureSlot;
    private final int tintArgb;
    private final boolean includeInAutoFit;
    private final List<Pseudo3dShape> shapes;
    private final List<Pseudo3dAnimationChannel> animations;
    private final List<DiegeticSurfaceSpec> surfaces;
    private final List<Pseudo3dPart> children;

    private Pseudo3dPart(Builder builder) {
        this.id = Objects.requireNonNull(builder.id, "part id must not be null");
        this.pivot = new Vector3f(builder.pivot);
        this.rotationDeg = new Vector3f(builder.rotationDeg);
        this.translation = new Vector3f(builder.translation);
        this.scale = new Vector3f(builder.scale);
        this.materialMode = builder.materialMode;
        this.textureSlot = builder.textureSlot;
        this.tintArgb = builder.tintArgb;
        this.includeInAutoFit = builder.includeInAutoFit;
        this.shapes = Collections.unmodifiableList(new ArrayList<>(builder.shapes));
        this.animations = Collections.unmodifiableList(new ArrayList<>(builder.animations));
        this.surfaces = Collections.unmodifiableList(new ArrayList<>(builder.surfaces));
        this.children = Collections.unmodifiableList(new ArrayList<>(builder.children));
    }

    /**
     * Returns unique part identifier.
     *
     * @return part id
     */
    public String id() { return this.id; }

    /**
     * Returns local rotation pivot.
     *
     * @return pivot vector
     */
    public Vector3f pivot() { return this.pivot; }

    /**
     * Returns local Euler rotation in degrees.
     *
     * @return rotation vector
     */
    public Vector3f rotationDeg() { return this.rotationDeg; }

    /**
     * Returns local translation offset.
     *
     * @return translation vector
     */
    public Vector3f translation() { return this.translation; }

    /**
     * Returns local scale multiplier.
     *
     * @return scale vector
     */
    public Vector3f scale() { return this.scale; }

    /**
     * Returns material pass mode.
     *
     * @return material mode
     */
    public Pseudo3dMaterialMode materialMode() { return this.materialMode; }

    /**
     * Returns texture slot name.
     *
     * @return texture slot key
     */
    public String textureSlot() { return this.textureSlot; }

    /**
     * Returns ARGB vertex tint color.
     *
     * @return tint ARGB
     */
    public int tintArgb() { return this.tintArgb; }

    /**
     * Returns whether bounds contribute to auto-fitting.
     *
     * @return true if included in bounds
     */
    public boolean includeInAutoFit() { return this.includeInAutoFit; }

    /**
     * Returns geometric primitives attached to this node.
     *
     * @return shape list
     */
    public List<Pseudo3dShape> shapes() { return this.shapes; }

    /**
     * Returns animation channels driving this node.
     *
     * @return channel list
     */
    public List<Pseudo3dAnimationChannel> animations() { return this.animations; }

    /**
     * Returns diegetic 3D interfaces mounted on this node.
     *
     * @return surface list
     */
    public List<DiegeticSurfaceSpec> surfaces() { return this.surfaces; }

    /**
     * Returns nested child nodes.
     *
     * @return child list
     */
    public List<Pseudo3dPart> children() { return this.children; }

    /**
     * Starts a builder for a hierarchical pseudo-3D part.
     *
     * @param id part identifier
     * @return new part builder
     */
    public static Builder builder(String id) {
        return new Builder(id);
    }

    /** Fluent builder for constructing articulated {@link Pseudo3dPart} hierarchies. */
    public static final class Builder {
        private final String id;
        private Vector3f pivot = new Vector3f();
        private Vector3f rotationDeg = new Vector3f();
        private Vector3f translation = new Vector3f();
        private Vector3f scale = new Vector3f(1.0F, 1.0F, 1.0F);
        private Pseudo3dMaterialMode materialMode = Pseudo3dMaterialMode.CUTOUT;
        private String textureSlot = "main";
        private int tintArgb = 0xFFFFFFFF;
        private boolean includeInAutoFit = true;
        private final List<Pseudo3dShape> shapes = new ArrayList<>();
        private final List<Pseudo3dAnimationChannel> animations = new ArrayList<>();
        private final List<DiegeticSurfaceSpec> surfaces = new ArrayList<>();
        private final List<Pseudo3dPart> children = new ArrayList<>();

        private Builder(String id) {
            this.id = Objects.requireNonNull(id, "id must not be null");
        }

        /**
         * Sets rotation pivot.
         *
         * @param x pivot X
         * @param y pivot Y
         * @param z pivot Z
         * @return this builder
         */
        public Builder pivot(float x, float y, float z) {
            this.pivot = new Vector3f(x, y, z);
            return this;
        }

        /**
         * Sets Euler angles in degrees.
         *
         * @param rxDeg pitch degrees
         * @param ryDeg yaw degrees
         * @param rzDeg roll degrees
         * @return this builder
         */
        public Builder rotation(float rxDeg, float ryDeg, float rzDeg) {
            this.rotationDeg = new Vector3f(rxDeg, ryDeg, rzDeg);
            return this;
        }

        /**
         * Sets local translation.
         *
         * @param x X offset
         * @param y Y offset
         * @param z Z offset
         * @return this builder
         */
        public Builder translation(float x, float y, float z) {
            this.translation = new Vector3f(x, y, z);
            return this;
        }

        /**
         * Sets local scale.
         *
         * @param x scale X
         * @param y scale Y
         * @param z scale Z
         * @return this builder
         */
        public Builder scale(float x, float y, float z) {
            this.scale = new Vector3f(x, y, z);
            return this;
        }

        /**
         * Sets rendering material pass.
         *
         * @param mode material mode
         * @return this builder
         */
        public Builder material(Pseudo3dMaterialMode mode) {
            this.materialMode = Objects.requireNonNull(mode);
            return this;
        }

        /**
         * Sets texture slot key.
         *
         * @param slot slot name or resource path
         * @return this builder
         */
        public Builder textureSlot(String slot) {
            this.textureSlot = (slot == null || slot.isBlank()) ? "main" : slot;
            return this;
        }

        /**
         * Sets ARGB vertex color multiplier.
         *
         * @param argb ARGB tint
         * @return this builder
         */
        public Builder tint(int argb) {
            this.tintArgb = argb;
            return this;
        }

        /**
         * Sets whether this part contributes to {@link ItemAutoFitter} bounding boxes.
         *
         * @param include include flag
         * @return this builder
         */
        public Builder includeInAutoFit(boolean include) {
            this.includeInAutoFit = include;
            return this;
        }

        /**
         * Adds a geometric shape primitive.
         *
         * @param shape 3D shape
         * @return this builder
         */
        public Builder addShape(Pseudo3dShape shape) {
            this.shapes.add(Objects.requireNonNull(shape));
            return this;
        }

        /**
         * Adds an articulation animation channel.
         *
         * @param channel animation channel
         * @return this builder
         */
        public Builder addAnimation(Pseudo3dAnimationChannel channel) {
            this.animations.add(Objects.requireNonNull(channel));
            return this;
        }

        /**
         * Mounts a 3D diegetic interface panel.
         *
         * @param surface surface spec
         * @return this builder
         */
        public Builder addSurface(DiegeticSurfaceSpec surface) {
            this.surfaces.add(Objects.requireNonNull(surface));
            return this;
        }

        /**
         * Attaches a nested child part.
         *
         * @param child child part
         * @return this builder
         */
        public Builder addChild(Pseudo3dPart child) {
            this.children.add(Objects.requireNonNull(child));
            return this;
        }

        /**
         * Builds immutable {@link Pseudo3dPart}.
         *
         * @return built part
         */
        public Pseudo3dPart build() {
            return new Pseudo3dPart(this);
        }
    }
}
