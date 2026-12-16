package com.unlimited.client.handler;

import com.unlimited.Unlimited;
import com.unlimited.client.model.IVisualModel;
import com.unlimited.engine.PrioritizedRuleRegistry;
import com.unlimited.engine.RulePriority;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshTransformer;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Client-side model and renderer handler allowing mods to register new entity/block models
 * as well as edit, transform, or replace existing vanilla {@link LayerDefinition}s and baked models.
 */
@EventBusSubscriber(modid = Unlimited.MODID, value = Dist.CLIENT)
public final class VisualModelHandler {

    private static final Map<ModelLayerLocation, Supplier<LayerDefinition>> CUSTOM_LAYER_DEFINITIONS =
            new ConcurrentHashMap<>();
    private static final Map<ModelLayerLocation, UnaryOperator<LayerDefinition>> VANILLA_LAYER_EDITORS =
            new ConcurrentHashMap<>();

    private static final PrioritizedRuleRegistry<Consumer<EntityRenderersEvent.RegisterRenderers>> RENDERER_RULES =
            new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<Consumer<EntityRenderersEvent.AddLayers>> ADD_LAYERS_RULES =
            new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<Consumer<ModelEvent.ModifyBakingResult>> BAKED_MODEL_RULES =
            new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<LivingRenderPreRule> LIVING_RENDER_PRE_RULES =
            new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<LivingRenderPostRule> LIVING_RENDER_POST_RULES =
            new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<PlayerRenderPreRule> PLAYER_RENDER_PRE_RULES =
            new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<PlayerRenderPostRule> PLAYER_RENDER_POST_RULES =
            new PrioritizedRuleRegistry<>();

    private VisualModelHandler() {
    }

    /** Rule executed before a living entity renders. */
    @FunctionalInterface
    public interface LivingRenderPreRule {
        /**
         * Processes pre-render living entity state.
         *
         * @param event pre-render event
         */
        void onLivingRenderPre(RenderLivingEvent.Pre<?, ?, ?> event);
    }

    /** Rule executed after a living entity renders. */
    @FunctionalInterface
    public interface LivingRenderPostRule {
        /**
         * Processes post-render living entity state.
         *
         * @param event post-render event
         */
        void onLivingRenderPost(RenderLivingEvent.Post<?, ?, ?> event);
    }

    /** Rule executed before a player/avatar renders. */
    @FunctionalInterface
    public interface PlayerRenderPreRule {
        /**
         * Processes pre-render player state.
         *
         * @param event pre-render player event
         */
        void onPlayerRenderPre(RenderPlayerEvent.Pre<?> event);
    }

    /** Rule executed after a player/avatar renders. */
    @FunctionalInterface
    public interface PlayerRenderPostRule {
        /**
         * Processes post-render player state.
         *
         * @param event post-render player event
         */
        void onPlayerRenderPost(RenderPlayerEvent.Post<?> event);
    }

    // =========================================================================
    // Registration API
    // =========================================================================

    /**
     * Registers a new {@link IVisualModel} layer definition.
     *
     * @param model custom model contract
     */
    public static void registerModel(IVisualModel model) {
        Objects.requireNonNull(model, "model must not be null");
        registerLayerDefinition(model.getLayerLocation(), model::createLayerDefinition);
    }

    /**
     * Registers a new {@link ModelLayerLocation} definition supplier.
     *
     * @param location layer location
     * @param supplier definition supplier
     */
    public static void registerLayerDefinition(ModelLayerLocation location, Supplier<LayerDefinition> supplier) {
        Objects.requireNonNull(location, "location must not be null");
        Objects.requireNonNull(supplier, "supplier must not be null");
        CUSTOM_LAYER_DEFINITIONS.put(location, supplier);
    }

    /**
     * Edits or replaces an existing vanilla (or registered) {@link LayerDefinition} safely
     * without triggering {@code ImmutableMap.Builder} duplicate-key exceptions.
     *
     * @param location target {@link ModelLayerLocation} (for example {@code ModelLayers.PLAYER})
     * @param editor   operator receiving the existing definition and returning the edited/new one
     */
    public static void editVanillaLayer(ModelLayerLocation location, UnaryOperator<LayerDefinition> editor) {
        Objects.requireNonNull(location, "location must not be null");
        Objects.requireNonNull(editor, "editor must not be null");
        VANILLA_LAYER_EDITORS.merge(location, editor, (first, second) -> def -> second.apply(first.apply(def)));
    }

    /**
     * Applies a {@link MeshTransformer} (such as scaling or offset) to an existing vanilla model layer.
     *
     * @param location    target {@link ModelLayerLocation}
     * @param transformer mesh transformer
     */
    public static void transformVanillaLayer(ModelLayerLocation location, MeshTransformer transformer) {
        Objects.requireNonNull(transformer, "transformer must not be null");
        editVanillaLayer(location, def -> def != null ? def.apply(transformer) : null);
    }

    /**
     * Registers a rule to register or override entity/block-entity renderers.
     *
     * @param id   rule id
     * @param rule callback
     */
    public static void registerEntityRendererRule(Identifier id, Consumer<EntityRenderersEvent.RegisterRenderers> rule) {
        RENDERER_RULES.register(id, RulePriority.NORMAL, rule);
    }

