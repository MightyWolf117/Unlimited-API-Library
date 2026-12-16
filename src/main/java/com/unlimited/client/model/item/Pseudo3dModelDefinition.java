package com.unlimited.client.model.item;

import com.unlimited.client.model.player.ItemInteractionPosePresets;
import com.unlimited.client.texture.ComplexTextureSpec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Complete definition of a modern pseudo-3D articulated item model delivered to the Unlimited API.
 * <p>
 * Authors may specify arbitrary geometric units/scale, attach named {@link ComplexTextureSpec}s
 * (supporting both user PNG assets and procedural animated shaders), mount 3D diegetic interfaces,
 * and let {@link ItemAutoFitter} normalize bounds and generate calibrated transforms for every
 * {@link ItemDisplayContext}.
 */
public final class Pseudo3dModelDefinition {

    /**
     * Weapon/tool archetype hint guiding {@link ItemAutoFitter}'s default display orientation.
     */
    public enum Archetype {
        /** Shooter firearm oriented forward along {@code -Z} (automatic HUD/view-model framing). */
        FIREARM,
        /** Handheld melee/tool oriented upright or diagonal in GUI and held by handle. */
        TOOL,
        /** Generic symmetric 3D relic/artifact centered in every view. */
        ARTIFACT
    }

    private final Identifier id;
    private final Archetype archetype;
    private final ItemInteractionPosePresets.Preset playerPosePreset;
    private final float preferredSpan;
    private final @Nullable Vector3f gripAnchor;
    private final boolean enableFirstPersonSway;
    private final boolean autoFitDisplayPoses;
    private final Map<String, ComplexTextureSpec> textureSlots;
    private final List<Pseudo3dPart> rootParts;
    private final Map<ItemDisplayContext, DisplayPose> displayOverrides;

    private Pseudo3dModelDefinition(Builder builder) {
        this.id = Objects.requireNonNull(builder.id, "model id must not be null");
        this.archetype = builder.archetype;
        this.playerPosePreset = builder.playerPosePreset;
        this.preferredSpan = Math.clamp(builder.preferredSpan, 0.25F, 2.25F);
        this.gripAnchor = builder.gripAnchor != null ? new Vector3f(builder.gripAnchor) : null;
        this.enableFirstPersonSway = builder.enableFirstPersonSway;
        this.autoFitDisplayPoses = builder.autoFitDisplayPoses;
        this.textureSlots = Collections.unmodifiableMap(new LinkedHashMap<>(builder.textureSlots));
        this.rootParts = Collections.unmodifiableList(new ArrayList<>(builder.rootParts));
        this.displayOverrides = Collections.unmodifiableMap(new EnumMap<>(builder.displayOverrides));
    }

    /**
     * Returns model definition identifier.
     *
     * @return model identifier
     */
    public Identifier id() {
        return this.id;
    }

    /**
     * Returns weapon/tool archetype hint.
     *
     * @return archetype
     */
    public Archetype archetype() {
        return this.archetype;
    }

    /**
     * Returns built-in third-person player interaction pose preset.
     *
     * @return player pose preset
     */
    public ItemInteractionPosePresets.Preset playerPosePreset() {
        return this.playerPosePreset;
    }

    /**
     * Returns preferred canonical span in block units.
     *
     * @return preferred span
     */
    public float preferredSpan() {
        return this.preferredSpan;
    }

    /**
     * Returns copy of grip anchor or {@code null}.
     *
     * @return grip anchor or {@code null}
     */
    public @Nullable Vector3f gripAnchor() {
        return this.gripAnchor != null ? new Vector3f(this.gripAnchor) : null;
    }

    /**
     * Returns whether first-person viewmodel sway and recoil motion are enabled.
     *
     * @return true if enabled
     */
    public boolean enableFirstPersonSway() {
        return this.enableFirstPersonSway;
    }

    /**
     * Returns whether {@link ItemAutoFitter} generates default display poses.
     *
     * @return true if auto-fitting display poses
     */
    public boolean autoFitDisplayPoses() {
        return this.autoFitDisplayPoses;
    }

    /**
     * Returns named animated texture slots.
     *
     * @return texture slot map
     */
    public Map<String, ComplexTextureSpec> textureSlots() {
        return this.textureSlots;
    }

