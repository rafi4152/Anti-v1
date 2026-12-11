package com.rafi.antiv1;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebStorage;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;

public class IcuRoomDialog {

    private static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    public static void show(final Context ctx, final Runnable onRefreshApp) {
        final ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(ctx);
        final Typeface tf = ThemeMorphEngine.getFontTypeface(ctx, ConfigStore.getFontIndex(ctx));
        final Handler h = new Handler(Looper.getMainLooper());

        ScrollView sv = new ScrollView(ctx);
        sv.setBackgroundColor(Color.parseColor("#0A0D16"));
        LinearLayout lay = new LinearLayout(ctx);
        lay.setOrientation(LinearLayout.VERTICAL);
        lay.setPadding(dp(ctx, 14), dp(ctx, 14), dp(ctx, 14), dp(ctx, 18));
        final AlertDialog dlg = new AlertDialog.Builder(ctx).setView(sv).create();

        TextView head = new TextView(ctx);
        head.setText("🏥 Anti V2 ICU Room — Deep Self-Fix & Diagnostics");
        head.setTextColor(Color.parseColor("#00F5D4"));
        head.setTextSize(14f); head.setTypeface(tf, Typeface.BOLD);
        head.setPadding(0, 0, 0, dp(ctx, 8));
        lay.addView(head);

        // 1. Live System Health Snapshot
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long maxMb = rt.maxMemory() / (1024 * 1024);
        final TextView tvHealth = new TextView(ctx);
        tvHealth.setText(
            "🩺 SYSTEM HEALTH AUDIT\n" +
            "• Engine: " + CromiteBridge.getActiveWebViewEngineInfo(ctx) + "\n" +
            "• Profiles: " + ProfileDatabase.loadProfiles(ctx).length() + " | Active Slots: " + SlotManager.count(ctx) + "/10\n" +
            "• RAM Used: " + usedMb + " MB / " + maxMb + " MB\n" +
            "• Auto-Morph: " + (ConfigStore.isAutoMorphEnabled(ctx) ? "ON" : "OFF") + " | Border Light: Mode " + ConfigStore.getLightingMode(ctx) + "\n" +
            "• Auto-Persona Fill: " + (ConfigStore.isAutoPersonaFillEnabled(ctx) ? "ON" : "OFF")
        );
        tvHealth.setTextColor(Color.parseColor("#E2E8F0"));
        tvHealth.setTextSize(11f);
        tvHealth.setBackgroundResource(R.drawable.bg_card_obsidian);
        tvHealth.setPadding(dp(ctx, 10), dp(ctx, 9), dp(ctx, 10), dp(ctx, 9));
        lay.addView(tvHealth);

        // 2. Live Token / @Username Checker Lab (See raw HTTP codes!)
        TextView tLab = new TextView(ctx);
        tLab.setText("\n🔬 Live Account Checker Lab (Raw HTTP Trace)");
        tLab.setTextColor(Color.parseColor("#F6C95E")); tLab.setTextSize(12f); tLab.setTypeface(tf, Typeface.BOLD);
        lay.addView(tLab);

        final EditText etLabIn = new EditText(ctx);
        etLabIn.setHint("@username বা auth_token পেস্ট করে টেস্ট করো...");
        etLabIn.setTextColor(Color.WHITE); etLabIn.setHintTextColor(Color.parseColor("#94A3B8"));
        etLabIn.setTextSize(11.5f); etLabIn.setBackgroundResource(R.drawable.bg_input_dark);
        etLabIn.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));
        lay.addView(etLabIn);

        final TextView tvLabOut = new TextView(ctx);
        tvLabOut.setText("Result এখানে দেখাবে...");
        tvLabOut.setTextColor(Color.parseColor("#38BDF8")); tvLabOut.setTextSize(10.5f);
        tvLabOut.setPadding(0, dp(ctx, 5), 0, dp(ctx, 8));

        Button bRunLab = mkBtn(ctx, "⚡ Run 5-Stage Authentic Check", R.drawable.bg_btn_cyan, Color.parseColor("#04131C"), tf);
        bRunLab.setOnClickListener(v -> {
            String raw = etLabIn.getText().toString().trim();
            if (raw.isEmpty()) return;
            tvLabOut.setText("⏳ Checking all 5 stages...");
            new Thread(() -> {
                CredentialParser.Parsed p = CredentialParser.parseLine(raw);
                String tok = !p.authToken.isEmpty() ? p.authToken : (raw.length() >= 30 ? raw : "");
                String usr = !p.user.isEmpty() ? p.user : (tok.isEmpty() ? raw.replace("@", "") : "");
                AccountCheckerEngine.Result r = AccountCheckerEngine.checkSingleTokenSafe(tok, usr, true);
                h.post(() -> tvLabOut.setText("VERDICT: " + r.status + " | @" + r.username + "\n" + r.debugTrace));
            }).start();
        });
        lay.addView(bRunLab);
        lay.addView(tvLabOut);

        // 3. Emergency Multi-Rope Rescue Buttons
        TextView tRes = new TextView(ctx);
        tRes.setText("🛠️ Emergency Rescue Controls");
        tRes.setTextColor(Color.parseColor("#FB7185")); tRes.setTextSize(12f); tRes.setTypeface(tf, Typeface.BOLD);
        tRes.setPadding(0, dp(ctx, 4), 0, dp(ctx, 6));
        lay.addView(tRes);

        Button bKillSlots = mkBtn(ctx, "⏹ Force-Clear Stuck Slot Locks (Reset 0/10)", R.drawable.bg_btn_danger, Color.WHITE, tf);
        bKillSlots.setOnClickListener(v -> {
            SlotManager.stopAll(ctx);
            Toast.makeText(ctx, "✅ সব আটকে থাকা স্লট লক রিসেট হয়েছে!", Toast.LENGTH_SHORT).show();
            if (onRefreshApp != null) onRefreshApp.run();
        });
        lay.addView(bKillSlots);

        Button bMaxSmooth = mkBtn(ctx, "⚡ Force 120Hz Turbo Mode (Lights OFF + Clean Cache)", R.drawable.bg_btn_primary, Color.parseColor("#1A0B05"), tf);
        bMaxSmooth.setOnClickListener(v -> {
            ConfigStore.setLightingMode(ctx, 4);
            ConfigStore.setDjLightingEnabled(ctx, false);
            ConfigStore.setAutoMorphEnabled(ctx, false);
            try { WebStorage.getInstance().deleteAllData(); } catch (Throwable ignored) {}
            Toast.makeText(ctx, "⚡ 120Hz Turbo Smooth Mode চালু হয়েছে!", Toast.LENGTH_LONG).show();
            if (onRefreshApp != null) onRefreshApp.run();
        });
        lay.addView(bMaxSmooth);

        Button bReindex = mkBtn(ctx, "🔢 Rebuild Profile Serial Numbers (1, 2, 3...)", R.drawable.bg_btn_gold, Color.parseColor("#1A0B05"), tf);
        bReindex.setOnClickListener(v -> {
            try {
                JSONArray a = ProfileDatabase.loadProfiles(ctx);
                for (int i = 0; i < a.length(); i++) a.getJSONObject(i).put("serial", i + 1);
                ProfileDatabase.saveProfiles(ctx, a);
                Toast.makeText(ctx, "✅ " + a.length() + "টি প্রোফাইলের সিরিয়াল ঠিক করা হয়েছে!", Toast.LENGTH_SHORT).show();
                if (onRefreshApp != null) onRefreshApp.run();
            } catch (Exception ignored) {}
        });
        lay.addView(bReindex);

        Button bIpTest = mkBtn(ctx, "📡 Check Live SIM / Wi-Fi IP Quality", R.drawable.bg_btn_surface, Color.WHITE, tf);
        bIpTest.setOnClickListener(v -> {
            tvLabOut.setText("⏳ Checking IP...");
            new Thread(() -> {
                String res = AccountCheckerEngine.fetchLiveIpAndLog(ctx);
                h.post(() -> tvLabOut.setText(res));
            }).start();
        });
        lay.addView(bIpTest);
        Button bTube = mkBtn(ctx, "💡 Cycle Tube-Light Style (Neon / Emerald / Choco / OFF)", R.drawable.bg_btn_purple, Color.WHITE, tf);
        bTube.setOnClickListener(v -> {
            int nxt = (ConfigStore.getLightingMode(ctx) + 1) % 5;
            ConfigStore.setLightingMode(ctx, nxt);
            ConfigStore.setDjLightingEnabled(ctx, nxt != 4);
            Toast.makeText(ctx, "💡 Tube-Light Mode: " + (nxt == 4 ? "OFF" : ("Style #" + (nxt + 1))), Toast.LENGTH_SHORT).show();
            if (onRefreshApp != null) onRefreshApp.run();
        });
        lay.addView(bTube);

        Button bCrashLog = mkBtn(ctx, "📜 View Crash Log (ক্র্যাশ ডিবাগ রিপোর্ট)", R.drawable.bg_btn_surface, Color.WHITE, tf);
        bCrashLog.setOnClickListener(v -> {
            try {
                java.io.File lf = new java.io.File(ProfileDatabase.getDbRoot(ctx), "icu_crash_log.txt");
                if (!lf.exists()) { tvLabOut.setText("✅ কোনো ক্র্যাশ লগ পাওয়া যায়নি (Clean!)"); return; }
                java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(lf), "UTF-8"));
                StringBuilder sb = new StringBuilder(); String l;
                while ((l = br.readLine()) != null) sb.append(l).append("\n");
                br.close();
                String out = sb.toString();
                tvLabOut.setText(out.length() > 1400 ? out.substring(out.length() - 1400) : out);
            } catch (Exception e) { tvLabOut.setText("Err: " + e.getMessage()); }
        });
        lay.addView(bCrashLog);


        // 4. Direct Raw Config JSON Editor (Edit ANY hidden setting directly!)
        TextView tCfg = new TextView(ctx);
        tCfg.setText("\n⚙️ Direct Config JSON Editor (যেকোনো সেটিং সরাসরি এডিট করো)");
        tCfg.setTextColor(Color.parseColor("#A78BFA")); tCfg.setTextSize(11.5f); tCfg.setTypeface(tf, Typeface.BOLD);
        lay.addView(tCfg);

        final EditText etJson = new EditText(ctx);
        etJson.setText(ConfigStore.dumpRawJson(ctx));
        etJson.setTextColor(Color.parseColor("#A7F3D0"));
        etJson.setTextSize(10.5f); etJson.setTypeface(Typeface.MONOSPACE);
        etJson.setMinLines(5); etJson.setMaxLines(10);
        etJson.setBackgroundResource(R.drawable.bg_input_dark);
        etJson.setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 8), dp(ctx, 8));
        lay.addView(etJson);

        Button bSaveJson = mkBtn(ctx, "💾 Save Raw Config JSON & Apply", R.drawable.bg_btn_primary, Color.parseColor("#1A0B05"), tf);
        bSaveJson.setOnClickListener(v -> {
            if (ConfigStore.saveRawJson(ctx, etJson.getText().toString())) {
                Toast.makeText(ctx, "✅ Raw Config সেভ ও অ্যাপ্লাই হয়েছে!", Toast.LENGTH_SHORT).show();
                if (onRefreshApp != null) onRefreshApp.run();
            } else {
                Toast.makeText(ctx, "❌ JSON ফরম্যাটে ভুল আছে!", Toast.LENGTH_LONG).show();
            }
        });
        lay.addView(bSaveJson);

        Button bCopyDiag = mkBtn(ctx, "📋 Copy Diagnostic Report", R.drawable.bg_btn_surface, Color.WHITE, tf);
        bCopyDiag.setOnClickListener(v -> {
            String rep = tvHealth.getText() + "\n\n" + tvLabOut.getText() + "\n\n" + ConfigStore.dumpRawJson(ctx);
            ((ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("AntiV2 ICU", rep));
            Toast.makeText(ctx, "📋 ICU রিপোর্ট কপি হয়েছে ✓", Toast.LENGTH_SHORT).show();
        });
        lay.addView(bCopyDiag);

        Button bClose = mkBtn(ctx, "✕ Close ICU Room", R.drawable.bg_btn_danger, Color.WHITE, tf);
        bClose.setOnClickListener(v -> dlg.dismiss());
        lay.addView(bClose);

        sv.addView(lay);
        dlg.show();
    }

    private static Button mkBtn(Context c, String txt, int bg, int col, Typeface tf) {
        Button b = new Button(c);
        b.setText(txt); b.setTextColor(col); b.setAllCaps(false); b.setTextSize(11f); b.setTypeface(tf, Typeface.BOLD);
        b.setBackgroundResource(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 37));
        lp.setMargins(0, dp(c, 5), 0, 0);
        b.setLayoutParams(lp);
        return b;
    }
}
