package com.unlimited.api.sanitization;

import net.minecraft.world.entity.EntityDimensions;

/**
 * Central sanitization utilities translating modded values safely into vanilla Minecraft bounds.
 * <p>
 * Prevents {@code NaN}, {@code Infinity}, non-positive entity dimensions, invalid health,
 * and corrupted physics parameters from reaching the vanilla engine.
 */
public final class VanillaSanitizer {

    /** Minimum safe positive hitbox dimension for vanilla entity physics. */
    public static final float MIN_ENTITY_DIMENSION = 0.05F;

    /** Maximum safe hitbox dimension to avoid extreme collision/chunk grid issues. */
    public static final float MAX_ENTITY_DIMENSION = 64.0F;

    /** Minimum safe entity scale factor. */
    public static final double MIN_SAFE_SCALE = 0.0625D;

    /** Maximum safe entity scale factor. */
    public static final double MAX_SAFE_SCALE = 64.0D;

    /** Minimum positive health value for living entities. */
    public static final float MIN_POSITIVE_HEALTH = 0.5F;

    private VanillaSanitizer() {
    }

    /**
     * Returns {@code fallback} if {@code value} is {@code NaN} or infinite.
     *
     * @param value    candidate value
     * @param fallback safe fallback value
     * @return finite double value
     */
    public static double finite(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    /**
     * Returns {@code fallback} if {@code value} is {@code NaN} or infinite.
     *
     * @param value    candidate float value
     * @param fallback safe fallback value
     * @return finite float value
     */
    public static float finite(float value, float fallback) {
        return Float.isFinite(value) ? value : fallback;
    }

    /**
     * Sanitizes a double value into {@code [min, max]}, using {@code fallback} if non-finite.
     *
     * @param value    candidate value
     * @param min      lower bound (inclusive)
     * @param max      upper bound (inclusive)
     * @param fallback safe fallback when {@code value} is non-finite
     * @return clamped finite value
     */
    public static double clampFinite(double value, double min, double max, double fallback) {
        double safe = finite(value, fallback);
        if (safe < min) {
            return min;
        }
        return Math.min(safe, max);
    }

    /**
     * Sanitizes a float value into {@code [min, max]}, using {@code fallback} if non-finite.
     *
     * @param value    candidate value
     * @param min      lower bound (inclusive)
     * @param max      upper bound (inclusive)
     * @param fallback safe fallback when {@code value} is non-finite
     * @return clamped finite float
     */
    public static float clampFinite(float value, float min, float max, float fallback) {
        float safe = finite(value, fallback);
        if (safe < min) {
            return min;
        }
        return Math.min(safe, max);
    }

    /**
     * Ensures a strictly positive double ({@code >= minPositive}).
     *
     * @param value       candidate value
     * @param minPositive positive floor
     * @param fallback    safe fallback when non-finite or {@code <= 0}
     * @return strictly positive finite value
     */
    public static double positive(double value, double minPositive, double fallback) {
        double safe = finite(value, fallback);
        return safe >= minPositive ? safe : Math.max(minPositive, finite(fallback, minPositive));
    }

    /**
     * Ensures a non-negative double ({@code >= 0.0}).
     *
     * @param value    candidate value
     * @param fallback safe fallback when non-finite
     * @return non-negative finite value
     */
    public static double nonNegative(double value, double fallback) {
        return Math.max(0.0D, finite(value, Math.max(0.0D, fallback)));
    }

    /**
     * Sanitizes entity hitbox width and height into safe vanilla {@link EntityDimensions}.
     *
     * @param width  desired hitbox width
     * @param height desired hitbox height
     * @return safe scalable {@link EntityDimensions}
     */
    public static EntityDimensions dimensions(float width, float height) {
        float safeW = clampFinite(width, MIN_ENTITY_DIMENSION, MAX_ENTITY_DIMENSION, 0.6F);
        float safeH = clampFinite(height, MIN_ENTITY_DIMENSION, MAX_ENTITY_DIMENSION, 1.8F);
        return EntityDimensions.scalable(safeW, safeH);
    }

    /**
     * Sanitizes an entity scale factor into {@code [MIN_SAFE_SCALE, MAX_SAFE_SCALE]}.
     *
     * @param scale desired scale
     * @return sanitized scale
     */
    public static double scale(double scale) {
        return clampFinite(scale, MIN_SAFE_SCALE, MAX_SAFE_SCALE, 1.0D);
    }

    /**
     * Sanitizes max health to ensure at least {@link #MIN_POSITIVE_HEALTH}.
     *
     * @param maxHealth desired max health
     * @return safe positive max health
     */
    public static double maxHealth(double maxHealth) {
        return positive(maxHealth, MIN_POSITIVE_HEALTH, 20.0D);
    }

    /**
     * Sanitizes a movement or flying speed value into {@code [0.0, 1024.0]}.
     *
     * @param speed    desired speed
     * @param fallback safe fallback
     * @return sanitized speed
     */
    public static double speed(double speed, double fallback) {
        return clampFinite(speed, 0.0D, 1024.0D, fallback);
    }

    /**
     * Sanitizes an angle in degrees into {@code [0, 360)}.
     *
     * @param degrees raw angle
     * @return wrapped finite angle
     */
    public static float wrapDegrees360(float degrees) {
        float safe = finite(degrees, 0.0F) % 360.0F;
        return safe < 0.0F ? safe + 360.0F : safe;
    }

    /**
     * Ensures an ARGB color integer has valid full alpha if alpha bits are zero while RGB is non-zero,
     * or returns {@code fallback} when {@code argb == 0}.
     *
     * @param argb     color integer
     * @param fallback fallback color when {@code argb == 0}
     * @return opaque or explicit ARGB color
     */
    public static int colorArgb(int argb, int fallback) {
        if (argb == 0) {
            return fallback;
        }
        return (argb & 0xFF000000) == 0 ? (0xFF000000 | argb) : argb;
    }
}
