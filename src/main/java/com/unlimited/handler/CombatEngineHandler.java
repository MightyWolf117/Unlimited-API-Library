package com.unlimited.handler;

import com.unlimited.Unlimited;
import com.unlimited.engine.EnginePolicy;
import com.unlimited.engine.PrioritizedRuleRegistry;
import com.unlimited.engine.RulePriority;
import net.minecraft.resources.Identifier;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/**
 * Central combat and damage engine handler for Unlimited.
 * <p>
 * Takes control over vanilla combat limits and exposes prioritized rule pipelines for:
 * <ul>
 *     <li>Player base attack damage (including zero-damage attack bypass)</li>
 *     <li>Armor and magic/enchantment mitigation formulas (bypassing vanilla's 80% cap)</li>
 *     <li>Incoming damage &amp; invulnerability ticks</li>
 *     <li>Critical hit overrides</li>
 *     <li>Pre-health damage mitigation with full {@code DamageContainer} access</li>
 *     <li>Post-damage reactions, knockback, and healing</li>
 * </ul>
 */
@EventBusSubscriber(modid = Unlimited.MODID)
public final class CombatEngineHandler {

    private static final float ZERO_DAMAGE_EPSILON = 1.0E-4F;
    private static final ThreadLocal<Boolean> ZERO_DAMAGE_BRIDGE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final PrioritizedRuleRegistry<PlayerAttackDamageRule> PLAYER_ATTACK_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<IncomingDamageRule> INCOMING_DAMAGE_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<CriticalHitRule> CRITICAL_HIT_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<DamageMitigationRule> DAMAGE_MITIGATION_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<PostDamageRule> POST_DAMAGE_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<KnockbackRule> KNOCKBACK_RULES = new PrioritizedRuleRegistry<>();
    private static final PrioritizedRuleRegistry<HealRule> HEAL_RULES = new PrioritizedRuleRegistry<>();

    private static volatile ArmorMitigationFormula armorMitigationFormula;
    private static volatile MagicMitigationFormula magicMitigationFormula;

    private CombatEngineHandler() {
    }

    /** Rule adjusting or replacing a player's base melee attack damage before enchants and crits. */
    @FunctionalInterface
    public interface PlayerAttackDamageRule {
        /**
         * Computes adjusted base attack damage.
         *
         * @param attacker      attacking player
         * @param target        attacked entity
         * @param currentDamage current base damage
         * @return updated base damage
         */
        float modifyBaseDamage(Player attacker, Entity target, float currentDamage);
    }

    /** Custom formula overriding vanilla's {@code CombatRules.getDamageAfterAbsorb}. */
    @FunctionalInterface
    public interface ArmorMitigationFormula {
        /**
         * Computes remaining damage after armor and toughness mitigation.
         *
         * @param victim         entity taking damage
         * @param damage         incoming damage
         * @param source         damage source
         * @param totalArmor     entity armor value (uncapped by Unlimited)
         * @param armorToughness entity toughness value (uncapped by Unlimited)
         * @return post-armor damage
         */
        float computeDamageAfterArmor(LivingEntity victim, float damage, DamageSource source, float totalArmor, float armorToughness);
    }

    /** Custom formula overriding vanilla's {@code CombatRules.getDamageAfterMagicAbsorb}. */
    @FunctionalInterface
    public interface MagicMitigationFormula {
        /**
         * Computes remaining damage after enchantment/magic protection mitigation.
         *
         * @param damage          incoming damage
         * @param totalMagicArmor total protection points
         * @return post-magic damage
         */
        float computeDamageAfterMagic(float damage, float totalMagicArmor);
    }

    /** Rule executed during {@link LivingIncomingDamageEvent}. */
    @FunctionalInterface
    public interface IncomingDamageRule {
        /**
         * Processes incoming damage prior to shield and armor mitigation.
         *
         * @param event incoming damage event
         */
        void onIncomingDamage(LivingIncomingDamageEvent event);
    }

