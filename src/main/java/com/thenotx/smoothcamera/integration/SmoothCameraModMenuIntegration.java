package com.thenotx.smoothcamera.integration;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import com.thenotx.smoothcamera.gui.SmoothCameraScreen;

public final class SmoothCameraModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return SmoothCameraScreen::new;
    }
}
