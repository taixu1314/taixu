package com.taixu.core;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.util.Base64;
import android.view.Window;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
    private static final String DIR = "/data/local/tmp/taixu";
    private static final String LEGACY_DIR = "/data/local/tmp/sfghost";
    private static final String DAEMON = "com.taixu.core.daemon.Main";
    private static final String LEGACY_DAEMON = "com.taixu.sfghost.Main";
    private static final String[] SU_CANDIDATES = {
            "/system/bin/su", "/system/xbin/su",
            "/data/adb/ksu/bin/su", "/data/adb/ap/bin/su", "/data/adb/magisk/su", "su"
    };
    private static final String[][] MANAGERS = {
            {"me.weishu.kernelsu", "KernelSU"},
            {"me.weishu.kernelsu.debug", "KernelSU"},
            {"me.bmax.apatch", "APatch"},
            {"com.topjohnwu.magisk", "Magisk"},
            {"com.topjohnwu.magisk.alpha", "Magisk Alpha"}
    };
    private static final String[] MODELS = {"deepseek-flash", "deepseek-chat", "deepseek-reasoner"};
    private static final String[] ASSETS = {"daemon.dex", "evgrab", "start.sh", "stop.sh"};

    private final Handler ui = new Handler(Looper.getMainLooper());
    private String suBin = null;
    private String suDenied = null;
    private boolean rootHelpShown = false;
    private View statusDot;
    private TextView statusLabel, statusPid, layerLine, logView, roAlpha, roSize, roPos;
    private ScopeView scope;
    private EditText apiKeyEdit, apiBaseEdit, targetEdit;
    private AutoCompleteTextView modelEdit;
    private SeekBar alphaBar, sizeBar, posBar;
    private Switch searchSwitch, grabSwitch;
    private Button btnStart, btnStop, btnRefresh, btnSave, btnReplay, btnReset, btnPanel, btnAdb, btnTcp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new ColorDrawable(Ui.CANVAS));
        setContentView(buildUi());
        if (getIntent() != null && getIntent().getBooleanExtra("panel", false)) {
            showPanel();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadAll();
    }

    private View buildUi() {
        int p = Ui.dp(this, 18);
        ScrollView sv = new ScrollView(this);
        sv.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF162133, Ui.SPACE1, Ui.CANVAS}));
        FrameLayout outer = new FrameLayout(this);
        outer.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 20));
        View shadow = new View(this);
        shadow.setBackground(new Ui.SoftShadow(this, 18));
        shadow.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        outer.addView(shadow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout root = Ui.glassRoot(this, 18, Ui.GLASS);
        root.setPadding(p, p, p, Ui.dp(this, 24));
        outer.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.addView(outer, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- header ----
        LinearLayout titleRow = row();
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(Ui.text(this, "太虚", 22, Ui.INK, true), weight());
        titleRow.addView(monoSmall("v1.3", Ui.INK_SUBTLE));
        Button btnGuide = Ui.quietBtn(this, "使用教程 ›");
        btnGuide.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnGuide.setPadding(Ui.dp(this, 10), 0, 0, 0);
        btnGuide.setOnClickListener(v -> {
            Ui.spring(btnGuide);
            startActivity(new Intent(this, GuideActivity.class));
        });
        titleRow.addView(btnGuide);
        root.addView(titleRow);
        root.addView(Ui.text(this, "SurfaceFlinger 寄生显示层控制台", 11.5f, Ui.INK_SUBTLE, false));

        LinearLayout pillRow = row();
        pillRow.setGravity(Gravity.CENTER_VERTICAL);
        pillRow.setPadding(0, Ui.dp(this, 16), 0, 0);
        statusDot = new View(this);
        statusDot.setBackground(Ui.dot(Ui.SIGNAL, Ui.dp(this, 7)));
        pillRow.addView(statusDot, new LinearLayout.LayoutParams(Ui.dp(this, 7), Ui.dp(this, 7)));
        statusLabel = Ui.text(this, "读取中", 13, Ui.INK, true);
        statusLabel.setPadding(Ui.dp(this, 8), 0, 0, 0);
        pillRow.addView(statusLabel, weight());
        statusPid = monoSmall("", Ui.INK_SUBTLE);
        pillRow.addView(statusPid);
        root.addView(pillRow);

        layerLine = monoSmall("无活动层", Ui.INK_SUBTLE);
        layerLine.setPadding(Ui.dp(this, 15), Ui.dp(this, 4), 0, 0);
        root.addView(layerLine);

        // ---- spatial scope ----
        LinearLayout scopeHead = row();
        scopeHead.setGravity(Gravity.CENTER_VERTICAL);
        scopeHead.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 8));
        scopeHead.addView(Ui.text(this, "层预览", 11, Ui.INK_MUTED, true), weight());
        scopeHead.addView(Ui.text(this, "仅本地显示，不进入截屏", 11, Ui.INK_SUBTLE, false));
        root.addView(scopeHead);

        scope = new ScopeView(this);
        root.addView(scope, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 178)));

        LinearLayout readout = row();
        readout.setPadding(0, Ui.dp(this, 8), 0, 0);
        roAlpha = monoSmall("alpha 0.90", Ui.INK_SUBTLE);
        roSize = monoSmall("size 52px", Ui.INK_SUBTLE);
        roPos = monoSmall("y 34%", Ui.INK_SUBTLE);
        readout.addView(roAlpha, weight());
        readout.addView(roSize, weight());
        readout.addView(roPos, weight());
        root.addView(readout);

        // ---- actions ----
        LinearLayout actions = row();
        actions.setPadding(0, Ui.dp(this, 16), 0, 0);
        btnStart = Ui.btn(this, "一键拉起", true);
        btnStop = Ui.btn(this, "停止服务", false);
        btnRefresh = Ui.btn(this, "刷新", false);
        actions.addView(btnStart, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.35f));
        actions.addView(btnStop, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        actions.addView(btnRefresh, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.78f));
        root.addView(actions);

        LinearLayout diag = row();
        diag.setPadding(0, Ui.dp(this, 8), 0, 0);
        btnAdb = Ui.btn(this, "USB 诊断与修复", false);
        btnTcp = Ui.btn(this, "开启无线 ADB", false);
        diag.addView(btnAdb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        diag.addView(btnTcp, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(diag);

        // ---- display ----
        root.addView(section("显示"));
        alphaBar = slider(root, "文字透明度", 90);
        sizeBar = slider(root, "文字字号", 52);
        posBar = slider(root, "垂直位置", 34);

        searchSwitch = Ui.toggle(this, "联网搜索", true);
        root.addView(searchSwitch);
        root.addView(hairline(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
        grabSwitch = Ui.toggle(this, "独占音量键", true);
        root.addView(grabSwitch);

        // ---- endpoints ----
        root.addView(section("接口与目标"));
        root.addView(fieldHead("API 地址"));
        apiBaseEdit = Ui.field(this, "https://api.deepseek.com");
        apiBaseEdit.setTypeface(android.graphics.Typeface.MONOSPACE);
        root.addView(apiBaseEdit);

        root.addView(fieldHead("API Key"));
        apiKeyEdit = Ui.field(this, "sk-...");
        apiKeyEdit.setTypeface(android.graphics.Typeface.MONOSPACE);
        apiKeyEdit.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(apiKeyEdit);

        root.addView(fieldHead("回答模型（可自定义，下拉选默认模型）"));
        modelEdit = new AutoCompleteTextView(this);
        modelEdit.setHint("输入任意模型名");
        modelEdit.setHintTextColor(Ui.INK_SUBTLE);
        modelEdit.setTextColor(Ui.INK);
        modelEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        modelEdit.setSingleLine(true);
        modelEdit.setMinHeight(Ui.dp(this, 40));
        modelEdit.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        modelEdit.setBackground(Ui.box(0x66070A0F, Ui.EDGE, 1, Ui.dp(this, 8)));
        modelEdit.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, MODELS));
        modelEdit.setThreshold(1);
        modelEdit.setText(MODELS[0], false);
        modelEdit.setOnClickListener(v -> modelEdit.showDropDown());
        modelEdit.setOnFocusChangeListener((v, has) -> { if (has) modelEdit.showDropDown(); });
        root.addView(modelEdit);

        root.addView(fieldHead("目标应用包名"));
        targetEdit = Ui.field(this, "com.chaoxing.mobile");
        targetEdit.setTypeface(android.graphics.Typeface.MONOSPACE);
        root.addView(targetEdit);

        btnSave = Ui.btn(this, "保存并应用", true);
        root.addView(btnSave, fullWidth(Ui.dp(this, 16), 0));

        // ---- operations ----
        root.addView(section("操作"));
        LinearLayout row2 = row();
        btnReplay = Ui.quietBtn(this, "重看上一题");
        btnReset = Ui.quietBtn(this, "重置显示记录");
        row2.addView(btnReplay, weight());
        row2.addView(btnReset, weight());
        root.addView(row2);

        btnPanel = Ui.btn(this, "显示悬浮面板", false);
        root.addView(btnPanel, fullWidth(Ui.dp(this, 8), 0));

        // ---- log ----
        root.addView(section("服务日志"));
        logView = new TextView(this);
        logView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        logView.setTypeface(android.graphics.Typeface.MONOSPACE);
        logView.setTextColor(Ui.INK_SUBTLE);
        logView.setTextIsSelectable(true);
        logView.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        logView.setBackground(Ui.box(0x77070A0F, Ui.EDGE, 1, Ui.dp(this, 8)));
        root.addView(logView);

        btnStart.setOnClickListener(v -> { Ui.spring(btnStart); rootHelpShown = false; runSu("一键拉起", true); });
        btnStop.setOnClickListener(v -> { Ui.spring(btnStop); rootHelpShown = false; runSu("停止服务", "sh " + DIR + "/stop.sh", true); });
        btnRefresh.setOnClickListener(v -> { Ui.spring(btnRefresh); rootHelpShown = false; reloadAll(); });
        btnSave.setOnClickListener(v -> { Ui.spring(btnSave); rootHelpShown = false; saveAndApply(); });
        btnReplay.setOnClickListener(v -> runSu("重看上一题", "touch " + DIR + "/trig_replay", false));
        btnReset.setOnClickListener(v -> runSu("重置显示记录", "touch " + DIR + "/trig_reset", false));
        btnPanel.setOnClickListener(v -> showPanel());
        btnAdb.setOnClickListener(v -> { Ui.spring(btnAdb); showUsbDiag(); });
        btnTcp.setOnClickListener(v -> { Ui.spring(btnTcp); showTcpAdb(); });
        return sv;
    }

    private void syncScope() {
        int a = clamp(alphaBar.getProgress(), 20, 100);
        int s = clamp(sizeBar.getProgress(), 30, 90);
        int q = clamp(posBar.getProgress(), 5, 85);
        scope.configure(a / 100f, s, q / 100f);
        roAlpha.setText("alpha " + String.format(java.util.Locale.ROOT, "%.2f", a / 100f));
        roSize.setText("size " + s + "px");
        roPos.setText("y " + q + "%");
    }

    private int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private SeekBar slider(LinearLayout root, String title, int initial) {
        final int lo = title.equals("文字透明度") ? 20 : (title.equals("文字字号") ? 30 : 5);
        final int hi = title.equals("文字透明度") ? 100 : (title.equals("文字字号") ? 90 : 85);
        LinearLayout head = row();
        head.setPadding(0, Ui.dp(this, 12), 0, 0);
        head.addView(Ui.text(this, title, 13, Ui.INK_MUTED, false), weight());
        final TextView out = Ui.text(this, format(title, initial), 12, Ui.INK, false);
        out.setTypeface(android.graphics.Typeface.MONOSPACE);
        head.addView(out);
        root.addView(head);
        SeekBar bar = Ui.slider(this, initial);
        bar.setOnSeekBarChangeListener(new SliderListener(this, lo, hi, out, title));
        root.addView(bar);
        return bar;
    }

    private static final class SliderListener implements SeekBar.OnSeekBarChangeListener {
        final MainActivity host;
        final int lo, hi;
        final TextView out;
        final String title;
        SliderListener(MainActivity host, int lo, int hi, TextView out, String title) {
            this.host = host; this.lo = lo; this.hi = hi; this.out = out; this.title = title;
        }
        public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
            int v = host.clamp(p, lo, hi);
            if (fromUser && p != v) s.setProgress(v);
            out.setText(host.format(title, v));
            host.syncScope();
        }
        public void onStartTrackingTouch(SeekBar s) {}
        public void onStopTrackingTouch(SeekBar s) {}
    }

    private String format(String title, int v) {
        return title.equals("文字字号") ? v + "px" : v + "%";
    }

    private LinearLayout fieldHead(String t) {
        LinearLayout r = row();
        r.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 6));
        r.addView(Ui.text(this, t, 13, Ui.INK_MUTED, false));
        return r;
    }

    private TextView monoSmall(String s, int color) {
        TextView v = Ui.text(this, s, 11, color, false);
        v.setTypeface(android.graphics.Typeface.MONOSPACE);
        return v;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    private View hairline() {
        View v = new View(this);
        v.setBackgroundColor(Ui.EDGE);
        v.setMinimumHeight(Ui.dp(this, 1));
        return v;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private LinearLayout.LayoutParams fullWidth(int top, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = top;
        lp.bottomMargin = bottom;
        return lp;
    }

    private LinearLayout section(String t) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(hairline(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
        TextView v = Ui.text(this, t, 12, Ui.INK_MUTED, true);
        v.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 10));
        wrap.addView(v);
        return wrap;
    }

    private static final String USB_DIAG =
            "echo '== identity =='; id;"
            + " echo '== switches =='; echo -n 'adb_enabled='; settings get global adb_enabled;"
            + " echo -n 'dev_settings='; settings get global development_settings_enabled;"
            + " echo '== usb props =='; for k in persist.sys.usb.config sys.usb.config sys.usb.state ro.serialno ro.debuggable; do echo -n \"$k=\"; getprop $k; done;"
            + " echo '== adbd =='; ps -A 2>/dev/null | grep '[a]dbd';"
            + " echo '== functionfs =='; ls -la /dev/usb-ffs/adb 2>&1;"
            + " echo '== net =='; echo -n 'tcp_port='; getprop service.adb.tcp.port; ip -4 addr 2>/dev/null | grep 'inet ';"
            + " echo '== kernel =='; dmesg 2>/dev/null | grep -i -E 'adbd|ffs|android_usb|dwc|configfs' | tail -n 20";

    private static final String USB_FIX =
            "echo '== applying ==';"
            + " A=$(getprop persist.sys.usb.config); [ -z \"$A\" ] && A=mtp,adb;"
            + " case \"$A\" in *adb*) ;; *) A=\"$A,adb\";; esac;"
            + " echo \"target=$A\";"
            + " [ \"$(settings get global adb_enabled)\" = \"1\" ] || settings put global adb_enabled 1;"
            + " setprop sys.usb.config none; sleep 1; setprop sys.usb.config \"$A\"; sleep 1;"
            + " if ps -A 2>/dev/null | grep -q '[a]dbd'; then stop adbd; fi;"
            + " start adbd; sleep 2;"
            + " echo '== done ==';" + USB_DIAG;

    private void showUsbDiag() {
        ScrollView sv = new ScrollView(this);
        TextView out = new TextView(this);
        out.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        out.setTypeface(android.graphics.Typeface.MONOSPACE);
        out.setTextColor(Ui.INK);
        out.setTextIsSelectable(true);
        out.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        out.setText("正在读取设备端 USB 状态…");
        sv.addView(out);
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("USB 调试诊断")
                .setView(sv)
                .setNegativeButton("关闭", null)
                .setNeutralButton("复制", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("usb-diag", out.getText().toString()));
                    toast("已复制诊断结果");
                })
                .setPositiveButton("执行修复", null)
                .create();
        dlg.setOnShowListener(d -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            out.setText("正在重绑定 USB ADB 并重启 adbd…\n（USB 会短暂重枚举，请勿拔线）");
            new Thread(() -> {
                Res r = su(USB_FIX, (String) null);
                String s = r.out == null ? "" : r.out.trim();
                final String txt = s.isEmpty() ? ("无输出 rc=" + r.code) : s;
                ui.post(() -> out.setText(txt));
            }).start();
        }));
        dlg.show();
        new Thread(() -> {
            Res r = su(USB_DIAG, (String) null);
            String s = r.out == null ? "" : r.out.trim();
            final String txt = s.isEmpty()
                    ? ("su 无输出 rc=" + r.code + "\n" + (r.code == -2 ? rootHint() : "请确认已授予 taixu root 权限")) : s;
            ui.post(() -> out.setText(txt));
        }).start();
    }

    private static final String TCP_ADB =
            "setprop service.adb.tcp.port 5555;"
            + " stop adbd; start adbd; sleep 2;"
            + " echo '== tcp adb =='; echo -n 'tcp_port='; getprop service.adb.tcp.port;"
            + " echo '== adbd =='; ps -A 2>/dev/null | grep '[a]dbd';"
            + " echo '== ip =='; ip -4 addr 2>/dev/null | grep 'inet '";

    private void showTcpAdb() {
        ScrollView sv = new ScrollView(this);
        TextView out = new TextView(this);
        out.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        out.setTypeface(android.graphics.Typeface.MONOSPACE);
        out.setTextColor(Ui.INK);
        out.setTextIsSelectable(true);
        out.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        out.setText("正在开启 adbd TCP 5555…");
        sv.addView(out);
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("无线 ADB（绕过 USB）")
                .setView(sv)
                .setNegativeButton("关闭", null)
                .setNeutralButton("复制", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("tcp-adb", out.getText().toString()));
                    toast("已复制");
                })
                .setPositiveButton("重试", null)
                .create();
        dlg.setOnShowListener(d -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            out.setText("正在重启 adbd…");
            new Thread(() -> {
                Res r = su(TCP_ADB, (String) null);
                String s = r.out == null ? "" : r.out.trim();
                final String txt = s.isEmpty() ? ("无输出 rc=" + r.code) : s;
                ui.post(() -> out.setText(txt));
            }).start();
        }));
        dlg.show();
        new Thread(() -> {
            Res r = su(TCP_ADB, (String) null);
            String s = r.out == null ? "" : r.out.trim();
            final String txt = s.isEmpty() ? ("su 无输出 rc=" + r.code) : s;
            ui.post(() -> out.setText(txt));
        }).start();
    }

    private void showPanel() {
        if (!Settings.canDrawOverlays(this)) {
            toast("请先授予本应用的悬浮窗权限");
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            } catch (Throwable ignored) {}
            return;
        }
        Panel.show(this);
        new Handler(Looper.getMainLooper()).postDelayed(() -> moveTaskToBack(true), 350);
    }

    private void toast(String m) {
        Toast.makeText(this, m, Toast.LENGTH_SHORT).show();
    }

    private void showError(String title, String msg) {
        final String text = (msg != null && msg.contains("Text file busy"))
                ? "文件正被运行中的服务占用。先点「停止服务」，再点「保存」或「一键拉起」即可。\n\n" + msg
                : msg;
        ScrollView sv = new ScrollView(this);
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setTextColor(Ui.INK);
        tv.setTextIsSelectable(true);
        tv.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        tv.setText(text);
        sv.addView(tv);
        new AlertDialog.Builder(this).setTitle(title).setView(sv)
                .setPositiveButton("关闭", null)
                .setNeutralButton("复制", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("taixu-err", text));
                    toast("已复制");
                }).show();
    }

    private static class Res {
        int code;
        String out;
        Res(int c, String o) { code = c; out = o; }
    }

    /** Resolve a working su binary across KernelSU / APatch / Magisk / custom paths. */
    private synchronized String resolveSu() {
        if (suBin != null) return suBin;
        if (suDenied != null) return null;
        for (String c : SU_CANDIDATES) {
            Res r = execSu(c, "id", null, 12000);
            String o = r.out == null ? "" : r.out.trim();
            if (r.code == 0 && o.contains("uid=0")) {
                suBin = c;
                return c;
            }
            String t = (r.code == -2 ? o : "").toLowerCase(java.util.Locale.ROOT);
            boolean missing = t.contains("no such file or directory") || t.contains("enoent")
                    || t.contains("not found") || t.contains("permission denied");
            if (!missing) {
                suDenied = rootHint();
                break;
            }
        }
        return null;
    }

    private String managerPkg() {
        for (String[] m : MANAGERS) {
            try {
                getPackageManager().getApplicationInfo(m[0], 0);
                return m[0];
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private String rootHint() {
        String pkg = managerPkg();
        String name = "Root 管理器";
        if (pkg != null) {
            for (String[] m : MANAGERS) if (m[0].equals(pkg)) name = m[1];
        }
        if (pkg == null) {
            return "未找到可用的 su：请确认设备已安装 KernelSU、APatch 或 Magisk 并正常 Root。";
        }
        if ("KernelSU".equals(name)) {
            return "KernelSU 尚未给 taixu 授权（内核对未授权应用隐藏 su，所以不会弹窗）。"
                    + "请打开 KernelSU → 超级用户 → 手动添加并开启 taixu 的 root 开关，再回本应用点「一键拉起」。";
        }
        if ("APatch".equals(name)) {
            return "APatch 尚未给 taixu 授权：请打开 APatch → 超级用户 → 开启 taixu 的 root 开关，再回本应用重试。";
        }
        return "Magisk 尚未给 taixu 授权：请打开 Magisk → 超级用户 → 允许 taixu 的 root 请求；"
                + "若已允许，检查是否开启隐藏 su 或被模块拦截。";
    }

    private void showRootHelp() {
        final String hint = suDenied != null ? suDenied : rootHint();
        final String pkg = managerPkg();
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("需要 Root 授权")
                .setMessage(hint)
                .setNegativeButton("知道了", null)
                .setNeutralButton("复制提示", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("taixu-root", hint));
                    toast("已复制");
                });
        if (pkg != null) {
            b.setPositiveButton("打开 " + (hint.contains("KernelSU") ? "KernelSU"
                    : hint.contains("APatch") ? "APatch" : "Magisk"), (d, w) -> {
                try {
                    Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
                    if (i != null) startActivity(i);
                    else toast("无法启动管理器，请手动打开");
                } catch (Throwable t) { toast("无法启动管理器，请手动打开"); }
            });
        }
        b.show();
    }

    private Res su(String cmd, byte[] stdin) {
        String bin = resolveSu();
        if (bin == null) {
            String hint = suDenied != null ? suDenied : rootHint();
            if (!rootHelpShown) {
                rootHelpShown = true;
                ui.post(this::showRootHelp);
            }
            return new Res(-2, hint);
        }
        return execSu(bin, cmd, stdin, 90000);
    }

    private Res execSu(String bin, String cmd, byte[] stdin, long timeoutMs) {
        Process p = null;
        try {
            p = new ProcessBuilder(bin, "-c", cmd).redirectErrorStream(true).start();
            final ByteArrayOutputStream bos = new ByteArrayOutputStream();
            final Process fp = p;
            Thread reader = new Thread(() -> {
                try (InputStream in = fp.getInputStream()) {
                    byte[] b = new byte[4096];
                    int n;
                    while ((n = in.read(b)) > 0) bos.write(b, 0, n);
                } catch (Throwable ignored) {}
            });
            reader.setDaemon(true);
            reader.start();
            if (stdin != null) {
                try (OutputStream os = p.getOutputStream()) {
                    os.write(stdin);
                    os.flush();
                }
            } else {
                try { p.getOutputStream().close(); } catch (Throwable ignored) {}
            }
            boolean done = p.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
            reader.join(1000);
            if (!done) { p.destroy(); return new Res(-1, "timeout"); }
            return new Res(p.exitValue(), new String(bos.toByteArray(), "UTF-8"));
        } catch (Throwable t) {
            if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
            return new Res(-2, t.toString());
        }
    }

    private Res su(String cmd, String stdin) {
        return su(cmd, stdin == null ? null : stdin.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private byte[] readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) bos.write(b, 0, n);
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    /** Write payload without relying on su stdin forwarding (base64 in argv, fallback to cat). */
    private static String sha256(byte[] data) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Throwable t) { return ""; }
    }

    /** Writes via a temp file + atomic rename, so exec'ing binaries never hit ETXTBSY. */
    private Res writeFile(String path, byte[] data, String mode) {
        String tmp = path + ".tmp";
        String b64 = Base64.encodeToString(data, Base64.NO_WRAP);
        String cmd = "echo '" + b64 + "' | base64 -d > " + tmp
                + " && chmod " + mode + " " + tmp
                + " && mv -f " + tmp + " " + path;
        Res r = su(cmd, (String) null);
        String out = r.out == null ? "" : r.out.trim();
        if (r.code == 0) return r;
        su("rm -f " + tmp, (String) null);
        Res fb = su("cat > " + tmp, data);
        if (fb.code != 0) return new Res(fb.code, (out + " " + (fb.out == null ? "" : fb.out.trim())).trim());
        Res mv = su("chmod " + mode + " " + tmp + " && mv -f " + tmp + " " + path, (String) null);
        if (mv.code != 0) return new Res(mv.code, (out + " " + (mv.out == null ? "" : mv.out.trim())).trim());
        return fb;
    }

    /** Releases bundled root payload into /data/local/tmp/taixu (0700 root). */
    private String deploy() {
        Res mk = su("mkdir -p " + DIR + " && chown 0:0 " + DIR + " && chmod 700 " + DIR, (String) null);
        if (mk.code != 0) {
            Res diag = su("id; getenforce; ls -ld /data/local/tmp " + DIR + " 2>&1", (String) null);
            return "创建目录失败：" + mk.out.trim() + " | " + (diag.out == null ? "" : diag.out.trim());
        }
        for (String a : ASSETS) {
            byte[] data = readAsset(a);
            if (data == null) return "缺少内置资源：" + a;
            String mode = a.equals("evgrab") ? "700" : (a.endsWith(".sh") ? "755" : "644");
            String dst = DIR + "/" + a;
            // Identical digest means already deployed; skip rewriting an exec'ing binary.
            String digest = sha256(data);
            Res same = su("[ -f " + dst + " ] && [ -n \"" + digest + "\" ] && [ \"" + digest + "\" = \"$(sha256sum " + dst + " 2>/dev/null | cut -d' ' -f1)\" ] && echo 1 || echo 0", (String) null);
            if (same.out != null && "1".equals(same.out.trim())) continue;
            Res w = writeFile(dst, data, mode);
            if (w.code != 0) {
                Res diag = su("id; getenforce; ls -ld " + DIR + " 2>&1; df -h /data/local/tmp 2>&1", (String) null);
                return "释放 " + a + " 失败：" + w.out.trim() + " | " + (diag.out == null ? "" : diag.out.trim());
            }
        }
        su("chown -R 0:0 " + DIR + "; chmod 700 " + DIR + "; chmod 700 " + DIR + "/evgrab; chmod 755 " + DIR + "/start.sh " + DIR + "/stop.sh", (String) null);
        Res existing = su("[ -f " + DIR + "/config.properties ] && echo 1 || echo 0", (String) null);
        if (!"1".equals(existing.out == null ? "" : existing.out.trim())) {
            byte[] cfg = readAsset("config.properties");
            if (cfg != null) writeFile(DIR + "/config.properties", cfg, "600");
            su("if [ -f " + LEGACY_DIR + "/config.properties ]; then cp " + LEGACY_DIR + "/config.properties " + DIR + "/config.properties; fi", (String) null);
        }
        Res hasSet = su("[ -f " + DIR + "/settings.properties ] && echo 1 || echo 0", (String) null);
        if (!"1".equals(hasSet.out == null ? "" : hasSet.out.trim())) {
            byte[] set = readAsset("settings.properties");
            if (set != null) writeFile(DIR + "/settings.properties", set, "644");
        }
        return null;
    }

    private void runSu(String name, boolean deployFirst) {
        runSu(name, deployFirst ? null : "", deployFirst);
    }

    private void runSu(String name, String cmd, boolean refresh) {
        toast(name + " …（首次使用请允许 root 授权）");
        new Thread(() -> {
            String runCmd = cmd;
            if (runCmd == null) {
                String err = deploy();
                if (err != null) { ui.post(() -> showError("部署失败", err)); return; }
                runCmd = "sh " + DIR + "/start.sh";
            }
            Res r = su(runCmd, (String) null);
            String out = r.out == null ? "" : r.out.trim();
            String msg = name + "：" + (out.isEmpty() ? ("rc=" + r.code) : out.split("\n")[0]);
            ui.post(() -> toast(msg));
            if (refresh) reloadAll();
        }).start();
    }

    /** Exact daemon liveness check: pidfile + /proc cmdline, immune to pgrep -f self-match. */
    private static String pidCheck(String dir, String cls) {
        return "P=$(cat " + dir + "/daemon.pid 2>/dev/null); "
                + "if [ -n \"$P\" ] && [ -d \"/proc/$P\" ] && tr '\\0' ' ' < /proc/$P/cmdline 2>/dev/null | grep -q '" + cls + "'; "
                + "then echo \"$P\"; fi";
    }

    private void reloadAll() {
        new Thread(() -> {
            String script = "D=" + DIR
                    + "; echo '#CONF'; cat $D/config.properties 2>/dev/null"
                    + "; echo '#SET'; cat $D/settings.properties 2>/dev/null"
                    + "; echo '#PROC'; " + pidCheck(DIR, DAEMON)
                    + "; echo '#OLD'; " + pidCheck(LEGACY_DIR, LEGACY_DAEMON)
                    + "; echo '#LAYER'; dumpsys SurfaceFlinger --list 2>/dev/null | grep -i VolumeDialog | head -1"
                    + "; echo '#LOG'; tail -n 16 $D/daemon.log 2>/dev/null";
            Res r = su(script, (String) null);
            String out = r.out == null ? "" : r.out;
            StringBuilder c = new StringBuilder(), s = new StringBuilder(), p = new StringBuilder(),
                    o = new StringBuilder(), ly = new StringBuilder(), l = new StringBuilder();
            int sec = 0;
            for (String ln : out.split("\n")) {
                String t = ln.trim();
                if (t.equals("#CONF")) { sec = 1; continue; }
                if (t.equals("#SET")) { sec = 2; continue; }
                if (t.equals("#PROC")) { sec = 3; continue; }
                if (t.equals("#OLD")) { sec = 4; continue; }
                if (t.equals("#LAYER")) { sec = 5; continue; }
                if (t.equals("#LOG")) { sec = 6; continue; }
                if (sec == 1) c.append(ln).append('\n');
                else if (sec == 2) s.append(ln).append('\n');
                else if (sec == 3) p.append(ln).append('\n');
                else if (sec == 4) o.append(ln).append('\n');
                else if (sec == 5) ly.append(ln).append('\n');
                else if (sec == 6) l.append(ln).append('\n');
            }
            final String fConf = c.toString(), fSet = s.toString(), fProc = p.toString().trim(),
                    fOld = o.toString().trim(), fLayer = ly.toString().trim(),
                    fLog = l.toString(), raw = out.trim();
            ui.post(() -> applyLoaded(fConf, fSet, fProc, fOld, fLayer, fLog, raw));
        }).start();
    }

    private void applyLoaded(String conf, String set, String proc, String old, String layer, String log, String raw) {
        String key = prop(conf, "api_key");
        if (key != null) apiKeyEdit.setText(key);
        String base = prop(conf, "api_base");
        if (base != null) apiBaseEdit.setText(base);
        String model = prop(set, "model");
        if (model == null) model = prop(conf, "model");
        if (model != null && !model.isEmpty()) modelEdit.setText(model, false);
        String target = prop(set, "target");
        if (target != null) targetEdit.setText(target);
        try {
            String a = prop(set, "alpha");
            if (a != null) alphaBar.setProgress(Math.max(20, Math.min(100, Math.round(Float.parseFloat(a) * 100))));
            String sz = prop(set, "size");
            if (sz != null) sizeBar.setProgress(Math.max(30, Math.min(90, Integer.parseInt(sz))));
            String ps = prop(set, "pos");
            if (ps != null) posBar.setProgress(Math.max(5, Math.min(85, Math.round(Float.parseFloat(ps) * 100))));
        } catch (Throwable ignored) {}
        syncScope();
        String sc = prop(set, "search");
        if (sc != null) searchSwitch.setChecked(!"false".equalsIgnoreCase(sc));
        String gr = prop(set, "grab");
        if (gr != null) grabSwitch.setChecked(!"false".equalsIgnoreCase(gr));

        if (!old.isEmpty()) {
            setStatus(Ui.WARN, "旧服务运行中，请先停止", "", "无活动层");
        } else if (proc.isEmpty()) {
            setStatus(Ui.INK_SUBTLE, "未运行", "", "无活动层");
        } else {
            String pid = proc.split("\n")[0].split(" ")[0];
            String ln = layer.isEmpty() ? "SF 层待创建" : layer.replace("Layer [", "").replace("]", "");
            setStatus(Ui.SIGNAL, "运行中", "pid " + pid, ln);
        }
        if (log != null && !log.trim().isEmpty()) logView.setText(log.trim());
        else if (proc.isEmpty() && (conf == null || conf.trim().isEmpty())) logView.setText(raw);
    }

    private void setStatus(int dotColor, String label, String pid, String layer) {
        statusDot.setBackground(Ui.dot(dotColor, Ui.dp(this, 7)));
        statusLabel.setText(label);
        statusPid.setText(pid);
        layerLine.setText(layer);
    }

    private static String prop(String block, String key) {
        if (block == null) return null;
        for (String ln : block.split("\n")) {
            int i = ln.indexOf('=');
            if (i > 0 && ln.substring(0, i).trim().equals(key)) return ln.substring(i + 1).trim();
        }
        return null;
    }

    private void saveAndApply() {
        final String key = apiKeyEdit.getText().toString().trim();
        final String base = apiBaseEdit.getText().toString().trim();
        final String target = targetEdit.getText().toString().trim();
        String m = modelEdit.getText().toString().trim();
        final String model = m.isEmpty() ? MODELS[0] : m;
        final int alpha = clamp(alphaBar.getProgress(), 20, 100);
        final int size = clamp(sizeBar.getProgress(), 30, 90);
        final int pos = clamp(posBar.getProgress(), 5, 85);
        final boolean search = searchSwitch.isChecked();
        final boolean grab = grabSwitch.isChecked();
        final String conf = "api_key=" + key + "\napi_base=" + base + "\nmodel=" + model + "\n";
        final String set = "alpha=" + (alpha / 100f) + "\nsize=" + size + "\npos=" + (pos / 100f)
                + "\nsearch=" + search + "\ngrab=" + grab + "\nmodel=" + model
                + "\ntarget=" + (target.isEmpty() ? "com.chaoxing.mobile" : target) + "\n";
        toast("保存中…");
        new Thread(() -> {
            String err = deploy();
            if (err != null) { ui.post(() -> showError("部署失败", err)); return; }
            Res r1 = writeFile(DIR + "/config.properties", conf.getBytes(java.nio.charset.StandardCharsets.UTF_8), "600");
            Res r2 = writeFile(DIR + "/settings.properties", set.getBytes(java.nio.charset.StandardCharsets.UTF_8), "644");
            if (r1.code != 0 || r2.code != 0) {
                String e = ((r1.out == null ? "" : r1.out) + " " + (r2.out == null ? "" : r2.out)).trim();
                final String fm = e.isEmpty() ? "su 未授权或失败" : e;
                ui.post(() -> toast("保存失败：" + fm));
                return;
            }
            Res chk = su(pidCheck(DIR, DAEMON), (String) null);
            boolean running = chk.out != null && !chk.out.trim().isEmpty();
            String msg;
            if (running) {
                su("sh " + DIR + "/stop.sh", (String) null);
                Res st = su("sh " + DIR + "/start.sh", (String) null);
                msg = "已保存并重启服务 " + (st.out == null ? "" : st.out.trim());
            } else {
                msg = "已保存（服务未运行，点「一键拉起」启动）";
            }
            ui.post(() -> toast(msg));
            reloadAll();
        }).start();
    }
}
