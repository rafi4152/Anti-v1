package com.rafi.antiv1;

import android.content.Context;
import android.os.Environment;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.TimeZone;

public class ProfileDatabase {

    public static File getDbRoot(Context c) {
        File d = new File(c.getFilesDir(), "antiv1_db");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static String bdTime() {
        SimpleDateFormat s = new SimpleDateFormat("hh:mm a, dd MMM", Locale.US);
        s.setTimeZone(TimeZone.getTimeZone("Asia/Dhaka"));
        return s.format(new Date());
    }

    public static synchronized JSONArray loadArray(File f) {
        try {
            if (!f.exists()) return new JSONArray();
            BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = br.readLine()) != null) sb.append(l);
            br.close();
            return new JSONArray(sb.toString());
        } catch (Exception e) { return new JSONArray(); }
    }

    public static synchronized void saveArray(File f, JSONArray a) {
        try {
            File tmp = new File(f.getParentFile(), f.getName() + ".tmp");
            FileOutputStream fos = new FileOutputStream(tmp);
            fos.write(a.toString(2).getBytes("UTF-8"));
            fos.flush();
            fos.close();
            tmp.renameTo(f);
        } catch (Exception ignored) {}
    }

    public static synchronized JSONArray loadProfiles(Context c) {
        JSONArray raw = loadArray(new File(getDbRoot(c), "profiles.json"));
        JSONArray clean = new JSONArray();
        Set<String> seenIds = new HashSet<>();
        for (int i = 0; i < raw.length(); i++) {
            JSONObject o = raw.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id", "").trim();
            if (id.isEmpty()) {
                id = "AV1_" + System.currentTimeMillis() + "_" + i;
                try { o.put("id", id); } catch (Exception ignored) {}
            }
            if (!seenIds.contains(id)) {
                seenIds.add(id);
                clean.put(o);
            }
        }
        return clean;
    }

    public static synchronized void saveProfiles(Context c, JSONArray a) {
        JSONArray clean = new JSONArray();
        Set<String> seenIds = new HashSet<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("id", "");
            if (!id.isEmpty() && !seenIds.contains(id)) {
                seenIds.add(id);
                clean.put(o);
            }
        }
        saveArray(new File(getDbRoot(c), "profiles.json"), clean);
    }

    public static synchronized JSONArray loadTrash(Context c) { return loadArray(new File(getDbRoot(c), "trash.json")); }
    public static synchronized void saveTrash(Context c, JSONArray a) { saveArray(new File(getDbRoot(c), "trash.json"), a); }

    public static synchronized List<String> loadFolders(Context c) {
        List<String> out = new ArrayList<>();
        JSONArray a = loadArray(new File(getDbRoot(c), "folders.json"));
        if (a.length() == 0) {
            out.add("All"); out.add("X Main"); out.add("X Warmup"); out.add("X Ads");
            saveFolders(c, out);
            return out;
        }
        for (int i = 0; i < a.length(); i++) {
            String s = a.optString(i, "").trim();
            if (!s.isEmpty() && !out.contains(s)) out.add(s);
        }
        if (!out.contains("All")) out.add(0, "All");
        return out;
    }

    public static synchronized void saveFolders(Context c, List<String> list) {
        JSONArray a = new JSONArray();
        for (String s : list) if (s != null && !s.trim().isEmpty()) a.put(s.trim());
        saveArray(new File(getDbRoot(c), "folders.json"), a);
    }

    public static JSONArray loadTop10Sites(Context c) {
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(c.getAssets().open("x_config_v4.json"), "UTF-8"));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = br.readLine()) != null) sb.append(l);
            br.close();
            JSONArray a = new JSONObject(sb.toString()).optJSONArray("top_10_sites");
            if (a != null && a.length() > 0) return a;
        } catch (Exception ignored) {}
        return new JSONArray();
    }

    public static synchronized JSONArray loadBookmarklets(Context c) {
        File f = new File(getDbRoot(c), "bookmarklets.json");
        JSONArray a = loadArray(f);
        if (a.length() == 0) {
            try {
                a.put(new JSONObject().put("name", "🎬 X Video Card Post (Highlighted)").put("code", "if(window.__b40Card)window.__b40Card.open();"));
                a.put(new JSONObject().put("name", "🔑 1-Tap auth_token Login").put("code", "(()=>{let t=prompt('auth_token দাও:');if(!t)return;t=t.replace(/auth_token=/i,'').replace(/;/g,'').trim();document.cookie='auth_token='+t+'; domain=.x.com; path=/; max-age=31536000; Secure';location.href='https://x.com/home';})();"));
                a.put(new JSONObject().put("name", "🔍 Page Card URI X-Ray").put("code", "(()=>{let m=[...new Set((document.body.innerHTML.match(/card:\\/\\/\\d{15,22}/g)||[]))];alert(m.length?m.join('\\n'):'0 cards found');})();"));
                a.put(new JSONObject().put("name", "🧹 Hide X Signup Popup").put("code", "document.querySelectorAll('[data-testid=\"sheetDialog\"]').forEach(e=>e.style.display='none');"));
                saveArray(f, a);
            } catch (Exception ignored) {}
        }
        return a;
    }

    public static synchronized void saveBookmarklets(Context c, JSONArray a) { saveArray(new File(getDbRoot(c), "bookmarklets.json"), a); }

    public static JSONObject createNewProfile(Context c, int serial, String folder) {
        String id = "AV1_" + System.currentTimeMillis() + "_" + serial + "_" + new Random().nextInt(99999);
        JSONObject fp = FingerprintMatrixEngine.buildDeterministicIdentity(id);
        JSONObject persona = OfflineSpintaxEngine.buildPersonaBySeed(c, Math.abs(id.hashCode()) * 7919L + serial);
        JSONObject p = new JSONObject();
        try {
            p.put("id", id);
            p.put("serial", serial);
            p.put("name", "ANTI-V2 #" + serial);
            p.put("folder", (folder == null || folder.isEmpty() || "All".equals(folder)) ? "X Main" : folder);
            p.put("x_user", ""); p.put("x_pass", ""); p.put("x_email", "");
            p.put("auth_token", ""); p.put("cookies_header", "");
            p.put("x_status", "NEW");
            p.put("start_url", ConfigStore.getDefaultStartUrl(c));
            p.put("zoom_pct", ConfigStore.getDefaultZoom(c));
            p.put("ua", fp.optString("ua"));
            p.put("device_name", fp.optString("device_name"));
            p.put("chrome", fp.optString("chrome"));
            p.put("fp_code", fp.optString("fp_code"));
            p.put("canvas_hash", fp.optString("canvas_hash"));
            p.put("persona_code", persona.optString("persona_code"));
            p.put("persona_summary", persona.optString("full_name") + " (" + persona.optString("niche") + ")");
            p.put("note", "");
            p.put("created_at", bdTime());
            p.put("last_opened", "");
        } catch (Exception ignored) {}
        return p;
    }

    public static int getNextSerial(JSONArray profiles, JSONArray trash) {
        int max = 0;
        for (int i = 0; i < profiles.length(); i++) max = Math.max(max, profiles.optJSONObject(i).optInt("serial", 0));
        for (int i = 0; i < trash.length(); i++) max = Math.max(max, trash.optJSONObject(i).optInt("serial", 0));
        return max + 1;
    }

    public static synchronized String organizeScoped(Context c, String targetFolder, Set<String> onlyIds, String mode, String renamePrefix) {
        JSONArray all = loadProfiles(c);
        JSONArray trashArr = loadTrash(c);
        List<JSONObject> scoped = new ArrayList<>();
        List<JSONObject> untouched = new ArrayList<>();

        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            boolean inFolder = "All".equals(targetFolder) || targetFolder.equals(o.optString("folder", "X Main"));
            boolean inSel = (onlyIds == null || onlyIds.isEmpty()) || onlyIds.contains(o.optString("id"));
            if (inFolder && inSel) scoped.add(o);
            else untouched.add(o);
        }

        if (scoped.isEmpty()) return "⚠️ এই ফোল্ডারে অর্গানাইজ করার মতো প্রোফাইল নেই!";

        int movedTrash = 0;
        try {
            if ("SORT_STATUS".equals(mode)) {
                Collections.sort(scoped, (a, b) -> statusRank(a.optString("x_status")) - statusRank(b.optString("x_status")));
                for (int i = 0; i < scoped.size(); i++) scoped.get(i).put("serial", i + 1);
            } else if ("RENUMBER".equals(mode)) {
                for (int i = 0; i < scoped.size(); i++) {
                    JSONObject o = scoped.get(i);
                    o.put("serial", i + 1);
                    String nm = o.optString("name", "");
                    if (nm.startsWith("ANTI-V2 ") || nm.isEmpty()) o.put("name", "ANTI-V2 #" + (i + 1));
                }
            } else if ("PIN_LIVE".equals(mode)) {
                for (JSONObject o : scoped) o.put("pinned", "LIVE".equals(o.optString("x_status")));
            } else if ("DEDUP".equals(mode)) {
                Set<String> seenTok = new HashSet<>();
                Set<String> seenUsr = new HashSet<>();
                List<JSONObject> unique = new ArrayList<>();
                for (JSONObject o : scoped) {
                    String tk = o.optString("auth_token", "").trim();
                    String us = o.optString("x_user", "").trim().toLowerCase();
                    boolean dup = (!tk.isEmpty() && seenTok.contains(tk)) || (!us.isEmpty() && seenUsr.contains(us));
                    if (dup) { trashArr.put(o); movedTrash++; }
                    else {
                        if (!tk.isEmpty()) seenTok.add(tk);
                        if (!us.isEmpty()) seenUsr.add(us);
                        unique.add(o);
                    }
                }
                scoped = unique;
                saveTrash(c, trashArr);
            } else if ("RENAME_PREFIX".equals(mode)) {
                String pfx = (renamePrefix == null || renamePrefix.trim().isEmpty()) ? targetFolder : renamePrefix.trim();
                for (int i = 0; i < scoped.size(); i++) {
                    scoped.get(i).put("serial", i + 1);
                    scoped.get(i).put("name", pfx + " #" + (i + 1));
                }
            } else if ("TRASH_DEAD".equals(mode)) {
                List<JSONObject> alive = new ArrayList<>();
                for (JSONObject o : scoped) {
                    String st = o.optString("x_status", "NEW");
                    if ("SUSPENDED".equals(st) || "DEAD".equals(st)) { trashArr.put(o); movedTrash++; }
                    else alive.add(o);
                }
                scoped = alive;
                saveTrash(c, trashArr);
            }
        } catch (Exception ignored) {}

        JSONArray merged = new JSONArray();
        for (JSONObject o : untouched) merged.put(o);
        for (JSONObject o : scoped) merged.put(o);
        saveProfiles(c, merged);

        if (movedTrash > 0) return "✅ [" + targetFolder + "] অর্গানাইজ সম্পন্ন — " + movedTrash + "টি Trash-এ সরানো হয়েছে!";
        return "✅ [" + targetFolder + "] ফোল্ডারের " + scoped.size() + "টি প্রোফাইল সুন্দরভাবে অর্গানাইজ হয়েছে!";
    }

    private static int statusRank(String st) {
        if ("LIVE".equals(st)) return 0;
        if ("NEW".equals(st) || "CHECK".equals(st)) return 1;
        return 2;
    }

    public static synchronized int bulkImportRawText(Context c, String rawText, String targetFolder) {
        if (rawText == null || rawText.trim().isEmpty()) return 0;
        JSONArray profs = loadProfiles(c);
        JSONArray trash = loadTrash(c);
        int serial = getNextSerial(profs, trash);
        int added = 0;
        String trimmed = rawText.trim();

        try {
            if (trimmed.startsWith("[")) {
                JSONArray arr = new JSONArray(trimmed);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject item = arr.optJSONObject(i);
                    if (item == null) continue;
                    if (item.has("name") && item.has("value") && !item.has("auth_token")) {
                        JSONObject p = createNewProfile(c, serial++, targetFolder);
                        CredentialParser.applyToProfile(p, CredentialParser.parseLine(trimmed));
                        profs.put(p);
                        added++;
                        break;
                    } else {
                        JSONObject p = createNewProfile(c, serial++, targetFolder);
                        if (!item.optString("name").isEmpty()) p.put("name", item.optString("name"));
                        if (!item.optString("x_user").isEmpty()) p.put("x_user", item.optString("x_user"));
                        if (!item.optString("user").isEmpty()) p.put("x_user", item.optString("user"));
                        if (!item.optString("x_pass").isEmpty()) p.put("x_pass", item.optString("x_pass"));
                        if (!item.optString("pass").isEmpty()) p.put("x_pass", item.optString("pass"));
                        if (!item.optString("x_email").isEmpty()) p.put("x_email", item.optString("x_email"));
                        if (!item.optString("auth_token").isEmpty()) {
                            p.put("auth_token", item.optString("auth_token"));
                            p.put("cookies_header", "auth_token=" + item.optString("auth_token") + ";");
                        }
                        if (!item.optString("cookies_header").isEmpty()) p.put("cookies_header", item.optString("cookies_header"));
                        if (!item.optString("cookies").isEmpty()) p.put("cookies_header", item.optString("cookies"));
                        if (!item.optString("note").isEmpty()) p.put("note", item.optString("note"));
                        profs.put(p);
                        added++;
                    }
                }
            } else {
                for (String line : trimmed.split("\\r?\\n")) {
                    String ln = line.trim();
                    if (ln.isEmpty() || ln.startsWith("#")) continue;
                    CredentialParser.Parsed parsed = CredentialParser.parseLine(ln);
                    if (parsed.user.isEmpty() && parsed.authToken.isEmpty() && parsed.cookieHeader.isEmpty()) continue;
                    JSONObject p = createNewProfile(c, serial++, targetFolder);
                    CredentialParser.applyToProfile(p, parsed);
                    if (!parsed.user.isEmpty()) p.put("name", "@" + parsed.user);
                    profs.put(p);
                    added++;
                }
            }
            if (added > 0) saveProfiles(c, profs);
        } catch (Exception ignored) {}
        return added;
    }

    public static synchronized void updateProfileFields(Context c, String id, JSONObject fields) {
        if (id == null || id.isEmpty() || fields == null) return;
        try {
            JSONArray a = loadProfiles(c);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (id.equals(o.optString("id"))) {
                    Iterator<String> it = fields.keys();
                    while (it.hasNext()) { String k = it.next(); o.put(k, fields.get(k)); }
                    a.put(i, o);
                    saveProfiles(c, a);
                    return;
                }
            }
        } catch (Exception ignored) {}
    }

    public static void updateProfileField(Context c, String id, String key, String val) {
        try { updateProfileFields(c, id, new JSONObject().put(key, val)); } catch (Exception ignored) {}
    }

    public static String exportMultiFormat(List<JSONObject> list, String fmt) {
        if ("JSON".equals(fmt)) {
            JSONArray a = new JSONArray();
            for (JSONObject o : list) a.put(o);
            try { return a.toString(2); } catch (Exception e) { return a.toString(); }
        }
        StringBuilder sb = new StringBuilder();
        for (JSONObject o : list) {
            String u = o.optString("x_user", ""), pw = o.optString("x_pass", ""), tok = o.optString("auth_token", "");
            String hdr = o.optString("cookies_header", "");
            if ("TOKEN".equals(fmt)) {
                if (!tok.isEmpty()) sb.append("auth_token=").append(tok).append(";\n");
            } else if ("RAW_TOKEN".equals(fmt)) {
                if (!tok.isEmpty()) sb.append(tok).append("\n");
            } else if ("COOKIE_HEADER".equals(fmt)) {
                if (!hdr.isEmpty()) sb.append(hdr).append("\n");
                else if (!tok.isEmpty()) sb.append("auth_token=").append(tok).append(";\n");
            } else {
                if (!tok.isEmpty() || !u.isEmpty()) sb.append(u).append(":").append(pw).append(":").append(tok).append("\n");
            }
        }
        return sb.toString().trim();
    }

    public static File exportCsvToDownloads(Context c, List<JSONObject> list) throws Exception {
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Anti_V2_Exports");
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, "AntiV1_Profiles_" + System.currentTimeMillis() + ".csv");
        StringBuilder sb = new StringBuilder("Name,Folder,Status,Username,Password,Email,AuthToken,CookiesHeader,Created,LastRun,Device,FPCode,PersonaCode\n");
        for (JSONObject o : list) {
            sb.append(esc(o.optString("name"))).append(",").append(esc(o.optString("folder"))).append(",")
              .append(esc(o.optString("x_status"))).append(",").append(esc(o.optString("x_user"))).append(",")
              .append(esc(o.optString("x_pass"))).append(",").append(esc(o.optString("x_email"))).append(",")
              .append(esc(o.optString("auth_token"))).append(",").append(esc(o.optString("cookies_header"))).append(",")
              .append(esc(o.optString("created_at"))).append(",").append(esc(o.optString("last_opened"))).append(",")
              .append(esc(o.optString("device_name"))).append(",").append(esc(o.optString("fp_code"))).append(",")
              .append(esc(o.optString("persona_code"))).append("\n");
        }
        FileOutputStream fos = new FileOutputStream(out);
        fos.write(sb.toString().getBytes("UTF-8"));
        fos.close();
        return out;
    }

    private static String esc(String s) { return s == null ? "\"\"" : "\"" + s.replace("\"", "\"\"").replace("\n", " ") + "\""; }
}
