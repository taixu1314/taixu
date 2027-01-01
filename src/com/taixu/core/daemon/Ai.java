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
    private static final String FORMAT =
            "只输出一个 JSON 对象，不要 Markdown、不要解释。格式："
                    + "{\"q\":\"该题题干的识别串（前20字以内）\",\"letters\":[\"A\"],\"answer\":\"最终答案文本\"}。"
                    + "单选/多选：letters 给所选项字母（如 [\"A\"] 或 [\"A\",\"C\"]），answer 给对应选项内容。"
                    + "判断题：letters 给所选选项字母（如选项A为“对”则给 [\"A\"]），answer 给“正确”或“错误”。"
                    + "填空/简答/计算/作文：letters 给空数组，answer 给完整作答文本，多个小问换行分点。"
                    + "阅读理解/材料题：先读屏幕上的材料，再定位第一道尚未显示的小题；结合【历史】里同材料的此前题目保持上下文一致。"
                    + "不要作答非题目内容。";

    private static final String SYSTEM_VISION =
            "你是做题助手。用户给出的是当前手机屏幕截图，请直接读图，从截图中读取题干、选项、公式、图表与一切文字内容，"
                    + "以截图视觉内容为准，不要依赖 OCR 文本猜测，也不要向用户索要文字。"
                    + "如果用户还给了【已显示过的题目】，则跳过这些题，找第一道尚未显示过的题目。"
                    + FORMAT;

    private static final String SYSTEM =
            "你是做题助手。用户给出的是当前手机屏幕上的文字（按从上到下顺序，可能混有导航、按钮、广告、倒计时等噪声）。"
                    + "请找出屏幕中出现的【第一道题目】并解答它；如果用户还给了【已显示过的题目】，则跳过这些题，找第一道尚未显示过的题目。"
                    + FORMAT;

    private Ai() {}

    /** @return [qid, displayText, valid] or null on failure. */
    static String[] solve(String base, String apiKey, String model, String screenText, String imageUrl, List<String[]> history, String search) {
        try {
            String st = screenText == null ? "" : screenText;
            StringBuilder hist = new StringBuilder();
            if (history != null && !history.isEmpty()) {
                hist.append("\n【已显示过的题目】\n");
                for (String[] h : history) hist.append("- ").append(h[0]).append("\n");
                hist.append("\n【历史（此前已显示的题目与参考答案，供上下文参考）】\n");
                int from = Math.max(0, history.size() - 8);
                for (int i = from; i < history.size(); i++) {
                    hist.append("Q: ").append(history.get(i)[0]).append("\nA: ").append(history.get(i)[1]).append("\n");
                }
            }
            String tail = "\n请作答第一道尚未显示过的题目，只返回 JSON。";

            // 纯文本兜底 prompt（无图或模型不支持 image_url 时使用）
            StringBuilder plain = new StringBuilder();
            plain.append("【屏幕文本】\n").append(st).append("\n");
            if (search != null && !search.trim().isEmpty()) {
                plain.append("\n【联网参考（必应搜索，可能不相关，酌情参考）】\n").append(search.trim()).append("\n");
            }
            plain.append(hist).append(tail);

            // 读图 prompt：自动触发时只送截图与历史，不附 OCR 文本；手动提问时保留用户输入的文字
            StringBuilder vis = new StringBuilder();
            if (!st.isEmpty()) vis.append("【用户问题】\n").append(st).append("\n");
            if (!st.isEmpty() && search != null && !search.trim().isEmpty()) {
                vis.append("\n【联网参考（必应搜索，可能不相关，酌情参考）】\n").append(search.trim()).append("\n");
            }
            vis.append(hist).append(tail);

            String content = chat(base, apiKey, model, SYSTEM_VISION, vis.toString(),
                    SYSTEM, plain.toString(), imageUrl, 1600);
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
                if (q.isEmpty()) q = st.length() > 24 ? st.substring(0, 24) : st;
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
                return new String[]{st.length() > 24 ? st.substring(0, 24) : st, c, "0"};
            }
        } catch (Throwable t) {
            Log.i("ai err " + t);
            return null;
        }
    }

    private static String chat(String base, String apiKey, String model,
                               String visionSystem, String visionUser,
                               String plainSystem, String plainUser,
                               String imageUrl, int maxTokens) {
        int[] code = new int[1];
        if (imageUrl != null && !imageUrl.isEmpty()) {
            String r = post(base, apiKey, model, visionSystem, visionUser, imageUrl, maxTokens, code);
            if (r != null) return r;
            if (code[0] != 400) return null;
            Log.i("vision unsupported -> text fallback");
            return post(base, apiKey, model, plainSystem, plainUser, null, maxTokens, code);
        }
        return post(base, apiKey, model, plainSystem, plainUser, null, maxTokens, code);
    }

    private static String post(String base, String apiKey, String model, String system, String user,
                               String imageUrl, int maxTokens, int[] codeOut) {
        try {
            String url = base == null ? "" : base.trim();
            while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
            if (url.isEmpty()) url = "https://api.deepseek.com";
            if (!url.endsWith("/chat/completions")) url = url + "/chat/completions";
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content", system));
            Object userContent = user;
            if (imageUrl != null && !imageUrl.isEmpty()) {
                JSONArray parts = new JSONArray();
                parts.put(new JSONObject().put("type", "text").put("text", user));
                parts.put(new JSONObject().put("type", "image_url")
                        .put("image_url", new JSONObject().put("url", imageUrl).put("detail", "high")));
                userContent = parts;
            }
            msgs.put(new JSONObject().put("role", "user").put("content", userContent));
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
            codeOut[0] = code;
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
