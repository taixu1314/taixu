package com.taixu.core.daemon;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Volume-key watcher. Preferred path: launch the root-side native helper "evgrab" which
 * EVIOCGRABs the volume key devices exclusively, so the system never sees the keys
 * (no system volume panel, no focus steal, no volume change while the service runs).
 * Fallback: plain evdev readers (volume UI still pops, keys still work).
 */
final class InputWatcher {
    private static final String DIR = "/data/local/tmp/taixu";
    private static volatile long lastUp = 0, lastDown = 0;
    private static volatile Process helper;
    private static final Object FALLBACK_LOCK = new Object();
    private static boolean fallbackStarted = false;

    private InputWatcher() {}

    static void start() {
        if (Settings.grabOn) {
            List<String> devs = volumeDevices();
            File exe = new File(DIR, "evgrab");
            if (!devs.isEmpty() && exe.exists()) {
                try {
                    List<String> cmd = new ArrayList<>();
                    cmd.add(exe.getAbsolutePath());
                    cmd.addAll(devs);
                    ProcessBuilder pb = new ProcessBuilder(cmd);
                    pb.redirectErrorStream(false);
                    Process p = pb.start();
                    helper = p;
                    Log.i("evgrab started devs=" + devs);
                    Thread out = new Thread(() -> readHelper(p), "evgrab-out");
                    out.setDaemon(true);
                    out.start();
                    Thread err = new Thread(() -> drainErr(p), "evgrab-err");
                    err.setDaemon(true);
                    err.start();
                    Thread mon = new Thread(() -> monitor(p), "evgrab-mon");
                    mon.setDaemon(true);
                    mon.start();
                    return;
                } catch (Throwable t) {
                    Log.i("evgrab start fail " + t);
                }
            } else {
                Log.i("evgrab skipped devs=" + devs + " exists=" + exe.exists());
            }
        }
        startRawFallback();
    }

    private static void readHelper(Process p) {
        byte[] hdr = new byte[2];
        byte[] buf = new byte[24];
        try (InputStream in = p.getInputStream()) {
            if (!readFully(in, hdr)) { Log.i("evgrab eof before magic"); return; }
            Log.i("evgrab magic=" + new String(hdr, "UTF-8").trim());
            while (readFully(in, buf)) {
                handle(buf, "grab");
            }
        } catch (Throwable t) {
            Log.i("evgrab out err " + t);
        }
    }

    private static void drainErr(Process p) {
        try (InputStream in = p.getErrorStream()) {
            byte[] b = new byte[512];
            int n;
            while ((n = in.read(b)) > 0) {
                String s = new String(b, 0, n, "UTF-8").trim();
                if (!s.isEmpty()) Log.i("evgrab stderr: " + s);
            }
        } catch (Throwable ignored) {}
    }

    private static void monitor(Process p) {
        try {
            int rc = p.waitFor();
            Log.i("evgrab exited rc=" + rc);
        } catch (Throwable t) {
            Log.i("evgrab wait err " + t);
        }
        helper = null;
        // helper died unexpectedly -> degrade to raw readers so keys still work
        startRawFallback();
    }

    private static boolean readFully(InputStream in, byte[] b) throws Exception {
        int off = 0;
        while (off < b.length) {
            int n = in.read(b, off, b.length - off);
            if (n < 0) return false;
            off += n;
        }
        return true;
    }

    private static void handle(byte[] buf, String src) {
        ByteBuffer bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN);
        short type = bb.getShort(16);
        short code = bb.getShort(18);
        int value = bb.getInt(20);
        if (type != 1 || value != 1) return;
        long now = System.currentTimeMillis();
        if (code == 115) {
            if (now - lastUp < 350) return;
            lastUp = now;
            Log.i("key VOLUMEUP via " + src);
            Solver.onUp();
        } else if (code == 114) {
            if (now - lastDown < 350) return;
            lastDown = now;
            Log.i("key VOLUMEDOWN via " + src);
            Solver.onDown();
        }
    }

    /** Devices whose KEY bitmap advertises KEY_VOLUMEUP(115) or KEY_VOLUMEDOWN(114). */
    private static List<String> volumeDevices() {
        List<String> out = new ArrayList<>();
        try {
            List<String> lines = Files.readAllLines(Paths.get("/proc/bus/input/devices"));
            String handlers = null, keys = null;
            for (int i = 0; i <= lines.size(); i++) {
                String ln = i < lines.size() ? lines.get(i) : "";
                if (ln.trim().isEmpty()) {
                    if (handlers != null && keys != null && hasVolume(keys)) {
                        for (String h : handlers.trim().split("\\s+")) {
                            if (h.matches("event\\d+")) out.add("/dev/input/" + h);
                        }
                    }
                    handlers = null; keys = null;
                } else if (ln.startsWith("H: Handlers=")) {
                    handlers = ln.substring("H: Handlers=".length());
                } else if (ln.startsWith("B: KEY=")) {
                    keys = ln.substring("B: KEY=".length()).trim();
                }
            }
        } catch (Throwable t) {
            Log.i("volumeDevices err " + t);
        }
        return out;
    }

    private static boolean hasVolume(String keys) {
        String[] tok = keys.split("\\s+");
        int n = tok.length;
        for (int bit : new int[]{114, 115}) {
            int wi = bit / 64, bi = bit % 64;
            int idx = n - 1 - wi;
            if (idx < 0 || idx >= n) continue;
            try {
                long v = Long.parseUnsignedLong(tok[idx], 16);
                if (((v >>> bi) & 1L) != 0) return true;
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static void startRawFallback() {
        synchronized (FALLBACK_LOCK) {
            if (fallbackStarted) return;
            fallbackStarted = true;
        }
        File[] evs = new File("/dev/input").listFiles((d, n) -> n.startsWith("event"));
        if (evs == null) { Log.i("no /dev/input events"); return; }
        for (File f : evs) {
            final File file = f;
            Thread t = new Thread(() -> watch(file), "ev-" + f.getName());
            t.setDaemon(true);
            t.start();
        }
        Log.i("raw evdev watchers: " + evs.length);
    }

    private static void watch(File f) {
        byte[] buf = new byte[24];
        try (FileInputStream in = new FileInputStream(f)) {
            while (readFully(in, buf)) handle(buf, f.getName());
        } catch (Throwable t) {
            Log.i("ev " + f.getName() + " err " + t);
        }
    }
}
