package com.unlimited.api.modifier;

import com.unlimited.api.entity.EntityPhysicsProfile;
import com.unlimited.api.entity.IEntityBehaviorContract;
import com.unlimited.api.sanitization.VanillaSanitizer;
import com.unlimited.engine.RulePriority;
import com.unlimited.handler.EntityModifierHandler;
import com.unlimited.handler.EntityStatsHandler;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Fluent, declarative {@link IEntityModifier} built on top of Unlimited's contracts
 * ({@link EntityPhysicsProfile}, {@link IEntityBehaviorContract}, {@link IEntityAiModifier},
 * and {@link EntityStatsHandler}).
 * <p>
 * Supports adding new attributes, altering base/modifier attribute values, scaling physics,
 * mutating {@link Mob} AI safely, contributing custom stats, and scheduling low-overhead
 * dynamic updates.
 */
public final class EntityModifier implements IEntityModifier {

    private record AttributeOp(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation, String suffix) {
    }

    private record StatOp(Identifier statId, double value, StatMode mode) {
        enum StatMode { FLAT, PERCENT, MULTIPLY, OVERRIDE }
    }

    private final Identifier modifierId;
    private final int priority;
    private final List<Supplier<? extends EntityType<?>>> targetTypeSuppliers;
    private volatile Set<EntityType<?>> resolvedTargetTypes;
    private final Class<? extends LivingEntity> targetClass;
    private final Predicate<LivingEntity> targetPredicate;
    private final Predicate<LivingEntity> condition;
    private final int evaluationIntervalTicks;
    private final double activeRadius;
    private final boolean skipWhenNoAi;
    private final Function<LivingEntity, Object> stateKeyExtractor;

    private final Map<Holder<Attribute>, Double> ensuredAttributes;
    private final Map<Holder<Attribute>, Double> baseAttributes;
    private final List<AttributeOp> attributeOps;
    private final List<StatOp> statOps;
    private final EntityPhysicsProfile physicsProfile;
    private final IEntityAiModifier aiModifier;
    private final IEntityBehaviorContract behaviorContract;
    private final boolean persistentModifiers;
    private final List<Consumer<EntityModifierContext>> applyCallbacks;
    private final List<Consumer<LivingEntity>> removeCallbacks;

    private EntityModifier(Builder builder) {
        this.modifierId = builder.modifierId;
        this.priority = builder.priority;
        this.targetTypeSuppliers = List.copyOf(builder.targetTypeSuppliers);
        this.targetClass = builder.targetClass;
        this.targetPredicate = builder.targetPredicate;
        this.condition = builder.condition;
        this.evaluationIntervalTicks = builder.evaluationIntervalTicks;
        this.activeRadius = builder.activeRadius;
        this.skipWhenNoAi = builder.skipWhenNoAi;
        this.stateKeyExtractor = builder.stateKeyExtractor;
        this.ensuredAttributes = Collections.unmodifiableMap(new LinkedHashMap<>(builder.ensuredAttributes));
        this.baseAttributes = Collections.unmodifiableMap(new LinkedHashMap<>(builder.baseAttributes));
        this.attributeOps = List.copyOf(builder.attributeOps);
        this.statOps = List.copyOf(builder.statOps);
        this.physicsProfile = builder.physicsProfile != null ? builder.physicsProfile.sanitize() : null;
        this.aiModifier = builder.aiModifier;
        this.behaviorContract = builder.behaviorContract;
        this.persistentModifiers = builder.persistentModifiers;
        this.applyCallbacks = List.copyOf(builder.applyCallbacks);
        this.removeCallbacks = List.copyOf(builder.removeCallbacks);
    }

    @Override
    public Identifier getModifierId() {
        return this.modifierId;
    }

    @Override
    public int getPriority() {
        return this.priority;
    }

