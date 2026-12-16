package com.unlimited.client.model.player;

import org.jspecify.annotations.Nullable;

/**
 * Contract for mods to customize third-person player/humanoid posture, two-handed weapon grips,
 * reload gestures, melee strikes, and aiming stances when interacting with an item.
 */
@FunctionalInterface
public interface IPlayerItemPoseProvider {

    /**
     * Evaluates the desired {@link PlayerBodyPose} for {@code ctx}, or {@code null} to retain
     * lower-priority / vanilla animation.
     *
     * @param ctx current humanoid kinematics and weapon state
     * @return target body/limb pose, or {@code null} if inactive
     */
    @Nullable PlayerBodyPose resolvePose(PlayerPoseContext ctx);
}
