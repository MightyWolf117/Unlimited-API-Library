package com.unlimited.client.texture;

import com.unlimited.client.ui.UiAnimator;
import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * Per-pixel procedural shader/compositor effect evaluated over layered textures to produce
 * complex, state-driven animations (energy waves, holographic scanlines, barrel heat glow,
 * plasma interference, circuit pulses, and progressive charge bars) beyond basic spritesheet loops.
 */
@FunctionalInterface
public interface TextureAnimationEffect {

    /**
     * Runtime frame parameters supplied to texture effects.
     *
     * @param timeSeconds         continuous client time in seconds
     * @param heat                weapon/tool heat level {@code [0..1]}
     * @param charge              weapon/tool charge level {@code [0..1]}
     * @param ammoRatio           remaining ammo ratio {@code [0..1]}
     * @param recoil              recoil impulse {@code [0..1]}
     * @param reload              reload progress {@code [0..1]}
     * @param primaryAccentArgb   primary state accent ARGB color
     * @param secondaryAccentArgb secondary state accent ARGB color
     */
    record FrameContext(
            float timeSeconds,
            float heat,
            float charge,
            float ammoRatio,
            float recoil,
            float reload,
            int primaryAccentArgb,
            int secondaryAccentArgb
    ) {
        /** Default idle context. */
        public static final FrameContext IDLE = new FrameContext(
                0.0F, 0.0F, 1.0F, 1.0F, 0.0F, 0.0F, 0xFF38BDF8, 0xFFFACC15
        );
    }

    /**
     * Computes the updated ARGB color for pixel {@code (x, y)}.
     *
     * @param x        pixel X coordinate
     * @param y        pixel Y coordinate
     * @param width    texture width in pixels
     * @param height   texture height in pixels
     * @param baseArgb current ARGB color at {@code (x, y)}
     * @param maskArgb optional mask pixel ARGB at {@code (x, y)} (or {@code 0} if absent)
     * @param ctx      current frame state parameters
     * @return shaded ARGB color
     */
    int shadePixel(int x, int y, int width, int height, int baseArgb, int maskArgb, FrameContext ctx);

    /**
     * Declarative JSON/API effect specification instantiated into a {@link TextureAnimationEffect}.
     */
    final class EffectSpec {
        /** Creates an effect specification with default parameters. */
        public EffectSpec() {
        }

        /** Effect type name (e.g. {@code energy_pulse}, {@code scanline_shimmer}, {@code heat_glow}). */
        public String type = "energy_pulse";
        /** Wave/fill axis ({@code u}, {@code v}, {@code diagonal}, {@code radial}). */
        public String axis = "u";
        /** Animation cycle speed multiplier. */
        public float speed = 2.0F;
        /** Spatial wave frequency. */
        public float frequency = 6.0F;
        /** Effect intensity {@code [0..1]}. */
        public float intensity = 0.85F;
        /** Activation threshold (used by thermal heat glow). */
        public float threshold = 0.08F;
        /** Whether to modulate contribution by mask pixels. */
        public boolean useMask = true;
        /** Minimum U bound for charge meter effects. */
        public float minU = 0.0F;
        /** Minimum V bound for charge meter effects. */
        public float minV = 0.0F;
        /** Maximum U bound for charge meter effects. */
        public float maxU = 1.0F;
        /** Maximum V bound for charge meter effects. */
        public float maxV = 1.0F;
        /** Explicit tint ARGB color or {@code 0} for runtime accent. */
        public int colorArgb = 0;

        /**
         * Compiles this declarative specification into an executable pixel shader effect.
         *
         * @return compiled effect instance
         */
        public TextureAnimationEffect compile() {
            String kind = (this.type == null ? "energy_pulse" : this.type).toLowerCase(Locale.ROOT);
            return switch (kind) {
                case "scanline_shimmer", "scanline" -> scanlineShimmer(
                        this.speed, this.frequency, this.intensity, this.useMask, this.colorArgb
                );
                case "heat_glow", "heat" -> heatGlow(
                        this.threshold, this.intensity, this.useMask
                );
                case "plasma_flow", "plasma" -> plasmaFlow(
                        this.speed, this.frequency, this.intensity, this.useMask
                );
                case "circuit_pulse", "panel_circuit" -> circuitPulse(
                        this.speed, this.frequency, this.intensity, this.useMask
                );
                case "charge_meter", "ammo_bar" -> chargeMeter(
                        this.axis, this.minU, this.minV, this.maxU, this.maxV, this.intensity, this.colorArgb
                );
                default -> energyPulse(
                        this.axis, this.speed, this.frequency, this.intensity, this.useMask, this.colorArgb
                );
            };
        }
    }

