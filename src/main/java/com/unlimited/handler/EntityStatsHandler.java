package com.unlimited.handler;

import com.unlimited.Unlimited;
import com.unlimited.api.entity.IUnlimitedAttributeMap;
import com.unlimited.engine.PrioritizedRuleRegistry;
import com.unlimited.engine.RulePriority;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central handler for entity attributes, custom scalar stats, and rule-based recalculation.
 * <p>
 * Provides clean isolation between base values, managed attribute modifiers, and custom
 * mod stats (such as critical chance, critical damage, armor piercing, damage reduction,
 * lifesteal, and healing multipliers) without vanilla truncation.
 */
public final class EntityStatsHandler {

    /** Built-in custom stat identifier: critical hit probability percentage (0..100+). */
    public static final Identifier STAT_CRIT_CHANCE = Identifier.fromNamespaceAndPath(Unlimited.MODID, "crit_chance");
    /** Built-in custom stat identifier: critical damage bonus percentage (e.g. 50 = +50%, 1.5x). */
    public static final Identifier STAT_CRIT_DAMAGE = Identifier.fromNamespaceAndPath(Unlimited.MODID, "crit_damage");
    /** Built-in custom stat identifier: critical damage resistance percentage. */
    public static final Identifier STAT_CRIT_RESISTANCE = Identifier.fromNamespaceAndPath(Unlimited.MODID, "crit_resistance");
    /** Built-in custom stat identifier: armor piercing percentage. */
    public static final Identifier STAT_ARMOR_PIERCING = Identifier.fromNamespaceAndPath(Unlimited.MODID, "armor_piercing");
    /** Built-in custom stat identifier: flat/percentage damage reduction percentage. */
    public static final Identifier STAT_DAMAGE_REDUCTION = Identifier.fromNamespaceAndPath(Unlimited.MODID, "damage_reduction");
    /** Built-in custom stat identifier: outgoing damage multiplier (1.0 = 100%). */
    public static final Identifier STAT_DAMAGE_DEALT_MULTIPLIER = Identifier.fromNamespaceAndPath(Unlimited.MODID, "damage_dealt_multiplier");
    /** Built-in custom stat identifier: lifesteal percentage of inflicted damage. */
    public static final Identifier STAT_LIFESTEAL = Identifier.fromNamespaceAndPath(Unlimited.MODID, "lifesteal");
    /** Built-in custom stat identifier: incoming healing multiplier (1.0 = 100%). */
    public static final Identifier STAT_HEAL_MULTIPLIER = Identifier.fromNamespaceAndPath(Unlimited.MODID, "heal_multiplier");

    private static final Identifier UNLIMITED_ABSORPTION_CAP_ID =
            Identifier.fromNamespaceAndPath(Unlimited.MODID, "managed_absorption_cap");

    private static final PrioritizedRuleRegistry<StatRule> STAT_RULES = new PrioritizedRuleRegistry<>();
    private static final Map<UUID, EntityStatSheet> ENTITY_SHEETS = new ConcurrentHashMap<>();

    private EntityStatsHandler() {
    }

    /**
     * Functional rule invoked during {@link #recalculate(LivingEntity)} to contribute
     * attribute modifiers or custom scalar stats to an entity.
     */
    @FunctionalInterface
    public interface StatRule {
        /**
         * Applies stat contributions for the given entity.
         *
         * @param entity target living entity
         * @param sheet  mutable stat sheet for the recalculation pass
         */
        void apply(LivingEntity entity, EntityStatSheet sheet);
    }

    /**
     * Mutable per-entity container holding computed custom scalar stats and isolated base snapshots.
     */
    public static final class EntityStatSheet {
        private final Map<Identifier, StatAccumulator> stats = new ConcurrentHashMap<>();
        private final Map<Identifier, Double> baseAttributeSnapshots = new ConcurrentHashMap<>();

        private EntityStatSheet() {
        }

        private void resetPass() {
            this.stats.clear();
        }

