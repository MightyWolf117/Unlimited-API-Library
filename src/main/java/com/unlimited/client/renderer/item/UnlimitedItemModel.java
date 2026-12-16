package com.unlimited.client.renderer.item;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.unlimited.client.handler.ModernItemHandler;
import com.unlimited.client.model.item.ItemAutoFitter;
import com.unlimited.client.model.item.Pseudo3dModelDefinition;
import com.unlimited.client.ui.UiAnimator;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

/**
 * Baked {@link ItemModel} bridging Minecraft 26.3's {@link ItemStackRenderState} pipeline
 * with Unlimited's {@link ItemAutoFitter} and {@link UnlimitedItemSpecialRenderer}.
 * <p>
 * Referenced in {@code assets/<modid>/items/<item>.json} via {@code "type": "unlimited:modern_item"}.
 */
public final class UnlimitedItemModel implements ItemModel {

    private final Identifier definitionId;
    private final Matrix4fc localTransform;

    private UnlimitedItemModel(Identifier definitionId, Matrix4fc localTransform) {
        this.definitionId = definitionId;
        this.localTransform = localTransform;
    }

    @Override
    public void update(
            ItemStackRenderState state,
            ItemStack stack,
            ItemModelResolver resolver,
            ItemDisplayContext displayContext,
            @Nullable ClientLevel level,
            @Nullable ItemOwner owner,
            int seed
    ) {
        ItemAutoFitter.FittedModel fitted = ModernItemHandler.resolveFittedModel(this.definitionId);
        if (fitted == null) {
            return;
        }
        ModernItemHandler.associateItemWithModel(stack.getItem(), this.definitionId);
        IItemAnimationProvider provider = ModernItemHandler.getAnimationProvider(stack.getItem(), this.definitionId);
        ModernItemRenderContext renderCtx = provider.buildContext(
                stack, displayContext, level, owner, UiAnimator.timeSeconds()
        );

        state.appendModelIdentityElement(this.definitionId);
        state.setAnimated();

        ItemStackRenderState.LayerRenderState layer = state.newLayer();
        layer.setUsesBlockLight(fitted.definition().archetype() != Pseudo3dModelDefinition.Archetype.ARTIFACT);
        layer.setExtents(fitted::extents);
        layer.setLocalTransform(this.localTransform);
        layer.setItemTransform(fitted.displayTransforms().getTransform(displayContext));
        if (stack.hasFoil()) {
            layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
        }
        layer.setupSpecialModel(
                UnlimitedItemSpecialRenderer.INSTANCE,
                new UnlimitedItemSpecialRenderer.RenderPayload(fitted, renderCtx)
        );
    }

    /**
     * Unbaked model definition deserialized from {@code assets/<modid>/items/<item>.json}.
     *
     * @param modelId target {@link Pseudo3dModelDefinition} identifier
     */
    public record Unbaked(Identifier modelId) implements ItemModel.Unbaked {

        /** Codec registered under {@code unlimited:modern_item}. */
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                Identifier.CODEC.fieldOf("model").forGetter(Unbaked::modelId)
        ).apply(inst, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc localTransform) {
            return new UnlimitedItemModel(this.modelId, localTransform);
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            // Pseudo-3D definitions and dynamic textures are resolved and hot-reloaded by ModernItemHandler.
        }
    }
}
