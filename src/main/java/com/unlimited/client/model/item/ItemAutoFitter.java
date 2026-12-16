package com.unlimited.client.model.item;

import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.EnumMap;
import java.util.Map;

/**
 * Automatically inspects arbitrary creator-authored {@link Pseudo3dModelDefinition} geometry
 * and computes canonical scale normalization, center/grip alignment into Minecraft's {@code [0..1]}
 * item volume, GUI bounding extents, and balanced default transforms for every {@link ItemDisplayContext}.
 */
public final class ItemAutoFitter {

    private ItemAutoFitter() {
    }

    /**
     * Normalized, ready-to-render result produced by {@link #fit(Pseudo3dModelDefinition)}.
     *
     * @param definition       source model definition
     * @param normalizationScale uniform factor converting author coordinates to block space
     * @param authorOrigin     anchor point in author coordinates mapped to canonical {@code (0.5, 0.5, 0.5)}
     * @param extents          8 normalized AABB corners for GUI/entity culling
     * @param displayTransforms resolved {@link ItemTransforms} combining auto-fit and overrides
     */
    public record FittedModel(
            Pseudo3dModelDefinition definition,
            float normalizationScale,
            Vector3f authorOrigin,
            Vector3fc[] extents,
            ItemTransforms displayTransforms
    ) {
        /**
         * Builds Minecraft {@link ModelRenderProperties} compatible with {@code ItemStackRenderState}.
         *
         * @param missingParticle fallback particle sprite material
         * @return render properties
         */
        public ModelRenderProperties toRenderProperties(Material.Baked missingParticle) {
            boolean usesBlockLight = this.definition.archetype() != Pseudo3dModelDefinition.Archetype.ARTIFACT;
            return new ModelRenderProperties(usesBlockLight, missingParticle, this.displayTransforms);
        }
    }

    /**
     * Computes bounding box, normalization transform, extents, and per-context display transforms
     * for {@code definition}.
     *
     * @param definition creator or API model definition in arbitrary units
     * @return fitted model metadata ready for rendering
     */
    public static FittedModel fit(Pseudo3dModelDefinition definition) {
        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY);
        PoseStack scratch = new PoseStack();

        for (Pseudo3dPart root : definition.rootParts()) {
            accumulateBounds(root, scratch, min, max);
        }

        if (!Float.isFinite(min.x())) {
            min.set(-0.5F, -0.5F, -0.5F);
            max.set(0.5F, 0.5F, 0.5F);
        }

        float sizeX = Math.max(1.0E-4F, max.x() - min.x());
        float sizeY = Math.max(1.0E-4F, max.y() - min.y());
        float sizeZ = Math.max(1.0E-4F, max.z() - min.z());
        float maxSpan = Math.max(sizeX, Math.max(sizeY, sizeZ));
        float normScale = definition.preferredSpan() / maxSpan;

        Vector3f center = new Vector3f(
                (min.x() + max.x()) * 0.5F,
                (min.y() + max.y()) * 0.5F,
                (min.z() + max.z()) * 0.5F
        );
        Vector3f anchor = definition.gripAnchor() != null ? definition.gripAnchor() : center;

        // Extents in [0..1] item space centered around (0.5, 0.5, 0.5)
        float nMinX = 0.5F + (min.x() - anchor.x()) * normScale;
        float nMinY = 0.5F + (min.y() - anchor.y()) * normScale;
        float nMinZ = 0.5F + (min.z() - anchor.z()) * normScale;
        float nMaxX = 0.5F + (max.x() - anchor.x()) * normScale;
        float nMaxY = 0.5F + (max.y() - anchor.y()) * normScale;
        float nMaxZ = 0.5F + (max.z() - anchor.z()) * normScale;

        Vector3fc[] corners = new Vector3fc[] {
                new Vector3f(nMinX, nMinY, nMinZ),
                new Vector3f(nMaxX, nMinY, nMinZ),
                new Vector3f(nMinX, nMaxY, nMinZ),
                new Vector3f(nMaxX, nMaxY, nMinZ),
                new Vector3f(nMinX, nMinY, nMaxZ),
                new Vector3f(nMaxX, nMinY, nMaxZ),
                new Vector3f(nMinX, nMaxY, nMaxZ),
                new Vector3f(nMaxX, nMaxY, nMaxZ)
        };

        Map<ItemDisplayContext, DisplayPose> poses = buildDefaultPoses(definition);
        poses.putAll(definition.displayOverrides());

        ItemTransforms transforms = new ItemTransforms(
                poses.get(ItemDisplayContext.THIRD_PERSON_LEFT_HAND).toItemTransform(),
                poses.get(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).toItemTransform(),
                poses.get(ItemDisplayContext.FIRST_PERSON_LEFT_HAND).toItemTransform(),
                poses.get(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND).toItemTransform(),
                poses.get(ItemDisplayContext.HEAD).toItemTransform(),
                poses.get(ItemDisplayContext.GUI).toItemTransform(),
                poses.get(ItemDisplayContext.GROUND).toItemTransform(),
                poses.get(ItemDisplayContext.FIXED).toItemTransform(),
                ItemTransform.NO_TRANSFORM,
                ImmutableMap.of()
        );