        /**
         * Sets an explicit base value for a custom stat before flat/percent/multiplier modifiers.
         *
         * @param statId stat identifier
         * @param base   explicit base value
         */
        public void setBase(Identifier statId, double base) {
            Objects.requireNonNull(statId, "statId must not be null");
            StatAccumulator acc = this.stats.computeIfAbsent(statId, k -> new StatAccumulator());
            acc.explicitBase = base;
        }

        /**
         * Adds a flat contribution to a custom stat.
         *
         * @param statId stat identifier
         * @param amount flat value to add
         */
        public void addFlat(Identifier statId, double amount) {
            Objects.requireNonNull(statId, "statId must not be null");
            this.stats.computeIfAbsent(statId, k -> new StatAccumulator()).flat += amount;
        }

        /**
         * Adds an additive percentage bonus (e.g., {@code 25.0} for {@code +25%}) to a custom stat.
         *
         * @param statId     stat identifier
         * @param percentage additive percentage bonus
         */
        public void addPercent(Identifier statId, double percentage) {
            Objects.requireNonNull(statId, "statId must not be null");
            this.stats.computeIfAbsent(statId, k -> new StatAccumulator()).percent += percentage;
        }

        /**
         * Applies a multiplicative scalar (e.g., {@code 1.2} for {@code x1.2}) to a custom stat.
         *
         * @param statId     stat identifier
         * @param multiplier multiplier factor
         */
        public void multiply(Identifier statId, double multiplier) {
            Objects.requireNonNull(statId, "statId must not be null");
            this.stats.computeIfAbsent(statId, k -> new StatAccumulator()).multiplier *= multiplier;
        }

        /**
         * Sets an explicit override for a custom stat, taking precedence over accumulated values.
         *
         * @param statId stat identifier
         * @param value  override value
         */
        public void setOverride(Identifier statId, double value) {
            Objects.requireNonNull(statId, "statId must not be null");
            this.stats.computeIfAbsent(statId, k -> new StatAccumulator()).override = value;
        }

        /**
         * Evaluates the final value of a custom stat, returning {@code defaultValue} if not set.
         *
         * @param statId       stat identifier
         * @param defaultValue fallback value when no contributions exist
         * @return computed stat value
         */
        public double get(Identifier statId, double defaultValue) {
            StatAccumulator acc = this.stats.get(statId);
            if (acc == null) {
                return defaultValue;
            }
            if (acc.override != null) {
                return acc.override;
            }
            double base = (acc.explicitBase != null ? acc.explicitBase : defaultValue) + acc.flat;
            return base * (1.0D + acc.percent / 100.0D) * acc.multiplier;
        }

        /**
         * Evaluates the final value of a custom stat with {@code 0.0} as the default.
         *
         * @param statId stat identifier
         * @return computed stat value
         */
        public double get(Identifier statId) {
            return get(statId, 0.0D);
        }

        /**
         * Stores or updates an isolated base attribute snapshot for external reference.
         *
         * @param attributeId attribute identifier
         * @param value       base value
         */
        public void recordBaseSnapshot(Identifier attributeId, double value) {
            this.baseAttributeSnapshots.put(attributeId, value);
        }

        /**
         * Returns the previously recorded base attribute snapshot, or {@code fallback} if absent.
         *
         * @param attributeId attribute identifier
         * @param fallback    default value
         * @return snapshot value
         */
        public double getBaseSnapshot(Identifier attributeId, double fallback) {
            return this.baseAttributeSnapshots.getOrDefault(attributeId, fallback);
        }
    }

    private static final class StatAccumulator {
        Double explicitBase = null;
        double flat = 0.0D;
        double percent = 0.0D;
        double multiplier = 1.0D;
        Double override = null;
    }

    /**
     * Registers a stat rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule stat rule callback
     */
    public static void registerStatRule(Identifier id, StatRule rule) {
        STAT_RULES.register(id, rule);
    }

