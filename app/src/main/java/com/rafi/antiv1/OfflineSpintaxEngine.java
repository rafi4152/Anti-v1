package com.rafi.antiv1;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OfflineSpintaxEngine {
    public static final long TOTAL_PERSONA_SPACE = 256000000L;
    public static final String[] LANG_CODES = new String[]{"MIX", "EN", "ES", "AR", "FR", "DE", "JP"};
    public static final String[] LANG_LABELS = new String[]{
        "🌐 Auto Mix (Top Tier)", "🇺🇸 English (US/UK)", "🇪🇸 Español (Spain/LatAm)",
        "🇸🇦 العربية (Arabic)", "🇫🇷 Français (France)", "🇩🇪 Deutsch (Germany)", "🇯🇵 日本語 (Japan)"
    };

    private static JSONObject CACHED = null;
    private static final Pattern SPIN_PAT = Pattern.compile("\\{([^{}]+)\\}");

    private static final String[][] FN = {
        {"Liam","Noah","Maya","Chloe","Aria","Ethan","Ruby","Owen","Sofia","Lucas","Hannah","Elena"},
        {"Mateo","Sofia","Lucia","Diego","Camila","Valeria","Hugo","Alba","Daniel","Paula","Leo","Nora"},
        {"Tariq","Zayed","Layla","Noor","Karim","Salma","Rami","Yara","Omar","Lina","Sami","Huda"},
        {"Lucas","Chloe","Louis","Emma","Gabriel","Ines","Jules","Jade","Hugo","Lina","Theo","Eva"},
        {"Lukas","Mia","Jonas","Hannah","Felix","Clara","Leon","Lina","Paul","Lea","Noah","Anna"},
        {"Ren","Yui","Haruto","Hina","Sora","Mio","Kaito","Aoi","Riku","Mei","Yuto","Sakura"}
    };
    private static final String[][] LN = {
        {"Brooks","Hayes","Reed","Parker","Gray","Ward","Carter","Morgan","Bennett","Foster"},
        {"Vega","Silva","Morales","Castro","Rojas","Navarro","Ortiz","Ruiz","Mendoza","Cruz"},
        {"Mansour","Haddad","Nasser","Farah","Khoury","Saleh","Karam","Nabil","Zein","Aziz"},
        {"Moreau","Laurent","Lefevre","Mercier","Blanc","Faure","Girard","Roux","Fontaine","Robin"},
        {"Weber","Keller","Fischer","Wagner","Bauer","Richter","Klein","Wolf","Braun","Hofmann"},
        {"Sato","Tanaka","Watanabe","Kobayashi","Kato","Yamada","Sasaki","Mori","Ikeda","Abe"}
    };
    private static final String[][] BIOS = {
        {"Visual curator & late-night cinema fan ✨ | Links below","Chasing quiet mornings, sharp design & black coffee ☕","Sharing high-signal clips & aesthetic frames 🎬"},
        {"Arte visual, café y momentos reales ✨ | Enlace abajo","Diseño minimalista y vibras nocturnas 🌙","Compartiendo clips y buenas historias 🎬"},
        {"تصميم بصري ولحظات هادئة ✨ | الرابط بالأسفل","محتوى يومي وإبداع بلا حدود 🌙","أفكار سريعة وإلهام يومي ☕"},
        {"Esthétique, cinéma et café noir ☕ | Lien en bio","Création visuelle et découvertes quotidiennes ✨","Instants choisis & design moderne 🎬"},
        {"Minimalismus, Tech & gute Ästhetik ✨","Tägliche Inspiration & visuelle Ideen 🎬","Nachtmensch • Design & Kultur ☕"},
        {"ミニマルな日常とビジュアル記録 ✨","夜のドライブとデザインが好き 🌙","お気に入りのクリップを毎日シェア 🎬"}
    };
    private static final String[] CITIES = {"New York, USA","Madrid, Spain","Dubai, UAE","Paris, France","Berlin, Germany","Tokyo, Japan"};

    private static JSONObject loadDb(Context c) {
        if (CACHED != null) return CACHED;
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(c.getAssets().open("offline_spintax_v4.json"), "UTF-8"));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = br.readLine()) != null) sb.append(l);
            br.close();
            CACHED = new JSONObject(sb.toString());
            return CACHED;
        } catch (Exception e) { return new JSONObject(); }
    }

    public static String spin(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        Random r = new Random();
        String cur = raw;
        for (int pass = 0; pass < 5; pass++) {
            Matcher m = SPIN_PAT.matcher(cur);
            if (!m.find()) break;
            StringBuffer sb = new StringBuffer();
            m.reset();
            while (m.find()) {
                String[] parts = m.group(1).split("\\|");
                m.appendReplacement(sb, Matcher.quoteReplacement(parts[r.nextInt(parts.length)]));
            }
            m.appendTail(sb);
            cur = sb.toString();
        }
        return cur;
    }

    public static String genViralHook(Context c) {
        JSONArray a = loadDb(c).optJSONArray("hooks");
        if (a != null && a.length() > 0) return spin(a.optString(new Random().nextInt(a.length())));
        return spin("{Wait till the end|Watch this closely} {🔥|⚡} 👇");
    }

    public static String genViralReply(Context c) {
        JSONArray a = loadDb(c).optJSONArray("replies");
        if (a != null && a.length() > 0) return spin(a.optString(new Random().nextInt(a.length())));
        return spin("{Full link right here|Check the full clip here} {👇|🔥}");
    }

    public static JSONObject buildPersonaBySeed(Context c, long seed) {
        return buildPersonaBySeed(c, seed, c != null ? ConfigStore.getPersonaLang(c) : "MIX");
    }

    public static JSONObject buildPersonaBySeed(Context c, long seed, String langPref) {
        long norm = Math.abs(seed) % TOTAL_PERSONA_SPACE;
        int li;
        if ("EN".equalsIgnoreCase(langPref)) li = 0;
        else if ("ES".equalsIgnoreCase(langPref)) li = 1;
        else if ("AR".equalsIgnoreCase(langPref)) li = 2;
        else if ("FR".equalsIgnoreCase(langPref)) li = 3;
        else if ("DE".equalsIgnoreCase(langPref)) li = 4;
        else if ("JP".equalsIgnoreCase(langPref)) li = 5;
        else li = (int) (norm % 6L);

        String f = FN[li][(int) ((norm / 7L) % FN[li].length)];
        String l = LN[li][(int) ((norm / 89L) % LN[li].length)];
        String bio = BIOS[li][(int) ((norm / 13L) % BIOS[li].length)];
        String city = CITIES[li];
        String langTag = LANG_CODES[li + 1];

        // Short, clean realistic @username with _ (X allows letters, digits, _)
        long suffix = (norm % 899L) + 10L;
        String baseF = f.toLowerCase().replaceAll("[^a-z]", "");
        String baseL = l.toLowerCase().replaceAll("[^a-z]", "");
        String user = baseF.substring(0, Math.min(5, baseF.length())) + "_" + baseL.substring(0, Math.min(3, baseL.length())) + suffix;
        if (user.length() > 13) user = user.substring(0, 13);

        String pass = f.substring(0, Math.min(2, f.length())) + "#" + (100000 + (norm % 899999L)) + l.substring(0, Math.min(2, l.length())).toLowerCase() + "!";
        String[] months = {"Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"};
        String dob = months[(int) (norm % 12)] + " " + (1 + (int) ((norm / 12L) % 27)) + ", " + (1993 + (int) ((norm / 324L) % 10));

        JSONObject p = new JSONObject();
        try {
            p.put("persona_index", norm + 1L);
            p.put("persona_code", String.format("PR-%09d", norm + 1L));
            p.put("lang", langTag);
            p.put("full_name", f + " " + l);
            p.put("username", user);
            p.put("password", pass);
            p.put("dob", dob);
            p.put("niche", "Editorial & Visual Creator (" + langTag + ")");
            p.put("city", city);
            p.put("bio", bio);
            p.put("website", "https://linktr.ee/" + user);
        } catch (Exception ignored) {}
        return p;
    }

    public static String genOfflineIdentitySummary(Context c) {
        JSONObject p = buildPersonaBySeed(c, Math.abs(new Random().nextLong()));
        return "🧬 Persona ID: " + p.optString("persona_code") + " (" + p.optString("lang") + ")"
             + "\n👤 Name: " + p.optString("full_name")
             + "\n🔗 User: @" + p.optString("username")
             + "\n🔐 Pass: " + p.optString("password")
             + "\n🌍 City: " + p.optString("city")
             + "\n📅 DOB: " + p.optString("dob")
             + "\n📝 Bio: " + p.optString("bio")
             + "\n🔗 Web: " + p.optString("website");
    }
}
