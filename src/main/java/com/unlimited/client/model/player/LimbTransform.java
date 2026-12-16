package com.unlimited.client.model.player;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Target orientation and offset transform for a single humanoid limb/bone
 * ({@code head}, {@code body}, {@code rightArm}, {@code leftArm}, {@code rightLeg}, {@code leftLeg}).
 *
 * @param xRotRad  target X rotation in radians (or delta when {@code additive == true})
 * @param yRotRad  target Y rotation in radians (or delta when {@code additive == true})
 * @param zRotRad  target Z rotation in radians (or delta when {@code additive == true})
 * @param dx       translation X offset delta
 * @param dy       translation Y offset delta
 * @param dz       translation Z offset delta
 * @param weight   blend factor {@code [0..1]}
 * @param additive {@code true} to add onto vanilla's animation, {@code false} to lerp-override it
 */
public record LimbTransform(
        float xRotRad,
        float yRotRad,
        float zRotRad,
        float dx,
        float dy,
        float dz,
        float weight,
        boolean additive
) {
    /**
     * Creates an override transform using radian angles with full weight {@code 1.0}.
     *
     * @param rx pitch in radians
     * @param ry yaw in radians
     * @param rz roll in radians
     * @return new override transform
     */
    public static LimbTransform overrideRad(float rx, float ry, float rz) {
        return new LimbTransform(rx, ry, rz, 0.0F, 0.0F, 0.0F, 1.0F, false);
    }

    /**
     * Creates an override transform with blend weight and translation offset.
     *
     * @param rx     pitch in radians
     * @param ry     yaw in radians
     * @param rz     roll in radians
     * @param dx     translation X offset
     * @param dy     translation Y offset
     * @param dz     translation Z offset
     * @param weight blend weight {@code [0..1]}
     * @return new override transform
     */
    public static LimbTransform overrideRad(float rx, float ry, float rz, float dx, float dy, float dz, float weight) {
        return new LimbTransform(rx, ry, rz, dx, dy, dz, Math.clamp(weight, 0.0F, 1.0F), false);
    }

    /**
     * Creates an override transform using degrees with full weight {@code 1.0}.
     *
     * @param rxDeg pitch in degrees
     * @param ryDeg yaw in degrees
     * @param rzDeg roll in degrees
     * @return new override transform
     */
    public static LimbTransform overrideDeg(float rxDeg, float ryDeg, float rzDeg) {
        return overrideRad(rxDeg * Mth.DEG_TO_RAD, ryDeg * Mth.DEG_TO_RAD, rzDeg * Mth.DEG_TO_RAD);
    }

    /**
     * Creates an additive delta transform in radians.
     *
     * @param drx    delta pitch in radians
     * @param dry    delta yaw in radians
     * @param drz    delta roll in radians
     * @param weight blend weight {@code [0..1]}
     * @return new additive transform
     */
    public static LimbTransform additiveRad(float drx, float dry, float drz, float weight) {
        return new LimbTransform(drx, dry, drz, 0.0F, 0.0F, 0.0F, Math.clamp(weight, 0.0F, 1.0F), true);
    }

    /**
     * Creates an additive delta transform in degrees.
     *
     * @param drxDeg delta pitch in degrees
     * @param dryDeg delta yaw in degrees
     * @param drzDeg delta roll in degrees
     * @param weight blend weight {@code [0..1]}
     * @return new additive transform
     */
    public static LimbTransform additiveDeg(float drxDeg, float dryDeg, float drzDeg, float weight) {
        return additiveRad(drxDeg * Mth.DEG_TO_RAD, dryDeg * Mth.DEG_TO_RAD, drzDeg * Mth.DEG_TO_RAD, weight);
    }

    /**
     * Applies this transform onto {@code part}, optionally mirroring Y/Z axes for left-handed players.
     *
     * @param part       target model bone
     * @param mirrorSide {@code true} to mirror yaw, roll, and X offset
     */
    public void applyTo(ModelPart part, boolean mirrorSide) {
        if (this.weight <= 0.001F) {
            return;
        }
        float s = mirrorSide ? -1.0F : 1.0F;
        float tx = this.xRotRad;
        float ty = this.yRotRad * s;
        float tz = this.zRotRad * s;

        if (this.additive) {
            part.xRot += tx * this.weight;
            part.yRot += ty * this.weight;
            part.zRot += tz * this.weight;
        } else {
            part.xRot = Mth.lerp(this.weight, part.xRot, tx);
            part.yRot = Mth.lerp(this.weight, part.yRot, ty);
            part.zRot = Mth.lerp(this.weight, part.zRot, tz);
        }

        if (this.dx != 0.0F) {
            part.x += this.dx * s * this.weight;
        }
        if (this.dy != 0.0F) {
            part.y += this.dy * this.weight;
        }
        if (this.dz != 0.0F) {
            part.z += this.dz * this.weight;
        }
    }
}
