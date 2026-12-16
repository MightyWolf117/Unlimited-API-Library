package com.unlimited.engine;

/**
 * Standard priority constants for Unlimited handler rules.
 * <p>
 * Higher values execute earlier in the pipeline. Rules with equal priority
 * preserve their registration order.
 */
public final class RulePriority {

    /** Highest standard priority (executes first). */
    public static final int HIGHEST = 1000;

    /** High priority. */
    public static final int HIGH = 500;

    /** Default normal priority. */
    public static final int NORMAL = 0;

    /** Low priority. */
    public static final int LOW = -500;

    /** Lowest standard priority (executes last). */
    public static final int LOWEST = -1000;

    private RulePriority() {
    }
}