        return new FittedModel(definition, normScale, anchor, corners, transforms);
    }

    private static Map<ItemDisplayContext, DisplayPose> buildDefaultPoses(Pseudo3dModelDefinition definition) {
        Map<ItemDisplayContext, DisplayPose> map = new EnumMap<>(ItemDisplayContext.class);
        if (!definition.autoFitDisplayPoses()) {
            for (ItemDisplayContext ctx : ItemDisplayContext.values()) {
                map.put(ctx, DisplayPose.IDENTITY);
            }
            return map;
        }

        switch (definition.archetype()) {
            case FIREARM -> {
                // First person: balanced lower-right FPS framing showing receiver, barrel & top display cleanly
                map.put(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                        DisplayPose.of(0.0F, 12.0F, -1.5F, 0.02F, 0.05F, -0.05F, 0.92F));
                map.put(ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        DisplayPose.of(0.0F, 12.0F, -1.5F, 0.02F, 0.05F, -0.05F, 0.92F));
                // Third person: cradled forward in raised hands along player aim line
                map.put(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        DisplayPose.of(6.0F, 6.0F, 0.0F, -0.04F, 0.16F, 0.04F, 0.92F));
                map.put(ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                        DisplayPose.of(6.0F, 6.0F, 0.0F, -0.04F, 0.16F, 0.04F, 0.92F));
                // GUI slot: isometric diagonal showing barrel, shroud, and angled top counter screen
                map.put(ItemDisplayContext.GUI,
                        DisplayPose.of(14.0F, -58.0F, 22.0F, 0.02F, -0.02F, 0.0F, 0.96F));
                map.put(ItemDisplayContext.GROUND,
                        DisplayPose.of(0.0F, 0.0F, 0.0F, 0.0F, 0.12F, 0.0F, 0.72F));
                map.put(ItemDisplayContext.FIXED,
                        DisplayPose.of(0.0F, 90.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.98F));
                map.put(ItemDisplayContext.HEAD,
                        DisplayPose.of(0.0F, 0.0F, 0.0F, 0.0F, 0.25F, 0.0F, 0.90F));
            }
            case TOOL -> {
                map.put(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                        DisplayPose.of(0.0F, 4.0F, -6.0F, 0.04F, 0.18F, -0.02F, 1.0F));
                map.put(ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        DisplayPose.of(0.0F, 4.0F, -6.0F, 0.04F, 0.18F, -0.02F, 1.0F));
                map.put(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        DisplayPose.of(10.0F, 0.0F, 0.0F, 0.0F, 0.18F, 0.02F, 0.85F));
                map.put(ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                        DisplayPose.of(10.0F, 0.0F, 0.0F, 0.0F, 0.18F, 0.02F, 0.85F));
                map.put(ItemDisplayContext.GUI,
                        DisplayPose.of(18.0F, -42.0F, 28.0F, 0.0F, 0.0F, 0.0F, 0.94F));
                map.put(ItemDisplayContext.GROUND,
                        DisplayPose.of(0.0F, 0.0F, 0.0F, 0.0F, 0.14F, 0.0F, 0.72F));
                map.put(ItemDisplayContext.FIXED,
                        DisplayPose.of(0.0F, 90.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.95F));
                map.put(ItemDisplayContext.HEAD,
                        DisplayPose.IDENTITY);
            }
            case ARTIFACT -> {
                map.put(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                        DisplayPose.of(0.0F, 20.0F, 0.0F, 0.0F, 0.12F, 0.0F, 0.95F));
                map.put(ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        DisplayPose.of(0.0F, 20.0F, 0.0F, 0.0F, 0.12F, 0.0F, 0.95F));
                map.put(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        DisplayPose.of(0.0F, 0.0F, 0.0F, 0.0F, 0.15F, 0.0F, 0.75F));
                map.put(ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                        DisplayPose.of(0.0F, 0.0F, 0.0F, 0.0F, 0.15F, 0.0F, 0.75F));
                map.put(ItemDisplayContext.GUI,
                        DisplayPose.of(22.0F, 45.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.96F));
                map.put(ItemDisplayContext.GROUND,
                        DisplayPose.of(0.0F, 0.0F, 0.0F, 0.0F, 0.12F, 0.0F, 0.70F));
                map.put(ItemDisplayContext.FIXED,
                        DisplayPose.of(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.96F));
                map.put(ItemDisplayContext.HEAD,
                        DisplayPose.IDENTITY);
            }
        }
        return map;
    }

    private static void accumulateBounds(Pseudo3dPart part, PoseStack pose, Vector3f min, Vector3f max) {
        if (!part.includeInAutoFit()) {
            return;
        }
        pose.pushPose();
        applyStaticPartPose(part, pose);

        Matrix4f m = pose.last().pose();
        Vector3f tmp = new Vector3f();
        for (Pseudo3dShape shape : part.shapes()) {
            shape.visitVertices(v -> {
                m.transformPosition(v.x(), v.y(), v.z(), tmp);
                min.min(tmp);
                max.max(tmp);
            });
        }
        for (Pseudo3dPart child : part.children()) {
            accumulateBounds(child, pose, min, max);
        }
        pose.popPose();
    }

    /**
     * Applies static translation, pivot, Euler rotation, and scale of {@code part} onto {@code pose}.
     *
     * @param part part node
     * @param pose pose stack to mutate
     */
    public static void applyStaticPartPose(Pseudo3dPart part, PoseStack pose) {
        Vector3f tr = part.translation();
        Vector3f piv = part.pivot();
        Vector3f rot = part.rotationDeg();
        Vector3f sc = part.scale();

        pose.translate(tr.x() + piv.x(), tr.y() + piv.y(), tr.z() + piv.z());
        if (rot.z() != 0.0F) {
            pose.rotateDegrees(Axis.ZP, rot.z());
        }
        if (rot.y() != 0.0F) {
            pose.rotateDegrees(Axis.YP, rot.y());
        }
        if (rot.x() != 0.0F) {
            pose.rotateDegrees(Axis.XP, rot.x());
        }
        if (sc.x() != 1.0F || sc.y() != 1.0F || sc.z() != 1.0F) {
            pose.scale(sc.x(), sc.y(), sc.z());
        }
        pose.translate(-piv.x(), -piv.y(), -piv.z());
    }
}
