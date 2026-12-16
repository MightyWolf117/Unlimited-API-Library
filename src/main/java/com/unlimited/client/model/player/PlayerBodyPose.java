package com.unlimited.client.model.player;

import org.jspecify.annotations.Nullable;

/**
 * Full-body humanoid / player posture adjustment snapshot applied after vanilla
 * {@code HumanoidModel.setupAnim} runs. Supports handedness-agnostic {@code mainArm}
 * and {@code offArm} authoring (automatically mirrored when main hand is {@code LEFT}),
 * plus head, torso, and leg overrides.
 */
public final class PlayerBodyPose {

    private final @Nullable LimbTransform head;
    private final @Nullable LimbTransform body;
    private final @Nullable LimbTransform mainArm;
    private final @Nullable LimbTransform offArm;
    private final @Nullable LimbTransform rightLeg;
    private final @Nullable LimbTransform leftLeg;
    private final boolean mirrorForLeftHand;

    private PlayerBodyPose(Builder builder) {
        this.head = builder.head;
        this.body = builder.body;
        this.mainArm = builder.mainArm;
        this.offArm = builder.offArm;
        this.rightLeg = builder.rightLeg;
        this.leftLeg = builder.leftLeg;
        this.mirrorForLeftHand = builder.mirrorForLeftHand;
    }

    /**
     * Returns optional head transform.
     *
     * @return head transform or {@code null}
     */
    public @Nullable LimbTransform head() { return this.head; }

    /**
     * Returns optional torso/body transform.
     *
     * @return body transform or {@code null}
     */
    public @Nullable LimbTransform body() { return this.body; }

    /**
     * Returns optional primary weapon-hand arm transform.
     *
     * @return main arm transform or {@code null}
     */
    public @Nullable LimbTransform mainArm() { return this.mainArm; }

    /**
     * Returns optional support-hand arm transform.
     *
     * @return off arm transform or {@code null}
     */
    public @Nullable LimbTransform offArm() { return this.offArm; }

    /**
     * Returns optional right leg transform.
     *
     * @return right leg transform or {@code null}
     */
    public @Nullable LimbTransform rightLeg() { return this.rightLeg; }

    /**
     * Returns optional left leg transform.
     *
     * @return left leg transform or {@code null}
     */
    public @Nullable LimbTransform leftLeg() { return this.leftLeg; }

    /**
     * Returns whether lateral angles/offsets flip automatically when main arm is LEFT.
     *
     * @return true to mirror
     */
    public boolean mirrorForLeftHand() { return this.mirrorForLeftHand; }

    /**
     * Starts a builder for a custom player/humanoid posture.
     *
     * @return new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /** Fluent builder for {@link PlayerBodyPose}. */
    public static final class Builder {
        private @Nullable LimbTransform head;
        private @Nullable LimbTransform body;
        private @Nullable LimbTransform mainArm;
        private @Nullable LimbTransform offArm;
        private @Nullable LimbTransform rightLeg;
        private @Nullable LimbTransform leftLeg;
        private boolean mirrorForLeftHand = true;

        private Builder() {
        }

        /**
         * Sets head transform.
         *
         * @param transform limb transform
         * @return this builder
         */
        public Builder head(@Nullable LimbTransform transform) {
            this.head = transform;
            return this;
        }

        /**
         * Sets torso transform.
         *
         * @param transform limb transform
         * @return this builder
         */
        public Builder body(@Nullable LimbTransform transform) {
            this.body = transform;
            return this;
        }

        /**
         * Sets primary hand arm transform.
         *
         * @param transform limb transform
         * @return this builder
         */
        public Builder mainArm(@Nullable LimbTransform transform) {
            this.mainArm = transform;
            return this;
        }

        /**
         * Sets off-hand arm transform.
         *
         * @param transform limb transform
         * @return this builder
         */
        public Builder offArm(@Nullable LimbTransform transform) {
            this.offArm = transform;
            return this;
        }

        /**
         * Sets right leg transform.
         *
         * @param transform limb transform
         * @return this builder
         */
        public Builder rightLeg(@Nullable LimbTransform transform) {
            this.rightLeg = transform;
            return this;
        }

        /**
         * Sets left leg transform.
         *
         * @param transform limb transform
         * @return this builder
         */
        public Builder leftLeg(@Nullable LimbTransform transform) {
            this.leftLeg = transform;
            return this;
        }

        /**
         * Sets whether yaw/roll/X are automatically mirrored for left-handed players.
         *
         * @param mirror mirror flag
         * @return this builder
         */
        public Builder mirrorForLeftHand(boolean mirror) {
            this.mirrorForLeftHand = mirror;
            return this;
        }

        /**
         * Builds immutable {@link PlayerBodyPose}.
         *
         * @return built pose
         */
        public PlayerBodyPose build() {
            return new PlayerBodyPose(this);
        }
    }
}
