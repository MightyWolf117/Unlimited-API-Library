package com.unlimited.client.handler;

import com.unlimited.Unlimited;
import com.unlimited.client.ui.IUnlimitedSlot;
import com.unlimited.client.ui.IVisualOverlay;
import com.unlimited.engine.PrioritizedRuleRegistry;
import com.unlimited.engine.RulePriority;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.GuiLayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Client-side visual UI handler enabling full customization, replacement, and extension
 * of vanilla HUD layers, screens, container windows, widgets, frames, and tooltips.
 */
@EventBusSubscriber(modid = Unlimited.MODID, value = Dist.CLIENT)
public final class VisualUiHandler {

    private enum LayerAnchor {
        ABOVE_ALL,
        BELOW_ALL,
        ABOVE,
        BELOW
    }

    private record OverlayRegistration(LayerAnchor anchor, Identifier targetLayer, IVisualOverlay overlay) {
    }

    private static final Set<Identifier> HIDDEN_HUD_LAYERS = ConcurrentHashMap.newKeySet();
    private static final Map<Identifier, GuiLayer> HUD_REPLACEMENTS = new ConcurrentHashMap<>();
    private static final Map<Identifier, UnaryOperator<GuiLayer>> HUD_WRAPPERS = new ConcurrentHashMap<>();
    private static final List<OverlayRegistration> CUSTOM_OVERLAYS = java.util.Collections.synchronizedList(new ArrayList<>());

    private static final PrioritizedRuleRegistry<HudLayerPreRule> HUD_PRE_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<HudLayerPostRule> HUD_POST_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<ScreenOpeningRule> SCREEN_OPENING_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<ScreenInitPreRule> SCREEN_INIT_PRE_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<ScreenInitPostRule> SCREEN_INIT_POST_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<ScreenRenderPreRule> SCREEN_RENDER_PRE_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<ScreenRenderBackgroundRule> SCREEN_RENDER_BG_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<ScreenRenderForegroundRule> SCREEN_RENDER_FG_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<ScreenRenderPostRule> SCREEN_RENDER_POST_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<TooltipPreRule> TOOLTIP_PRE_RULES = new PrioritizedRuleRegistry<>();

    private VisualUiHandler() {
    }

    /** Rule executed before any HUD layer renders. */
    @FunctionalInterface
    public interface HudLayerPreRule {
        /**
         * Processes pre-render HUD layer state.
         *
         * @param event pre-layer event
         */
        void onHudLayerPre(RenderGuiLayerEvent.Pre event);
    }

    /** Rule executed after any HUD layer renders. */
    @FunctionalInterface
    public interface HudLayerPostRule {
        /**
         * Processes post-render HUD layer state.
         *
         * @param event post-layer event
         */
        void onHudLayerPost(RenderGuiLayerEvent.Post event);
    }

    /** Rule executed when a screen is about to open (can replace or cancel vanilla screens). */
    @FunctionalInterface
    public interface ScreenOpeningRule {
        /**
         * Processes screen opening.
         *
         * @param event opening event
         */
        void onScreenOpening(ScreenEvent.Opening event);
    }

    /** Rule executed before a screen initializes its widgets. */
    @FunctionalInterface
    public interface ScreenInitPreRule {
        /**
         * Processes pre-init screen state.
         *
         * @param event init pre event
         */
        void onScreenInitPre(ScreenEvent.Init.Pre event);
    }

    /** Rule executed after a screen initializes its widgets. */
    @FunctionalInterface
    public interface ScreenInitPostRule {
        /**
         * Processes post-init screen state.
         *
         * @param event init post event
         */
        void onScreenInitPost(ScreenEvent.Init.Post event);
    }

    /** Rule executed before a screen renders. */
    @FunctionalInterface
    public interface ScreenRenderPreRule {
        /**
         * Processes pre-render screen state.
         *
         * @param event render pre event
         */
        void onScreenRenderPre(ScreenEvent.Render.Pre event);
    }

    /** Rule executed after a screen's background renders and before main contents. */
    @FunctionalInterface
    public interface ScreenRenderBackgroundRule {
        /**
         * Processes screen background overlay.
         *
         * @param event background render event
         */
        void onScreenRenderBackground(ScreenEvent.Render.Background event);
    }

    /** Rule executed after a screen's main contents render and before tooltips. */
    @FunctionalInterface
    public interface ScreenRenderForegroundRule {
        /**
         * Processes screen foreground overlay.
         *
         * @param event foreground render event
         */
        void onScreenRenderForeground(ScreenEvent.Render.Foreground event);
    }

