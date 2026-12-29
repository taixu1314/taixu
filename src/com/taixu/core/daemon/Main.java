package com.taixu.core.daemon;

import java.io.File;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Main {
    private static final String DIR = "/data/local/tmp/taixu";

    public static void main(String[] args) {
        try {
            File dir = new File(DIR);
            if (!dir.exists()) dir.mkdirs();
            Log.init(DIR + "/daemon.log");
            Log.i("daemon starting pid=" + android.os.Process.myPid());
            try (java.io.FileWriter w = new java.io.FileWriter(DIR + "/daemon.pid")) {
                w.write(String.valueOf(android.os.Process.myPid()));
            }
            Cfg.load(DIR + "/config.properties");
            Settings.reload(true);
            Class<?> tf = Class.forName("android.graphics.Typeface");
            tf.getDeclaredMethod("loadPreinstalledSystemFontMap").invoke(null);
            int[] sz = screenSize();
            Sf.init(sz[0], sz[1]);
            InputWatcher.start();
            Log.i("daemon ready " + sz[0] + "x" + sz[1]);
            File tUp = new File(DIR, "trig_up");
            File tDn = new File(DIR, "trig_dn");
            File tQuit = new File(DIR, "trig_quit");
            File tReplay = new File(DIR, "trig_replay");
            File tReset = new File(DIR, "trig_reset");
            File tAsk = new File(DIR, "trig_ask");
            long lastFgCheck = 0;
            while (true) {
                if (tQuit.exists()) { tQuit.delete(); Log.i("quit requested"); Hud.hide(); break; }
                if (tUp.exists()) { tUp.delete(); Log.i("trigger up"); Solver.onUp(); }
                if (tDn.exists()) { tDn.delete(); Log.i("trigger down"); Solver.onDown(); }
                if (tReplay.exists()) { tReplay.delete(); Log.i("trigger replay"); Solver.replay(); }
                if (tReset.exists()) { tReset.delete(); Log.i("trigger reset"); Solver.resetShown(); }
                if (tAsk.exists()) { tAsk.delete(); Log.i("trigger ask"); Solver.onAsk(); }
                if (Settings.reload(false) && Hud.isOn()) Hud.repaint();
                if (Hud.isOn()) {
                    long now = System.currentTimeMillis();
                    if (now - lastFgCheck > 1000) {
                        lastFgCheck = now;
                        if (!Reader.isLearningForeground()) { Log.i("left learning app -> hide"); Hud.hide(); }
                    }
                }
                Thread.sleep(200);
            }
            Log.i("daemon exit");
        } catch (Throwable t) {
            Log.i("main fatal " + t);
        }
        System.exit(0);
    }

    private static int[] screenSize() {
        String o = Exec.run("/system/bin/wm size", 4000);
        Matcher m = Pattern.compile("Physical size:\\s*(\\d+)x(\\d+)").matcher(o);
        if (m.find()) {
            return new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))};
        }
        Log.i("wm size fallback: " + o.trim());
        return new int[]{1080, 2400};
    }
}