    /** Rule executed during {@link CriticalHitEvent}. */
    @FunctionalInterface
    public interface CriticalHitRule {
        /**
         * Evaluates or overrides critical hit state and multiplier.
         *
         * @param event critical hit event
         */
        void onCriticalHit(CriticalHitEvent event);
    }

    /** Rule executed during {@link LivingDamageEvent.Pre}. */
    @FunctionalInterface
    public interface DamageMitigationRule {
        /**
         * Modifies damage or reduction containers before health/absorption subtraction.
         *
         * @param event pre-damage event
         */
        void onDamageMitigation(LivingDamageEvent.Pre event);
    }

    /** Rule executed during {@link LivingDamageEvent.Post}. */
    @FunctionalInterface
    public interface PostDamageRule {
        /**
         * Reacts to damage actually inflicted on an entity.
         *
         * @param event post-damage event
         */
        void onPostDamage(LivingDamageEvent.Post event);
    }

    /** Rule executed during {@link LivingKnockBackEvent}. */
    @FunctionalInterface
    public interface KnockbackRule {
        /**
         * Modifies or cancels knockback applied to an entity.
         *
         * @param event knockback event
         */
        void onKnockback(LivingKnockBackEvent event);
    }

    /** Rule executed during {@link LivingHealEvent}. */
    @FunctionalInterface
    public interface HealRule {
        /**
         * Modifies or cancels healing applied to an entity.
         *
         * @param event heal event
         */
        void onHeal(LivingHealEvent event);
    }

    // =========================================================================
    // Registration API
    // =========================================================================

    /**
     * Registers a player base attack damage rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerPlayerAttackRule(Identifier id, PlayerAttackDamageRule rule) {
        PLAYER_ATTACK_RULES.register(id, rule);
    }

    /**
     * Registers a player base attack damage rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerPlayerAttackRule(Identifier id, int priority, PlayerAttackDamageRule rule) {
        PLAYER_ATTACK_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a player base attack damage rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterPlayerAttackRule(Identifier id) {
        return PLAYER_ATTACK_RULES.unregister(id);
    }

    /**
     * Sets a custom global armor mitigation formula, or {@code null} to restore default behavior.
     *
     * @param formula custom armor mitigation formula or {@code null}
     */
    public static void setArmorMitigationFormula(ArmorMitigationFormula formula) {
        armorMitigationFormula = formula;
    }

    /**
     * Sets a custom global magic/enchantment mitigation formula, or {@code null} to restore default behavior.
     *
     * @param formula custom magic mitigation formula or {@code null}
     */
    public static void setMagicMitigationFormula(MagicMitigationFormula formula) {
        magicMitigationFormula = formula;
    }

