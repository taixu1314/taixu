package com.taixu.core.daemon;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the current screen text via root-side uiautomator dump (no injection into the target process). */
final class Reader {
    private static final String DEF_APR = "com.chaoxing.mobile";
    private static final File XML = new File("/data/local/tmp/taixu/ui.xml");
    private static final Pattern B = Pattern.compile("\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]");
    private static final HashSet<String> NOISE = new HashSet<>();

    static {
        String[] n = {"首页", "消息", "笔记", "我", "返回", "更多", "刷新", "分享", "收藏", "菜单", "搜索", "取消", "确定", "关闭"};
        for (String s : n) NOISE.add(s);
    }

    private Reader() {}

    static boolean isLearningForeground() {
        String o = Exec.run("/system/bin/dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'", 6000);
        String target = Settings.target;
        return o.contains(target == null || target.isEmpty() ? DEF_APR : target);
    }

    static List<String> readScreen(int W, int H) {
        for (int attempt = 0; attempt < 2; attempt++) {
            XML.delete();
            String o = Exec.run("/system/bin/uiautomator dump " + XML.getAbsolutePath(), 20000);
            if (XML.exists() && XML.length() > 0) {
                List<String> lines = parse(W, H);
                if (!lines.isEmpty()) return lines;
            } else {
                Log.i("dump attempt " + attempt + " failed len=" + o.length());
            }
            try { Thread.sleep(400); } catch (Throwable ignored) {}
        }
        return new ArrayList<>();
    }

    private static List<String> parse(int W, int H) {
        List<String> out = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        try (FileInputStream in = new FileInputStream(XML)) {
            XmlPullParser p = Xml.newPullParser();
            p.setInput(in, "utf-8");
            int ev = p.getEventType();
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && "node".equals(p.getName())) {
                    String text = p.getAttributeValue(null, "text");
                    String desc = p.getAttributeValue(null, "content-desc");
                    String bounds = p.getAttributeValue(null, "bounds");
                    String s = text != null && !text.trim().isEmpty() ? text : desc;
                    if (s != null) {
                        s = s.replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
                        if (!s.isEmpty() && s.length() <= 600 && !NOISE.contains(s) && visible(bounds, W, H) && seen.add(s)) {
                            out.add(s);
                        }
                    }
                }
                ev = p.next();
            }
        } catch (Throwable t) {
            Log.i("xml parse err " + t);
        }
        XML.delete();
        return out;
    }

    private static boolean visible(String bounds, int W, int H) {
        if (bounds == null) return true;
        Matcher m = B.matcher(bounds);
        if (!m.matches()) return true;
        try {
            int x1 = Integer.parseInt(m.group(1));
            int y1 = Integer.parseInt(m.group(2));
            int x2 = Integer.parseInt(m.group(3));
            int y2 = Integer.parseInt(m.group(4));
            if (y2 <= 0 || y1 >= H || x2 <= 0 || x1 >= W) return false;
            if (x2 - x1 <= 0 || y2 - y1 <= 0) return false;
            return true;
        } catch (Throwable t) {
            return true;
        }
    }
}