    /**
     * Traveling energy pulse wave along U, V, diagonal, or radial coordinates.
     *
     * @param axis      wave axis ({@code "u"}, {@code "v"}, {@code "diagonal"}, or {@code "radial"})
     * @param speed     wave cycle speed in Hz
     * @param frequency spatial cycles across the texture
     * @param intensity blend strength {@code [0..1]}
     * @param useMask   whether to modulate strength by the mask luminance/alpha
     * @param colorArgb explicit tint ARGB, or {@code 0} to use context accent color
     * @return effect implementation
     */
    static TextureAnimationEffect energyPulse(
            String axis,
            float speed,
            float frequency,
            float intensity,
            boolean useMask,
            int colorArgb
    ) {
        String normAxis = axis == null ? "u" : axis.toLowerCase(Locale.ROOT);
        return (x, y, w, h, baseArgb, maskArgb, ctx) -> {
            int alpha = (baseArgb >>> 24) & 0xFF;
            if (alpha == 0) {
                return baseArgb;
            }
            float maskFactor = useMask ? extractMaskStrength(maskArgb) : 1.0F;
            if (maskFactor <= 0.01F) {
                return baseArgb;
            }
            float u = (x + 0.5F) / Math.max(1, w);
            float v = (y + 0.5F) / Math.max(1, h);
            float coord = switch (normAxis) {
                case "v" -> v;
                case "diagonal" -> (u + v) * 0.7071F;
                case "radial" -> Mth.sqrt((u - 0.5F) * (u - 0.5F) + (v - 0.5F) * (v - 0.5F));
                default -> u;
            };
            float phase = coord * frequency - ctx.timeSeconds() * speed;
            float wave = 0.5F + 0.5F * Mth.sin(phase * (float) (Math.PI * 2.0D));
            float sharp = wave * wave * (0.65F + 0.35F * ctx.recoil());
            int accent = colorArgb != 0 ? colorArgb : ctx.primaryAccentArgb();
            float blend = Math.clamp(sharp * intensity * maskFactor, 0.0F, 1.0F);
            return blendAdditive(baseArgb, accent, blend);
        };
    }

    /**
     * Moving high-frequency holographic scanline shimmer.
     *
     * @param speed     scroll speed
     * @param density   line density across UV space
     * @param intensity blend strength {@code [0..1]}
     * @param useMask   whether to modulate by mask alpha/luminance
     * @param colorArgb explicit tint ARGB or {@code 0} for primary accent
     * @return effect implementation
     */
    static TextureAnimationEffect scanlineShimmer(
            float speed,
            float density,
            float intensity,
            boolean useMask,
            int colorArgb
    ) {
        return (x, y, w, h, baseArgb, maskArgb, ctx) -> {
            int alpha = (baseArgb >>> 24) & 0xFF;
            if (alpha == 0) {
                return baseArgb;
            }
            float maskFactor = useMask ? extractMaskStrength(maskArgb) : 1.0F;
            if (maskFactor <= 0.01F) {
                return baseArgb;
            }
            float u = (x + 0.5F) / Math.max(1, w);
            float v = (y + 0.5F) / Math.max(1, h);
            float scan = 0.5F + 0.5F * Mth.sin((v * Math.max(4.0F, density) - ctx.timeSeconds() * speed) * 6.2831855F);
            float sweep = Math.max(0.0F, Mth.sin((u * 2.0F - ctx.timeSeconds() * (speed * 0.45F)) * 3.1415927F));
            float factor = Math.clamp((scan * 0.55F + sweep * sweep * 0.45F) * intensity * maskFactor, 0.0F, 1.0F);
            int tint = colorArgb != 0 ? colorArgb : ctx.primaryAccentArgb();
            return blendAdditive(baseArgb, tint, factor);
        };
    }

