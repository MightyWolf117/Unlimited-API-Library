package com.unlimited.client.modifier;

import com.unlimited.client.handler.VisualModelHandler;
import com.unlimited.client.model.IVisualModel;
import com.unlimited.engine.RulePriority;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshTransformer;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * Client-side ergonomic helper for binding entity model modifications (layer edits,
 * mesh scaling/transforms, render layers, and living render hooks) to {@link VisualModelHandler}.
 */
public final class EntityModelModifier {

    private EntityModelModifier() {
    }

    /**
     * Scales an existing vanilla or modded entity model layer uniformly.
     *
     * @param location target {@link ModelLayerLocation}
     * @param scale    uniform scale factor
     */
    public static void scaleLayer(ModelLayerLocation location, float scale) {
        Objects.requireNonNull(location, "location must not be null");
        VisualModelHandler.transformVanillaLayer(location, MeshTransformer.scaling(scale));
    }

    /**
     * Applies a {@link MeshTransformer} to an existing entity model layer.
     *
     * @param location    target {@link ModelLayerLocation}
     * @param transformer mesh transformer
     */
    public static void transformLayer(ModelLayerLocation location, MeshTransformer transformer) {
        VisualModelHandler.transformVanillaLayer(location, transformer);
    }

    /**
     * Edits or replaces an existing entity model layer definition.
     *
     * @param location target {@link ModelLayerLocation}
     * @param editor   definition transformer
     */
    public static void editLayer(ModelLayerLocation location, UnaryOperator<LayerDefinition> editor) {
        VisualModelHandler.editVanillaLayer(location, editor);
    }

    /**
     * Registers a brand new {@link IVisualModel}.
     *
     * @param model custom model contract
     */
    public static void registerModel(IVisualModel model) {
        VisualModelHandler.registerModel(model);
    }

    /**
     * Registers a callback to attach additional render layers onto entity/player renderers.
     *
     * @param id   unique rule identifier
     * @param rule add-layers callback
     */
    public static void addRenderLayers(Identifier id, Consumer<EntityRenderersEvent.AddLayers> rule) {
        VisualModelHandler.registerAddLayersRule(id, rule);
    }

    /**
     * Registers a pre-render living entity hook (for visual scaling, tinting, or pose overrides).
     *
     * @param id   unique rule identifier
     * @param rule pre-render rule
     */
    public static void onLivingRenderPre(Identifier id, VisualModelHandler.LivingRenderPreRule rule) {
        VisualModelHandler.registerLivingRenderPreRule(id, RulePriority.NORMAL, rule);
    }

    /**
     * Registers a post-render living entity hook.
     *
     * @param id   unique rule identifier
     * @param rule post-render rule
     */
    public static void onLivingRenderPost(Identifier id, VisualModelHandler.LivingRenderPostRule rule) {
        VisualModelHandler.registerLivingRenderPostRule(id, RulePriority.NORMAL, rule);
    }
}
