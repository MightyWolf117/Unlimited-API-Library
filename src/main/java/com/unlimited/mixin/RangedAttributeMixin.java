package com.unlimited.mixin;

import com.unlimited.handler.AttributeLimitHandler;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Delegates {@link RangedAttribute} bound checks and value sanitization to {@link AttributeLimitHandler}
 * so vanilla caps no longer truncate modded or unlocked attribute values.
 */
@Mixin(RangedAttribute.class)
public abstract class RangedAttributeMixin {

    /** Mixin class constructor (not instantiated directly). */
    protected RangedAttributeMixin() {
    }

    @Shadow
    @Final
    private double minValue;

    @Shadow
    @Final
    private double maxValue;

    @Inject(method = "getMinValue", at = @At("HEAD"), cancellable = true)
    private void unlimited$getMinValue(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(
                AttributeLimitHandler.resolveEffectiveBounds(
                        (RangedAttribute) (Object) this, this.minValue, this.maxValue
                ).min()
        );
    }

    @Inject(method = "getMaxValue", at = @At("HEAD"), cancellable = true)
    private void unlimited$getMaxValue(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(
                AttributeLimitHandler.resolveEffectiveBounds(
                        (RangedAttribute) (Object) this, this.minValue, this.maxValue
                ).max()
        );
    }

    @Inject(method = "sanitizeValue", at = @At("HEAD"), cancellable = true)
    private void unlimited$sanitizeValue(double value, CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(
                AttributeLimitHandler.sanitize(
                        (RangedAttribute) (Object) this, value, this.minValue, this.maxValue
                )
        );
    }
}
