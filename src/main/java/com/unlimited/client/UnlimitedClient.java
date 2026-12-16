package com.unlimited.client;

import com.unlimited.Unlimited;
import com.unlimited.client.handler.HudLayoutHandler;
import com.unlimited.client.handler.ModernItemHandler;
import com.unlimited.client.handler.ViewmodelConfigHandler;
import com.unlimited.client.handler.VisualModelHandler;
import com.unlimited.client.handler.VisualUiHandler;
import com.unlimited.client.ui.HudLayoutEditorScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Client-only entrypoint for Unlimited.
 * <p>
 * Binds client mod-bus listeners for HUD layers, persistent HUD layout settings,
 * entity model definitions, renderers, and baked model modifications without loading
 * client classes on dedicated servers.
 */
@Mod(value = Unlimited.MODID, dist = Dist.CLIENT)
public class UnlimitedClient {

    /**
     * Initializes Unlimited's client-side visual handlers on the mod event bus.
     *
     * @param modEventBus  the mod-specific event bus
     * @param modContainer the NeoForge mod container
     */
    public UnlimitedClient(IEventBus modEventBus, ModContainer modContainer) {
        HudLayoutHandler.initialize();
        ViewmodelConfigHandler.initialize();
        modContainer.registerExtensionPoint(
                IConfigScreenFactory.class,
                (container, parent) -> new HudLayoutEditorScreen(parent)
        );

        modEventBus.addListener(VisualUiHandler::onRegisterGuiLayers);
        modEventBus.addListener(ModernItemHandler::onRegisterItemModels);
        modEventBus.addListener(ModernItemHandler::onAddClientReloadListeners);
        modEventBus.addListener(VisualModelHandler::onRegisterLayerDefinitions);
        modEventBus.addListener(VisualModelHandler::onRegisterRenderers);
        modEventBus.addListener(VisualModelHandler::onAddLayers);
        modEventBus.addListener(VisualModelHandler::onModifyBakingResult);
        Unlimited.LOGGER.info("Unlimited client visual handlers initialized");
    }
}
