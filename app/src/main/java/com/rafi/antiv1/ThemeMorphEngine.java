package com.rafi.antiv1;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class ThemeMorphEngine {

    private static final Map<String, Typeface> FONT_CACHE = new HashMap<>();
    public static volatile boolean IS_USER_SCROLLING = false;
    private static Bitmap CACHED_BG = null;
    private static String CACHED_BG_NAME = "";

    public static class ThemeSpec {
        public final int presetNumber;
        public final int chocoIndex;
        public final String name;
        public final String category;
        public final boolean isLight;
        public final int bgMain;
        public final int bgBar;
        public final int cardTop;
        public final int cardMid;
        public final int cardBot;
        public final int accent1;
        public final int accent2;
        public final int txtPrimary;
        public final int txtSecondary;
        public final int radiusDp;
        public final int borderDp;
        public final GradientDrawable.Orientation orientation;

        public ThemeSpec(int presetNumber, int chocoIndex, String name, String category, boolean isLight,
                         int bgMain, int bgBar, int cardTop, int cardMid, int cardBot,
                         int accent1, int accent2, int txtPrimary, int txtSecondary,
                         int radiusDp, int borderDp, GradientDrawable.Orientation orientation) {
            this.presetNumber = presetNumber; this.chocoIndex = chocoIndex;
            this.name = name; this.category = category; this.isLight = isLight;
            this.bgMain = bgMain; this.bgBar = bgBar;
            this.cardTop = cardTop; this.cardMid = cardMid; this.cardBot = cardBot;
            this.accent1 = accent1; this.accent2 = accent2;
            this.txtPrimary = txtPrimary; this.txtSecondary = txtSecondary;
            this.radiusDp = radiusDp; this.borderDp = borderDp; this.orientation = orientation;
        }
    }

    // 20 Signature Designer Themes modeled directly on the 10 uploaded reference aesthetics!
    public static final String[][] CHOCOLATE_MODES = new String[][]{
        {"01. Melted 3D Chocolate Drip",  "3D Glossy Drip",   "0", "#7D5944", "#543525", "#B08266", "#8F634B", "#694532", "#FFFDF9", "#F7E2D0", "#3B1308", "#F6C95E", "9"},
        {"02. Dark Espresso Matte Cafe",  "Matte Luxury",     "0", "#191310", "#241B17", "#342721", "#261D19", "#1B1411", "#FFF8F0", "#C8B3A6", "#F59E0B", "#EA580C", "6"},
        {"03. Apple Liquid Glass Pastel", "Liquid Glass",     "1", "#E6EAF2", "#F2F5FA", "#FFFFFF", "#F1F5FD", "#E1E9F8", "#182235", "#5B6B82", "#6366F1", "#F59E0B", "1"},
        {"04. White Neumorphism Cobalt",  "Soft UI 3D",       "1", "#EEF1F6", "#F7F9FC", "#FFFFFF", "#F3F6FA", "#E4EAF3", "#0F172A", "#475569", "#1D35B8", "#FACC15", "0"},
        {"05. Frosted Snow Blue Glass",   "Snow Cobalt",      "1", "#EFF5FD", "#F8FBFF", "#FFFFFF", "#EEF4FF", "#DCE8FB", "#0B162C", "#4B5D7A", "#2563EB", "#60A5FA", "6"},
        {"06. Whipped Latte & Melted",    "3D Cream Choco",   "1", "#F6E7D8", "#FFF7EE", "#FFFFFF", "#FAF0E4", "#EDD8C2", "#3A190C", "#7A4C34", "#5A2411", "#D97706", "9"},
        {"07. Cozy Plush Pastel Blue",    "Soft Plush 3D",    "0", "#6B84A8", "#556B8D", "#9DB8DE", "#859FC4", "#6B85AC", "#FFFFFF", "#F3E8EF", "#F0C5D1", "#93C5FD", "9"},
        {"08. Sage Olive Sculpted Clay",  "3D Clay Tiles",    "0", "#6F7D43", "#586634", "#909E5B", "#798749", "#626E39", "#FFFDF7", "#E6ECCB", "#FACC15", "#F472B6", "9"},
        {"09. Cocoa Biscuit & Polka",     "Tactile Choco",    "0", "#593826", "#3E2518", "#8A5B40", "#6E4630", "#4F301F", "#FFF8F0", "#EAD2BF", "#F6C95E", "#FBCFE8", "0"},
        {"10. Tokyo Cyber Neon Glass",    "Pinterest Viral",  "0", "#070914", "#0F1429", "#1E2952", "#141B38", "#0B0F21", "#F8FAFC", "#94A3B8", "#00F5D4", "#FF007F", "2"},
        {"11. Sakura Anime Dusk Glass",   "Anime Glass",      "0", "#170A1C", "#27112E", "#522258", "#38163D", "#1E0B21", "#FFF1F5", "#FBCFE8", "#F472B6", "#38BDF8", "7"},
        {"12. Royal 24K Gold Obsidian",   "VIP Luxury",       "0", "#0C0A08", "#1A1510", "#3D2D18", "#261C0E", "#140E07", "#FFFDF5", "#E6D2AE", "#FFD700", "#F59E0B", "10"},
        {"13. Emerald Noir Velvet",       "Deep Luxury",      "0", "#051410", "#0B241D", "#144A3B", "#0D3328", "#071C16", "#ECFDF5", "#A7F3D0", "#10B981", "#F6C95E", "6"},
        {"14. Rose Quartz Liquid Glass",  "Pastel Luxury",    "0", "#1F0B14", "#331221", "#6E2343", "#4A162D", "#290B19", "#FFF1F2", "#FECDD3", "#FB7185", "#FDE047", "3"},
        {"15. Lavender Cloud Plush",      "Cozy Aesthetic",   "0", "#150E26", "#23173E", "#4A3282", "#322159", "#1B1133", "#F5F3FF", "#DDD6FE", "#C084FC", "#38BDF8", "1"},
        {"16. Mint Matcha Kyoto",         "Zen Glass",        "0", "#081711", "#10291F", "#1F523D", "#15382A", "#0B1F17", "#ECFDF5", "#A7F3D0", "#34D399", "#FDE68A", "2"},
        {"17. Peach Cream Liquid Glass",  "Light Editorial",  "1", "#FDF0EA", "#FFF8F5", "#FFFFFF", "#FFF2EC", "#F6DFD4", "#3B180C", "#854D38", "#EA580C", "#EC4899", "6"},
        {"18. Midnight Cobalt Glass",     "Pro Dark Glass",   "0", "#071026", "#0D1E45", "#1A3C8A", "#11285E", "#091636", "#EFF6FF", "#BFDBFE", "#38BDF8", "#00F5D4", "4"},
        {"19. Belgian Dark Truffle Drip", "Deep Choco",       "0", "#140805", "#240F0A", "#59281A", "#38180F", "#1F0D08", "#FFF7ED", "#E6CBB8", "#F6C95E", "#FF8A3D", "3"},
        {"20. Sunset Vaporwave Neon",     "Viral Neon",       "0", "#160921", "#260F38", "#571E66", "#3B1347", "#1F0A26", "#FFF5F7", "#FBCFE8", "#FF4ECD", "#FACC15", "8"}
    };

    // 10 Completely Unique Multi-Flavor Card Palettes so NO two adjacent cards look identical!
    private static final String[][] UNIQUE_CARD_FLAVORS_DARK = new String[][]{
        {"#7D4F38", "#5C3725", "#3A2116", "#3B1308", "#F6C95E"}, // Melted Milk Chocolate Drip
        {"#2D211B", "#211814", "#150F0D", "#F59E0B", "#FDE68A"}, // Dark Espresso Matte Gold
        {"#22305A", "#161F3D", "#0C1124", "#00F5D4", "#38BDF8"}, // Cyber Sapphire Glass
        {"#6E2143", "#47142B", "#260917", "#FF6B9D", "#FBCFE8"}, // Sakura Rose Velvet
        {"#165446", "#0D362D", "#061E19", "#34D399", "#A7F3D0"}, // Kyoto Matcha Glass
        {"#482678", "#2E174F", "#190B2E", "#C084FC", "#F3E8FF"}, // Lavender Plush Velvet
        {"#75482B", "#52301B", "#331C0F", "#F59E0B", "#FFE4B5"}, // Caramel Biscuit Swirl
        {"#144B6E", "#0C2F47", "#061926", "#38BDF8", "#BAE6FD"}, // Arctic Ocean Glass
        {"#6B1829", "#450E19", "#26060D", "#FB7185", "#FFE4E6"}, // Crimson Editorial
        {"#4A5427", "#333B19", "#1E240E", "#A3E635", "#ECFCCB"}  // Sage Sculpted Clay
    };

    private static final String[][] UNIQUE_CARD_FLAVORS_LIGHT = new String[][]{
        {"#FFFFFF", "#EEF4FF", "#DCE8FC", "#2563EB", "#93C5FD"}, // Liquid Ice Blue Glass
        {"#FFFFFF", "#FFF1EB", "#FCE0D2", "#EA580C", "#FDBA74"}, // Liquid Peach Glass
        {"#FFFFFF", "#ECFDF5", "#D1FAE5", "#059669", "#6EE7B7"}, // Liquid Mint Glass
        {"#FFFFFF", "#F5F3FF", "#E9E3FF", "#7C3AED", "#C4B5FD"}, // Liquid Lavender Glass
        {"#FFFFFF", "#FFFBEB", "#FEF3C7", "#D97706", "#FDE68A"}, // Cream Caramel Clay
        {"#FFFFFF", "#FDF2F8", "#FCE7F3", "#DB2777", "#F9A8D4"}  // Plush Rose Clay
    };

    public static final String[] FONT_NAMES = new String[]{
        "01. Poppins Pro (Bundled)",
        "02. Outfit Geometric (Bundled)",
        "03. Space Grotesk Viral (Bundled)",
        "04. Playfair Luxury Serif (Bundled)",
        "05. JetBrains Tech Mono (Bundled)",
        "06. Noto Sans Bengali (Bundled)",
        "07. Plus Jakarta Sans (Bundled)",
        "08. Montserrat Bold (Bundled)",
        "09. Syne Editorial Art (Bundled)",
        "10. Fredoka 3D Clay Round (Bundled)",
        "11. Cinzel Royal VIP (Bundled)",
        "12. Hind Siliguri Bangla (Bundled)"
    };

    private static final String[] FONT_FILES = new String[]{
        "fonts/poppins.ttf", "fonts/outfit.ttf", "fonts/spacegrotesk.ttf", "fonts/playfair.ttf",
        "fonts/jetbrains.ttf", "fonts/notobengali.ttf", "fonts/jakarta.ttf", "fonts/montserrat.ttf",
        "fonts/syne.ttf", "fonts/fredoka.ttf", "fonts/cinzel.ttf", "fonts/hindsiliguri.ttf"
    };

    public static int getTotalPresetCount() { return CHOCOLATE_MODES.length * FONT_NAMES.length * 100; }

    public static Drawable loadHdBackdrop(Context c, ThemeSpec th) {
        if (c == null || th == null || !ConfigStore.isHdBackdropEnabled(c)) return null;
        String[] files = {
            "backdrops/bg_choco_drip_3d.png", "backdrops/bg_espresso_matte.png", "backdrops/bg_liquid_glass.png",
            "backdrops/bg_neumorph_white.png", "backdrops/bg_snow_cobalt.png", "backdrops/bg_latte_cream.png",
            "backdrops/bg_plush_pastel.png", "backdrops/bg_sage_clay.png", "backdrops/bg_biscuit_cocoa.png",
            "backdrops/bg_tokyo_cyber.png", "backdrops/bg_sakura_dusk.png", "backdrops/bg_obsidian_24k.png"
        };
        String pick = files[Math.abs(th.chocoIndex) % files.length];
        try {
            if (CACHED_BG == null || !pick.equals(CACHED_BG_NAME)) {
                InputStream is = c.getAssets().open(pick);
                CACHED_BG = BitmapFactory.decodeStream(is);
                is.close();
                CACHED_BG_NAME = pick;
            }
            if (CACHED_BG != null) return new BitmapDrawable(c.getResources(), CACHED_BG);
        } catch (Throwable ignored) {}
        return null;
    }

    public static Typeface getFontTypeface(int idx) { return getFontTypeface(null, idx); }

    public static Typeface getFontTypeface(Context c, int idx) {
        int i = Math.abs(idx) % FONT_NAMES.length;
        if (c != null && i < FONT_FILES.length) {
            String assetPath = FONT_FILES[i];
            if (FONT_CACHE.containsKey(assetPath)) return FONT_CACHE.get(assetPath);
            try {
                Typeface tf = Typeface.createFromAsset(c.getAssets(), assetPath);
                if (tf != null) { FONT_CACHE.put(assetPath, tf); return tf; }
            } catch (Throwable ignored) {}
        }
        return (i == 3 || i == 10) ? Typeface.SERIF : ((i == 4) ? Typeface.MONOSPACE : Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    public static void selectChocolateMode(Context c, int modeIdx) {
        int safeIdx = ((modeIdx % CHOCOLATE_MODES.length) + CHOCOLATE_MODES.length) % CHOCOLATE_MODES.length;
        String[] cm = CHOCOLATE_MODES[safeIdx];
        ConfigStore.setInt(c, "choco_mode_idx", safeIdx);
        ConfigStore.setFontIndex(c, Integer.parseInt(cm[12]));
        ConfigStore.setLastMorphMs(c, System.currentTimeMillis());
    }

    public static ThemeSpec getActiveTheme(Context c) {
        checkAndAutoMorphIfDue(c);
        int modeIdx = Math.abs(ConfigStore.getInt(c, "choco_mode_idx", 0)) % CHOCOLATE_MODES.length;
        String[] bp = CHOCOLATE_MODES[modeIdx];
        boolean isLight = "1".equals(bp[2]);
        int acc1 = Color.parseColor(bp[10]);
        int acc2 = Color.parseColor(bp[11]);

        String customAcc = ConfigStore.getCustomAccentHex(c);
        if (customAcc != null && customAcc.startsWith("#") && (customAcc.length() == 7 || customAcc.length() == 9)) {
            try { acc1 = Color.parseColor(customAcc); } catch (Exception ignored) {}
        }

        int rad = ConfigStore.getCustomRadiusDp(c);
        int brd = ConfigStore.getCustomBorderDp(c);
        GradientDrawable.Orientation[] oris = {GradientDrawable.Orientation.TL_BR, GradientDrawable.Orientation.TR_BL, GradientDrawable.Orientation.TOP_BOTTOM};
        return new ThemeSpec(
            modeIdx + 1, modeIdx, bp[0], bp[1], isLight,
            Color.parseColor(bp[3]), Color.parseColor(bp[4]),
            Color.parseColor(bp[5]), Color.parseColor(bp[6]), Color.parseColor(bp[7]),
            acc1, acc2, Color.parseColor(bp[8]), Color.parseColor(bp[9]),
            rad, brd, oris[modeIdx % oris.length]
        );
    }

    public static boolean checkAndAutoMorphIfDue(Context c) {
        if (!ConfigStore.isAutoMorphEnabled(c)) return false;
        long intervalMs = ConfigStore.getAutoMorphMinutes(c) * 60L * 1000L;
        long now = System.currentTimeMillis();
        long last = ConfigStore.getLastMorphMs(c);
        if (last == 0L) { ConfigStore.setLastMorphMs(c, now); return false; }
        if (now - last >= intervalMs) { morphNow(c); return true; }
        return false;
    }

    public static ThemeSpec morphNow(Context c) {
        int cur = ConfigStore.getInt(c, "choco_mode_idx", 0);
        int next = ConfigStore.isAutoMorphRandom(c)
            ? (cur + 1 + new Random().nextInt(CHOCOLATE_MODES.length - 1)) % CHOCOLATE_MODES.length
            : (cur + 1) % CHOCOLATE_MODES.length;
        selectChocolateMode(c, next);
        return getActiveTheme(c);
    }

    public static String getRemainingMorphMinutesText(Context c) {
        if (!ConfigStore.isAutoMorphEnabled(c)) return "Auto-Morph OFF";
        long intervalMs = ConfigStore.getAutoMorphMinutes(c) * 60L * 1000L;
        long elapsed = System.currentTimeMillis() - ConfigStore.getLastMorphMs(c);
        return ((Math.max(0L, intervalMs - elapsed) / 60000L) + 1) + "m পর অটো চেঞ্জ";
    }

    // TRUE 3D GLOSSY MELTED CHOCOLATE DRIP + LIQUID GLASS BEVEL + SOFT NEUMORPHISM DRAWABLE!
    public static class Melted3DClayDrawable extends Drawable {
        private final int topCol, midCol, botCol, strokeCol, dripCol;
        private final float radPx, strokePx, density;
        private final boolean isLight, showDrips;
        private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dripPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dripShinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bodyRect = new RectF(), shadowRect = new RectF();
        private final Path clipPath = new Path(), dripPath = new Path(), shinePath = new Path();
        private int lastW = -1, lastH = -1;

        public Melted3DClayDrawable(int topCol, int midCol, int botCol, int strokeCol, int dripCol, int radiusDp, int borderDp, float density, boolean isLight, boolean showDrips) {
            this.topCol = topCol; this.midCol = midCol; this.botCol = botCol;
            this.strokeCol = strokeCol; this.dripCol = dripCol;
            this.density = density; this.radPx = radiusDp * density;
            this.strokePx = Math.max(1.8f, borderDp * density);
            this.isLight = isLight; this.showDrips = showDrips;

            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(strokePx);
            strokePaint.setColor(strokeCol);

            dripShinePaint.setStyle(Paint.Style.STROKE);
            dripShinePaint.setStrokeCap(Paint.Cap.ROUND);
            dripShinePaint.setStrokeWidth(2.6f * density);
            dripShinePaint.setColor(Color.argb(isLight ? 185 : 120, 255, 255, 255));

            shadowPaint.setStyle(Paint.Style.FILL);
            shadowPaint.setColor(isLight ? Color.parseColor("#321E293B") : Color.parseColor("#B8000000"));
        }

        private void rebuildShaders(int w, int h) {
            if (w <= 0 || h <= 0) return;
            float sh = 4.0f * density;
            shadowRect.set(sh * 0.35f, sh, w - sh * 0.35f, h);
            bodyRect.set(strokePx * 0.5f, strokePx * 0.5f, w - strokePx * 0.5f, h - sh);

            bodyPaint.setShader(new LinearGradient(0, 0, w * 0.35f, h, new int[]{topCol, midCol, botCol}, new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
            int glazeTop = isLight
                ? Color.argb(120, Color.red(dripCol), Color.green(dripCol), Color.blue(dripCol))
                : Color.argb(230, Color.red(strokeCol) / 2, Color.green(strokeCol) / 3, Color.blue(strokeCol) / 4);
            int glazeBot = isLight
                ? Color.argb(30, Color.red(dripCol), Color.green(dripCol), Color.blue(dripCol))
                : Color.argb(195, Color.red(dripCol) / 3, Color.green(dripCol) / 4, Color.blue(dripCol) / 5);
            dripPaint.setShader(new LinearGradient(0, 0, 0, Math.min(h * 0.42f, 34f * density), glazeTop, glazeBot, Shader.TileMode.CLAMP));
            glossPaint.setShader(new LinearGradient(0, 0, 0, 16f * density, isLight ? Color.parseColor("#F0FFFFFF") : Color.parseColor("#52FFFFFF"), Color.TRANSPARENT, Shader.TileMode.CLAMP));

            clipPath.reset();
            clipPath.addRoundRect(bodyRect, radPx, radPx, Path.Direction.CW);

            if (showDrips) {
                dripPath.reset();
                shinePath.reset();
                float topY = bodyRect.top, baseH = 9f * density, span = bodyRect.width();
                dripPath.moveTo(bodyRect.left, topY);
                dripPath.lineTo(bodyRect.right, topY);
                dripPath.lineTo(bodyRect.right, topY + baseH);
                int waves = 5;
                float step = span / waves;
                float[] dd = {18f, 9f, 23f, 11f, 19f};
                for (int i = waves - 1; i >= 0; i--) {
                    float xr = bodyRect.left + (i + 1) * step, xl = bodyRect.left + i * step, xm = (xl + xr) * 0.5f;
                    float dy = topY + dd[i % dd.length] * density;
                    dripPath.cubicTo(xr - step * 0.22f, topY + baseH, xm + step * 0.24f, dy, xm, dy);
                    dripPath.cubicTo(xm - step * 0.24f, dy, xl + step * 0.22f, topY + baseH, xl, topY + baseH);
                    if (i % 2 == 0) {
                        shinePath.moveTo(xm - 5f * density, dy - 4f * density);
                        shinePath.quadTo(xm, dy - 2f * density, xm + 4f * density, dy - 6f * density);
                    }
                }
                dripPath.close();
            }
        }

        @Override public void draw(Canvas canvas) {
            int w = getBounds().width(), h = getBounds().height();
            if (w <= 0 || h <= 0) return;
            if (w != lastW || h != lastH) { lastW = w; lastH = h; rebuildShaders(w, h); }
            canvas.drawRoundRect(shadowRect, radPx, radPx, shadowPaint);
            canvas.drawRoundRect(bodyRect, radPx, radPx, bodyPaint);
            canvas.save();
            canvas.clipPath(clipPath);
            if (showDrips) {
                canvas.drawPath(dripPath, dripPaint);
                canvas.drawPath(shinePath, dripShinePaint);
            }
            canvas.drawRect(bodyRect.left, bodyRect.top, bodyRect.right, bodyRect.top + 14f * density, glossPaint);
            canvas.restore();
            canvas.drawRoundRect(bodyRect, radPx, radPx, strokePaint);
        }
        @Override public void setAlpha(int alpha) { bodyPaint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { bodyPaint.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    public static Drawable makeDeep3DCard(int topCol, int midCol, int botCol, int strokeCol, int radiusDp, int borderDp, float density, boolean isLight) {
        return new Melted3DClayDrawable(topCol, midCol, botCol, strokeCol, strokeCol, radiusDp, borderDp, density, isLight, true);
    }

    public static Drawable makeCardForPosition(Context c, ThemeSpec th, int position, float density) {
        if (ConfigStore.isMultiFlavorCards(c)) {
            String[][] pool = th.isLight ? UNIQUE_CARD_FLAVORS_LIGHT : UNIQUE_CARD_FLAVORS_DARK;
            String[] fl = pool[(th.chocoIndex * 3 + position) % pool.length];
            int customRad = Math.max(10, th.radiusDp + ((position % 3) * 3 - 3));
            return new Melted3DClayDrawable(Color.parseColor(fl[0]), Color.parseColor(fl[1]), Color.parseColor(fl[2]),
                Color.parseColor(fl[3]), Color.parseColor(fl[4]), customRad, th.borderDp, density, th.isLight, true);
        }
        int stroke = (position % 2 == 0) ? th.accent1 : th.accent2;
        return new Melted3DClayDrawable(th.cardTop, th.cardMid, th.cardBot, stroke, th.accent1, th.radiusDp, th.borderDp, density, th.isLight, true);
    }

    public static GradientDrawable make3DCard(int topCol, int botCol, int strokeCol, int radiusDp, float density) {
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{topCol, botCol});
        gd.setCornerRadius(radiusDp * density);
        gd.setStroke(Math.max(2, Math.round(1.6f * density)), strokeCol);
        return gd;
    }

    public static GradientDrawable make3DCardOriented(int topCol, int botCol, int strokeCol, int radiusDp, float density, GradientDrawable.Orientation ori) {
        GradientDrawable gd = new GradientDrawable(ori, new int[]{topCol, botCol});
        gd.setCornerRadius(radiusDp * density);
        gd.setStroke(Math.max(2, Math.round(1.6f * density)), strokeCol);
        return gd;
    }

    public static void applyFontRecursive(View root, Typeface tf) {
        if (root == null || tf == null) return;
        if (root instanceof TextView) {
            TextView tv = (TextView) root;
            int style = tv.getTypeface() != null ? tv.getTypeface().getStyle() : Typeface.NORMAL;
            tv.setTypeface(tf, style);
        } else if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) applyFontRecursive(vg.getChildAt(i), tf);
        }
    }

    // CONTINUOUS NEON TUBE-LIGHT RIM (90% Vibrant Jhakanaaka Motion + Traveling Energy Beam — Only 3 GPU draws!)
    public static class DynamicRimLightsView extends View {
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sparkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix rotMatrix = new Matrix();
        private final Matrix sparkMatrix = new Matrix();
        private SweepGradient sweepShader = null, sparkShader = null;
        private int lastW = 0, lastH = 0, lastMode = -1;
        private final float density;
        private float phase = 0f;
        private final Handler tickHandler = new Handler(Looper.getMainLooper());
        private boolean ticking = false, hasFocus = true;

        private final int[] palCyber = new int[]{
            Color.parseColor("#FF0055"), Color.parseColor("#00F5D4"), Color.parseColor("#FFD700"),
            Color.parseColor("#A855F7"), Color.parseColor("#38BDF8"), Color.parseColor("#22C55E"), Color.parseColor("#FF0055")
        };
        private final int[] palChoco = new int[]{
            Color.parseColor("#FFD700"), Color.parseColor("#FF6B00"), Color.parseColor("#FF2E93"),
            Color.parseColor("#FFF2A6"), Color.parseColor("#FFD700")
        };
        private final int[] palEmerald = new int[]{
            Color.parseColor("#00FF88"), Color.parseColor("#00F5D4"), Color.parseColor("#38BDF8"),
            Color.parseColor("#FACC15"), Color.parseColor("#00FF88")
        };
        private final int[] palSpark = new int[]{
            Color.TRANSPARENT, Color.TRANSPARENT, Color.parseColor("#88FFFFFF"),
            Color.WHITE, Color.parseColor("#88FFFFFF"), Color.TRANSPARENT, Color.TRANSPARENT
        };

        private final Runnable ticker = new Runnable() {
            @Override public void run() {
                if (!ticking || !isAttachedToWindow()) return;
                if (hasFocus && getVisibility() == VISIBLE && !IS_USER_SCROLLING) {
                    int spdEq = ConfigStore.getLightSpeedEq(getContext());
                    float spd = Math.max(0.35f, (spdEq + 75f) / 95f);
                    phase = (phase + 7.2f * spd) % 360f;
                    invalidate();
                }
                tickHandler.postDelayed(this, hasFocus ? 32L : 350L);
            }
        };

        public DynamicRimLightsView(Context c) {
            super(c);
            this.density = c.getResources().getDisplayMetrics().density;
            glowPaint.setStyle(Paint.Style.STROKE); corePaint.setStyle(Paint.Style.STROKE); sparkPaint.setStyle(Paint.Style.STROKE);
            setClickable(false); setFocusable(false);
        }

        @Override public void onWindowFocusChanged(boolean hasWindowFocus) { super.onWindowFocusChanged(hasWindowFocus); hasFocus = hasWindowFocus; }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); ticking = true; hasFocus = true; tickHandler.removeCallbacks(ticker); tickHandler.post(ticker); }
        @Override protected void onDetachedFromWindow() { ticking = false; tickHandler.removeCallbacks(ticker); super.onDetachedFromWindow(); }

        @Override protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight(), mode = ConfigStore.getLightingMode(getContext());
            float intensity = Math.max(0.25f, ConfigStore.getLightingIntensityPct(getContext()) / 100f);
            if (w <= 0 || h <= 0 || mode == 4) return;

            int[] pal = (mode == 3) ? palChoco : ((mode == 2) ? palEmerald : palCyber);
            if (sweepShader == null || w != lastW || h != lastH || mode != lastMode) {
                lastW = w; lastH = h; lastMode = mode;
                sweepShader = new SweepGradient(w / 2f, h / 2f, pal, null);
                sparkShader = new SweepGradient(w / 2f, h / 2f, palSpark, null);
                glowPaint.setShader(sweepShader); corePaint.setShader(sweepShader); sparkPaint.setShader(sparkShader);
            }

            float tubeDp = Math.max(3f, ConfigStore.getTubeWidthDp(getContext()));
            float strobe = (mode == 0) ? (0.72f + 0.28f * (float) Math.sin(Math.toRadians(phase * 4.0)))
                         : ((mode == 3) ? (0.68f + 0.32f * (float) Math.sin(Math.toRadians(phase * 2.5))) : 1.0f);
            rotMatrix.setRotate(phase, w / 2f, h / 2f); sweepShader.setLocalMatrix(rotMatrix);
            sparkMatrix.setRotate((360f - (phase * 1.6f % 360f)), w / 2f, h / 2f); sparkShader.setLocalMatrix(sparkMatrix);

            float pad = (tubeDp + 1.2f) * density, rad = 16f * density;
            glowPaint.setStrokeWidth((tubeDp * 3.0f) * density); glowPaint.setAlpha(Math.min(255, Math.round(135f * intensity * strobe)));
            canvas.drawRoundRect(pad, pad, w - pad, h - pad, rad, rad, glowPaint);

            corePaint.setStrokeWidth((tubeDp * 1.15f) * density); corePaint.setAlpha(Math.min(255, Math.round(250f * intensity * strobe)));
            canvas.drawRoundRect(pad, pad, w - pad, h - pad, rad, rad, corePaint);

            sparkPaint.setStrokeWidth((tubeDp * 1.4f) * density); sparkPaint.setAlpha(Math.min(255, Math.round(235f * intensity)));
            canvas.drawRoundRect(pad, pad, w - pad, h - pad, rad, rad, sparkPaint);
        }
    }

    public static ValueAnimator attachGpuBorderRimLighting(Context c, final View cornerView, ThemeSpec th) {
        if (cornerView == null) return null;
        if (!ConfigStore.isDjLightingEnabled(c) || ConfigStore.getLightingIntensityPct(c) <= 0) {
            cornerView.setVisibility(View.GONE);
            if (cornerView instanceof ViewGroup) ((ViewGroup) cornerView).removeAllViews();
            return null;
        }
        cornerView.setVisibility(View.VISIBLE);
        if (cornerView instanceof FrameLayout) {
            FrameLayout container = (FrameLayout) cornerView;
            container.removeAllViews();
            DynamicRimLightsView lights = new DynamicRimLightsView(c);
            lights.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            container.addView(lights);
        }
        return null;
    }
}