    /**
     * Registers a rule to add render layers to existing entity/player renderers.
     *
     * @param id   rule id
     * @param rule callback
     */
    public static void registerAddLayersRule(Identifier id, Consumer<EntityRenderersEvent.AddLayers> rule) {
        ADD_LAYERS_RULES.register(id, RulePriority.NORMAL, rule);
    }

    /**
     * Registers a rule to modify or replace baked block/item models.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     callback
     */
    public static void registerBakedModelRule(Identifier id, int priority, Consumer<ModelEvent.ModifyBakingResult> rule) {
        BAKED_MODEL_RULES.register(id, priority, rule);
    }

    /**
     * Registers a living entity pre-render rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerLivingRenderPreRule(Identifier id, int priority, LivingRenderPreRule rule) {
        LIVING_RENDER_PRE_RULES.register(id, priority, rule);
    }

    /**
     * Registers a living entity post-render rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerLivingRenderPostRule(Identifier id, int priority, LivingRenderPostRule rule) {
        LIVING_RENDER_POST_RULES.register(id, priority, rule);
    }

    /**
     * Registers a player pre-render rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerPlayerRenderPreRule(Identifier id, int priority, PlayerRenderPreRule rule) {
        PLAYER_RENDER_PRE_RULES.register(id, priority, rule);
    }

    /**
     * Registers a player post-render rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerPlayerRenderPostRule(Identifier id, int priority, PlayerRenderPostRule rule) {
        PLAYER_RENDER_POST_RULES.register(id, priority, rule);
    }

    /**
     * Clears all registered model editors, custom layer definitions, and render rules.
     */
    public static void clearAll() {
        CUSTOM_LAYER_DEFINITIONS.clear();
        VANILLA_LAYER_EDITORS.clear();
        RENDERER_RULES.clear();
        ADD_LAYERS_RULES.clear();
        BAKED_MODEL_RULES.clear();
        LIVING_RENDER_PRE_RULES.clear();
        LIVING_RENDER_POST_RULES.clear();
        PLAYER_RENDER_PRE_RULES.clear();
        PLAYER_RENDER_POST_RULES.clear();
    }

    // =========================================================================
    // Mixin & Event Hooks
    // =========================================================================

    /**
     * Applies registered {@link #editVanillaLayer} overrides onto the baked {@code LayerDefinitions} map.
     *
     * @param baseDefinitions map returned by {@code LayerDefinitions.createRoots()}
     * @return unmodified map if no overrides exist, or an updated immutable copy
     */
    public static Map<ModelLayerLocation, LayerDefinition> applyVanillaLayerOverrides(
            Map<ModelLayerLocation, LayerDefinition> baseDefinitions
    ) {
        if (VANILLA_LAYER_EDITORS.isEmpty()) {
            return baseDefinitions;
        }
        Map<ModelLayerLocation, LayerDefinition> mutable = new LinkedHashMap<>(baseDefinitions);
        VANILLA_LAYER_EDITORS.forEach((location, editor) -> {
            LayerDefinition updated = editor.apply(mutable.get(location));
            if (updated != null) {
                mutable.put(location, updated);
            }
        });
        return Map.copyOf(mutable);
    }

    /**
     * Mod-bus listener registering custom model layer definitions.
     *
     * @param event layer registration event
     */
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        CUSTOM_LAYER_DEFINITIONS.forEach(event::registerLayerDefinition);
    }

    /**
     * Mod-bus listener dispatching entity renderer rules.
     *
     * @param event renderer registration event
     */
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        RENDERER_RULES.forEach(rule -> rule.accept(event));
    }

    /**
     * Mod-bus listener dispatching add-layers rules.
     *
     * @param event add layers event
     */
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        ADD_LAYERS_RULES.forEach(rule -> rule.accept(event));
    }

    /**
     * Mod-bus listener dispatching baked model modification rules.
     *
     * @param event modify baking result event
     */
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        BAKED_MODEL_RULES.forEach(rule -> rule.accept(event));
    }

    /**
     * Game-bus listener dispatching {@link LivingRenderPreRule}s.
     *
     * @param event living render pre event
     */
    @SubscribeEvent
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?, ?> event) {
        LIVING_RENDER_PRE_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onLivingRenderPre(event));
    }

    /**
     * Game-bus listener dispatching {@link LivingRenderPostRule}s.
     *
     * @param event living render post event
     */
    @SubscribeEvent
    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?, ?> event) {
        LIVING_RENDER_POST_RULES.forEach(rule -> rule.onLivingRenderPost(event));
    }

    /**
     * Game-bus listener dispatching {@link PlayerRenderPreRule}s.
     *
     * @param event player render pre event
     */
    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre<?> event) {
        PLAYER_RENDER_PRE_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onPlayerRenderPre(event));
    }

    /**
     * Game-bus listener dispatching {@link PlayerRenderPostRule}s.
     *
     * @param event player render post event
     */
    @SubscribeEvent
    public static void onRenderPlayerPost(RenderPlayerEvent.Post<?> event) {
        PLAYER_RENDER_POST_RULES.forEach(rule -> rule.onPlayerRenderPost(event));
    }
}
