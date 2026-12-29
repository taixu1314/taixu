package com.taixu.core.daemon;

import java.io.FileInputStream;
import java.util.Properties;

final class Cfg {
    static String apiKey = "";
    static String apiBase = "https://api.deepseek.com";
    static String model = "deepseek-flash";
    private Cfg() {}
    static void load(String path) {
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream(path)) { p.load(in); } catch (Throwable t) { Log.i("cfg load fail " + t); }
        apiKey = p.getProperty("api_key", "").trim();
        apiBase = p.getProperty("api_base", apiBase).trim();
        model = p.getProperty("model", model).trim();
        Log.i("cfg key=" + (apiKey.isEmpty() ? "EMPTY" : "SET") + " base=" + apiBase + " model=" + model);
    }
}
