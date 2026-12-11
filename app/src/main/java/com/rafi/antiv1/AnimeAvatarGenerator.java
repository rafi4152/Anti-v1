package com.rafi.antiv1;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.MediaScannerConnection;
import android.os.Environment;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Random;

public class AnimeAvatarGenerator {

    public static final String[] STYLE_NAMES = new String[]{
        "🌸 1. Japanese Anime Muse (Mature Portrait)",
        "🕶️ 2. Cyber Streetwear Hoodie + Neon Visor",
        "🌙 3. Viral Sunset Editorial Silhouette",
        "👑 4. Dark Luxury Masked VIP + 24K Crown",
        "🦊 5. Urban Kitsune / Neko Night Anime",
        "𝕏 6. Modded X-Logo + Dollar ($) Viral Art",
        "🌀 7. Pinterest Trending Vector Wave Art",
        "💎 8. Viral Post Card (Monogram + Caption)"
    };

    public static final String[] SCENE_NAMES = new String[]{
        "🌆 Tokyo Neon Night",
        "🌸 Sakura Twilight",
        "🍫 Melted Velvet Choco",
        "🌊 Arctic Aurora Glass",
        "👑 Royal 24K Obsidian"
    };

    public static Bitmap generateMatureAnimeAvatar(long seed, int archetypeIdx) {
        return generateMatureAnimeAvatar(seed, archetypeIdx, (int) (Math.abs(seed) % SCENE_NAMES.length), "X", false, "");
    }

    public static Bitmap generateMatureAnimeAvatar(long seed, int archetypeIdx, int sceneIdx, String monogram) {
        return generateMatureAnimeAvatar(seed, archetypeIdx, sceneIdx, monogram, false, "");
    }

