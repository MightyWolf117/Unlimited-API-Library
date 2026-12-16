package com.unlimited.api.modifier;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Immutable, reversible AI modification profile for {@link Mob} entities.
 * <p>
 * Tracks added {@link Goal} instances per {@code (entityUUID, modifierId)} so goals
 * are never duplicated across reloads and can be cleanly removed when a dynamic modifier
 * deactivates.
 */
public final class EntityAiProfile implements IEntityAiModifier {

    private record GoalEntry(int priority, Function<Mob, Goal> factory) {
    }

    private record TrackedGoals(List<Goal> goals, List<Goal> targetGoals, boolean disabledAi) {
    }

    private static final Map<UUID, Map<Identifier, TrackedGoals>> ACTIVE_TRACKED = new ConcurrentHashMap<>();

    private final boolean clearGoals;
    private final boolean clearTargetGoals;
    private final Boolean setNoAi;
    private final List<Predicate<Goal>> goalRemovals;
    private final List<Predicate<Goal>> targetGoalRemovals;
    private final List<GoalEntry> goalAdditions;
    private final List<GoalEntry> targetGoalAdditions;

    private EntityAiProfile(Builder builder) {
        this.clearGoals = builder.clearGoals;
        this.clearTargetGoals = builder.clearTargetGoals;
        this.setNoAi = builder.setNoAi;
        this.goalRemovals = List.copyOf(builder.goalRemovals);
        this.targetGoalRemovals = List.copyOf(builder.targetGoalRemovals);
        this.goalAdditions = List.copyOf(builder.goalAdditions);
        this.targetGoalAdditions = List.copyOf(builder.targetGoalAdditions);
    }

    @Override
    public void applyAi(Mob mob, Identifier modifierId) {
        if (mob == null || modifierId == null) {
            return;
        }
        Map<Identifier, TrackedGoals> perEntity = ACTIVE_TRACKED.computeIfAbsent(mob.getUUID(), id -> new ConcurrentHashMap<>());
        if (perEntity.containsKey(modifierId)) {
            // Already applied on this mob; avoid duplicate goal insertion.
            return;
        }

        if (this.clearGoals) {
            mob.goalSelector.removeAllGoals(g -> true);
        } else {
            for (Predicate<Goal> pred : this.goalRemovals) {
                mob.goalSelector.removeAllGoals(pred);
            }
        }

        if (this.clearTargetGoals) {
            mob.targetSelector.removeAllGoals(g -> true);
        } else {
            for (Predicate<Goal> pred : this.targetGoalRemovals) {
                mob.targetSelector.removeAllGoals(pred);
            }
        }

        List<Goal> addedGoals = new ArrayList<>();
        for (GoalEntry entry : this.goalAdditions) {
            Goal goal = entry.factory().apply(mob);
            if (goal != null) {
                mob.goalSelector.addGoal(entry.priority(), goal);
                addedGoals.add(goal);
            }
        }

        List<Goal> addedTargets = new ArrayList<>();
        for (GoalEntry entry : this.targetGoalAdditions) {
            Goal goal = entry.factory().apply(mob);
            if (goal != null) {
                mob.targetSelector.addGoal(entry.priority(), goal);
                addedTargets.add(goal);
            }
        }

        boolean disabledAi = false;
        if (this.setNoAi != null) {
            if (this.setNoAi && !mob.isNoAi()) {
                mob.setNoAi(true);
                mob.getNavigation().stop();
                disabledAi = true;
            } else if (!this.setNoAi && mob.isNoAi()) {
                mob.setNoAi(false);
            }
        }

        perEntity.put(modifierId, new TrackedGoals(addedGoals, addedTargets, disabledAi));
    }

