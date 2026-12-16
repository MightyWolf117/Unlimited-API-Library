package com.unlimited.client.handler;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.unlimited.Unlimited;
import com.unlimited.client.ui.UiAnimator;
import com.unlimited.client.ui.WeaponViewmodelSettings;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.loading.FMLPaths;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages persistent first-person weapon viewmodel height/depth/angle adjustments,
 * recoil kick and vertical drop multipliers, and live preview impulses stored in
 * {@code config/unlimited-viewmodel.json}.
 */
public final class ViewmodelConfigHandler {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String CONFIG_FILE_NAME = "unlimited-viewmodel.json";

    private static final WeaponViewmodelSettings GLOBAL_SETTINGS = new WeaponViewmodelSettings();
    private static final Map<Identifier, WeaponViewmodelSettings> MODEL_OVERRIDES = new ConcurrentHashMap<>();

    private static volatile boolean initialized = false;
    private static volatile float previewRecoilStartSec = -100.0F;
    private static volatile float previewReloadStartSec = -100.0F;

    private ViewmodelConfigHandler() {
    }

    private static final int CURRENT_CONFIG_VERSION = 2;

    private static final class PersistedFile {
        int configVersion = CURRENT_CONFIG_VERSION;
        WeaponViewmodelSettings global = new WeaponViewmodelSettings();
        Map<String, WeaponViewmodelSettings> models = new LinkedHashMap<>();
    }

    /**
     * Loads persisted viewmodel &amp; recoil adjustments from disk once.
     */
    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        load();
        initialized = true;
    }

    /**
     * Returns the global persistent first-person viewmodel &amp; recoil settings.
     *
     * @return mutable global settings
     */
    public static WeaponViewmodelSettings getGlobalSettings() {
        return GLOBAL_SETTINGS;
    }

    /**
     * Resolves active settings for {@code modelId}, falling back to global settings if no
     * model-specific override was configured.
     *
     * @param modelId target model definition identifier
     * @return active settings instance
     */
    public static WeaponViewmodelSettings getEffectiveSettings(@Nullable Identifier modelId) {
        if (modelId != null) {
            WeaponViewmodelSettings custom = MODEL_OVERRIDES.get(modelId);
            if (custom != null) {
                return custom;
            }
        }
        return GLOBAL_SETTINGS;
    }

    /**
     * Checks whether a model currently has dedicated per-model viewmodel settings.
     *
     * @param modelId model identifier
     * @return {@code true} if overridden
     */
    public static boolean hasModelOverride(Identifier modelId) {
        return MODEL_OVERRIDES.containsKey(modelId);
    }

    /**
     * Creates or retrieves per-model viewmodel settings initialized from global defaults.
     *
     * @param modelId target model identifier
     * @return per-model mutable settings
     */
    public static WeaponViewmodelSettings getOrCreateModelOverride(Identifier modelId) {
        return MODEL_OVERRIDES.computeIfAbsent(modelId, id -> {
            WeaponViewmodelSettings copy = new WeaponViewmodelSettings();
            copy.copyFrom(GLOBAL_SETTINGS);
            return copy;
        });
    }

    /**
     * Removes any model-specific override so {@code modelId} inherits global viewmodel settings.
     *
     * @param modelId model identifier
     */
    public static void clearModelOverride(Identifier modelId) {
        MODEL_OVERRIDES.remove(modelId);
    }

    /**
     * Triggers a simulated recoil impulse used by live preview screens.
     */
    public static void triggerPreviewRecoil() {
        previewRecoilStartSec = UiAnimator.timeSeconds();
    }

    /**
     * Triggers a simulated reload cycle used by live preview screens.
     */
    public static void triggerPreviewReload() {
        previewReloadStartSec = UiAnimator.timeSeconds();
    }

    /**
     * Samples the active preview recoil impulse {@code [0..1]}.
     *
     * @return preview recoil scalar
     */
    public static float samplePreviewRecoil() {
        float dt = UiAnimator.timeSeconds() - previewRecoilStartSec;
        if (dt < 0.0F || dt > 0.45F) {
            return 0.0F;
        }
        return (float) Math.exp(-dt * 10.5D);
    }

    /**
     * Samples the active preview reload progress {@code [0..1]}.
     *
     * @return preview reload progress
     */
    public static float samplePreviewReload() {
        float dt = UiAnimator.timeSeconds() - previewReloadStartSec;
        if (dt <= 0.0F || dt >= 1.2F) {
            return 0.0F;
        }
        return dt / 1.2F;
    }

    /**
     * Resets global settings and all model overrides to factory defaults and persists.
     */
    public static void resetAll() {
        GLOBAL_SETTINGS.reset();
        MODEL_OVERRIDES.clear();
        save();
    }

    /**
     * Persists viewmodel and recoil settings to {@code config/unlimited-viewmodel.json}.
     */
    public static synchronized void save() {
        Path path = getConfigPath();
        PersistedFile file = new PersistedFile();
        file.global.copyFrom(GLOBAL_SETTINGS);
        for (Map.Entry<Identifier, WeaponViewmodelSettings> e : MODEL_OVERRIDES.entrySet()) {
            WeaponViewmodelSettings copy = new WeaponViewmodelSettings();
            copy.copyFrom(e.getValue());
            file.models.put(e.getKey().toString(), copy);
        }
        try {
            Files.createDirectories(path.getParent());
            try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(file, w);
            }
        } catch (IOException ex) {
            Unlimited.LOGGER.error("Failed saving Unlimited viewmodel config to {}: {}", path, ex.getMessage());
        }
    }

    /**
     * Reloads persisted viewmodel settings from {@code config/unlimited-viewmodel.json}.
     */
    public static synchronized void load() {
        Path path = getConfigPath();
        if (!Files.exists(path)) {
            return;
        }
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            PersistedFile loaded = GSON.fromJson(r, PersistedFile.class);
            if (loaded == null) {
                return;
            }
            if (loaded.configVersion < CURRENT_CONFIG_VERSION) {
                GLOBAL_SETTINGS.reset();
                MODEL_OVERRIDES.clear();
                save();
                return;
            }
            if (loaded.global != null) {
                GLOBAL_SETTINGS.copyFrom(loaded.global);
            }
            MODEL_OVERRIDES.clear();
            if (loaded.models != null) {
                for (Map.Entry<String, WeaponViewmodelSettings> e : loaded.models.entrySet()) {
                    if (e.getValue() == null) {
                        continue;
                    }
                    try {
                        Identifier id = Identifier.parse(e.getKey());
                        WeaponViewmodelSettings sanitized = new WeaponViewmodelSettings();
                        sanitized.copyFrom(e.getValue());
                        MODEL_OVERRIDES.put(id, sanitized);
                    } catch (Exception ignored) {
                        Unlimited.LOGGER.warn("Skipping invalid viewmodel key '{}' in {}", e.getKey(), path);
                    }
                }
            }
        } catch (Exception ex) {
            Unlimited.LOGGER.warn("Failed reading viewmodel config {}, keeping defaults: {}", path, ex.getMessage());
        }
    }

    private static Path getConfigPath() {
        return FMLPaths.CONFIGDIR.get().resolve(CONFIG_FILE_NAME);
    }
}
