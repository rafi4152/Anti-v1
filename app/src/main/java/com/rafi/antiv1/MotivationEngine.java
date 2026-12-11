package com.rafi.antiv1;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Random;

public class MotivationEngine {
    private static final long IDLE_REFRESH_MS = 5L * 60L * 1000L;
    private static JSONObject SEEDS = null;

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("ANTIV1_PREFS", Context.MODE_PRIVATE);
    }

    private static JSONObject loadSeeds(Context c) {
        if (SEEDS != null) return SEEDS;
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(c.getAssets().open("motivation_seeds_v4.json"), "UTF-8"));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = br.readLine()) != null) sb.append(l);
            br.close();
            SEEDS = new JSONObject(sb.toString());
            return SEEDS;
        } catch (Exception e) { return new JSONObject(); }
    }

    public static int getTotalCount(Context c) {
        JSONObject s = loadSeeds(c);
        JSONArray o = s.optJSONArray("openers"), m = s.optJSONArray("middles"), e = s.optJSONArray("closers");
        if (o != null && m != null && e != null && o.length() > 0 && m.length() > 0 && e.length() > 0) {
            return o.length() * m.length() * e.length();
        }
        return 50000;
    }

    public static String getByIndex(Context c, int idx) {
        JSONObject s = loadSeeds(c);
        JSONArray o = s.optJSONArray("openers"), m = s.optJSONArray("middles"), e = s.optJSONArray("closers");
        if (o != null && m != null && e != null && o.length() > 0 && m.length() > 0 && e.length() > 0) {
            int safe = Math.abs(idx);
            int oi = (safe / (m.length() * e.length())) % o.length();
            int mi = (safe / e.length()) % m.length();
            int ei = safe % e.length();
            return o.optString(oi) + " " + m.optString(mi) + " " + e.optString(ei);
        }
        return "🤲 বিছমিল্লাহ! আউযুবিল্লাহি মিনাশ শাইতানির রাজিম — আজই গেম বদলাবে! 🚀🔥";
    }

    public static long getBdtEarned(Context c) { return sp(c).getLong("m_bdt", 0L); }
    public static long getBdtGoal(Context c) { return sp(c).getLong("m_goal", 100000L); }
    public static void addBdt(Context c, long amt) {
        sp(c).edit().putLong("m_bdt", getBdtEarned(c) + amt).apply();
        DailyPointsEngine.award(c, 50, "Sale Logged");
    }

    public static String getCurrentOrIdleQuote(Context c) {
        SharedPreferences p = sp(c);
        int idx = p.getInt("m_cur_idx", -1);
        long ts = p.getLong("m_cur_ts", 0L);
        if (idx < 0 || (System.currentTimeMillis() - ts) >= IDLE_REFRESH_MS) {
            return advanceQuoteOnRead(c, false);
        }
        return getByIndex(c, idx);
    }

    public static String advanceQuoteOnRead(Context c, boolean givePoints) {
        SharedPreferences p = sp(c);
        int total = Math.max(1, getTotalCount(c));
        Random r = new Random();
        int chosen = r.nextInt(total);
        try {
            JSONObject seen = new JSONObject(p.getString("m_seen_map", "{}"));
            for (int tries = 0; tries < 80; tries++) {
                int cand = r.nextInt(total);
                if (seen.optInt(String.valueOf(cand), 0) == 0) { chosen = cand; break; }
            }
            if (seen.length() > 8000) seen = new JSONObject();
            seen.put(String.valueOf(chosen), seen.optInt(String.valueOf(chosen), 0) + 1);
            p.edit().putInt("m_cur_idx", chosen).putLong("m_cur_ts", System.currentTimeMillis()).putString("m_seen_map", seen.toString()).apply();
        } catch (Exception ignored) {
            p.edit().putInt("m_cur_idx", chosen).putLong("m_cur_ts", System.currentTimeMillis()).apply();
        }
        if (givePoints) DailyPointsEngine.award(c, 10, "Motivation Boost");
        return getByIndex(c, chosen);
    }

    public static void showNonIntrusivePopupBanner(final Activity act, final FrameLayout rootFrame) {
        showNonIntrusivePopupBanner(act, rootFrame, false);
    }

    // 20s Contrast Overlay — Does NOT vanish on accidental tap! Swipe UP smoothly to dismiss (or tap ✕)!
    public static void showNonIntrusivePopupBanner(final Activity act, final FrameLayout rootFrame, boolean forceShow) {
        if (act == null || rootFrame == null || act.isFinishing() || act.isDestroyed()) return;
        if (!forceShow && !ConfigStore.isMotiPopupEnabled(act)) return;

        SharedPreferences p = sp(act);
        long now = System.currentTimeMillis();
        long minCooldownMs = Math.max(2L * 60L * 1000L, ConfigStore.getMotiPopupMinutes(act) * 60L * 1000L);
        long lastShown = p.getLong("m_last_popup_ts", 0L);
        if (!forceShow && lastShown > 0L && (now - lastShown) < minCooldownMs) {
            return;
        }
        p.edit().putLong("m_last_popup_ts", now).apply();

        final String quote = advanceQuoteOnRead(act, true);
        final float d = act.getResources().getDisplayMetrics().density;
        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(act);
        Typeface tf = ThemeMorphEngine.getFontTypeface(act, ConfigStore.getFontIndex(act));

        View existing = rootFrame.findViewWithTag("anti_moti_popup");
        if (existing != null) rootFrame.removeView(existing);

        boolean useEmerald = (Color.blue(th.bgMain) > Color.red(th.bgMain) + 15);
        int bgTop = Color.parseColor(useEmerald ? "#064E3B" : "#0F172A");
        int bgMid = Color.parseColor(useEmerald ? "#043927" : "#1E293B");
        int bgBot = Color.parseColor(useEmerald ? "#022C22" : "#0B132B");
        int borderAccent = Color.parseColor(useEmerald ? "#34D399" : "#00F5D4");
        int titleAccent = Color.parseColor(useEmerald ? "#6EE7B7" : "#38BDF8");

        final LinearLayout msgBubble = new LinearLayout(act);
        msgBubble.setTag("anti_moti_popup");
        msgBubble.setOrientation(LinearLayout.VERTICAL);
        msgBubble.setBackground(new ThemeMorphEngine.Melted3DClayDrawable(
            bgTop, bgMid, bgBot, borderAccent, titleAccent, 20, 2, d, false, true
        ));
        msgBubble.setElevation(18f * d);
        msgBubble.setPadding(Math.round(14f * d), Math.round(11f * d), Math.round(14f * d), Math.round(12f * d));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        int mH = Math.round(12f * d);
        lp.setMargins(mH, Math.round(48f * d), mH, 0);
        msgBubble.setLayoutParams(lp);

        LinearLayout topRow = new LinearLayout(act);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tSender = new TextView(act);
        tSender.setText("💎 Anti V2 Power Alert • ↑ উপরে ধাক্কা দিলে সরে যাবে");
        tSender.setTextColor(titleAccent);
        tSender.setTextSize(10.0f);
        tSender.setTypeface(tf, Typeface.BOLD);
        tSender.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tDismiss = new TextView(act);
        tDismiss.setText(" ✕ ");
        tDismiss.setTextColor(Color.parseColor("#CBD5E1"));
        tDismiss.setTextSize(13f);
        tDismiss.setTypeface(tf, Typeface.BOLD);
        topRow.addView(tSender);
        topRow.addView(tDismiss);

        TextView tBody = new TextView(act);
        tBody.setText(quote);
        tBody.setTextColor(Color.parseColor("#F8FAFC"));
        tBody.setTextSize(12.2f);
        tBody.setTypeface(tf, Typeface.BOLD);
        tBody.setPadding(0, Math.round(4f * d), 0, 0);

        msgBubble.addView(topRow);
        msgBubble.addView(tBody);

        msgBubble.setTranslationY(-110f * d);
        msgBubble.setAlpha(0f);
        rootFrame.addView(msgBubble);

        HapticEngine.play(act, msgBubble, HapticEngine.PATTERN_TAP);
        msgBubble.animate()
            .translationY(0f)
            .alpha(0.98f)
            .setInterpolator(new DecelerateInterpolator(1.8f))
            .setDuration(420)
            .withLayer()
            .start();

        final boolean[] dismissed = new boolean[]{false};
        final Handler h = new Handler(Looper.getMainLooper());
        final Runnable dismissTask = () -> {
            if (dismissed[0]) return;
            dismissed[0] = true;
            if (msgBubble.getParent() != null) {
                msgBubble.animate()
                    .translationY(-130f * d)
                    .alpha(0f)
                    .setInterpolator(new AccelerateInterpolator(1.6f))
                    .setDuration(280)
                    .withEndAction(() -> {
                        if (msgBubble.getParent() != null) rootFrame.removeView(msgBubble);
                    }).start();
            }
        };

        h.postDelayed(dismissTask, Math.max(20000L, ConfigStore.getMotiDurationSec(act) * 1000L));

        tDismiss.setOnClickListener(v -> {
            h.removeCallbacks(dismissTask);
            dismissTask.run();
        });

        // Swipe-UP gesture to dismiss smoothly (accidental single tap just pulses gently, keeping it readable!)
        final float[] downY = new float[1];
        msgBubble.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downY[0] = ev.getRawY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dy = ev.getRawY() - downY[0];
                    if (dy < 0) {
                        v.setTranslationY(dy);
                        v.setAlpha(Math.max(0.25f, 1f + (dy / (120f * d))));
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    float totalDy = ev.getRawY() - downY[0];
                    if (totalDy < -28f * d) {
                        h.removeCallbacks(dismissTask);
                        dismissTask.run();
                    } else {
                        // Gentle pulse bounce so accidental click never hides it!
                        v.animate().translationY(0f).alpha(0.98f).scaleX(1.02f).scaleY(1.02f).setDuration(140)
                         .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()).start();
                    }
                    return true;
            }
            return false;
        });

        msgBubble.setOnLongClickListener(v -> {
            ((ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Power Motivation", quote));
            Toast.makeText(act, "📋 মোটিভেশন কপি হয়েছে ✓", Toast.LENGTH_SHORT).show();
            return true;
        });
    }
}
