package com.unlimited.client.handler;

import com.unlimited.client.model.item.ItemAutoFitter;
import com.unlimited.client.model.player.IPlayerItemPoseProvider;
import com.unlimited.client.model.player.ItemInteractionPosePresets;
import com.unlimited.client.model.player.PlayerBodyPose;
import com.unlimited.client.model.player.PlayerPoseContext;
import com.unlimited.client.renderer.item.IItemAnimationProvider;
import com.unlimited.client.renderer.item.ModernItemRenderContext;
import com.unlimited.client.ui.UiAnimator;
import com.unlimited.engine.PrioritizedRuleRegistry;
import com.unlimited.engine.RulePriority;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central client handler for custom third-person player and humanoid item interaction postures
 * (two-handed weapon grips, tactical reload gestures, melee swings, and posture offsets).
 * <p>
 * Applied cleanly at the end of {@code HumanoidModel.setupAnim} so sleeves, armor layers,
 * and attached third-person item transforms follow in perfect synchronization.
 */
public final class PlayerPoseHandler {

    private static final Map<Item, IPlayerItemPoseProvider> ITEM_POSE_PROVIDERS = new ConcurrentHashMap<>();
    private static final Map<Identifier, IPlayerItemPoseProvider> MODEL_POSE_PROVIDERS = new ConcurrentHashMap<>();
    private static final PrioritizedRuleRegistry<IPlayerItemPoseProvider> GLOBAL_POSE_RULES =
            new PrioritizedRuleRegistry<>();

    private PlayerPoseHandler() {
    }

    /**
     * Binds a custom player posture provider to a specific Minecraft {@link Item}.
     *
     * @param item     target item
     * @param provider pose provider callback
     */
    public static void registerItemPoseProvider(Item item, IPlayerItemPoseProvider provider) {
        Objects.requireNonNull(item, "item must not be null");
        Objects.requireNonNull(provider, "provider must not be null");
        ITEM_POSE_PROVIDERS.put(item, provider);
    }

    /**
     * Binds a custom player posture provider to a model definition identifier.
     *
     * @param modelId  model definition identifier
     * @param provider pose provider callback
     */
    public static void registerModelPoseProvider(Identifier modelId, IPlayerItemPoseProvider provider) {
        Objects.requireNonNull(modelId, "modelId must not be null");
        Objects.requireNonNull(provider, "provider must not be null");
        MODEL_POSE_PROVIDERS.put(modelId, provider);
    }

    /**
     * Registers a prioritized global posture rule inspected for all humanoid renders.
     *
     * @param ruleId   unique rule identifier
     * @param priority execution priority (lower runs first; see {@link RulePriority})
     * @param rule     pose rule callback
     */
    public static void registerPoseRule(Identifier ruleId, int priority, IPlayerItemPoseProvider rule) {
        GLOBAL_POSE_RULES.register(ruleId, priority, rule);
    }

    /**
     * Resolves and applies any custom item interaction posture onto {@code model} for {@code state}.
     * Invoked by {@code HumanoidModelMixin} immediately after vanilla {@code setupAnim}.
     *
     * @param model target humanoid or player model
     * @param state extracted humanoid render state
     */
    public static void applyToModel(HumanoidModel<?> model, HumanoidRenderState state) {
        boolean rightMain = state.mainArm == HumanoidArm.RIGHT;
        ItemStack mainStack = rightMain ? state.rightHandItemStack : state.leftHandItemStack;
        ItemStack offStack = rightMain ? state.leftHandItemStack : state.rightHandItemStack;

        if (mainStack.isEmpty() && offStack.isEmpty()) {
            return;
        }

        Identifier modelId = resolveModelId(mainStack);
        PlayerPoseContext ctx = buildContext(state, mainStack, offStack, modelId);
        PlayerBodyPose pose = resolvePose(mainStack, modelId, ctx);
        if (pose == null) {
            return;
        }

        boolean mirror = !rightMain && pose.mirrorForLeftHand();
        if (pose.head() != null) {
            pose.head().applyTo(model.head, mirror);
        }
        if (pose.body() != null) {
            pose.body().applyTo(model.body, mirror);
        }
        if (pose.mainArm() != null) {
            pose.mainArm().applyTo(rightMain ? model.rightArm : model.leftArm, mirror);
        }
        if (pose.offArm() != null) {
            pose.offArm().applyTo(rightMain ? model.leftArm : model.rightArm, mirror);
        }
        if (pose.rightLeg() != null) {
            pose.rightLeg().applyTo(model.rightLeg, mirror);
        }
        if (pose.leftLeg() != null) {
            pose.leftLeg().applyTo(model.leftLeg, mirror);
        }
    }

