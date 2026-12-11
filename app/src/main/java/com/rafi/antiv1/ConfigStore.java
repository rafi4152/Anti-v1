package com.rafi.antiv1;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;

public class ConfigStore {
    private static JSONObject MEM_CACHE = null;
    private static long MEM_TS = 0L;

    private static synchronized File cfgFile(Context c) {
        return new File(ProfileDatabase.getDbRoot(c), "config_antiv2.json");
    }

    private static synchronized JSONObject load(Context c) {
        long now = System.currentTimeMillis();
        if (MEM_CACHE != null && (now - MEM_TS) < 600L) return MEM_CACHE;
        try {
            File f = cfgFile(c);
            if (!f.exists()) { MEM_CACHE = new JSONObject(); MEM_TS = now; return MEM_CACHE; }
            BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = br.readLine()) != null) sb.append(l);
            br.close();
            MEM_CACHE = new JSONObject(sb.toString());
            MEM_TS = now;
            return MEM_CACHE;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static synchronized void save(Context c, JSONObject o) {
        MEM_CACHE = o;
        MEM_TS = System.currentTimeMillis();
        try {
            File f = cfgFile(c);
            File tmp = new File(f.getParentFile(), "config_antiv2.tmp");
            FileOutputStream fos = new FileOutputStream(tmp);
            fos.write(o.toString(2).getBytes("UTF-8"));
            fos.flush();
            fos.close();
            tmp.renameTo(f);
        } catch (Exception ignored) {}
    }

    public static synchronized void resetAllOptionalToDefaults(Context c) {
        try {
            JSONObject old = load(c);
            JSONObject fresh = new JSONObject();
            if (old.has("fb_db_url")) fresh.put("fb_db_url", old.optString("fb_db_url"));
            if (old.has("fb_db_secret")) fresh.put("fb_db_secret", old.optString("fb_db_secret"));
            save(c, fresh);
        } catch (Exception ignored) {}
    }

    public static boolean getBool(Context c, String k, boolean def) { return load(c).optBoolean(k, def); }
    public static void setBool(Context c, String k, boolean v) {
        try { JSONObject o = load(c); o.put(k, v); save(c, o); } catch (Exception ignored) {}
    }

    public static int getInt(Context c, String k, int def) { return load(c).optInt(k, def); }
    public static void setInt(Context c, String k, int v) {
        try { JSONObject o = load(c); o.put(k, v); save(c, o); } catch (Exception ignored) {}
    }

    public static long getLong(Context c, String k, long def) { return load(c).optLong(k, def); }
    public static void setLong(Context c, String k, long v) {
        try { JSONObject o = load(c); o.put(k, v); save(c, o); } catch (Exception ignored) {}
    }

    public static double getDouble(Context c, String k, double def) { return load(c).optDouble(k, def); }
    public static void setDouble(Context c, String k, double v) {
        try { JSONObject o = load(c); o.put(k, v); save(c, o); } catch (Exception ignored) {}
    }

    public static String getStr(Context c, String k, String def) { return load(c).optString(k, def); }
    public static void setStr(Context c, String k, String v) {
        try { JSONObject o = load(c); o.put(k, v == null ? "" : v); save(c, o); } catch (Exception ignored) {}
    }

    private static int clampEq(int v) { return Math.max(-50, Math.min(150, v)); }

    // Core Browser & Stealth Settings
    public static boolean isMultiViewEnabled(Context c) { return getBool(c, "global_multiview", false); }
    public static void setMultiViewEnabled(Context c, boolean on) { setBool(c, "global_multiview", on); }

    public static boolean isFullMasking(Context c) { return getBool(c, "stealth_full_mask", true); }
    public static void setFullMasking(Context c, boolean on) { setBool(c, "stealth_full_mask", on); }

    public static boolean isWebRtcBlock(Context c) { return getBool(c, "stealth_webrtc_block", true); }
    public static void setWebRtcBlock(Context c, boolean on) { setBool(c, "stealth_webrtc_block", on); }

