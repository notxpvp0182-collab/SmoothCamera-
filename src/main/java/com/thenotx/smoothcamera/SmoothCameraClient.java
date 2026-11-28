package com.thenotx.smoothcamera;

import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.input.SmoothCameraKeybinds;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SmoothCameraClient implements ClientModInitializer {
    public static final String MOD_ID = "smoothcamera";
    public static final Logger LOGGER = LoggerFactory.getLogger("Smooth Camera");

    @Override
    public void onInitializeClient() {
        SmoothCameraConfig config = SmoothCameraConfig.load();
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        manager.init(config);

        SmoothCameraKeybinds.register();

        // Reset camera interpolation state safely on join/disconnect
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> manager.resetAll());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> manager.resetAll());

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

        LOGGER.info("Smooth Camera initialized.");
    }
}