    @Override
    public void removeAi(Mob mob, Identifier modifierId) {
        if (mob == null || modifierId == null) {
            return;
        }
        Map<Identifier, TrackedGoals> perEntity = ACTIVE_TRACKED.get(mob.getUUID());
        if (perEntity == null) {
            return;
        }
        TrackedGoals tracked = perEntity.remove(modifierId);
        if (tracked == null) {
            return;
        }
        for (Goal goal : tracked.goals()) {
            mob.goalSelector.removeGoal(goal);
        }
        for (Goal targetGoal : tracked.targetGoals()) {
            mob.targetSelector.removeGoal(targetGoal);
        }
        if (tracked.disabledAi()) {
            mob.setNoAi(false);
        }
        if (perEntity.isEmpty()) {
            ACTIVE_TRACKED.remove(mob.getUUID());
        }
    }

    /**
     * Releases all tracked AI goal references for an entity (e.g., on death or removal).
     *
     * @param entityId entity UUID
     */
    public static void clearEntity(UUID entityId) {
        if (entityId != null) {
            ACTIVE_TRACKED.remove(entityId);
        }
    }

    /**
     * Clears all global AI tracking state.
     */
    public static void clearAll() {
        ACTIVE_TRACKED.clear();
    }

    /**
     * Creates a new {@link Builder}.
     *
     * @return new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Fluent builder for {@link EntityAiProfile}.
     */
    public static final class Builder {
        private boolean clearGoals = false;
        private boolean clearTargetGoals = false;
        private Boolean setNoAi = null;
        private final List<Predicate<Goal>> goalRemovals = new ArrayList<>();
        private final List<Predicate<Goal>> targetGoalRemovals = new ArrayList<>();
        private final List<GoalEntry> goalAdditions = new ArrayList<>();
        private final List<GoalEntry> targetGoalAdditions = new ArrayList<>();

        private Builder() {
        }

        /**
         * Clears all existing goals from {@code mob.goalSelector} before adding new ones.
         *
         * @return this builder
         */
        public Builder clearAllGoals() {
            this.clearGoals = true;
            return this;
        }

        /**
         * Clears all existing target goals from {@code mob.targetSelector} before adding new ones.
         *
         * @return this builder
         */
        public Builder clearAllTargetGoals() {
            this.clearTargetGoals = true;
            return this;
        }

        /**
         * Removes goals matching {@code predicate} from {@code mob.goalSelector}.
         *
         * @param predicate goal filter
         * @return this builder
         */
        public Builder removeGoalsMatching(Predicate<Goal> predicate) {
            Objects.requireNonNull(predicate, "predicate must not be null");
            this.goalRemovals.add(predicate);
            return this;
        }

        /**
         * Removes target goals matching {@code predicate} from {@code mob.targetSelector}.
         *
         * @param predicate target goal filter
         * @return this builder
         */
        public Builder removeTargetGoalsMatching(Predicate<Goal> predicate) {
            Objects.requireNonNull(predicate, "predicate must not be null");
            this.targetGoalRemovals.add(predicate);
            return this;
        }

        /**
         * Adds a goal factory to {@code mob.goalSelector} at the given priority.
         *
         * @param priority goal priority
         * @param factory  goal factory
         * @return this builder
         */
        public Builder addGoal(int priority, Function<Mob, Goal> factory) {
            Objects.requireNonNull(factory, "factory must not be null");
            this.goalAdditions.add(new GoalEntry(priority, factory));
            return this;
        }

        /**
         * Adds a target goal factory to {@code mob.targetSelector} at the given priority.
         *
         * @param priority goal priority
         * @param factory  target goal factory
         * @return this builder
         */
        public Builder addTargetGoal(int priority, Function<Mob, Goal> factory) {
            Objects.requireNonNull(factory, "factory must not be null");
            this.targetGoalAdditions.add(new GoalEntry(priority, factory));
            return this;
        }

        /**
         * Explicitly enables or disables the mob's AI flag ({@code setNoAi}).
         *
         * @param noAi {@code true} to disable AI, {@code false} to enable
         * @return this builder
         */
        public Builder disableAi(boolean noAi) {
            this.setNoAi = noAi;
            return this;
        }

        /**
         * Builds an immutable {@link EntityAiProfile}.
         *
         * @return AI profile
         */
        public EntityAiProfile build() {
            return new EntityAiProfile(this);
        }
    }
}
