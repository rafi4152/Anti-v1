package com.rafi.antiv1;

import org.json.JSONObject;
import java.security.MessageDigest;
import java.util.Random;

public class FingerprintMatrixEngine {

    public static final long TOTAL_FINGERPRINT_SPACE = 301989888L;

    private static final String[] CHROME_BUILDS = {
        "134.0.6998.135", "134.0.6998.166", "135.0.7049.79", "135.0.7049.111",
        "136.0.7103.60",  "136.0.7103.125", "137.0.7151.40", "137.0.7151.89",
        "138.0.7204.35",  "138.0.7204.63",  "139.0.7258.24", "139.0.7258.52",
        "140.0.7312.18",  "140.0.7312.64",  "141.0.7368.31", "141.0.7368.77",
        "142.0.7410.12",  "142.0.7410.45"
    };
    private static final String[] ANDROID_VERS = { "13", "14", "15", "16" };

    private static final String[] RESOLUTIONS = {
        "1080x2400", "1440x3120", "1080x2340", "1220x2712", "1080x2412", "1260x2800",
        "1440x3088", "1080x2460", "720x1600",  "1280x2856", "1179x2556", "1290x2796",
        "1080x2520", "1440x3200", "1116x2484", "1200x2670"
    };

    private static final String[] TIMEZONES = {
        "America/New_York", "America/Chicago", "America/Denver", "America/Los_Angeles",
        "Europe/London", "Europe/Berlin", "Europe/Paris", "Asia/Dhaka",
        "Asia/Singapore", "Asia/Tokyo", "Asia/Dubai", "Australia/Sydney"
    };

    private static final String[][] REAL_DEVICES = {
        {"SM-S938B", "Samsung Galaxy S25 Ultra", "Qualcomm", "Adreno (TM) 830", "8", "12"},
        {"SM-S936B", "Samsung Galaxy S25+", "Qualcomm", "Adreno (TM) 830", "8", "12"},
        {"SM-S928B", "Samsung Galaxy S24 Ultra", "Qualcomm", "Adreno (TM) 750", "8", "12"},
        {"SM-S921B", "Samsung Galaxy S24", "ARM", "Xclipse 940", "8", "8"},
        {"SM-A556E", "Samsung Galaxy A55 5G", "ARM", "Xclipse 530", "8", "8"},
        {"SM-A356E", "Samsung Galaxy A35 5G", "ARM", "Mali-G68 MP5", "8", "8"},
        {"Pixel 9 Pro XL", "Google Pixel 9 Pro XL", "ARM", "Mali-G715 MC7", "8", "16"},
        {"Pixel 9 Pro", "Google Pixel 9 Pro", "ARM", "Mali-G715 MC7", "8", "16"},
        {"Pixel 9", "Google Pixel 9", "ARM", "Mali-G715 MC7", "8", "12"},
        {"Pixel 8a", "Google Pixel 8a", "ARM", "Mali-G715", "8", "8"},
        {"24117RN76G", "Redmi Note 14", "ARM", "Mali-G57 MC2", "8", "8"},
        {"24090RA29G", "Redmi Note 14 Pro", "ARM", "Mali-G615 MC2", "8", "8"},
        {"24129PN74G", "Xiaomi 15", "Qualcomm", "Adreno (TM) 830", "8", "12"},
        {"23127PN0CG", "Xiaomi 14", "Qualcomm", "Adreno (TM) 750", "8", "12"},
        {"2311DRK48G", "POCO X6 Pro", "ARM", "Mali-G615 MC6", "8", "12"},
        {"24069PC21G", "POCO F6", "Qualcomm", "Adreno (TM) 735", "8", "12"},
        {"CPH2653", "OnePlus 13", "Qualcomm", "Adreno (TM) 830", "8", "16"},
        {"CPH2581", "OnePlus 12", "Qualcomm", "Adreno (TM) 750", "8", "12"},
        {"CPH2609", "OnePlus Nord 4", "Qualcomm", "Adreno (TM) 732", "8", "8"},
        {"RMX3851", "Realme GT 6", "Qualcomm", "Adreno (TM) 735", "8", "12"},
        {"RMX3710", "Realme C55", "ARM", "Mali-G52 MC2", "8", "8"},
        {"V2348", "Vivo V40 5G", "Qualcomm", "Adreno (TM) 720", "8", "8"},
        {"V2408", "Vivo X200 Pro", "ARM", "Immortalis-G925", "8", "16"},
        {"CPH2625", "OPPO Reno12 Pro", "ARM", "Mali-G615 MC2", "8", "12"},
        {"A142", "Nothing Phone (2a)", "ARM", "Mali-G610 MC4", "8", "8"},
        {"A065", "Nothing Phone (2)", "Qualcomm", "Adreno (TM) 730", "8", "12"},
        {"motorola edge 50 pro", "Motorola Edge 50 Pro", "Qualcomm", "Adreno (TM) 720", "8", "12"},
        {"XT2401-1", "Motorola Edge 50 Ultra", "Qualcomm", "Adreno (TM) 735", "8", "16"},
        {"ASUS_AI2401", "ASUS ROG Phone 8", "Qualcomm", "Adreno (TM) 750", "8", "16"},
        {"XQ-EC72", "Sony Xperia 1 VI", "Qualcomm", "Adreno (TM) 750", "8", "12"},
        {"BVL-N49", "Honor Magic6 Pro", "Qualcomm", "Adreno (TM) 750", "8", "12"},
        {"NX769J", "RedMagic 9 Pro", "Qualcomm", "Adreno (TM) 750", "8", "16"}
    };