    /**
     * Returns root articulated part hierarchy.
     *
     * @return root part list
     */
    public List<Pseudo3dPart> rootParts() {
        return this.rootParts;
    }

    /**
     * Returns explicit display context pose overrides.
     *
     * @return display pose override map
     */
    public Map<ItemDisplayContext, DisplayPose> displayOverrides() {
        return this.displayOverrides;
    }

    /**
     * Starts a builder for a pseudo-3D item model definition.
     *
     * @param id unique model definition id
     * @return new builder
     */
    public static Builder builder(Identifier id) {
        return new Builder(id);
    }

    /** Fluent builder for {@link Pseudo3dModelDefinition}. */
    public static final class Builder {
        private final Identifier id;
        private Archetype archetype = Archetype.FIREARM;
        private ItemInteractionPosePresets.Preset playerPosePreset = ItemInteractionPosePresets.Preset.NONE;
        private float preferredSpan = 0.96F;
        private @Nullable Vector3f gripAnchor;
        private boolean enableFirstPersonSway = true;
        private boolean autoFitDisplayPoses = true;
        private final Map<String, ComplexTextureSpec> textureSlots = new LinkedHashMap<>();
        private final List<Pseudo3dPart> rootParts = new ArrayList<>();
        private final Map<ItemDisplayContext, DisplayPose> displayOverrides = new EnumMap<>(ItemDisplayContext.class);

        private Builder(Identifier id) {
            this.id = Objects.requireNonNull(id, "id must not be null");
        }

        /**
         * Sets model archetype hint for auto-fitting.
         *
         * @param archetype archetype classification
         * @return this builder
         */
        public Builder archetype(Archetype archetype) {
            this.archetype = Objects.requireNonNull(archetype);
            return this;
        }

        /**
         * Sets built-in third-person player/humanoid interaction posture preset.
         *
         * @param preset posture preset
         * @return this builder
         */
        public Builder playerPosePreset(ItemInteractionPosePresets.Preset preset) {
            this.playerPosePreset = Objects.requireNonNull(preset);
            return this;
        }

        /**
         * Sets target normalized span in blocks.
         *
         * @param span span in block units
         * @return this builder
         */
        public Builder preferredSpan(float span) {
            this.preferredSpan = span;
            return this;
        }

        /**
         * Sets hand grip origin in author coordinates.
         *
         * @param x grip X
         * @param y grip Y
         * @param z grip Z
         * @return this builder
         */
        public Builder gripAnchor(float x, float y, float z) {
            this.gripAnchor = new Vector3f(x, y, z);
            return this;
        }

        /**
         * Enables or disables FPS idle/recoil/reload motion.
         *
         * @param enabled sway enabled flag
         * @return this builder
         */
        public Builder enableFirstPersonSway(boolean enabled) {
            this.enableFirstPersonSway = enabled;
            return this;
        }

        /**
         * Enables or disables automatic per-context pose synthesis.
         *
         * @param enabled auto-fit enabled flag
         * @return this builder
         */
        public Builder autoFitDisplayPoses(boolean enabled) {
            this.autoFitDisplayPoses = enabled;
            return this;
        }

        /**
         * Registers an animated texture slot definition.
         *
         * @param slotName slot key
         * @param spec     complex texture spec
         * @return this builder
         */
        public Builder putTextureSlot(String slotName, ComplexTextureSpec spec) {
            this.textureSlots.put(Objects.requireNonNull(slotName), Objects.requireNonNull(spec));
            return this;
        }

        /**
         * Appends a root articulated part.
         *
         * @param part part hierarchy node
         * @return this builder
         */
        public Builder addPart(Pseudo3dPart part) {
            this.rootParts.add(Objects.requireNonNull(part));
            return this;
        }

        /**
         * Overrides display pose for a specific context.
         *
         * @param ctx  display context
         * @param pose override pose
         * @return this builder
         */
        public Builder overrideDisplayPose(ItemDisplayContext ctx, DisplayPose pose) {
            this.displayOverrides.put(Objects.requireNonNull(ctx), Objects.requireNonNull(pose));
            return this;
        }

        /**
         * Builds immutable model definition.
         *
         * @return built model definition
         */
        public Pseudo3dModelDefinition build() {
            return new Pseudo3dModelDefinition(this);
        }
    }
}
