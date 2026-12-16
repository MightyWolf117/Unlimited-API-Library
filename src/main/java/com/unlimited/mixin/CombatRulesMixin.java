package com.unlimited.mixin;

import com.unlimited.handler.CombatEngineHandler;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows {@link CombatEngineHandler} to override vanilla armor and magic/enchantment
 * damage mitigation formulas when custom formulas or uncapped modes are active.
 */
@Mixin(CombatRules.class)
public final class CombatRulesMixin {

    private CombatRulesMixin() {
    }

    @Inject(method = "getDamageAfterAbsorb", at = @At("HEAD"), cancellable = true)
    private static void unlimited$getDamageAfterAbsorb(
            LivingEntity victim,
            float damage,
            DamageSource source,
            float totalArmor,
            float armorToughness,
            CallbackInfoReturnable<Float> cir
    ) {
        float override = CombatEngineHandler.tryComputeArmorMitigation(victim, damage, source, totalArmor, armorToughness);
        if (!Float.isNaN(override)) {
            cir.setReturnValue(override);
        }
    }

    @Inject(method = "getDamageAfterMagicAbsorb", at = @At("HEAD"), cancellable = true)
    private static void unlimited$getDamageAfterMagicAbsorb(
            float damage,
            float totalMagicArmor,
            CallbackInfoReturnable<Float> cir
    ) {
        float override = CombatEngineHandler.tryComputeMagicMitigation(damage, totalMagicArmor);
        if (!Float.isNaN(override)) {
            cir.setReturnValue(override);
        }
    }
}
