package com.rafi.antiv1;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;

public class GlobalScriptEngine {
    private static File scriptFile(Context c) {
        return new File(ProfileDatabase.getDbRoot(c), "global_auto_scripts.json");
    }

    public static synchronized JSONArray loadScripts(Context c) {
        File f = scriptFile(c);
        JSONArray a = ProfileDatabase.loadArray(f);
        if (a.length() == 0) {
            try {
                a.put(new JSONObject()
                    .put("id", "gs_clean_x_ads")
                    .put("name", "🧹 X Promoted & Popup Cleaner")
                    .put("domain", "x.com")
                    .put("enabled", true)
                    .put("code", "setInterval(()=>{try{document.querySelectorAll('[data-testid=\"placementTracking\"],[data-testid=\"sheetDialog\"]').forEach(e=>{if(e.innerText&&/Get the app|Sign up for X/i.test(e.innerText))e.style.display='none';});}catch(e){}},2500);"));
                a.put(new JSONObject()
                    .put("id", "gs_fast_video")
                    .put("name", "⚡ Smooth Media Preload")
                    .put("domain", "*")
                    .put("enabled", true)
                    .put("code", "try{document.querySelectorAll('video').forEach(v=>{v.setAttribute('playsinline','true');});}catch(e){}"));
                saveScripts(c, a);
            } catch (Exception ignored) {}
        }
        return a;
    }

    public static synchronized void saveScripts(Context c, JSONArray a) {
        ProfileDatabase.saveArray(scriptFile(c), a);
    }

    public static String buildCombinedJsForUrl(Context c, String url) {
        if (!ConfigStore.isGlobalScriptsEnabled(c)) return "";
        String lowUrl = (url == null) ? "" : url.toLowerCase();
        JSONArray arr = loadScripts(c);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject s = arr.optJSONObject(i);
            if (s == null || !s.optBoolean("enabled", true)) continue;
            String dom = s.optString("domain", "*").trim().toLowerCase();
            if (!dom.isEmpty() && !"*".equals(dom) && !lowUrl.contains(dom)) continue;
            String code = s.optString("code", "").trim();
            if (code.startsWith("javascript:")) code = code.substring(11);
            if (!code.isEmpty()) {
                sb.append("try{").append(code).append("}catch(_gse){}\n");
            }
        }
        return sb.toString();
    }
}