    /** Rule executed after a screen finishes rendering. */
    @FunctionalInterface
    public interface ScreenRenderPostRule {
        /**
         * Processes post-render screen state.
         *
         * @param event render post event
         */
        void onScreenRenderPost(ScreenEvent.Render.Post event);
    }

    /** Rule executed before a tooltip renders. */
    @FunctionalInterface
    public interface TooltipPreRule {
        /**
         * Processes tooltip rendering prior to drawing.
         *
         * @param event tooltip pre event
         */
        void onTooltipPre(RenderTooltipEvent.Pre event);
    }

    // =========================================================================
    // HUD Layer Editing & Registration
    // =========================================================================

    /**
     * Hides a vanilla or modded HUD layer by its identifier (see {@code VanillaGuiLayers}).
     *
     * @param layerId layer identifier to suppress
     */
    public static void hideHudLayer(Identifier layerId) {
        Objects.requireNonNull(layerId, "layerId must not be null");
        HIDDEN_HUD_LAYERS.add(layerId);
    }

    /**
     * Restores visibility for a previously hidden HUD layer.
     *
     * @param layerId layer identifier
     */
    public static void showHudLayer(Identifier layerId) {
        if (layerId != null) {
            HIDDEN_HUD_LAYERS.remove(layerId);
        }
    }

    /**
     * Replaces an existing vanilla HUD layer with a custom {@link IVisualOverlay}.
     *
     * @param vanillaLayerId target vanilla layer identifier
     * @param replacement    replacement overlay
     */
    public static void replaceVanillaHudLayer(Identifier vanillaLayerId, IVisualOverlay replacement) {
        Objects.requireNonNull(vanillaLayerId, "vanillaLayerId must not be null");
        Objects.requireNonNull(replacement, "replacement must not be null");
        HUD_REPLACEMENTS.put(vanillaLayerId, replacement.toGuiLayer());
    }

    /**
     * Wraps an existing vanilla HUD layer (for example, to offset, scale, or decorate it).
     *
     * @param vanillaLayerId target vanilla layer identifier
     * @param wrapper        wrapper operator receiving the original {@link GuiLayer}
     */
    public static void wrapVanillaHudLayer(Identifier vanillaLayerId, UnaryOperator<GuiLayer> wrapper) {
        Objects.requireNonNull(vanillaLayerId, "vanillaLayerId must not be null");
        Objects.requireNonNull(wrapper, "wrapper must not be null");
        HUD_WRAPPERS.put(vanillaLayerId, wrapper);
    }

    /**
     * Registers a custom overlay rendered above all other HUD layers.
     *
     * @param overlay custom overlay
     */
    public static void registerOverlayAboveAll(IVisualOverlay overlay) {
        Objects.requireNonNull(overlay, "overlay must not be null");
        CUSTOM_OVERLAYS.add(new OverlayRegistration(LayerAnchor.ABOVE_ALL, null, overlay));
    }

    /**
     * Registers a custom overlay rendered below all other HUD layers.
     *
     * @param overlay custom overlay
     */
    public static void registerOverlayBelowAll(IVisualOverlay overlay) {
        Objects.requireNonNull(overlay, "overlay must not be null");
        CUSTOM_OVERLAYS.add(new OverlayRegistration(LayerAnchor.BELOW_ALL, null, overlay));
    }

    /**
     * Registers a custom overlay immediately above {@code targetLayer}.
     *
     * @param targetLayer anchor layer id
     * @param overlay     custom overlay
     */
    public static void registerOverlayAbove(Identifier targetLayer, IVisualOverlay overlay) {
        Objects.requireNonNull(targetLayer, "targetLayer must not be null");
        Objects.requireNonNull(overlay, "overlay must not be null");
        CUSTOM_OVERLAYS.add(new OverlayRegistration(LayerAnchor.ABOVE, targetLayer, overlay));
    }

    /**
     * Registers a custom overlay immediately below {@code targetLayer}.
     *
     * @param targetLayer anchor layer id
     * @param overlay     custom overlay
     */
    public static void registerOverlayBelow(Identifier targetLayer, IVisualOverlay overlay) {
        Objects.requireNonNull(targetLayer, "targetLayer must not be null");
        Objects.requireNonNull(overlay, "overlay must not be null");
        CUSTOM_OVERLAYS.add(new OverlayRegistration(LayerAnchor.BELOW, targetLayer, overlay));
    }

