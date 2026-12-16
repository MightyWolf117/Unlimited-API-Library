package com.unlimited.client.model.player;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * Runtime player/humanoid posture evaluation context supplied to {@link IPlayerItemPoseProvider}.
 * Combines vanilla {@link HumanoidRenderState} kinematics with active item recoil, reload,
 * heat, aim, and swing channels resolved by Unlimited's item animation system.
 *
 * @param renderState  underlying vanilla humanoid render state
 * @param mainStack    held main-hand item stack
 * @param offStack     held off-hand item stack
 * @param mainArm      entity's dominant arm
 * @param timeSeconds  continuous client animation clock in seconds
 * @param recoil       active recoil impulse {@code [0..1]}
 * @param reload       active reload cycle progress {@code [0..1]}
 * @param heat         barrel/tool thermal load {@code [0..1]}
 * @param aim          aiming blend {@code [0..1]}
 * @param swing        melee/bash attack swing progress {@code [0..1]}
 * @param crouching    whether the entity is crouching
 * @param headPitchRad vertical look pitch in radians
 * @param headYawRad   relative head yaw in radians
 * @param walkPos      walk cycle distance
 * @param walkSpeed    walk cycle speed {@code [0..1+]}
 */
public record PlayerPoseContext(
        HumanoidRenderState renderState,
        ItemStack mainStack,
        ItemStack offStack,
        HumanoidArm mainArm,
        float timeSeconds,
        float recoil,
        float reload,
        float heat,
        float aim,
        float swing,
        boolean crouching,
        float headPitchRad,
        float headYawRad,
        float walkPos,
        float walkSpeed
) {
    /**
     * Convenience constructor extracting standard kinematics from {@code state}.
     *
     * @param state       humanoid render state
     * @param mainStack   main hand stack
     * @param offStack    off hand stack
     * @param timeSeconds client time in seconds
     * @param recoil      recoil impulse {@code [0..1]}
     * @param reload      reload progress {@code [0..1]}
     * @param heat        heat scalar {@code [0..1]}
     * @param aim         aim blend {@code [0..1]}
     * @return constructed context
     */
    public static PlayerPoseContext fromState(
            HumanoidRenderState state,
            ItemStack mainStack,
            ItemStack offStack,
            float timeSeconds,
            float recoil,
            float reload,
            float heat,
            float aim
    ) {
        return new PlayerPoseContext(
                state,
                mainStack,
                offStack,
                state.mainArm,
                timeSeconds,
                recoil,
                reload,
                heat,
                aim,
                state.swingAnimation,
                state.isCrouching,
                state.xRot * Mth.DEG_TO_RAD,
                state.yRot * Mth.DEG_TO_RAD,
                state.walkAnimationPos,
                state.walkAnimationSpeed
        );
    }
}
