package com.taixu.core.daemon;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

final class Ai {
    private static final String SYSTEM =
            "你是做题助手。用户给出的是当前手机屏幕上的全部文字（按从上到下顺序，可能混有导航、按钮、广告、倒计时等噪声）。"
                    + "请找出屏幕中出现的【第一道题目】并解答它；如果用户还给了【已显示过的题目】，则跳过这些题，找第一道尚未显示过的题目。"
                    + "只输出一个 JSON 对象，不要 Markdown、不要解释。格式："
                    + "{\"q\":\"该题题干的识别串（前20字以内）\",\"letters\":[\"A\"],\"answer\":\"最终答案文本\"}。"
                    + "单选/多选：letters 给所选项字母（如 [\"A\"] 或 [\"A\",\"C\"]），answer 给对应选项内容。"
                    + "判断题：letters 给所选选项字母（如选项A为“对”则给 [\"A\"]），answer 给“正确”或“错误”。"
                    + "填空/简答/计算/作文：letters 给空数组，answer 给完整作答文本，多个小问换行分点。"
                    + "阅读理解/材料题：先读屏幕上的材料，再定位第一道尚未显示的小题；结合【历史】里同材料的此前题目保持上下文一致。"
                    + "屏幕文字有噪声时自行判断真正的题目与选项，不要作答非题目内容。";

    private Ai() {}

    /** @return [qid, displayText, valid] or null on failure. */
    static String[] solve(String base, String apiKey, String model, String screenText, List<String[]> history, String search) {
        try {
            StringBuilder user = new StringBuilder();
            user.append("【屏幕文本】\n").append(screenText).append("\n");
            if (search != null && !search.trim().isEmpty()) {
                user.append("\n【联网参考（必应搜索，可能不相关，酌情参考）】\n").append(search.trim()).append("\n");
            }
            if (history != null && !history.isEmpty()) {
                user.append("\n【已显示过的题目】\n");
                for (String[] h : history) user.append("- ").append(h[0]).append("\n");
                user.append("\n【历史（此前已显示的题目与参考答案，供上下文参考）】\n");
                int from = Math.max(0, history.size() - 8);
                for (int i = from; i < history.size(); i++) {
                    user.append("Q: ").append(history.get(i)[0]).append("\nA: ").append(history.get(i)[1]).append("\n");
                }
            }
            user.append("\n请作答第一道尚未显示过的题目，只返回 JSON。");
            String content = chat(base, apiKey, model, SYSTEM, user.toString(), 1600);
            if (content == null) return null;
            String c = content.trim();
            if (c.startsWith("```")) {
                int a = c.indexOf('{'); int b = c.lastIndexOf('}');
                if (a >= 0 && b > a) c = c.substring(a, b + 1);
            }
            Log.i("ai content len=" + c.length());
            try {
                int a = c.indexOf('{'); int b = c.lastIndexOf('}');
                JSONObject j = new JSONObject(a >= 0 && b > a ? c.substring(a, b + 1) : c);
                String q = j.optString("q", "").trim();
                if (q.isEmpty()) q = screenText.length() > 24 ? screenText.substring(0, 24) : screenText;
                JSONArray ls = j.optJSONArray("letters");
                StringBuilder let = new StringBuilder();
                if (ls != null) for (int i = 0; i < ls.length(); i++) let.append(ls.optString(i, "").trim());
                String ans = j.optString("answer", "").trim();
                StringBuilder d = new StringBuilder();
                if (let.length() > 0) d.append("答案：").append(let);
                if (!ans.isEmpty()) { if (d.length() > 0) d.append("\n"); d.append(ans); }
                if (d.length() == 0) return new String[]{q, "未识别到题目，请确认屏幕已显示题目后再试。", "0"};
                return new String[]{q, d.toString(), "1"};
            } catch (Throwable ignore) {
                return new String[]{screenText.length() > 24 ? screenText.substring(0, 24) : screenText, c, "0"};
            }
        } catch (Throwable t) {
            Log.i("ai err " + t);
            return null;
        }
    }

    private static String chat(String base, String apiKey, String model, String system, String user, int maxTokens) {
        try {
            String url = base == null ? "" : base.trim();
            while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
            if (url.isEmpty()) url = "https://api.deepseek.com";
            if (!url.endsWith("/chat/completions")) url = url + "/chat/completions";
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content", system));
            msgs.put(new JSONObject().put("role", "user").put("content", user));
            JSONObject body = new JSONObject()
                    .put("model", model == null || model.isEmpty() ? "deepseek-flash" : model)
                    .put("messages", msgs)
                    .put("temperature", 0.1)
                    .put("max_tokens", maxTokens)
                    .put("stream", false);
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(150000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Authorization", "Bearer " + apiKey.trim());
            byte[] out = body.toString().getBytes("UTF-8");
            c.setFixedLengthStreamingMode(out.length);
            try (OutputStream os = c.getOutputStream()) { os.write(out); os.flush(); }
            int code = c.getResponseCode();
            InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String resp = readAll(is);
            c.disconnect();
            if (code >= 400) { Log.i("http " + code + " len=" + resp.length()); return null; }
            JSONObject j = new JSONObject(resp);
            JSONArray ch = j.optJSONArray("choices");
            if (ch == null || ch.length() == 0) return null;
            JSONObject msg = ch.getJSONObject(0).optJSONObject("message");
            if (msg == null) return null;
            String content = msg.optString("content", "");
            if (content.trim().isEmpty()) content = msg.optString("reasoning_content", "");
            return content;
        } catch (Throwable t) {
            Log.i("chat err " + t);
            return null;
        }
    }

    private static String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
            char[] b = new char[4096]; int n;
            while ((n = r.read(b)) > 0) sb.append(b, 0, n);
        }
        return sb.toString();
    }
}