    /**
     * Registers a HUD pre-render rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerHudPreRule(Identifier id, int priority, HudLayerPreRule rule) {
        HUD_PRE_RULES.register(id, priority, rule);
    }

    /**
     * Registers a HUD post-render rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerHudPostRule(Identifier id, int priority, HudLayerPostRule rule) {
        HUD_POST_RULES.register(id, priority, rule);
    }

    // =========================================================================
    // Screen & Window Editing Registration
    // =========================================================================

    /**
     * Registers a screen replacement rule intercepting vanilla or modded screens matching {@code matcher}.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param matcher  predicate matching the screen to replace
     * @param factory  factory producing the replacement {@link Screen}
     */
    public static void registerScreenReplacement(
            Identifier id,
            int priority,
            Predicate<Screen> matcher,
            Function<Screen, Screen> factory
    ) {
        Objects.requireNonNull(matcher, "matcher must not be null");
        Objects.requireNonNull(factory, "factory must not be null");
        SCREEN_OPENING_RULES.register(id, priority, event -> {
            Screen target = event.getNewScreen();
            if (target != null && matcher.test(target)) {
                Screen replacement = factory.apply(target);
                if (replacement != null) {
                    event.setNewScreen(replacement);
                }
            }
        });
    }

    /**
     * Registers a screen-opening rule with {@link RulePriority#NORMAL}.
     *
     * @param id   rule id
     * @param rule rule implementation
     */
    public static void registerScreenOpeningRule(Identifier id, ScreenOpeningRule rule) {
        SCREEN_OPENING_RULES.register(id, rule);
    }

    /**
     * Registers a screen-opening rule with explicit priority.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerScreenOpeningRule(Identifier id, int priority, ScreenOpeningRule rule) {
        SCREEN_OPENING_RULES.register(id, priority, rule);
    }

    /**
     * Registers a pre-init screen rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerScreenInitPreRule(Identifier id, int priority, ScreenInitPreRule rule) {
        SCREEN_INIT_PRE_RULES.register(id, priority, rule);
    }

    /**
     * Registers a post-init screen rule to edit/add/remove widgets on any screen.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerScreenInitPostRule(Identifier id, int priority, ScreenInitPostRule rule) {
        SCREEN_INIT_POST_RULES.register(id, priority, rule);
    }

    /**
     * Registers a pre-render screen rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerScreenRenderPreRule(Identifier id, int priority, ScreenRenderPreRule rule) {
        SCREEN_RENDER_PRE_RULES.register(id, priority, rule);
    }

    /**
     * Registers a screen background-layer render rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerScreenRenderBackgroundRule(Identifier id, int priority, ScreenRenderBackgroundRule rule) {
        SCREEN_RENDER_BG_RULES.register(id, priority, rule);
    }

    /**
     * Registers a screen foreground-layer render rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerScreenRenderForegroundRule(Identifier id, int priority, ScreenRenderForegroundRule rule) {
        SCREEN_RENDER_FG_RULES.register(id, priority, rule);
    }

    /**
     * Registers a post-render screen rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerScreenRenderPostRule(Identifier id, int priority, ScreenRenderPostRule rule) {
        SCREEN_RENDER_POST_RULES.register(id, priority, rule);
    }

    /**
     * Registers a tooltip pre-render rule.
     *
     * @param id       rule id
     * @param priority execution priority
     * @param rule     rule implementation
     */
    public static void registerTooltipPreRule(Identifier id, int priority, TooltipPreRule rule) {
        TOOLTIP_PRE_RULES.register(id, priority, rule);
    }

    /**
     * Relocates a container {@link Slot} on the client, remembering its original position
     * for clean restoration when the custom window closes.
     *
     * @param slot target menu slot
     * @param x    new container-local X coordinate
     * @param y    new container-local Y coordinate
     */
    public static void setSlotPosition(Slot slot, int x, int y) {
        if (slot instanceof IUnlimitedSlot unlimitedSlot) {
            unlimitedSlot.unlimited$setPosition(x, y);
        }
    }

    /**
     * Restores all slots in {@code menu} back to their original vanilla coordinates.
     *
     * @param menu target container menu
     */
    public static void restoreSlotPositions(AbstractContainerMenu menu) {
        if (menu == null) {
            return;
        }
        for (Slot slot : menu.slots) {
            if (slot instanceof IUnlimitedSlot unlimitedSlot) {
                unlimitedSlot.unlimited$restorePosition();
            }
        }
    }

