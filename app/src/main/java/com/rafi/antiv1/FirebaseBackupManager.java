package com.rafi.antiv1;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class FirebaseBackupManager {
    public static String getDbUrl(Context c) { return ConfigStore.getStr(c, "fb_db_url", ""); }
    public static void setDbUrl(Context c, String u) { ConfigStore.setStr(c, "fb_db_url", u == null ? "" : u.trim()); }

    public static String getAuthSecret(Context c) { return ConfigStore.getStr(c, "fb_db_secret", ""); }
    public static void setAuthSecret(Context c, String s) { ConfigStore.setStr(c, "fb_db_secret", s == null ? "" : s.trim()); }

    private static String buildEndpoint(String baseUrl, String secret) {
        String u = baseUrl.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        if (!u.endsWith(".json")) u = u + "/antiv1_vault.json";
        if (secret != null && !secret.isEmpty()) {
            u = u + (u.contains("?") ? "&auth=" : "?auth=") + secret;
        }
        return u;
    }

    public static String backupNow(Context c) {
        String base = getDbUrl(c);
        if (base.isEmpty() || !base.startsWith("http")) {
            return "⚠️ আগে Firebase Realtime Database URL সেট করো!";
        }
        try {
            JSONObject payload = new JSONObject();
            payload.put("updated_at", ProfileDatabase.bdTime());
            payload.put("profiles", ProfileDatabase.loadProfiles(c));
            payload.put("bookmarklets", ProfileDatabase.loadBookmarklets(c));
            payload.put("global_scripts", GlobalScriptEngine.loadScripts(c));
            JSONArray fArr = new JSONArray();
            for (String f : ProfileDatabase.loadFolders(c)) fArr.put(f);
            payload.put("folders", fArr);

            HttpURLConnection conn = (HttpURLConnection) new URL(buildEndpoint(base, getAuthSecret(c))).openConnection();
            conn.setRequestMethod("PUT");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(12000);
            conn.setDoOutput(true);
            OutputStream os = conn.getOutputStream();
            os.write(payload.toString().getBytes("UTF-8"));
            os.flush();
            os.close();
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                return "✅ Firebase Cloud Backup সফল! (" + ProfileDatabase.loadProfiles(c).length() + " প্রোফাইল)";
            }
            return "❌ Firebase Error HTTP " + code;
        } catch (Exception e) {
            return "❌ Backup ব্যর্থ: " + e.getMessage();
        }
    }

    public static String restoreNow(Context c) {
        String base = getDbUrl(c);
        if (base.isEmpty() || !base.startsWith("http")) {
            return "⚠️ আগে Firebase Realtime Database URL সেট করো!";
        }
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(buildEndpoint(base, getAuthSecret(c))).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(12000);
            int code = conn.getResponseCode();
            if (code != 200) return "❌ Restore HTTP " + code;
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = br.readLine()) != null) sb.append(l);
            br.close();
            JSONObject data = new JSONObject(sb.toString());
            JSONArray profs = data.optJSONArray("profiles");
            if (profs != null && profs.length() > 0) ProfileDatabase.saveProfiles(c, profs);
            JSONArray bms = data.optJSONArray("bookmarklets");
            if (bms != null && bms.length() > 0) ProfileDatabase.saveBookmarklets(c, bms);
            JSONArray gsc = data.optJSONArray("global_scripts");
            if (gsc != null && gsc.length() > 0) GlobalScriptEngine.saveScripts(c, gsc);
            return "✅ Firebase থেকে " + (profs != null ? profs.length() : 0) + " প্রোফাইল রিস্টোর হয়েছে!";
        } catch (Exception e) {
            return "❌ Restore ব্যর্থ: " + e.getMessage();
        }
    }
}
