package com.taixu.core.daemon;

import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class Log {
    private static final SimpleDateFormat FMT = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);
    private static String path;
    private Log() {}
    static void init(String p) { path = p; }
    static synchronized void i(String msg) {
        String line = FMT.format(new Date()) + " " + msg;
        System.out.println(line);
        if (path == null) return;
        try (FileWriter w = new FileWriter(path, true)) { w.write(line + "\n"); } catch (Throwable ignored) {}
    }
}