    public static boolean isCanvasNoise(Context c) { return getBool(c, "stealth_canvas_noise", false); }
    public static void setCanvasNoise(Context c, boolean on) { setBool(c, "stealth_canvas_noise", on); }

    public static boolean isAdRedirectShield(Context c) { return getBool(c, "ad_redirect_shield", true); }
    public static void setAdRedirectShield(Context c, boolean on) { setBool(c, "ad_redirect_shield", on); }

    public static boolean isGlobalScriptsEnabled(Context c) { return getBool(c, "global_scripts_on", true); }
    public static void setGlobalScriptsEnabled(Context c, boolean on) { setBool(c, "global_scripts_on", on); }

    public static boolean isAutoUserCheckEnabled(Context c) { return getBool(c, "auto_user_check", true); }
    public static void setAutoUserCheckEnabled(Context c, boolean on) { setBool(c, "auto_user_check", on); }

    // Token -> Auto Username (Default OFF as requested!)
    public static boolean isAutoFetchUserFromToken(Context c) { return getBool(c, "opt_auto_fetch_user_tok", false); }
    public static void setAutoFetchUserFromToken(Context c, boolean on) { setBool(c, "opt_auto_fetch_user_tok", on); }

    // Search Engine Switcher (0=Google, 1=DuckDuckGo, 2=Brave, 3=Bing, 4=Yandex)
    public static int getSearchEngineIndex(Context c) { return Math.abs(getInt(c, "search_engine_idx", 0)) % 5; }
    public static void setSearchEngineIndex(Context c, int idx) { setInt(c, "search_engine_idx", Math.abs(idx) % 18); }

    // Persona Language & Mature Anime Avatar Style
    public static String getPersonaLang(Context c) { return getStr(c, "persona_lang", "MIX"); }
    public static void setPersonaLang(Context c, String l) { setStr(c, "persona_lang", l); }

    public static int getAvatarStyleIdx(Context c) { return Math.abs(getInt(c, "avatar_style_idx", 0)) % 18; }
    public static void setAvatarStyleIdx(Context c, int idx) { setInt(c, "avatar_style_idx", Math.abs(idx) % 18); }
    public static int getAvatarSceneIdx(Context c) { return Math.abs(getInt(c, "avatar_scene_idx", 0)) % 5; }
    public static void setAvatarSceneIdx(Context c, int idx) { setInt(c, "avatar_scene_idx", Math.abs(idx) % 18); }
    public static boolean isAutoPersonaFillEnabled(Context c) { return getBool(c, "opt_auto_persona_fill", true); }
    public static void setAutoPersonaFillEnabled(Context c, boolean on) { setBool(c, "opt_auto_persona_fill", on); }
    public static boolean isBlockAllMedia(Context c) { return getBool(c, "opt_block_all_media", false); }
    public static void setBlockAllMedia(Context c, boolean on) { setBool(c, "opt_block_all_media", on); }
    public static boolean isAiCatAgentEnabled(Context c) { return getBool(c, "opt_ai_cat_agent", true); }
    public static void setAiCatAgentEnabled(Context c, boolean on) { setBool(c, "opt_ai_cat_agent", on); }
    public static boolean isAutoEditFallbackEnabled(Context c) { return getBool(c, "opt_auto_edit_fallback", true); }
    public static void setAutoEditFallbackEnabled(Context c, boolean on) { setBool(c, "opt_auto_edit_fallback", on); }
    public static boolean isHdBackdropEnabled(Context c) { return getBool(c, "opt_hd_backdrop", true); }
    public static void setHdBackdropEnabled(Context c, boolean on) { setBool(c, "opt_hd_backdrop", on); }
    public static String dumpRawJson(Context c) { try { return load(c).toString(2); } catch (Exception e) { return "{}"; } }
    public static boolean saveRawJson(Context c, String raw) { try { save(c, new JSONObject(raw)); return true; } catch (Exception e) { return false; } }

