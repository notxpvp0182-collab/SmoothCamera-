package com.thenotx.smoothcamera.mixin;

import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Read-only observation of the local player (never writes player state):
 *  - client position jumps (Ender Pearl visual camera transition)
 *  - the vanilla portal intensity (drives the circular Nether portal iris)
 *  - totem consumption (drives the totem pop effect)
 * The old behaviour of writing a smoothed value back into nauseaIntensity is gone: that fed our own value back
 * into vanilla's portal logic and kept the portal overlay on screen after the dimension change.
 */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
    @Shadow public float nauseaIntensity;

    @Unique private boolean smoothcamera$hasLastPos;
    @Unique private double smoothcamera$lastX;
    @Unique private double smoothcamera$lastY;
    @Unique private double smoothcamera$lastZ;

    @Unique private int smoothcamera$lastTotems = -1;
    @Unique private int smoothcamera$totemPendingTicks;

    @Inject(method = "tick", at = @At("TAIL"))
    private void smoothcamera$observePlayer(CallbackInfo ci) {
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        SmoothCameraConfig config = manager.getConfig();
        if (!manager.isActive()) {
            return;
        }

        try {
            ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;

            double x = self.getX();
            double y = self.getY();
            double z = self.getZ();

            if (this.smoothcamera$hasLastPos && config.enderPearlEnabled && self.isAlive()) {
                manager.getTeleportController().onPotentialTeleport(
                        this.smoothcamera$lastX, this.smoothcamera$lastY, this.smoothcamera$lastZ,
                        x, y, z, config
                );
            }

            this.smoothcamera$lastX = x;
            this.smoothcamera$lastY = y;
            this.smoothcamera$lastZ = z;
            this.smoothcamera$hasLastPos = true;

            // Portal intensity (vanilla re-uses this field for the Nausea status effect: ignore that case).
            float portal = self.hasStatusEffect(StatusEffects.NAUSEA) ? 0.0f : this.nauseaIntensity;
            manager.getDimensionController().onNausea(portal);

            // Totem of Undying popped: a totem left a hand and health was set to the post-totem value.
            if (config.totemAnimationEnabled) {
                int totems = smoothcamera$countTotems(self);
                if (this.smoothcamera$lastTotems >= 0 && totems < this.smoothcamera$lastTotems) {
                    this.smoothcamera$totemPendingTicks = 10;
                }
                this.smoothcamera$lastTotems = totems;

                if (this.smoothcamera$totemPendingTicks > 0) {
                    this.smoothcamera$totemPendingTicks--;
                    float health = self.getHealth();
                    if (self.isAlive() && health > 0.0f && health <= 1.01f) {
                        manager.getTotemController().trigger();
                        this.smoothcamera$totemPendingTicks = 0;
                    }
                }
            }
        } catch (Throwable t) {
            manager.onModuleFailure("player-observer", t);
        }
    }

    @Unique
    private static int smoothcamera$countTotems(ClientPlayerEntity player) {
        ItemStack main = player.getMainHandStack();
        ItemStack off = player.getOffHandStack();
        int count = 0;
        if (main.isOf(Items.TOTEM_OF_UNDYING)) count += main.getCount();
        if (off.isOf(Items.TOTEM_OF_UNDYING)) count += off.getCount();
        return count;
    }
}
