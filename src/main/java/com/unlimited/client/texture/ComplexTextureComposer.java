package com.unlimited.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.unlimited.Unlimited;
import com.unlimited.client.ui.UiAnimator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime CPU-to-GPU compositor backing {@link ComplexTextureSpec} definitions with
 * {@link DynamicTexture} instances managed in Minecraft's {@code TextureManager}.
 * <p>
 * Reads creator PNG assets when provided, synthesizes procedural alloy plating as fallback,
 * evaluates multi-pass {@link TextureAnimationEffect}s throttled to {@code targetFps},
 * and only re-uploads to GPU when time step or item state changes.
 */
public final class ComplexTextureComposer {

    private static final Map<String, ComposedSlot> SLOTS = new ConcurrentHashMap<>();

    private ComplexTextureComposer() {
    }

    private static final class ComposedSlot {
        final Identifier runtimeLocation;
        final DynamicTexture dynamicTexture;
        final int width;
        final int height;
        final int[] basePixels;
        final int[] maskPixels;
        double lastComposeTimeSec = -1.0D;
        int lastStateHash = Integer.MIN_VALUE;

        ComposedSlot(
                Identifier runtimeLocation,
                DynamicTexture dynamicTexture,
                int width,
                int height,
                int[] basePixels,
                int[] maskPixels
        ) {
            this.runtimeLocation = runtimeLocation;
            this.dynamicTexture = dynamicTexture;
            this.width = width;
            this.height = height;
            this.basePixels = basePixels;
            this.maskPixels = maskPixels;
        }
    }

    /**
     * Resolves and updates (if due by {@code targetFps} or state change) the dynamic GPU
     * texture location for {@code spec} and {@code variantKey}.
     *
     * @param spec       texture pipeline specification
     * @param variantKey optional state variant key (e.g. {@code "main"}, {@code "gui"})
     * @param ctx        current animation frame state
     * @return registered GPU texture {@link Identifier} ready for {@code RenderTypes}
     */
    public static Identifier resolveAndUpdate(
            ComplexTextureSpec spec,
            String variantKey,
            TextureAnimationEffect.FrameContext ctx
    ) {
        Objects.requireNonNull(spec, "spec must not be null");
        String safeVariant = (variantKey == null || variantKey.isBlank()) ? "default" : variantKey;
        String slotKey = spec.id() + "#" + safeVariant;

        ComposedSlot slot = SLOTS.computeIfAbsent(slotKey, k -> createSlot(spec, safeVariant));
        double minInterval = 1.0D / spec.targetFps();
        int stateHash = computeStateHash(ctx);

        boolean needsInitial = slot.lastComposeTimeSec < 0.0D;
        boolean stateChanged = stateHash != slot.lastStateHash;
        boolean timeDue = (ctx.timeSeconds() - slot.lastComposeTimeSec) >= minInterval;

        if (needsInitial || stateChanged || (!spec.effects().isEmpty() && timeDue)) {
            composeFrame(spec, slot, ctx);
            slot.lastComposeTimeSec = ctx.timeSeconds();
            slot.lastStateHash = stateHash;
        }
        return slot.runtimeLocation;
    }

    /**
     * Releases all cached {@link DynamicTexture} slots (for example during F3+T resource reload).
     */
    public static void clearAll() {
        Minecraft mc = Minecraft.getInstance();
        for (ComposedSlot slot : SLOTS.values()) {
            mc.execute(() -> mc.getTextureManager().release(slot.runtimeLocation));
        }
        SLOTS.clear();
    }

    private static ComposedSlot createSlot(ComplexTextureSpec spec, String safeVariant) {
        int w = spec.width();
        int h = spec.height();
        int[] basePixels = loadOrSynthesizeBase(spec, w, h);
        int[] maskPixels = loadOrSynthesizeMask(spec, w, h);

        String sanitizedPath = "dynamic/" + spec.id().getNamespace() + "/" + spec.id().getPath()
                + "/" + safeVariant.replaceAll("[^a-zA-Z0-9_.-]", "_");
        Identifier runtimeLoc = Identifier.fromNamespaceAndPath(Unlimited.MODID, sanitizedPath);

        DynamicTexture dynamicTex = new DynamicTexture(() -> runtimeLoc.toString(), w, h, true);
        Minecraft.getInstance().getTextureManager().register(runtimeLoc, dynamicTex);
        return new ComposedSlot(runtimeLoc, dynamicTex, w, h, basePixels, maskPixels);
    }

