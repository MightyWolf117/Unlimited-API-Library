package com.unlimited.handler;

import com.unlimited.Unlimited;
import com.unlimited.engine.PrioritizedRuleRegistry;
import com.unlimited.engine.RulePriority;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

/**
 * Central interaction handler enabling mods to intercept, override, or extend
 * player-entity attacks, right-click interactions, item usage, and XP gain rules.
 */
@EventBusSubscriber(modid = Unlimited.MODID)
public final class InteractionHandler {

    private static final PrioritizedRuleRegistry<AttackEntityRule> ATTACK_ENTITY_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<EntityInteractRule> ENTITY_INTERACT_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<RightClickItemRule> RIGHT_CLICK_ITEM_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<RightClickBlockRule> RIGHT_CLICK_BLOCK_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<ItemUseFinishRule> ITEM_USE_FINISH_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<XpGainRule> XP_GAIN_RULES = new PrioritizedRuleRegistry<>();

    private InteractionHandler() {
    }

    /** Rule invoked when a player attempts to attack an entity. */
    @FunctionalInterface
    public interface AttackEntityRule {
        /**
         * Processes a player attack attempt.
         *
         * @param event attack entity event
         */
        void onAttackEntity(AttackEntityEvent event);
    }

    /** Rule invoked when a player right-clicks an entity. */
    @FunctionalInterface
    public interface EntityInteractRule {
        /**
         * Processes a player entity interaction.
         *
         * @param event entity interact event
         */
        void onEntityInteract(PlayerInteractEvent.EntityInteract event);
    }

    /** Rule invoked when a player right-clicks an item in hand. */
    @FunctionalInterface
    public interface RightClickItemRule {
        /**
         * Processes a right-click item interaction.
         *
         * @param event right-click item event
         */
        void onRightClickItem(PlayerInteractEvent.RightClickItem event);
    }

    /** Rule invoked when a player right-clicks a block. */
    @FunctionalInterface
    public interface RightClickBlockRule {
        /**
         * Processes a right-click block interaction.
         *
         * @param event right-click block event
         */
        void onRightClickBlock(PlayerInteractEvent.RightClickBlock event);
    }

    /** Rule invoked when a living entity finishes using an item. */
    @FunctionalInterface
    public interface ItemUseFinishRule {
        /**
         * Processes item use completion.
         *
         * @param event item use finish event
         */
        void onItemUseFinish(LivingEntityUseItemEvent.Finish event);
    }

    /** Rule invoked when a player's experience points change. */
    @FunctionalInterface
    public interface XpGainRule {
        /**
         * Processes experience point changes.
         *
         * @param event XP change event
         */
        void onXpChange(PlayerXpEvent.XpChange event);
    }

    // =========================================================================
    // Registration API
    // =========================================================================

    /**
     * Registers an attack-entity rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerAttackEntityRule(Identifier id, AttackEntityRule rule) {
        ATTACK_ENTITY_RULES.register(id, rule);
    }

    /**
     * Registers an attack-entity rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerAttackEntityRule(Identifier id, int priority, AttackEntityRule rule) {
        ATTACK_ENTITY_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters an attack-entity rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterAttackEntityRule(Identifier id) {
        return ATTACK_ENTITY_RULES.unregister(id);
    }

    /**
     * Registers an entity-interaction rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerEntityInteractRule(Identifier id, EntityInteractRule rule) {
        ENTITY_INTERACT_RULES.register(id, rule);
    }

    /**
     * Registers an entity-interaction rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerEntityInteractRule(Identifier id, int priority, EntityInteractRule rule) {
        ENTITY_INTERACT_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters an entity-interaction rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterEntityInteractRule(Identifier id) {
        return ENTITY_INTERACT_RULES.unregister(id);
    }

    /**
     * Registers a right-click-item rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerRightClickItemRule(Identifier id, RightClickItemRule rule) {
        RIGHT_CLICK_ITEM_RULES.register(id, rule);
    }

    /**
     * Registers a right-click-item rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerRightClickItemRule(Identifier id, int priority, RightClickItemRule rule) {
        RIGHT_CLICK_ITEM_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a right-click-item rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterRightClickItemRule(Identifier id) {
        return RIGHT_CLICK_ITEM_RULES.unregister(id);
    }

    /**
     * Registers a right-click-block rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerRightClickBlockRule(Identifier id, RightClickBlockRule rule) {
        RIGHT_CLICK_BLOCK_RULES.register(id, rule);
    }

    /**
     * Registers a right-click-block rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerRightClickBlockRule(Identifier id, int priority, RightClickBlockRule rule) {
        RIGHT_CLICK_BLOCK_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a right-click-block rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterRightClickBlockRule(Identifier id) {
        return RIGHT_CLICK_BLOCK_RULES.unregister(id);
    }

    /**
     * Registers an item-use-finish rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerItemUseFinishRule(Identifier id, ItemUseFinishRule rule) {
        ITEM_USE_FINISH_RULES.register(id, rule);
    }

    /**
     * Registers an item-use-finish rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerItemUseFinishRule(Identifier id, int priority, ItemUseFinishRule rule) {
        ITEM_USE_FINISH_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters an item-use-finish rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterItemUseFinishRule(Identifier id) {
        return ITEM_USE_FINISH_RULES.unregister(id);
    }

    /**
     * Registers an XP gain rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerXpGainRule(Identifier id, XpGainRule rule) {
        XP_GAIN_RULES.register(id, rule);
    }

    /**
     * Registers an XP gain rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerXpGainRule(Identifier id, int priority, XpGainRule rule) {
        XP_GAIN_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters an XP gain rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterXpGainRule(Identifier id) {
        return XP_GAIN_RULES.unregister(id);
    }

    /**
     * Clears all registered interaction rules.
     */
    public static void clearAll() {
        ATTACK_ENTITY_RULES.clear();
        ENTITY_INTERACT_RULES.clear();
        RIGHT_CLICK_ITEM_RULES.clear();
        RIGHT_CLICK_BLOCK_RULES.clear();
        ITEM_USE_FINISH_RULES.clear();
        XP_GAIN_RULES.clear();
    }

    // =========================================================================
    // Event Dispatchers
    // =========================================================================

    /**
     * NeoForge listener dispatching {@link AttackEntityRule}s.
     *
     * @param event attack entity event
     */
    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        ATTACK_ENTITY_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onAttackEntity(event));
    }

    /**
     * NeoForge listener dispatching {@link EntityInteractRule}s.
     *
     * @param event entity interact event
     */
    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        ENTITY_INTERACT_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onEntityInteract(event));
    }

    /**
     * NeoForge listener dispatching {@link RightClickItemRule}s.
     *
     * @param event right-click item event
     */
    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        RIGHT_CLICK_ITEM_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onRightClickItem(event));
    }

    /**
     * NeoForge listener dispatching {@link RightClickBlockRule}s.
     *
     * @param event right-click block event
     */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        RIGHT_CLICK_BLOCK_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onRightClickBlock(event));
    }

    /**
     * NeoForge listener dispatching {@link ItemUseFinishRule}s.
     *
     * @param event item use finish event
     */
    @SubscribeEvent
    public static void onItemUseFinish(LivingEntityUseItemEvent.Finish event) {
        ITEM_USE_FINISH_RULES.forEach(rule -> rule.onItemUseFinish(event));
    }

    /**
     * NeoForge listener dispatching {@link XpGainRule}s.
     *
     * @param event XP change event
     */
    @SubscribeEvent
    public static void onXpChange(PlayerXpEvent.XpChange event) {
        XP_GAIN_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onXpChange(event));
    }
}
