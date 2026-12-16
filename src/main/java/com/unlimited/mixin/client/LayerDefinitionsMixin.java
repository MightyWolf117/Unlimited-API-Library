package com.unlimited.mixin.client;

import com.unlimited.client.handler.VisualModelHandler;
import net.minecraft.client.model.geom.LayerDefinitions;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * Allows {@link VisualModelHandler} to edit or replace existing vanilla {@link ModelLayerLocation}
 * definitions after {@link LayerDefinitions#createRoots()} constructs the base map.
 */
@Mixin(LayerDefinitions.class)
public final class LayerDefinitionsMixin {

    private LayerDefinitionsMixin() {
    }

    @Inject(method = "createRoots", at = @At("RETURN"), cancellable = true)
    private static void unlimited$applyLayerOverrides(CallbackInfoReturnable<Map<ModelLayerLocation, LayerDefinition>> cir) {
        Map<ModelLayerLocation, LayerDefinition> base = cir.getReturnValue();
        Map<ModelLayerLocation, LayerDefinition> updated = VisualModelHandler.applyVanillaLayerOverrides(base);
        if (updated != base) {
            cir.setReturnValue(updated);
        }
    }
}
