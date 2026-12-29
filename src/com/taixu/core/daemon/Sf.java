package com.taixu.core.daemon;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.graphics.Rect;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;

/** Full-screen SurfaceFlinger layer: no WindowManager window, no input channel, skipped by screenshots. */
final class Sf {
    interface Painter { void paint(Canvas c); }

    private static final String DIR = "/data/local/tmp/taixu";
    private static Object sc, tx, surface;
    private static Method lockCanvas, unlockCanvasAndPost;
    private static int W, H;
    private static boolean shown;
    private static Painter painter;

    private Sf() {}

    static int W() { return W; }
    static int H() { return H; }

    private static Object call(Object o, String name, Object... args) throws Exception {
        for (Method m : o.getClass().getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            Class<?>[] ps = m.getParameterTypes();
            boolean ok = true;
            for (int i = 0; i < ps.length; i++) {
                if (args[i] == null) { if (ps[i].isPrimitive()) { ok = false; break; } }
                else if (!wrap(ps[i]).isInstance(args[i])) { ok = false; break; }
            }
            if (ok) return m.invoke(o, args);
        }
        throw new NoSuchMethodException(name + "/" + args.length);
    }

    private static Class<?> wrap(Class<?> c) {
        if (!c.isPrimitive()) return c;
        if (c == int.class) return Integer.class;
        if (c == float.class) return Float.class;
        if (c == boolean.class) return Boolean.class;
        if (c == long.class) return Long.class;
        return c;
    }

    static void init(int w, int h) throws Exception {
        W = w; H = h;
        Class<?> scCls = Class.forName("android.view.SurfaceControl");
        Class<?> bCls = Class.forName("android.view.SurfaceControl$Builder");
        Object b = bCls.getConstructor().newInstance();
        String layerName = (Settings.layer == null || Settings.layer.isEmpty()) ? "VolumeDialog" : Settings.layer;
        call(b, "setName", layerName);
        call(b, "setBufferSize", W, H);
        call(b, "setFormat", PixelFormat.TRANSLUCENT);
        call(b, "setOpaque", false);
        sc = call(b, "build");
        tx = Class.forName("android.view.SurfaceControl$Transaction").getConstructor().newInstance();
        call(tx, "setLayer", sc, Settings.layerZ);
        call(tx, "setPosition", sc, 0f, 0f);
        try { call(tx, "setSkipScreenshot", sc, true); }
        catch (Throwable t) { call(tx, "setFlags", sc, 0x40, 0x40); }
        try { call(tx, "setTrustedOverlay", sc, true); Log.i("sf trusted overlay ok"); }
        catch (Throwable t) { Log.i("sf trusted overlay err " + t); }
        call(tx, "setAlpha", sc, 1f);
        call(tx, "hide", sc);
        call(tx, "apply");
        surface = Class.forName("android.view.Surface").getConstructor(scCls).newInstance(sc);
        lockCanvas = surface.getClass().getMethod("lockCanvas", Rect.class);
        unlockCanvasAndPost = surface.getClass().getMethod("unlockCanvasAndPost", Canvas.class);
        Log.i("sf init fullscreen " + W + "x" + H + " sc=" + sc);
    }

    static synchronized void show(Painter p) {
        painter = p;
        try {
            Canvas c = (Canvas) lockCanvas.invoke(surface, new Object[]{null});
            if (c == null) { Log.i("sf lockCanvas null"); return; }
            p.paint(c);
            if (new File(DIR, "debug_png").exists()) saveDebug(p);
            unlockCanvasAndPost.invoke(surface, c);
            if (!shown) {
                call(tx, "show", sc);
                call(tx, "apply");
                shown = true;
            }
        } catch (Throwable t) {
            Log.i("sf show err " + t);
        }
    }

    static synchronized void redraw() {
        if (painter != null) show(painter);
    }

    static synchronized void hide() {
        if (!shown) return;
        try {
            call(tx, "hide", sc);
            call(tx, "apply");
            shown = false;
        } catch (Throwable t) {
            Log.i("sf hide err " + t);
        }
    }

    private static void saveDebug(Painter p) {
        try {
            Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            p.paint(new Canvas(bmp));
            File f = new File(DIR, "debug.png");
            try (FileOutputStream fo = new FileOutputStream(f)) {
                bmp.compress(Bitmap.CompressFormat.PNG, 90, fo);
            }
        } catch (Throwable t) {
            Log.i("debug png err " + t);
        }
    }
}
