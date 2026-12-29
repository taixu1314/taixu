package com.taixu.core.daemon;

import java.io.File;
import java.io.FileInputStream;
import java.util.Properties;

/** Runtime settings, hot-reloaded from /data/local/tmp/taixu/settings.properties. */
final class Settings {
    static final String PATH = "/data/local/tmp/taixu/settings.properties";
    private static final File F = new File(PATH);

    static volatile float alpha = 0.9f;
    static volatile int size = 52;
    static volatile float pos = 0.34f;
    static volatile boolean searchOn = true;
    static volatile boolean grabOn = true;
    static volatile String model = "";
    static volatile String target = "com.chaoxing.mobile";
    static volatile String layer = "VolumeDialog";
    static volatile int layerZ = 2147000000;
    static volatile String font = "";

    private static long lastMod = Long.MIN_VALUE;

    private Settings() {}

    static synchronized boolean reload(boolean force) {
        long m = F.exists() ? F.lastModified() : 0L;
        if (!force && m == lastMod) return false;
        lastMod = m;
        if (!F.exists()) return false;
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream(F)) {
            p.load(in);
        } catch (Throwable t) {
            Log.i("settings load fail " + t);
            return false;
        }
        alpha = clamp(Float.parseFloat(p.getProperty("alpha", String.valueOf(alpha)).trim()), 0.2f, 1f);
        size = Math.max(24, Math.min(120, Integer.parseInt(p.getProperty("size", String.valueOf(size)).trim())));
        pos = clamp(Float.parseFloat(p.getProperty("pos", String.valueOf(pos)).trim()), 0.05f, 0.9f);
        searchOn = !"false".equalsIgnoreCase(p.getProperty("search", "true").trim());
        grabOn = !"false".equalsIgnoreCase(p.getProperty("grab", "true").trim());
        model = p.getProperty("model", "").trim();
        target = p.getProperty("target", target).trim();
        layer = p.getProperty("layer", layer).trim();
        font = p.getProperty("font", "").trim();
        try { layerZ = Integer.parseInt(p.getProperty("z", String.valueOf(layerZ)).trim()); } catch (Throwable ignored) {}
        Log.i("settings loaded alpha=" + alpha + " size=" + size + " pos=" + pos + " search=" + searchOn + " grab=" + grabOn + " model=" + model + " target=" + target);
        return true;
    }

    private static float clamp(float v, float a, float b) {
        return v < a ? a : Math.min(v, b);
    }
}
