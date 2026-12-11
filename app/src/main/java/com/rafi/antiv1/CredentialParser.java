package com.rafi.antiv1;

import org.json.JSONObject;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CredentialParser {

    public static class Parsed {
        public String user = "";
        public String pass = "";
        public String email = "";
        public String authToken = "";
        public String ct0 = "";
        public String cookieHeader = "";
    }

    private static final Pattern AUTH_KV = Pattern.compile("auth_token=([A-Za-z0-9_-]{24,80})");
    private static final Pattern CT0_KV  = Pattern.compile("ct0=([A-Za-z0-9_-]{24,200})");
    private static final Pattern HEX_TOK = Pattern.compile("\\b([a-fA-F0-9]{32,48})\\b");

    // Supports 10+ Formats:
    // 1. user:pass:auth_token
    // 2. user:pass:email:auth_token
    // 3. auth_token:user:pass
    // 4. user|pass|auth_token (Pipe)
    // 5. user\tpass\tauth_token (Tab / Excel)
    // 6. user,pass,auth_token (CSV)
    // 7. auth_token=xxx; ct0=yyy; (Cookie Header)
    // 8. Raw 40-char auth_token
    // 9. Netscape cookies.txt
    // 10. EditThisCookie / Cookie-Editor JSON Array
    public static Parsed parseLine(String raw) {
        Parsed out = new Parsed();
        if (raw == null || raw.trim().isEmpty()) return out;
        String s = raw.trim();

        // Format 10: JSON Cookie Array
        if (s.startsWith("[")) {
            out.cookieHeader = s;
            Matcher m = Pattern.compile("\"name\"\\s*:\\s*\"auth_token\"[^}]*\"value\"\\s*:\\s*\"([^\"]+)\"").matcher(s);
            if (m.find()) out.authToken = m.group(1).trim();
            Matcher mc = Pattern.compile("\"name\"\\s*:\\s*\"ct0\"[^}]*\"value\"\\s*:\\s*\"([^\"]+)\"").matcher(s);
            if (mc.find()) out.ct0 = mc.group(1).trim();
            return out;
        }

        // Format 9: Netscape cookies.txt
        if (s.contains("\t") && s.split("\t").length >= 7) {
            String[] cols = s.split("\t");
            if ("auth_token".equals(cols[5].trim())) {
                out.authToken = cols[6].trim();
                out.cookieHeader = "auth_token=" + out.authToken + ";";
                return out;
            }
        }

        // Format 7: Key-Value Cookie Header (auth_token=...; ct0=...;)
        Matcher mkv = AUTH_KV.matcher(s);
        if (mkv.find()) {
            out.authToken = mkv.group(1).trim();
            Matcher mct = CT0_KV.matcher(s);
            if (mct.find()) out.ct0 = mct.group(1).trim();
            out.cookieHeader = s.endsWith(";") ? s : (s + ";");
            return out;
        }

        // Formats 1, 2, 3, 4, 5, 6: Delimited Combos (:, |, \t, ,)
        if (s.contains(":") || s.contains("|") || s.contains("\t") || (s.contains(",") && !s.contains(" "))) {
            String[] parts = s.split("[:|\\t,]+");
            if (parts.length == 3) {
                String p0 = parts[0].trim().replace("@", "");
                String p1 = parts[1].trim();
                String p2 = parts[2].trim().replace("auth_token=", "").replace(";", "");
                // Check Format 3: token:user:pass
                if (p0.matches("^[a-fA-F0-9]{32,48}$")) {
                    out.authToken = p0;
                    out.user = p1.replace("@", "");
                    out.pass = p2;
                } else {
                    out.user = p0;
                    out.pass = p1;
                    out.authToken = p2;
                }
            } else {
                for (int i = 0; i < parts.length; i++) {
                    String p = parts[i].trim();
                    if (p.isEmpty()) continue;
                    if (p.contains("@") && p.contains(".") && out.email.isEmpty()) out.email = p;
                    else if ((p.matches("^[a-fA-F0-9]{32,48}$") || p.startsWith("auth_token=")) && out.authToken.isEmpty()) {
                        out.authToken = p.replace("auth_token=", "").replace(";", "").trim();
                    } else if (i == 0 && out.user.isEmpty()) out.user = p.replace("@", "");
                    else if (out.pass.isEmpty()) out.pass = p;
                    else if (out.authToken.isEmpty() && p.matches("^[A-Za-z0-9_-]{28,64}$")) out.authToken = p;
                }
            }
            if (!out.authToken.isEmpty()) out.cookieHeader = "auth_token=" + out.authToken + ";";
            return out;
        }

        // Format 8: Raw standalone auth_token
        String stripped = s.replace(";", "").replace("\"", "").trim();
        if (stripped.matches("^[A-Za-z0-9_-]{28,64}$")) {
            out.authToken = stripped;
            out.cookieHeader = "auth_token=" + stripped + ";";
            return out;
        }

        Matcher mh = HEX_TOK.matcher(s);
        if (mh.find()) {
            out.authToken = mh.group(1);
            out.cookieHeader = "auth_token=" + out.authToken + ";";
        }
        return out;
    }

    public static void applyToProfile(JSONObject profile, Parsed p) {
        if (profile == null || p == null) return;
        try {
            if (!p.user.isEmpty()) {
                profile.put("x_user", p.user);
                if (profile.optString("name", "").startsWith("ANTI-V2")) {
                    profile.put("name", "@" + p.user);
                }
            }
            if (!p.pass.isEmpty()) profile.put("x_pass", p.pass);
            if (!p.email.isEmpty()) profile.put("x_email", p.email);
            if (!p.authToken.isEmpty()) {
                profile.put("auth_token", p.authToken);
                String hdr = p.cookieHeader.isEmpty() ? ("auth_token=" + p.authToken + ";") : p.cookieHeader;
                if (!p.ct0.isEmpty() && !hdr.contains("ct0=")) hdr = hdr + " ct0=" + p.ct0 + ";";
                profile.put("cookies_header", hdr);
            } else if (!p.cookieHeader.isEmpty()) {
                profile.put("cookies_header", p.cookieHeader);
            }
        } catch (Exception ignored) {}
    }
}
