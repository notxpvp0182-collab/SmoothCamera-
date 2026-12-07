package com.thenotx.smoothcamera.render;

import com.thenotx.smoothcamera.SmoothCameraManager;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import com.thenotx.smoothcamera.controller.DimensionTransitionController;
import com.thenotx.smoothcamera.controller.TotemAnimationController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.ChunkPos;

/**
 * Draws the HUD-layer effects using only DrawContext.fill (no matrix or texture APIs):
 *  - End arrival fade-in
 *  - Rotating circular portal iris
 *  - Totem pop burst
 * Allocation-free and returns immediately when nothing is active.
 */
public final class TransitionOverlayRenderer {
    private static final int PORTAL_DARK = 0x14051F;
    private static final int PORTAL_GLOW = 0xB46BFF;

    private TransitionOverlayRenderer() {
    }

    /**
     * True while the new dimension is still loading: no player yet, or the chunk the player stands in is not
     * loaded. Uses chunk state instead of a specific loading-screen class, which differs between versions.
     */
    public static boolean isLoadingScreen(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            return true;
        }
        ChunkPos chunk = client.player.getChunkPos();
        return !client.world.getChunkManager().isChunkLoaded(chunk.x, chunk.z);
    }

    public static void render(DrawContext context) {
        SmoothCameraManager manager = SmoothCameraManager.getInstance();
        if (!manager.isActive()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) {
            return;
        }

        try {
            manager.tickOverlays(isLoadingScreen(client));

            DimensionTransitionController dim = manager.getDimensionController();
            TotemAnimationController totem = manager.getTotemController();
            SmoothCameraConfig config = manager.getConfig();

            boolean endFade = dim.getEndFade() > 0.003f;
            boolean portal = dim.isPortalVisible();
            boolean totemOn = config.totemAnimationEnabled && totem.isActive();
            if (!endFade && !portal && !totemOn) {
                return;
            }

            int w = client.getWindow().getScaledWidth();
            int h = client.getWindow().getScaledHeight();

            if (endFade) {
                context.fill(0, 0, w, h, argb(dim.getEndFade(), 0x000000));
            }
            if (portal) {
                drawIris(context, w, h, dim.getPortalCoverage(), dim.getPortalSpin());
            }
            if (totemOn) {
                drawTotemBurst(context, w, h, totem.getProgress(), config.weaponIntensity);
            }
        } catch (Throwable t) {
            manager.onModuleFailure("overlay", t);
        }
    }

    private static int argb(float alpha01, int rgb) {
        int a = (int) (Math.max(0.0f, Math.min(1.0f, alpha01)) * 255.0f);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static void drawIris(DrawContext c, int w, int h, float coverage, float spinDeg) {
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float maxR = (float) Math.hypot(cx, cy) + 2.0f;
        float open = 1.0f - Math.min(1.0f, Math.max(0.0f, coverage));
        float r = maxR * open * open;
        int dark = 0xFF000000 | PORTAL_DARK;

        int step = h > 300 ? 2 : 1;
        for (int y = 0; y < h; y += step) {
            float dy = (y + step * 0.5f) - cy;
            if (Math.abs(dy) >= r) {
                c.fill(0, y, w, y + step, dark);
            } else {
                float half = (float) Math.sqrt(r * r - dy * dy);
                int left = (int) (cx - half);
                int right = (int) (cx + half);
                if (left > 0) c.fill(0, y, left, y + step, dark);
                if (right < w) c.fill(right, y, w, y + step, dark);
            }
        }

        if (coverage >= 0.995f) {
            return;
        }

        float spin = (float) Math.toRadians(spinDeg);
        float fade = Math.min(1.0f, r / 24.0f);

        // Glowing rim just inside the iris edge.
        int rimDots = 64;
        for (int i = 0; i < rimDots; i++) {
            float a = spin * 0.5f + i * (float) (Math.PI * 2.0 / rimDots);
            int px = (int) (cx + Math.cos(a) * (r - 2.0f));
            int py = (int) (cy + Math.sin(a) * (r - 2.0f));
            if (px < 0 || py < 0 || px >= w || py >= h) continue;
            c.fill(px - 1, py - 1, px + 2, py + 2, argb(0.55f * fade, PORTAL_GLOW));
        }

        // Three spiral arms sweeping outward over the dark area.
        float reach = maxR * 0.14f + 30.0f;
        int arms = 3;
        int dots = 18;
        for (int arm = 0; arm < arms; arm++) {
            for (int i = 0; i < dots; i++) {
                float t = i / (float) (dots - 1);
                float rad = r + 4.0f + t * reach;
                float a = spin + arm * (float) (Math.PI * 2.0 / arms) + t * 1.6f;
                int px = (int) (cx + Math.cos(a) * rad);
                int py = (int) (cy + Math.sin(a) * rad);
                if (px < 0 || py < 0 || px >= w || py >= h) continue;
                int size = 1 + (int) ((1.0f - t) * 2.0f);
                c.fill(px - size, py - size, px + size + 1, py + size + 1, argb(0.8f * (1.0f - t) * fade, PORTAL_GLOW));
            }
        }
    }

    private static void drawTotemBurst(DrawContext c, int w, int h, float p, float intensity) {
        if (p < 0.0f) {
            return;
        }
        float inv = 1.0f - p;
        float flash = inv * inv * 0.45f * Math.min(1.0f, intensity);
        if (flash > 0.004f) {
            c.fill(0, 0, w, h, argb(flash, 0xF2E27A));
        }

        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float maxR = (float) Math.hypot(cx, cy) * 0.75f;
        float eased = 1.0f - inv * inv * inv;
        int particles = 32;
        for (int i = 0; i < particles; i++) {
            float seed = (i * 0.61803398f) % 1.0f;
            float a = i * (float) (Math.PI * 2.0 / particles) + seed * 0.6f;
            float rad = maxR * eased * (0.35f + 0.65f * seed);
            int px = (int) (cx + Math.cos(a) * rad);
            int py = (int) (cy + Math.sin(a) * rad);
            if (px < 0 || py < 0 || px >= w || py >= h) continue;
            int size = 1 + (int) (seed * 2.0f + inv * 1.5f);
            int rgb = (i & 1) == 0 ? 0x7CFC00 : 0xFFD700;
            c.fill(px - size, py - size, px + size + 1, py + size + 1, argb(inv * 0.9f, rgb));
        }
    }
}
