package com.thenotx.smoothcamera;

import com.thenotx.smoothcamera.compat.CompatHelper;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.controller.DimensionTransitionController.Dim;
import com.thenotx.smoothcamera.input.SmoothCameraKeybinds;
import com.thenotx.smoothcamera.render.TransitionOverlayRenderer;
import com.thenotx.smoothcamera.update.UpdateChecker;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SmoothCameraClient implements ClientModInitializer {
    public static final String MOD_ID = "smoothcamera";
    public static final Logger LOGGER = LoggerFactory.getLogger("Smooth Camera");

    private RegistryKey<World> lastDimension;
    private boolean updateNotified;

    @Override
    public void onInitializeClient() {
        SmoothCameraConfig config = SmoothCameraConfig.load();
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        manager.init(config);

        CompatHelper.init();
        SmoothCameraKeybinds.register();

        // Reset camera interpolation state safely on join/disconnect
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            manager.onWorldJoin();
            this.lastDimension = null;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            manager.resetAll();
            this.lastDimension = null;
        });

        // Read-only observation when the local player throws an Ender Pearl
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClient()) {
                ItemStack stack = player.getStackInHand(hand);
                if (stack.isOf(Items.ENDER_PEARL)) {
                    manager.getTeleportController().markEnderPearlThrown();
                }
            }
            return ActionResult.PASS;
        });

        // HUD-layer effects (portal iris, End fade, totem burst)
        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> TransitionOverlayRenderer.render(drawContext));

        // Dimension change detection + one-time update notice
        ClientTickEvents.END_CLIENT_TICK.register(client -> onClientTick(client, manager));

        // Rate-limited, asynchronous, notification-only
        UpdateChecker.checkAsync(config, false);

        LOGGER.info("Smooth Camera initialized.");
    }

    private void onClientTick(MinecraftClient client, SmoothCameraManager manager) {
        if (client.world == null) {
            this.lastDimension = null;
            return;
        }

        RegistryKey<World> key = client.world.getRegistryKey();
        if (this.lastDimension != null && key != this.lastDimension) {
            manager.onDimensionChanged(toDim(this.lastDimension), toDim(key));
        }
        this.lastDimension = key;

        manager.tickOverlays(TransitionOverlayRenderer.isLoadingScreen(client));

        if (!this.updateNotified && client.player != null
                && UpdateChecker.getState() == UpdateChecker.State.UPDATE_AVAILABLE
                && manager.getConfig().updateCheckEnabled) {
            this.updateNotified = true;
            client.player.sendMessage(Text.translatable("smoothcamera.update.chat",
                    UpdateChecker.getLatestVersion(), UpdateChecker.installedVersion(), UpdateChecker.getDownloadUrl()), false);
        }
    }

    private static Dim toDim(RegistryKey<World> key) {
        if (key == World.OVERWORLD) return Dim.OVERWORLD;
        if (key == World.NETHER) return Dim.NETHER;
        if (key == World.END) return Dim.END;
        return Dim.OTHER;
    }
}
