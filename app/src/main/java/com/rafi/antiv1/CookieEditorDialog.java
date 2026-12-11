package com.rafi.antiv1;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import java.util.LinkedHashMap;

public class CookieEditorDialog {

    private static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    private static void copyClip(Context c, String lbl, String val) {
        if (val == null || val.trim().isEmpty()) { Toast.makeText(c, lbl + " খালি!", Toast.LENGTH_SHORT).show(); return; }
        ((android.content.ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(lbl, val));
        HapticEngine.play(c, HapticEngine.PATTERN_TAP);
        Toast.makeText(c, "📋 " + lbl + " কপি হয়েছে ✓", Toast.LENGTH_SHORT).show();
    }

    public static void show(final Context ctx, final JSONObject profile, final boolean inBrowserLive, final Runnable onSavedAndReload) {
        if (profile == null) return;
        final String pid = profile.optString("id", "");
        JSONObject live = inBrowserLive ? CookieVault.readLiveCookies() : new JSONObject();

        final String curUser = profile.optString("x_user", "");
        final String curPass = profile.optString("x_pass", "");
        final String curEmail = profile.optString("x_email", "");
        final String curNote = profile.optString("note", "");

        String hdr = inBrowserLive ? live.optString("header", "") : "";
        if (hdr.isEmpty()) hdr = profile.optString("cookies_header", "");
        final String curTok = !live.optString("authToken").isEmpty() ? live.optString("authToken") : profile.optString("auth_token", "");
        if (hdr.isEmpty() && !curTok.isEmpty()) hdr = "auth_token=" + curTok + ";";

        final LinkedHashMap<String, String> cookieMap = new LinkedHashMap<>();
        if (!hdr.isEmpty()) {
            for (String part : hdr.split("[;\\n]+")) {
                int eq = part.indexOf('=');
                if (eq > 0) {
                    String k = part.substring(0, eq).trim(), v = part.substring(eq + 1).trim();
                    if (!k.isEmpty() && !v.isEmpty()) cookieMap.put(k, v);
                }
            }
        }
        if (!curTok.isEmpty() && !cookieMap.containsKey("auth_token")) cookieMap.put("auth_token", curTok);

        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(ctx);
        Typeface tf = ThemeMorphEngine.getFontTypeface(ctx, ConfigStore.getFontIndex(ctx));
        float d = ctx.getResources().getDisplayMetrics().density;

        ScrollView sv = new ScrollView(ctx);
        sv.setBackgroundColor(th.bgMain);
        LinearLayout lay = new LinearLayout(ctx);
        lay.setOrientation(LinearLayout.VERTICAL);
        lay.setPadding(dp(ctx, 13), dp(ctx, 11), dp(ctx, 13), dp(ctx, 12));
        final AlertDialog dlg = new AlertDialog.Builder(ctx).setView(sv).create();

        // Compact Top Title Bar
        LinearLayout hdrBar = new LinearLayout(ctx);
        hdrBar.setOrientation(LinearLayout.HORIZONTAL);
        hdrBar.setGravity(Gravity.CENTER_VERTICAL);
        hdrBar.setPadding(0, 0, 0, dp(ctx, 8));
        TextView head = new TextView(ctx);
        head.setText("🍪 Vault • " + profile.optString("name"));
        head.setTextColor(th.accent1); head.setTextSize(14f); head.setTypeface(tf, Typeface.BOLD);
        head.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button bTopX = new Button(ctx);
        bTopX.setText("✕"); bTopX.setTextColor(Color.WHITE); bTopX.setTextSize(11f);
        bTopX.setBackgroundResource(R.drawable.bg_btn_danger);
        bTopX.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, 32), dp(ctx, 30)));
        bTopX.setOnClickListener(v -> dlg.dismiss());
        hdrBar.addView(head); hdrBar.addView(bTopX);
        lay.addView(hdrBar);

        // Compact Single-Line Inputs with Inline 1-Tap Copy!
        final EditText eSmart = mkCompactInput(ctx, "⚡ কুইক পেস্ট (user:pass:token / Cookie / JSON)", "");
        final EditText eU = mkCompactInput(ctx, "👤 Username", curUser);
        final EditText eP = mkCompactInput(ctx, "🔑 Password", curPass);
        final EditText eT = mkCompactInput(ctx, "🎟 auth_token", curTok);
        final EditText eEm = mkCompactInput(ctx, "📧 Email (ঐচ্ছিক)", curEmail);
        final EditText eNt = mkCompactInput(ctx, "📝 নোট / 2FA", curNote);

        // Collapsible Advanced Raw Cookie Drawer (Hidden by default so dialog is super neat!)
        final EditText eCt0 = mkCompactInput(ctx, "🛡️ ct0", cookieMap.containsKey("ct0") ? cookieMap.get("ct0") : "");
        final EditText eRawCookies = mkCompactInput(ctx, "🍪 Full Raw Cookies", hdr);
        eRawCookies.setMaxLines(2);

        lay.addView(eSmart);
        lay.addView(mkCopyRow(ctx, eU, "User", tf));
        lay.addView(mkCopyRow(ctx, eP, "Pass", tf));
        lay.addView(mkCopyRow(ctx, eT, "Token", tf));
        lay.addView(eEm);
        lay.addView(eNt);

        // Quick 1-Tap Action Strip (Combo Copy + Authentic Live Check)
        LinearLayout qRow = new LinearLayout(ctx);
        qRow.setOrientation(LinearLayout.HORIZONTAL);
        qRow.setPadding(0, dp(ctx, 2), 0, dp(ctx, 7));

        Button bCombo = miniBtn(ctx, "📦 Copy Combo", R.drawable.bg_btn_gold, Color.parseColor("#1A0B05"), tf, v ->
            copyClip(ctx, "user:pass:token", eU.getText().toString().trim() + ":" + eP.getText().toString().trim() + ":" + eT.getText().toString().trim()));
        Button bLive = miniBtn(ctx, "✅ Live Check", R.drawable.bg_btn_cyan, Color.parseColor("#1A0B05"), tf, v -> {
            final String uCheck = eU.getText().toString().trim();
            final String tCheck = eT.getText().toString().trim();
            HapticEngine.play(ctx, HapticEngine.PATTERN_TAP);
            Toast.makeText(ctx, "🔍 X থেকে আসল স্ট্যাটাস যাচাই হচ্ছে...", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                AccountCheckerEngine.Result res = AccountCheckerEngine.checkSingleTokenSafe(tCheck, uCheck);
                try {
                    JSONObject upd = new JSONObject().put("x_status", res.status);
                    if (!res.username.isEmpty()) {
                        upd.put("x_user", res.username);
                        profile.put("x_user", res.username);
                    }
                    profile.put("x_status", res.status);
                    ProfileDatabase.updateProfileFields(ctx, pid, upd);
                } catch (Exception ignored) {}
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (!res.username.isEmpty()) eU.setText(res.username);
                    if ("LIVE".equals(res.status)) {
                        HapticEngine.play(ctx, HapticEngine.PATTERN_EDIT_SAVE);
                        Toast.makeText(ctx, "✅ 100% LIVE! @" + res.username, Toast.LENGTH_LONG).show();
                    } else if ("SUSPENDED".equals(res.status)) {
                        HapticEngine.play(ctx, HapticEngine.PATTERN_SUSPENDED);
                        Toast.makeText(ctx, "🚫 SUSPENDED! @" + res.username, Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(ctx, "ℹ️ স্ট্যাটাস: " + res.status + " (কোনো ফেক ব্যান মার্ক করা হয়নি)", Toast.LENGTH_SHORT).show();
                    }
                    if (onSavedAndReload != null) onSavedAndReload.run();
                });
            }).start();
        });
        qRow.addView(bCombo); qRow.addView(bLive);
        lay.addView(qRow);

        // Collapsible Raw Cookies & Multi-Copy Drawer
        final LinearLayout advDrawer = new LinearLayout(ctx);
        advDrawer.setOrientation(LinearLayout.VERTICAL);
        advDrawer.setVisibility(View.GONE);
        advDrawer.setBackground(ThemeMorphEngine.makeDeep3DCard(th.cardTop, th.cardMid, th.cardBot, th.accent2, 14, 1, d, th.isLight));
        advDrawer.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dlp.setMargins(0, 0, 0, dp(ctx, 8));
        advDrawer.setLayoutParams(dlp);

        advDrawer.addView(mkCopyRow(ctx, eCt0, "ct0", tf));
        advDrawer.addView(mkCopyRow(ctx, eRawCookies, "All", tf));

        LinearLayout chkRow = new LinearLayout(ctx); chkRow.setOrientation(LinearLayout.HORIZONTAL);
        final CheckBox cbU = mkChk(ctx, "User", true);
        final CheckBox cbP = mkChk(ctx, "Pass", true);
        final CheckBox cbT = mkChk(ctx, "Token", true);
        final CheckBox cbJ = mkChk(ctx, "JSON", false);
        chkRow.addView(cbU); chkRow.addView(cbP); chkRow.addView(cbT); chkRow.addView(cbJ);
        advDrawer.addView(chkRow);

        Button bCopySel = new Button(ctx);
        bCopySel.setText("📋 কাস্টম সিলেক্টেড কপি");
        bCopySel.setTextColor(Color.WHITE); bCopySel.setAllCaps(false); bCopySel.setTextSize(10.5f); bCopySel.setTypeface(tf, Typeface.BOLD);
        bCopySel.setBackgroundResource(R.drawable.bg_btn_surface);
        bCopySel.setOnClickListener(v -> {
            String u = eU.getText().toString().trim(), pw = eP.getText().toString().trim();
            String tk = eT.getText().toString().trim(), c0 = eCt0.getText().toString().trim(), fc = eRawCookies.getText().toString().trim();
            if (cbJ.isChecked()) {
                try { copyClip(ctx, "JSON", new JSONObject().put("user", u).put("pass", pw).put("auth_token", tk).put("ct0", c0).put("cookies", fc).toString(2)); } catch (Exception ignored) {}
                return;
            }
            StringBuilder sb = new StringBuilder();
            if (cbU.isChecked() && !u.isEmpty()) sb.append(u);
            if (cbP.isChecked() && !pw.isEmpty()) sb.append(sb.length() > 0 ? ":" : "").append(pw);
            if (cbT.isChecked() && !tk.isEmpty()) sb.append(sb.length() > 0 ? ":" : "").append(tk);
            copyClip(ctx, "Selected", sb.toString());
        });
        advDrawer.addView(bCopySel);

        final Button bToggleAdv = new Button(ctx);
        bToggleAdv.setText("🍪 Raw Cookies & ct0 (" + cookieMap.size() + " keys) ▾");
        bToggleAdv.setTextColor(th.txtPrimary); bToggleAdv.setAllCaps(false); bToggleAdv.setTextSize(10.5f); bToggleAdv.setTypeface(tf, Typeface.BOLD);
        bToggleAdv.setBackgroundResource(R.drawable.bg_btn_surface);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 34));
        tlp.setMargins(0, 0, 0, dp(ctx, 7)); bToggleAdv.setLayoutParams(tlp);
        bToggleAdv.setOnClickListener(v -> {
            boolean show = advDrawer.getVisibility() != View.VISIBLE;
            advDrawer.setVisibility(show ? View.VISIBLE : View.GONE);
            bToggleAdv.setText("🍪 Raw Cookies & ct0 (" + cookieMap.size() + " keys) " + (show ? "▴" : "▾"));
        });
        lay.addView(bToggleAdv);
        lay.addView(advDrawer);

        // Save Button
        Button bSave = new Button(ctx);
        bSave.setText(inBrowserLive ? "💾 সেভ ও রিলোড করো 🚀" : "💾 সেভ করো ✓");
        bSave.setTextColor(Color.parseColor("#1A0B05")); bSave.setAllCaps(false); bSave.setTextSize(12.5f); bSave.setTypeface(tf, Typeface.BOLD);
        bSave.setBackgroundResource(R.drawable.bg_btn_primary);
        bSave.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 40)));
        bSave.setOnClickListener(v -> {
            try {
                String sm = eSmart.getText().toString().trim();
                if (!sm.isEmpty()) {
                    CredentialParser.applyToProfile(profile, CredentialParser.parseLine(sm));
                } else {
                    profile.put("x_user", eU.getText().toString().trim().replace("@", ""));
                    profile.put("x_pass", eP.getText().toString().trim());
                    profile.put("x_email", eEm.getText().toString().trim());
                    String tk = eT.getText().toString().trim();
                    String c0 = eCt0.getText().toString().trim();
                    String rawC = eRawCookies.getText().toString().trim();
                    if (!tk.isEmpty()) {
                        profile.put("auth_token", tk);
                        if (!rawC.contains("auth_token=")) {
                            rawC = "auth_token=" + tk + ";" + (c0.isEmpty() ? "" : (" ct0=" + c0 + ";")) + (rawC.isEmpty() ? "" : (" " + rawC));
                        }
                    }
                    profile.put("cookies_header", rawC.trim());
                }
                profile.put("note", eNt.getText().toString().trim());
                if ("SUSPENDED".equals(profile.optString("x_status"))) profile.put("x_status", "NEW");
                CookieVault.clearVault(ctx, pid);
                ProfileDatabase.updateProfileFields(ctx, pid, profile);
                HapticEngine.play(ctx, HapticEngine.PATTERN_EDIT_SAVE);
                dlg.dismiss();
                if (onSavedAndReload != null) onSavedAndReload.run();
            } catch (Exception ignored) {}
        });
        lay.addView(bSave);

        sv.addView(lay);
        dlg.show();
    }

    private static LinearLayout mkCopyRow(final Context c, final EditText input, final String lbl, Typeface tf) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, 0, 0, dp(c, 6));
        row.setLayoutParams(rlp);

        input.setLayoutParams(new LinearLayout.LayoutParams(0, dp(c, 36), 1f));
        Button b = new Button(c);
        b.setText("📋 " + lbl);
        b.setTextColor(Color.parseColor("#1A0B05"));
        b.setTextSize(9.8f); b.setAllCaps(false); b.setTypeface(tf, Typeface.BOLD);
        b.setBackgroundResource(R.drawable.bg_btn_gold);
        b.setPadding(dp(c, 6), 0, dp(c, 6), 0);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(c, 64), dp(c, 36));
        blp.setMargins(dp(c, 5), 0, 0, 0);
        b.setLayoutParams(blp);
        b.setOnClickListener(v -> copyClip(c, lbl, input.getText().toString().trim()));

        row.addView(input); row.addView(b);
        return row;
    }

    private static EditText mkCompactInput(Context c, String hint, String val) {
        EditText e = new EditText(c); e.setHint(hint); e.setText(val);
        e.setSingleLine(true);
        e.setTextColor(Color.WHITE); e.setHintTextColor(Color.parseColor("#C8A998"));
        e.setTextSize(11.5f); e.setBackgroundResource(R.drawable.bg_input_dark);
        e.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 36));
        lp.setMargins(0, 0, 0, dp(c, 6)); e.setLayoutParams(lp);
        return e;
    }

    private static CheckBox mkChk(Context c, String txt, boolean checked) {
        CheckBox cb = new CheckBox(c); cb.setText(txt); cb.setChecked(checked);
        cb.setTextColor(Color.WHITE); cb.setTextSize(10.5f);
        cb.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return cb;
    }

    private static Button miniBtn(Context c, String txt, int bgRes, int txtCol, Typeface tf, View.OnClickListener click) {
        Button b = new Button(c); b.setText(txt); b.setTextColor(txtCol); b.setTextSize(10.5f); b.setAllCaps(false); b.setTypeface(tf, Typeface.BOLD);
        b.setBackgroundResource(bgRes); b.setPadding(dp(c, 6), 0, dp(c, 6), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(c, 34), 1f); lp.setMargins(dp(c, 3), 0, dp(c, 3), 0); b.setLayoutParams(lp);
        b.setOnClickListener(click); return b;
    }
}