    /**
     * Thermal/blackbody heat glow reacting smoothly to weapon/tool heat {@code ctx.heat()}.
     *
     * @param threshold minimum heat required to begin glowing
     * @param intensity maximum glow contribution {@code [0..1]}
     * @param useMask   whether to constrain glow to mask pixels
     * @return effect implementation
     */
    static TextureAnimationEffect heatGlow(float threshold, float intensity, boolean useMask) {
        return (x, y, w, h, baseArgb, maskArgb, ctx) -> {
            if (ctx.heat() <= threshold) {
                return baseArgb;
            }
            int alpha = (baseArgb >>> 24) & 0xFF;
            if (alpha == 0) {
                return baseArgb;
            }
            float maskFactor = useMask ? extractMaskStrength(maskArgb) : 1.0F;
            if (maskFactor <= 0.01F) {
                return baseArgb;
            }
            float normalizedHeat = Math.clamp((ctx.heat() - threshold) / Math.max(0.01F, 1.0F - threshold), 0.0F, 1.0F);
            float u = (x + 0.5F) / Math.max(1, w);
            float v = (y + 0.5F) / Math.max(1, h);
            float shimmer = 0.85F + 0.15F * Mth.sin(ctx.timeSeconds() * 9.0F + u * 12.0F + v * 7.0F);
            int heatColor = normalizedHeat < 0.55F
                    ? UiAnimator.lerpColor(0xFF991B1B, 0xFFEF4444, normalizedHeat / 0.55F)
                    : UiAnimator.lerpColor(0xFFF97316, 0xFFFDE047, (normalizedHeat - 0.55F) / 0.45F);
            float blend = Math.clamp(normalizedHeat * shimmer * intensity * maskFactor, 0.0F, 1.0F);
            return blendAdditive(baseArgb, heatColor, blend);
        };
    }

    /**
     * Multi-frequency plasma interference ripple between primary and secondary accent colors.
     *
     * @param speed     animation rate
     * @param scale     spatial wave frequency
     * @param intensity blend intensity {@code [0..1]}
     * @param useMask   whether to restrict to masked regions
     * @return effect implementation
     */
    static TextureAnimationEffect plasmaFlow(float speed, float scale, float intensity, boolean useMask) {
        return (x, y, w, h, baseArgb, maskArgb, ctx) -> {
            int alpha = (baseArgb >>> 24) & 0xFF;
            if (alpha == 0) {
                return baseArgb;
            }
            float maskFactor = useMask ? extractMaskStrength(maskArgb) : 1.0F;
            if (maskFactor <= 0.01F) {
                return baseArgb;
            }
            float u = (x + 0.5F) / Math.max(1, w);
            float v = (y + 0.5F) / Math.max(1, h);
            float t = ctx.timeSeconds() * speed;
            float p1 = Mth.sin(u * scale + t);
            float p2 = Mth.cos(v * scale * 1.3F - t * 1.25F);
            float p3 = Mth.sin((u + v) * scale * 0.7F + t * 0.8F);
            float combined = (p1 + p2 + p3) / 6.0F + 0.5F;
            int color = UiAnimator.lerpColor(ctx.primaryAccentArgb(), ctx.secondaryAccentArgb(), combined);
            return blendAdditive(baseArgb, color, Math.clamp(combined * intensity * maskFactor, 0.0F, 1.0F));
        };
    }

