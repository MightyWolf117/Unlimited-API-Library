package com.unlimited.client.model.item;

import com.unlimited.client.ui.UiAnimator;
import net.minecraft.util.Mth;

/**
 * Data-driven articulation channel connecting a runtime item/weapon state driver
 * (recoil, reload, barrel heat, charge, aim, swing, sprint, or continuous time waves)
 * to a {@link Pseudo3dPart}'s translation, rotation, scale, or conditional visibility.
 *
 * @param driver            input driver category
 * @param target            transform target ({@code TRANSLATE_*}, {@code ROTATE_*}, {@code SCALE_*}, or {@code VISIBILITY_THRESHOLD})
 * @param amplitude         multiplier applied to the normalized driver value
 * @param offset            constant bias added after scaling
 * @param frequency         cycle frequency (for {@code TIME_SIN} / {@code TIME_SPIN})
 * @param phase             phase offset in radians
 * @param visibilityMin     minimum driver value for {@code VISIBILITY_THRESHOLD}
 * @param visibilityMax     maximum driver value for {@code VISIBILITY_THRESHOLD}
 */
public record Pseudo3dAnimationChannel(
        Driver driver,
        Target target,
        float amplitude,
        float offset,
        float frequency,
        float phase,
        float visibilityMin,
        float visibilityMax
) {

    /** Runtime value sources mapped to model articulation. */
    public enum Driver {
        /** Recoil impulse {@code [0..1]}. */
        RECOIL,
        /** Reload cycle progress {@code [0..1]}. */
        RELOAD,
        /** Barrel thermal heat {@code [0..1]}. */
        HEAT,
        /** Remaining ammo fraction {@code [0..1]}. */
        AMMO_RATIO,
        /** Charge fraction {@code [0..1]}. */
        CHARGE,
        /** Aim-down-sights factor {@code [0..1]}. */
        AIM,
        /** Melee swing factor {@code [0..1]}. */
        SWING,
        /** Continuous sine oscillation over time. */
        TIME_SIN,
        /** Continuous rotational spin over time in degrees. */
        TIME_SPIN
    }

    /** Transform channel mutated on the owning {@link Pseudo3dPart}. */
    public enum Target {
        /** Local X translation delta. */
        TRANSLATE_X,
        /** Local Y translation delta. */
        TRANSLATE_Y,
        /** Local Z translation delta. */
        TRANSLATE_Z,
        /** Local pitch rotation delta in degrees. */
        ROTATE_X,
        /** Local yaw rotation delta in degrees. */
        ROTATE_Y,
        /** Local roll rotation delta in degrees. */
        ROTATE_Z,
        /** Uniform scale delta added to 1.0. */
        SCALE_ALL,
        /** Conditional part visibility gate. */
        VISIBILITY_THRESHOLD
    }

    /**
     * Convenience constructor for continuous transform channels.
     *
     * @param driver    input driver
     * @param target    transform target
     * @param amplitude scale multiplier
     * @param offset    constant bias
     * @return new animation channel
     */
    public static Pseudo3dAnimationChannel of(Driver driver, Target target, float amplitude, float offset) {
        return new Pseudo3dAnimationChannel(driver, target, amplitude, offset, 1.0F, 0.0F, 0.0F, 1.0F);
    }

    /**
     * Convenience constructor for time-oscillating or spinning channels.
     *
     * @param driver    input driver
     * @param target    transform target
     * @param amplitude scale multiplier
     * @param offset    constant bias
     * @param frequency cycle frequency
     * @param phase     phase offset in radians
     * @return new periodic channel
     */
    public static Pseudo3dAnimationChannel periodic(
            Driver driver, Target target, float amplitude, float offset, float frequency, float phase
    ) {
        return new Pseudo3dAnimationChannel(driver, target, amplitude, offset, frequency, phase, 0.0F, 1.0F);
    }

    /**
     * Convenience constructor for visibility-gated sub-parts (e.g. muzzle flashes or overheat vents).
     *
     * @param driver       input driver
     * @param minInclusive minimum driver value
     * @param maxInclusive maximum driver value
     * @return visibility gate channel
     */
    public static Pseudo3dAnimationChannel visibleWhen(Driver driver, float minInclusive, float maxInclusive) {
        return new Pseudo3dAnimationChannel(driver, Target.VISIBILITY_THRESHOLD, 1.0F, 0.0F, 1.0F, 0.0F, minInclusive, maxInclusive);
    }

    /**
     * Samples the driver signal from the supplied runtime scalars.
     *
     * @param timeSeconds continuous client time in seconds
     * @param recoil      recoil impulse {@code [0..1]}
     * @param reload      reload progress {@code [0..1]}
     * @param heat        barrel heat {@code [0..1]}
     * @param ammoRatio   remaining ammo fraction {@code [0..1]}
     * @param charge      charge fraction {@code [0..1]}
     * @param aim         aim-down-sights blend {@code [0..1]}
     * @param swing       hand swing progress {@code [0..1]}
     * @return sampled scalar signal
     */
    public float sampleDriver(
            float timeSeconds,
            float recoil,
            float reload,
            float heat,
            float ammoRatio,
            float charge,
            float aim,
            float swing
    ) {
        return switch (this.driver) {
            case RECOIL -> recoil;
            case RELOAD -> Mth.sin(Math.clamp(reload, 0.0F, 1.0F) * (float) Math.PI);
            case HEAT -> heat;
            case AMMO_RATIO -> ammoRatio;
            case CHARGE -> charge;
            case AIM -> aim;
            case SWING -> swing;
            case TIME_SIN -> Mth.sin(timeSeconds * this.frequency * (float) (Math.PI * 2.0D) + this.phase);
            case TIME_SPIN -> ((timeSeconds * this.frequency * 360.0F) + this.phase * Mth.RAD_TO_DEG) % 360.0F;
        };
    }

    /**
     * Evaluates the animated delta contribution for continuous targets.
     *
     * @param timeSeconds continuous client time in seconds
     * @param recoil      recoil impulse {@code [0..1]}
     * @param reload      reload progress {@code [0..1]}
     * @param heat        barrel heat {@code [0..1]}
     * @param ammoRatio   remaining ammo fraction {@code [0..1]}
     * @param charge      charge fraction {@code [0..1]}
     * @param aim         aim-down-sights blend {@code [0..1]}
     * @param swing       hand swing progress {@code [0..1]}
     * @return evaluated scalar delta
     */
    public float evaluateValue(
            float timeSeconds,
            float recoil,
            float reload,
            float heat,
            float ammoRatio,
            float charge,
            float aim,
            float swing
    ) {
        float raw = sampleDriver(timeSeconds, recoil, reload, heat, ammoRatio, charge, aim, swing);
        if (this.driver == Driver.RECOIL) {
            raw = UiAnimator.easeOutCubic(Math.clamp(raw, 0.0F, 1.0F));
        }
        return raw * this.amplitude + this.offset;
    }

    /**
     * Checks whether a {@link Target#VISIBILITY_THRESHOLD} channel permits rendering this frame.
     *
     * @param timeSeconds continuous client time in seconds
     * @param recoil      recoil impulse {@code [0..1]}
     * @param reload      reload progress {@code [0..1]}
     * @param heat        barrel heat {@code [0..1]}
     * @param ammoRatio   remaining ammo fraction {@code [0..1]}
     * @param charge      charge fraction {@code [0..1]}
     * @param aim         aim-down-sights blend {@code [0..1]}
     * @param swing       hand swing progress {@code [0..1]}
     * @return {@code true} if visible
     */
    public boolean isVisible(
            float timeSeconds,
            float recoil,
            float reload,
            float heat,
            float ammoRatio,
            float charge,
            float aim,
            float swing
    ) {
        if (this.target != Target.VISIBILITY_THRESHOLD) {
            return true;
        }
        float v = sampleDriver(timeSeconds, recoil, reload, heat, ammoRatio, charge, aim, swing);
        return v >= this.visibilityMin && v <= this.visibilityMax;
    }
}
