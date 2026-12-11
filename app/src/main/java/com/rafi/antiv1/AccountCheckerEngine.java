package com.rafi.antiv1;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AccountCheckerEngine {
    private static final String X_BEARER = "Bearer AAAAAAAAAAAAAAAAAAAAANRILgAAAAAAnNwIzUejRCOuH5E6I8xnZz4puTs%3D1Zv7ttfk8LF81IUq16cHjhLTvJu4FA33AGWWjCpTnA";
    private static final Pattern SCREEN_NAME_PAT = Pattern.compile("\"screen_name\"\\s*:\\s*\"([A-Za-z0-9_]{1,15})\"");

    public static class Result {
        public String status = "CHECK";
        public String username = "";
        public String debugTrace = "";
    }

    private static String randomHex32() {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x & 0xff));
        return sb.toString();
    }

    // Strict Multi-Source Public Account Checker — NEVER returns LIVE from an error JSON mentioning the username!
    public static String checkPublicUserSafe(String username) {
        return checkPublicUserDetailed(username, null);
    }

    public static String checkPublicUserDetailed(String username, StringBuilder trace) {
        String u = username == null ? "" : username.trim().replace("@", "");
        if (u.isEmpty() || !u.matches("^[A-Za-z0-9_]{1,15}$")) return "CHECK";

        int deadVotes = 0;
        int liveVotes = 0;
        boolean explicitSuspended = false;

        // Rope 1: FxTwitter Public API (distinguishes LIVE vs SUSPENDED vs NOT_FOUND clearly!)
        try {
            HttpURLConnection c2 = (HttpURLConnection) new URL("https://api.fxtwitter.com/" + u).openConnection();
            c2.setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; AntiV2Check/2.2)");
            c2.setConnectTimeout(6500); c2.setReadTimeout(6500);
            int code2 = c2.getResponseCode();
            String b2 = readSafe(code2 >= 400 ? c2.getErrorStream() : c2.getInputStream());
            String low2 = b2.toLowerCase();
            if (trace != null) trace.append("FxTwitter: HTTP ").append(code2).append("\n");
            if (code2 == 401 || low2.contains("suspended") || low2.contains("user_suspended")) {
                explicitSuspended = true;
                deadVotes += 2;
            } else if (code2 == 404 || code2 == 410) {
                deadVotes++;
            } else if (code2 == 200) {
                JSONObject j = new JSONObject(b2);
                JSONObject usr = j.optJSONObject("user");
                if (j.optInt("code", 0) == 200 && usr != null && !usr.optString("id", "").isEmpty() && usr.optString("screen_name", "").equalsIgnoreCase(u)) {
                    liveVotes++;
                } else if (j.optInt("code", 0) == 404 || j.optInt("code", 0) == 401) {
                    deadVotes++;
                }
            }
        } catch (Exception e) { if (trace != null) trace.append("FxTwitter err: ").append(e.getMessage()).append("\n"); }

        if (explicitSuspended) return "SUSPENDED";

        // Rope 2: Official X Syndication Follow Widget (Returns [] for suspended/deleted accounts!)
        try {
            HttpURLConnection c1 = (HttpURLConnection) new URL("https://cdn.syndication.twimg.com/widgets/followbutton/info.json?screen_names=" + u).openConnection();
            c1.setRequestProperty("User-Agent", FingerprintMatrixEngine.generateValidatedMobileUA());
            c1.setConnectTimeout(6500); c1.setReadTimeout(6500);
            int code1 = c1.getResponseCode();
            String body1 = readSafe(code1 >= 400 ? c1.getErrorStream() : c1.getInputStream()).trim();
            if (trace != null) trace.append("Syndication: HTTP ").append(code1).append(" len=").append(body1.length()).append("\n");
            if (code1 == 200) {
                if ("[]".equals(body1)) {
                    deadVotes++;
                } else {
                    JSONArray arr = new JSONArray(body1);
                    if (arr.length() > 0 && arr.optJSONObject(0) != null && !arr.optJSONObject(0).optString("id", "").isEmpty() && arr.optJSONObject(0).optString("screen_name", "").equalsIgnoreCase(u)) {
                        liveVotes++;
                    }
                }
            }
        } catch (Exception e) { if (trace != null) trace.append("Syndication err: ").append(e.getMessage()).append("\n"); }

        if (liveVotes >= 2) return "LIVE";
        if (deadVotes >= 2) return "SUSPENDED";

        // Rope 3: VxTwitter Public Mirror (STRICT JSON parsing — rejects error JSONs!)
        try {
            HttpURLConnection c3 = (HttpURLConnection) new URL("https://api.vxtwitter.com/" + u).openConnection();
            c3.setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; AntiV2Check/2.2)");
            c3.setConnectTimeout(6500); c3.setReadTimeout(6500);
            int code3 = c3.getResponseCode();
            String b3 = readSafe(code3 >= 400 ? c3.getErrorStream() : c3.getInputStream());
            String low3 = b3.toLowerCase();
            if (trace != null) trace.append("VxTwitter: HTTP ").append(code3).append("\n");
            if (low3.contains("suspended")) {
                return "SUSPENDED";
            } else if (code3 == 404 || code3 == 410 || low3.contains("\"error\"")) {
                deadVotes++;
            } else if (code3 == 200 && b3.trim().startsWith("{")) {
                JSONObject j3 = new JSONObject(b3);
                if (!j3.has("error") && (j3.optString("screen_name", "").equalsIgnoreCase(u) || j3.optString("user_screen_name", "").equalsIgnoreCase(u))) {
                    liveVotes++;
                }
            }
        } catch (Exception e) { if (trace != null) trace.append("VxTwitter err: ").append(e.getMessage()).append("\n"); }

        if (deadVotes >= 2) return "SUSPENDED";
        if (liveVotes >= 1 && deadVotes == 0) return "LIVE";

        // Rope 4: Syndication Profile Timeline HTML (Explicitly checks for suspended text!)
        try {
            HttpURLConnection c4 = (HttpURLConnection) new URL("https://syndication.twitter.com/srv/timeline-profile/screen-name/" + u).openConnection();
            c4.setRequestProperty("User-Agent", FingerprintMatrixEngine.generateValidatedMobileUA());
            c4.setConnectTimeout(6500); c4.setReadTimeout(6500);
            int code4 = c4.getResponseCode();
            String b4 = readSafe(code4 >= 400 ? c4.getErrorStream() : c4.getInputStream());
            String low4 = b4.toLowerCase();
            if (trace != null) trace.append("Timeline: HTTP ").append(code4).append("\n");
            if (code4 == 404 || low4.contains("user is suspended") || low4.contains("account suspended")) {
                deadVotes++;
            } else if (code4 == 200) {
                String q = String.valueOf((char) 34);
                if (low4.contains(q + "screen_name" + q + ":" + q + u.toLowerCase() + q)) {
                    liveVotes++;
                }
            }
        } catch (Exception e) { if (trace != null) trace.append("Timeline err: ").append(e.getMessage()).append("\n"); }

        if (deadVotes >= 2) return "SUSPENDED";
        if (liveVotes >= 1) return "LIVE";
        return "CHECK";
    }

    private static String extractScreenNameFromText(String body) {
        if (body == null || body.isEmpty()) return "";
        Matcher m = SCREEN_NAME_PAT.matcher(body);
        while (m.find()) {
            String cand = m.group(1);
            if (cand != null && !cand.equalsIgnoreCase("x") && !cand.equalsIgnoreCase("twitter") && !cand.equalsIgnoreCase("home") && !cand.equalsIgnoreCase("i") && !cand.equalsIgnoreCase("grok")) {
                return cand;
            }
        }
        return "";
    }

    private static String extractCookieVal(HttpURLConnection conn, String key) {
        try {
            Map<String, List<String>> hdrs = conn.getHeaderFields();
            if (hdrs == null) return "";
            for (Map.Entry<String, List<String>> en : hdrs.entrySet()) {
                if (en.getKey() != null && en.getKey().equalsIgnoreCase("Set-Cookie")) {
                    for (String sc : en.getValue()) {
                        if (sc != null && sc.contains(key + "=")) {
                            int idx = sc.indexOf(key + "=") + key.length() + 1;
                            String val = sc.substring(idx).split(";")[0].trim();
                            if (!val.isEmpty()) return val;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    public static Result checkSingleTokenSafe(String authToken, String username) {
        return checkSingleTokenSafe(authToken, username, true);
    }

    // Multi-Rope Token -> @Username + Authentic Live/Suspended Checker!
    public static Result checkSingleTokenSafe(String authToken, String username, boolean allowTokenFetch) {
        Result res = new Result();
        StringBuilder trace = new StringBuilder();
        String tok = authToken == null ? "" : authToken.replace("auth_token=", "").replace(";", "").trim();
        String u = username == null ? "" : username.trim().replace("@", "");
        res.username = u;
        String ua = FingerprintMatrixEngine.generateValidatedMobileUA();

        if (!allowTokenFetch) {
            if (!u.isEmpty()) res.status = checkPublicUserDetailed(u, trace);
            res.debugTrace = trace.toString();
            return res;
        }

        if (!tok.isEmpty()) {
            // Rope 1: Fetch x.com/ to grab real ct0 cookie (fallback to generated 32-hex ct0!)
            String ct0 = "";
            try {
                HttpURLConnection c0 = (HttpURLConnection) new URL("https://x.com/").openConnection();
                c0.setInstanceFollowRedirects(false);
                c0.setRequestProperty("User-Agent", ua);
                c0.setRequestProperty("Cookie", "auth_token=" + tok);
                c0.setConnectTimeout(6500); c0.setReadTimeout(6500);
                int c0Code = c0.getResponseCode();
                ct0 = extractCookieVal(c0, "ct0");
                trace.append("Handshake x.com: HTTP ").append(c0Code).append(" ct0=").append(ct0.isEmpty() ? "fallback" : "real").append("\n");
            } catch (Exception e) { trace.append("Handshake err: ").append(e.getMessage()).append("\n"); }

            if (ct0.isEmpty()) ct0 = randomHex32();

            // Rope 2 & 3: X Official Account Settings + Verify Credentials APIs
            String[] endpoints = {
                "https://x.com/i/api/1.1/account/settings.json",
                "https://api.x.com/1.1/account/settings.json",
                "https://api.x.com/1.1/account/verify_credentials.json?skip_status=true&include_entities=false"
            };
            for (String ep : endpoints) {
                try {
                    HttpURLConnection c2 = (HttpURLConnection) new URL(ep).openConnection();
                    c2.setRequestProperty("User-Agent", ua);
                    c2.setRequestProperty("Authorization", X_BEARER);
                    c2.setRequestProperty("x-csrf-token", ct0);
                    c2.setRequestProperty("x-twitter-active-user", "yes");
                    c2.setRequestProperty("x-twitter-auth-type", "OAuth2Session");
                    c2.setRequestProperty("x-twitter-client-language", "en");
                    c2.setRequestProperty("Referer", "https://x.com/");
                    c2.setRequestProperty("Origin", "https://x.com");
                    c2.setRequestProperty("Cookie", "auth_token=" + tok + "; ct0=" + ct0);
                    c2.setConnectTimeout(7000); c2.setReadTimeout(7000);
                    int code = c2.getResponseCode();
                    String newCt0 = extractCookieVal(c2, "ct0");
                    if (!newCt0.isEmpty()) ct0 = newCt0;
                    String body = readSafe(code >= 400 ? c2.getErrorStream() : c2.getInputStream());
                    String low = body.toLowerCase();
                    trace.append(ep.substring(ep.lastIndexOf('/') + 1)).append(": HTTP ").append(code).append("\n");

                    if (code == 200 && body.contains("screen_name")) {
                        JSONObject jo = new JSONObject(body);
                        String sn = jo.optString("screen_name", "").trim();
                        if (!sn.isEmpty()) res.username = sn;
                        boolean suspFlag = jo.optBoolean("suspended", false) || low.contains("account is suspended");
                        if (suspFlag) {
                            res.status = "SUSPENDED";
                        } else if (!res.username.isEmpty()) {
                            // Cross-verify with public checker so soft-suspended tokens are caught too!
                            String pub = checkPublicUserDetailed(res.username, trace);
                            res.status = "SUSPENDED".equals(pub) ? "SUSPENDED" : "LIVE";
                        } else {
                            res.status = "LIVE";
                        }
                        res.debugTrace = trace.toString();
                        return res;
                    } else if (body.contains("\"code\":64") || body.contains("\"code\":326") || low.contains("suspended") || low.contains("locked")) {
                        res.status = "SUSPENDED";
                        res.debugTrace = trace.toString();
                        return res;
                    } else if (code == 401 && body.contains("\"code\":32")) {
                        res.status = "SUSPENDED";
                        trace.append("Token expired/invalid (code 32)\n");
                    }
                } catch (Exception e) { trace.append("API err: ").append(e.getMessage()).append("\n"); }
            }

            // Rope 4: Fetch https://x.com/home HTML with auth_token + ct0 to extract screen_name
            try {
                HttpURLConnection cHome = (HttpURLConnection) new URL("https://x.com/home").openConnection();
                cHome.setInstanceFollowRedirects(true);
                cHome.setRequestProperty("User-Agent", ua);
                cHome.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
                cHome.setRequestProperty("Cookie", "auth_token=" + tok + "; ct0=" + ct0);
                cHome.setConnectTimeout(8000); cHome.setReadTimeout(8000);
                int hCode = cHome.getResponseCode();
                String finalUrl = cHome.getURL() != null ? cHome.getURL().toString().toLowerCase() : "";
                String html = readSafe(hCode >= 400 ? cHome.getErrorStream() : cHome.getInputStream());
                trace.append("x.com/home: HTTP ").append(hCode).append(" url=").append(finalUrl).append("\n");
                String foundSn = extractScreenNameFromText(html);
                if (!foundSn.isEmpty()) res.username = foundSn;
                if (finalUrl.contains("/account/access") || html.toLowerCase().contains("your account is suspended") || html.toLowerCase().contains("\"is_suspended\":true")) {
                    res.status = "SUSPENDED";
                    res.debugTrace = trace.toString();
                    return res;
                }
            } catch (Exception e) { trace.append("Home HTML err: ").append(e.getMessage()).append("\n"); }
        }

        // Rope 5: Public Consensus Verification using username
        if (!res.username.isEmpty()) {
            res.status = checkPublicUserDetailed(res.username, trace);
        }
        res.debugTrace = trace.toString();
        return res;
    }

    public static String fetchLiveIpAndLog(Context ctx) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL("http://ip-api.com/json/?fields=status,country,city,query,isp,mobile,proxy").openConnection();
            c.setConnectTimeout(6000); c.setReadTimeout(6000);
            JSONObject j = new JSONObject(readSafe(c.getInputStream()));
            if ("success".equalsIgnoreCase(j.optString("status"))) {
                String ip = j.optString("query");
                SharedPreferences sp = ctx.getSharedPreferences("ANTIV1_PREFS", Context.MODE_PRIVATE);
                String prev = sp.getString("last_ip", "");
                String warn = prev.isEmpty() ? "🆕 প্রথম IP রেকর্ড হয়েছে" : (prev.equals(ip) ? "⚠️ সতর্কতা: আগের একই IP (" + ip + ") — Airplane Mode ON/OFF দাও!" : "✅ ফ্রেশ নতুন IP (" + prev + " → " + ip + ")");
                sp.edit().putString("last_ip", ip).apply();
                return "📡 Live IP: " + ip
                    + "\n🌍 Location: " + j.optString("city") + ", " + j.optString("country")
                    + "\n📶 ISP: " + j.optString("isp")
                    + "\n📱 Mobile Carrier: " + (j.optBoolean("mobile") ? "✅ YES (Best for X!)" : "Wi-Fi/Broadband")
                    + "\n🛡️ Flagged Proxy: " + (j.optBoolean("proxy") ? "⚠️ YES" : "✅ NO (Clean)")
                    + "\n\n" + warn;
            }
        } catch (Exception e) { return "⚠️ IP চেক এরর: " + e.getMessage(); }
        return "⚠️ IP লোড হয়নি";
    }

    private static String readSafe(InputStream is) {
        if (is == null) return "";
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = br.readLine()) != null) sb.append(l);
            br.close();
            return sb.toString();
        } catch (Exception e) { return ""; }
    }
}