    /**
     * Returns explicit target {@link EntityType}s configured on this modifier (may be empty).
     * Resolves lazy suppliers on first access after registry binding.
     *
     * @return immutable set of target entity types
     */
    public Set<EntityType<?>> getTargetTypes() {
        if (this.targetTypeSuppliers.isEmpty()) {
            return Set.of();
        }
        Set<EntityType<?>> cached = this.resolvedTargetTypes;
        if (cached != null) {
            return cached;
        }
        Set<EntityType<?>> resolved = new LinkedHashSet<>();
        for (Supplier<? extends EntityType<?>> supplier : this.targetTypeSuppliers) {
            EntityType<?> type = supplier.get();
            if (type != null) {
                resolved.add(type);
            }
        }
        Set<EntityType<?>> immutable = Collections.unmodifiableSet(resolved);
        this.resolvedTargetTypes = immutable;
        return immutable;
    }

    /**
     * Returns the map of attributes ensured by this modifier and their default base values.
     *
     * @return immutable map of ensured attributes
     */
    public Map<Holder<Attribute>, Double> getEnsuredAttributes() {
        return this.ensuredAttributes;
    }

    @Override
    public int getEvaluationIntervalTicks() {
        return this.evaluationIntervalTicks;
    }

    @Override
    public double getActiveRadius() {
        return this.activeRadius;
    }

    @Override
    public boolean skipWhenNoAi() {
        return this.skipWhenNoAi;
    }

    @Override
    public boolean matches(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        Set<EntityType<?>> types = getTargetTypes();
        if (!types.isEmpty() && !types.contains(entity.getType())) {
            return false;
        }
        if (this.targetClass != null && !this.targetClass.isInstance(entity)) {
            return false;
        }
        if (this.targetPredicate != null && !this.targetPredicate.test(entity)) {
            return false;
        }
        return this.condition == null || this.condition.test(entity);
    }

    @Override
    public Object computeStateToken(LivingEntity entity) {
        boolean active = matches(entity);
        if (!active) {
            return Boolean.FALSE;
        }
        if (this.stateKeyExtractor != null) {
            return this.stateKeyExtractor.apply(entity);
        }
        return Boolean.TRUE;
    }

    @Override
    public void apply(EntityModifierContext context) {
        LivingEntity entity = context.getEntity();

        for (Map.Entry<Holder<Attribute>, Double> entry : this.ensuredAttributes.entrySet()) {
            context.ensureAttribute(entry.getKey(), entry.getValue());
        }

        if (this.physicsProfile != null) {
            context.applyPhysics(this.physicsProfile);
        }

        for (Map.Entry<Holder<Attribute>, Double> entry : this.baseAttributes.entrySet()) {
            context.setAttributeBase(entry.getKey(), entry.getValue());
        }

        for (AttributeOp op : this.attributeOps) {
            context.applyAttributeModifier(op.attribute(), op.suffix(), op.amount(), op.operation(), this.persistentModifiers);
        }

        for (StatOp stat : this.statOps) {
            switch (stat.mode()) {
                case FLAT -> context.addStatFlat(stat.statId(), stat.value());
                case PERCENT -> context.addStatPercent(stat.statId(), stat.value());
                case MULTIPLY -> context.multiplyStat(stat.statId(), stat.value());
                case OVERRIDE -> context.overrideStat(stat.statId(), stat.value());
            }
        }

        if (this.aiModifier != null && entity instanceof Mob mob) {
            this.aiModifier.applyAi(mob, this.modifierId);
        }

        if (this.behaviorContract != null) {
            this.behaviorContract.applyBehavior(entity);
        }

        for (Consumer<EntityModifierContext> callback : this.applyCallbacks) {
            callback.accept(context);
        }
    }

    @Override
    public void remove(LivingEntity entity) {
        if (entity == null) {
            return;
        }
        for (AttributeOp op : this.attributeOps) {
            EntityStatsHandler.removeModifier(entity, op.attribute(), EntityModifierContext.scopedId(this.modifierId, op.suffix()));
        }
        if (this.aiModifier != null && entity instanceof Mob mob) {
            this.aiModifier.removeAi(mob, this.modifierId);
        }
        for (Consumer<LivingEntity> callback : this.removeCallbacks) {
            callback.accept(entity);
        }
    }

