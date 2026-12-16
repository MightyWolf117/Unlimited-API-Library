package com.unlimited.api.modifier;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;

/**
 * Contract for safe, reversible AI modifications applied to {@link Mob} entities.
 */
public interface IEntityAiModifier {

    /**
     * Applies AI modifications (goals, target goals, or AI flags) to {@code mob},
     * scoped under {@code modifierId} to avoid duplicate goal insertions.
     *
     * @param mob        target mob
     * @param modifierId owning modifier identifier
     */
    void applyAi(Mob mob, Identifier modifierId);

    /**
     * Reverts AI modifications previously applied under {@code modifierId}.
     *
     * @param mob        target mob
     * @param modifierId owning modifier identifier
     */
    default void removeAi(Mob mob, Identifier modifierId) {
    }
}
