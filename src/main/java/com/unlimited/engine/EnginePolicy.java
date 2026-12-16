package com.unlimited.engine;

/**
 * Global engine override policies governing how Unlimited takes control
 * over vanilla Minecraft limits and combat/stat behaviors.
 */
public final class EnginePolicy {

    private static volatile boolean unlockAttributeLimits = true;
    private static volatile boolean allowNegativeAttributes = false;
    private static volatile double defaultUnlockedMin = -1_000_000_000.0D;
    private static volatile double defaultUnlockedMax = 1_000_000_000.0D;

    private static volatile boolean allowZeroDamagePlayerAttacks = true;
    private static volatile boolean uncappedArmorMitigation = false;
    private static volatile boolean uncappedMagicMitigation = false;
    private static volatile int defaultInvulnerabilityTicks = -1;
    private static volatile int maxModifierAppliesPerTick = 64;
    private static volatile long maxModifierApplyNanosPerTick = 2_000_000L;

    private EnginePolicy() {
    }

    /**
     * Returns whether vanilla {@code RangedAttribute} upper caps are unlocked by default.
     *
     * @return {@code true} if vanilla attribute limits are unlocked
     */
    public static boolean isUnlockAttributeLimits() {
        return unlockAttributeLimits;
    }

    /**
     * Enables or disables global unlocking of vanilla {@code RangedAttribute} upper limits.
     *
     * @param enabled {@code true} to unlock vanilla limits globally
     */
    public static void setUnlockAttributeLimits(boolean enabled) {
        unlockAttributeLimits = enabled;
    }

    /**
     * Returns whether attributes whose vanilla minimum is {@code >= 0} may go negative by default.
     *
     * @return {@code true} if negative values are globally allowed
     */
    public static boolean isAllowNegativeAttributes() {
        return allowNegativeAttributes;
    }

    /**
     * Configures whether unlocked attributes may drop below zero by default.
     *
     * @param enabled {@code true} to allow negative values globally
     */
    public static void setAllowNegativeAttributes(boolean enabled) {
        allowNegativeAttributes = enabled;
    }

    /**
     * Returns the default minimum value used when negative attributes are unlocked.
     *
     * @return default unlocked minimum
     */
    public static double getDefaultUnlockedMin() {
        return defaultUnlockedMin;
    }

    /**
     * Sets the default minimum value used for unbounded attributes.
     *
     * @param min finite minimum bound
     */
    public static void setDefaultUnlockedMin(double min) {
        if (!Double.isFinite(min) || min > defaultUnlockedMax) {
            throw new IllegalArgumentException("Invalid defaultUnlockedMin: " + min);
        }
        defaultUnlockedMin = min;
    }

    /**
     * Returns the default maximum value used when attribute upper caps are unlocked.
     *
     * @return default unlocked maximum
     */
    public static double getDefaultUnlockedMax() {
        return defaultUnlockedMax;
    }

    /**
     * Sets the default maximum value used when attribute upper caps are unlocked.
     *
     * @param max finite maximum bound
     */
    public static void setDefaultUnlockedMax(double max) {
        if (!Double.isFinite(max) || max < defaultUnlockedMin) {
            throw new IllegalArgumentException("Invalid defaultUnlockedMax: " + max);
        }
        defaultUnlockedMax = max;
    }

    /**
     * Returns whether players with {@code ATTACK_DAMAGE == 0} can still trigger the attack pipeline.
     *
     * @return {@code true} if zero-damage player attacks are permitted
     */
    public static boolean isAllowZeroDamagePlayerAttacks() {
        return allowZeroDamagePlayerAttacks;
    }

    /**
     * Enables or disables zero-damage player attacks so custom scaling rules can trigger without dummy attributes.
     *
     * @param enabled {@code true} to allow zero-damage player attacks
     */
    public static void setAllowZeroDamagePlayerAttacks(boolean enabled) {
        allowZeroDamagePlayerAttacks = enabled;
    }

