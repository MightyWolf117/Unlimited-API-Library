package com.unlimited.client.model.item;

import org.joml.Vector3f;

/**
 * Defines a 3D diegetic interface panel anchored to a {@link Pseudo3dPart}
 * (such as the angled digital ammo &amp; compass screen on a shooter rifle's top shroud).
 *
 * @param surfaceId      unique surface key passed to registered {@code IDiegeticSurfaceRenderer}s
 * @param center         local anchor point in the parent part's coordinate frame
 * @param rotationDeg    local Euler orientation in degrees (pitch X, yaw Y, roll Z); facing {@code +Z} by default
 * @param width          panel width in parent model units
 * @param height         panel height in parent model units
 * @param bezelThickness recessed frame border thickness
 * @param bezelArgb      outer frame ARGB color
 * @param bgTopArgb      screen gradient top ARGB color
 * @param bgBottomArgb   screen gradient bottom ARGB color
 * @param accentArgb     primary digital readout / border ARGB accent (0 = context accent)
 * @param defaultLabel   fallback text shown when no dynamic renderer/provider overrides it
 */
public record DiegeticSurfaceSpec(
        String surfaceId,
        Vector3f center,
        Vector3f rotationDeg,
        float width,
        float height,
        float bezelThickness,
        int bezelArgb,
        int bgTopArgb,
        int bgBottomArgb,
        int accentArgb,
        String defaultLabel
) {
    /**
     * Builder helper for concise programmatic creation of diegetic weapon screens.
     *
     * @param surfaceId screen identifier
     * @return new builder
     */
    public static Builder builder(String surfaceId) {
        return new Builder(surfaceId);
    }

    /** Fluent builder for {@link DiegeticSurfaceSpec}. */
    public static final class Builder {
        private final String surfaceId;
        private Vector3f center = new Vector3f();
        private Vector3f rotationDeg = new Vector3f();
        private float width = 2.6F;
        private float height = 1.9F;
        private float bezelThickness = 0.14F;
        private int bezelArgb = 0xFF0F172A;
        private int bgTopArgb = 0xE80A2540;
        private int bgBottomArgb = 0xE804101F;
        private int accentArgb = 0xFF38BDF8;
        private String defaultLabel = "32";

        private Builder(String surfaceId) {
            this.surfaceId = surfaceId;
        }

        /**
         * Sets local surface center.
         *
         * @param x X offset
         * @param y Y offset
         * @param z Z offset
         * @return this builder
         */
        public Builder center(float x, float y, float z) {
            this.center = new Vector3f(x, y, z);
            return this;
        }

        /**
         * Sets local Euler orientation in degrees.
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
         * Sets screen width and height.
         *
         * @param width  panel width
         * @param height panel height
         * @return this builder
         */
        public Builder size(float width, float height) {
            this.width = width;
            this.height = height;
            return this;
        }

        /**
         * Sets screen palette colors.
         *
         * @param bezelArgb    bezel ARGB color
         * @param bgTopArgb    top gradient ARGB color
         * @param bgBottomArgb bottom gradient ARGB color
         * @param accentArgb   accent ARGB color
         * @return this builder
         */
        public Builder colors(int bezelArgb, int bgTopArgb, int bgBottomArgb, int accentArgb) {
            this.bezelArgb = bezelArgb;
            this.bgTopArgb = bgTopArgb;
            this.bgBottomArgb = bgBottomArgb;
            this.accentArgb = accentArgb;
            return this;
        }

        /**
         * Sets bezel border thickness.
         *
         * @param thickness border width
         * @return this builder
         */
        public Builder bezelThickness(float thickness) {
            this.bezelThickness = thickness;
            return this;
        }

        /**
         * Sets fallback screen text.
         *
         * @param label text label
         * @return this builder
         */
        public Builder defaultLabel(String label) {
            this.defaultLabel = label;
            return this;
        }

        /**
         * Builds immutable {@link DiegeticSurfaceSpec}.
         *
         * @return built spec
         */
        public DiegeticSurfaceSpec build() {
            return new DiegeticSurfaceSpec(
                    this.surfaceId,
                    new Vector3f(this.center),
                    new Vector3f(this.rotationDeg),
                    this.width,
                    this.height,
                    this.bezelThickness,
                    this.bezelArgb,
                    this.bgTopArgb,
                    this.bgBottomArgb,
                    this.accentArgb,
                    this.defaultLabel
            );
        }
    }
}
