package com.taixu.core;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Spatial preview of the SF layer stack: three offset planes + calibrated gray text. */
final class ScopeView extends View {
    private static final String SAMPLE =
            "示例答案文字按当前透明度、字号与位置绘制于寄生层，触摸可穿透，系统截屏跳过该层。";
    private static final String TAG = "寄生层 · SKIP_SCREENSHOT";

    private float alpha = 0.90f, pos = 0.34f;
    private int size = 52;

    private final Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokeP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cornerP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ghostP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tagP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Typeface tf;

    ScopeView(Context c) {
        super(c);
        Typeface found = Typeface.DEFAULT;
        try {
            @SuppressWarnings("unchecked")
            Map<String, Typeface> map = (Map<String, Typeface>)
                    Typeface.class.getMethod("loadPreinstalledSystemFontMap").invoke(null);
            if (map != null) {
                Typeface t = map.get("Noto Sans CJK SC");
                if (t == null) t = map.get("Noto Sans CJK JP");
                if (t != null) found = t;
            }
        } catch (Throwable ignored) {}
        tf = found;
        strokeP.setStyle(Paint.Style.STROKE);
        strokeP.setStrokeWidth(1f);
        cornerP.setColor(Ui.ACCENT);
        cornerP.setStrokeWidth(1.5f);
        ghostP.setColor(Ui.GHOST);
        ghostP.setTypeface(tf);
        tagP.setColor(Ui.ACCENT_STRONG);
        tagP.setTextSize(Ui.dp(c, 9.5f));
        tagP.setAlpha(185);
    }

    void configure(float alpha, int size, float pos) {
        this.alpha = alpha;
        this.size = size;
        this.pos = pos;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        Context c = getContext();
        float d = c.getResources().getDisplayMetrics().density;

        // deep backdrop with three hairline offset planes
        cv.drawColor(0xFF0A0E14);

        plane(cv, w, h, 22 * d, 18 * d, 14 * d, 0x061C2635, 0x2EC4DAF5);
        plane(cv, w, h, 14 * d, 12 * d, 7 * d, 0x088FB6D9, 0x4C8FB6D9);
        float inset = 12 * d, tilt = 4 * d;
        plane(cv, w, h, inset, inset, 0, 0x0C8FB6D9, 0x8CB4D2EC);

        // corner marks
        float m = inset + 8 * d, arm = 12 * d;
        cv.drawLine(m, inset + 6 * d, m + arm, inset + 6 * d, cornerP);
        cv.drawLine(m, inset + 6 * d, m, inset + 6 * d + arm, cornerP);
        cv.drawLine(w - m, h - inset - 10 * d, w - m - arm, h - inset - 10 * d, cornerP);
        cv.drawLine(w - m, h - inset - 10 * d, w - m, h - inset - 10 * d - arm, cornerP);

        // gray text preview
        float left = inset + 10 * d, right = w - left;
        float textDp = size * 0.29f;
        ghostP.setTextSize(textDp * d);
        ghostP.setAlpha(Math.round(255 * Math.max(0f, Math.min(1f, alpha))));
        List<String> lines = wrap(SAMPLE, right - left);
        float lh = textDp * 1.45f * d;
        float top = (inset + (h - inset * 2) * Math.max(0.05f, Math.min(0.95f, pos))) - lh * lines.size() / 2f;
        top = Math.max(inset + 4 * d, Math.min(h - inset - lh * lines.size() - 18 * d, top));
        for (int i = 0; i < lines.size(); i++) {
            cv.drawText(lines.get(i), left, top + lh * i + lh * 0.78f, ghostP);
        }
        cv.drawText(TAG, inset + 12 * d, h - inset - 10 * d, tagP);
    }

    private void plane(Canvas cv, float w, float h, float inset, float yOff, float tilt,
                       int fill, int stroke) {
        float x0 = inset, x1 = w - inset, y0 = inset + yOff, y1 = h - inset - yOff * 0.2f;
        path.reset();
        path.moveTo(x0 + tilt, y0);
        path.lineTo(x1 - tilt, y0);
        path.lineTo(x1, y1);
        path.lineTo(x0, y1);
        path.close();
        fillP.setColor(fill);
        cv.drawPath(path, fillP);
        strokeP.setColor(stroke);
        cv.drawPath(path, strokeP);
    }

    private List<String> wrap(String s, float maxW) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            cur.append(s.charAt(i));
            if (ghostP.measureText(cur.toString()) > maxW) {
                out.add(cur.substring(0, cur.length() - 1));
                cur.setLength(0);
                cur.append(s.charAt(i));
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }
}
