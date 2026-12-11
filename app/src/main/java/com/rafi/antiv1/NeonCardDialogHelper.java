package com.rafi.antiv1;

import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

public class NeonCardDialogHelper {

    public static class CardOption {
        public final String title;
        public final String subtitle;
        public final String badge;
        public final String topHex;
        public final String botHex;
        public final String strokeHex;
        public final Runnable action;

        public CardOption(String title, String subtitle, String badge, String topHex, String botHex, String strokeHex, Runnable action) {
            this.title = title;
            this.subtitle = subtitle;
            this.badge = badge;
            this.topHex = topHex;
            this.botHex = botHex;
            this.strokeHex = strokeHex;
            this.action = action;
        }
    }

    private static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    public static void showCardMenu(
            final Context ctx,
            final String headerTitle,
            final String headerSub,
            final List<CardOption> options,
            final String neutralBtnText,
            final Runnable neutralAction
    ) {
        final float density = ctx.getResources().getDisplayMetrics().density;
        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(ctx);
        Typeface tf = ThemeMorphEngine.getFontTypeface(ctx, ConfigStore.getFontIndex(ctx));

        FrameLayout frame = new FrameLayout(ctx);
        frame.setBackgroundColor(th.bgMain);

        ScrollView sv = new ScrollView(ctx);
        LinearLayout lay = new LinearLayout(ctx);
        lay.setOrientation(LinearLayout.VERTICAL);
        lay.setPadding(dp(ctx, 13), dp(ctx, 13), dp(ctx, 13), dp(ctx, 13));

        final AlertDialog dlg = new AlertDialog.Builder(ctx).setView(frame).create();

        LinearLayout hdrCard = new LinearLayout(ctx);
        hdrCard.setOrientation(LinearLayout.VERTICAL);
        hdrCard.setBackground(ThemeMorphEngine.makeDeep3DCard(th.cardTop, th.cardMid, th.cardBot, th.accent1, th.radiusDp, th.borderDp, density, th.isLight));
        hdrCard.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(0, 0, 0, dp(ctx, 9));
        hdrCard.setLayoutParams(hlp);

        TextView tH = new TextView(ctx);
        tH.setText(headerTitle);
        tH.setTextColor(th.txtPrimary);
        tH.setTextSize(14f);
        tH.setTypeface(tf, Typeface.BOLD);
        hdrCard.addView(tH);

        if (headerSub != null && !headerSub.isEmpty()) {
            TextView tSub = new TextView(ctx);
            tSub.setText(headerSub);
            tSub.setTextColor(th.txtSecondary);
            tSub.setTextSize(10.5f);
            tSub.setPadding(0, dp(ctx, 2), 0, 0);
            tSub.setTypeface(tf, Typeface.NORMAL);
            hdrCard.addView(tSub);
        }
        lay.addView(hdrCard);

        for (int i = 0; i < options.size(); i++) {
            final CardOption opt = options.get(i);
            final int strokeCol = Color.parseColor(opt.strokeHex);
            final int topC = Color.parseColor(opt.topHex);
            final int botC = Color.parseColor(opt.botHex);

            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(ThemeMorphEngine.makeDeep3DCard(topC, topC, botC, strokeCol, th.radiusDp, th.borderDp, density, false));
            card.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.setMargins(0, 0, 0, dp(ctx, 7));
            card.setLayoutParams(clp);

            LinearLayout textCol = new LinearLayout(ctx);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView t1 = new TextView(ctx);
            t1.setText(opt.title);
            t1.setTextColor(Color.WHITE);
            t1.setTextSize(12.2f);
            t1.setTypeface(tf, Typeface.BOLD);
            textCol.addView(t1);

            if (opt.subtitle != null && !opt.subtitle.isEmpty()) {
                TextView t2 = new TextView(ctx);
                t2.setText(opt.subtitle);
                t2.setTextColor(Color.parseColor("#E2E8F0"));
                t2.setTextSize(10.2f);
                t2.setPadding(0, dp(ctx, 2), 0, 0);
                t2.setTypeface(tf, Typeface.NORMAL);
                textCol.addView(t2);
            }
            card.addView(textCol);

            if (opt.badge != null && !opt.badge.isEmpty()) {
                TextView bdg = new TextView(ctx);
                bdg.setText(opt.badge);
                bdg.setTextColor(Color.parseColor("#1A0B05"));
                bdg.setTextSize(9.8f);
                bdg.setTypeface(tf, Typeface.BOLD);
                GradientDrawable bgBdg = new GradientDrawable();
                bgBdg.setColor(strokeCol);
                bgBdg.setCornerRadius(dp(ctx, 8));
                bdg.setBackground(bgBdg);
                bdg.setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 4));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                blp.setMargins(dp(ctx, 6), 0, 0, 0);
                bdg.setLayoutParams(blp);
                card.addView(bdg);
            }

            card.setOnClickListener(v -> {
                HapticEngine.play(ctx, v, HapticEngine.PATTERN_TAP);
                v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(50).withEndAction(() -> {
                    dlg.dismiss();
                    if (opt.action != null) opt.action.run();
                }).start();
            });

            lay.addView(card);
        }

        LinearLayout foot = new LinearLayout(ctx);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setPadding(0, dp(ctx, 3), 0, 0);

        if (neutralBtnText != null && neutralAction != null) {
            Button bNeut = new Button(ctx);
            bNeut.setText(neutralBtnText);
            bNeut.setTextColor(Color.parseColor("#1A0B05"));
            bNeut.setAllCaps(false);
            bNeut.setTextSize(11.5f);
            bNeut.setTypeface(tf, Typeface.BOLD);
            bNeut.setBackgroundResource(R.drawable.bg_btn_gold);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, dp(ctx, 38), 1f);
            nlp.setMargins(0, 0, dp(ctx, 6), 0);
            bNeut.setLayoutParams(nlp);
            bNeut.setOnClickListener(v -> {
                HapticEngine.play(ctx, v, HapticEngine.PATTERN_DELETE_WIPE);
                dlg.dismiss();
                neutralAction.run();
            });
            foot.addView(bNeut);
        }

        Button bClose = new Button(ctx);
        bClose.setText("✕ বন্ধ করো");
        bClose.setTextColor(Color.WHITE);
        bClose.setAllCaps(false);
        bClose.setTextSize(11.5f);
        bClose.setTypeface(tf, Typeface.BOLD);
        bClose.setBackgroundResource(R.drawable.bg_btn_danger);
        bClose.setLayoutParams(new LinearLayout.LayoutParams(0, dp(ctx, 38), 1f));
        bClose.setOnClickListener(v -> dlg.dismiss());
        foot.addView(bClose);
        lay.addView(foot);

        sv.addView(lay);
        frame.addView(sv);

        View djOverlay = new View(ctx);
        djOverlay.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        djOverlay.setClickable(false);
        djOverlay.setFocusable(false);
        frame.addView(djOverlay);
        final ValueAnimator djAnim = ThemeMorphEngine.attachGpuBorderRimLighting(ctx, djOverlay, th);
        dlg.setOnDismissListener(d -> { if (djAnim != null) djAnim.cancel(); });

        dlg.show();
    }
}