    /**
     * Animated circuit trace grid highlight for sci-fi weapon receivers and tech tools.
     *
     * @param speed     pulse travel rate
     * @param density   grid cell density
     * @param intensity highlight contribution
     * @param useMask   whether to modulate by mask
     * @return effect implementation
     */
    static TextureAnimationEffect circuitPulse(float speed, float density, float intensity, boolean useMask) {
        return (x, y, w, h, baseArgb, maskArgb, ctx) -> {
            int alpha = (baseArgb >>> 24) & 0xFF;
            if (alpha == 0) {
                return baseArgb;
            }
            float maskFactor = useMask ? extractMaskStrength(maskArgb) : 1.0F;
            if (maskFactor <= 0.01F) {
                return baseArgb;
            }
            float u = (x + 0.5F) / Math.max(1, w);
            float v = (y + 0.5F) / Math.max(1, h);
            float grid = Math.max(
                    Math.abs(Mth.sin(u * density * 3.1415927F)),
                    Math.abs(Mth.sin(v * density * 3.1415927F))
            );
            float trace = grid > 0.92F ? 1.0F : 0.0F;
            if (trace <= 0.0F) {
                return baseArgb;
            }
            float pulse = 0.5F + 0.5F * Mth.sin((u * 4.0F + v * 2.0F - ctx.timeSeconds() * speed) * 3.1415927F);
            return blendAdditive(baseArgb, ctx.primaryAccentArgb(), Math.clamp(pulse * intensity * maskFactor, 0.0F, 1.0F));
        };
    }

    /**
     * Renders an animated progressive gauge directly into a UV sub-rectangle of the texture.
     *
     * @param axis      fill axis ({@code "u"} or {@code "v"})
     * @param minU      normalized left bound
     * @param minV      normalized top bound
     * @param maxU      normalized right bound
     * @param maxV      normalized bottom bound
     * @param intensity fill brightness
     * @param colorArgb bar color or {@code 0} for state-driven color
     * @return effect implementation
     */
    static TextureAnimationEffect chargeMeter(
            String axis,
            float minU,
            float minV,
            float maxU,
            float maxV,
            float intensity,
            int colorArgb
    ) {
        boolean vertical = "v".equalsIgnoreCase(axis);
        return (x, y, w, h, baseArgb, maskArgb, ctx) -> {
            float u = (x + 0.5F) / Math.max(1, w);
            float v = (y + 0.5F) / Math.max(1, h);
            if (u < minU || u > maxU || v < minV || v > maxV) {
                return baseArgb;
            }
            float localProgress = vertical
                    ? 1.0F - ((v - minV) / Math.max(0.001F, maxV - minV))
                    : (u - minU) / Math.max(0.001F, maxU - minU);
            float fillRatio = Math.clamp(ctx.ammoRatio(), 0.0F, 1.0F);
            if (localProgress <= fillRatio) {
                int fill = colorArgb != 0 ? colorArgb : ctx.primaryAccentArgb();
                return UiAnimator.lerpColor(baseArgb, fill, Math.clamp(intensity, 0.0F, 1.0F));
            }
            return UiAnimator.lerpColor(baseArgb, 0xFF0A101D, 0.72F);
        };
    }

    /**
     * Extracts normalized mask weight {@code [0..1]} from mask pixel alpha and luminance.
     *
     * @param maskArgb mask ARGB pixel
     * @return mask strength {@code [0..1]}
     */
    static float extractMaskStrength(int maskArgb) {
        int a = (maskArgb >>> 24) & 0xFF;
        if (a == 0) {
            return 0.0F;
        }
        int r = (maskArgb >>> 16) & 0xFF;
        int g = (maskArgb >>> 8) & 0xFF;
        int b = maskArgb & 0xFF;
        float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
        return (a / 255.0F) * lum;
    }

    /**
     * Additive-brightened color blend preserving base alpha channel.
     *
     * @param baseArgb base pixel ARGB
     * @param addArgb  emissive/tint ARGB
     * @param weight   blend weight {@code [0..1]}
     * @return blended ARGB
     */
    static int blendAdditive(int baseArgb, int addArgb, float weight) {
        int a = (baseArgb >>> 24) & 0xFF;
        int br = (baseArgb >>> 16) & 0xFF;
        int bg = (baseArgb >>> 8) & 0xFF;
        int bb = baseArgb & 0xFF;

        int ar = (addArgb >>> 16) & 0xFF;
        int ag = (addArgb >>> 8) & 0xFF;
        int ab = addArgb & 0xFF;

        int nr = Math.min(255, br + Math.round(ar * weight));
        int ng = Math.min(255, bg + Math.round(ag * weight));
        int nb = Math.min(255, bb + Math.round(ab * weight));
        return (a << 24) | (nr << 16) | (ng << 8) | nb;
    }
}
