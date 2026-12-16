package com.unlimited.engine;

import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Thread-safe, priority-ordered rule registry keyed by {@link Identifier}.
 * <p>
 * Higher {@code priority} values appear earlier in snapshots; equal priorities
 * preserve insertion order. Snapshot reads are lock-free and immutable.
 *
 * @param <T> rule callback type
 */
public final class PrioritizedRuleRegistry<T> {

    /**
     * Immutable rule registration entry.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule instance
     * @param <T>      rule type
     */
    public record Entry<T>(Identifier id, int priority, T rule) {
    }

    private final Map<Identifier, Entry<T>> entries = new LinkedHashMap<>();
    private volatile List<Entry<T>> snapshot = List.of();

    /**
     * Creates an empty priority-ordered rule registry.
     */
    public PrioritizedRuleRegistry() {
    }

    /**
     * Registers or replaces a rule with {@link RulePriority#NORMAL} priority.
     *
     * @param id   unique rule identifier
     * @param rule rule implementation
     */
    public void register(Identifier id, T rule) {
        register(id, RulePriority.NORMAL, rule);
    }

    /**
     * Registers or replaces a rule with an explicit execution priority.
     *
     * @param id       unique rule identifier
     * @param priority execution priority (higher runs first)
     * @param rule     rule implementation
     */
    public synchronized void register(Identifier id, int priority, T rule) {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(rule, "rule must not be null");
        this.entries.put(id, new Entry<>(id, priority, rule));
        rebuildSnapshot();
    }

    /**
     * Removes a previously registered rule by identifier.
     *
     * @param id rule identifier
     * @return {@code true} if a rule was removed
     */
    public synchronized boolean unregister(Identifier id) {
        if (id == null) {
            return false;
        }
        boolean removed = this.entries.remove(id) != null;
        if (removed) {
            rebuildSnapshot();
        }
        return removed;
    }

    /**
     * Removes all registered rules.
     */
    public synchronized void clear() {
        if (!this.entries.isEmpty()) {
            this.entries.clear();
            this.snapshot = List.of();
        }
    }

    /**
     * Returns an immutable snapshot of all registered rules sorted by descending priority.
     *
     * @return ordered list of rule entries
     */
    public List<Entry<T>> snapshot() {
        return this.snapshot;
    }

    /**
     * Returns {@code true} when no rules are registered.
     *
     * @return {@code true} if empty
     */
    public boolean isEmpty() {
        return this.snapshot.isEmpty();
    }

    /**
     * Returns the number of registered rules.
     *
     * @return rule count
     */
    public int size() {
        return this.snapshot.size();
    }

    /**
     * Invokes {@code action} for each rule in priority order.
     *
     * @param action callback receiving each rule
     */
    public void forEach(Consumer<T> action) {
        List<Entry<T>> entriesSnapshot = this.snapshot;
        for (Entry<T> entry : entriesSnapshot) {
            action.accept(entry.rule());
        }
    }

    /**
     * Invokes {@code action} for each rule in priority order while {@code continueCondition} holds.
     *
     * @param continueCondition predicate checked before each rule
     * @param action            callback receiving each rule
     */
    public void forEachWhile(BooleanSupplier continueCondition, Consumer<T> action) {
        List<Entry<T>> entriesSnapshot = this.snapshot;
        for (Entry<T> entry : entriesSnapshot) {
            if (!continueCondition.getAsBoolean()) {
                break;
            }
            action.accept(entry.rule());
        }
    }

    private void rebuildSnapshot() {
        List<Entry<T>> sorted = new ArrayList<>(this.entries.values());
        sorted.sort(Comparator.<Entry<T>>comparingInt(Entry::priority).reversed());
        this.snapshot = List.copyOf(sorted);
    }
}