    // Equalizer Sliders (-50 to +150!)
    public static int getDefaultZoom(Context c) { return Math.max(60, Math.min(130, getInt(c, "global_zoom", 90))); }
    public static void setDefaultZoom(Context c, int z) { setInt(c, "global_zoom", clampEq(z)); }
    public static int getZoomEq(Context c) { return clampEq(getInt(c, "global_zoom", 90)); }

    public static String getDefaultStartUrl(Context c) { return getStr(c, "global_start_url", "https://x.com/home"); }
    public static void setDefaultStartUrl(Context c, String u) { setStr(c, "global_start_url", (u == null || u.trim().isEmpty()) ? "https://x.com/home" : u.trim()); }

    public static int getFontScaleEq(Context c) { return clampEq(getInt(c, "eq_font_scale_v2", 100)); }
    public static void setFontScaleEq(Context c, int v) { setInt(c, "eq_font_scale_v2", clampEq(v)); }
    public static int getFontScalePct(Context c) {
        int eq = getFontScaleEq(c);
        return Math.max(78, Math.min(125, 78 + Math.round(((eq + 50) / 200f) * 47f)));
    }
    public static void setFontScalePct(Context c, int v) { setFontScaleEq(c, v); }

    public static int getRadiusEq(Context c) { return clampEq(getInt(c, "eq_radius_v2", 60)); }
    public static void setRadiusEq(Context c, int v) { setInt(c, "eq_radius_v2", clampEq(v)); }
    public static int getCustomRadiusDp(Context c) {
        return Math.max(6, Math.min(30, 6 + Math.round(((getRadiusEq(c) + 50) / 200f) * 24f)));
    }
    public static void setCustomRadiusDp(Context c, int v) { setRadiusEq(c, v); }

    public static int getCustomBorderDp(Context c) { return Math.max(1, Math.min(5, getInt(c, "eq_border_dp", 2))); }
    public static void setCustomBorderDp(Context c, int v) { setInt(c, "eq_border_dp", Math.max(1, Math.min(5, v))); }

    // Moving Border Lights (-50 to +150 Speed & Intensity + 5 Modes!)
    public static int getLightSpeedEq(Context c) { return clampEq(getInt(c, "eq_light_spd", 90)); }
    public static void setLightSpeedEq(Context c, int v) { setInt(c, "eq_light_spd", clampEq(v)); }

    public static int getLightIntEq(Context c) { return clampEq(getInt(c, "eq_light_int", 130)); }
    public static void setLightIntEq(Context c, int v) { setInt(c, "eq_light_int", clampEq(v)); }
    public static int getLightingIntensityPct(Context c) {
        return Math.max(0, Math.min(100, Math.round(((getLightIntEq(c) + 50) / 200f) * 100f)));
    }
    public static void setLightingIntensityPct(Context c, int v) { setLightIntEq(c, v); }

    // 0=DJ Strobe, 1=Neon Chase, 2=Biye-Bari Twinkle, 3=Choco Pulse, 4=OFF
    public static int getTubeWidthDp(Context c) { return Math.max(2, Math.min(8, getInt(c, "eq_tube_dp", 3))); }
    public static void setTubeWidthDp(Context c, int v) { setInt(c, "eq_tube_dp", Math.max(2, Math.min(8, v))); }
    public static String getCustomBio(Context c) { return getStr(c, "opt_custom_bio", ""); }
    public static void setCustomBio(Context c, String v) { setStr(c, "opt_custom_bio", v); }
    public static String getCustomLocation(Context c) { return getStr(c, "opt_custom_loc", ""); }
    public static void setCustomLocation(Context c, String v) { setStr(c, "opt_custom_loc", v); }
    public static int getLightingMode(Context c) { return Math.max(0, Math.min(4, getInt(c, "opt_light_mode", 4))); }
    public static void setLightingMode(Context c, int mode) { setInt(c, "opt_light_mode", Math.max(0, Math.min(4, mode))); }

    public static boolean isDjLightingEnabled(Context c) { return getLightingMode(c) != 4 && getBool(c, "opt_dj_lighting", true); }
    public static void setDjLightingEnabled(Context c, boolean on) {
        setBool(c, "opt_dj_lighting", on);
        if (!on) setLightingMode(c, 4); else if (getLightingMode(c) == 4) setLightingMode(c, 0);
    }