    /**
     * Convenience helper building and registering this modifier directly into {@link EntityModifierHandler}.
     *
     * @return this modifier instance
     */
    public EntityModifier register() {
        EntityModifierHandler.registerModifier(this);
        return this;
    }

    /**
     * Creates a new {@link Builder} for the given unique modifier identifier.
     *
     * @param modifierId unique modifier identifier
     * @return new builder
     */
    public static Builder builder(Identifier modifierId) {
        return new Builder(modifierId);
    }

    /**
     * Fluent builder for {@link EntityModifier}.
     */
    public static final class Builder {
        private final Identifier modifierId;
        private int priority = RulePriority.NORMAL;
        private final List<Supplier<? extends EntityType<?>>> targetTypeSuppliers = new ArrayList<>();
        private Class<? extends LivingEntity> targetClass;
        private Predicate<LivingEntity> targetPredicate;
        private Predicate<LivingEntity> condition;
        private int evaluationIntervalTicks = 0;
        private double activeRadius = 0.0D;
        private boolean skipWhenNoAi = true;
        private Function<LivingEntity, Object> stateKeyExtractor;

        private final Map<Holder<Attribute>, Double> ensuredAttributes = new LinkedHashMap<>();
        private final Map<Holder<Attribute>, Double> baseAttributes = new LinkedHashMap<>();
        private final List<AttributeOp> attributeOps = new ArrayList<>();
        private final List<StatOp> statOps = new ArrayList<>();
        private EntityPhysicsProfile physicsProfile;
        private IEntityAiModifier aiModifier;
        private IEntityBehaviorContract behaviorContract;
        private boolean persistentModifiers = false;
        private final List<Consumer<EntityModifierContext>> applyCallbacks = new ArrayList<>();
        private final List<Consumer<LivingEntity>> removeCallbacks = new ArrayList<>();

        private Builder(Identifier modifierId) {
            this.modifierId = Objects.requireNonNull(modifierId, "modifierId must not be null");
        }

        /**
         * Sets execution priority (higher runs earlier).
         *
         * @param priority priority value
         * @return this builder
         */
        public Builder priority(int priority) {
            this.priority = priority;
            return this;
        }

        /**
         * Restricts this modifier to one or more {@link EntityType}s.
         *
         * @param types target entity types
         * @return this builder
         */
        public Builder targetType(EntityType<?>... types) {
            if (types != null) {
                for (EntityType<?> type : types) {
                    if (type != null) {
                        this.targetTypeSuppliers.add(() -> type);
                    }
                }
            }
            return this;
        }

        /**
         * Restricts this modifier to a lazily-bound {@link EntityType} supplier
         * (such as a NeoForge {@code DeferredHolder}), safe to call during mod construction.
         *
         * @param typeSupplier lazy entity type supplier
         * @return this builder
         */
        public Builder targetType(Supplier<? extends EntityType<?>> typeSupplier) {
            Objects.requireNonNull(typeSupplier, "typeSupplier must not be null");
            this.targetTypeSuppliers.add(typeSupplier);
            return this;
        }

        /**
         * Restricts this modifier to instances of {@code clazz}.
         *
         * @param clazz target class
         * @return this builder
         */
        public Builder targetClass(Class<? extends LivingEntity> clazz) {
            this.targetClass = clazz;
            return this;
        }

        /**
         * Adds an additional structural target predicate.
         *
         * @param predicate target filter
         * @return this builder
         */
        public Builder targetPredicate(Predicate<LivingEntity> predicate) {
            this.targetPredicate = predicate;
            return this;
        }

        /**
         * Adds a dynamic runtime condition governing activation.
         *
         * @param condition runtime predicate
         * @return this builder
         */
        public Builder condition(Predicate<LivingEntity> condition) {
            this.condition = condition;
            return this;
        }

