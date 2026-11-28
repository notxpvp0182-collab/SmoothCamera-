package com.thenotx.smoothcamera.mixin;

import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.controller.VisualTransitionController;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Purely visual first-person smoothing for:
 *  - Hand/equip transitions
 *  - Shield raise/lower transitions
 *  - Bow & Crossbow charging visual transitions
 */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void smoothcamera$smoothFirstPersonVisuals(AbstractClientPlayerEntity player, float tickProgress,
                                                       float pitch, Hand hand, float swingProgress,
                                                       ItemStack item, float equipProgress,
                                                       MatrixStack matrices,
                                                       OrderedRenderCommandQueue orderedRenderCommandQueue,
                                                       int light, CallbackInfo ci) {
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        SmoothCameraConfig config = manager.getConfig();
        if (!config.enabled) {
            return;
        }

        VisualTransitionController visual = manager.getVisualController();
        float dt = manager.getFrameDelta();

        // Smooth Hand / Equip Visual Transition (vanilla applies equipProgress * -0.6F on Y)
        if (config.handAnimationEnabled) {
            float smoothEquip = visual.smoothHandEquip(hand, equipProgress, dt, config);
            float equipDelta = equipProgress - smoothEquip;
            if (Math.abs(equipDelta) > 0.001f) {
                matrices.translate(0.0f, equipDelta * 0.6f, 0.0f);
            }
        }

        // Smooth Shield Raise/Lower Visual
        if (config.shieldAnimationEnabled && item.isOf(Items.SHIELD)) {
            boolean blocking = player.isUsingItem() && player.getActiveHand() == hand;
            float target = blocking ? 1.0f : 0.0f;
            float smooth = visual.smoothShieldProgress(hand, blocking, dt, config);
            float residual = target - smooth;
            if (Math.abs(residual) > 0.001f) {
                float side = hand == Hand.MAIN_HAND ? 1.0f : -1.0f;
                matrices.translate(side * residual * -0.06f, residual * -0.05f, residual * 0.04f);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(residual * -8.0f));
            }
        }

        // Smooth Bow / Crossbow Draw & Release Visual
        if (config.bowTransitionEnabled && (item.getItem() instanceof BowItem || item.getItem() instanceof CrossbowItem)) {
            float targetPull = 0.0f;
            if (player.isUsingItem() && player.getActiveHand() == hand) {
                int usedTicks = item.getMaxUseTime(player) - player.getItemUseTimeLeft();
                targetPull = Math.min(1.0f, (usedTicks + tickProgress) / 20.0f);
            } else if (item.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(item)) {
                targetPull = 1.0f;
            }
            float smoothPull = visual.smoothBowCharge(hand, targetPull, dt, config);
            float residual = smoothPull - targetPull;
            if (Math.abs(residual) > 0.001f) {
                matrices.translate(0.0f, residual * 0.02f, residual * 0.05f);
            }
        }
    }
}
