package com.unlimited.client.renderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.unlimited.client.handler.ModernItemHandler;
import com.unlimited.client.handler.ViewmodelConfigHandler;
import com.unlimited.client.model.item.DiegeticSurfaceSpec;
import com.unlimited.client.model.item.ItemAutoFitter;
import com.unlimited.client.model.item.Pseudo3dAnimationChannel;
import com.unlimited.client.model.item.Pseudo3dMaterialMode;
import com.unlimited.client.model.item.Pseudo3dModelDefinition;
import com.unlimited.client.model.item.Pseudo3dPart;
import com.unlimited.client.model.item.Pseudo3dShape;
import com.unlimited.client.texture.ComplexTextureComposer;
import com.unlimited.client.texture.ComplexTextureSpec;
import com.unlimited.client.ui.WeaponViewmodelSettings;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Runtime 3D renderer submitting articulated {@link Pseudo3dPart} hierarchies,
 * {@link ComplexTextureComposer} animated textures, and 3D {@link DiegeticSurfaceSpec}
 * interfaces through Minecraft's {@link SubmitNodeCollector}.
 */
public final class UnlimitedItemSpecialRenderer
        implements SpecialModelRenderer<UnlimitedItemSpecialRenderer.RenderPayload> {

    /** Shared singleton renderer instance for baked {@link UnlimitedItemModel}s. */
    public static final UnlimitedItemSpecialRenderer INSTANCE = new UnlimitedItemSpecialRenderer();

    /**
     * Per-frame payload extracted by {@link UnlimitedItemModel#update} and consumed in {@link #submit}.
     *
     * @param fitted    normalized and auto-fitted model metadata
     * @param renderCtx dynamic animation and diegetic state
     */
    public record RenderPayload(ItemAutoFitter.FittedModel fitted, ModernItemRenderContext renderCtx) {
    }

    private UnlimitedItemSpecialRenderer() {
    }

    @Override
    public @Nullable RenderPayload extractArgument(ItemStack stack) {
        // Payload is constructed with full ItemDisplayContext & ItemOwner inside UnlimitedItemModel.update(...)
        return null;
    }

    @Override
    public void getExtents(Consumer<Vector3fc> consumer) {
        consumer.accept(new Vector3f(0.0F, 0.0F, 0.0F));
        consumer.accept(new Vector3f(1.0F, 1.0F, 1.0F));
    }

    @Override
    public void submit(
            @Nullable RenderPayload payload,
            PoseStack pose,
            SubmitNodeCollector collector,
            int packedLight,
            int packedOverlay,
            boolean hasFoil,
            int outlineColor
    ) {
        if (payload == null) {
            return;
        }
        ItemAutoFitter.FittedModel fitted = payload.fitted();
        ModernItemRenderContext ctx = payload.renderCtx();
        Pseudo3dModelDefinition def = fitted.definition();

        pose.pushPose();
        // ItemTransform places canonical model center at (+0.5, +0.5, +0.5)
        pose.translate(0.5F, 0.5F, 0.5F);

        if (ctx.displayContext().firstPerson()) {
            applyFirstPersonViewmodelMotion(pose, def, ctx);
        }

        float normScale = fitted.normalizationScale();
        Vector3f origin = fitted.authorOrigin();
        pose.scale(normScale, normScale, normScale);
        pose.translate(-origin.x(), -origin.y(), -origin.z());

        List<Pseudo3dPart> roots = def.rootParts();
        for (int i = 0; i < roots.size(); i++) {
            submitPartRecursive(roots.get(i), def, ctx, pose, collector, packedLight, packedOverlay);
        }

        pose.popPose();
    }

    private static void applyFirstPersonViewmodelMotion(
            PoseStack pose,
            Pseudo3dModelDefinition def,
            ModernItemRenderContext ctx
    ) {
        WeaponViewmodelSettings vm = ViewmodelConfigHandler.getEffectiveSettings(def.id());
        float leftHandSign = ctx.displayContext().leftHand() ? -1.0F : 1.0F;

        float effRecoil = Math.max(ctx.recoil(), ViewmodelConfigHandler.samplePreviewRecoil());
        float effReload = ctx.reload() > 0.0F ? ctx.reload() : ViewmodelConfigHandler.samplePreviewReload();

        float t = ctx.timeSeconds();
        float swayScale = def.enableFirstPersonSway() ? 1.0F : 0.0F;
        float idleX = Mth.sin(t * 1.9F) * 0.008F * swayScale;
        float idleY = Mth.cos(t * 3.8F) * 0.006F * swayScale;

        float kickMult = vm.getRecoilKickMultiplier();
        float recoilKickZ = Math.min(0.18F, effRecoil * 0.085F * kickMult);
        float recoilVertical = Math.clamp(effRecoil * vm.getRecoilDropAmount(), -0.18F, 0.18F);
        float recoilPitchDeg = Math.min(14.0F, effRecoil * 5.5F * kickMult);

        float reloadFactor = Mth.sin(Math.clamp(effReload, 0.0F, 1.0F) * (float) Math.PI);
        // Bounded reload tilt/dip keeps the weapon strictly within user-assigned framing bounds
        float reloadDipY = -reloadFactor * 0.045F;
        float reloadPitchDeg = -reloadFactor * 6.0F;
        float reloadRollDeg = -reloadFactor * 14.0F;

        float finalX = Math.clamp(
                (vm.getOffsetX() + idleX - ctx.aim() * 0.07F) * leftHandSign,
                WeaponViewmodelSettings.MIN_OFFSET,
                WeaponViewmodelSettings.MAX_OFFSET
        );
        float finalY = Math.clamp(
                vm.getOffsetY() + idleY + recoilVertical + reloadDipY,
                WeaponViewmodelSettings.MIN_OFFSET,
                WeaponViewmodelSettings.MAX_OFFSET
        );
        float finalZ = Math.clamp(
                vm.getOffsetZ() + recoilKickZ,
                WeaponViewmodelSettings.MIN_OFFSET,
                WeaponViewmodelSettings.MAX_OFFSET
        );

        pose.translate(finalX, finalY, finalZ);

        float vmScale = vm.getScale();
        if (vmScale != 1.0F) {
            pose.scale(vmScale, vmScale, vmScale);
        }

        float pitch = Math.clamp(
                vm.getPitchDeg() + recoilPitchDeg + reloadPitchDeg,
                WeaponViewmodelSettings.MIN_ANGLE_DEG,
                WeaponViewmodelSettings.MAX_ANGLE_DEG
        );
        float yaw = vm.getYawDeg() * leftHandSign;
        if (yaw != 0.0F) {
            pose.rotateDegrees(Axis.YP, yaw);
        }
        if (pitch != 0.0F) {
            pose.rotateDegrees(Axis.XP, pitch);
        }
        if (reloadFactor > 0.001F) {
            pose.rotateDegrees(Axis.ZP, reloadRollDeg * leftHandSign);
        }
    }

    private static void submitPartRecursive(
            Pseudo3dPart part,
            Pseudo3dModelDefinition def,
            ModernItemRenderContext ctx,
            PoseStack pose,
            SubmitNodeCollector collector,
            int packedLight,
            int packedOverlay
    ) {
        List<Pseudo3dAnimationChannel> anims = part.animations();
        float t = ctx.timeSeconds();
        float recoil = Math.max(ctx.recoil(), ViewmodelConfigHandler.samplePreviewRecoil());
        float reload = ctx.reload() > 0.0F ? ctx.reload() : ViewmodelConfigHandler.samplePreviewReload();
        float heat = ctx.heat();
        float ammoRatio = ctx.ammoRatio();
        float charge = ctx.charge();
        float aim = ctx.aim();
        float swing = ctx.swing();

        for (int i = 0; i < anims.size(); i++) {
            if (!anims.get(i).isVisible(t, recoil, reload, heat, ammoRatio, charge, aim, swing)) {
                return;
            }
        }

        float animTx = 0.0F, animTy = 0.0F, animTz = 0.0F;
        float animRx = 0.0F, animRy = 0.0F, animRz = 0.0F;
        float animScale = 1.0F;

        for (int i = 0; i < anims.size(); i++) {
            Pseudo3dAnimationChannel ch = anims.get(i);
            if (ch.target() == Pseudo3dAnimationChannel.Target.VISIBILITY_THRESHOLD) {
                continue;
            }
            float v = ch.evaluateValue(t, recoil, reload, heat, ammoRatio, charge, aim, swing);
            switch (ch.target()) {
                case TRANSLATE_X -> animTx += v;
                case TRANSLATE_Y -> animTy += v;
                case TRANSLATE_Z -> animTz += v;
                case ROTATE_X -> animRx += v;
                case ROTATE_Y -> animRy += v;
                case ROTATE_Z -> animRz += v;
                case SCALE_ALL -> animScale *= Math.max(0.01F, 1.0F + v);
                case VISIBILITY_THRESHOLD -> {}
            }
        }

        pose.pushPose();
        Vector3f tr = part.translation();
        Vector3f piv = part.pivot();
        Vector3f rot = part.rotationDeg();
        Vector3f sc = part.scale();

        pose.translate(tr.x() + animTx + piv.x(), tr.y() + animTy + piv.y(), tr.z() + animTz + piv.z());
        float totalRz = rot.z() + animRz;
        float totalRy = rot.y() + animRy;
        float totalRx = rot.x() + animRx;
        if (totalRz != 0.0F) {
            pose.rotateDegrees(Axis.ZP, totalRz);
        }
        if (totalRy != 0.0F) {
            pose.rotateDegrees(Axis.YP, totalRy);
        }
        if (totalRx != 0.0F) {
            pose.rotateDegrees(Axis.XP, totalRx);
        }
        float sx = sc.x() * animScale;
        float sy = sc.y() * animScale;
        float sz = sc.z() * animScale;
        if (sx != 1.0F || sy != 1.0F || sz != 1.0F) {
            pose.scale(sx, sy, sz);
        }
        pose.translate(-piv.x(), -piv.y(), -piv.z());

        if (!part.shapes().isEmpty()) {
            Identifier tex = resolvePartTexture(part, def, ctx);
            RenderType renderType = selectRenderType(part.materialMode(), tex);
            int light = part.materialMode() == Pseudo3dMaterialMode.EMISSIVE
                    ? LightCoordsUtil.FULL_BRIGHT
                    : packedLight;
            int tint = part.tintArgb();
            List<Pseudo3dShape> shapes = part.shapes();

            collector.submitCustomGeometry(pose, renderType, (poseEntry, vc) -> {
                for (int i = 0; i < shapes.size(); i++) {
                    shapes.get(i).emit(poseEntry, vc, tint, packedOverlay, light);
                }
            });
        }

        List<DiegeticSurfaceSpec> surfaces = part.surfaces();
        for (int i = 0; i < surfaces.size(); i++) {
            DiegeticSurfaceSpec surf = surfaces.get(i);
            pose.pushPose();
            pose.translate(surf.center().x(), surf.center().y(), surf.center().z());
            if (surf.rotationDeg().z() != 0.0F) {
                pose.rotateDegrees(Axis.ZP, surf.rotationDeg().z());
            }
            if (surf.rotationDeg().y() != 0.0F) {
                pose.rotateDegrees(Axis.YP, surf.rotationDeg().y());
            }
            if (surf.rotationDeg().x() != 0.0F) {
                pose.rotateDegrees(Axis.XP, surf.rotationDeg().x());
            }
            IDiegeticSurfaceRenderer renderer = ModernItemHandler.getDiegeticRenderer(surf.surfaceId());
            renderer.renderSurface(pose, collector, surf, ctx, packedLight);
            pose.popPose();
        }

        List<Pseudo3dPart> children = part.children();
        for (int i = 0; i < children.size(); i++) {
            submitPartRecursive(children.get(i), def, ctx, pose, collector, packedLight, packedOverlay);
        }

        pose.popPose();
    }

    private static Identifier resolvePartTexture(
            Pseudo3dPart part,
            Pseudo3dModelDefinition def,
            ModernItemRenderContext ctx
    ) {
        String slot = part.textureSlot();
        ComplexTextureSpec spec = def.textureSlots().get(slot);
        if (spec != null) {
            return ComplexTextureComposer.resolveAndUpdate(spec, ctx.textureVariantKey(), ctx.toTextureFrameContext());
        }
        if (slot.contains(":")) {
            return Identifier.parse(slot);
        }
        return ModernItemHandler.getWhiteTexture();
    }

    private static RenderType selectRenderType(Pseudo3dMaterialMode mode, Identifier texture) {
        return switch (mode) {
            case SOLID, CUTOUT -> RenderTypes.entityCutout(texture);
            case TRANSLUCENT -> RenderTypes.entityTranslucent(texture);
            case EMISSIVE -> RenderTypes.entityTranslucentEmissive(texture);
        };
    }
}
