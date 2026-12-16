package com.unlimited.client.handler;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.unlimited.Unlimited;
import com.unlimited.client.ui.HudElementLayout;
import com.unlimited.client.ui.HudLayoutEditorScreen;
import com.unlimited.client.ui.IConfigurableHudOverlay;
import com.unlimited.client.ui.IUnlimitedOptionsSubScreen;
import com.unlimited.client.ui.UiRect;
import com.unlimited.client.ui.WeaponViewmodelScreen;
import com.unlimited.engine.RulePriority;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.gui.GuiLayer;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages persistent HUD scaling, per-component mouse drag positioning, visibility,
 * and native integration into Minecraft's Options and Video Settings screens.
 */
public final class HudLayoutHandler {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String CONFIG_FILE_NAME = "unlimited-hud-layout.json";

    private static final List<IConfigurableHudOverlay> REGISTERED_OVERLAYS =
            Collections.synchronizedList(new ArrayList<>());
    private static final Map<Identifier, HudElementLayout> ELEMENT_LAYOUTS = new ConcurrentHashMap<>();

    private static volatile float globalHudScale = 1.0F;
    private static volatile boolean initialized = false;

    private HudLayoutHandler() {
    }

    /**
     * Transformed screen-space rectangle of a HUD overlay.
     *
     * @param x     clamped left X on screen
     * @param y     clamped top Y on screen
     * @param w     scaled width
     * @param h     scaled height
     * @param scale effective scale ({@code globalHudScale * elementScale})
     * @param base  unscaled default bounds
     */
    public record EffectiveBounds(float x, float y, float w, float h, float scale, UiRect base) {
        /**
         * Tests whether cursor coordinates fall inside this transformed rectangle.
         *
         * @param mouseX cursor X
         * @param mouseY cursor Y
         * @return {@code true} if inside bounds
         */
        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= this.x && mouseX <= this.x + this.w && mouseY >= this.y && mouseY <= this.y + this.h;
        }
    }

    private static final class PersistedConfig {
        float globalHudScale = 1.0F;
        Map<String, PersistedElement> elements = new LinkedHashMap<>();
    }

    private static final class PersistedElement {
        double offsetX;
        double offsetY;
        float scale = 1.0F;
        boolean visible = true;
    }

    /**
     * Loads persisted HUD layout configuration from {@code config/unlimited-hud-layout.json}
     * and injects HUD settings controls into Minecraft's native Options and Video Settings screens.
     */
    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        load();
        registerGameSettingsIntegration();
        initialized = true;
    }

    private static void registerGameSettingsIntegration() {
        VisualUiHandler.registerScreenInitPostRule(
                Identifier.fromNamespaceAndPath(Unlimited.MODID, "hud_settings_injection"),
                RulePriority.NORMAL,
                event -> {
                    Screen screen = event.getScreen();
                    if (screen instanceof VideoSettingsScreen && screen instanceof IUnlimitedOptionsSubScreen sub) {
                        OptionsList list = sub.unlimited$getOptionsList();
                        if (list != null) {
                            list.addHeader(Component.translatable("gui.unlimited.hud_options.header"));
                            list.addSmall(
                                    createGlobalScaleSlider(0, 0, 150, 20),
                                    Button.builder(
                                            Component.translatable("gui.unlimited.hud_options.edit_layout"),
                                            b -> Minecraft.getInstance().gui.setScreen(new HudLayoutEditorScreen(screen))
                                    ).bounds(0, 0, 150, 20).build()
                            );
                            list.addSmall(
                                    Button.builder(
                                            Component.translatable("gui.unlimited.viewmodel.open_button"),
                                            b -> Minecraft.getInstance().gui.setScreen(new WeaponViewmodelScreen(screen))
                                    ).bounds(0, 0, 150, 20).build(),
                                    Button.builder(
                                            Component.translatable("gui.unlimited.viewmodel.reset_button"),
                                            b -> ViewmodelConfigHandler.resetAll()
                                    ).bounds(0, 0, 150, 20).build()
                            );
                        }
                    } else if (screen instanceof OptionsScreen) {
                        int btnW = 88;
                        int btnX = Math.min(screen.width - btnW - 6, screen.width / 2 + 106);
                        int btnY = screen.height - 27;
                        event.addListener(
                                Button.builder(
                                        Component.translatable("gui.unlimited.hud_options.short_button"),
                                        b -> Minecraft.getInstance().gui.setScreen(new HudLayoutEditorScreen(screen))
                                ).bounds(btnX, btnY, btnW, 20).build()
                        );
                    }
                }
        );
    }

    /**
     * Creates a reusable native Minecraft slider controlling {@link #getGlobalHudScale()}
     * and saving automatically upon release.
     *
     * @param x      widget X
     * @param y      widget Y
     * @param width  widget width
     * @param height widget height
     * @return configured slider widget
     */
    public static AbstractSliderButton createGlobalScaleSlider(int x, int y, int width, int height) {
        double initial = scaleToNormalized(globalHudScale);
        return new AbstractSliderButton(x, y, width, height, formatGlobalScaleLabel(globalHudScale), initial) {
            @Override
            protected void updateMessage() {
                setMessage(formatGlobalScaleLabel(normalizedToScale(this.value)));
            }

            @Override
            protected void applyValue() {
                setGlobalHudScale(normalizedToScale(this.value));
            }

            @Override
            public void onRelease(MouseButtonEvent event) {
                super.onRelease(event);
                save();
            }
        };
    }

    private static Component formatGlobalScaleLabel(float scale) {
        return Component.translatable("gui.unlimited.hud_options.scale_slider",
                String.format(Locale.ROOT, "%.0f%%", scale * 100.0F));
    }

    /**
     * Converts a scale multiplier in {@code [MIN_SCALE, MAX_SCALE]} to normalized slider {@code [0, 1]}.
     *
     * @param scale scale multiplier
     * @return normalized value {@code 0..1}
     */
    public static double scaleToNormalized(float scale) {
        float clamped = HudElementLayout.clampScale(scale);
        return (clamped - HudElementLayout.MIN_SCALE) / (HudElementLayout.MAX_SCALE - HudElementLayout.MIN_SCALE);
    }

    /**
     * Converts a normalized slider value {@code [0, 1]} to a stepped scale multiplier (5% increments).
     *
     * @param normalized slider value {@code 0..1}
     * @return stepped scale multiplier
     */
    public static float normalizedToScale(double normalized) {
        float raw = HudElementLayout.MIN_SCALE
                + (float) Math.clamp(normalized, 0.0D, 1.0D) * (HudElementLayout.MAX_SCALE - HudElementLayout.MIN_SCALE);
        float stepped = Math.round(raw * 20.0F) / 20.0F;
        return HudElementLayout.clampScale(stepped);
    }

    // =========================================================================
    // Registration & Rendering Transform
    // =========================================================================

    /**
     * Registers a configurable HUD overlay above all vanilla layers.
     *
     * @param overlay configurable overlay
     */
    public static void registerOverlayAboveAll(IConfigurableHudOverlay overlay) {
        registerInternal(overlay);
        VisualUiHandler.registerOverlayAboveAll(wrapOverlay(overlay));
    }

    /**
     * Registers a configurable HUD overlay immediately above {@code targetLayer}.
     *
     * @param targetLayer anchor layer identifier
     * @param overlay     configurable overlay
     */
    public static void registerOverlayAbove(Identifier targetLayer, IConfigurableHudOverlay overlay) {
        registerInternal(overlay);
        VisualUiHandler.registerOverlayAbove(targetLayer, wrapOverlay(overlay));
    }

    /**
     * Registers a configurable HUD overlay immediately below {@code targetLayer}.
     *
     * @param targetLayer anchor layer identifier
     * @param overlay     configurable overlay
     */
    public static void registerOverlayBelow(Identifier targetLayer, IConfigurableHudOverlay overlay) {
        registerInternal(overlay);
        VisualUiHandler.registerOverlayBelow(targetLayer, wrapOverlay(overlay));
    }

    private static void registerInternal(IConfigurableHudOverlay overlay) {
        Objects.requireNonNull(overlay, "overlay must not be null");
        synchronized (REGISTERED_OVERLAYS) {
            REGISTERED_OVERLAYS.removeIf(existing -> existing.getOverlayId().equals(overlay.getOverlayId()));
            REGISTERED_OVERLAYS.add(overlay);
        }
        ELEMENT_LAYOUTS.computeIfAbsent(overlay.getOverlayId(), id -> new HudElementLayout());
    }

    private static com.unlimited.client.ui.IVisualOverlay wrapOverlay(IConfigurableHudOverlay overlay) {
        return new com.unlimited.client.ui.IVisualOverlay() {
            @Override
            public Identifier getOverlayId() {
                return overlay.getOverlayId();
            }

            @Override
            public boolean isOverlayVisible() {
                return overlay.isOverlayVisible() && getLayout(overlay.getOverlayId()).isVisible();
            }

            @Override
            public void renderOverlay(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
                renderTransformed(overlay, graphics, deltaTracker, false);
            }

            @Override
            public GuiLayer toGuiLayer() {
                return (graphics, deltaTracker) -> {
                    if (isOverlayVisible()) {
                        renderOverlay(graphics, deltaTracker);
                    }
                };
            }
        };
    }

    /**
     * Renders {@code overlay} using its persisted global + per-element scale and clamped offset.
     *
     * @param overlay     configurable overlay
     * @param g           graphics context
     * @param dt          frame delta tracker
     * @param previewMode {@code true} to invoke {@link IConfigurableHudOverlay#renderPreview}
     */
    public static void renderTransformed(
            IConfigurableHudOverlay overlay,
            GuiGraphicsExtractor g,
            DeltaTracker dt,
            boolean previewMode
    ) {
        HudElementLayout layout = getLayout(overlay.getOverlayId());
        if (!layout.isVisible() && !previewMode) {
            return;
        }
        EffectiveBounds eb = computeEffectiveBounds(overlay, g.guiWidth(), g.guiHeight());
        g.pose().pushMatrix();
        g.pose().translate(eb.x(), eb.y());
        g.pose().scale(eb.scale(), eb.scale());
        g.pose().translate(-eb.base().x(), -eb.base().y());
        if (previewMode) {
            overlay.renderPreview(g, dt);
        } else {
            overlay.renderOverlay(g, dt);
        }
        g.pose().popMatrix();
    }

    /**
     * Computes the effective transformed screen rectangle of {@code overlay}.
     *
     * @param overlay      target overlay
     * @param screenWidth  logical GUI width
     * @param screenHeight logical GUI height
     * @return effective screen bounds
     */
    public static EffectiveBounds computeEffectiveBounds(
            IConfigurableHudOverlay overlay,
            int screenWidth,
            int screenHeight
    ) {
        HudElementLayout layout = getLayout(overlay.getOverlayId());
        float effScale = overlay.isResizable() ? (globalHudScale * layout.getScale()) : 1.0F;
        UiRect base = overlay.getDefaultBounds(screenWidth, screenHeight);
        float scaledW = base.width() * effScale;
        float scaledH = base.height() * effScale;

        double ox = overlay.isMovable() ? layout.getOffsetX() : 0.0D;
        double oy = overlay.isMovable() ? layout.getOffsetY() : 0.0D;

        float rawX = base.x() + (base.width() - scaledW) * 0.5F + (float) ox;
        float rawY = base.y() + (base.height() - scaledH) * 0.5F + (float) oy;
        float clampedX = Math.clamp(rawX, 0.0F, Math.max(0.0F, screenWidth - scaledW));
        float clampedY = Math.clamp(rawY, 0.0F, Math.max(0.0F, screenHeight - scaledH));

        return new EffectiveBounds(clampedX, clampedY, scaledW, scaledH, effScale, base);
    }

    // =========================================================================
    // Layout Accessors & Persistence
    // =========================================================================

    /**
     * Returns an immutable snapshot of all registered configurable HUD overlays.
     *
     * @return list of configurable overlays
     */
    public static List<IConfigurableHudOverlay> getOverlays() {
        synchronized (REGISTERED_OVERLAYS) {
            return List.copyOf(REGISTERED_OVERLAYS);
        }
    }

    /**
     * Returns the layout configuration for {@code overlayId}, creating a default entry if absent.
     *
     * @param overlayId overlay identifier
     * @return layout entry
     */
    public static HudElementLayout getLayout(Identifier overlayId) {
        Objects.requireNonNull(overlayId, "overlayId must not be null");
        return ELEMENT_LAYOUTS.computeIfAbsent(overlayId, id -> new HudElementLayout());
    }

    /**
     * Returns the global HUD scale multiplier.
     *
     * @return global scale ({@code 0.50 .. 1.75})
     */
    public static float getGlobalHudScale() {
        return globalHudScale;
    }

    /**
     * Updates the global HUD scale multiplier (clamped to {@code [0.50, 1.75]}).
     *
     * @param scale new global scale
     */
    public static void setGlobalHudScale(float scale) {
        globalHudScale = HudElementLayout.clampScale(scale);
    }

    /**
     * Resets all elements and global HUD scale to defaults and persists immediately.
     */
    public static void resetAll() {
        globalHudScale = 1.0F;
        ELEMENT_LAYOUTS.values().forEach(HudElementLayout::reset);
        save();
    }

    private static Path getConfigPath() {
        return FMLPaths.CONFIGDIR.get().resolve(CONFIG_FILE_NAME);
    }

    /**
     * Loads HUD layout settings from disk if present.
     */
    public static synchronized void load() {
        Path path = getConfigPath();
        if (!Files.exists(path)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            PersistedConfig loaded = GSON.fromJson(reader, PersistedConfig.class);
            if (loaded == null) {
                return;
            }
            globalHudScale = HudElementLayout.clampScale(loaded.globalHudScale);
            if (loaded.elements != null) {
                loaded.elements.forEach((key, elem) -> {
                    Identifier id = Identifier.tryParse(key);
                    if (id != null && elem != null) {
                        ELEMENT_LAYOUTS.put(id, new HudElementLayout(elem.offsetX, elem.offsetY, elem.scale, elem.visible));
                    }
                });
            }
        } catch (Exception ex) {
            Unlimited.LOGGER.warn("Failed to read HUD layout config from {}: {}", path, ex.getMessage());
        }
    }

    /**
     * Persists current global HUD scale and all element positions/scales/visibilities to disk.
     */
    public static synchronized void save() {
        Path path = getConfigPath();
        PersistedConfig out = new PersistedConfig();
        out.globalHudScale = globalHudScale;
        ELEMENT_LAYOUTS.forEach((id, layout) -> {
            PersistedElement pe = new PersistedElement();
            pe.offsetX = layout.getOffsetX();
            pe.offsetY = layout.getOffsetY();
            pe.scale = layout.getScale();
            pe.visible = layout.isVisible();
            out.elements.put(id.toString(), pe);
        });

        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(out, writer);
            }
        } catch (IOException ex) {
            Unlimited.LOGGER.warn("Failed to save HUD layout config to {}: {}", path, ex.getMessage());
        }
    }
}
