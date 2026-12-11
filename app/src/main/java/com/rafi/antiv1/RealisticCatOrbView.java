package com.rafi.antiv1;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;

public class RealisticCatOrbView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokeP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler animH = new Handler(Looper.getMainLooper());
    private boolean blinking = false;
    private boolean talking = false;
    private int talkFrames = 0;
    private int mood = 0; // 0=cute alert, 1=happy wink, 2=excited meow, 3=proud smirk
    private float earWiggle = 0f;
    private boolean running = false;

    private final Runnable lifeLoop = new Runnable() {
        @Override public void run() {
            if (!running || !isAttachedToWindow()) return;
            if (talkFrames > 0) {
                talkFrames--;
                talking = (talkFrames % 2 == 1);
                earWiggle = talking ? 3.5f : -2.0f;
                invalidate();
                animH.postDelayed(this, 130L);
            } else {
                talking = false;
                earWiggle = 0f;
                blinking = !blinking;
                invalidate();
                animH.postDelayed(this, blinking ? 150L : 3400L);
            }
        }
    };

    public RealisticCatOrbView(Context c) { super(c); init(); }
    public RealisticCatOrbView(Context c, AttributeSet a) { super(c, a); init(); }
    private void init() {
        strokeP.setStyle(Paint.Style.STROKE);
        strokeP.setStrokeCap(Paint.Cap.ROUND);
    }

    public String triggerSpeakAndNextMood() {
        mood = (mood + 1) % 4;
        talkFrames = 7;
        talking = true;
        animH.removeCallbacks(lifeLoop);
        animH.post(lifeLoop);
        String[] lines = {
            "Meow~ চলো ফাস্ট ইনকাম করি! 🐾",
            "Purr~ স্মুথ মুড অন! 🍫",
            "Mrrrow~ প্রোফাইল রেডি! ⚡",
            "Meow! আজকে টার্গেট ফিনিশ! 💰"
        };
        return lines[mood];
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true;
        animH.removeCallbacks(lifeLoop);
        animH.postDelayed(lifeLoop, 1800L);
    }

    @Override protected void onDetachedFromWindow() {
        running = false;
        animH.removeCallbacks(lifeLoop);
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w * 0.5f, cy = h * 0.52f, r = Math.min(w, h) * 0.44f;

        // 1. Glossy Chocolate-Gold Outer Halo Badge
        p.setShader(new RadialGradient(cx, cy, r * 1.12f, Color.parseColor("#3B1C10"), Color.parseColor("#140905"), Shader.TileMode.CLAMP));
        cv.drawCircle(cx, cy, r * 1.06f, p);
        p.setShader(null);
        strokeP.setColor(Color.parseColor("#F6C95E"));
        strokeP.setStrokeWidth(r * 0.085f);
        cv.drawCircle(cx, cy, r * 1.02f, strokeP);

        // 2. Realistic Pointed Cat Ears (Soft Ginger/Cream Fur + Pink Inner Ear)
        float ew = earWiggle * (r / 40f);
        Path lEar = new Path();
        lEar.moveTo(cx - r * 0.72f, cy - r * 0.25f);
        lEar.lineTo(cx - r * 0.66f - ew, cy - r * 0.96f);
        lEar.lineTo(cx - r * 0.16f, cy - r * 0.62f);
        lEar.close();
        Path rEar = new Path();
        rEar.moveTo(cx + r * 0.72f, cy - r * 0.25f);
        rEar.lineTo(cx + r * 0.66f + ew, cy - r * 0.96f);
        rEar.lineTo(cx + r * 0.16f, cy - r * 0.62f);
        rEar.close();

        p.setShader(new LinearGradient(cx, cy - r, cx, cy + r, Color.parseColor("#E6A96B"), Color.parseColor("#B56D3B"), Shader.TileMode.CLAMP));
        cv.drawPath(lEar, p);
        cv.drawPath(rEar, p);
        p.setShader(null);

        // Soft Pink Inner Ears
        p.setColor(Color.parseColor("#F5A9B8"));
        Path lIn = new Path();
        lIn.moveTo(cx - r * 0.62f, cy - r * 0.34f);
        lIn.lineTo(cx - r * 0.59f - ew * 0.7f, cy - r * 0.78f);
        lIn.lineTo(cx - r * 0.26f, cy - r * 0.56f);
        lIn.close();
        Path rIn = new Path();
        rIn.moveTo(cx + r * 0.62f, cy - r * 0.34f);
        rIn.lineTo(cx + r * 0.59f + ew * 0.7f, cy - r * 0.78f);
        rIn.lineTo(cx + r * 0.26f, cy - r * 0.56f);
        rIn.close();
        cv.drawPath(lIn, p);
        cv.drawPath(rIn, p);

        // 3. Soft 3D Shaded Realistic Cat Head (Cream-Ginger Tabby Radial Fur)
        p.setShader(new RadialGradient(cx - r * 0.15f, cy - r * 0.2f, r * 0.95f,
            new int[]{Color.parseColor("#FFF2DF"), Color.parseColor("#E8B079"), Color.parseColor("#A65E2E")},
            new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP));
        cv.drawOval(new RectF(cx - r * 0.80f, cy - r * 0.66f, cx + r * 0.80f, cy + r * 0.72f), p);
        p.setShader(null);

        // Subtle Forehead Tabby 'M' Stripes
        strokeP.setColor(Color.parseColor("#8C4A22"));
        strokeP.setStrokeWidth(r * 0.06f);
        cv.drawLine(cx, cy - r * 0.60f, cx, cy - r * 0.38f, strokeP);
        cv.drawLine(cx - r * 0.15f, cy - r * 0.56f, cx - r * 0.10f, cy - r * 0.39f, strokeP);
        cv.drawLine(cx + r * 0.15f, cy - r * 0.56f, cx + r * 0.10f, cy - r * 0.39f, strokeP);

        // Soft Cream Muzzle Cheeks
        p.setColor(Color.parseColor("#FFF8EE"));
        cv.drawCircle(cx - r * 0.18f, cy + r * 0.26f, r * 0.22f, p);
        cv.drawCircle(cx + r * 0.18f, cy + r * 0.26f, r * 0.22f, p);

        // 4. Lifelike Glossy Cat Eyes (Emerald-Amber Iris + Vertical Slit Pupil + Dual Catchlights!)
        float eyeY = cy - r * 0.06f;
        float eyeDx = r * 0.32f;
        if (blinking) {
            strokeP.setColor(Color.parseColor("#2B160B"));
            strokeP.setStrokeWidth(r * 0.08f);
            cv.drawArc(new RectF(cx - eyeDx - r * 0.16f, eyeY - r * 0.06f, cx - eyeDx + r * 0.16f, eyeY + r * 0.12f), 15, 150, false, strokeP);
            cv.drawArc(new RectF(cx + eyeDx - r * 0.16f, eyeY - r * 0.06f, cx + eyeDx + r * 0.16f, eyeY + r * 0.12f), 15, 150, false, strokeP);
        } else {
            drawRealisticEye(cv, cx - eyeDx, eyeY, r * 0.18f);
            drawRealisticEye(cv, cx + eyeDx, eyeY, r * 0.18f);
        }

        // 5. Cute Pink Triangle Nose
        p.setColor(Color.parseColor("#F0768B"));
        Path nose = new Path();
        nose.moveTo(cx - r * 0.11f, cy + r * 0.14f);
        nose.lineTo(cx + r * 0.11f, cy + r * 0.14f);
        nose.lineTo(cx, cy + r * 0.25f);
        nose.close();
        cv.drawPath(nose, p);

        // 6. Animated Talking Mouth (Opens with pink tongue when meowing/speaking!)
        if (talking) {
            p.setColor(Color.parseColor("#5C1524"));
            cv.drawOval(new RectF(cx - r * 0.15f, cy + r * 0.28f, cx + r * 0.15f, cy + r * 0.52f), p);
            p.setColor(Color.parseColor("#FF7A95"));
            cv.drawOval(new RectF(cx - r * 0.09f, cy + r * 0.38f, cx + r * 0.09f, cy + r * 0.50f), p);
        } else {
            strokeP.setColor(Color.parseColor("#4A2511"));
            strokeP.setStrokeWidth(r * 0.065f);
            cv.drawArc(new RectF(cx - r * 0.22f, cy + r * 0.18f, cx, cy + r * 0.38f), 15, 145, false, strokeP);
            cv.drawArc(new RectF(cx, cy + r * 0.18f, cx + r * 0.22f, cy + r * 0.38f), 20, 145, false, strokeP);
        }

        // 7. Delicate Realistic Whiskers
        strokeP.setColor(Color.parseColor("#FFF7ED"));
        strokeP.setStrokeWidth(r * 0.036f);
        cv.drawLine(cx - r * 0.42f, cy + r * 0.22f, cx - r * 0.86f, cy + r * 0.14f, strokeP);
        cv.drawLine(cx - r * 0.42f, cy + r * 0.30f, cx - r * 0.86f, cy + r * 0.32f, strokeP);
        cv.drawLine(cx + r * 0.42f, cy + r * 0.22f, cx + r * 0.86f, cy + r * 0.14f, strokeP);
        cv.drawLine(cx + r * 0.42f, cy + r * 0.30f, cx + r * 0.86f, cy + r * 0.32f, strokeP);
    }

    private void drawRealisticEye(Canvas cv, float ex, float ey, float er) {
        p.setColor(Color.parseColor("#1D140E"));
        cv.drawCircle(ex, ey, er * 1.06f, p);
        p.setShader(new RadialGradient(ex, ey, er, Color.parseColor("#6EE7B7"), Color.parseColor("#047857"), Shader.TileMode.CLAMP));
        cv.drawCircle(ex, ey, er * 0.94f, p);
        p.setShader(null);
        p.setColor(Color.parseColor("#0B0A0D"));
        cv.drawOval(new RectF(ex - er * 0.32f, ey - er * 0.72f, ex + er * 0.32f, ey + er * 0.72f), p);
        p.setColor(Color.WHITE);
        cv.drawCircle(ex - er * 0.32f, ey - er * 0.32f, er * 0.26f, p);
        cv.drawCircle(ex + er * 0.28f, ey + er * 0.28f, er * 0.12f, p);
    }
}