    private static void composeFrame(
            ComplexTextureSpec spec,
            ComposedSlot slot,
            TextureAnimationEffect.FrameContext ctx
    ) {
        NativeImage pixels = slot.dynamicTexture.getPixels();
        if (pixels == null || pixels.isClosed()) {
            return;
        }
        int w = slot.width;
        int h = slot.height;
        var effects = spec.effects();
        for (int y = 0; y < h; y++) {
            int rowOffset = y * w;
            for (int x = 0; x < w; x++) {
                int idx = rowOffset + x;
                int argb = slot.basePixels[idx];
                int mask = slot.maskPixels[idx];
                for (int e = 0; e < effects.size(); e++) {
                    argb = effects.get(e).shadePixel(x, y, w, h, argb, mask, ctx);
                }
                pixels.setPixel(x, y, argb);
            }
        }
        slot.dynamicTexture.upload();
    }

    private static int computeStateHash(TextureAnimationEffect.FrameContext ctx) {
        int h = Math.round(ctx.heat() * 32.0F);
        h = 31 * h + Math.round(ctx.charge() * 32.0F);
        h = 31 * h + Math.round(ctx.ammoRatio() * 32.0F);
        h = 31 * h + ctx.primaryAccentArgb();
        h = 31 * h + ctx.secondaryAccentArgb();
        return h;
    }

    private static int[] loadOrSynthesizeBase(ComplexTextureSpec spec, int w, int h) {
        int[] fromAsset = tryLoadAssetPixels(spec.baseTexture(), w, h);
        if (fromAsset != null) {
            return fromAsset;
        }
        // Procedural brushed armor alloy + tactical seam highlights fallback
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            float v = (y + 0.5F) / h;
            int rowBase = UiAnimator.lerpColor(spec.proceduralBaseTopArgb(), spec.proceduralBaseBottomArgb(), v);
            for (int x = 0; x < w; x++) {
                float brush = 0.04F * Mth.sin(x * 0.75F + y * 2.1F) + 0.03F * Mth.cos(y * 1.4F);
                int c = applyBrightnessDelta(rowBase, brush);
                // Crisp beveled panel seams
                boolean seam = (x == 0 || y == 0 || x == w - 1 || y == h - 1 || (y == h / 2 && x % 4 != 0));
                if (seam) {
                    c = applyBrightnessDelta(c, -0.14F);
                }
                out[y * w + x] = c;
            }
        }
        return out;
    }

    private static int[] loadOrSynthesizeMask(ComplexTextureSpec spec, int w, int h) {
        int[] fromAsset = tryLoadAssetPixels(spec.maskTexture(), w, h);
        if (fromAsset != null) {
            return fromAsset;
        }
        // Subtle procedural vent/stripe mask when user did not supply an emissive mask PNG
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            float v = (y + 0.5F) / h;
            for (int x = 0; x < w; x++) {
                float u = (x + 0.5F) / w;
                boolean stripe = (v > 0.35F && v < 0.65F && ((x / 3) % 2 == 0))
                        || (u > 0.12F && u < 0.88F && v > 0.14F && v < 0.24F);
                out[y * w + x] = stripe ? 0xFFFFFFFF : 0x33FFFFFF;
            }
        }
        return out;
    }

    private static int @Nullable [] tryLoadAssetPixels(@Nullable Identifier assetLocation, int targetW, int targetH) {
        if (assetLocation == null) {
            return null;
        }
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        Optional<Resource> res = rm.getResource(assetLocation);
        if (res.isEmpty()) {
            return null;
        }
        try (InputStream stream = res.get().open();
             NativeImage src = NativeImage.read(stream)) {
            int srcW = src.getWidth();
            int srcH = src.getHeight();
            int[] out = new int[targetW * targetH];
            for (int y = 0; y < targetH; y++) {
                int sy = Math.min(srcH - 1, (y * srcH) / targetH);
                for (int x = 0; x < targetW; x++) {
                    int sx = Math.min(srcW - 1, (x * srcW) / targetW);
                    out[y * targetW + x] = src.getPixel(sx, sy);
                }
            }
            return out;
        } catch (IOException ex) {
            Unlimited.LOGGER.warn("Failed to read dynamic texture asset {}: {}", assetLocation, ex.getMessage());
            return null;
        }
    }

    private static int applyBrightnessDelta(int argb, float delta) {
        int a = (argb >>> 24) & 0xFF;
        int d = Math.round(delta * 255.0F);
        int r = Math.clamp(((argb >>> 16) & 0xFF) + d, 0, 255);
        int g = Math.clamp(((argb >>> 8) & 0xFF) + d, 0, 255);
        int b = Math.clamp((argb & 0xFF) + d, 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
