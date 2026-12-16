package com.unlimited.client.ui;

/**
 * Internal mixin contract enabling {@link net.minecraft.world.inventory.Slot} coordinates
 * to be dynamically repositioned and restored by custom container windows.
 */
public interface IUnlimitedSlot {

    /**
     * Moves this slot to {@code (x, y)} in container-local coordinates, preserving its original
     * coordinates on first relocation.
     *
     * @param x new local X coordinate
     * @param y new local Y coordinate
     */
    void unlimited$setPosition(int x, int y);

    /**
     * Restores this slot's original coordinates if it was previously relocated.
     */
    void unlimited$restorePosition();
}
