package com.taixu.core;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** In-app beginner guide: setup, daily use, troubleshooting. */
public class GuideActivity extends Activity {
    private ScrollView sv;
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.CANVAS));
        sv = new ScrollView(this);
        sv.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF162133, Ui.SPACE1, Ui.CANVAS}));

        FrameLayout outer = new FrameLayout(this);
        outer.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 28));
        View shadow = new View(this);
        shadow.setBackground(new Ui.SoftShadow(this, 18));
        shadow.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        outer.addView(shadow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int p = Ui.dp(this, 18);
        root = Ui.glassRoot(this, 18, Ui.GLASS);
        root.setPadding(p, p, p, Ui.dp(this, 24));
        outer.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.addView(outer, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(sv);
        build();
    }

    private void build() {
        // header
        LinearLayout head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(this, "使用教程", 21, Ui.INK, true), weight());
        Button back = Ui.quietBtn(this, "‹ 返回");
        back.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        back.setPadding(Ui.dp(this, 8), 0, 0, 0);
        back.setOnClickListener(v -> finish());
        head.addView(back);
        root.addView(head);
        root.addView(Ui.text(this, "从零开始：授权 → 配置 → 拉起 → 触发 → 排错", 11.5f, Ui.INK_SUBTLE, false));

        // quick nav
        HorizontalScrollView nav = new HorizontalScrollView(this);
        nav.setHorizontalScrollBarEnabled(false);
        LinearLayout navRow = row();
        navRow.setPadding(0, Ui.dp(this, 14), 0, 0);
        nav.addView(navRow);
        root.addView(nav);

        // section 0
        LinearLayout s0 = section("00", "先看懂它", "三句话说明它是什么、不是什么");
        card(s0, "是什么", new String[]{
                "一个装在你自己设备上的小工具。开启后，它会在系统画面合成层上叠一行淡灰色小字，用来显示题目的参考结果。",
                "它不修改、不注入你要使用的那个 App，也不占屏幕上的窗口：显示时照样可以滑动、点击、打字。",
                "普通截屏和录屏不会拍到这行字；按音量键就能显示或隐藏，不会弹出系统音量条。"
        });
        note(s0, "前提：设备必须是 Android 12 或更高版本，并且已经完成 Root（KernelSU / Magisk 等）。没有 Root 无法使用。");
        root.addView(s0);
        navChip(navRow, "先看懂", s0);

        // section 1
        LinearLayout s1 = section("01", "开始前的准备", "装之前先确认这三件事");
        step(s1, "1", "确认系统版本", new String[]{
                "设置 → 关于本机 → 查看 Android 版本，需要 12 及以上。",
                "版本过低时，系统缺少图层跳过截屏与触摸穿透所需的接口，无法使用。"
        });
        step(s1, "2", "确认 Root 已就绪", new String[]{
                "设备上已安装 KernelSU、APatch 或 Magisk 等 Root 管理器，并且能正常授予应用 root 权限。",
                "Magisk / APatch：首次打开 taixu 时弹出授权请求，选「允许 / 授予」。",
                "KernelSU：它不会自动弹窗，也不会对未授权应用显示 su。请打开 KernelSU → 超级用户 → 手动添加 taixu 并开启 root 开关，再回本应用点「一键拉起」。"
        });
        step(s1, "3", "安装本应用", new String[]{
                "直接安装 taixu.apk 即可，图标是系统设置样式，名称显示为 taixu。",
                "同签名覆盖升级不会清空你已填写的配置。"
        });
        root.addView(s1);
        navChip(navRow, "准备", s1);

        // section 2
        LinearLayout s2 = section("02", "第一次设置（按顺序做）", "照着做一遍，之后就不用再动了");
        step(s2, "1", "先拉起服务", new String[]{
                "打开 taixu → 点「一键拉起」。",
                "看顶部状态点：变绿、显示进程号（pid），并且下方出现 VolumeDialog# 开头的层信息，就是成功了。",
                "如果是灰色或提示失败，先回到 Root 管理器确认已给 taixu 授权，再点一次。"
        });
        step(s2, "2", "填 API 地址", new String[]{
                "在「接口与目标」里找到「API 地址」，默认已填好 https://api.deepseek.com。",
                "如果你用其他兼容 OpenAI 格式的服务，把地址改成服务商提供的接口地址即可；不改就保持默认。"
        });
        step(s2, "3", "填自己的 API Key", new String[]{
                "在「API Key」一栏填入你在服务商后台自己创建的密钥。",
                "如果暂时没有 Key，也可以先用网页搜索回退，但回答质量取决于搜索结果。"
        });
        step(s2, "4", "选模型", new String[]{
                "「回答模型」可以直接输入任意模型名，点输入框会下拉列出默认的 deepseek-flash、deepseek-chat、deepseek-reasoner 供选择。",
                "deepseek-flash 速度最快，deepseek-chat 均衡，deepseek-reasoner 思考更细但更慢；使用其他兼容接口时填入服务商的模型名即可。"
        });
        step(s2, "5", "确认目标应用包名", new String[]{
                "「目标应用包名」默认已预填，保持默认即可；只有需要换到别的应用时才修改。",
                "包名是应用的唯一标识，不是软件中文名。填错会导致读不到屏幕文字。"
        });
        step(s2, "6", "调淡灰字效果并保存", new String[]{
                "顶部「层预览」会实时模拟效果，下面三个滑块分别控制：文字透明度（默认 20%）、文字字号（默认 46px）、纵向位置（默认 31%）。",
                "看不清就把透明度往上调一点，嫌显眼就调低；位置按自己习惯放在屏幕中上部。",
                "开关说明：「联网搜索回退」在模型失败时补一次网页搜索；「独占音量键」让音量键不弹出系统音量条，建议保持开启。",
                "最后点「保存并应用」。"
        });
        note(s2, "改完参数不需要重启设备，保存即生效；服务没在跑的话再点一次「一键拉起」。");
        root.addView(s2);
        navChip(navRow, "首次设置", s2);

        // section 3
        LinearLayout s3 = section("03", "日常怎么用", "平时只需要记这几个动作");
        step(s3, "1", "打开你要用的 App", new String[]{
                "先确认 taixu 顶部状态是绿灯、有 pid，再切到目标应用页面。",
                "不需要给目标应用单独授权或安装任何插件。"
        });
        step(s3, "2", "按音量上键：出题 / 收起", new String[]{
                "在题目页面按一下「音量 +」，会自动读取当前屏幕文字并给出参考结果，以淡灰小字显示。",
                "已经在显示时再按一下「音量 +」，会把灰字收起；正在思考时会先显示上一次结果或「正在思考…」。"
        });
        step(s3, "3", "按音量下键：立即隐藏", new String[]{
                "按一下「音量 -」，立刻隐藏灰字，不等待、不弹系统音量界面。",
                "想再看一次：按「音量 +」；或在 taixu 里点「重看上一题」。"
        });
        step(s3, "4", "悬浮面板：自己手动提问", new String[]{
                "在 taixu 点「显示悬浮面板」，会出现一个可拖动的小窗。",
                "在输入框里打字后点发送，直接得到回答；失败时也能用它手动补问。",
                "面板右上角可「折叠 / 展开」和「关闭」。"
        });
        step(s3, "5", "其他两个小按钮", new String[]{
                "「重看上一题」：把上一次的结果重新显示出来。",
                "「重置显示记录」：清空当前显示记录，重新开始。"
        });
        root.addView(s3);
        navChip(navRow, "日常使用", s3);

        // section 4
        LinearLayout s4 = section("04", "停止与重启", "什么时候需要重新拉起");
        step(s4, "1", "不用了就停掉", new String[]{
                "打开 taixu → 点「停止服务」，守护进程和寄生层会一起退出，顶部状态点变灰。",
                "平时不使用时停掉可以省电、减少后台占用。"
        });
        step(s4, "2", "设备重启后要再点一次", new String[]{
                "服务默认不随开机自启。平板/手机重启后，打开 taixu 点一次「一键拉起」即可恢复。",
                "你的 API Key、包名和显示参数都保存在本机，重启不会丢。"
        });
        root.addView(s4);
        navChip(navRow, "停止重启", s4);

        // section 5
        LinearLayout s5 = section("05", "常见问题", "点问题展开解决办法");
        faq(s5, "不弹 root 申请，或报 /system/bin/su: No such file or directory？",
                "KernelSU 对未授权应用会隐藏 su 路径，不会弹窗。打开 KernelSU → 超级用户 → 手动给 taixu 开启 root 开关，再回本应用点「一键拉起」。应用内也会弹出「需要 Root 授权」提示，可直接点按钮跳转到管理器。APatch / Magisk 同理，v1.2 已自动探测多个 su 路径。");
        faq(s5, "点「保存」报「释放 evgrab 失败：Text file busy」？",
                "服务正在运行时 evgrab 文件被占用，系统禁止直接覆写。v1.3 已改为临时文件 + 原子替换，并跳过内容一致的二进制；若仍遇到，点「停止服务」后再点「保存」或「一键拉起」即可。");
        faq(s5, "提示「释放 evgrab 失败 / can't create /data/local/tmp/taixu/...」？",
                "多为旧目录残留属主或 SELinux 限制。v1.2 已改为先 chown 目录再通过 base64 写入，不依赖 su 的 stdin 转发。若仍失败，点弹窗「复制」把完整诊断发出来；也可先在 Root 管理器终端执行一次：su -c 'chown -R 0:0 /data/local/tmp/taixu; chmod 700 /data/local/tmp/taixu'，再点「一键拉起」。");
        faq(s5, "点「一键拉起」没反应，状态一直是灰色？",
                "① 在 Root 管理器里确认已给 taixu 授予 root；② 确认系统是 Android 12+；③ 点「刷新」重试；④ 若仍失败，点「停止服务」后再点「一键拉起」。");
        faq(s5, "按了音量键没有淡灰字？",
                "先看 taixu 顶部是否绿灯且有 VolumeDialog# 层；再确认目标应用包填对了、当前页面有可识别文字；最后把透明度从 20% 调到 40% 左右、字号调大，确认不是看不清。");
        faq(s5, "按音量键还是弹出了系统音量条？",
                "确认「独占音量键」开关已打开并点「保存并应用」，然后停止服务再重新拉起一次。个别 ROM 会抢占按键，需要重拉起后才会生效。");
        faq(s5, "提示「未配置 API Key」或回答失败？",
                "回到 taixu 填好自己的 API Key 并点「保存并应用」；确认网络通畅、账户有可用额度；也可以打开「联网搜索回退」，或直接用悬浮面板手动提问。");
        faq(s5, "读屏结果不对、答非所问？",
                "部分页面是图片或动态绘制，系统无法直接取到文字。可等页面完全加载后再按音量 +，或在悬浮面板里手动输入题目。");
        faq(s5, "会不会挡住滑动、点击或打字？",
                "不会。图层设置了受信任叠加与触摸穿透，所有触摸事件都会直接传给下层应用。");
        faq(s5, "截屏、录屏里会出现这些字吗？",
                "图层已设置跳过截图与录屏采集；常规系统截屏和录屏不会包含它。极少数第三方截屏方式依赖系统实现，可能有差异。");
        faq(s5, "费电吗？会不会一直占着 CPU？",
                "平时空闲不读屏、不发网络请求；只在按音量键或手动提问时工作。不用时点「停止服务」可彻底退出。");
        faq(s5, "换手机或刷机后要重新设置吗？",
                "需要重新安装并授权，然后重新填一次自己的 API Key 和显示参数。");
        root.addView(s5);
        navChip(navRow, "常见问题", s5);

        // section 6
        LinearLayout s6 = section("06", "隐私与须知", "关于数据和适用边界");
        card(s6, "数据只在本机", new String[]{
                "API Key 与显示参数由你自己填写，保存在本机。",
                "不提供云同步，不上传你的使用记录。"
        });
        card(s6, "能力边界", new String[]{
                "只在显示合成层工作，不注入目标应用、不申请无障碍权限、不请求系统悬浮窗权限。",
                "它无法改变服务端校验、摄像头或外部监考环境；请仅在本人拥有完全控制权的设备上使用，并遵守所在场景的规则。"
        });
        root.addView(s6);
        navChip(navRow, "隐私须知", s6);

        Button backBottom = Ui.btn(this, "返回控制台", true);
        root.addView(backBottom, fullWidth(Ui.dp(this, 20), 0));
        backBottom.setOnClickListener(v -> finish());
    }

    private void navChip(LinearLayout nav, String label, LinearLayout target) {
        TextView chip = Ui.text(this, label, 11.5f, Ui.ACCENT_STRONG, false);
        chip.setPadding(Ui.dp(this, 11), Ui.dp(this, 6), Ui.dp(this, 11), Ui.dp(this, 6));
        chip.setBackground(Ui.box(Ui.GLASS_SOFT, Ui.EDGE, 1, Ui.dp(this, 999)));
        chip.setOnClickListener(v -> {
            Ui.spring(chip);
            sv.post(() -> {
                int y = 0;
                View cur = target;
                while (cur != null && cur != sv) {
                    y += cur.getTop();
                    cur = (View) cur.getParent();
                }
                sv.smoothScrollTo(0, Math.max(0, y - Ui.dp(this, 10)));
            });
        });
        nav.addView(chip, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private LinearLayout section(String num, String title, String sub) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, Ui.dp(this, 20), 0, 0);
        View line = new View(this);
        line.setBackgroundColor(Ui.EDGE);
        line.setMinimumHeight(Ui.dp(this, 1));
        wrap.addView(line, mw());

        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, Ui.dp(this, 14), 0, 0);
        TextView n = Ui.text(this, num, 11, Ui.ACCENT, false);
        n.setTypeface(android.graphics.Typeface.MONOSPACE);
        header.addView(n);
        TextView t = Ui.text(this, title, 16, Ui.INK, true);
        t.setPadding(Ui.dp(this, 10), 0, 0, 0);
        header.addView(t, weight());
        wrap.addView(header);
        if (sub != null) {
            TextView s = Ui.text(this, sub, 11.5f, Ui.INK_SUBTLE, false);
            s.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 8));
            wrap.addView(s);
        }
        return wrap;
    }

    private void step(LinearLayout parent, String num, String title, String[] lines) {
        LinearLayout box = Ui.glassRoot(this, 11, 0x770E1622);
        box.setPadding(Ui.dp(this, 13), Ui.dp(this, 13), Ui.dp(this, 13), Ui.dp(this, 13));
        box.setBackground(Ui.box(0x660E1622, Ui.EDGE, 1, Ui.dp(this, 11)));

        LinearLayout head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = Ui.text(this, num, 11, Ui.CANVAS, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.dot(Ui.ACCENT_STRONG, Ui.dp(this, 22)));
        head.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
        TextView t = Ui.text(this, title, 13.5f, Ui.INK, true);
        t.setPadding(Ui.dp(this, 10), 0, 0, 0);
        head.addView(t, weight());
        box.addView(head);
        for (String s : lines) bullet(box, s);
        parent.addView(box, fullWidth(Ui.dp(this, 8), 0));
    }

    private void card(LinearLayout parent, String title, String[] lines) {
        LinearLayout box = Ui.glassRoot(this, 11, 0x770E1622);
        box.setPadding(Ui.dp(this, 13), Ui.dp(this, 12), Ui.dp(this, 13), Ui.dp(this, 12));
        box.setBackground(Ui.box(0x660E1622, Ui.EDGE, 1, Ui.dp(this, 11)));
        box.addView(Ui.text(this, title, 13, Ui.ACCENT_STRONG, true));
        for (String s : lines) bullet(box, s);
        parent.addView(box, fullWidth(Ui.dp(this, 8), 0));
    }

    private void bullet(LinearLayout parent, String text) {
        LinearLayout r = row();
        r.setPadding(0, Ui.dp(this, 6), 0, 0);
        TextView dot = Ui.text(this, "·", 14, Ui.ACCENT, true);
        dot.setPadding(0, 0, Ui.dp(this, 7), 0);
        r.addView(dot);
        TextView body = Ui.text(this, text, 12.5f, Ui.INK_MUTED, false);
        r.addView(body, weight());
        parent.addView(r);
    }

    private void note(LinearLayout parent, String text) {
        TextView v = Ui.text(this, text, 11.5f, Ui.WARN, false);
        v.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        v.setBackground(Ui.box(0x22D5B286, 0x55D5B286, 1, Ui.dp(this, 9)));
        parent.addView(v, fullWidth(Ui.dp(this, 10), 0));
    }

    private void faq(LinearLayout parent, String q, String a) {
        LinearLayout box = Ui.glassRoot(this, 10, 0x550E1622);
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        box.setBackground(Ui.box(0x550E1622, Ui.EDGE, 1, Ui.dp(this, 10)));

        LinearLayout head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, q, 12.5f, Ui.INK, true);
        title.setPadding(0, 0, Ui.dp(this, 8), 0);
        head.addView(title, weight());
        TextView caret = Ui.text(this, "+", 15, Ui.ACCENT, false);
        head.addView(caret);
        box.addView(head);

        TextView answer = Ui.text(this, a, 12, Ui.INK_MUTED, false);
        answer.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 2));
        answer.setVisibility(View.GONE);
        box.addView(answer);

        box.setOnClickListener(v -> {
            Ui.spring(caret);
            boolean open = answer.getVisibility() == View.VISIBLE;
            answer.setVisibility(open ? View.GONE : View.VISIBLE);
            caret.setText(open ? "+" : "−");
        });
        parent.addView(box, fullWidth(Ui.dp(this, 7), 0));
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private LinearLayout.LayoutParams mw() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams fullWidth(int top, int bottom) {
        LinearLayout.LayoutParams lp = mw();
        lp.topMargin = top;
        lp.bottomMargin = bottom;
        return lp;
    }
}