        /**
         * Enables staggered dynamic evaluation every {@code intervalTicks} ticks.
         *
         * @param intervalTicks evaluation interval ({@code 0} = static, {@code >= 1} = dynamic)
         * @return this builder
         */
        public Builder evaluateEveryTicks(int intervalTicks) {
            if (intervalTicks < 0) {
                throw new IllegalArgumentException("intervalTicks must be >= 0");
            }
            this.evaluationIntervalTicks = intervalTicks;
            return this;
        }

        /**
         * Skips dynamic tick checks when no player is within {@code radiusBlocks} of the entity.
         *
         * @param radiusBlocks distance in blocks ({@code <= 0} disables radius check)
         * @return this builder
         */
        public Builder activeRadius(double radiusBlocks) {
            this.activeRadius = Math.max(0.0D, VanillaSanitizer.finite(radiusBlocks, 0.0D));
            return this;
        }

        /**
         * Controls whether {@code Mob.isNoAi()} entities skip dynamic tick evaluations.
         *
         * @param skip true to skip
         * @return this builder
         */
        public Builder skipWhenNoAi(boolean skip) {
            this.skipWhenNoAi = skip;
            return this;
        }

        /**
         * Sets a dirty-diff state token extractor to avoid redundant recalculations.
         *
         * @param extractor state token function
         * @return this builder
         */
        public Builder stateKey(Function<LivingEntity, Object> extractor) {
            this.stateKeyExtractor = extractor;
            return this;
        }

        /**
         * Ensures the target entity possesses {@code attribute} (attaching it dynamically if missing
         * and registering it for explicit {@link #targetType}s).
         *
         * @param attribute   attribute holder
         * @param defaultBase default base value
         * @return this builder
         */
        public Builder ensureAttribute(Holder<Attribute> attribute, double defaultBase) {
            Objects.requireNonNull(attribute, "attribute must not be null");
            this.ensuredAttributes.put(attribute, VanillaSanitizer.finite(defaultBase, attribute.value().getDefaultValue()));
            return this;
        }

        /**
         * Sets an attribute's base value (attaching it if missing).
         *
         * @param attribute attribute holder
         * @param value     base value
         * @return this builder
         */
        public Builder baseAttribute(Holder<Attribute> attribute, double value) {
            Objects.requireNonNull(attribute, "attribute must not be null");
            this.baseAttributes.put(attribute, VanillaSanitizer.finite(value, attribute.value().getDefaultValue()));
            return this;
        }

        /**
         * Adds a flat {@code ADD_VALUE} attribute modifier.
         *
         * @param attribute attribute holder
         * @param amount    flat delta
         * @return this builder
         */
        public Builder addFlatAttribute(Holder<Attribute> attribute, double amount) {
            return addAttributeOp(attribute, amount, AttributeModifier.Operation.ADD_VALUE);
        }

