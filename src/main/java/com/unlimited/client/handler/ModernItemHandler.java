package com.unlimited.client.handler;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.unlimited.Unlimited;
import com.unlimited.client.model.item.DiegeticSurfaceSpec;
import com.unlimited.client.model.item.ItemAutoFitter;
import com.unlimited.client.model.item.ModernItemJsonLoader;
import com.unlimited.client.model.item.Pseudo3dModelDefinition;
import com.unlimited.client.renderer.item.IDiegeticSurfaceRenderer;
import com.unlimited.client.renderer.item.IItemAnimationProvider;
import com.unlimited.client.renderer.item.ModernItemRenderContext;
import com.unlimited.client.renderer.item.UnlimitedItemModel;
import com.unlimited.client.texture.ComplexTextureComposer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central client handler for modern 3D &amp; pseudo-3D item rendering, asset normalization,
 * complex procedural/asset texture animation, and 3D diegetic weapon interfaces.
 * <p>
 * Mods and resource packs can deliver assets either programmatically ({@link #registerModel})
 * or declaratively via {@code assets/<modid>/unlimited/items/<name>.json}; the handler
 * automatically normalizes scales, generates per-context display transforms, and hot-reloads
 * textures and definitions on resource reload (F3+T).
 */
public final class ModernItemHandler {

    private static final String ASSET_FOLDER = "unlimited/items";
    private static final Identifier WHITE_TEXTURE_ID =
            Identifier.fromNamespaceAndPath(Unlimited.MODID, "dynamic/white_pixel");

    private static final Map<Identifier, Pseudo3dModelDefinition> REGISTERED_DEFINITIONS = new ConcurrentHashMap<>();
    private static final Map<Identifier, Pseudo3dModelDefinition> ASSET_DEFINITIONS = new ConcurrentHashMap<>();
    private static final Map<Identifier, ItemAutoFitter.FittedModel> FITTED_CACHE = new ConcurrentHashMap<>();
    private static final Map<Item, IItemAnimationProvider> ITEM_PROVIDERS = new ConcurrentHashMap<>();
    private static final Map<Identifier, IItemAnimationProvider> MODEL_PROVIDERS = new ConcurrentHashMap<>();
    private static final Map<Item, Identifier> ITEM_MODEL_ASSOCIATIONS = new ConcurrentHashMap<>();
    private static final Map<String, IDiegeticSurfaceRenderer> DIEGETIC_RENDERERS = new ConcurrentHashMap<>();

    private static volatile boolean whiteTextureRegistered = false;

    private static final IDiegeticSurfaceRenderer DEFAULT_DIEGETIC_RENDERER =
            (pose, collector, surface, ctx, packedLight) -> {
                float hw = surface.width() * 0.5F;
                float hh = surface.height() * 0.5F;
                float border = Math.min(surface.bezelThickness(), Math.min(hw, hh) * 0.45F);
                int accent = surface.accentArgb() != 0 ? surface.accentArgb() : ctx.primaryAccentArgb();
                Identifier whiteTex = getWhiteTexture();

                collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(whiteTex), (p, vc) -> {
                    Matrix4f m = p.pose();
                    Vector3f n = p.transformNormal(new Vector3f(0.0F, 0.0F, 1.0F), new Vector3f());
                    // Outer dark bezel
                    emitQuad(m, vc, -hw, -hh, hw, hh, 0.0F, surface.bezelArgb(), surface.bezelArgb(), n);
                    // Inner lit screen gradient
                    emitQuad(m, vc, -hw + border, -hh + border, hw - border, hh - border, 0.008F,
                            surface.bgBottomArgb(), surface.bgTopArgb(), n);
                    // Accent top/bottom trim bars
                    float trimH = Math.max(border * 0.35F, hh * 0.08F);
                    emitQuad(m, vc, -hw + border, hh - border - trimH, hw - border, hh - border, 0.014F,
                            accent, accent, n);
                    emitQuad(m, vc, -hw + border, -hh + border, hw - border, -hh + border + trimH, 0.014F,
                            accent, accent, n);
                });

                String text = !ctx.displayLabel().isEmpty() ? ctx.displayLabel() : surface.defaultLabel();
                if (!text.isEmpty()) {
                    renderCrispScreenText(pose, collector, text, surface.width() - border * 2.4F,
                            surface.height() - border * 2.4F, 0.022F, accent);
                }
            };

    private ModernItemHandler() {
    }

    // =========================================================================
    // Modder Registration API
    // =========================================================================

    /**
     * Registers (or overrides) a programmatic pseudo-3D item model definition and caches its auto-fit result.
     *
     * @param definition model definition built in arbitrary creator coordinates
     */
    public static void registerModel(Pseudo3dModelDefinition definition) {
        Objects.requireNonNull(definition, "definition must not be null");
        REGISTERED_DEFINITIONS.put(definition.id(), definition);
        FITTED_CACHE.put(definition.id(), ItemAutoFitter.fit(definition));
    }

    /**
     * Binds a dynamic runtime animation &amp; telemetry provider to a specific Minecraft {@link Item}.
     *
     * @param item     target item
     * @param provider animation/state provider
     */
    public static void registerItemAnimationProvider(Item item, IItemAnimationProvider provider) {
        Objects.requireNonNull(item, "item must not be null");
        Objects.requireNonNull(provider, "provider must not be null");
        ITEM_PROVIDERS.put(item, provider);
    }

    /**
     * Binds a dynamic runtime animation &amp; telemetry provider to a model definition identifier.
     *
     * @param modelId  model definition id
     * @param provider animation/state provider
     */
    public static void registerModelAnimationProvider(Identifier modelId, IItemAnimationProvider provider) {
        Objects.requireNonNull(modelId, "modelId must not be null");
        Objects.requireNonNull(provider, "provider must not be null");
        MODEL_PROVIDERS.put(modelId, provider);
    }

    /**
     * Associates a Minecraft {@link Item} with its resolved pseudo-3D model identifier for posture lookup.
     *
     * @param item    target item
     * @param modelId pseudo-3D model identifier
     */
    public static void associateItemWithModel(Item item, Identifier modelId) {
        ITEM_MODEL_ASSOCIATIONS.putIfAbsent(item, modelId);
    }

    /**
     * Returns the pseudo-3D model identifier associated with {@code item}, if any.
     *
     * @param item target item
     * @return associated model identifier or {@code null}
     */
    public static @Nullable Identifier getAssociatedModelId(Item item) {
        return ITEM_MODEL_ASSOCIATIONS.get(item);
    }

    /**
     * Registers a custom 3D diegetic interface renderer for a named {@link DiegeticSurfaceSpec#surfaceId()}.
     *
     * @param surfaceId screen identifier
     * @param renderer  3D diegetic UI renderer
     */
    public static void registerDiegeticRenderer(String surfaceId, IDiegeticSurfaceRenderer renderer) {
        Objects.requireNonNull(surfaceId, "surfaceId must not be null");
        Objects.requireNonNull(renderer, "renderer must not be null");
        DIEGETIC_RENDERERS.put(surfaceId, renderer);
    }

    /**
     * Resolves an auto-fitted model from programmatic definitions, reloaded JSON assets, or on-demand loading.
     *
     * @param id model definition id
     * @return fitted model metadata, or {@code null} if missing
     */
    public static ItemAutoFitter.@Nullable FittedModel resolveFittedModel(Identifier id) {
        ItemAutoFitter.FittedModel cached = FITTED_CACHE.get(id);
        if (cached != null) {
            return cached;
        }
        Pseudo3dModelDefinition def = REGISTERED_DEFINITIONS.get(id);
        if (def == null) {
            def = ASSET_DEFINITIONS.get(id);
        }
        if (def == null) {
            def = tryLoadSingleAsset(id);
            if (def != null) {
                ASSET_DEFINITIONS.put(id, def);
            }
        }
        if (def == null) {
            return null;
        }
        ItemAutoFitter.FittedModel fitted = ItemAutoFitter.fit(def);
        FITTED_CACHE.put(id, fitted);
        return fitted;
    }

    /**
     * Resolves the animation provider for {@code item} / {@code modelId}, falling back to
     * {@link IItemAnimationProvider#DEFAULT}.
     *
     * @param item    target item
     * @param modelId target model definition identifier
     * @return resolved animation provider
     */
    public static IItemAnimationProvider getAnimationProvider(Item item, Identifier modelId) {
        IItemAnimationProvider byItem = ITEM_PROVIDERS.get(item);
        if (byItem != null) {
            return byItem;
        }
        IItemAnimationProvider byModel = MODEL_PROVIDERS.get(modelId);
        return byModel != null ? byModel : IItemAnimationProvider.DEFAULT;
    }

    /**
     * Resolves the diegetic surface renderer for {@code surfaceId}.
     *
     * @param surfaceId screen identifier
     * @return resolved diegetic renderer
     */
    public static IDiegeticSurfaceRenderer getDiegeticRenderer(String surfaceId) {
        return DIEGETIC_RENDERERS.getOrDefault(surfaceId, DEFAULT_DIEGETIC_RENDERER);
    }

    /**
     * Helper rendering crisp centered 3D text onto a diegetic display surface facing {@code +Z}.
     *
     * @param pose       surface-local pose at {@code (0, 0, 0)} center
     * @param collector  node collector
     * @param text       text string
     * @param maxWidth   available width on screen
     * @param maxHeight  available height on screen
     * @param zOffset    forward Z offset above screen quad to prevent z-fighting
     * @param colorArgb  text ARGB color
     */
    public static void renderCrispScreenText(
            PoseStack pose,
            SubmitNodeCollector collector,
            String text,
            float maxWidth,
            float maxHeight,
            float zOffset,
            int colorArgb
    ) {
        Font font = Minecraft.getInstance().font;
        int pixelWidth = Math.max(1, font.width(text));
        float scaleX = maxWidth / (pixelWidth + 2.0F);
        float scaleY = maxHeight / 10.0F;
        float textScale = Math.min(scaleX, scaleY);

        pose.pushPose();
        pose.translate(0.0F, 0.0F, zOffset);
        pose.scale(textScale, -textScale, textScale);
        FormattedCharSequence seq = Component.literal(text).getVisualOrderText();
        float drawX = -pixelWidth * 0.5F;
        float drawY = -4.0F;
        collector.submitText(
                pose,
                drawX,
                drawY,
                seq,
                false,
                Font.DisplayMode.POLYGON_OFFSET,
                LightCoordsUtil.FULL_BRIGHT,
                colorArgb,
                0,
                0
        );
        pose.popPose();
    }

    /**
     * Emits a front-facing ({@code +Z}) textured quad into {@code vc}.
     *
     * @param mat        transformation matrix
     * @param vc         vertex consumer
     * @param minX       left X
     * @param minY       bottom Y
     * @param maxX       right X
     * @param maxY       top Y
     * @param z          quad Z depth
     * @param bottomArgb bottom edge ARGB color
     * @param topArgb    top edge ARGB color
     * @param normal     unit surface normal
     */
    public static void emitQuad(
            Matrix4f mat,
            VertexConsumer vc,
            float minX,
            float minY,
            float maxX,
            float maxY,
            float z,
            int bottomArgb,
            int topArgb,
            Vector3f normal
    ) {
        float nx = normal.x(), ny = normal.y(), nz = normal.z();
        vc.addVertex(mat, minX, minY, z)
                .setColor(bottomArgb).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(nx, ny, nz);
        vc.addVertex(mat, maxX, minY, z)
                .setColor(bottomArgb).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(nx, ny, nz);
        vc.addVertex(mat, maxX, maxY, z)
                .setColor(topArgb).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(nx, ny, nz);
        vc.addVertex(mat, minX, maxY, z)
                .setColor(topArgb).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(nx, ny, nz);
    }

    /**
     * Returns a registered 4x4 opaque white GPU texture for vector/diegetic surfaces.
     *
     * @return white fallback texture location
     */
    public static Identifier getWhiteTexture() {
        if (!whiteTextureRegistered) {
            synchronized (ModernItemHandler.class) {
                if (!whiteTextureRegistered) {
                    NativeImage img = new NativeImage(4, 4, true);
                    for (int y = 0; y < 4; y++) {
                        for (int x = 0; x < 4; x++) {
                            img.setPixel(x, y, 0xFFFFFFFF);
                        }
                    }
                    DynamicTexture tex = new DynamicTexture(() -> WHITE_TEXTURE_ID.toString(), img);
                    Minecraft.getInstance().getTextureManager().register(WHITE_TEXTURE_ID, tex);
                    whiteTextureRegistered = true;
                }
            }
        }
        return WHITE_TEXTURE_ID;
    }

    // =========================================================================
    // Mod-Bus Registration & Hot Reload
    // =========================================================================

    /**
     * Mod-bus listener registering {@code unlimited:modern_item} item model codec.
     *
     * @param event item model registration event
     */
    public static void onRegisterItemModels(RegisterItemModelsEvent event) {
        event.register(
                Identifier.fromNamespaceAndPath(Unlimited.MODID, "modern_item"),
                UnlimitedItemModel.Unbaked.MAP_CODEC
        );
    }

    /**
     * Mod-bus listener installing resource-reload auto-discovery for {@code unlimited/items/*.json}.
     *
     * @param event client reload listener event
     */
    public static void onAddClientReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(
                Identifier.fromNamespaceAndPath(Unlimited.MODID, "modern_item_assets"),
                (ResourceManagerReloadListener) ModernItemHandler::reloadAssets
        );
    }

    private static void reloadAssets(ResourceManager rm) {
        ASSET_DEFINITIONS.clear();
        FITTED_CACHE.clear();
        ComplexTextureComposer.clearAll();

        Map<Identifier, Resource> found = rm.listResources(ASSET_FOLDER, id -> id.getPath().endsWith(".json"));
        for (Map.Entry<Identifier, Resource> entry : found.entrySet()) {
            Identifier fileId = entry.getKey();
            String path = fileId.getPath();
            String prefix = ASSET_FOLDER + "/";
            if (!path.startsWith(prefix) || !path.endsWith(".json")) {
                continue;
            }
            String modelName = path.substring(prefix.length(), path.length() - 5);
            Identifier defId = Identifier.fromNamespaceAndPath(fileId.getNamespace(), modelName);
            try (Reader reader = new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8)) {
                Pseudo3dModelDefinition parsed = ModernItemJsonLoader.parse(defId, reader);
                ASSET_DEFINITIONS.put(defId, parsed);
            } catch (Exception ex) {
                Unlimited.LOGGER.error("Failed parsing modern item model asset {}: {}", fileId, ex.getMessage());
            }
        }

        // Re-populate fitted cache for programmatic registrations (if any)
        for (Map.Entry<Identifier, Pseudo3dModelDefinition> entry : REGISTERED_DEFINITIONS.entrySet()) {
            FITTED_CACHE.put(entry.getKey(), ItemAutoFitter.fit(entry.getValue()));
        }

        Unlimited.LOGGER.info("Loaded {} data-driven modern 3D item model assets", ASSET_DEFINITIONS.size());
    }

    private static @Nullable Pseudo3dModelDefinition tryLoadSingleAsset(Identifier defId) {
        Identifier fileLoc = Identifier.fromNamespaceAndPath(
                defId.getNamespace(),
                ASSET_FOLDER + "/" + defId.getPath() + ".json"
        );
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        Optional<Resource> res = rm.getResource(fileLoc);
        if (res.isEmpty()) {
            return null;
        }
        try (Reader reader = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
            return ModernItemJsonLoader.parse(defId, reader);
        } catch (IOException | RuntimeException ex) {
            Unlimited.LOGGER.error("Failed lazy-loading modern item asset {}: {}", fileLoc, ex.getMessage());
            return null;
        }
    }
}
