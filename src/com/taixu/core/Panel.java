package com.taixu.core;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.TimeUnit;

/** Floating panel with spatial glass styling, unified components and elastic feedback. */
final class Panel {
    private static final String DIR = "/data/local/tmp/taixu";
    private static final String[] SU_CANDIDATES = {
            "/system/bin/su", "/system/xbin/su",
            "/data/adb/ksu/bin/su", "/data/adb/ap/bin/su", "/data/adb/magisk/su", "su"
    };
    private static String suBin = null;

    private static View root;
    private static WindowManager wm;
    private static WindowManager.LayoutParams lp;
    private static LinearLayout chatBox;
    private static ScrollView scroll;
    private static EditText input;
    private static LinearLayout body;
    private static TextView foldBtn;
    private static boolean busyAsk = false;
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private Panel() {}

    static void show(final Activity act) {
        if (root != null) {
            try { root.setVisibility(View.VISIBLE); } catch (Throwable ignored) {}
            return;
        }
        final Context ctx = act.getApplicationContext();
        wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
        final float d = ctx.getResources().getDisplayMetrics().density;
        int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        int panelW = Math.min(Ui.dp(ctx, 320), (int) (screenW * 0.72f));

        LinearLayout shell = new LinearLayout(ctx);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(Ui.dp(ctx, 6), Ui.dp(ctx, 6), Ui.dp(ctx, 6), Ui.dp(ctx, 8));
        shell.setBackground(new Ui.SoftShadow(ctx, 12));
        shell.setLayerType(View.LAYER_TYPE_SOFTWARE, null);

        LinearLayout r = new LinearLayout(ctx);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setBackground(Ui.glass(ctx, 12, Ui.GLASS_STRONG));
        shell.addView(r, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // drag grip
        LinearLayout grip = new LinearLayout(ctx);
        grip.setGravity(Gravity.CENTER);
        grip.setMinimumHeight(Ui.dp(ctx, 26));
        View bar = new View(ctx);
        bar.setBackground(Ui.box(Ui.EDGE_HI, 0, 0, Ui.dp(ctx, 2)));
        grip.addView(bar, new LinearLayout.LayoutParams(Ui.dp(ctx, 30), Ui.dp(ctx, 3)));
        grip.setBackground(Ui.box(Color.TRANSPARENT, 0, 0, 0));
        r.addView(grip, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 26)));

