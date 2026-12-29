package com.taixu.core;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Spatial visual tokens and unified components shared by MainActivity and Panel. */
final class Ui {
    static final int CANVAS = 0xFF070A0F;
    static final int SPACE1 = 0xFF0D131D;
    static final int GLASS = 0xAD1C2635;
    static final int GLASS_STRONG = 0xD1202B3C;
    static final int GLASS_SOFT = 0x0EFFFFFF;
    static final int EDGE = 0x30C4DAF5;
    static final int EDGE_HI = 0x57E2F0FF;
    static final int INK = 0xFFF2F6FB;
    static final int INK_MUTED = 0xFFBCC8D8;
    static final int INK_SUBTLE = 0xFF8392A8;
    static final int ACCENT = 0xFF8FB6D9;
    static final int ACCENT_STRONG = 0xFFB4D2EC;
    static final int SIGNAL = 0xFF8CC9B0;
    static final int WARN = 0xFFD5B286;
    static final int DANGER = 0xFFD99A98;
    static final int GHOST = 0xFF787E86;

    private Ui() {}

    static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static GradientDrawable box(int fill, int stroke, int strokePx, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radiusPx);
        if (strokePx > 0) g.setStroke(strokePx, stroke);
        return g;
    }

    /** Top-lit glass surface with an inner 1px highlight edge. */
    static Drawable glass(Context c, float radiusDp, int fill) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{fill, darken(fill, 0.90f)});
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(Math.max(1, dp(c, 1)), EDGE);
        return g;
    }

    static int darken(int argb, float f) {
        int a = (argb >>> 24) & 0xFF, r = (argb >>> 16) & 0xFF,
                g = (argb >>> 8) & 0xFF, b = argb & 0xFF;
        return (a << 24) | (Math.round(r * f) << 16) | (Math.round(g * f) << 8) | Math.round(b * f);
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView v = new TextView(c);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        if (bold) v.getPaint().setFakeBoldText(true);
        return v;
    }

    static Button btn(Context c, String s, boolean primary) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setMinHeight(dp(c, 40));
        b.setMinimumHeight(dp(c, 40));
        b.setMinWidth(0);
        b.setPadding(dp(c, 12), 0, dp(c, 12), 0);
        if (primary) {
            GradientDrawable gd = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM, new int[]{ACCENT_STRONG, ACCENT});
            gd.setCornerRadius(dp(c, 8));
            b.setTextColor(CANVAS);
            b.setBackground(gd);
        } else {
            b.setTextColor(INK);
            b.setBackground(box(GLASS_SOFT, EDGE, 1, dp(c, 8)));
        }
        return b;
    }

    static Button quietBtn(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setMinHeight(dp(c, 40));
        b.setMinimumHeight(dp(c, 40));
        b.setMinWidth(0);
        b.setPadding(dp(c, 8), 0, dp(c, 8), 0);
        b.setTextColor(INK_MUTED);
        b.setBackground(box(Color.TRANSPARENT, 0, 0, dp(c, 8)));
        return b;
    }

    static EditText field(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(INK_SUBTLE);
        e.setTextColor(INK);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        e.setSingleLine(true);
        e.setMinHeight(dp(c, 40));
        e.setPadding(dp(c, 12), dp(c, 8), dp(c, 12), dp(c, 8));
        e.setBackground(box(0x66070A0F, EDGE, 1, dp(c, 8)));
        return e;
    }

    static SeekBar slider(Context c, int progress) {
        SeekBar s = new SeekBar(c);
        s.setMax(100);
        s.setProgress(progress);
        s.setPadding(0, dp(c, 6), 0, dp(c, 6));
        s.setThumbOffset(dp(c, 6));

        int h = dp(c, 3);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x24000000 | (EDGE & 0xFFFFFF));
        bg.setSize(-1, h);
        GradientDrawable fg = new GradientDrawable();
        fg.setColor(ACCENT);
        fg.setSize(-1, h);
        android.graphics.drawable.ClipDrawable clip =
                new android.graphics.drawable.ClipDrawable(fg, Gravity.START,
                        android.graphics.drawable.ClipDrawable.HORIZONTAL);
        LayerDrawable track = new LayerDrawable(new Drawable[]{bg, clip});
        track.setId(0, android.R.id.background);
        track.setId(1, android.R.id.progress);
        s.setProgressDrawable(track);

        int ts = dp(c, 14);
        GradientDrawable th = new GradientDrawable();
        th.setShape(GradientDrawable.OVAL);
        th.setSize(ts, ts);
        th.setColor(INK);
        th.setStroke(2, CANVAS);
        s.setThumb(new InsetDrawable(th, dp(c, 1)));
        return s;
    }

    static Switch toggle(Context c, String label, boolean on) {
        Switch s = new Switch(c);
        s.setText(label);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        s.setTextColor(INK_MUTED);
        s.setChecked(on);
        s.setMinHeight(dp(c, 44));
        s.setPadding(0, 0, 0, 0);
        s.setThumbTextPadding(0);

        StateListDrawable track = new StateListDrawable();
        track.addState(new int[]{android.R.attr.state_checked}, box(ACCENT, 0, 0, dp(c, 11)));
        track.addState(new int[]{}, box(0xFF202B3C, EDGE, 1, dp(c, 11)));
        s.setTrackDrawable(new InsetDrawable(track, dp(c, 1), dp(c, 5), dp(c, 1), dp(c, 5)));

        StateListDrawable thumb = new StateListDrawable();
        thumb.addState(new int[]{android.R.attr.state_checked}, dot(CANVAS, dp(c, 15)));
        thumb.addState(new int[]{}, dot(INK_SUBTLE, dp(c, 15)));
        s.setThumbDrawable(new InsetDrawable(thumb, dp(c, 3), dp(c, 4), dp(c, 3), dp(c, 4)));
        return s;
    }

    static GradientDrawable dot(int color, int size) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setSize(size, size);
        g.setColor(color);
        return g;
    }

    /** Soft blurred shadow behind a glass surface. */
    static final class SoftShadow extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float radius, inset;

        SoftShadow(Context c, float radiusDp) {
            radius = dp(c, radiusDp);
            inset = dp(c, 10);
            paint.setColor(0xB3000000);
            paint.setMaskFilter(new BlurMaskFilter(dp(c, 16), BlurMaskFilter.Blur.NORMAL));
        }

        @Override public void draw(Canvas cv) {
            rect.set(getBounds().left + inset, getBounds().top + inset * 0.6f,
                    getBounds().right - inset, getBounds().bottom - inset * 0.3f);
            cv.drawRoundRect(rect, radius, radius, paint);
        }
        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Glass surface container, sized by its children. */
    static LinearLayout glassRoot(Context c, float radiusDp, int fill) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(Ui.glass(c, radiusDp, fill));
        return l;
    }

    static void spring(View v) {
        ObjectAnimator a = ObjectAnimator.ofFloat(v, "scaleX", 0.97f, 1f);
        a.setDuration(280);
        a.setInterpolator(new OvershootInterpolator(1.6f));
        a.start();
        ObjectAnimator b = ObjectAnimator.ofFloat(v, "scaleY", 0.97f, 1f);
        b.setDuration(280);
        b.setInterpolator(new OvershootInterpolator(1.6f));
        b.start();
    }
}