    /**
     * Clears all visual UI rules, hidden layer flags, and custom overlays.
     */
    public static void clearAll() {
        HIDDEN_HUD_LAYERS.clear();
        HUD_REPLACEMENTS.clear();
        HUD_WRAPPERS.clear();
        CUSTOM_OVERLAYS.clear();
        HUD_PRE_RULES.clear();
        HUD_POST_RULES.clear();
        SCREEN_OPENING_RULES.clear();
        SCREEN_INIT_PRE_RULES.clear();
        SCREEN_INIT_POST_RULES.clear();
        SCREEN_RENDER_PRE_RULES.clear();
        SCREEN_RENDER_BG_RULES.clear();
        SCREEN_RENDER_FG_RULES.clear();
        SCREEN_RENDER_POST_RULES.clear();
        TOOLTIP_PRE_RULES.clear();
    }

    // =========================================================================
    // Mod & Game Bus Listeners
    // =========================================================================

    /**
     * Mod-bus listener applying HUD layer replacements, wrappers, and custom {@link IVisualOverlay}s.
     *
     * @param event register GUI layers event
     */
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        HUD_REPLACEMENTS.forEach(event::replaceLayer);
        HUD_WRAPPERS.forEach(event::wrapLayer);

        List<OverlayRegistration> snapshot;
        synchronized (CUSTOM_OVERLAYS) {
            snapshot = List.copyOf(CUSTOM_OVERLAYS);
        }
        for (OverlayRegistration reg : snapshot) {
            GuiLayer layer = reg.overlay().toGuiLayer();
            Identifier id = reg.overlay().getOverlayId();
            switch (reg.anchor()) {
                case ABOVE_ALL -> event.registerAboveAll(id, layer);
                case BELOW_ALL -> event.registerBelowAll(id, layer);
                case ABOVE -> event.registerAbove(reg.targetLayer(), id, layer);
                case BELOW -> event.registerBelow(reg.targetLayer(), id, layer);
            }
        }
    }

    /**
     * Suppresses hidden vanilla HUD layers and dispatches {@link HudLayerPreRule}s.
     *
     * @param event pre-render HUD layer event
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderGuiLayerPre(RenderGuiLayerEvent.Pre event) {
        if (HIDDEN_HUD_LAYERS.contains(event.getName())) {
            event.setCanceled(true);
            return;
        }
        HUD_PRE_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onHudLayerPre(event));
    }

    /**
     * Dispatches {@link HudLayerPostRule}s.
     *
     * @param event post-render HUD layer event
     */
    @SubscribeEvent
    public static void onRenderGuiLayerPost(RenderGuiLayerEvent.Post event) {
        HUD_POST_RULES.forEach(rule -> rule.onHudLayerPost(event));
    }

    /**
     * Dispatches {@link ScreenOpeningRule}s.
     *
     * @param event screen opening event
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onScreenOpening(ScreenEvent.Opening event) {
        SCREEN_OPENING_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onScreenOpening(event));
    }

    /**
     * Dispatches {@link ScreenInitPreRule}s.
     *
     * @param event screen init pre event
     */
    @SubscribeEvent
    public static void onScreenInitPre(ScreenEvent.Init.Pre event) {
        SCREEN_INIT_PRE_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onScreenInitPre(event));
    }

    /**
     * Dispatches {@link ScreenInitPostRule}s.
     *
     * @param event screen init post event
     */
    @SubscribeEvent
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        SCREEN_INIT_POST_RULES.forEach(rule -> rule.onScreenInitPost(event));
    }

    /**
     * Dispatches {@link ScreenRenderPreRule}s.
     *
     * @param event screen render pre event
     */
    @SubscribeEvent
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        SCREEN_RENDER_PRE_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onScreenRenderPre(event));
    }

    /**
     * Dispatches {@link ScreenRenderBackgroundRule}s.
     *
     * @param event screen background render event
     */
    @SubscribeEvent
    public static void onScreenRenderBackground(ScreenEvent.Render.Background event) {
        SCREEN_RENDER_BG_RULES.forEach(rule -> rule.onScreenRenderBackground(event));
    }

    /**
     * Dispatches {@link ScreenRenderForegroundRule}s.
     *
     * @param event screen foreground render event
     */
    @SubscribeEvent
    public static void onScreenRenderForeground(ScreenEvent.Render.Foreground event) {
        SCREEN_RENDER_FG_RULES.forEach(rule -> rule.onScreenRenderForeground(event));
    }

    /**
     * Dispatches {@link ScreenRenderPostRule}s.
     *
     * @param event screen render post event
     */
    @SubscribeEvent
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        SCREEN_RENDER_POST_RULES.forEach(rule -> rule.onScreenRenderPost(event));
    }

    /**
     * Dispatches {@link TooltipPreRule}s.
     *
     * @param event tooltip pre event
     */
    @SubscribeEvent
    public static void onRenderTooltipPre(RenderTooltipEvent.Pre event) {
        TOOLTIP_PRE_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onTooltipPre(event));
    }
}
