package com.unlimited;

import com.mojang.logging.LogUtils;
import com.unlimited.handler.EngineControlHandler;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;

/**
 * Main entrypoint for the Unlimited API library mod.
 */
@Mod(Unlimited.MODID)
public class Unlimited {

    /**
     * Unique mod identifier for Unlimited.
     */
    public static final String MODID = "unlimited";

    /**
     * Shared SLF4J logger for the Unlimited API.
     */
    public static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Initializes the Unlimited library mod and registers lifecycle listeners.
     *
     * @param modEventBus  the mod-specific event bus
     * @param modContainer the NeoForge mod container
     */
    public Unlimited(IEventBus modEventBus, ModContainer modContainer) {
        EngineControlHandler.initialize(modEventBus);
        modEventBus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("Unlimited API initialized (modId={})", MODID);
    }
}
