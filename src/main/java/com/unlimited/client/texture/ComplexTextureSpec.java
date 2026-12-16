package com.unlimited.client.texture;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Declarative specification describing how an animated item texture is composited
 * from optional user PNG assets (base texture + emissive/heat mask) and multi-stage
 * {@link TextureAnimationEffect} passes.
 */
public final class ComplexTextureSpec {

    private final Identifier id;
    private final int width;
    private final int height;
    private final @Nullable Identifier baseTexture;
    private final @Nullable Identifier maskTexture;
    private final float targetFps;
    private final int proceduralBaseTopArgb;
    private final int proceduralBaseBottomArgb;
    private final List<TextureAnimationEffect> effects;

    private ComplexTextureSpec(Builder builder) {
        this.id = Objects.requireNonNull(builder.id, "id must not be null");
        this.width = Math.clamp(builder.width, 8, 512);
        this.height = Math.clamp(builder.height, 8, 512);
        this.baseTexture = builder.baseTexture;
        this.maskTexture = builder.maskTexture;
        this.targetFps = Math.clamp(builder.targetFps, 1.0F, 60.0F);
        this.proceduralBaseTopArgb = builder.proceduralBaseTopArgb;
        this.proceduralBaseBottomArgb = builder.proceduralBaseBottomArgb;
        this.effects = Collections.unmodifiableList(new ArrayList<>(builder.effects));
    }

    /**
     * Returns the unique runtime texture resource identifier.
     *
     * @return texture id
     */
    public Identifier id() {
        return this.id;
    }

    /**
     * Returns the dynamic canvas width in pixels.
     *
     * @return width in pixels
     */
    public int width() {
        return this.width;
    }

    /**
     * Returns the dynamic canvas height in pixels.
     *
     * @return height in pixels
     */
    public int height() {
        return this.height;
    }

    /**
     * Returns the optional creator PNG base texture resource location.
     *
     * @return base texture id or {@code null}
     */
    public @Nullable Identifier baseTexture() {
        return this.baseTexture;
    }

    /**
     * Returns the optional creator PNG mask texture resource location.
     *
     * @return mask texture id or {@code null}
     */
    public @Nullable Identifier maskTexture() {
        return this.maskTexture;
    }

    /**
     * Returns the update rate cap in frames per second.
     *
     * @return target FPS
     */
    public float targetFps() {
        return this.targetFps;
    }

    /**
     * Returns the fallback procedural base gradient top color.
     *
     * @return top ARGB
     */
    public int proceduralBaseTopArgb() {
        return this.proceduralBaseTopArgb;
    }

    /**
     * Returns the fallback procedural base gradient bottom color.
     *
     * @return bottom ARGB
     */
    public int proceduralBaseBottomArgb() {
        return this.proceduralBaseBottomArgb;
    }

    /**
     * Returns the ordered list of pixel effects applied during composition.
     *
     * @return immutable effect list
     */
    public List<TextureAnimationEffect> effects() {
        return this.effects;
    }

    /**
     * Starts a builder for a dynamic complex texture pipeline.
     *
     * @param id unique dynamic texture identifier
     * @return new builder
     */
    public static Builder builder(Identifier id) {
        return new Builder(id);
    }

    /** Fluent builder for {@link ComplexTextureSpec}. */
    public static final class Builder {
        private final Identifier id;
        private int width = 64;
        private int height = 64;
        private @Nullable Identifier baseTexture;
        private @Nullable Identifier maskTexture;
        private float targetFps = 24.0F;
        private int proceduralBaseTopArgb = 0xFF334155;
        private int proceduralBaseBottomArgb = 0xFF141B29;
        private final List<TextureAnimationEffect> effects = new ArrayList<>();

        private Builder(Identifier id) {
            this.id = Objects.requireNonNull(id, "id must not be null");
        }

        /**
         * Sets resolution of the composited texture.
         *
         * @param width  width in pixels {@code [8..512]}
         * @param height height in pixels {@code [8..512]}
         * @return this builder
         */
        public Builder resolution(int width, int height) {
            this.width = width;
            this.height = height;
            return this;
        }

        /**
         * Sets optional creator PNG base texture path (e.g. {@code modid:textures/item/gun_base.png}).
         *
         * @param baseTexture base PNG resource location
         * @return this builder
         */
        public Builder baseTexture(@Nullable Identifier baseTexture) {
            this.baseTexture = baseTexture;
            return this;
        }

        /**
         * Sets optional creator PNG mask texture defining emissive/animated regions.
         *
         * @param maskTexture mask PNG resource location
         * @return this builder
         */
        public Builder maskTexture(@Nullable Identifier maskTexture) {
            this.maskTexture = maskTexture;
            return this;
        }

        /**
         * Caps compositor refresh rate to conserve CPU on idle stacks.
         *
         * @param targetFps refresh rate {@code [1..60]}
         * @return this builder
         */
        public Builder targetFps(float targetFps) {
            this.targetFps = targetFps;
            return this;
        }

        /**
         * Sets fallback procedural brushed-metal gradient colors when no PNG asset is supplied.
         *
         * @param topArgb    top ARGB color
         * @param bottomArgb bottom ARGB color
         * @return this builder
         */
        public Builder proceduralBaseColors(int topArgb, int bottomArgb) {
            this.proceduralBaseTopArgb = topArgb;
            this.proceduralBaseBottomArgb = bottomArgb;
            return this;
        }

        /**
         * Appends an animation effect pass.
         *
         * @param effect animation shader effect
         * @return this builder
         */
        public Builder addEffect(TextureAnimationEffect effect) {
            this.effects.add(Objects.requireNonNull(effect, "effect must not be null"));
            return this;
        }

        /**
         * Builds the immutable specification.
         *
         * @return built specification
         */
        public ComplexTextureSpec build() {
            return new ComplexTextureSpec(this);
        }
    }
}
