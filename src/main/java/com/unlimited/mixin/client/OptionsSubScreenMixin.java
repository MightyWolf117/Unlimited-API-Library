package com.unlimited.mixin.client;

import com.unlimited.client.ui.IUnlimitedOptionsSubScreen;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Exposes {@link OptionsSubScreen#list} via {@link IUnlimitedOptionsSubScreen}.
 */
@Mixin(OptionsSubScreen.class)
public abstract class OptionsSubScreenMixin implements IUnlimitedOptionsSubScreen {

    /** Shadowed options list widget of the sub-screen. */
    @Shadow
    protected @Nullable OptionsList list;

    /** Mixin class constructor (not instantiated directly). */
    protected OptionsSubScreenMixin() {
    }

    @Override
    public @Nullable OptionsList unlimited$getOptionsList() {
        return this.list;
    }
}
