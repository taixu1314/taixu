package com.taixu.core.daemon;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

final class Exec {
    private Exec() {}
    static String run(String cmd, long timeoutMs) {
        Process p = null;
        try {
            p = new ProcessBuilder("/system/bin/sh", "-c", cmd).redirectErrorStream(true).start();
            final Process fp = p;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            Thread t = new Thread(() -> {
                try (InputStream in = fp.getInputStream()) {
                    byte[] b = new byte[4096]; int n;
                    while ((n = in.read(b)) > 0) bos.write(b, 0, n);
                } catch (Throwable ignored) {}
            });
            t.setDaemon(true);
            t.start();
            boolean done = p.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
            if (!done) { p.destroy(); t.join(300); }
            else t.join(300);
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Throwable e) {
            if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
            return "";
        }
    }
}
