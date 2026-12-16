package com.unlimited.client.ui;

/**
 * Persistent first-person weapon/item viewmodel positioning, tilt, scale,
 * and recoil/drop tuning profile saved by {@code ViewmodelConfigHandler}.
 */
public final class WeaponViewmodelSettings {

    /** Minimum horizontal/vertical/depth viewmodel offset in blocks. */
    public static final float MIN_OFFSET = -0.35F;
    /** Maximum horizontal/vertical/depth viewmodel offset in blocks. */
    public static final float MAX_OFFSET = 0.45F;
    /** Minimum viewmodel pitch/yaw angle in degrees. */
    public static final float MIN_ANGLE_DEG = -28.0F;
    /** Maximum viewmodel pitch/yaw angle in degrees. */
    public static final float MAX_ANGLE_DEG = 28.0F;
    /** Minimum first-person viewmodel scale multiplier. */
    public static final float MIN_SCALE = 0.50F;
    /** Maximum first-person viewmodel scale multiplier. */
    public static final float MAX_SCALE = 1.60F;
    /** Minimum recoil kick intensity multiplier. */
    public static final float MIN_RECOIL_KICK = 0.00F;
    /** Maximum recoil kick intensity multiplier. */
    public static final float MAX_RECOIL_KICK = 2.50F;
    /** Minimum vertical recoil drop (negative dips weapon downward during recoil). */
    public static final float MIN_RECOIL_DROP = -0.30F;
    /** Maximum vertical recoil drop (positive rises weapon upward during recoil). */
    public static final float MAX_RECOIL_DROP = 0.30F;

    /** Default horizontal FPS position in blocks. */
    public static final float DEFAULT_OFFSET_X = 0.00F;
    /** Default vertical FPS height in blocks relative to calibrated baseline. */
    public static final float DEFAULT_OFFSET_Y = 0.00F;
    /** Default FPS camera distance offset in blocks. */
    public static final float DEFAULT_OFFSET_Z = 0.00F;
    /** Default FPS pitch angle in degrees. */
    public static final float DEFAULT_PITCH_DEG = -4.0F;
    /** Default FPS yaw angle in degrees. */
    public static final float DEFAULT_YAW_DEG = 0.0F;
    /** Default FPS weapon scale multiplier. */
    public static final float DEFAULT_SCALE = 1.00F;
    /** Default recoil kickback multiplier. */
    public static final float DEFAULT_RECOIL_KICK = 1.00F;
    /** Default vertical movement during recoil (negative drops slightly on kick). */
    public static final float DEFAULT_RECOIL_DROP = -0.04F;

    private float offsetX = DEFAULT_OFFSET_X;
    private float offsetY = DEFAULT_OFFSET_Y;
    private float offsetZ = DEFAULT_OFFSET_Z;
    private float pitchDeg = DEFAULT_PITCH_DEG;
    private float yawDeg = DEFAULT_YAW_DEG;
    private float scale = DEFAULT_SCALE;
    private float recoilKickMultiplier = DEFAULT_RECOIL_KICK;
    private float recoilDropAmount = DEFAULT_RECOIL_DROP;

    /** Constructs default first-person viewmodel &amp; recoil settings. */
    public WeaponViewmodelSettings() {
    }

    /** Restores all offsets, angles, scale, and recoil tuning to defaults. */
    public void reset() {
        this.offsetX = DEFAULT_OFFSET_X;
        this.offsetY = DEFAULT_OFFSET_Y;
        this.offsetZ = DEFAULT_OFFSET_Z;
        this.pitchDeg = DEFAULT_PITCH_DEG;
        this.yawDeg = DEFAULT_YAW_DEG;
        this.scale = DEFAULT_SCALE;
        this.recoilKickMultiplier = DEFAULT_RECOIL_KICK;
        this.recoilDropAmount = DEFAULT_RECOIL_DROP;
    }

    /**
     * Copies values from {@code other}.
     *
     * @param other source settings
     */
    public void copyFrom(WeaponViewmodelSettings other) {
        setOffsetX(other.offsetX);
        setOffsetY(other.offsetY);
        setOffsetZ(other.offsetZ);
        setPitchDeg(other.pitchDeg);
        setYawDeg(other.yawDeg);
        setScale(other.scale);
        setRecoilKickMultiplier(other.recoilKickMultiplier);
        setRecoilDropAmount(other.recoilDropAmount);
    }

    /**
     * Returns horizontal offset in blocks.
     *
     * @return offset X in blocks
     */
    public float getOffsetX() { return this.offsetX; }

    /**
     * Sets clamped horizontal offset.
     *
     * @param v offset X
     */
    public void setOffsetX(float v) { this.offsetX = Math.clamp(v, MIN_OFFSET, MAX_OFFSET); }

    /**
     * Returns vertical height offset in blocks.
     *
     * @return offset Y in blocks
     */
    public float getOffsetY() { return this.offsetY; }

    /**
     * Sets clamped vertical height offset.
     *
     * @param v offset Y
     */
    public void setOffsetY(float v) { this.offsetY = Math.clamp(v, MIN_OFFSET, MAX_OFFSET); }

    /**
     * Returns camera depth offset in blocks.
     *
     * @return offset Z in blocks
     */
    public float getOffsetZ() { return this.offsetZ; }

    /**
     * Sets clamped camera depth offset.
     *
     * @param v offset Z
     */
    public void setOffsetZ(float v) { this.offsetZ = Math.clamp(v, MIN_OFFSET, MAX_OFFSET); }

    /**
     * Returns pitch tilt in degrees.
     *
     * @return pitch degrees
     */
    public float getPitchDeg() { return this.pitchDeg; }

    /**
     * Sets clamped pitch tilt.
     *
     * @param v pitch degrees
     */
    public void setPitchDeg(float v) { this.pitchDeg = Math.clamp(v, MIN_ANGLE_DEG, MAX_ANGLE_DEG); }

    /**
     * Returns yaw angle in degrees.
     *
     * @return yaw degrees
     */
    public float getYawDeg() { return this.yawDeg; }

    /**
     * Sets clamped yaw angle.
     *
     * @param v yaw degrees
     */
    public void setYawDeg(float v) { this.yawDeg = Math.clamp(v, MIN_ANGLE_DEG, MAX_ANGLE_DEG); }

    /**
     * Returns scale multiplier.
     *
     * @return scale multiplier
     */
    public float getScale() { return this.scale; }

    /**
     * Sets clamped viewmodel scale.
     *
     * @param v scale
     */
    public void setScale(float v) { this.scale = Math.clamp(v, MIN_SCALE, MAX_SCALE); }

    /**
     * Returns recoil kickback multiplier.
     *
     * @return recoil kick multiplier
     */
    public float getRecoilKickMultiplier() { return this.recoilKickMultiplier; }

    /**
     * Sets clamped recoil kickback multiplier.
     *
     * @param v kick multiplier
     */
    public void setRecoilKickMultiplier(float v) { this.recoilKickMultiplier = Math.clamp(v, MIN_RECOIL_KICK, MAX_RECOIL_KICK); }

    /**
     * Returns vertical offset delta applied during recoil.
     *
     * @return vertical recoil drop/rise offset
     */
    public float getRecoilDropAmount() { return this.recoilDropAmount; }

    /**
     * Sets clamped vertical recoil drop/rise offset.
     *
     * @param v drop amount
     */
    public void setRecoilDropAmount(float v) { this.recoilDropAmount = Math.clamp(v, MIN_RECOIL_DROP, MAX_RECOIL_DROP); }
}