    /**
     * Registers a stat rule with an explicit execution priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     stat rule callback
     */
    public static void registerStatRule(Identifier id, int priority, StatRule rule) {
        STAT_RULES.register(id, priority, rule);
    }

    /**
     * Unregisters a stat rule by identifier.
     *
     * @param id rule identifier
     * @return {@code true} if removed
     */
    public static boolean unregisterStatRule(Identifier id) {
        return STAT_RULES.unregister(id);
    }

    /**
     * Returns the current stat sheet for an entity, creating one if necessary.
     *
     * @param entity target living entity
     * @return entity stat sheet
     */
    public static EntityStatSheet getStats(LivingEntity entity) {
        Objects.requireNonNull(entity, "entity must not be null");
        return ENTITY_SHEETS.computeIfAbsent(entity.getUUID(), id -> new EntityStatSheet());
    }

    /**
     * Clears cached stat sheet state for an entity (e.g., on death or removal).
     *
     * @param entity target living entity
     */
    public static void clearEntity(LivingEntity entity) {
        if (entity != null) {
            ENTITY_SHEETS.remove(entity.getUUID());
        }
    }

    /**
     * Clears all registered stat rules and cached entity stat sheets.
     */
    public static void clearAll() {
        STAT_RULES.clear();
        ENTITY_SHEETS.clear();
    }

    /**
     * Recalculates all registered {@link StatRule}s for the given entity.
     *
     * @param entity target living entity
     * @return updated {@link EntityStatSheet}
     */
    public static EntityStatSheet recalculate(LivingEntity entity) {
        Objects.requireNonNull(entity, "entity must not be null");
        EntityStatSheet sheet = getStats(entity);
        sheet.resetPass();
        STAT_RULES.forEach(rule -> rule.apply(entity, sheet));
        return sheet;
    }

    /**
     * Returns {@code true} if any stat rules are registered.
     *
     * @return {@code true} if stat rules exist
     */
    public static boolean hasStatRules() {
        return !STAT_RULES.isEmpty();
    }

    /**
     * Safely sets the base value of an attribute on an entity if the attribute exists.
     *
     * @param entity    target entity
     * @param attribute attribute holder
     * @param value     new base value
     * @return {@code true} if the attribute existed and was updated
     */
    public static boolean setBaseValue(LivingEntity entity, Holder<Attribute> attribute, double value) {
        AttributeInstance instance = getAttributeInstance(entity, attribute);
        if (instance == null) {
            return false;
        }
        instance.setBaseValue(value);
        return true;
    }

    /**
     * Ensures an entity possesses an {@link AttributeInstance} for {@code attribute},
     * dynamically attaching one with {@code defaultBase} if its {@code AttributeSupplier} lacked it.
     *
     * @param entity      target living entity
     * @param attribute   attribute holder
     * @param defaultBase base value assigned if created dynamically
     * @return the existing or newly attached {@link AttributeInstance}, or {@code null} if {@code entity} is null
     */
    public static AttributeInstance ensureAttribute(LivingEntity entity, Holder<Attribute> attribute, double defaultBase) {
        if (entity == null || attribute == null) {
            return null;
        }
        AttributeInstance existing = entity.getAttribute(attribute);
        if (existing != null) {
            return existing;
        }
        if (entity.getAttributes() instanceof IUnlimitedAttributeMap unlimitedMap) {
            return unlimitedMap.unlimited$ensureAttribute(attribute, defaultBase);
        }
        return null;
    }

    /**
     * Reads an attribute's current effective value or returns {@code fallback} if the entity lacks it.
     *
     * @param entity    target entity
     * @param attribute attribute holder
     * @param fallback  value returned when attribute is absent
     * @return effective attribute value
     */
    public static double getValueOrDefault(LivingEntity entity, Holder<Attribute> attribute, double fallback) {
        AttributeInstance instance = getAttributeInstance(entity, attribute);
        return instance != null ? instance.getValue() : fallback;
    }

