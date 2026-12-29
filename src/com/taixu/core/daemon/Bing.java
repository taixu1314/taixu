package com.taixu.core.daemon;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Free web-search fallback: scrape Bing's HTML result page. */
final class Bing {

    private static final String UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";

    private Bing() {
    }

    static String search(String q) {
        if (q == null || q.trim().isEmpty()) return "";
        String[] bases = {
                "https://cn.bing.com/search?q=",
                "https://www.bing.com/search?q="
        };
        for (String b : bases) {
            try {
                String url = b + URLEncoder.encode(q, "UTF-8") + "&setlang=zh-Hans&mkt=zh-CN&count=10";
                String html = get(url);
                if (html == null || html.length() < 200) continue;
                String out = parse(html);
                if (!out.isEmpty()) return out;
            } catch (Throwable t) {
                Log.i("bing err: " + t);
            }
        }
        return "";
    }

    private static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(7000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
        c.setRequestProperty("Accept", "text/html,application/xhtml+xml");
        try {
            int code = c.getResponseCode();
            if (code >= 400) return null;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                char[] buf = new char[8192];
                int n;
                while ((n = r.read(buf)) > 0) {
                    sb.append(buf, 0, n);
                    if (sb.length() > 400000) break;
                }
            }
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    private static final Pattern BLOCK = Pattern.compile("<li class=\"b_algo\".*?</li>", Pattern.DOTALL);
    private static final Pattern TITLE = Pattern.compile("<h2[^>]*>(.*?)</h2>", Pattern.DOTALL);
    private static final Pattern PARA = Pattern.compile("<p[^>]*>(.*?)</p>", Pattern.DOTALL);

    private static String parse(String html) {
        StringBuilder out = new StringBuilder();
        Matcher m = BLOCK.matcher(html);
        int n = 0;
        while (m.find() && n < 6) {
            String blk = m.group();
            String title = strip(first(TITLE, blk));
            String para = strip(first(PARA, blk));
            if (title.isEmpty() && para.isEmpty()) continue;
            out.append(++n).append(". ").append(title);
            if (!para.isEmpty()) out.append(" — ").append(para);
            out.append('\n');
            if (out.length() > 4000) break;
        }
        return out.toString();
    }

    private static String first(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : "";
    }

    private static String strip(String s) {
        if (s == null) return "";
        String t = s.replaceAll("<[^>]+>", "");
        t = t.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'");
        t = t.replaceAll("\\s+", " ").trim();
        return t.length() > 260 ? t.substring(0, 260) : t;
    }
}
