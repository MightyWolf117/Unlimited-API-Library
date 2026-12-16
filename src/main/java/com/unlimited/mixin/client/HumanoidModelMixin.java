package com.unlimited.mixin.client;

import com.unlimited.client.handler.PlayerPoseHandler;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies Unlimited's custom third-person player &amp; humanoid item interaction postures
 * (two-handed weapon grips, reloads, melee bashes, and stance overrides) at the end of
 * {@link HumanoidModel#setupAnim(HumanoidRenderState)}.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {

    /** Mixin constructor intentionally protected. */
    protected HumanoidModelMixin() {
    }

    @Inject(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
            at = @At("TAIL")
    )
    private void unlimited$applyCustomItemPose(HumanoidRenderState state, CallbackInfo ci) {
        PlayerPoseHandler.applyToModel((HumanoidModel<?>) (Object) this, state);
    }
}