    public static Bitmap generateMatureAnimeAvatar(long seed, int archetypeIdx, int sceneIdx, String monogram, boolean isPostBanner, String postCaption) {
        int W = isPostBanner ? 1280 : 1024;
        int H = isPostBanner ? 720 : 1024;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        int arch = Math.abs(archetypeIdx) % STYLE_NAMES.length;
        int scn = Math.abs(sceneIdx) % SCENE_NAMES.length;
        Random r = new Random(seed ^ ((long) (arch * 37 + scn * 13) * 0x9E3779B97F4A7C15L));

        int[][] scenes = {
            {0xFF070B19, 0xFF1E1B4B, 0xFF00F5D4, 0xFFFF007F},
            {0xFF1F0C24, 0xFF6B2158, 0xFFF472B6, 0xFFFDE68A},
            {0xFF1A0A06, 0xFF5C2414, 0xFFF6C95E, 0xFFFF8A3D},
            {0xFF051821, 0xFF0E4D64, 0xFF38BDF8, 0xFF34D399},
            {0xFF0D0B09, 0xFF332612, 0xFFFFD700, 0xFFF59E0B}
        };
        int[] pal = scenes[scn];

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, W * 0.7f, H, new int[]{pal[0], pal[1], pal[2]}, new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, W, H, p);
        p.setShader(null);

        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setShader(new RadialGradient(W * 0.5f, H * 0.42f, Math.min(W, H) * 0.44f, Color.argb(145, Color.red(pal[3]), Color.green(pal[3]), Color.blue(pal[3])), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        cv.drawCircle(W * 0.5f, H * 0.42f, Math.min(W, H) * 0.44f, halo);

        for (int i = 0; i < 16; i++) {
            p.setColor(Color.argb(18 + r.nextInt(38), 255, 255, 255));
            cv.drawCircle(r.nextInt(W), r.nextInt(H), 14 + r.nextInt(72), p);
        }

        cv.save();
        float sc = Math.min(W, H) / 1024f;
        cv.translate((W - 1024f * sc) * 0.5f, (H - 1024f * sc) * 0.5f);
        cv.scale(sc, sc);
        switch (arch) {
            case 1: drawCyberHoodieVisor(cv, r, pal); break;
            case 2: drawSunsetEditorialSilhouette(cv, r, pal); break;
            case 3: drawDarkLuxuryMaskedCrown(cv, r, pal); break;
            case 4: drawUrbanKitsuneNeko(cv, r, pal); break;
            case 5: drawModdedXDollarArt(cv, r, pal); break;
            case 6: drawTrendingVectorWaves(cv, r, pal); break;
            case 7: drawLuxuryMonogramPost(cv, r, pal, monogram, postCaption); break;
            default: drawAnimeMusePortrait(cv, r, pal); break;
        }
        cv.restore();

        if (isPostBanner && postCaption != null && !postCaption.trim().isEmpty() && arch != 7) {
            Paint barP = new Paint(Paint.ANTI_ALIAS_FLAG);
            barP.setColor(Color.argb(175, 8, 12, 24));
            cv.drawRoundRect(new RectF(48, H - 122, W - 48, H - 30), 26, 26, barP);
            Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
            txt.setColor(0xFFFFF7ED); txt.setTextSize(38f); txt.setTypeface(Typeface.DEFAULT_BOLD);
            txt.setTextAlign(Paint.Align.CENTER);
            String clip = postCaption.trim();
            if (clip.length() > 46) clip = clip.substring(0, 46) + "...";
            cv.drawText(clip, W * 0.5f, H - 64, txt);
        }

        Paint grain = new Paint();
        for (int i = 0; i < 3200; i++) {
            int gx = r.nextInt(W), gy = r.nextInt(H);
            grain.setColor(Color.argb(12 + r.nextInt(18), r.nextInt(256), r.nextInt(256), r.nextInt(256)));
            cv.drawRect(gx, gy, gx + 4, gy + 4, grain);
        }
        return bmp;
    }

    private static void drawModdedXDollarArt(Canvas cv, Random r, int[] pal) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.argb(150, 8, 15, 28));
        cv.drawRoundRect(new RectF(110, 110, 914, 914), 160, 160, p);
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE); stroke.setStrokeWidth(16f);
        stroke.setShader(new LinearGradient(110, 110, 914, 914, pal[2], pal[3], Shader.TileMode.CLAMP));
        cv.drawRoundRect(new RectF(110, 110, 914, 914), 160, 160, stroke);

        p.setShader(new LinearGradient(210, 210, 814, 814, 0xFFFFD700, 0xFFF59E0B, Shader.TileMode.CLAMP));
        Path x1 = new Path(); x1.moveTo(215, 220); x1.lineTo(345, 220); x1.lineTo(810, 805); x1.lineTo(680, 805); x1.close();
        cv.drawPath(x1, p);

        p.setShader(new LinearGradient(810, 220, 215, 805, pal[2], pal[3], Shader.TileMode.CLAMP));
        Path x2 = new Path(); x2.moveTo(695, 220); x2.lineTo(810, 220); x2.lineTo(330, 805); x2.lineTo(215, 805); x2.close();
        cv.drawPath(x2, p);
        p.setShader(null);

        p.setColor(0xFF10B981); cv.drawCircle(512, 230, 74, p);
        p.setColor(0xFFF59E0B); cv.drawCircle(512, 794, 74, p);
        Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        txt.setColor(0xFFFFFFFF); txt.setTextSize(96f); txt.setTypeface(Typeface.DEFAULT_BOLD); txt.setTextAlign(Paint.Align.CENTER);
        cv.drawText("$", 512, 265, txt);
        txt.setColor(0xFF140805);
        cv.drawText("$", 512, 829, txt);
    }

    private static void drawTrendingVectorWaves(Canvas cv, Random r, int[] pal) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int layer = 0; layer < 5; layer++) {
            Path w = new Path();
            float baseY = 240 + layer * 155;
            w.moveTo(0, 1024); w.lineTo(0, baseY);
            for (int x = 0; x <= 1024; x += 128) {
                float yOff = (float) (Math.sin((x + layer * 140) * 0.012) * 85 + (r.nextFloat() - 0.5f) * 40);
                w.lineTo(x, baseY + yOff);
            }
            w.lineTo(1024, 1024); w.close();
            int c = (layer % 2 == 0) ? pal[2] : pal[3];
            p.setColor(Color.argb(65 + layer * 32, Color.red(c), Color.green(c), Color.blue(c)));
            cv.drawPath(w, p);
        }
        Paint prism = new Paint(Paint.ANTI_ALIAS_FLAG);
        prism.setStyle(Paint.Style.STROKE); prism.setStrokeWidth(16f); prism.setColor(0xFFFFFFFF);
        Path tri = new Path(); tri.moveTo(512, 220); tri.lineTo(790, 720); tri.lineTo(234, 720); tri.close();
        cv.drawPath(tri, prism);
    }

    private static void drawLuxuryMonogramPost(Canvas cv, Random r, int[] pal, String monogram, String caption) {
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(18f);
        ring.setShader(new LinearGradient(160, 160, 864, 864, pal[2], pal[3], Shader.TileMode.CLAMP));
        cv.drawCircle(512, 460, 310, ring);
        Paint glass = new Paint(Paint.ANTI_ALIAS_FLAG);
        glass.setColor(Color.argb(150, 12, 18, 32));
        cv.drawCircle(512, 460, 290, glass);

        String ch = (monogram != null && !monogram.trim().isEmpty()) ? monogram.trim().substring(0, 1).toUpperCase() : "X";
        Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        txt.setColor(0xFFFFF7ED); txt.setTextSize(310f);
        txt.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD)); txt.setTextAlign(Paint.Align.CENTER);
        cv.drawText(ch, 512, 565, txt);

        if (caption != null && !caption.trim().isEmpty()) {
            txt.setTextSize(46f); txt.setTypeface(Typeface.DEFAULT_BOLD); txt.setColor(pal[2]);
            String cap = caption.trim().length() > 28 ? caption.trim().substring(0, 28) + "..." : caption.trim();
            cv.drawText(cap, 512, 875, txt);
        }
    }

    private static void drawAnimeMusePortrait(Canvas cv, Random r, int[] pal) {
        int[] skins = {0xFFFFE5D9, 0xFFFCDAC7, 0xFFF4C8B4, 0xFFE6B59C};
        int skin = skins[r.nextInt(skins.length)];
        int[][] hairs = {{0xFF14111A, 0xFF3E3266}, {0xFF2B1410, 0xFF8C4636}, {0xFF261224, 0xFFA83E72}, {0xFF102038, 0xFF3B82F6}};
        int[] hc = hairs[r.nextInt(hairs.length)];
        int eyeCol = pal[2];

        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setShader(new LinearGradient(250, 120, 770, 980, hc[0], hc[1], Shader.TileMode.CLAMP));
        Path back = new Path();
        back.moveTo(220, 390); back.cubicTo(195, 165, 360, 105, 512, 110);
        back.cubicTo(664, 105, 829, 165, 804, 390); back.cubicTo(835, 650, 860, 880, 810, 1024);
        back.lineTo(214, 1024); back.cubicTo(164, 880, 189, 650, 220, 390); back.close();
        cv.drawPath(back, hp);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF18181B);
        Path body = new Path();
        body.moveTo(240, 1024); body.cubicTo(260, 790, 370, 740, 512, 740);
        body.cubicTo(654, 740, 764, 790, 784, 1024); body.close();
        cv.drawPath(body, p);

        p.setColor(skin);
        cv.drawRect(458, 650, 566, 790, p);
        Path face = new Path();
        face.moveTo(342, 425); face.cubicTo(342, 260, 415, 220, 512, 220);
        face.cubicTo(609, 220, 682, 260, 682, 425); face.cubicTo(678, 550, 622, 642, 512, 694);
        face.cubicTo(402, 642, 346, 550, 342, 425); face.close();
        cv.drawPath(face, p);

        drawAnimeEye(cv, 426, 474, false, eyeCol, hc[0]);
        drawAnimeEye(cv, 598, 474, true, eyeCol, hc[0]);

        Paint lip = new Paint(Paint.ANTI_ALIAS_FLAG); lip.setColor(0xFFD65C72);
        Path lp = new Path(); lp.moveTo(478, 598); lp.quadTo(512, 584, 546, 598); lp.quadTo(512, 616, 478, 598);
        cv.drawPath(lp, lip);

        Path bangs = new Path();
        bangs.moveTo(312, 415); bangs.cubicTo(320, 195, 420, 140, 512, 145);
        bangs.cubicTo(604, 140, 704, 195, 712, 415); bangs.lineTo(665, 455);
        bangs.quadTo(620, 330, 565, 425); bangs.quadTo(525, 330, 475, 425);
        bangs.quadTo(415, 330, 355, 455); bangs.close();
        cv.drawPath(bangs, hp);
    }

    private static void drawCyberHoodieVisor(Canvas cv, Random r, int[] pal) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(180, 160, 840, 1024, 0xFF111827, 0xFF030712, Shader.TileMode.CLAMP));
        Path hood = new Path();
        hood.moveTo(150, 1024); hood.cubicTo(175, 740, 260, 660, 315, 620);
        hood.cubicTo(255, 450, 290, 180, 512, 165);
        hood.cubicTo(734, 180, 769, 450, 709, 620);
        hood.cubicTo(764, 660, 849, 740, 874, 1024); hood.close();
        cv.drawPath(hood, p);
        p.setShader(null);
        Paint neon = new Paint(Paint.ANTI_ALIAS_FLAG);
        neon.setStyle(Paint.Style.STROKE); neon.setStrokeWidth(10f); neon.setColor(pal[2]);
        Path trim = new Path();
        trim.moveTo(340, 620); trim.cubicTo(290, 440, 330, 220, 512, 210);
        trim.cubicTo(694, 220, 734, 440, 684, 620);
        cv.drawPath(trim, neon);
        p.setColor(0xFF1F1B2E); cv.drawOval(new RectF(365, 290, 659, 640), p);
        p.setColor(0xFFE8C4B0);
        Path jaw = new Path();
        jaw.moveTo(380, 480); jaw.lineTo(644, 480); jaw.cubicTo(632, 590, 575, 645, 512, 665);
        jaw.cubicTo(449, 645, 392, 590, 380, 480); jaw.close();
        cv.drawPath(jaw, p);
        Paint visor = new Paint(Paint.ANTI_ALIAS_FLAG);
        visor.setShader(new LinearGradient(330, 410, 694, 495, new int[]{pal[2], pal[3], pal[2]}, null, Shader.TileMode.CLAMP));
        cv.drawRoundRect(new RectF(330, 412, 694, 498), 38, 38, visor);
    }

    private static void drawSunsetEditorialSilhouette(Canvas cv, Random r, int[] pal) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(512, 120, 512, 740, pal[3], pal[2], Shader.TileMode.CLAMP));
        cv.drawCircle(512, 430, 310, p);
        p.setShader(null);
        p.setColor(pal[0]);
        for (int y = 520; y <= 700; y += 34) cv.drawRect(180, y, 844, y + 10, p);
        p.setColor(0xFF0A0912);
        Path sil = new Path();
        sil.moveTo(220, 1024); sil.cubicTo(250, 770, 360, 730, 430, 695); sil.lineTo(435, 615);
        sil.cubicTo(540, 625, 595, 590, 608, 555); sil.lineTo(628, 510); sil.lineTo(605, 465);
        sil.cubicTo(615, 380, 575, 270, 470, 260); sil.cubicTo(320, 250, 220, 390, 175, 620);
        sil.cubicTo(240, 590, 295, 600, 325, 665); sil.cubicTo(260, 720, 210, 850, 220, 1024); sil.close();
        cv.drawPath(sil, p);
    }

    private static void drawDarkLuxuryMaskedCrown(Canvas cv, Random r, int[] pal) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF0F1016);
        Path suit = new Path(); suit.moveTo(150, 1024); suit.cubicTo(190, 760, 340, 710, 512, 710);
        suit.cubicTo(684, 710, 834, 760, 874, 1024); suit.close(); cv.drawPath(suit, p);
        Paint gold = new Paint(Paint.ANTI_ALIAS_FLAG);
        gold.setStyle(Paint.Style.STROKE); gold.setStrokeWidth(9f); gold.setColor(0xFFFFD700);
        cv.drawLine(390, 730, 512, 950, gold); cv.drawLine(634, 730, 512, 950, gold);
        p.setColor(0xFF141418); cv.drawOval(new RectF(352, 270, 672, 675), p);
        gold.setStrokeWidth(6f); cv.drawOval(new RectF(352, 270, 672, 675), gold);
        p.setColor(pal[2]);
        Path eL = new Path(); eL.moveTo(395, 455); eL.quadTo(445, 430, 488, 468); eL.quadTo(440, 482, 395, 455); cv.drawPath(eL, p);
        Path eR = new Path(); eR.moveTo(629, 455); eR.quadTo(579, 430, 536, 468); eR.quadTo(584, 482, 629, 455); cv.drawPath(eR, p);
        p.setColor(0xFFFFD700);
        Path crown = new Path(); crown.moveTo(360, 240); crown.lineTo(390, 125); crown.lineTo(455, 195);
        crown.lineTo(512, 105); crown.lineTo(569, 195); crown.lineTo(634, 125); crown.lineTo(664, 240); crown.close();
        cv.drawPath(crown, p);
    }

    private static void drawUrbanKitsuneNeko(Canvas cv, Random r, int[] pal) {
        Paint earP = new Paint(Paint.ANTI_ALIAS_FLAG);
        earP.setColor(0xFF1F1638);
        Path lEar = new Path(); lEar.moveTo(310, 310); lEar.lineTo(255, 105); lEar.lineTo(440, 220); lEar.close(); cv.drawPath(lEar, earP);
        Path rEar = new Path(); rEar.moveTo(714, 310); rEar.lineTo(769, 105); rEar.lineTo(584, 220); rEar.close(); cv.drawPath(rEar, earP);
        earP.setColor(pal[3]);
        Path lIn = new Path(); lIn.moveTo(322, 282); lIn.lineTo(286, 150); lIn.lineTo(410, 224); lIn.close(); cv.drawPath(lIn, earP);
        Path rIn = new Path(); rIn.moveTo(702, 282); rIn.lineTo(738, 150); rIn.lineTo(614, 224); rIn.close(); cv.drawPath(rIn, earP);
        drawAnimeMusePortrait(cv, r, pal);
    }

    private static void drawAnimeEye(Canvas cv, float cx, float cy, boolean isRight, int irisCol, int lashCol) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFAFAFC); cv.drawOval(new RectF(cx - 46, cy - 28, cx + 46, cy + 28), p);
        int darkIris = Color.rgb(Color.red(irisCol) / 3, Color.green(irisCol) / 3, Color.blue(irisCol) / 3);
        p.setShader(new LinearGradient(cx, cy - 26, cx, cy + 26, darkIris, irisCol, Shader.TileMode.CLAMP));
        cv.drawOval(new RectF(cx - 26, cy - 26, cx + 26, cy + 26), p); p.setShader(null);
        p.setColor(0xFF0F101A); cv.drawCircle(cx, cy + 2, 11.5f, p);
        p.setColor(0xFFFFFFFF); cv.drawCircle(cx - 10, cy - 10, 7.5f, p); cv.drawCircle(cx + 9, cy + 9, 3.8f, p);
        Paint lash = new Paint(Paint.ANTI_ALIAS_FLAG);
        lash.setStyle(Paint.Style.STROKE); lash.setStrokeCap(Paint.Cap.ROUND);
        lash.setStrokeWidth(9.5f); lash.setColor(lashCol);
        Path lp = new Path();
        if (!isRight) { lp.moveTo(cx - 52, cy - 4); lp.quadTo(cx, cy - 38, cx + 46, cy - 6); }
        else { lp.moveTo(cx - 46, cy - 6); lp.quadTo(cx, cy - 38, cx + 52, cy - 4); }
        cv.drawPath(lp, lash);
    }

    public static File saveAvatarToDownloads(Context c, Bitmap bmp, String tagName) throws Exception {
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Anti_V2_Avatars");
        if (!dir.exists()) dir.mkdirs();
        String safe = (tagName == null || tagName.trim().isEmpty()) ? ("asset_" + System.currentTimeMillis()) : tagName.replaceAll("[^a-zA-Z0-9_-]", "");
        File out = new File(dir, "AntiV2_" + safe + "_" + (System.currentTimeMillis() % 10000) + ".jpg");
        int q = 93;
        byte[] bytes = null;
        for (int tries = 0; tries < 5; tries++) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.JPEG, q, baos);
            bytes = baos.toByteArray();
            if (bytes.length > 265000 && q > 72) q -= 6;
            else if (bytes.length < 130000 && q < 98) q += 4;
            else break;
        }
        FileOutputStream fos = new FileOutputStream(out);
        fos.write(bytes); fos.flush(); fos.close();
        MediaScannerConnection.scanFile(c, new String[]{out.getAbsolutePath()}, new String[]{"image/jpeg"}, null);
        return out;
    }

    private static final java.util.concurrent.atomic.AtomicLong SEED_COUNTER = new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis());

    public static long nextGuaranteedUniqueSeed() {
        return Math.abs((SEED_COUNTER.incrementAndGet() * 0x9E3779B97F4A7C15L) ^ System.nanoTime()) + 1L;
    }

    public static Bitmap generateStudioMedia(long seed, int tpl, int sceneOrMode, String label) {
        boolean postMode = (tpl >= 6);
        return generateMatureAnimeAvatar(seed, tpl, sceneOrMode, label, postMode, postMode ? label : "");
    }

    public static String bitmapToBase64Jpeg(Bitmap bmp) {
        if (bmp == null) return "";
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.JPEG, 88, baos);
            return android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP);
        } catch (Throwable e) {
            return "";
        }
    }
}
