package com.taixu.core.daemon;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

/** Plain gray floating answer text drawn straight onto the SF layer (no card, no background). */
final class Hud {
    private static volatile boolean on = false;
    private static volatile String text = "";
    private static Paint P;
    private static Typeface TF;

    private Hud() {}

    static boolean isOn() { return on; }
    static String current() { return text; }

    static synchronized void show(String t) {
        text = t == null ? "" : t;
        on = true;
        Sf.show(Hud::paint);
    }

    static synchronized void hide() {
        if (!on) return;
        on = false;
        Sf.hide();
    }

    static synchronized void repaint() {
        if (on) Sf.show(Hud::paint);
    }

    private static void paint(Canvas c) {
        c.drawColor(0, PorterDuff.Mode.CLEAR);
        if (!on) return;
        String t = text;
        if (t == null || t.isEmpty()) return;
        if (P == null) {
            P = new Paint(Paint.ANTI_ALIAS_FLAG);
            TF = loadFont();
        }
        int size = Settings.size;
        float maxW = Sf.W() * 0.86f;
        float x = Sf.W() * 0.07f;
        P.setTypeface(TF);
        P.setFakeBoldText(false);
        P.setTextSize(size);
        List<String> lines = wrap(P, t, maxW);
        float lh = size * 1.42f;
        float y = Sf.H() * Settings.pos + size;
        float bottom = Sf.H() - 30f;
        int alpha = Math.max(0, Math.min(255, Math.round(255f * Settings.alpha)));
        P.setColor((alpha << 24) | 0x787E86);
        for (String line : lines) {
            if (y > bottom) break;
            c.drawText(line, x, y, P);
            y += lh;
        }
    }

    private static Typeface loadFont() {
        String[] candidates = {
                Settings.font,
                "/system/fonts/NotoSansCJK-Regular.ttc",
                "/system/fonts/NotoSansCJKsc-Regular.otf",
                "/system/fonts/DroidSansFallbackFull.ttf",
                "/system/fonts/DroidSansFallback.ttf",
                "/product/fonts/NotoSansCJK-Regular.ttc",
                "/system/fonts/MiSans-Regular.ttf",
                "/system/fonts/OPlusSans-Regular.ttf",
                "/system/fonts/OPPOSans-R.ttf"
        };
        for (String path : candidates) {
            if (path == null || path.isEmpty()) continue;
            try {
                Typeface tf = Typeface.createFromFile(path);
                if (tf != null) return tf;
            } catch (Throwable ignored) {}
        }
        return Typeface.DEFAULT;
    }

    static List<String> wrap(Paint p, String text, float maxW) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        String[] paras = text.replace("\r", "").split("\n");
        for (String para : paras) {
            if (para.isEmpty()) { out.add(""); continue; }
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < para.length(); i++) {
                char ch = para.charAt(i);
                line.append(ch);
                if (p.measureText(line.toString()) > maxW && line.length() > 1) {
                    line.deleteCharAt(line.length() - 1);
                    out.add(line.toString());
                    line.setLength(0);
                    line.append(ch);
                }
            }
            if (line.length() > 0) out.add(line.toString());
        }
        return out;
    }
}
