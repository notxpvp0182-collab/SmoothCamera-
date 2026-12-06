package com.thenotx.smoothcamera.update;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.thenotx.smoothcamera.SmoothCameraClient;
import com.thenotx.smoothcamera.config.SmoothCameraConfig;
import net.fabricmc.loader.api.FabricLoader;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Checks the latest published GitHub Release. Notification only: it never downloads or installs anything.
 * <ul>
 *   <li>At most one network request per 12 hours; the last result is cached in the config.</li>
 *   <li>Only a release that ships a jar built for the running Minecraft version counts as an available update.</li>
 *   <li>All failures are swallowed into {@link State#FAILED}.</li>
 * </ul>
 */
public final class UpdateChecker {
    public static final String REPOSITORY = "notxpvp0182-collab/SmoothCamera-";
    private static final String API_URL = "https://api.github.com/repos/" + REPOSITORY + "/releases/latest";
    private static final long MIN_INTERVAL_MS = 12L * 60L * 60L * 1000L;

    public enum State { IDLE, CHECKING, UP_TO_DATE, UPDATE_AVAILABLE, NOT_FOR_THIS_MINECRAFT, FAILED }

    private static volatile State state = State.IDLE;
    private static volatile String latestVersion = "";
    private static volatile String downloadUrl = "";
    private static volatile String releaseUrl = "";
    private static volatile boolean inFlight;

    private UpdateChecker() {
    }

    public static State getState() { return state; }
    public static String getLatestVersion() { return latestVersion; }
    public static String getDownloadUrl() { return downloadUrl.isEmpty() ? releaseUrl : downloadUrl; }

    public static String installedVersion() {
        return FabricLoader.getInstance().getModContainer(SmoothCameraClient.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0.0.0");
    }

    private static String minecraftVersion() {
        return FabricLoader.getInstance().getModContainer("minecraft")
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    /** Starts a check if enabled and not rate-limited. Returns immediately; never blocks the game. */
    public static void checkAsync(SmoothCameraConfig config, boolean force) {
        if (inFlight || (!config.updateCheckEnabled && !force)) {
            return;
        }

        long now = System.currentTimeMillis();
        boolean fresh = config.lastUpdateCheckMs > 0L && now - config.lastUpdateCheckMs < MIN_INTERVAL_MS
                && now >= config.lastUpdateCheckMs;
        if (!force && fresh) {
            if (!config.cachedLatestVersion.isEmpty()) {
                evaluate(config.cachedLatestVersion, config.cachedDownloadUrl, config.cachedReleaseUrl, true);
            } else {
                state = State.UP_TO_DATE;
            }
            return;
        }

        inFlight = true;
        state = State.CHECKING;
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(API_URL))
                    .timeout(Duration.ofSeconds(8))
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "SmoothCamera-UpdateChecker")
                    .GET().build();
            client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                    .thenAccept(response -> handle(config, response))
                    .exceptionally(error -> {
                        fail("network error: " + error.getClass().getSimpleName());
                        return null;
                    });
        } catch (Exception e) {
            fail("could not start request: " + e.getClass().getSimpleName());
        }
    }

    private static void handle(SmoothCameraConfig config, HttpResponse<String> response) {
        try {
            if (response.statusCode() == 404) {
                // No published release yet: not an error.
                config.lastUpdateCheckMs = System.currentTimeMillis();
                config.cachedLatestVersion = "";
                config.cachedDownloadUrl = "";
                config.cachedReleaseUrl = "";
                config.save();
                state = State.UP_TO_DATE;
                inFlight = false;
                return;
            }
            if (response.statusCode() != 200) {
                fail("HTTP " + response.statusCode());
                return;
            }

            JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
            if (json.has("draft") && json.get("draft").getAsBoolean()) {
                state = State.UP_TO_DATE;
                inFlight = false;
                return;
            }
            String tag = json.has("tag_name") ? json.get("tag_name").getAsString() : "";
            String page = json.has("html_url") ? json.get("html_url").getAsString() : "";
            String download = pickAsset(json.getAsJsonArray("assets"), minecraftVersion());

            config.lastUpdateCheckMs = System.currentTimeMillis();
            config.cachedLatestVersion = tag;
            config.cachedDownloadUrl = download;
            config.cachedReleaseUrl = page;
            config.save();

            evaluate(tag, download, page, false);
        } catch (Exception e) {
            fail("bad response: " + e.getClass().getSimpleName());
        }
    }

    private static String pickAsset(JsonArray assets, String mc) {
        if (assets == null) return "";
        for (JsonElement el : assets) {
            JsonObject a = el.getAsJsonObject();
            String name = a.has("name") ? a.get("name").getAsString() : "";
            if (!name.endsWith(".jar") || name.endsWith("-sources.jar")) continue;
            if (VersionUtil.assetMatchesMinecraft(name, mc) && a.has("browser_download_url")) {
                return a.get("browser_download_url").getAsString();
            }
        }
        return "";
    }

    private static void evaluate(String tag, String download, String page, boolean fromCache) {
        latestVersion = VersionUtil.core(tag);
        downloadUrl = download == null ? "" : download;
        releaseUrl = page == null ? "" : page;

        if (latestVersion.isEmpty() || VersionUtil.compare(latestVersion, installedVersion()) <= 0) {
            state = State.UP_TO_DATE;
        } else if (downloadUrl.isEmpty()) {
            state = State.NOT_FOR_THIS_MINECRAFT;
        } else {
            state = State.UPDATE_AVAILABLE;
        }
        inFlight = false;
        SmoothCameraClient.LOGGER.info("Update check{}: latest={}, installed={}, state={}",
                fromCache ? " (cached)" : "", latestVersion, installedVersion(), state);
    }

    private static void fail(String reason) {
        state = State.FAILED;
        inFlight = false;
        SmoothCameraClient.LOGGER.debug("Update check failed: {}", reason);
    }
}