        /**
         * Adds an {@code ADD_MULTIPLIED_BASE} attribute modifier.
         *
         * @param attribute attribute holder
         * @param amount    ratio (for example {@code 0.25} for {@code +25%})
         * @return this builder
         */
        public Builder addPercentBaseAttribute(Holder<Attribute> attribute, double amount) {
            return addAttributeOp(attribute, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }

        /**
         * Adds an {@code ADD_MULTIPLIED_TOTAL} attribute modifier.
         *
         * @param attribute attribute holder
         * @param amount    ratio
         * @return this builder
         */
        public Builder addPercentTotalAttribute(Holder<Attribute> attribute, double amount) {
            return addAttributeOp(attribute, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }

        private Builder addAttributeOp(Holder<Attribute> attribute, double amount, AttributeModifier.Operation op) {
            Objects.requireNonNull(attribute, "attribute must not be null");
            String suffix = attribute.getRegisteredName() + "_" + op.name().toLowerCase() + "_" + this.attributeOps.size();
            this.attributeOps.add(new AttributeOp(attribute, VanillaSanitizer.finite(amount, 0.0D), op, suffix));
            return this;
        }

        /**
         * Controls whether applied {@link AttributeModifier}s are persisted to NBT.
         *
         * @param persistent true to persist
         * @return this builder
         */
        public Builder persistentModifiers(boolean persistent) {
            this.persistentModifiers = persistent;
            return this;
        }

        /**
         * Adds a flat contribution to a custom scalar stat.
         *
         * @param statId stat id
         * @param amount flat amount
         * @return this builder
         */
        public Builder addStatFlat(Identifier statId, double amount) {
            Objects.requireNonNull(statId, "statId must not be null");
            this.statOps.add(new StatOp(statId, VanillaSanitizer.finite(amount, 0.0D), StatOp.StatMode.FLAT));
            return this;
        }

        /**
         * Adds a percentage bonus to a custom scalar stat.
         *
         * @param statId     stat id
         * @param percentage additive percentage
         * @return this builder
         */
        public Builder addStatPercent(Identifier statId, double percentage) {
            Objects.requireNonNull(statId, "statId must not be null");
            this.statOps.add(new StatOp(statId, VanillaSanitizer.finite(percentage, 0.0D), StatOp.StatMode.PERCENT));
            return this;
        }

        /**
         * Multiplies a custom scalar stat.
         *
         * @param statId     stat id
         * @param multiplier multiplier factor
         * @return this builder
         */
        public Builder multiplyStat(Identifier statId, double multiplier) {
            Objects.requireNonNull(statId, "statId must not be null");
            this.statOps.add(new StatOp(statId, VanillaSanitizer.finite(multiplier, 1.0D), StatOp.StatMode.MULTIPLY));
            return this;
        }

        /**
         * Overrides a custom scalar stat.
         *
         * @param statId stat id
         * @param value  override value
         * @return this builder
         */
        public Builder overrideStat(Identifier statId, double value) {
            Objects.requireNonNull(statId, "statId must not be null");
            this.statOps.add(new StatOp(statId, VanillaSanitizer.finite(value, 0.0D), StatOp.StatMode.OVERRIDE));
            return this;
        }

        /**
         * Sets a sanitized {@link EntityPhysicsProfile} applied by this modifier.
         *
         * @param profile physics profile
         * @return this builder
         */
        public Builder physics(EntityPhysicsProfile profile) {
            this.physicsProfile = Objects.requireNonNull(profile, "profile must not be null").sanitize();
            return this;
        }

        /**
         * Sets an {@link IEntityAiModifier} (such as {@link EntityAiProfile}).
         *
         * @param aiModifier AI modifier
         * @return this builder
         */
        public Builder ai(IEntityAiModifier aiModifier) {
            this.aiModifier = Objects.requireNonNull(aiModifier, "aiModifier must not be null");
            return this;
        }

        /**
         * Sets a standardized behavior contract.
         *
         * @param contract behavior contract
         * @return this builder
         */
        public Builder behavior(IEntityBehaviorContract contract) {
            this.behaviorContract = Objects.requireNonNull(contract, "contract must not be null");
            return this;
        }

        /**
         * Registers an imperative apply hook.
         *
         * @param callback callback
         * @return this builder
         */
        public Builder onApply(Consumer<EntityModifierContext> callback) {
            Objects.requireNonNull(callback, "callback must not be null");
            this.applyCallbacks.add(callback);
            return this;
        }

        /**
         * Registers an imperative removal hook.
         *
         * @param callback callback
         * @return this builder
         */
        public Builder onRemove(Consumer<LivingEntity> callback) {
            Objects.requireNonNull(callback, "callback must not be null");
            this.removeCallbacks.add(callback);
            return this;
        }

        /**
         * Builds the immutable {@link EntityModifier}.
         *
         * @return built modifier
         */
        public EntityModifier build() {
            return new EntityModifier(this);
        }

        /**
         * Builds and immediately registers this modifier into {@link EntityModifierHandler}.
         *
         * @return registered modifier
         */
        public EntityModifier register() {
            return build().register();
        }
    }
}