    /**
     * Registers an incoming damage rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerIncomingDamageRule(Identifier id, IncomingDamageRule rule) {
        INCOMING_DAMAGE_RULES.register(id, rule);
    }

    /**
     * Registers an incoming damage rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerIncomingDamageRule(Identifier id, int priority, IncomingDamageRule rule) {
        INCOMING_DAMAGE_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters an incoming damage rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterIncomingDamageRule(Identifier id) {
        return INCOMING_DAMAGE_RULES.unregister(id);
    }

    /**
     * Registers a critical hit rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerCriticalHitRule(Identifier id, CriticalHitRule rule) {
        CRITICAL_HIT_RULES.register(id, rule);
    }

    /**
     * Registers a critical hit rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerCriticalHitRule(Identifier id, int priority, CriticalHitRule rule) {
        CRITICAL_HIT_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a critical hit rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterCriticalHitRule(Identifier id) {
        return CRITICAL_HIT_RULES.unregister(id);
    }

    /**
     * Registers a pre-health damage mitigation rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerDamageMitigationRule(Identifier id, DamageMitigationRule rule) {
        DAMAGE_MITIGATION_RULES.register(id, rule);
    }

    /**
     * Registers a pre-health damage mitigation rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerDamageMitigationRule(Identifier id, int priority, DamageMitigationRule rule) {
        DAMAGE_MITIGATION_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a pre-health damage mitigation rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterDamageMitigationRule(Identifier id) {
        return DAMAGE_MITIGATION_RULES.unregister(id);
    }

    /**
     * Registers a post-damage rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerPostDamageRule(Identifier id, PostDamageRule rule) {
        POST_DAMAGE_RULES.register(id, rule);
    }

    /**
     * Registers a post-damage rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerPostDamageRule(Identifier id, int priority, PostDamageRule rule) {
        POST_DAMAGE_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a post-damage rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterPostDamageRule(Identifier id) {
        return POST_DAMAGE_RULES.unregister(id);
    }

    /**
     * Registers a knockback rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerKnockbackRule(Identifier id, KnockbackRule rule) {
        KNOCKBACK_RULES.register(id, rule);
    }

    /**
     * Registers a knockback rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerKnockbackRule(Identifier id, int priority, KnockbackRule rule) {
        KNOCKBACK_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a knockback rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterKnockbackRule(Identifier id) {
        return KNOCKBACK_RULES.unregister(id);
    }

    /**
     * Registers a healing rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public static void registerHealRule(Identifier id, HealRule rule) {
        HEAL_RULES.register(id, rule);
    }

    /**
     * Registers a healing rule with explicit priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public static void registerHealRule(Identifier id, int priority, HealRule rule) {
        HEAL_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a healing rule.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterHealRule(Identifier id) {
        return HEAL_RULES.unregister(id);
    }

    /**
     * Clears all registered combat rules and custom mitigation formulas.
     */
    public static void clearAll() {
        PLAYER_ATTACK_RULES.clear();
        INCOMING_DAMAGE_RULES.clear();
        CRITICAL_HIT_RULES.clear();
        DAMAGE_MITIGATION_RULES.clear();
        POST_DAMAGE_RULES.clear();
        KNOCKBACK_RULES.clear();
        HEAL_RULES.clear();
        armorMitigationFormula = null;
        magicMitigationFormula = null;
        ZERO_DAMAGE_BRIDGE.remove();
    }

    // =========================================================================
    // Mixin Bridge Hooks
    // =========================================================================

    /**
     * Invoked by {@code PlayerAttackMixin} when computing {@code baseDamage} in {@code Player.attack(Entity)}.
     * Applies registered {@link PlayerAttackDamageRule}s and bridges zero-damage attacks when enabled.
     *
     * @param attacker    attacking player
     * @param target      attacked entity
     * @param vanillaBase base damage from {@code Attributes.ATTACK_DAMAGE} (or spin attack)
     * @return resolved base damage
     */
    public static float resolvePlayerBaseAttackDamage(Player attacker, Entity target, float vanillaBase) {
        ZERO_DAMAGE_BRIDGE.set(Boolean.FALSE);
        float damage = vanillaBase;
        for (PrioritizedRuleRegistry.Entry<PlayerAttackDamageRule> entry : PLAYER_ATTACK_RULES.snapshot()) {
            damage = entry.rule().modifyBaseDamage(attacker, target, damage);
        }
        if (damage <= 0.0F && EnginePolicy.isAllowZeroDamagePlayerAttacks()) {
            ZERO_DAMAGE_BRIDGE.set(Boolean.TRUE);
            return ZERO_DAMAGE_EPSILON;
        }
        return damage;
    }

    /**
     * Clears the per-thread zero-damage bridge marker at the end of {@code Player.attack(Entity)}.
     */
    public static void clearZeroDamageBridge() {
        ZERO_DAMAGE_BRIDGE.remove();
    }

