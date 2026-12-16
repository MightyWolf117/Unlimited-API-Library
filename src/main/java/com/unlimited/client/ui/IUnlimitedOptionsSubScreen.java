package com.unlimited.client.ui;

import net.minecraft.client.gui.components.OptionsList;
import org.jspecify.annotations.Nullable;

/**
 * Internal mixin contract exposing {@link OptionsList} from {@link net.minecraft.client.gui.screens.options.OptionsSubScreen}
 * so Unlimited can inject native HUD settings directly into Minecraft's Video Settings screen.
 */
public interface IUnlimitedOptionsSubScreen {

    /**
     * Returns the {@link OptionsList} owned by this options sub-screen, or {@code null} if not initialized.
     *
     * @return options list or {@code null}
     */
    @Nullable
    OptionsList unlimited$getOptionsList();
}
