package com.rafi.antiv1;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class EqualizerStudioDialog {

    private static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    public static void show(final Context ctx, final Runnable onApplyRefresh) {
        final ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(ctx);
        final Typeface tf = ThemeMorphEngine.getFontTypeface(ctx, ConfigStore.getFontIndex(ctx));
        final float d = ctx.getResources().getDisplayMetrics().density;

        ScrollView sv = new ScrollView(ctx);
        sv.setBackgroundColor(th.bgMain);
        LinearLayout lay = new LinearLayout(ctx);
        lay.setOrientation(LinearLayout.VERTICAL);
        lay.setPadding(dp(ctx, 13), dp(ctx, 12), dp(ctx, 13), dp(ctx, 16));
        final AlertDialog dlg = new AlertDialog.Builder(ctx).setView(sv).create();

        // Header + 1-Click Reset
        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setBackground(ThemeMorphEngine.makeDeep3DCard(th.cardTop, th.cardMid, th.cardBot, th.accent1, 18, 2, d, th.isLight));
        hdr.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(0, 0, 0, dp(ctx, 10));
        hdr.setLayoutParams(hlp);

        TextView tH = new TextView(ctx);
        tH.setText("✦ Anti V2 Pro Studio & UI Customizer");
        tH.setTextColor(th.txtPrimary);
        tH.setTextSize(13.2f);
        tH.setTypeface(tf, Typeface.BOLD);
        tH.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button bReset = new Button(ctx);
        bReset.setText("↺ Reset");
        bReset.setTextColor(Color.WHITE); bReset.setAllCaps(false); bReset.setTextSize(10.5f); bReset.setTypeface(tf, Typeface.BOLD);
        bReset.setBackgroundResource(R.drawable.bg_btn_danger);
        bReset.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
        bReset.setOnClickListener(v -> {
            ConfigStore.resetAllOptionalToDefaults(ctx);
            HapticEngine.play(ctx, v, HapticEngine.PATTERN_DELETE_WIPE);
            dlg.dismiss();
            if (onApplyRefresh != null) onApplyRefresh.run();
            Toast.makeText(ctx, "↺ সব Equalizer সেটিংস ডিফল্টে রিসেট হয়েছে ✓", Toast.LENGTH_LONG).show();
        });
        hdr.addView(tH); hdr.addView(bReset);
        lay.addView(hdr);

        // SECTION 0: DEEP UI THEME & 12 BUNDLED FONTS QUICK STUDIO
        LinearLayout uBox = mkSectionBox(ctx, th, d, "🎨 Deep UI Designer & 12 Bundled Fonts", tf);
        LinearLayout uRow = new LinearLayout(ctx); uRow.setOrientation(LinearLayout.HORIZONTAL);
        Button bPickFont = new Button(ctx); bPickFont.setText("🔤 12 Fonts"); bPickFont.setTextColor(Color.parseColor("#1A0B05")); bPickFont.setAllCaps(false); bPickFont.setTextSize(10.5f); bPickFont.setTypeface(tf, Typeface.BOLD); bPickFont.setBackgroundResource(R.drawable.bg_btn_gold);
        LinearLayout.LayoutParams u1 = new LinearLayout.LayoutParams(0, dp(ctx, 35), 1f); u1.setMargins(0, 0, dp(ctx, 4), 0); bPickFont.setLayoutParams(u1);
        bPickFont.setOnClickListener(v -> new AlertDialog.Builder(ctx).setTitle("🔤 12 Bundled Designer Fonts").setItems(ThemeMorphEngine.FONT_NAMES, (d2, idx) -> { ConfigStore.setFontIndex(ctx, idx); if (onApplyRefresh != null) onApplyRefresh.run(); Toast.makeText(ctx, "✅ Font: " + ThemeMorphEngine.FONT_NAMES[idx], Toast.LENGTH_SHORT).show(); }).show());
        Button bPickTheme = new Button(ctx); bPickTheme.setText("🍫 20 Designer UI"); bPickTheme.setTextColor(Color.WHITE); bPickTheme.setAllCaps(false); bPickTheme.setTextSize(10.5f); bPickTheme.setTypeface(tf, Typeface.BOLD); bPickTheme.setBackgroundResource(R.drawable.bg_btn_purple);
        LinearLayout.LayoutParams u2 = new LinearLayout.LayoutParams(0, dp(ctx, 35), 1.2f); u2.setMargins(dp(ctx, 4), 0, 0, 0); bPickTheme.setLayoutParams(u2);
        bPickTheme.setOnClickListener(v -> {
            String[] tNames = new String[ThemeMorphEngine.CHOCOLATE_MODES.length];
            for (int i = 0; i < tNames.length; i++) tNames[i] = ThemeMorphEngine.CHOCOLATE_MODES[i][0] + " (" + ThemeMorphEngine.CHOCOLATE_MODES[i][1] + ")";
            new AlertDialog.Builder(ctx).setTitle("🎨 20 Reference Designer Themes").setItems(tNames, (d2, idx) -> { ThemeMorphEngine.selectChocolateMode(ctx, idx); if (onApplyRefresh != null) onApplyRefresh.run(); Toast.makeText(ctx, "✅ Theme: " + tNames[idx], Toast.LENGTH_SHORT).show(); }).show();
        });
        uRow.addView(bPickFont); uRow.addView(bPickTheme); uBox.addView(uRow); lay.addView(uBox);

        // SECTION 1: 5 MOVING BORDER LIGHTING MODES
        LinearLayout lBox = mkSectionBox(ctx, th, d, "💡 বর্ডার লাইটিং মোড (নড়বে + জ্বলবে-নিভবে!)", tf);
        String[] modeNames = {"🕺 DJ", "⚡ Chase", "✨ Biye", "🍫 Pulse", "🚫 OFF"};
        LinearLayout mRow = new LinearLayout(ctx);
        mRow.setOrientation(LinearLayout.HORIZONTAL);
        int curMode = ConfigStore.getLightingMode(ctx);
        for (int i = 0; i < modeNames.length; i++) {
            final int mi = i;
            Button bm = new Button(ctx);
            bm.setText(modeNames[i]);
            bm.setAllCaps(false); bm.setTextSize(9.5f); bm.setTypeface(tf, Typeface.BOLD);
            bm.setTextColor(i == curMode ? Color.parseColor("#1A0B05") : Color.WHITE);
            bm.setBackgroundResource(i == curMode ? R.drawable.bg_btn_gold : R.drawable.bg_btn_surface);
            bm.setPadding(dp(ctx, 2), 0, dp(ctx, 2), 0);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, dp(ctx, 34), 1f);
            blp.setMargins(dp(ctx, 2), 0, dp(ctx, 2), 0);
            bm.setLayoutParams(blp);
            bm.setOnClickListener(v -> {
                ConfigStore.setLightingMode(ctx, mi);
                ConfigStore.setDjLightingEnabled(ctx, mi != 4);
                HapticEngine.play(ctx, v, HapticEngine.PATTERN_TAP);
                Toast.makeText(ctx, "💡 Light Mode: " + modeNames[mi], Toast.LENGTH_SHORT).show();
                if (onApplyRefresh != null) onApplyRefresh.run();
            });
            mRow.addView(bm);
        }
        lBox.addView(mRow);
        lay.addView(lBox);

        // SECTION 2: -50 TO +150 EQUALIZER SLIDERS
        LinearLayout slBox = mkSectionBox(ctx, th, d, "🎚️ লাইভ ইকুয়ালাইজার (-50 থেকে +150)", tf);
        addSlider(ctx, slBox, tf, th, "⚡ লাইট স্পিড ও ফ্ল্যাশ", -50, 150, ConfigStore.getLightSpeedEq(ctx), "",
            val -> ConfigStore.setLightSpeedEq(ctx, val));
        addSlider(ctx, slBox, tf, th, "💡 টিউবলাইট মোটা/চিকন (dp)", 2, 8, ConfigStore.getTubeWidthDp(ctx), "dp",
            val -> ConfigStore.setTubeWidthDp(ctx, val));
        addSlider(ctx, slBox, tf, th, "✨ লাইট ব্রাইটনেস ইনটেনসিটি", -50, 150, ConfigStore.getLightIntEq(ctx), "",
            val -> ConfigStore.setLightIntEq(ctx, val));
        addSlider(ctx, slBox, tf, th, "🔍 ব্রাউজার ডিফল্ট জুম", -50, 150, ConfigStore.getZoomEq(ctx), "",
            val -> ConfigStore.setDefaultZoom(ctx, val));
        addSlider(ctx, slBox, tf, th, "🧊 গ্লাস কার্ড কর্নার রেডিয়াস", -50, 150, ConfigStore.getRadiusEq(ctx), "",
            val -> ConfigStore.setRadiusEq(ctx, val));
        addSlider(ctx, slBox, tf, th, "🔤 UI ফন্ট স্কেল", -50, 150, ConfigStore.getFontScaleEq(ctx), "",
            val -> ConfigStore.setFontScaleEq(ctx, val));
        addSlider(ctx, slBox, tf, th, "🐱 বিড়াল মিউ সাউন্ড (কম রাখলে সফট)", -50, 150, ConfigStore.getMeowVolEq(ctx), "",
            val -> ConfigStore.setMeowVolEq(ctx, val));
        addSlider(ctx, slBox, tf, th, "📳 হ্যাপটিক ভাইব্রেশন পাওয়ার", -50, 150, ConfigStore.getHapticEq(ctx), "",
            val -> ConfigStore.setHapticEq(ctx, val));
        addSlider(ctx, slBox, tf, th, "🎨 অটো থিম চেঞ্জ টাইম (30m/60m)", 5, 120, ConfigStore.getAutoMorphMinutes(ctx), " min",
            val -> ConfigStore.setAutoMorphMinutes(ctx, val));
        addSlider(ctx, slBox, tf, th, "🔥 মোটিভেশন পপআপ টাইম", 2, 60, ConfigStore.getMotiPopupMinutes(ctx), " min",
            val -> ConfigStore.setMotiPopupMinutes(ctx, val));
        lay.addView(slBox);

        // SECTION 3: CUSTOM ACCENT COLOR SWATCHES
        LinearLayout colBox = mkSectionBox(ctx, th, d, "🎨 কাস্টম অ্যাকসেন্ট কালার (১-ট্যাপ)", tf);
        String[] swatches = {"", "#00F5D4", "#F6C95E", "#FF6B9D", "#38BDF8", "#A855F7", "#34D399", "#FB923C", "#F43F5E"};
        LinearLayout swRow = new LinearLayout(ctx);
        swRow.setOrientation(LinearLayout.HORIZONTAL);
        swRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 2));
        for (final String hex : swatches) {
            TextView dot = new TextView(ctx);
            dot.setGravity(Gravity.CENTER);
            dot.setText(hex.isEmpty() ? "Auto" : "");
            dot.setTextColor(Color.WHITE); dot.setTextSize(9f);
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            gd.setColor(hex.isEmpty() ? Color.parseColor("#334155") : Color.parseColor(hex));
            gd.setStroke(dp(ctx, 2), Color.WHITE);
            dot.setBackground(gd);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(ctx, 30), dp(ctx, 30));
            dlp.setMargins(0, 0, dp(ctx, 6), 0);
            dot.setLayoutParams(dlp);
            dot.setOnClickListener(v -> {
                ConfigStore.setCustomAccentHex(ctx, hex);
                HapticEngine.play(ctx, v, HapticEngine.PATTERN_TAP);
                Toast.makeText(ctx, hex.isEmpty() ? "🎨 Auto Theme Accent" : ("🎨 Accent: " + hex), Toast.LENGTH_SHORT).show();
            });
            swRow.addView(dot);
        }
        colBox.addView(swRow);
        lay.addView(colBox);

        LinearLayout profBox = mkSectionBox(ctx, th, d, "📝 কাস্টম প্রোফাইল সেটআপ (Bio & Location অটোফিল)", tf);
        final android.widget.EditText etDefBio = new android.widget.EditText(ctx);
        etDefBio.setHint("কাস্টম Description/Bio (খালি রাখলে র‍্যান্ডম বসবে)");
        etDefBio.setText(ConfigStore.getCustomBio(ctx));
        etDefBio.setTextColor(Color.WHITE); etDefBio.setHintTextColor(Color.parseColor("#94A3B8"));
        etDefBio.setTextSize(11f); etDefBio.setBackgroundResource(R.drawable.bg_input_dark);
        etDefBio.setPadding(dp(ctx, 8), dp(ctx, 6), dp(ctx, 8), dp(ctx, 6));
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp2.setMargins(0, 0, 0, dp(ctx, 6)); etDefBio.setLayoutParams(blp2);

        final android.widget.EditText etDefLoc = new android.widget.EditText(ctx);
        etDefLoc.setHint("কাস্টম Location (যেমন: New York, USA)");
        etDefLoc.setText(ConfigStore.getCustomLocation(ctx));
        etDefLoc.setTextColor(Color.WHITE); etDefLoc.setHintTextColor(Color.parseColor("#94A3B8"));
        etDefLoc.setTextSize(11f); etDefLoc.setBackgroundResource(R.drawable.bg_input_dark);
        etDefLoc.setPadding(dp(ctx, 8), dp(ctx, 6), dp(ctx, 8), dp(ctx, 6));
        profBox.addView(etDefBio); profBox.addView(etDefLoc);
        lay.addView(profBox);


        // SECTION 4: SYSTEM SWITCHES
        LinearLayout optBox = mkSectionBox(ctx, th, d, "⚙️ অপশনাল সিস্টেম সুইচ (A-to-Z কন্ট্রোল)", tf);
        addSwitch(ctx, optBox, tf, th, "🖼️ Media Load ON (ছবি/ভিডিও লোড — OFF করলে আল্ট্রা স্মুথ)", ConfigStore.isMediaLoadEnabled(ctx),
            on -> ConfigStore.setMediaLoadEnabled(ctx, on));
        addSwitch(ctx, optBox, tf, th, "🤖 Auto Account Creator & Persona Fill (অটো ফিলাপ)", ConfigStore.isAutoPersonaFillEnabled(ctx),
            on -> ConfigStore.setAutoPersonaFillEnabled(ctx, on));
        addSwitch(ctx, optBox, tf, th, "🖼️ 2K/4K HD Glass & Melted Choco Backdrops", ConfigStore.isHdBackdropEnabled(ctx),
            on -> ConfigStore.setHdBackdropEnabled(ctx, on));
        addSwitch(ctx, optBox, tf, th, "🎨 Multi-Flavor Glass Cards (প্রতি কার্ড আলাদা রঙ)", ConfigStore.isMultiFlavorCards(ctx),
            on -> ConfigStore.setMultiFlavorCards(ctx, on));
        addSwitch(ctx, optBox, tf, th, "🔄 Auto UI Morph (প্রতি " + ConfigStore.getAutoMorphMinutes(ctx) + " মিনিট)", ConfigStore.isAutoMorphEnabled(ctx),
            on -> ConfigStore.setAutoMorphEnabled(ctx, on));
        addSwitch(ctx, optBox, tf, th, "🎲 Randomize Theme Order (র‍্যান্ডম অটো-থিম)", ConfigStore.isAutoMorphRandom(ctx),
            on -> ConfigStore.setAutoMorphRandom(ctx, on));
        addSwitch(ctx, optBox, tf, th, "🔥 20s Motivation Popup (Controller + Browser)", ConfigStore.isMotiPopupEnabled(ctx),
            on -> ConfigStore.setMotiPopupEnabled(ctx, on));
        addSwitch(ctx, optBox, tf, th, "🔑 Token → অটো @Username বের করো (ডিফল্ট OFF)", ConfigStore.isAutoFetchUserFromToken(ctx),
            on -> ConfigStore.setAutoFetchUserFromToken(ctx, on));
        addSwitch(ctx, optBox, tf, th, "🚫 Ad-Redirect Loop Shield", ConfigStore.isAdRedirectShield(ctx),
            on -> ConfigStore.setAdRedirectShield(ctx, on));
        addSwitch(ctx, optBox, tf, th, "📜 Global Auto-Scripts (Safe routes skipped)", ConfigStore.isGlobalScriptsEnabled(ctx),
            on -> ConfigStore.setGlobalScriptsEnabled(ctx, on));
        addSwitch(ctx, optBox, tf, th, "🔒 WebRTC Local IP Leak Block", ConfigStore.isWebRtcBlock(ctx),
            on -> ConfigStore.setWebRtcBlock(ctx, on));
        addSwitch(ctx, optBox, tf, th, "🧬 Canvas Noise (PixelScan-এ OFF রাখাই সেরা)", ConfigStore.isCanvasNoise(ctx),
            on -> ConfigStore.setCanvasNoise(ctx, on));
        addSwitch(ctx, optBox, tf, th, "📳 Tactile Haptic Vibration", ConfigStore.isHapticEnabled(ctx),
            on -> ConfigStore.setHapticEnabled(ctx, on));
        addSwitch(ctx, optBox, tf, th, "🔊 Cat Meow & UI Audio", ConfigStore.isAudioEnabled(ctx),
            on -> ConfigStore.setAudioEnabled(ctx, on));
        lay.addView(optBox);

        Button bApply = new Button(ctx);
        bApply.setText("✅ Apply Equalizer & Refresh UI");
        bApply.setTextColor(Color.parseColor("#1A0B05")); bApply.setAllCaps(false); bApply.setTextSize(12.5f); bApply.setTypeface(tf, Typeface.BOLD);
        bApply.setBackgroundResource(R.drawable.bg_btn_primary);
        bApply.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 42)));
        bApply.setOnClickListener(v -> {
            ConfigStore.setCustomBio(ctx, etDefBio.getText().toString().trim());
            ConfigStore.setCustomLocation(ctx, etDefLoc.getText().toString().trim());
            HapticEngine.play(ctx, v, HapticEngine.PATTERN_EDIT_SAVE);
            dlg.dismiss();
            if (onApplyRefresh != null) onApplyRefresh.run();
        });
        lay.addView(bApply);

        sv.addView(lay);
        dlg.show();
    }

    private static LinearLayout mkSectionBox(Context c, ThemeMorphEngine.ThemeSpec th, float d, String title, Typeface tf) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(ThemeMorphEngine.makeDeep3DCard(th.cardTop, th.cardMid, th.cardBot, th.accent2, 16, 2, d, th.isLight));
        box.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(c, 10));
        box.setLayoutParams(lp);
        TextView t = new TextView(c);
        t.setText(title); t.setTextColor(th.accent1); t.setTextSize(11.5f); t.setTypeface(tf, Typeface.BOLD);
        t.setPadding(0, 0, 0, dp(c, 6));
        box.addView(t);
        return box;
    }

    private interface IntCb { void onVal(int v); }
    private interface BoolCb { void onVal(boolean v); }

    private static void addSlider(Context c, LinearLayout parent, Typeface tf, ThemeMorphEngine.ThemeSpec th, String label, final int min, int max, int cur, final String unit, final IntCb cb) {
        final TextView tv = new TextView(c);
        tv.setText(label + ": " + cur + unit);
        tv.setTextColor(th.txtPrimary); tv.setTextSize(11f); tv.setTypeface(tf, Typeface.BOLD);
        SeekBar sb = new SeekBar(c);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, cur - min)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int v = min + p;
                tv.setText(label + ": " + v + unit);
                if (fromUser) cb.onVal(v);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        parent.addView(tv); parent.addView(sb);
    }

    private static void addSwitch(Context c, LinearLayout parent, Typeface tf, ThemeMorphEngine.ThemeSpec th, String label, boolean checked, final BoolCb cb) {
        CheckBox ch = new CheckBox(c);
        ch.setText(label); ch.setChecked(checked);
        ch.setTextColor(th.txtPrimary); ch.setTextSize(11.2f); ch.setTypeface(tf, Typeface.NORMAL);
        ch.setOnCheckedChangeListener((b, isChecked) -> { HapticEngine.play(c, HapticEngine.PATTERN_TAP); cb.onVal(isChecked); });
        parent.addView(ch);
    }
}
