package com.unlimited.engine;

/**
 * Immutable numeric bounds {@code [min, max]} applied to an attribute or stat.
 *
 * @param min lower bound (inclusive)
 * @param max upper bound (inclusive)
 */
public record AttributeBounds(double min, double max) {

    /**
     * Validates that bounds are non-NaN and ordered ({@code min <= max}).
     */
    public AttributeBounds {
        if (Double.isNaN(min) || Double.isNaN(max)) {
            throw new IllegalArgumentException("AttributeBounds cannot contain NaN");
        }
        if (min > max) {
            throw new IllegalArgumentException("Minimum bound (" + min + ") cannot exceed maximum bound (" + max + ")");
        }
    }

    /**
     * Creates bounds for the closed interval {@code [min, max]}.
     *
     * @param min minimum allowed value
     * @param max maximum allowed value
     * @return validated {@link AttributeBounds}
     */
    public static AttributeBounds of(double min, double max) {
        return new AttributeBounds(min, max);
    }

    /**
     * Creates bounds with a lower limit and no practical upper cap ({@code 1.0E9}).
     *
     * @param min minimum allowed value
     * @return validated {@link AttributeBounds}
     */
    public static AttributeBounds atLeast(double min) {
        return new AttributeBounds(min, EnginePolicy.getDefaultUnlockedMax());
    }

    /**
     * Creates bounds covering both negative and positive unlocked ranges.
     *
     * @return {@link AttributeBounds} using {@link EnginePolicy} unlocked extremes
     */
    public static AttributeBounds unbounded() {
        return new AttributeBounds(EnginePolicy.getDefaultUnlockedMin(), EnginePolicy.getDefaultUnlockedMax());
    }

    /**
     * Sanitizes a numeric value against these bounds, replacing {@code NaN} with {@code min}.
     *
     * @param value raw value
     * @return sanitized value within {@code [min, max]}
     */
    public double sanitize(double value) {
        if (Double.isNaN(value)) {
            return this.min;
        }
        if (value < this.min) {
            return this.min;
        }
        if (value > this.max) {
            return this.max;
        }
        return value;
    }
}
