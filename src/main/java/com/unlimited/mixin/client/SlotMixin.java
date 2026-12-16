package com.unlimited.mixin.client;

import com.unlimited.client.ui.IUnlimitedSlot;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Enables client-side relocation and restoration of vanilla {@link Slot} coordinates
 * so custom container interfaces can freely rearrange slot layouts.
 */
@Mixin(Slot.class)
public abstract class SlotMixin implements IUnlimitedSlot {

    /** Shadowed local X coordinate of the slot. */
    @Shadow
    @Final
    @Mutable
    public int x;

    /** Shadowed local Y coordinate of the slot. */
    @Shadow
    @Final
    @Mutable
    public int y;

    @Unique
    private int unlimited$originalX;

    @Unique
    private int unlimited$originalY;

    @Unique
    private boolean unlimited$positionCaptured = false;

    /** Mixin class constructor (not instantiated directly). */
    protected SlotMixin() {
    }

    @Override
    public void unlimited$setPosition(int x, int y) {
        if (!this.unlimited$positionCaptured) {
            this.unlimited$originalX = this.x;
            this.unlimited$originalY = this.y;
            this.unlimited$positionCaptured = true;
        }
        this.x = x;
        this.y = y;
    }

    @Override
    public void unlimited$restorePosition() {
        if (this.unlimited$positionCaptured) {
            this.x = this.unlimited$originalX;
            this.y = this.unlimited$originalY;
        }
    }
}
