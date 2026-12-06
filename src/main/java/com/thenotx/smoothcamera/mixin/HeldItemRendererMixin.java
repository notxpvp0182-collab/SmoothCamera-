package com.thenotx.smoothcamera.mixin;

import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.compat.CompatHelper;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.controller.TotemAnimationController;
import com.thenotx.smoothcamera.controller.VisualTransitionController;
import com.thenotx.smoothcamera.controller.WeaponAnimationController;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Purely visual first-person animation, applied as small additive offsets before vanilla draws the item:
 *  - Hand/equip transitions
 *  - Shield raise/lower
 *  - Bow draw, full-draw tremble and release recoil
 *  - Crossbow load, charged hold and shot recoil
 *  - Spear hold, charge and thrust
 *  - Totem pulse while the pop effect plays
 * Item use logic is never touched.
 */
@Mixin(value = HeldItemRenderer.class, priority = 1200)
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
        if (!manager.isActive()) {
            return;
        }

        try {
            smoothcamera$apply(manager, config, player, tickProgress, hand, swingProgress, item, equipProgress, matrices);
        } catch (Throwable t) {
            manager.onModuleFailure("held-item", t);
        }
    }

    private void smoothcamera$apply(SmoothCameraManager manager, SmoothCameraConfig config,
                                    AbstractClientPlayerEntity player, float tickProgress, Hand hand,
                                    float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices) {
        VisualTransitionController visual = manager.getVisualController();
        WeaponAnimationController weapons = manager.getWeaponController();
        float dt = manager.getFrameDelta();
        int idx = hand.ordinal();
        float side = hand == Hand.MAIN_HAND ? 1.0f : -1.0f;
        float intensity = config.weaponIntensity;
        Item it = item.getItem();
        boolean using = player.isUsingItem() && player.getActiveHand() == hand;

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
            boolean blocking = using;
            float target = blocking ? 1.0f : 0.0f;
            float smooth = visual.smoothShieldProgress(hand, blocking, dt, config);
            float residual = target - smooth;
            if (Math.abs(residual) > 0.001f) {
                matrices.translate(side * residual * -0.06f, residual * -0.05f, residual * 0.04f);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(residual * -8.0f));
            }
            // Settled block pose: tuck the shield slightly toward the centre of the screen.
            if (smooth > 0.001f) {
                matrices.translate(side * smooth * -0.012f * intensity, smooth * 0.01f * intensity, 0.0f);
            }
            return;
        }

        float age = player.age + tickProgress;

        // Bow
        if (config.bowTransitionEnabled && it instanceof BowItem) {
            float targetPull = 0.0f;
            if (using) {
                int usedTicks = item.getMaxUseTime(player) - player.getItemUseTimeLeft();
                targetPull = Math.min(1.0f, (usedTicks + tickProgress) / 20.0f);
            }
            weapons.bowStep(idx, targetPull, dt, config);
            float pull = weapons.getBowPull(idx);
            float kick = weapons.getBowKick(idx);

            float residual = pull - targetPull;
            if (Math.abs(residual) > 0.001f) {
                matrices.translate(0.0f, residual * 0.02f, residual * 0.05f);
            }
            if (pull > 0.001f) {
                matrices.translate(side * -0.01f * pull * intensity, -0.012f * pull * intensity, 0.03f * pull * intensity);
                if (pull > 0.95f) {
                    // Full-draw tremble
                    matrices.translate(smoothcamera$sin(age * 2.6f) * 0.0012f * intensity,
                            smoothcamera$sin(age * 3.1f + 1.3f) * 0.0012f * intensity, 0.0f);
                }
            }
            if (kick > 0.001f) {
                matrices.translate(0.0f, 0.012f * kick * intensity, 0.08f * kick * intensity);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(4.0f * kick * intensity));
            }
            return;
        }

        // Crossbow
        if (config.bowTransitionEnabled && config.crossbowAnimationEnabled && it instanceof CrossbowItem) {
            boolean charged = CrossbowItem.isCharged(item);
            float usePull = 0.0f;
            if (using) {
                int usedTicks = item.getMaxUseTime(player) - player.getItemUseTimeLeft();
                usePull = Math.min(1.0f, (usedTicks + tickProgress) / 25.0f);
            }
            weapons.crossbowStep(idx, using, usePull, charged, dt, config);
            float pull = weapons.getCrossbowPull(idx);
            float held = weapons.getCrossbowCharged(idx);
            float kick = weapons.getCrossbowKick(idx);

            if (pull > 0.001f) {
                matrices.translate(0.0f, -0.01f * pull * intensity, 0.04f * pull * intensity);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-3.0f * pull * intensity));
            }
            if (held > 0.001f) {
                matrices.translate(0.0f, 0.012f * held * intensity, 0.0f);
            }
            if (kick > 0.001f) {
                matrices.translate(0.0f, 0.01f * kick * intensity, 0.09f * kick * intensity);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(5.0f * kick * intensity));
            }
            return;
        }

        // Spear
        if (config.spearAnimationEnabled && WeaponAnimationController.isSpear(it)) {
            float target = using ? Math.min(1.0f, (item.getMaxUseTime(player) - player.getItemUseTimeLeft() + tickProgress) / 10.0f) : 0.0f;
            weapons.spearStep(idx, target, dt, config);
            float charge = weapons.getSpearCharge(idx);

            // Hold pose
            matrices.translate(side * 0.012f * intensity, -0.008f * intensity, 0.0f);
            if (charge > 0.001f) {
                matrices.translate(0.0f, -0.02f * charge * intensity, 0.10f * charge * intensity);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-10.0f * charge * intensity));
            }
            // Thrust follows the vanilla swing progress, unless Better Combat owns attack animations.
            if (swingProgress > 0.0f && !CompatHelper.yieldSpearThrust(config)) {
                float thrust = smoothcamera$sin((float) Math.PI * swingProgress);
                matrices.translate(0.0f, 0.0f, -0.22f * thrust * intensity);
            }
            return;
        }

        // Totem pulse while the pop effect plays
        if (config.totemAnimationEnabled && it == Items.TOTEM_OF_UNDYING) {
            TotemAnimationController totem = manager.getTotemController();
            float p = totem.getProgress();
            if (p >= 0.0f) {
                float pulse = smoothcamera$sin((float) Math.PI * Math.min(1.0f, p * 2.0f)) * (1.0f - p);
                matrices.translate(0.0f, 0.03f * pulse * intensity, -0.04f * pulse * intensity);
                float s = 1.0f + 0.08f * pulse * intensity;
                matrices.scale(s, s, s);
            }
        }
    }

    @Unique
    private static float smoothcamera$sin(float radians) {
        return (float) Math.sin(radians);
    }
}
