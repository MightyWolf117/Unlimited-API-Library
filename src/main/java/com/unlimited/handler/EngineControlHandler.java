package com.unlimited.handler;

import com.unlimited.Unlimited;
import com.unlimited.engine.EnginePolicy;
import net.neoforged.bus.api.IEventBus;

/**
 * Top-level coordinator for the Unlimited engine handlers.
 * <p>
 * Binds mod-bus listeners during mod initialization and provides unified
 * access to reset or inspect the engine state.
 */
public final class EngineControlHandler {

    private static volatile boolean initialized = false;

    private EngineControlHandler() {
    }

    /**
     * Initializes the Unlimited engine handlers and binds required mod-bus listeners.
     *
     * @param modEventBus the mod-specific event bus
     */
    public static synchronized void initialize(IEventBus modEventBus) {
        if (initialized) {
            return;
        }
        modEventBus.addListener(EntityLifecycleHandler::onAttributeModification);
        modEventBus.addListener(EntityModifierHandler::onAttributeModification);
        initialized = true;
        Unlimited.LOGGER.info(
                "Unlimited EngineControlHandler active (unlockAttributeLimits={}, allowZeroDamageAttacks={})",
                EnginePolicy.isUnlockAttributeLimits(),
                EnginePolicy.isAllowZeroDamagePlayerAttacks()
        );
    }

    /**
     * Returns whether {@link #initialize(IEventBus)} has completed.
     *
     * @return {@code true} if initialized
     */
    public static boolean isInitialized() {
        return initialized;
    }

    /**
     * Resets all handler registries, attribute limit overrides, and engine policies to defaults.
     * Intended primarily for test isolation or full runtime reload scenarios.
     */
    public static void resetAll() {
        AttributeLimitHandler.clearOverrides();
        EntityStatsHandler.clearAll();
        EntityStandardizationHandler.clearAll();
        EntityModifierHandler.clearAll();
        CombatEngineHandler.clearAll();
        EntityLifecycleHandler.clearAll();
        InteractionHandler.clearAll();
        EnginePolicy.resetDefaults();
    }
}
