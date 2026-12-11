package com.rafi.antiv1;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class DailyPointsEngine {

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("ANTIV1_PREFS", Context.MODE_PRIVATE);
    }

    private static String todayBd() {
        SimpleDateFormat s = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        s.setTimeZone(TimeZone.getTimeZone("Asia/Dhaka"));
        return s.format(new Date());
    }

    private static void ensureToday(Context c) {
        SharedPreferences p = sp(c);
        String today = todayBd();
        String last = p.getString("dp_date", "");
        if (!today.equals(last)) {
            int streak = p.getInt("dp_streak", 0);
            int prevPts = p.getInt("dp_today_pts", 0);
            int target = p.getInt("dp_target", 500);
            if (!last.isEmpty() && prevPts >= target) streak++;
            else if (!last.isEmpty() && prevPts == 0) streak = 0;
            p.edit().putString("dp_date", today).putInt("dp_today_pts", 0).putBoolean("dp_hit_today", false).putInt("dp_streak", streak).apply();
        }
    }

    public static int getTodayPoints(Context c) { ensureToday(c); return sp(c).getInt("dp_today_pts", 0); }
    public static int getDailyTarget(Context c) { return sp(c).getInt("dp_target", 500); }
    public static long getLifetimePoints(Context c) { return sp(c).getLong("dp_lifetime_pts", 0L); }
    public static int getStreakDays(Context c) { ensureToday(c); return sp(c).getInt("dp_streak", 0); }

    public static String getRankBadge(Context c) {
        long life = getLifetimePoints(c);
        if (life >= 10000) return "👑 Choco Emperor";
        if (life >= 5000)  return "💎 Commander";
        if (life >= 2000)  return "🎯 Sniper";
        if (life >= 600)   return "⚡ Hustler";
        return "🍫 Striker";
    }

    public static String award(Context c, int pts, String label) {
        ensureToday(c);
        SharedPreferences p = sp(c);
        int cur = p.getInt("dp_today_pts", 0) + pts;
        int target = p.getInt("dp_target", 500);
        long life = p.getLong("dp_lifetime_pts", 0L) + pts;
        boolean alreadyHit = p.getBoolean("dp_hit_today", false);
        String bonusMsg = "";
        if (!alreadyHit && cur >= target) {
            cur += 100; life += 100;
            p.edit().putBoolean("dp_hit_today", true).apply();
            bonusMsg = " 🏆 DAILY TARGET HIT (+100 BONUS!)";
        }
        p.edit().putInt("dp_today_pts", cur).putLong("dp_lifetime_pts", life).apply();
        return "⚡ +" + pts + " pts (" + label + ") • আজ: " + cur + "/" + target + bonusMsg;
    }
}
