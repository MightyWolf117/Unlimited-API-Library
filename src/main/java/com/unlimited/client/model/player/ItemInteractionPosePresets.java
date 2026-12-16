package com.unlimited.client.model.player;

import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Built-in library of procedural third-person player/humanoid interaction postures
 * for two-handed firearms, one-handed pistols, heavy weapons, tactical reloads,
 * and two-handed melee bashes/slashes.
 */
public final class ItemInteractionPosePresets {

    /**
     * Built-in posture preset identifiers selectable via JSON ({@code "playerPose"}) or Java API.
     */
    public enum Preset {
        /** No custom player posture (vanilla default). */
        NONE,
        /** Bullpup/assault rifle shouldered two-handed grip with reload &amp; melee bash support. */
        TWO_HANDED_FIREARM,
        /** One-handed pistol aim stance with optional crouching off-hand support. */
        ONE_HANDED_PISTOL,
        /** Low-slung heavy weapon / minigun two-handed carry stance. */
        HEAVY_TWO_HANDED,
        /** Two-handed greatsword/halberd guard stance with heavy swing arc. */
        TWO_HANDED_MELEE
    }

    private ItemInteractionPosePresets() {
    }

    /**
     * Evaluates the selected built-in {@link Preset} for {@code ctx}.
     *
     * @param preset target posture preset
     * @param ctx    player posture context
     * @return resolved {@link PlayerBodyPose}, or {@code null} for {@link Preset#NONE}
     */
    public static @Nullable PlayerBodyPose evaluatePreset(Preset preset, PlayerPoseContext ctx) {
        return switch (preset) {
            case NONE -> null;
            case TWO_HANDED_FIREARM -> twoHandedFirearm(ctx);
            case ONE_HANDED_PISTOL -> oneHandedPistol(ctx);
            case HEAVY_TWO_HANDED -> heavyTwoHanded(ctx);
            case TWO_HANDED_MELEE -> twoHandedMelee(ctx);
        };
    }

    /**
     * Two-handed shouldered rifle stance tracking vertical aim pitch, recoil punch,
     * dynamic magazine reload drop/insert, and rifle-butt melee strikes.
     *
     * @param ctx current posture context
     * @return resolved full-body pose
     */
    public static PlayerBodyPose twoHandedFirearm(PlayerPoseContext ctx) {
        float pitch = Math.clamp(ctx.headPitchRad(), -1.1F, 1.1F);
        float walkBob = Mth.cos(ctx.walkPos() * 0.6662F) * 0.045F * Math.min(1.0F, ctx.walkSpeed());
        float breath = Mth.sin(ctx.timeSeconds() * 2.2F) * 0.018F;
        float crouchLean = ctx.crouching() ? 0.14F : 0.0F;

        float recoilKick = ctx.recoil() * 0.22F;
        float reloadSin = ctx.reload() > 0.0F
                ? Mth.sin(Math.clamp(ctx.reload(), 0.0F, 1.0F) * (float) Math.PI)
                : 0.0F;
        float swingCurve = ctx.swing() > 0.0F
                ? Mth.sin(Mth.sqrt(Math.clamp(ctx.swing(), 0.0F, 1.0F)) * (float) Math.PI)
                : 0.0F;

        // Torso subtle tactical turn into aim line + melee bash twist
        float bodyYaw = -0.14F + swingCurve * 0.52F;
        float bodyPitch = crouchLean + 0.04F * ctx.aim() - recoilKick * 0.15F;

        // Primary arm (raises horizontal forward along aim pitch, tilts in on reload, lunges on melee swing)
        float mainX = -1.38F + pitch * 0.86F - recoilKick + walkBob + breath
                + reloadSin * 0.26F - swingCurve * 0.58F;
        float mainY = -0.22F - reloadSin * 0.28F + swingCurve * 0.42F;
        float mainZ = 0.05F - reloadSin * 0.34F + swingCurve * 0.18F;

        // Support arm (sweeps across torso to grip rifle foregrip, drops down during mag swap)
        float offX = -1.30F + pitch * 0.86F - recoilKick * 0.65F - walkBob + breath
                + reloadSin * 0.62F - swingCurve * 0.44F;
        float offY = 0.66F - reloadSin * 0.42F + swingCurve * 0.28F;
        float offZ = 0.10F - reloadSin * 0.22F;

        return PlayerBodyPose.builder()
                .body(LimbTransform.overrideRad(bodyPitch, bodyYaw, 0.0F))
                .mainArm(LimbTransform.overrideRad(mainX, mainY, mainZ))
                .offArm(LimbTransform.overrideRad(offX, offY, offZ))
                .build();
    }