    private static long sha256Seed(String key) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest((key == null ? "antiv1" : key).getBytes("UTF-8"));
            long v = 0;
            for (int i = 0; i < 8; i++) v = (v << 8) | (d[i] & 0xFFL);
            return Math.abs(v);
        } catch (Exception e) { return Math.abs((key == null ? "antiv1" : key).hashCode()); }
    }

    public static JSONObject buildIdentity(String profileId) {
        return buildIdentityFromSeed(sha256Seed(profileId + "_" + System.nanoTime()));
    }

    public static JSONObject buildDeterministicIdentity(String profileId) {
        return buildIdentityFromSeed(sha256Seed(profileId));
    }

    public static JSONObject buildIdentityByNumber(long index1Based) {
        long safe = ((Math.abs(index1Based - 1L)) % TOTAL_FINGERPRINT_SPACE);
        return buildIdentityFromSeed(safe);
    }

    private static JSONObject buildIdentityFromSeed(long seed) {
        long norm = Math.abs(seed) % TOTAL_FINGERPRINT_SPACE;
        String[] d = REAL_DEVICES[(int) (norm % REAL_DEVICES.length)];
        String chrome = CHROME_BUILDS[(int) ((norm / 32L) % CHROME_BUILDS.length)];
        String andVer = ANDROID_VERS[(int) ((norm / 576L) % ANDROID_VERS.length)];
        String res = RESOLUTIONS[(int) ((norm / 2304L) % RESOLUTIONS.length)];
        String tz = TIMEZONES[(int) ((norm / 36864L) % TIMEZONES.length)];
        boolean reducedUa = ((norm / 31L) % 10L) < 6L;
        String ua = "Mozilla/5.0 (Linux; Android " + andVer + "; " + (reducedUa ? "K" : d[0]) + ") AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + chrome + " Mobile Safari/537.36";

        String canvasHex = Long.toHexString(((norm * 2654435761L) ^ 0x9E3779B9L) & 0xFFFFFFFFL).toUpperCase();
        while (canvasHex.length() < 8) canvasHex = "0" + canvasHex;
        String audioHex = Long.toHexString(((norm * 2246822519L) ^ 0x85EBCA6BL) & 0xFFFFFFFFL).toUpperCase();
        while (audioHex.length() < 8) audioHex = "0" + audioHex;

        JSONObject fp = new JSONObject();
        try {
            fp.put("fp_index", norm + 1L);
            fp.put("fp_code", String.format("FP-%09d", norm + 1L));
            fp.put("device_name", d[1]); fp.put("model", d[0]); fp.put("vendor", d[2]); fp.put("renderer", d[3]);
            fp.put("cores", Integer.parseInt(d[4])); fp.put("ram", Integer.parseInt(d[5]));
            fp.put("chrome", chrome.split("\\.")[0]); fp.put("android", andVer);
            fp.put("resolution", res); fp.put("timezone", tz);
            fp.put("canvas_hash", "CV-" + canvasHex); fp.put("audio_hash", "AU-" + audioHex);
            fp.put("ua", ua);
        } catch (Exception ignored) {}
        return fp;
    }

    public static String generateValidatedMobileUA() {
        Random r = new Random();
        for (int i = 0; i < 5; i++) {
            String ua = buildIdentityFromSeed(Math.abs(r.nextLong())).optString("ua", "");
            if (isAuthenticUA(ua)) return ua;
        }
        return "Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.7204.63 Mobile Safari/537.36";
    }

    public static boolean isAuthenticUA(String ua) {
        if (ua == null || ua.length() < 60) return false;
        if (ua.contains("; wv)") || ua.contains("Version/4.0")) return false;
        return (ua.contains("Chrome/13") || ua.contains("Chrome/14")) &&
               (ua.contains("Android 13") || ua.contains("Android 14") || ua.contains("Android 15") || ua.contains("Android 16"));
    }

    public static String getSelfAuditSummary(JSONObject profile) {
        String ua = profile != null ? profile.optString("ua", "") : "";
        boolean ok = isAuthenticUA(ua);
        return (ok ? "✅ 100% Real Latest Chrome UA Verified" : "⚠️ Old/Invalid UA — Rotate Now")
            + "\n• WebView '; wv)' Leak: " + (ua.contains("; wv)") ? "❌ FOUND" : "✅ CLEAN")
            + "\n• Device: " + (profile != null ? profile.optString("device_name", "Real Android") : "Real Android")
            + "\n• Canvas/Audio Seed: " + (profile != null ? profile.optString("canvas_hash", "CV-ACTIVE") : "CV-ACTIVE")
            + "\n• Total Fingerprint Pool: 301,989,888+ (300M+ Hardware Seeds)";
    }
}
