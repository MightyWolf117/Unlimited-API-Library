package com.unlimited.client.ui;

import com.unlimited.api.sanitization.VanillaSanitizer;

/**
 * Smooth frame-rate-independent animation, easing, color interpolation, and spring helpers
 * for Unlimited visual interfaces.
 */
public final class UiAnimator {

    private static final long START_NANOS = System.nanoTime();

    private UiAnimator() {
    }

    /**
     * Returns monotonic elapsed time in seconds since client UI initialization.
     *
     * @return elapsed seconds
     */
    public static float timeSeconds() {
        return (System.nanoTime() - START_NANOS) / 1_000_000_000.0F;
    }

    /**
     * Clamps {@code t} into {@code [0, 1]}.
     *
     * @param t progress value
     * @return clamped {@code 0..1}
     */
    public static float clamp01(float t) {
        return VanillaSanitizer.clampFinite(t, 0.0F, 1.0F, 0.0F);
    }

    /**
     * Linearly interpolates between {@code a} and {@code b}.
     *
     * @param a start value
     * @param b end value
     * @param t blend factor
     * @return interpolated value
     */
    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /**
     * Cubic ease-out curve.
     *
     * @param t normalized time {@code 0..1}
     * @return eased value {@code 0..1}
     */
    public static float easeOutCubic(float t) {
        float c = clamp01(t);
        float inv = 1.0F - c;
        return 1.0F - inv * inv * inv;
    }

    /**
     * Cubic ease-in-out curve.
     *
     * @param t normalized time {@code 0..1}
     * @return eased value {@code 0..1}
     */
    public static float easeInOutCubic(float t) {
        float c = clamp01(t);
        return c < 0.5F
                ? 4.0F * c * c * c
                : 1.0F - (float) Math.pow(-2.0D * c + 2.0D, 3.0D) / 2.0F;
    }

    /**
     * Overshoot back ease-out curve suitable for opening panels and pop-in elements.
     *
     * @param t normalized time {@code 0..1}
     * @return eased value
     */
    public static float easeOutBack(float t) {
        float c = clamp01(t);
        float c1 = 1.70158F;
        float c3 = c1 + 1.0F;
        float shifted = c - 1.0F;
        return 1.0F + c3 * shifted * shifted * shifted + c1 * shifted * shifted;
    }

    /**
     * Smooth sinusoidal oscillation mapped into {@code [0, 1]}.
     *
     * @param cyclesPerSecond oscillation frequency in Hz
     * @return value in {@code [0, 1]}
     */
    public static float pulse01(float cyclesPerSecond) {
        double angle = timeSeconds() * cyclesPerSecond * Math.PI * 2.0D;
        return (float) (0.5D + 0.5D * Math.sin(angle));
    }

    /**
     * Smooth sinusoidal oscillation mapped into {@code [min, max]}.
     *
     * @param cyclesPerSecond oscillation frequency in Hz
     * @param min             minimum output
     * @param max             maximum output
     * @return value in {@code [min, max]}
     */
    public static float oscillate(float cyclesPerSecond, float min, float max) {
        return lerp(min, max, pulse01(cyclesPerSecond));
    }

    /**
     * Smoothly interpolates between two ARGB colors across all four channels.
     *
     * @param argbA start ARGB color
     * @param argbB end ARGB color
     * @param t     blend factor {@code 0..1}
     * @return blended ARGB color
     */
    public static int lerpColor(int argbA, int argbB, float t) {
        float c = clamp01(t);
        int aA = (argbA >>> 24) & 0xFF;
        int rA = (argbA >>> 16) & 0xFF;
        int gA = (argbA >>> 8) & 0xFF;
        int bA = argbA & 0xFF;

        int aB = (argbB >>> 24) & 0xFF;
        int rB = (argbB >>> 16) & 0xFF;
        int gB = (argbB >>> 8) & 0xFF;
        int bB = argbB & 0xFF;

        int a = Math.round(lerp(aA, aB, c));
        int r = Math.round(lerp(rA, rB, c));
        int g = Math.round(lerp(gA, gB, c));
        int b = Math.round(lerp(bA, bB, c));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * Scales the alpha channel of an ARGB color by {@code alphaFactor}.
     *
     * @param argb        input color
     * @param alphaFactor multiplier {@code 0..1}
     * @return color with scaled alpha
     */
    public static int withAlpha(int argb, float alphaFactor) {
        int a = Math.round(((argb >>> 24) & 0xFF) * clamp01(alphaFactor));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    /**
     * Stateful frame-rate-independent smoothed scalar value using exponential damping.
     */
    public static final class AnimatedValue {
        private float current;
        private float target;
        private float lastSeconds;
        private final float speed;

        /**
         * Creates an animated scalar initialized to {@code initialValue}.
         *
         * @param initialValue starting value
         * @param speed        convergence speed (higher = snappier, e.g. {@code 10.0F})
         */
        public AnimatedValue(float initialValue, float speed) {
            this.current = initialValue;
            this.target = initialValue;
            this.speed = Math.max(0.1F, speed);
            this.lastSeconds = timeSeconds();
        }

        /**
         * Sets a new target value to smoothly approach.
         *
         * @param target target scalar
         */
        public void setTarget(float target) {
            this.target = VanillaSanitizer.finite(target, this.target);
        }

        /**
         * Immediately snaps both current and target to {@code value}.
         *
         * @param value immediate value
         */
        public void snap(float value) {
            float safe = VanillaSanitizer.finite(value, this.current);
            this.current = safe;
            this.target = safe;
            this.lastSeconds = timeSeconds();
        }

        /**
         * Advances the animation using real elapsed frame time and returns the current value.
         *
         * @return smoothed value
         */
        public float update() {
            float now = timeSeconds();
            float dt = Math.clamp(now - this.lastSeconds, 0.0F, 0.1F);
            this.lastSeconds = now;
            float factor = 1.0F - (float) Math.exp(-this.speed * dt);
            this.current = lerp(this.current, this.target, factor);
            if (Math.abs(this.target - this.current) < 0.0005F) {
                this.current = this.target;
            }
            return this.current;
        }

        /**
         * Returns the current value without advancing time.
         *
         * @return current value
         */
        public float get() {
            return this.current;
        }
    }
}
