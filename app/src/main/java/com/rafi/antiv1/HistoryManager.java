package com.rafi.antiv1;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class HistoryManager {
    private static File histFile(Context c) {
        return new File(ProfileDatabase.getDbRoot(c), "history_dedup_v2.json");
    }

    public static synchronized JSONArray loadHistory(Context c) {
        return ProfileDatabase.loadArray(histFile(c));
    }

    public static synchronized void recordVisit(Context c, String url, String title, String profileName) {
        if (url == null) return;
        String clean = url.trim();
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) return;
        if (clean.equals("about:blank")) return;
        try {
            String norm = clean.replaceAll("[?#&](utm_[^=&]+|s|t)=[^&]*", "");
            if (norm.endsWith("?") || norm.endsWith("&")) norm = norm.substring(0, norm.length() - 1);

            JSONArray old = loadHistory(c);
            JSONArray next = new JSONArray();
            int visits = 1;
            String bestTitle = (title != null && !title.trim().isEmpty() && !title.startsWith("http")) ? title.trim() : "";

            for (int i = 0; i < old.length(); i++) {
                JSONObject item = old.optJSONObject(i);
                if (item == null) continue;
                String existingNorm = item.optString("norm", item.optString("url", ""));
                if (norm.equalsIgnoreCase(existingNorm)) {
                    visits += item.optInt("visits", 1);
                    if (bestTitle.isEmpty()) bestTitle = item.optString("title", "");
                } else {
                    next.put(item);
                }
            }

            SimpleDateFormat dayFmt = new SimpleDateFormat("dd MMM yyyy", Locale.US);
            dayFmt.setTimeZone(TimeZone.getTimeZone("Asia/Dhaka"));

            JSONObject entry = new JSONObject();
            entry.put("url", clean);
            entry.put("norm", norm);
            entry.put("title", bestTitle.isEmpty() ? clean : bestTitle);
            entry.put("profile", profileName == null ? "ANTI-V2" : profileName);
            entry.put("visits", visits);
            entry.put("time", ProfileDatabase.bdTime());
            entry.put("day", dayFmt.format(new Date()));

            JSONArray finalArr = new JSONArray();
            finalArr.put(entry);
            for (int i = 0; i < Math.min(next.length(), 299); i++) {
                finalArr.put(next.get(i));
            }
            ProfileDatabase.saveArray(histFile(c), finalArr);
        } catch (Exception ignored) {}
    }

    public static synchronized void clearHistory(Context c) {
        ProfileDatabase.saveArray(histFile(c), new JSONArray());
    }
}