    public static boolean isMultiFlavorCards(Context c) { return getBool(c, "eq_multi_flavor_cards", true); }
    public static void setMultiFlavorCards(Context c, boolean on) { setBool(c, "eq_multi_flavor_cards", on); }

    // Auto-Morph every 30 min by default (customizable 5-120 mins) + Randomize toggle
    public static boolean isAutoMorphEnabled(Context c) { return getBool(c, "auto_morph_on", false); }
    public static void setAutoMorphEnabled(Context c, boolean on) { setBool(c, "auto_morph_on", on); }

    public static boolean isAutoMorphRandom(Context c) { return getBool(c, "auto_morph_random", true); }
    public static void setAutoMorphRandom(Context c, boolean on) { setBool(c, "auto_morph_random", on); }

    public static int getAutoMorphMinutes(Context c) { return Math.max(5, Math.min(120, getInt(c, "auto_morph_mins", 30))); }
    public static void setAutoMorphMinutes(Context c, int m) { setInt(c, "auto_morph_mins", Math.max(5, Math.min(120, m))); }

    // Motivation Popup every 5 minutes by default across Controller & All Browser Slots!
    public static boolean isMotiPopupEnabled(Context c) { return getBool(c, "moti_popup_on", true); }
    public static void setMotiPopupEnabled(Context c, boolean on) { setBool(c, "moti_popup_on", on); }

    public static int getMotiPopupMinutes(Context c) { return Math.max(2, Math.min(60, getInt(c, "moti_popup_mins", 5))); }
    public static void setMotiPopupMinutes(Context c, int m) { setInt(c, "moti_popup_mins", Math.max(2, Math.min(60, m))); }

    // Cat Meow Volume (20% quieter default = 35 on -50..150 scale) & Haptic Power
    public static int getMeowVolEq(Context c) { return clampEq(getInt(c, "eq_meow_vol", 35)); }
    public static void setMeowVolEq(Context c, int v) { setInt(c, "eq_meow_vol", clampEq(v)); }

    public static boolean isHapticEnabled(Context c) { return getBool(c, "haptic_enabled", true); }
    public static void setHapticEnabled(Context c, boolean on) { setBool(c, "haptic_enabled", on); }

    public static int getHapticEq(Context c) { return clampEq(getInt(c, "eq_haptic_v2", 75)); }
    public static void setHapticEq(Context c, int v) { setInt(c, "eq_haptic_v2", clampEq(v)); }
    public static int getHapticStrengthPct(Context c) {
        return Math.max(0, Math.min(100, Math.round(((getHapticEq(c) + 50) / 200f) * 100f)));
    }
    public static void setHapticStrengthPct(Context c, int v) { setHapticEq(c, v); }

    public static boolean isAudioEnabled(Context c) { return getBool(c, "audio_enabled", true); }
    public static void setAudioEnabled(Context c, boolean on) { setBool(c, "audio_enabled", on); }

    public static int getAudioVolumePct(Context c) { return Math.max(0, Math.min(100, getInt(c, "eq_audio_pct", 30))); }
    public static void setAudioVolumePct(Context c, int v) { setInt(c, "eq_audio_pct", Math.max(0, Math.min(100, v))); }

    public static float getOrbOpacity(Context c) { return (float) getDouble(c, "orb_opacity", 0.85); }
    public static void setOrbOpacity(Context c, float a) { setDouble(c, "orb_opacity", Math.max(0.25, Math.min(1.0, a))); }

    public static float getOrbXRatio(Context c) { return (float) getDouble(c, "orb_x_ratio", 0.96); }
    public static float getOrbYRatio(Context c) { return (float) getDouble(c, "orb_y_ratio", 0.30); }
    public static void saveOrbPosRatio(Context c, float xr, float yr) {
        try {
            JSONObject o = load(c);
            o.put("orb_x_ratio", Math.max(0.0, Math.min(1.0, xr)));
            o.put("orb_y_ratio", Math.max(0.08, Math.min(0.88, yr)));
            save(c, o);
        } catch (Exception ignored) {}
    }

