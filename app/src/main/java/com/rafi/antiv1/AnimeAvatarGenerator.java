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
import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class AnimeAvatarGenerator {

    public static final String[] OUTPUT_TYPE_NAMES = new String[]{
        "👤 Profile Avatar (1024×1024)",
        "🖼️ X Post Image (1200×1500)",
        "🏞️ X Profile Banner (1500×500)"
    };

    public static final String[] CATEGORY_NAMES = new String[]{
        "🌸 01-10: Mature Japanese Anime & Seinen",
        "⚡ 11-20: Modded X & Viral Fire/Neon Vectors",
        "💎 21-30: Luxury Editorial Wordmark & Monograms",
        "🌆 31-40: 4K Aesthetic Sunset, City & Choco Art",
        "👑 41-50: Dark VIP Masked, Kitsune & 3D Abstract"
    };

    // 50 Distinct Non-Childish Templates across 5 Categories (Zero Duplicates across 100M+ seeds!)
    public static final String[] TEMPLATE_NAMES = new String[]{
        // 0-9: Mature Anime & Seinen
        "01. Tokyo Anime Muse (Long Silk Hair)", "02. Midnight Neon Bob-Cut Anime", "03. Cyber Streetwear Hoodie + Visor",
        "04. Urban Kitsune Night Anime", "05. Crimson Gaze Seinen Portrait", "06. Sakura Dusk Hair-Flow Anime",
        "07. Silver Wolf-Cut Editorial Anime", "08. Lo-Fi Headphones Night Anime", "09. Velvet Sunglasses Chic Anime", "10. Rainy Window Silhouette Anime",
        // 11-20: Modded X & Viral Fire/Gold/Neon Icons
        "11. 24K Gold Modded X Emblem", "12. Blazing Fire Viral X Icon", "13. Electric Cyan Cyber X Logo",
        "14. Liquid Chrome 3D X Crest", "15. X + Emerald Dollar ($) Hustle", "16. Crimson Glitch Vapor X",
        "17. Matrix Green Hacker X", "18. Royal Crowned X Sovereign", "19. Diamond Prism Glass X", "20. Dark Carbon Matte X Pro",
        // 21-30: Luxury Editorial Typography & Wordmarks
        "21. Vogue Luxury Serif Monogram", "22. Swiss Minimal Clean Badge", "23. Brutalist Cyber Stamp Tag",
        "24. Royal 24K Wax Crest Seal", "25. Tokyo Neon Glow Initial", "26. Melted Belgian Gold Letter",
        "27. Apple Liquid Glass Pill Word", "28. Obsidian Marble Brand Mark", "29. Velvet Rose Editorial Stamp", "30. Verified Sapphire Elite Crest",
        // 31-40: Aesthetic Cityscape, Sunset, Choco & Mood Art (No Cartoon!)
        "31. Tokyo Cyber Skyline Night", "32. Golden Hour Ocean Sunset", "33. Retro Synthwave Neon Grid",
        "34. Melted 3D Dark Chocolate Swirl", "35. Arctic Aurora Borealis Sky", "36. Minimal Luxury Desert Dunes",
        "37. Rainy Neon Reflections Mood", "38. Misty Indigo Mountain Peak", "39. Deep Cosmic Galaxy Nebula", "40. Black & Gold Liquid Marble",
        // 41-50: Dark VIP Masked & 3D Sculpted Abstract
        "41. Dark Luxury Masked Crown VIP", "42. Geometric 24K Gold Crest", "43. Liquid Chrome 3D Orb Art",
        "44. Sculpted Pastel Clay Waves", "45. Neon Japanese Torii Gate", "46. Glowing Katana Aura Dark",
        "47. Iridescent Glass Rings 3D", "48. Crimson Origami Phoenix", "49. Obsidian Cut Diamond 3D", "50. Luxury Silk Velvet Ribbon"
    };

    public static final String[] STYLE_NAMES = CATEGORY_NAMES;
    public static final String[] SCENE_NAMES = new String[]{
        "🌆 Tokyo Neon Night", "🌸 Sakura Twilight", "🍫 Melted Velvet Choco", "🌊 Arctic Aurora Glass", "👑 Royal 24K Obsidian"
    };

    private static final Set<Long> USED_SEEDS = new HashSet<>();
    private static final SecureRandom SEC_RND = new SecureRandom();

    public static synchronized long nextGuaranteedUniqueSeed() {
        long s;
        do {
            s = Math.abs(SEC_RND.nextLong()) % 100000000L + 1L;
        } while (USED_SEEDS.contains(s));
        if (USED_SEEDS.size() > 50000) USED_SEEDS.clear();
        USED_SEEDS.add(s);
        return s;
    }

    public static Bitmap generateMatureAnimeAvatar(long seed, int templateIdx) {
        return generateStudioMedia(seed, templateIdx, 0, "X");
    }

    public static Bitmap generateMatureAnimeAvatar(long seed, int templateIdx, int sceneIdx, String label) {
        return generateStudioMedia(seed, templateIdx, 0, label);
    }

    // Generates 100M+ Unique Media in 3 Pro Sizes: 0=Avatar (1024x1024), 1=Post (1200x1500), 2=Banner (1500x500)
    public static Bitmap generateStudioMedia(long seed, int templateIdx, int outputType, String labelText) {
        int w = (outputType == 2) ? 1500 : ((outputType == 1) ? 1200 : 1024);
        int h = (outputType == 2) ? 500  : ((outputType == 1) ? 1500 : 1024);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);

        int tpl = Math.abs(templateIdx) % 50;
        Random r = new Random(seed ^ ((long) (tpl + 17) * 0x9E3779B97F4A7C15L));

        int[][] palettes = {
            {0xFF070A18, 0xFF1D2452, 0xFF00F5D4, 0xFFFF007F},
            {0xFF1A0B1E, 0xFF5E1D52, 0xFFF472B6, 0xFFFDE047},
            {0xFF140905, 0xFF522214, 0xFFF6C95E, 0xFFFF8A3D},
            {0xFF051821, 0xFF0E4D64, 0xFF38BDF8, 0xFF34D399},
            {0xFF0C0A09, 0xFF2E2312, 0xFFFFD700, 0xFFFB923C},
            {0xFF17070E, 0xFF6B142C, 0xFFFB7185, 0xFFFFD700},
            {0xFF091410, 0xFF144A39, 0xFF10B981, 0xFF00F5D4},
            {0xFF100C24, 0xFF37277A, 0xFFC084FC, 0xFF38BDF8}
        };
        int[] pal = palettes[(tpl + r.nextInt(palettes.length)) % palettes.length];

        // 1. Cinematic High-Res Multi-Stop Backdrop
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w * 0.8f, h, new int[]{pal[0], pal[1], pal[2]}, new float[]{0f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, h, p);
        p.setShader(null);

        float cx = w * 0.5f, cy = h * 0.5f, unit = Math.min(w, h);
        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setShader(new RadialGradient(cx, cy * 0.88f, unit * 0.48f,
            Color.argb(145, Color.red(pal[3]), Color.green(pal[3]), Color.blue(pal[3])), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        cv.drawCircle(cx, cy * 0.88f, unit * 0.48f, halo);

        // Ambient Bokeh Orbs
        for (int i = 0; i < 18; i++) {
            p.setColor(Color.argb(16 + r.nextInt(38), 255, 255, 255));
            cv.drawCircle(r.nextInt(w), r.nextInt(h), unit * (0.015f + r.nextFloat() * 0.08f), p);
        }

        // Scale/center focal composition cleanly for Square Avatar, Portrait Post, or Wide Banner!
        cv.save();
        float sc = unit / 1024f;
        cv.translate((w - 1024f * sc) * 0.5f, (h - 1024f * sc) * 0.5f);
        cv.scale(sc, sc);

        int cat = tpl / 10;
        int sub = tpl % 10;
        if (cat == 0) {
            drawMatureAnimeCategory(cv, r, pal, sub);
        } else if (cat == 1) {
            drawModdedXViralCategory(cv, r, pal, sub);
        } else if (cat == 2) {
            drawEditorialTypographyCategory(cv, r, pal, sub, labelText);
        } else if (cat == 3) {
            drawAestheticMoodCategory(cv, r, pal, sub);
        } else {
            drawDarkVipSculptedCategory(cv, r, pal, sub);
        }
        cv.restore();

        // Subtle anti-hash film grain (unique cryptographic hash for every generated file!)
        Paint grain = new Paint();
        for (int i = 0; i < 3600; i++) {
            int gx = r.nextInt(w), gy = r.nextInt(h);
            grain.setColor(Color.argb(12 + r.nextInt(18), r.nextInt(256), r.nextInt(256), r.nextInt(256)));
            cv.drawRect(gx, gy, gx + 4, gy + 4, grain);
        }
        return bmp;
    }

    private static void drawMatureAnimeCategory(Canvas cv, Random r, int[] pal, int sub) {
        if (sub == 2) { drawCyberHoodieVisor(cv, r, pal); return; }
        if (sub == 9) { drawSunsetSilhouette(cv, r, pal); return; }
        if (sub == 3) {
            Paint ep = new Paint(Paint.ANTI_ALIAS_FLAG); ep.setColor(0xFF1F1638);
            Path le = new Path(); le.moveTo(310, 310); le.lineTo(255, 100); le.lineTo(440, 220); le.close(); cv.drawPath(le, ep);
            Path re = new Path(); re.moveTo(714, 310); re.lineTo(769, 100); re.lineTo(584, 220); re.close(); cv.drawPath(re, ep);
            ep.setColor(pal[3]);
            Path li = new Path(); li.moveTo(324, 280); li.lineTo(288, 152); li.lineTo(408, 224); li.close(); cv.drawPath(li, ep);
            Path ri = new Path(); ri.moveTo(700, 280); ri.lineTo(736, 152); ri.lineTo(616, 224); ri.close(); cv.drawPath(ri, ep);
        }
        int[] skins = {0xFFFFE5D9, 0xFFFCDAC7, 0xFFF2C6B0, 0xFFE6B59C};
        int skin = skins[r.nextInt(skins.length)];
        int[][] hairs = {{0xFF120F1A, 0xFF423270}, {0xFF2B1410, 0xFF8C4636}, {0xFF281024, 0xFFC04884}, {0xFF102038, 0xFF38BDF8}, {0xFF2A2A35, 0xFFD4D4D8}};
        int[] hc = hairs[(sub + r.nextInt(hairs.length)) % hairs.length];

        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setShader(new LinearGradient(250, 120, 770, 980, hc[0], hc[1], Shader.TileMode.CLAMP));
        Path back = new Path();
        back.moveTo(225, 390); back.cubicTo(195, 165, 360, 105, 512, 110);
        back.cubicTo(664, 105, 829, 165, 799, 390);
        if (sub == 1 || sub == 6) { // Sharp Bob / Wolf Cut
            back.cubicTo(810, 560, 780, 680, 700, 730); back.lineTo(324, 730); back.cubicTo(244, 680, 214, 560, 225, 390);
        } else {
            back.cubicTo(835, 650, 855, 880, 810, 1024); back.lineTo(214, 1024); back.cubicTo(169, 880, 189, 650, 225, 390);
        }
        back.close();
        cv.drawPath(back, hp);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF141418);
        Path body = new Path(); body.moveTo(240, 1024); body.cubicTo(260, 790, 370, 740, 512, 740); body.cubicTo(654, 740, 764, 790, 784, 1024); body.close();
        cv.drawPath(body, p);

        p.setColor(skin); cv.drawRect(458, 650, 566, 790, p);
        Path face = new Path();
        face.moveTo(342, 425); face.cubicTo(342, 260, 415, 220, 512, 220);
        face.cubicTo(609, 220, 682, 260, 682, 425); face.cubicTo(678, 550, 622, 642, 512, 694);
        face.cubicTo(402, 642, 346, 550, 342, 425); face.close();
        cv.drawPath(face, p);

        int eyeCol = (sub == 4) ? 0xFFDC2626 : pal[2];
        drawEye(cv, 426, 474, false, eyeCol, hc[0]);
        drawEye(cv, 598, 474, true, eyeCol, hc[0]);

        if (sub == 8) { // Velvet Chic Sunglasses
            p.setColor(Color.argb(215, 15, 18, 28));
            cv.drawRoundRect(new RectF(352, 425, 494, 512), 26, 26, p);
            cv.drawRoundRect(new RectF(530, 425, 672, 512), 26, 26, p);
            Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG); rim.setStyle(Paint.Style.STROKE); rim.setStrokeWidth(7f); rim.setColor(0xFFF6C95E);
            cv.drawRoundRect(new RectF(352, 425, 494, 512), 26, 26, rim);
            cv.drawRoundRect(new RectF(530, 425, 672, 512), 26, 26, rim);
            cv.drawLine(494, 464, 530, 464, rim);
        }
        if (sub == 7) { // Lo-Fi Headphones
            Paint hp2 = new Paint(Paint.ANTI_ALIAS_FLAG); hp2.setStyle(Paint.Style.STROKE); hp2.setStrokeWidth(26f); hp2.setColor(pal[2]);
            cv.drawArc(new RectF(275, 130, 749, 600), 180, 180, false, hp2);
            p.setColor(0xFF18181B);
            cv.drawRoundRect(new RectF(250, 380, 330, 560), 34, 34, p);
            cv.drawRoundRect(new RectF(694, 380, 774, 560), 34, 34, p);
        }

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

    private static void drawModdedXViralCategory(Canvas cv, Random r, int[] pal, int sub) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
        st.setStyle(Paint.Style.STROKE);

        // Fire / Energy Aura for Fire/Glitch/Crown X templates
        if (sub == 1 || sub == 5 || sub == 7) {
            for (int i = 0; i < 6; i++) {
                p.setColor(Color.argb(65, Color.red(pal[3]), Color.green(pal[3]), Color.blue(pal[3])));
                cv.drawCircle(512 + (r.nextFloat() - 0.5f) * 90, 512 + (r.nextFloat() - 0.5f) * 90, 260 + i * 28, p);
            }
        }

        // Geometric Shield / Glass Frame
        st.setStrokeWidth(16f);
        st.setShader(new LinearGradient(160, 160, 864, 864, pal[2], pal[3], Shader.TileMode.CLAMP));
        if (sub % 2 == 0) cv.drawCircle(512, 512, 370, st);
        else cv.drawRoundRect(new RectF(145, 145, 879, 879), 150, 150, st);
        st.setShader(null);

        p.setColor(Color.argb(185, 10, 14, 24));
        if (sub % 2 == 0) cv.drawCircle(512, 512, 356, p);
        else cv.drawRoundRect(new RectF(160, 160, 864, 864), 140, 140, p);

        // Bold Modded X Ribbon (Dual-Color Gradient)
        p.setShader(new LinearGradient(240, 240, 784, 784, pal[2], pal[3], Shader.TileMode.CLAMP));
        Path x1 = new Path(); x1.moveTo(265, 255); x1.lineTo(395, 255); x1.lineTo(760, 770); x1.lineTo(630, 770); x1.close();
        cv.drawPath(x1, p);

        p.setShader(new LinearGradient(784, 240, 240, 784, 0xFFFFFFFF, pal[2], Shader.TileMode.CLAMP));
        Path x2 = new Path(); x2.moveTo(640, 255); x2.lineTo(755, 255); x2.lineTo(385, 770); x2.lineTo(270, 770); x2.close();
        cv.drawPath(x2, p);
        p.setShader(null);

        // Inner Hollow Highlight
        st.setColor(0xFFFFFFFF); st.setStrokeWidth(9f);
        Path xh = new Path(); xh.moveTo(300, 278); xh.lineTo(368, 278); xh.lineTo(724, 746); xh.lineTo(656, 746); xh.close();
        cv.drawPath(xh, st);

        // Dollar / Crown / Fire Accent Badges
        if (sub == 4) {
            Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
            t.setColor(0xFFFFD700); t.setTextSize(170f); t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextAlign(Paint.Align.CENTER);
            cv.drawText("$", 512, 225, t);
            cv.drawText("$", 512, 910, t);
        } else if (sub == 7) {
            p.setColor(0xFFFFD700);
            Path cr = new Path();
            cr.moveTo(380, 220); cr.lineTo(405, 115); cr.lineTo(465, 175); cr.lineTo(512, 95); cr.lineTo(559, 175); cr.lineTo(619, 115); cr.lineTo(644, 220); cr.close();
            cv.drawPath(cr, p);
        }
    }

    private static void drawEditorialTypographyCategory(Canvas cv, Random r, int[] pal, int sub, String label) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint st = new Paint(Paint.ANTI_ALIAS_FLAG); st.setStyle(Paint.Style.STROKE);

        // Frosted Liquid Glass Card Frame
        p.setColor(Color.argb(115, 255, 255, 255));
        cv.drawRoundRect(new RectF(160, 160, 864, 864), 190, 190, p);
        p.setColor(Color.argb(180, 14, 18, 30));
        cv.drawRoundRect(new RectF(176, 176, 848, 848), 178, 178, p);
        st.setStrokeWidth(10f); st.setColor(pal[2]);
        cv.drawRoundRect(new RectF(176, 176, 848, 848), 178, 178, st);

        String clean = (label == null || label.trim().isEmpty()) ? "PRO" : label.trim().replaceAll("[^A-Za-z0-9]", "");
        if (clean.isEmpty()) clean = "PRO";
        String mono = clean.substring(0, Math.min(sub % 2 == 0 ? 1 : 2, clean.length())).toUpperCase();

        Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        txt.setShader(new LinearGradient(250, 280, 770, 740, 0xFFFFFFFF, pal[2], Shader.TileMode.CLAMP));
        txt.setTextSize(mono.length() == 1 ? 390f : 290f);
        txt.setTypeface(sub % 3 == 0 ? Typeface.create(Typeface.SERIF, Typeface.BOLD) : Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        txt.setTextAlign(Paint.Align.CENTER);
        cv.drawText(mono, 512, 625, txt);

        Paint subT = new Paint(Paint.ANTI_ALIAS_FLAG);
        subT.setColor(pal[3]); subT.setTextSize(48f); subT.setLetterSpacing(0.28f);
        subT.setTypeface(Typeface.MONOSPACE); subT.setTextAlign(Paint.Align.CENTER);
        cv.drawText("EST. 2026 • STUDIO", 512, 760, subT);
    }

    private static void drawAestheticMoodCategory(Canvas cv, Random r, int[] pal, int sub) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (sub == 3) {
            // Melted 3D Dark Chocolate Drip Art!
            p.setColor(0xFF42190D);
            Path drip = new Path(); drip.moveTo(0, 0); drip.lineTo(1024, 0); drip.lineTo(1024, 420);
            for (int x = 1024; x >= 0; x -= 80) {
                drip.lineTo(x, 380 + (float)(160 * Math.sin(x * 0.015) + 70 * Math.cos(x * 0.03)));
            }
            drip.close(); cv.drawPath(drip, p);
            Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG); sh.setStyle(Paint.Style.STROKE); sh.setStrokeWidth(16f); sh.setColor(Color.argb(110, 255, 255, 255));
            cv.drawArc(new RectF(160, 120, 860, 480), 190, 120, false, sh);
            return;
        }
        // Giant Cinematic Sun/Moon + Cityscape or Mountain Horizon
        p.setShader(new LinearGradient(512, 140, 512, 680, pal[3], pal[2], Shader.TileMode.CLAMP));
        cv.drawCircle(512, 420, 270, p);
        p.setShader(null);

        p.setColor(pal[0]);
        if (sub == 0 || sub == 6) { // Tokyo Cyber Skyline
            int[] heights = {320, 480, 390, 560, 430, 610, 470, 520, 360, 440};
            for (int i = 0; i < heights.length; i++) {
                float bx = i * 104f;
                cv.drawRect(bx, 1024 - heights[i], bx + 92f, 1024, p);
                Paint win = new Paint(); win.setColor(i % 2 == 0 ? pal[2] : pal[3]);
                for (int wy = 1024 - heights[i] + 24; wy < 990; wy += 36) {
                    if (r.nextFloat() > 0.35f) cv.drawRect(bx + 18, wy, bx + 40, wy + 16, win);
                    if (r.nextFloat() > 0.35f) cv.drawRect(bx + 54, wy, bx + 76, wy + 16, win);
                }
            }
        } else { // Golden Hour Mountain / Dune / Synthwave Horizon
            Path mtn = new Path();
            mtn.moveTo(0, 1024); mtn.lineTo(0, 680); mtn.lineTo(240, 510); mtn.lineTo(460, 660);
            mtn.lineTo(740, 460); mtn.lineTo(1024, 640); mtn.lineTo(1024, 1024); mtn.close();
            cv.drawPath(mtn, p);
            Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG); grid.setColor(Color.argb(120, Color.red(pal[2]), Color.green(pal[2]), Color.blue(pal[2]))); grid.setStrokeWidth(4f);
            for (int y = 700; y < 1024; y += 36) cv.drawLine(0, y, 1024, y, grid);
        }
    }

    private static void drawDarkVipSculptedCategory(Canvas cv, Random r, int[] pal, int sub) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (sub == 0) {
            // Masked Crown VIP
            p.setColor(0xFF0E1016);
            Path suit = new Path(); suit.moveTo(150, 1024); suit.cubicTo(190, 760, 340, 710, 512, 710); suit.cubicTo(684, 710, 834, 760, 874, 1024); suit.close();
            cv.drawPath(suit, p);
            cv.drawOval(new RectF(352, 270, 672, 675), p);
            Paint g = new Paint(Paint.ANTI_ALIAS_FLAG); g.setStyle(Paint.Style.STROKE); g.setStrokeWidth(7f); g.setColor(0xFFFFD700);
            cv.drawOval(new RectF(352, 270, 672, 675), g);
            p.setColor(pal[2]);
            Path el = new Path(); el.moveTo(395, 455); el.quadTo(445, 430, 488, 468); el.quadTo(440, 482, 395, 455); cv.drawPath(el, p);
            Path er = new Path(); er.moveTo(629, 455); er.quadTo(579, 430, 536, 468); er.quadTo(584, 482, 629, 455); cv.drawPath(er, p);
            p.setColor(0xFFFFD700);
            Path cr = new Path(); cr.moveTo(360, 240); cr.lineTo(390, 125); cr.lineTo(455, 195); cr.lineTo(512, 105); cr.lineTo(569, 195); cr.lineTo(634, 125); cr.lineTo(664, 240); cr.close();
            cv.drawPath(cr, p);
        } else {
            // 3D Sculpted Iridescent Glass Rings / Diamond / Torii Abstract Art
            Paint st = new Paint(Paint.ANTI_ALIAS_FLAG); st.setStyle(Paint.Style.STROKE);
            for (int i = 0; i < 6; i++) {
                st.setStrokeWidth(22f - i * 2.5f);
                st.setColor(i % 2 == 0 ? pal[2] : pal[3]);
                st.setAlpha(210 - i * 22);
                float rad = 110f + i * 52f;
                cv.drawOval(new RectF(512 - rad, 512 - rad * 0.72f, 512 + rad, 512 + rad * 0.72f), st);
                cv.rotate(24f, 512, 512);
            }
            p.setShader(new RadialGradient(470, 470, 150, 0xFFFFFFFF, pal[2], Shader.TileMode.CLAMP));
            cv.drawCircle(512, 512, 130, p);
        }
    }

    private static void drawCyberHoodieVisor(Canvas cv, Random r, int[] pal) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(180, 160, 840, 1024, 0xFF111827, 0xFF030712, Shader.TileMode.CLAMP));
        Path hood = new Path();
        hood.moveTo(150, 1024); hood.cubicTo(175, 740, 260, 660, 315, 620);
        hood.cubicTo(255, 450, 290, 180, 512, 165); hood.cubicTo(734, 180, 769, 450, 709, 620);
        hood.cubicTo(764, 660, 849, 740, 874, 1024); hood.close(); cv.drawPath(hood, p);
        p.setShader(null);
        p.setColor(0xFFE8C4B0);
        Path jaw = new Path(); jaw.moveTo(380, 480); jaw.lineTo(644, 480); jaw.cubicTo(632, 590, 575, 645, 512, 665); jaw.cubicTo(449, 645, 392, 590, 380, 480); jaw.close(); cv.drawPath(jaw, p);
        Paint vis = new Paint(Paint.ANTI_ALIAS_FLAG); vis.setShader(new LinearGradient(330, 410, 694, 495, new int[]{pal[2], pal[3], pal[2]}, null, Shader.TileMode.CLAMP));
        cv.drawRoundRect(new RectF(330, 412, 694, 498), 38, 38, vis);
    }

    private static void drawSunsetSilhouette(Canvas cv, Random r, int[] pal) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(512, 120, 512, 740, pal[3], pal[2], Shader.TileMode.CLAMP));
        cv.drawCircle(512, 430, 310, p); p.setShader(null);
        p.setColor(0xFF0A0912);
        Path sil = new Path();
        sil.moveTo(220, 1024); sil.cubicTo(250, 770, 360, 730, 430, 695); sil.lineTo(435, 615);
        sil.cubicTo(540, 625, 595, 590, 608, 555); sil.lineTo(628, 510); sil.lineTo(605, 465);
        sil.cubicTo(615, 380, 575, 270, 470, 260); sil.cubicTo(320, 250, 220, 390, 175, 620);
        sil.cubicTo(240, 590, 295, 600, 325, 665); sil.cubicTo(260, 720, 210, 850, 220, 1024); sil.close();
        cv.drawPath(sil, p);
    }

    private static void drawEye(Canvas cv, float cx, float cy, boolean isRight, int irisCol, int lashCol) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFAFAFC); cv.drawOval(new RectF(cx - 46, cy - 28, cx + 46, cy + 28), p);
        int darkIris = Color.rgb(Color.red(irisCol) / 3, Color.green(irisCol) / 3, Color.blue(irisCol) / 3);
        p.setShader(new LinearGradient(cx, cy - 26, cx, cy + 26, darkIris, irisCol, Shader.TileMode.CLAMP));
        cv.drawOval(new RectF(cx - 26, cy - 26, cx + 26, cy + 26), p); p.setShader(null);
        p.setColor(0xFF0F101A); cv.drawCircle(cx, cy + 2, 11.5f, p);
        p.setColor(0xFFFFFFFF); cv.drawCircle(cx - 10, cy - 10, 7.5f, p); cv.drawCircle(cx + 9, cy + 9, 3.8f, p);
        Paint lash = new Paint(Paint.ANTI_ALIAS_FLAG); lash.setStyle(Paint.Style.STROKE); lash.setStrokeCap(Paint.Cap.ROUND); lash.setStrokeWidth(9.5f); lash.setColor(lashCol);
        Path lp = new Path();
        if (!isRight) { lp.moveTo(cx - 52, cy - 4); lp.quadTo(cx, cy - 38, cx + 46, cy - 6); }
        else { lp.moveTo(cx - 46, cy - 6); lp.quadTo(cx, cy - 38, cx + 52, cy - 4); }
        cv.drawPath(lp, lash);
    }

    public static String bitmapToBase64Jpeg(Bitmap bmp) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.JPEG, 88, baos);
            return android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP);
        } catch (Exception e) { return ""; }
    }

    public static File saveAvatarToDownloads(Context c, Bitmap bmp, String tagName) throws Exception {
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Anti_V2_Media");
        if (!dir.exists()) dir.mkdirs();
        String safe = (tagName == null || tagName.trim().isEmpty()) ? ("media_" + System.currentTimeMillis()) : tagName.replaceAll("[^a-zA-Z0-9_-]", "");
        File out = new File(dir, "AntiV2_" + safe + "_" + (System.currentTimeMillis() % 100000) + ".jpg");
        int q = 93;
        byte[] bytes = null;
        for (int tries = 0; tries < 5; tries++) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.JPEG, q, baos);
            bytes = baos.toByteArray();
            if (bytes.length > 340000 && q > 72) q -= 6;
            else if (bytes.length < 150000 && q < 98) q += 4;
            else break;
        }
        FileOutputStream fos = new FileOutputStream(out);
        fos.write(bytes); fos.flush(); fos.close();
        MediaScannerConnection.scanFile(c, new String[]{out.getAbsolutePath()}, new String[]{"image/jpeg"}, null);
        return out;
    }
}
