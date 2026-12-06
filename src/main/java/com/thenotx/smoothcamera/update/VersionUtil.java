package com.thenotx.smoothcamera.update;

import java.util.regex.Pattern;

/** Pure helpers for release/version handling (no Minecraft or Fabric types). */
public final class VersionUtil {
    private VersionUtil() {
    }

    /** "v1.2.3+mc1.21.11" -> "1.2.3"; "1.2.3-beta.1" stays as is. */
    public static String core(String version) {
        if (version == null) return "";
        String v = version.trim();
        if (v.startsWith("v") || v.startsWith("V")) v = v.substring(1);
        int plus = v.indexOf('+');
        if (plus >= 0) v = v.substring(0, plus);
        return v;
    }

    /**
     * Compares two versions by numeric dot-separated parts; a pre-release suffix ("-beta.1") sorts before the
     * same release. Returns negative if a &lt; b, 0 if equal, positive if a &gt; b.
     */
    public static int compare(String a, String b) {
        String ca = core(a);
        String cb = core(b);
        String preA = "";
        String preB = "";
        int da = ca.indexOf('-');
        if (da >= 0) { preA = ca.substring(da + 1); ca = ca.substring(0, da); }
        int db = cb.indexOf('-');
        if (db >= 0) { preB = cb.substring(db + 1); cb = cb.substring(0, db); }

        String[] pa = ca.split("\\.");
        String[] pb = cb.split("\\.");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            long x = i < pa.length ? parseLong(pa[i]) : 0L;
            long y = i < pb.length ? parseLong(pb[i]) : 0L;
            if (x != y) return Long.compare(x, y);
        }
        if (preA.isEmpty() && preB.isEmpty()) return 0;
        if (preA.isEmpty()) return 1;
        if (preB.isEmpty()) return -1;
        return preA.compareTo(preB);
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    /** True if an asset file name targets exactly this Minecraft version ("mc1.21.11" must not match 1.21.1). */
    public static boolean assetMatchesMinecraft(String assetName, String minecraftVersion) {
        if (assetName == null || minecraftVersion == null || minecraftVersion.isEmpty()) return false;
        Pattern p = Pattern.compile("mc" + Pattern.quote(minecraftVersion) + "(?![0-9])");
        return p.matcher(assetName).find();
    }
}