        // header
        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 8), Ui.dp(ctx, 12), Ui.dp(ctx, 10));
        head.addView(Ui.text(ctx, "辅助面板", 13.5f, Ui.INK, true), weight(ctx));
        LinearLayout tools = new LinearLayout(ctx);
        foldBtn = textBtn(ctx, "折叠");
        TextView close = textBtn(ctx, "关闭");
        tools.addView(foldBtn);
        tools.addView(close, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) close.getLayoutParams()).leftMargin = Ui.dp(ctx, 12);
        head.addView(tools);
        r.addView(head);
        head.setBackground(Ui.box(Color.TRANSPARENT, 0, 0, 0));

        // body
        LinearLayout b = new LinearLayout(ctx);
        b.setOrientation(LinearLayout.VERTICAL);
        body = b;
        r.addView(b);

        LinearLayout quick = new LinearLayout(ctx);
        quick.setOrientation(LinearLayout.HORIZONTAL);
        quick.setBackground(Ui.box(Color.TRANSPARENT, Ui.EDGE, 1, 0));
        quick.addView(quickBtn(ctx, "拉起", "sh " + DIR + "/start.sh"), weight(ctx));
        quick.addView(quickBtn(ctx, "停止", "sh " + DIR + "/stop.sh"), weight(ctx));
        quick.addView(quickBtn(ctx, "重看", "touch " + DIR + "/trig_replay"), weight(ctx));
        quick.addView(quickBtn(ctx, "重置", "touch " + DIR + "/trig_reset"), weight(ctx));
        b.addView(quick, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 38)));

        scroll = new ScrollView(ctx);
        scroll.setBackgroundColor(0x00000000);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 196));
        chatBox = new LinearLayout(ctx);
        chatBox.setOrientation(LinearLayout.VERTICAL);
        chatBox.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 12), Ui.dp(ctx, 12), Ui.dp(ctx, 12));
        scroll.addView(chatBox, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        b.addView(scroll, slp);
        bubble(ctx, "hint", "输入问题后点发送。回答同时以灰字显示在屏幕上，录屏和截图不可见。");

        LinearLayout inputRow = new LinearLayout(ctx);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        inputRow.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 8), Ui.dp(ctx, 12), Ui.dp(ctx, 12));
        input = Ui.field(ctx, "输入问题问 AI");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        inputRow.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button send = Ui.btn(ctx, "发送", true);
        inputRow.addView(send, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(ctx, 38)));
        ((LinearLayout.LayoutParams) send.getLayoutParams()).leftMargin = Ui.dp(ctx, 8);
        b.addView(inputRow);

        // window params
        lp = new WindowManager.LayoutParams();
        lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        lp.format = PixelFormat.TRANSLUCENT;
        lp.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_SECURE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.width = panelW;
        lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
        lp.x = Math.max(0, (screenW - panelW) / 2);
        lp.y = Ui.dp(ctx, 420);

        View.OnTouchListener drag = new View.OnTouchListener() {
            float downX, downY;
            int sx, sy;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX(); downY = e.getRawY(); sx = lp.x; sy = lp.y;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = sx + (int) (e.getRawX() - downX);
                        lp.y = sy + (int) (e.getRawY() - downY);
                        try { wm.updateViewLayout(root, lp); } catch (Throwable ignored) {}
                        return true;
                }
                return true;
            }
        };
        grip.setOnTouchListener(drag);
        head.setOnTouchListener(drag);

        foldBtn.setOnClickListener(v -> {
            boolean vis = body.getVisibility() == View.VISIBLE;
            if (vis) {
                ValueAnimator va = ValueAnimator.ofInt(body.getHeight(), 0).setDuration(300);
                va.setInterpolator(new OvershootInterpolator(0.8f));
                va.addUpdateListener(a -> body.setLayoutParams(
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (Integer) a.getAnimatedValue())));
                va.start();
                UI.postDelayed(() -> body.setVisibility(View.GONE), 300);
            } else {
                body.setVisibility(View.VISIBLE);
                body.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0));
                ValueAnimator va = ValueAnimator.ofInt(0, Ui.dp(ctx, 310)).setDuration(420);
                va.setInterpolator(new OvershootInterpolator(1.2f));
                va.addUpdateListener(a -> body.setLayoutParams(
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (Integer) a.getAnimatedValue())));
                va.start();
                UI.postDelayed(() -> body.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)), 440);
            }
            foldBtn.setText(vis ? "展开" : "折叠");
        });
        close.setOnClickListener(v -> {
            try { wm.removeView(root); } catch (Throwable ignored) {}
            root = null;
        });

        input.setOnClickListener(v -> focusWindow(true));
        input.setOnFocusChangeListener((v, has) -> { if (has) focusWindow(true); });
        send.setOnClickListener(v -> {
            String q = input.getText().toString().trim();
            if (q.isEmpty()) return;
            if (busyAsk) { toast(ctx, "上一问还在处理中…"); return; }
            input.setText("");
            focusWindow(false);
            bubble(ctx, "me", q);
            final TextView thinking = bubble(ctx, "ai", "…思考中");
            sendAsk(ctx, q, thinking);
        });

        root = shell;
        try {
            wm.addView(root, lp);
        } catch (Throwable t) {
            root = null;
            toast(ctx, "悬浮面板添加失败：" + t);
        }
    }

    private static TextView bubble(Context c, String kind, String s) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, kind.equals("hint") ? 11 : 12);
        t.setTextColor(kind.equals("hint") ? Ui.INK_SUBTLE : (kind.equals("me") ? Ui.INK : Ui.INK_MUTED));
        t.setPadding(Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 10), Ui.dp(c, 8));
        if (kind.equals("hint")) {
            t.setBackground(Ui.box(Color.TRANSPARENT, 0, 0, 0));
        } else if (kind.equals("me")) {
            t.setBackground(Ui.box(0x2A8FB6D9, Ui.EDGE, 1, Ui.dp(c, 8)));
        } else {
            t.setBackground(Ui.box(0x99070A0F, Ui.EDGE, 1, Ui.dp(c, 8)));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.width = Ui.dp(c, 232);
        lp.gravity = kind.equals("me") ? Gravity.END : Gravity.START;
        if (chatBox.getChildCount() > 0) lp.topMargin = Ui.dp(c, 10);
        chatBox.addView(t, lp);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        return t;
    }

    private static Button quickBtn(Context c, String label, String cmd) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(Ui.dp(c, 38));
        b.setPadding(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
        b.setTextColor(Ui.INK_MUTED);
        b.setBackground(Ui.box(Color.TRANSPARENT, 0, 0, 0));
        b.setOnClickListener(v -> { Ui.spring(b); quickAction(label, cmd); });
        return b;
    }

    private static TextView textBtn(Context c, String s) {
        TextView t = Ui.text(c, s, 11.5f, Ui.INK_SUBTLE, false);
        t.setPadding(Ui.dp(c, 2), Ui.dp(c, 4), Ui.dp(c, 2), Ui.dp(c, 4));
        return t;
    }

    private static LinearLayout.LayoutParams weight(Context c) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private static void focusWindow(boolean on) {
        if (root == null || lp == null || wm == null) return;
        if (on) {
            lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
            try { wm.updateViewLayout(root, lp); } catch (Throwable ignored) {}
            input.requestFocus();
            InputMethodManager imm = (InputMethodManager) input.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
        } else {
            InputMethodManager imm = (InputMethodManager) input.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
            lp.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            try { wm.updateViewLayout(root, lp); } catch (Throwable ignored) {}
        }
    }

    private static void sendAsk(final Context ctx, final String q, final TextView thinking) {
        busyAsk = true;
        new Thread(() -> {
            String r = su("rm -f " + DIR + "/ask_reply.txt; cat > " + DIR + "/ask.txt; chmod 644 " + DIR + "/ask.txt; touch " + DIR + "/trig_ask", q);
            String reply = "";
            for (int i = 0; i < 240; i++) {
                try { Thread.sleep(500); } catch (Throwable ignored) {}
                String o = su("cat " + DIR + "/ask_reply.txt 2>/dev/null", null);
                if (o != null && !o.trim().isEmpty()) { reply = o.trim(); break; }
            }
            final String ans = reply.isEmpty() ? "（超时，未收到回复）" : reply;
            busyAsk = false;
            UI.post(() -> {
                if (thinking.getParent() != null) ((ViewGroup) thinking.getParent()).removeView(thinking);
                bubble(ctx, "ai", ans);
            });
        }, "panel-ask").start();
    }

    private static void quickAction(String name, String cmd) {
        final Context ctx = root != null ? root.getContext() : null;
        new Thread(() -> {
            String out = su(cmd, null);
            String msg = name + "：" + (out == null || out.trim().isEmpty() ? "已执行" : out.trim().split("\n")[0]);
            UI.post(() -> { if (ctx != null) toast(ctx, msg); });
        }).start();
    }

    private static void toast(Context ctx, String m) {
        try { Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {}
    }

    private static synchronized String resolveSu() {
        if (suBin != null) return suBin;
        for (String c : SU_CANDIDATES) {
            String r = execSu(c, "id", null);
            if (r.contains("uid=0")) { suBin = c; return c; }
        }
        return null;
    }

    private static String su(String cmd, String stdin) {
        String bin = resolveSu();
        if (bin == null) return "";
        return execSu(bin, cmd, stdin);
    }

    private static String execSu(String bin, String cmd, String stdin) {
        Process p = null;
        try {
            p = new ProcessBuilder(bin, "-c", cmd).redirectErrorStream(true).start();
            if (stdin != null) {
                try (OutputStream os = p.getOutputStream()) {
                    os.write(stdin.getBytes("UTF-8"));
                    os.flush();
                }
            } else {
                try { p.getOutputStream().close(); } catch (Throwable ignored) {}
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (InputStream in = p.getInputStream()) {
                byte[] b = new byte[4096];
                int n;
                while ((n = in.read(b)) > 0) bos.write(b, 0, n);
            }
            if (!p.waitFor(120, TimeUnit.SECONDS)) { p.destroy(); return ""; }
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
            return "";
        }
    }
}