    /**
     * Invoked by {@code CombatRulesMixin} for armor mitigation.
     *
     * @param victim         entity taking damage
     * @param damage         incoming damage before armor
     * @param source         damage source
     * @param totalArmor     entity armor value
     * @param armorToughness entity armor toughness value
     * @return {@code Float.NaN} to let vanilla execute, or an overridden post-armor damage value
     */
    public static float tryComputeArmorMitigation(LivingEntity victim, float damage, DamageSource source, float totalArmor, float armorToughness) {
        ArmorMitigationFormula formula = armorMitigationFormula;
        if (formula != null) {
            return Math.max(0.0F, formula.computeDamageAfterArmor(victim, damage, source, totalArmor, armorToughness));
        }
        if (EnginePolicy.isUncappedArmorMitigation()) {
            float toughness = 2.0F + Math.max(0.0F, armorToughness) / 4.0F;
            float effectiveArmor = Math.max(totalArmor * 0.2F, totalArmor - damage / toughness);
            if (effectiveArmor <= 0.0F) {
                return damage;
            }
            return damage * (25.0F / (25.0F + effectiveArmor));
        }
        return Float.NaN;
    }

    /**
     * Invoked by {@code CombatRulesMixin} for magic/enchantment mitigation.
     *
     * @param damage          incoming damage before magic mitigation
     * @param totalMagicArmor total enchantment/magic protection points
     * @return {@code Float.NaN} to let vanilla execute, or an overridden post-magic damage value
     */
    public static float tryComputeMagicMitigation(float damage, float totalMagicArmor) {
        MagicMitigationFormula formula = magicMitigationFormula;
        if (formula != null) {
            return Math.max(0.0F, formula.computeDamageAfterMagic(damage, totalMagicArmor));
        }
        if (EnginePolicy.isUncappedMagicMitigation()) {
            float effective = Math.max(0.0F, totalMagicArmor);
            if (effective <= 0.0F) {
                return damage;
            }
            return damage * (25.0F / (25.0F + effective));
        }
        return Float.NaN;
    }

    // =========================================================================
    // NeoForge Event Pipelines
    // =========================================================================

    /**
     * NeoForge listener dispatching {@link IncomingDamageRule}s and global invulnerability overrides.
     *
     * @param event incoming damage event
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (Boolean.TRUE.equals(ZERO_DAMAGE_BRIDGE.get())) {
            ZERO_DAMAGE_BRIDGE.remove();
            if (event.getAmount() <= 0.01F) {
                event.setAmount(0.0F);
            }
        }

        int globalIFrames = EnginePolicy.getDefaultInvulnerabilityTicks();
        if (globalIFrames >= 0) {
            event.setInvulnerabilityTicks(globalIFrames);
        }

        INCOMING_DAMAGE_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onIncomingDamage(event));
    }

    /**
     * NeoForge listener dispatching {@link CriticalHitRule}s.
     *
     * @param event critical hit event
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCriticalHit(CriticalHitEvent event) {
        CRITICAL_HIT_RULES.forEach(rule -> rule.onCriticalHit(event));
    }

    /**
     * NeoForge listener dispatching {@link DamageMitigationRule}s.
     *
     * @param event pre-damage event
     */
    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        DAMAGE_MITIGATION_RULES.forEach(rule -> rule.onDamageMitigation(event));
    }

    /**
     * NeoForge listener dispatching {@link PostDamageRule}s.
     *
     * @param event post-damage event
     */
    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        POST_DAMAGE_RULES.forEach(rule -> rule.onPostDamage(event));
    }

    /**
     * NeoForge listener dispatching {@link KnockbackRule}s.
     *
     * @param event knockback event
     */
    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onLivingKnockback(LivingKnockBackEvent event) {
        KNOCKBACK_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onKnockback(event));
    }

    /**
     * NeoForge listener dispatching {@link HealRule}s.
     *
     * @param event heal event
     */
    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onLivingHeal(LivingHealEvent event) {
        HEAL_RULES.forEachWhile(() -> !event.isCanceled(), rule -> rule.onHeal(event));
    }
}
