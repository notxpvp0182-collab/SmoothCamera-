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
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Purely visual first-person smoothing for:
 *  - Shield raise/lower transitions
 *  - Hand/equip transitions
 *  - Bow & Crossbow charging visual transitions
 */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {

    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float smoothcamera$smoothEquipProgress(float equipProgress,
                                                   AbstractClientPlayerEntity player, float tickProgress,
                                                   float pitch, Hand hand, float swingProgress,
                                                   ItemStack item, float origEquipProgress) {
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        SmoothCameraConfig config = manager.getConfig();
        if (!config.enabled || !config.handAnimationEnabled) {
            return equipProgress;
        }
        return manager.getVisualController().smoothHandEquip(hand, equipProgress, manager.getFrameDelta(), config);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void smoothcamera$smoothShieldAndBowVisuals(AbstractClientPlayerEntity player, float tickProgress,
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