    private static @Nullable PlayerBodyPose resolvePose(
            ItemStack mainStack,
            @Nullable Identifier modelId,
            PlayerPoseContext ctx
    ) {
        if (!mainStack.isEmpty()) {
            IPlayerItemPoseProvider byItem = ITEM_POSE_PROVIDERS.get(mainStack.getItem());
            if (byItem != null) {
                PlayerBodyPose resolved = byItem.resolvePose(ctx);
                if (resolved != null) {
                    return resolved;
                }
            }
            if (modelId != null) {
                IPlayerItemPoseProvider byModel = MODEL_POSE_PROVIDERS.get(modelId);
                if (byModel != null) {
                    PlayerBodyPose resolved = byModel.resolvePose(ctx);
                    if (resolved != null) {
                        return resolved;
                    }
                }
            }
        }

        final PlayerBodyPose[] ruleResult = new PlayerBodyPose[1];
        GLOBAL_POSE_RULES.forEachWhile(() -> ruleResult[0] == null, rule -> {
            PlayerBodyPose candidate = rule.resolvePose(ctx);
            if (candidate != null) {
                ruleResult[0] = candidate;
            }
        });
        if (ruleResult[0] != null) {
            return ruleResult[0];
        }

        // Data-driven fallback: evaluate "playerPose" declared on Pseudo3dModelDefinition / JSON asset
        if (modelId != null) {
            ItemAutoFitter.FittedModel fitted = ModernItemHandler.resolveFittedModel(modelId);
            if (fitted != null && fitted.definition().playerPosePreset() != ItemInteractionPosePresets.Preset.NONE) {
                return ItemInteractionPosePresets.evaluatePreset(fitted.definition().playerPosePreset(), ctx);
            }
        }
        return null;
    }

    private static PlayerPoseContext buildContext(
            HumanoidRenderState state,
            ItemStack mainStack,
            ItemStack offStack,
            @Nullable Identifier modelId
    ) {
        float timeSeconds = UiAnimator.timeSeconds();
        float recoil = 0.0F;
        float reload = 0.0F;
        float heat = 0.0F;
        float aim = state.isCrouching ? 1.0F : 0.0F;

        if (!mainStack.isEmpty() && modelId != null) {
            IItemAnimationProvider animProvider = ModernItemHandler.getAnimationProvider(mainStack.getItem(), modelId);
            if (animProvider != IItemAnimationProvider.DEFAULT) {
                Minecraft mc = Minecraft.getInstance();
                ItemDisplayContext disp = state.mainArm == HumanoidArm.RIGHT
                        ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                        : ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
                ModernItemRenderContext itemCtx = animProvider.buildContext(
                        mainStack, disp, mc.level, null, timeSeconds
                );
                recoil = itemCtx.recoil();
                reload = itemCtx.reload();
                heat = itemCtx.heat();
                aim = Math.max(aim, itemCtx.aim());
            }
        }
        return PlayerPoseContext.fromState(state, mainStack, offStack, timeSeconds, recoil, reload, heat, aim);
    }

    private static @Nullable Identifier resolveModelId(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Identifier byUsage = ModernItemHandler.getAssociatedModelId(stack.getItem());
        if (byUsage != null) {
            return byUsage;
        }
        Identifier compId = stack.get(DataComponents.ITEM_MODEL);
        if (compId != null) {
            return compId;
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }
}