    public static float getDimmerAlpha(Context c) { return (float) getDouble(c, "screen_dimmer", 0.0); }
    public static void setDimmerAlpha(Context c, float a) { setDouble(c, "screen_dimmer", Math.max(0.0, Math.min(0.75, a))); }

    public static boolean isBounceAnim(Context c) { return getBool(c, "ui_bounce", true); }
    public static void setBounceAnim(Context c, boolean on) { setBool(c, "ui_bounce", on); }

    public static boolean isUseCromiteCustomTabs(Context c) { return getBool(c, "use_cromite_tabs", false); }
    public static void setUseCromiteCustomTabs(Context c, boolean on) { setBool(c, "use_cromite_tabs", on); }

    public static int getThemeSeed(Context c) { return getInt(c, "theme_seed_v4", 0); }
    public static void setThemeSeed(Context c, int seed) { setInt(c, "theme_seed_v4", Math.abs(seed)); }

    public static int getFontIndex(Context c) { return getInt(c, "font_idx", 0); }
    public static void setFontIndex(Context c, int idx) { setInt(c, "font_idx", Math.max(0, idx % 12)); }
    public static boolean isMediaLoadEnabled(Context c) { return getBool(c, "opt_media_load_on", true); }
    public static void setMediaLoadEnabled(Context c, boolean on) { setBool(c, "opt_media_load_on", on); }
    public static int getAvatarTemplateIdx(Context c) { return Math.abs(getInt(c, "av_tpl_idx", 0)) % 50; }
    public static void setAvatarTemplateIdx(Context c, int idx) { setInt(c, "av_tpl_idx", Math.abs(idx) % 18); }
    public static boolean isAvatarTemplateLocked(Context c) { return getBool(c, "av_tpl_locked", false); }
    public static void setAvatarTemplateLocked(Context c, boolean on) { setBool(c, "av_tpl_locked", on); }
    public static int getAvatarOutputType(Context c) { return Math.abs(getInt(c, "av_out_type", 0)) % 3; }
    public static void setAvatarOutputType(Context c, int t) { setInt(c, "av_out_type", Math.abs(t) % 3); }
    public static String getCustomAutoCreatorScript(Context c) { return getStr(c, "custom_autocreator_js", ""); }
    public static void setCustomAutoCreatorScript(Context c, String js) { setStr(c, "custom_autocreator_js", js); }
    public static int getMotiDurationSec(Context c) { return Math.max(20, Math.min(60, getInt(c, "moti_dur_sec", 22))); }
    public static void setMotiDurationSec(Context c, int s) { setInt(c, "moti_dur_sec", Math.max(20, Math.min(60, s))); }

    public static String getCustomAccentHex(Context c) { return getStr(c, "eq_custom_accent", ""); }
    public static void setCustomAccentHex(Context c, String hex) { setStr(c, "eq_custom_accent", hex); }

    public static long getLastMorphMs(Context c) { return getLong(c, "last_morph_ms", 0L); }
    public static void setLastMorphMs(Context c, long ms) { setLong(c, "last_morph_ms", ms); }

    public static void setLastReturnedProfile(Context c, String pid, String action) {
        try {
            JSONObject o = load(c);
            o.put("last_returned_pid", pid == null ? "" : pid);
            o.put("last_returned_action", action == null ? "MINIMIZED" : action);
            save(c, o);
        } catch (Exception ignored) {}
    }

    public static String[] consumeLastReturnedProfile(Context c) {
        try {
            JSONObject o = load(c);
            String pid = o.optString("last_returned_pid", "");
            String act = o.optString("last_returned_action", "MINIMIZED");
            if (!pid.isEmpty()) {
                o.remove("last_returned_pid");
                o.remove("last_returned_action");
                save(c, o);
            }
            return new String[]{pid, act};
        } catch (Exception e) {
            return new String[]{"", ""};
        }
    }
}
