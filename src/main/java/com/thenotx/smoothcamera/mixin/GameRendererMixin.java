package com.thenotx.smoothcamera.mixin;

import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.compat.CompatHelper;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Smooths:
 *  - Sprint FOV transitions in getFov (plus End-fall and totem FOV punches, added after smoothing)
 *  - Damage camera tilt transitions in tiltViewWhenHurt
 */
@Mixin(value = GameRenderer.class, priority = 1200)
public abstract class GameRendererMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void smoothcamera$smoothFov(Camera camera, float tickProgress, boolean changingFov,
                                        CallbackInfoReturnable<Float> cir) {
        if (!changingFov) {
            return;
        }
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        SmoothCameraConfig config = manager.getConfig();
        if (!manager.isActive()) {
            return;
        }

        try {
            float fov = cir.getReturnValue();

            // While the bed blend runs, pass the vanilla FOV straight through (smoothing here caused FOV pops).
            if (config.sprintFovEnabled && !manager.isSleepBlending()) {
                fov = manager.getFovController().processFov(fov, manager.getFrameDelta(), config);
            }

            float bonus = manager.getDimensionController().getEndFovBonus();
            if (config.totemAnimationEnabled) {
                bonus += manager.getTotemController().getFovPunch();
            }
            if (bonus != 0.0f) {
                fov += bonus;
            }
            cir.setReturnValue(fov);
        } catch (Throwable t) {
            manager.onModuleFailure("fov", t);
        }
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void smoothcamera$smoothDamageCamera(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        SmoothCameraConfig config = manager.getConfig();
        if (!manager.isActive() || !config.damageCameraEnabled || CompatHelper.yieldDamageTilt(config)) {
            return;
        }

        if (!(this.client.getCameraEntity() instanceof LivingEntity living)) {
            return;
        }

        try {
            float hurtTime = living.hurtTime - tickProgress;
            float targetTilt = 0.0f;

            if (living.isDead()) {
                float deathAngle = Math.min(living.deathTime + tickProgress, 20.0f);
                targetTilt = 40.0f - 8000.0f / (deathAngle + 200.0f);
            } else if (hurtTime >= 0.0f && living.maxHurtTime > 0) {
                float normalized = hurtTime / (float) living.maxHurtTime;
                normalized = MathHelper.sin(normalized * normalized * normalized * normalized * (float) Math.PI);
                double strength = this.client.options.getDamageTiltStrength().getValue();
                targetTilt = (float) (-normalized * 14.0f * strength);
            }

            float smoothedTilt = manager.getVisualController().smoothDamageTilt(targetTilt, manager.getFrameDelta(), config);
            if (Math.abs(smoothedTilt) > 0.001f) {
                float damageTiltYaw = living.getDamageTiltYaw();
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-damageTiltYaw));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(smoothedTilt));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(damageTiltYaw));
            }

            ci.cancel();
        } catch (Throwable t) {
            manager.onModuleFailure("damage-tilt", t);
        }
    }
}
