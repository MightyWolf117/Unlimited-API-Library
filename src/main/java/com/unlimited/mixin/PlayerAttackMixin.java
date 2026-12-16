package com.unlimited.mixin;

import com.unlimited.handler.CombatEngineHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Integrates {@link CombatEngineHandler} into {@link Player#attack(Entity)} so custom
 * offensive scaling and zero-base-attack hits execute cleanly through vanilla combat.
 */
@Mixin(Player.class)
public abstract class PlayerAttackMixin {

    /** Mixin class constructor (not instantiated directly). */
    protected PlayerAttackMixin() {
    }

    @ModifyVariable(method = "attack", at = @At(value = "STORE", ordinal = 0), ordinal = 0)
    private float unlimited$modifyBaseAttackDamage(float baseDamage, Entity target) {
        return CombatEngineHandler.resolvePlayerBaseAttackDamage((Player) (Object) this, target, baseDamage);
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void unlimited$cleanupZeroDamageBridge(Entity target, CallbackInfo ci) {
        CombatEngineHandler.clearZeroDamageBridge();
    }
}