    /**
     * One-handed pistol stance with clean aim pitch tracking and optional off-hand support when crouching/aiming.
     *
     * @param ctx current posture context
     * @return resolved body pose
     */
    public static PlayerBodyPose oneHandedPistol(PlayerPoseContext ctx) {
        float pitch = Math.clamp(ctx.headPitchRad(), -1.1F, 1.1F);
        float recoilKick = ctx.recoil() * 0.28F;
        float swingCurve = ctx.swing() > 0.0F
                ? Mth.sin(Mth.sqrt(Math.clamp(ctx.swing(), 0.0F, 1.0F)) * (float) Math.PI)
                : 0.0F;

        float mainX = -1.48F + pitch * 0.90F - recoilKick - swingCurve * 0.70F;
        float mainY = -0.08F + swingCurve * 0.35F;

        PlayerBodyPose.Builder pb = PlayerBodyPose.builder()
                .mainArm(LimbTransform.overrideRad(mainX, mainY, 0.04F));

        if (ctx.crouching() || ctx.aim() > 0.25F) {
            pb.offArm(LimbTransform.overrideRad(-1.38F + pitch * 0.85F - recoilKick * 0.5F, 0.58F, 0.08F));
        }
        return pb.build();
    }

    /**
     * Low hip-slung two-handed carry posture for heavy weapons/miniguns/launchers.
     *
     * @param ctx current posture context
     * @return resolved body pose
     */
    public static PlayerBodyPose heavyTwoHanded(PlayerPoseContext ctx) {
        float pitch = Math.clamp(ctx.headPitchRad(), -0.8F, 0.8F) * 0.55F;
        float recoilKick = ctx.recoil() * 0.14F;
        float reloadSin = ctx.reload() > 0.0F
                ? Mth.sin(Math.clamp(ctx.reload(), 0.0F, 1.0F) * (float) Math.PI)
                : 0.0F;

        return PlayerBodyPose.builder()
                .body(LimbTransform.overrideRad(0.10F, -0.22F, 0.0F))
                .mainArm(LimbTransform.overrideRad(-0.78F + pitch - recoilKick, -0.26F, 0.08F))
                .offArm(LimbTransform.overrideRad(-1.05F + pitch + reloadSin * 0.45F, 0.54F, 0.14F))
                .build();
    }

    /**
     * Two-handed melee guard stance with sweeping overhead/diagonal swing motion.
     *
     * @param ctx current posture context
     * @return resolved body pose
     */
    public static PlayerBodyPose twoHandedMelee(PlayerPoseContext ctx) {
        float swingCurve = ctx.swing() > 0.0F
                ? Mth.sin(Mth.sqrt(Math.clamp(ctx.swing(), 0.0F, 1.0F)) * (float) Math.PI)
                : 0.0F;
        float windup = ctx.swing() > 0.0F ? (1.0F - ctx.swing()) : 0.0F;

        float bodyYaw = -0.22F + swingCurve * 0.68F;
        float mainX = -1.05F - windup * 0.45F + swingCurve * 1.15F;
        float mainY = -0.32F + swingCurve * 0.55F;
        float offX = -1.12F - windup * 0.40F + swingCurve * 1.02F;
        float offY = 0.62F + swingCurve * 0.32F;

        return PlayerBodyPose.builder()
                .body(LimbTransform.overrideRad(0.08F + swingCurve * 0.16F, bodyYaw, 0.0F))
                .mainArm(LimbTransform.overrideRad(mainX, mainY, -0.18F))
                .offArm(LimbTransform.overrideRad(offX, offY, 0.12F))
                .build();
    }
}