    /**
     * Applies or replaces an {@link AttributeModifier} safely without throwing duplicate-modifier exceptions.
     *
     * @param entity     target entity
     * @param attribute  attribute holder
     * @param modifierId unique modifier identifier
     * @param amount     modifier amount
     * @param operation  modifier operation
     * @param persistent whether the modifier persists across entity saves
     * @return {@code true} if applied
     */
    public static boolean applyModifier(
            LivingEntity entity,
            Holder<Attribute> attribute,
            Identifier modifierId,
            double amount,
            AttributeModifier.Operation operation,
            boolean persistent
    ) {
        AttributeInstance instance = getAttributeInstance(entity, attribute);
        if (instance == null) {
            return false;
        }
        Objects.requireNonNull(modifierId, "modifierId must not be null");
        Objects.requireNonNull(operation, "operation must not be null");
        AttributeModifier modifier = new AttributeModifier(modifierId, amount, operation);
        if (persistent) {
            instance.addOrReplacePermanentModifier(modifier);
        } else {
            instance.removeModifier(modifierId);
            instance.addTransientModifier(modifier);
        }
        return true;
    }

    /**
     * Removes a modifier from an entity's attribute if present.
     *
     * @param entity     target entity
     * @param attribute  attribute holder
     * @param modifierId modifier identifier
     * @return {@code true} if removed
     */
    public static boolean removeModifier(LivingEntity entity, Holder<Attribute> attribute, Identifier modifierId) {
        AttributeInstance instance = getAttributeInstance(entity, attribute);
        return instance != null && modifierId != null && instance.removeModifier(modifierId);
    }

    /**
     * Updates {@link Attributes#MAX_HEALTH} base value while preserving the entity's current health percentage.
     *
     * @param entity       target living entity
     * @param newMaxHealth target base max health ({@code > 0})
     */
    public static void setMaxHealthPreservingRatio(LivingEntity entity, double newMaxHealth) {
        if (entity == null || newMaxHealth <= 0.0D) {
            return;
        }
        float oldMax = Math.max(1.0F, entity.getMaxHealth());
        double ratio = Math.clamp(entity.getHealth() / oldMax, 0.0D, 1.0D);
        if (setBaseValue(entity, Attributes.MAX_HEALTH, newMaxHealth)) {
            float updatedMax = entity.getMaxHealth();
            entity.setHealth((float) Math.max(0.0D, ratio * updatedMax));
        }
    }

    /**
     * Sets absorption amount safely, automatically raising {@link Attributes#MAX_ABSORPTION}
     * via a managed transient modifier if vanilla's cap would otherwise truncate it.
     *
     * @param entity target living entity
     * @param amount target absorption amount ({@code >= 0})
     */
    public static void setAbsorptionSafe(LivingEntity entity, float amount) {
        if (entity == null) {
            return;
        }
        float clamped = Math.max(0.0F, amount);
        AttributeInstance maxAbs = entity.getAttribute(Attributes.MAX_ABSORPTION);
        if (maxAbs != null && clamped > entity.getMaxAbsorption()) {
            AttributeLimitHandler.ensureCapacity(entity, Attributes.MAX_ABSORPTION, clamped);
            double currentBaseOrOther = Math.max(0.0D, maxAbs.getValue() - getModifierAmount(maxAbs, UNLIMITED_ABSORPTION_CAP_ID));
            double needed = Math.max(0.0D, clamped - currentBaseOrOther);
            applyModifier(entity, Attributes.MAX_ABSORPTION, UNLIMITED_ABSORPTION_CAP_ID, needed,
                    AttributeModifier.Operation.ADD_VALUE, false);
        }
        entity.setAbsorptionAmount(clamped);
    }

    private static double getModifierAmount(AttributeInstance instance, Identifier id) {
        AttributeModifier mod = instance.getModifier(id);
        return mod != null ? mod.amount() : 0.0D;
    }

    private static AttributeInstance getAttributeInstance(LivingEntity entity, Holder<Attribute> attribute) {
        if (entity == null || attribute == null) {
            return null;
        }
        return entity.getAttribute(attribute);
    }
}
