package com.taixu.core.daemon;

import java.util.ArrayList;
import java.util.List;

final class Solver {
    private static final String DIR = "/data/local/tmp/taixu";
    private static final List<String[]> history = new ArrayList<>();
    private static volatile boolean busy = false;
    private static volatile String lastAnswer = "";

    private Solver() {}

    static synchronized void onUp() {
        if (Hud.isOn()) { Hud.hide(); return; }
        if (busy) { Hud.show(lastAnswer.isEmpty() ? "正在思考…" : lastAnswer); return; }
        busy = true;
        Thread t = new Thread(Solver::work, "solver");
        t.setDaemon(true);
        t.start();
    }

    static synchronized void onDown() {
        Hud.hide();
    }

    /** Manual question from the floating panel (ask.txt + trig_ask). */
    static synchronized void onAsk() {
        if (busy) { writeReply("正在处理上一题，请稍候再问。"); return; }
        busy = true;
        Thread t = new Thread(Solver::workAsk, "ask");
        t.setDaemon(true);
        t.start();
    }

    private static void workAsk() {
        try {
            String q = readText(DIR + "/ask.txt").trim();
            Log.i("ask len=" + q.length());
            if (q.isEmpty()) { writeReply("问题为空。"); return; }
            if (Cfg.apiKey.isEmpty()) { writeReply("未配置 API Key。"); return; }
            String search = "";
            if (Settings.searchOn) {
                search = Bing.search(q + " 答案");
                Log.i("ask search -> " + search.length() + " chars");
            }
            String model = (Settings.model == null || Settings.model.isEmpty()) ? Cfg.model : Settings.model;
            String image = readImage(DIR + "/ask.png");
            String[] r = Ai.solve(Cfg.apiBase, Cfg.apiKey, model, "（用户手动提问，请直接回答）\n" + q, image, history, search);
            if (r == null) { writeReply("请求失败，请重试。"); return; }
            lastAnswer = r[1];
            if ("1".equals(r[2])) {
                history.add(new String[]{r[0], r[1]});
                if (history.size() > 24) history.remove(0);
            }
            Log.i("ask answer len=" + r[1].length());
            writeReply(r[1]);
            if (Reader.isLearningForeground()) Hud.show(r[1]);
        } catch (Throwable t) {
            Log.i("ask err " + t);
            writeReply("请求出错，请重试。");
        } finally {
            busy = false;
        }
    }

    private static String readText(String path) {
        try {
            byte[] b = java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path));
            return new String(b, "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }

    private static String readImage(String path) {
        try {
            java.io.File f = new java.io.File(path);
            if (!f.exists() || f.length() < 1024) return null;
            byte[] b = java.nio.file.Files.readAllBytes(f.toPath());
            f.delete();
            String url = "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(b);
            Log.i("ask image b64 len=" + url.length());
            return url;
        } catch (Throwable t) {
            Log.i("ask image err " + t);
            return null;
        }
    }

    private static void writeReply(String s) {
        try (java.io.FileWriter w = new java.io.FileWriter(DIR + "/ask_reply.txt")) {
            w.write(s == null ? "" : s);
        } catch (Throwable t) { Log.i("writeReply err " + t); }
    }

    static synchronized void replay() {
        if (lastAnswer.isEmpty()) { flash("还没有可重看的答案"); return; }
        Hud.show(lastAnswer);
    }

    static synchronized void resetShown() {
        history.clear();
        lastAnswer = "";
        Log.i("history cleared");
        Hud.show("已重置显示记录");
        Thread t = new Thread(() -> {
            try { Thread.sleep(1100); } catch (Throwable ignored) {}
            if (lastAnswer.isEmpty()) Hud.hide();
        });
        t.setDaemon(true);
        t.start();
    }

    private static void work() {
        try {
            if (!Reader.isLearningForeground()) {
                Log.i("not foreground -> ignore");
                return;
            }
            long t0 = System.currentTimeMillis();
            List<String> lines = Reader.readScreen(Sf.W(), Sf.H());
            Log.i("read " + lines.size() + " lines in " + (System.currentTimeMillis() - t0) + "ms");
            String image = Reader.capture();
            StringBuilder sb = new StringBuilder();
            for (String l : lines) sb.append(l).append('\n');
            String text = image == null ? sb.toString().trim() : "";
            Log.i("screen text len=" + text.length() + " image=" + (image != null));
            if (text.isEmpty() && image == null) {
                flash("未读取到屏幕内容，请确认学习通页面已打开后重试。");
                return;
            }
            if (Cfg.apiKey.isEmpty()) {
                flash("未配置 API Key。");
                return;
            }
            Hud.show("正在思考…");
            String search = "";
            if (Settings.searchOn && !text.isEmpty()) {
                String q = buildQuery(text);
                search = Bing.search(q);
                Log.i("search q len=" + q.length() + " -> " + search.length() + " chars");
            }
            String model = (Settings.model == null || Settings.model.isEmpty()) ? Cfg.model : Settings.model;
            String[] r = Ai.solve(Cfg.apiBase, Cfg.apiKey, model, text, image, history, search);
            if (r == null) {
                Hud.show("请求失败，再按一次音量上键重试。");
                return;
            }
            if (!Reader.isLearningForeground()) { Hud.hide(); return; }
            lastAnswer = r[1];
            if ("1".equals(r[2])) {
                history.add(new String[]{r[0], r[1]});
                if (history.size() > 24) history.remove(0);
            }
            Log.i("answer len=" + r[1].length());
            Hud.show(r[1]);
        } catch (Throwable t) {
            Log.i("work err " + t);
        } finally {
            busy = false;
        }
    }

    private static void flash(String msg) {
        Hud.show(msg);
        try { Thread.sleep(1600); } catch (Throwable ignored) {}
        Hud.hide();
    }

    private static String buildQuery(String pageText) {
        if (pageText == null || pageText.trim().isEmpty()) return "";
        String t = pageText.replaceAll("\\s+", " ").trim();
        String[] lines = pageText == null ? new String[0] : pageText.split("\n");
        StringBuilder sb = new StringBuilder();
        for (String ln : lines) {
            String s = ln.trim();
            if (s.isEmpty()) continue;
            if (s.length() <= 4 && s.matches(".*[0-9一二三四五六七八九十]+.*")) continue;
            if (s.startsWith("剩余时间") || s.startsWith("考试") || s.startsWith("题目")) continue;
            sb.append(s).append(' ');
            if (sb.length() > 80) break;
        }
        String q = sb.toString().replaceAll("\\s+", " ").trim();
        if (q.length() > 80) q = q.substring(0, 80);
        if (q.isEmpty()) q = t.length() > 80 ? t.substring(0, 80) : t;
        return (q + " 答案").trim();
    }
}