    /**
     * Returns whether vanilla's 80% armor cap ({@code 20.0 / 25.0}) is replaced by uncapped armor scaling.
     *
     * @return {@code true} if uncapped armor mitigation is enabled
     */
    public static boolean isUncappedArmorMitigation() {
        return uncappedArmorMitigation;
    }

    /**
     * Enables or disables Unlimited's built-in uncapped armor mitigation formula when no custom formula is registered.
     *
     * @param enabled {@code true} to bypass vanilla's 20-armor clamp
     */
    public static void setUncappedArmorMitigation(boolean enabled) {
        uncappedArmorMitigation = enabled;
    }

    /**
     * Returns whether vanilla's 80% magic/enchantment protection cap is replaced by uncapped scaling.
     *
     * @return {@code true} if uncapped magic mitigation is enabled
     */
    public static boolean isUncappedMagicMitigation() {
        return uncappedMagicMitigation;
    }

    /**
     * Enables or disables Unlimited's built-in uncapped enchantment/magic mitigation formula when no custom formula is registered.
     *
     * @param enabled {@code true} to bypass vanilla's 20-point magic armor clamp
     */
    public static void setUncappedMagicMitigation(boolean enabled) {
        uncappedMagicMitigation = enabled;
    }

    /**
     * Returns the global override for post-attack invulnerability ticks, or {@code -1} to keep vanilla's default.
     *
     * @return invulnerability ticks override, or {@code -1}
     */
    public static int getDefaultInvulnerabilityTicks() {
        return defaultInvulnerabilityTicks;
    }

    /**
     * Sets a global override for post-attack invulnerability ticks ({@code >= 0}), or {@code -1} for vanilla default.
     *
     * @param ticks invulnerability ticks, or {@code -1}
     */
    public static void setDefaultInvulnerabilityTicks(int ticks) {
        if (ticks < -1) {
            throw new IllegalArgumentException("Invulnerability ticks must be >= -1");
        }
        defaultInvulnerabilityTicks = ticks;
    }

    /**
     * Returns the maximum number of queued async entity modifier applications drained per server tick.
     *
     * @return max applies per tick
     */
    public static int getMaxModifierAppliesPerTick() {
        return maxModifierAppliesPerTick;
    }

    /**
     * Configures the maximum number of queued async entity modifier applications drained per server tick.
     *
     * @param maxApplies positive count ({@code >= 1})
     */
    public static void setMaxModifierAppliesPerTick(int maxApplies) {
        if (maxApplies < 1) {
            throw new IllegalArgumentException("maxApplies must be >= 1");
        }
        maxModifierAppliesPerTick = maxApplies;
    }

    /**
     * Returns the main-thread nanosecond budget for draining async entity modifier updates per server tick.
     *
     * @return budget in nanoseconds
     */
    public static long getMaxModifierApplyNanosPerTick() {
        return maxModifierApplyNanosPerTick;
    }

    /**
     * Configures the main-thread nanosecond budget for draining async entity modifier updates per server tick.
     *
     * @param nanos positive nanosecond budget
     */
    public static void setMaxModifierApplyNanosPerTick(long nanos) {
        if (nanos < 10_000L) {
            throw new IllegalArgumentException("maxModifierApplyNanosPerTick must be >= 10000");
        }
        maxModifierApplyNanosPerTick = nanos;
    }

    /**
     * Resets all global engine policies to their default values.
     */
    public static void resetDefaults() {
        unlockAttributeLimits = true;
        allowNegativeAttributes = false;
        defaultUnlockedMin = -1_000_000_000.0D;
        defaultUnlockedMax = 1_000_000_000.0D;
        allowZeroDamagePlayerAttacks = true;
        uncappedArmorMitigation = false;
        uncappedMagicMitigation = false;
        defaultInvulnerabilityTicks = -1;
        maxModifierAppliesPerTick = 64;
        maxModifierApplyNanosPerTick = 2_000_000L;
    }
}
