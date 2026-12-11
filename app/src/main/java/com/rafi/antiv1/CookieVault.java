package com.rafi.antiv1;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.LinkedHashMap;
import java.util.Map;

public class CookieVault {
    private static final String[] X_URLS = {"https://x.com", "https://mobile.x.com", "https://ads.x.com", "https://twitter.com"};

    private static File vaultFile(Context c, String pid) {
        File d = new File(ProfileDatabase.getDbRoot(c), "vaults");
        if (!d.exists()) d.mkdirs();
        return new File(d, (pid == null ? "def" : pid).replaceAll("[^a-zA-Z0-9_-]", "_") + ".json");
    }

    public static JSONObject readLiveCookies() {
        JSONObject out = new JSONObject();
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.flush();
            Map<String, String> map = new LinkedHashMap<>();
            for (String u : X_URLS) {
                String raw = cm.getCookie(u);
                if (raw == null || raw.trim().isEmpty()) continue;
                for (String part : raw.split(";")) {
                    int eq = part.indexOf('=');
                    if (eq > 0) {
                        String k = part.substring(0, eq).trim(), v = part.substring(eq + 1).trim();
                        if (!k.isEmpty() && !v.isEmpty()) map.put(k, v);
                    }
                }
            }
            StringBuilder hdr = new StringBuilder();
            String tok = "", ct0 = "";
            for (Map.Entry<String, String> e : map.entrySet()) {
                if (hdr.length() > 0) hdr.append("; ");
                hdr.append(e.getKey()).append("=").append(e.getValue());
                if ("auth_token".equals(e.getKey())) tok = e.getValue();
                if ("ct0".equals(e.getKey())) ct0 = e.getValue();
            }
            out.put("count", map.size());
            out.put("authToken", tok);
            out.put("ct0", ct0);
            out.put("header", hdr.toString());
        } catch (Exception ignored) {}
        return out;
    }

    public static void snapshot(Context c, String pid) {
        if (pid == null || pid.isEmpty()) return;
        try {
            JSONObject live = readLiveCookies();
            String tok = live.optString("authToken", "").trim();
            if (live.optInt("count", 0) == 0) return;
            File vf = vaultFile(c, pid);
            FileOutputStream fos = new FileOutputStream(vf);
            fos.write(live.toString().getBytes("UTF-8"));
            fos.close();
            if (!tok.isEmpty()) {
                ProfileDatabase.updateProfileFields(c, pid, new JSONObject()
                    .put("auth_token", tok)
                    .put("cookies_header", live.optString("header")));
            }
        } catch (Exception ignored) {}
    }

    public static void clearVault(Context c, String pid) {
        try { File f = vaultFile(c, pid); if (f.exists()) f.delete(); } catch (Exception ignored) {}
    }

    public static void restoreAsync(final Context c, final String pid, final String fallbackHeader, final boolean fastReuse, final Runnable onReady) {
        try {
            final CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            String data = (fallbackHeader != null && !fallbackHeader.trim().isEmpty()) ? fallbackHeader.trim() : "";
            if (data.isEmpty()) {
                try {
                    File f = vaultFile(c, pid);
                    if (f.exists()) {
                        BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
                        StringBuilder sb = new StringBuilder(); String l;
                        while ((l = br.readLine()) != null) sb.append(l);
                        br.close();
                        data = new JSONObject(sb.toString()).optString("header", "").trim();
                    }
                } catch (Exception ignored) {}
            }
            final String finalData = data;
            if (fastReuse) {
                if (!finalData.isEmpty()) importToManager(finalData);
                cm.flush();
                if (onReady != null) onReady.run();
                return;
            }
            WebStorage.getInstance().deleteAllData();
            cm.removeAllCookies(r1 -> {
                if (!finalData.isEmpty()) importToManager(finalData);
                cm.flush();
                if (onReady != null) new Handler(Looper.getMainLooper()).postDelayed(onReady, 35);
            });
        } catch (Exception e) {
            if (onReady != null) onReady.run();
        }
    }

    public static void importToManager(String rawInput) {
        if (rawInput == null || rawInput.trim().isEmpty()) return;
        CredentialParser.Parsed p = CredentialParser.parseLine(rawInput);
        String raw = !p.cookieHeader.isEmpty() ? p.cookieHeader : rawInput.trim();
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        try {
            if (raw.startsWith("[")) {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i); if (o == null) continue;
                    String k = o.optString("name").trim(), v = o.optString("value").trim();
                    if (!k.isEmpty() && !v.isEmpty()) setCookieBoth(cm, k, v, "auth_token".equals(k));
                }
            } else {
                for (String part : raw.split("[;\n]+")) {
                    int eq = part.indexOf('=');
                    if (eq > 0) {
                        String k = part.substring(0, eq).trim(), v = part.substring(eq + 1).trim();
                        if (!k.isEmpty() && !v.isEmpty()) setCookieBoth(cm, k, v, "auth_token".equals(k));
                    }
                }
            }
            cm.flush();
        } catch (Exception ignored) {}
    }

    private static void setCookieBoth(CookieManager cm, String k, String v, boolean httpOnly) {
        String cleanV = v.replace(";", "").trim();
        String attrs = "; Path=/; Max-Age=31536000; Secure" + (httpOnly ? "; HttpOnly" : "");
        cm.setCookie("https://x.com", k + "=" + cleanV + "; Domain=.x.com" + attrs);
        cm.setCookie("https://mobile.x.com", k + "=" + cleanV + "; Domain=.x.com" + attrs);
        cm.setCookie("https://ads.x.com", k + "=" + cleanV + "; Domain=.x.com" + attrs);
        if ("auth_token".equals(k) || "ct0".equals(k)) {
            cm.setCookie("https://twitter.com", k + "=" + cleanV + "; Domain=.twitter.com" + attrs);
        }
    }
}
