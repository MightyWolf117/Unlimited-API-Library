package com.unlimited.client.model.item;

import net.minecraft.client.resources.model.cuboid.ItemTransform;
import org.joml.Vector3f;

/**
 * Normalized display-context orientation, offset (in block units), and scale multiplier
 * converted seamlessly into Minecraft's native {@link ItemTransform}.
 *
 * @param rotationDeg Euler rotation in degrees ({@code X, Y, Z})
 * @param translation offset in block units ({@code 1.0 = 1 block})
 * @param scale       non-uniform or uniform scale multiplier
 */
public record DisplayPose(Vector3f rotationDeg, Vector3f translation, Vector3f scale) {

    /** Neutral display pose. */
    public static final DisplayPose IDENTITY = new DisplayPose(
            new Vector3f(0.0F, 0.0F, 0.0F),
            new Vector3f(0.0F, 0.0F, 0.0F),
            new Vector3f(1.0F, 1.0F, 1.0F)
    );

    /**
     * Converts this pose into Minecraft's {@link ItemTransform}.
     *
     * @return immutable vanilla transform record
     */
    public ItemTransform toItemTransform() {
        return new ItemTransform(
                new Vector3f(this.rotationDeg),
                new Vector3f(this.translation),
                new Vector3f(this.scale)
        );
    }

    /**
     * Creates a uniform-scale display pose.
     *
     * @param rx           pitch rotation in degrees
     * @param ry           yaw rotation in degrees
     * @param rz           roll rotation in degrees
     * @param tx           translation X in blocks
     * @param ty           translation Y in blocks
     * @param tz           translation Z in blocks
     * @param uniformScale uniform scale factor
     * @return new display pose
     */
    public static DisplayPose of(float rx, float ry, float rz, float tx, float ty, float tz, float uniformScale) {
        return new DisplayPose(
                new Vector3f(rx, ry, rz),
                new Vector3f(tx, ty, tz),
                new Vector3f(uniformScale, uniformScale, uniformScale)
        );
    }
}
