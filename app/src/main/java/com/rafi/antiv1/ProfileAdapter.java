package com.rafi.antiv1;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class ProfileAdapter extends RecyclerView.Adapter<ProfileAdapter.VH> {

    public interface Listener {
        void onLaunch(JSONObject profile);
        void onStop(JSONObject profile);
        void onVault(JSONObject profile);
        void onMore(JSONObject profile);
        void onToggleSelect(String pid, boolean checked);
        void onLongPress(String pid);
    }

    private final Context ctx;
    private final Listener listener;
    private final List<JSONObject> items = new ArrayList<>();
    private Set<String> selectedIds;
    private boolean selectMode = false;
    private String highlightPid = "";
    private String highlightAction = "MINIMIZED";

    public ProfileAdapter(Context ctx, Listener listener) {
        this.ctx = ctx;
        this.listener = listener;
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        if (position < 0 || position >= items.size()) return position;
        return items.get(position).optString("id", String.valueOf(position)).hashCode();
    }

    public void setHighlightPid(String pid, String action) {
        this.highlightPid = pid == null ? "" : pid;
        this.highlightAction = action == null ? "MINIMIZED" : action;
    }

    public int indexOfPid(String pid) {
        if (pid == null || pid.isEmpty()) return -1;
        for (int i = 0; i < items.size(); i++) {
            if (pid.equals(items.get(i).optString("id"))) return i;
        }
        return -1;
    }

    public void submitData(List<JSONObject> list, boolean selectMode, Set<String> selectedIds) {
        this.items.clear();
        this.items.addAll(list);
        this.selectMode = selectMode;
        this.selectedIds = selectedIds;
        notifyDataSetChanged();
    }

    private void bounce(View v) {
        HapticEngine.play(ctx, v, HapticEngine.PATTERN_TAP);
        if (!ConfigStore.isBounceAnim(ctx) || v == null) return;
        v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(45).withLayer().withEndAction(() ->
            v.animate().scaleX(1f).scaleY(1f).setDuration(65).withLayer().start()
        ).start();
    }

    private void copyFast(String lbl, String val) {
        if (val == null || val.trim().isEmpty()) {
            Toast.makeText(ctx, "⚠️ " + lbl + " খালি আছে — Vault থেকে অ্যাড করো!", Toast.LENGTH_SHORT).show();
            return;
        }
        ((ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(lbl, val));
        HapticEngine.play(ctx, HapticEngine.PATTERN_TAP);
        Toast.makeText(ctx, "📋 " + lbl + " কপি হয়েছে ✓", Toast.LENGTH_SHORT).show();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(ctx).inflate(R.layout.item_profile_card, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        final JSONObject p = items.get(position);
        final String pid = p.optString("id", "");
        final String rawName = p.optString("name", "ANTI-V2");
        final String user = p.optString("x_user", "").trim();
        final String st = p.optString("x_status", "NEW");
        final String dev = p.optString("device_name", "Real Android");
        final String chr = p.optString("chrome", "138");
        final String tok = p.optString("auth_token", "");
        final String fpCode = p.optString("fp_code", "FP-000000001");
        final String folder = p.optString("folder", "X Main");
        final boolean isRunning = SlotManager.isRunning(ctx, pid);
        final boolean isBanned = "SUSPENDED".equals(st) || "DEAD".equals(st);
        final boolean isHighlighted = !highlightPid.isEmpty() && highlightPid.equals(pid);

        long startMs = p.optLong("run_started_ms", 0L);
        long nowMs = System.currentTimeMillis();
        long activeElapsedMs = (isRunning && startMs > 0L && nowMs > startMs) ? (nowMs - startMs) : 0L;
        long totalMs = p.optLong("total_run_ms", 0L) + activeElapsedMs;
        String lastOp = p.optString("last_opened", "");
        String lastStop = p.optString("last_stopped", "");

        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(ctx);
        Typeface tf = ThemeMorphEngine.getFontTypeface(ctx, ConfigStore.getFontIndex(ctx));
        float density = ctx.getResources().getDisplayMetrics().density;
        float fontScale = ConfigStore.getFontScalePct(ctx) / 100f;

        android.graphics.drawable.GradientDrawable statusPill = new android.graphics.drawable.GradientDrawable();
        statusPill.setCornerRadius(99f * density);
        int padH = Math.round(9f * density), padV = Math.round(3.5f * density);

        if (isHighlighted) {
            h.cardRoot.setBackground(new ThemeMorphEngine.Melted3DClayDrawable(
                Color.parseColor("#701A75"), Color.parseColor("#4A1250"), Color.parseColor("#2A082E"),
                Color.parseColor("#F6C95E"), Color.parseColor("#FFE4B5"), th.radiusDp, 3, density, false, true
            ));
            h.tvName.setTextColor(Color.parseColor("#F6C95E"));
            h.tvStatus.setText("STOPPED".equals(highlightAction) ? "⏹ STOPPED" : "📍 RETURNED");
            h.tvStatus.setTextColor(Color.parseColor("#00FF9D"));
            statusPill.setColor(Color.parseColor("#2A082E"));
            statusPill.setStroke(Math.round(1.5f * density), Color.parseColor("#F6C95E"));
            h.tvMeta.setTextColor(Color.WHITE);
            h.tvRuntime.setTextColor(Color.parseColor("#FDE68A"));
            highlightPid = "";
        } else if (isBanned) {
            // FULL BRIGHT CRIMSON RED CARD FOR SUSPENDED ACCOUNTS!
            h.cardRoot.setBackground(new ThemeMorphEngine.Melted3DClayDrawable(
                Color.parseColor("#B91C1C"), Color.parseColor("#7F1D1D"), Color.parseColor("#450A0A"),
                Color.parseColor("#FF2E63"), Color.parseColor("#FCA5A5"), th.radiusDp, 3, density, false, true
            ));
            h.tvName.setTextColor(Color.WHITE);
            h.tvStatus.setText("🚫 SUSPENDED");
            h.tvStatus.setTextColor(Color.WHITE);
            statusPill.setColor(Color.parseColor("#DC2626"));
            statusPill.setStroke(Math.round(1.8f * density), Color.parseColor("#FECACA"));
            h.tvMeta.setTextColor(Color.parseColor("#FEE2E2"));
            h.tvRuntime.setTextColor(Color.parseColor("#FECACA"));
        } else if (isRunning) {
            h.cardRoot.setBackground(new ThemeMorphEngine.Melted3DClayDrawable(
                Color.parseColor("#065F46"), Color.parseColor("#044231"), Color.parseColor("#02261C"),
                Color.parseColor("#00FF9D"), Color.parseColor("#A7F3D0"), th.radiusDp, 3, density, false, true
            ));
            h.tvName.setTextColor(Color.WHITE);
            h.tvStatus.setText("🟢 RUN • " + SlotManager.formatDuration(activeElapsedMs));
            h.tvStatus.setTextColor(Color.parseColor("#022C22"));
            statusPill.setColor(Color.parseColor("#00FF9D"));
            statusPill.setStroke(Math.round(1.8f * density), Color.WHITE);
            h.tvMeta.setTextColor(Color.parseColor("#D1FAE5"));
            h.tvRuntime.setTextColor(Color.parseColor("#FDE68A"));
        } else if ("LIVE".equals(st)) {
            h.cardRoot.setBackground(ThemeMorphEngine.makeCardForPosition(ctx, th, position, density));
            h.tvName.setTextColor(th.txtPrimary);
            // BIG GLOWING GREEN LIVE PILL THAT STANDS OUT INSTANTLY!
            h.tvStatus.setText("🟢 LIVE");
            h.tvStatus.setTextColor(Color.parseColor("#022C22"));
            statusPill.setColor(Color.parseColor("#00FF88"));
            statusPill.setStroke(Math.round(2.0f * density), Color.parseColor("#D1FAE5"));
            h.tvMeta.setTextColor(th.txtSecondary);
            h.tvRuntime.setTextColor(th.accent2);
        } else {
            h.cardRoot.setBackground(ThemeMorphEngine.makeCardForPosition(ctx, th, position, density));
            h.tvName.setTextColor(th.txtPrimary);
            h.tvStatus.setText("● READY");
            h.tvStatus.setTextColor(th.accent1);
            statusPill.setColor(Color.parseColor("#26000000"));
            statusPill.setStroke(Math.round(1.2f * density), th.accent1);
            h.tvMeta.setTextColor(th.txtSecondary);
            h.tvRuntime.setTextColor(th.accent2);
        }
        h.tvStatus.setBackground(statusPill);
        h.tvStatus.setPadding(padH, padV, padH, padV);
        h.tvStatus.setElevation(("LIVE".equals(st) || isRunning || isBanned) ? (6f * density) : 0f);

        h.tvName.setTypeface(tf, Typeface.BOLD);
        h.tvName.setTextSize(13.2f * fontScale);
        h.tvStatus.setTypeface(tf, Typeface.BOLD);
        h.tvStatus.setTextSize(("LIVE".equals(st) || isBanned) ? (11.8f * fontScale) : (10.2f * fontScale));
        h.tvMeta.setTypeface(tf, Typeface.NORMAL);
        h.tvMeta.setTextSize(10.0f * fontScale);
        h.tvRuntime.setTypeface(tf, Typeface.BOLD);
        h.tvRuntime.setTextSize(9.8f * fontScale);

        // NO '#' before serial! Starts directly with clean profile number (e.g. 12, 70, 100)!
        int serNum = p.optInt("serial", position + 1);
        String userTag = user.isEmpty() ? "" : (" • @" + user);
        String cleanTitle = rawName.replace("#", "").trim();
        if (cleanTitle.equalsIgnoreCase("@" + user) || cleanTitle.isEmpty()) cleanTitle = "ANTI-V2 " + serNum;
        h.tvName.setText((p.optBoolean("pinned", false) ? "📌 " : "") + serNum + " • " + cleanTitle + userTag);
        h.tvMeta.setText(dev + " • C" + chr + " • " + fpCode + " • 📁 " + folder);

        // Full A-to-Z Runtime Summary Line (Started, Stopped, Elapsed & Total Time Given!)
        if (isRunning) {
            h.tvRuntime.setText("⏱️ শুরু: " + (lastOp.isEmpty() ? "Just Now" : lastOp) + " • চলছে: " + SlotManager.formatDuration(activeElapsedMs) + " • মোট টাইম: " + SlotManager.formatDuration(totalMs));
        } else if (!lastOp.isEmpty()) {
            h.tvRuntime.setText("🕒 শুরু: " + lastOp + (lastStop.isEmpty() ? "" : (" • বন্ধ: " + lastStop)) + " • মোট টাইম: " + SlotManager.formatDuration(totalMs));
        } else {
            h.tvRuntime.setText("🆕 এখনো রান হয়নি • মোট টাইম: 0s • তৈরি: " + p.optString("created_at", "--"));
        }

        h.btnCopyUser.setTypeface(tf, Typeface.BOLD);
        h.btnCopyUser.setText(user.isEmpty() ? "📋 User" : ("📋 @" + (user.length() > 8 ? user.substring(0, 8) + ".." : user)));
        h.btnCopyUser.setOnClickListener(v -> { bounce(v); copyFast("Username", user); });

        h.btnCopyToken.setTypeface(tf, Typeface.BOLD);
        h.btnCopyToken.setText(tok.isEmpty() ? "🔑 --" : "🔑 Tok");
        h.btnCopyToken.setOnClickListener(v -> { bounce(v); copyFast("auth_token", tok); });

        h.btnCardVault.setTypeface(tf, Typeface.BOLD);
        h.btnCardVault.setOnClickListener(v -> { bounce(v); listener.onVault(p); });

        h.btnMore.setOnClickListener(v -> { bounce(v); listener.onMore(p); });

        h.cbSelect.setOnCheckedChangeListener(null);
        if (selectMode) {
            h.cbSelect.setVisibility(View.VISIBLE);
            h.cbSelect.setChecked(selectedIds != null && selectedIds.contains(pid));
            h.cbSelect.setOnCheckedChangeListener((b, ch) -> listener.onToggleSelect(pid, ch));
        } else {
            h.cbSelect.setVisibility(View.GONE);
        }

        if (isRunning) {
            h.btnResume.setVisibility(View.VISIBLE);
            android.graphics.drawable.GradientDrawable playActiveBg = new android.graphics.drawable.GradientDrawable();
            playActiveBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
            playActiveBg.setCornerRadius(7f * density);
            playActiveBg.setColor(android.graphics.Color.parseColor("#0EA5E9"));
            playActiveBg.setStroke(Math.round(1.8f * density), android.graphics.Color.parseColor("#E0F2FE"));
            h.btnResume.setBackground(playActiveBg);
            h.btnResume.setImageResource(R.drawable.ic_play);
            h.btnResume.setColorFilter(android.graphics.Color.WHITE);
            h.btnResume.setOnClickListener(v -> { bounce(v); listener.onLaunch(p); });

            android.graphics.drawable.GradientDrawable stopBg = new android.graphics.drawable.GradientDrawable();
            stopBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
            stopBg.setCornerRadius(7f * density);
            stopBg.setColor(android.graphics.Color.parseColor("#EF4444"));
            stopBg.setStroke(Math.round(1.2f * density), android.graphics.Color.parseColor("#FCA5A5"));
            h.btnLaunch.setBackground(stopBg);
            h.btnLaunch.setImageResource(R.drawable.ic_stop);
            h.btnLaunch.setColorFilter(android.graphics.Color.WHITE);
            h.btnLaunch.setOnClickListener(v -> { bounce(v); listener.onStop(p); });
        } else {
            h.btnResume.setVisibility(View.GONE);
            android.graphics.drawable.GradientDrawable launchBg = new android.graphics.drawable.GradientDrawable();
            launchBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
            launchBg.setCornerRadius(7f * density);
            launchBg.setColor(android.graphics.Color.parseColor(isBanned ? "#EF4444" : "#16A34A"));
            h.btnLaunch.setBackground(launchBg);
            h.btnLaunch.setImageResource(R.drawable.ic_play);
            h.btnLaunch.setColorFilter(android.graphics.Color.WHITE);
            h.btnLaunch.setOnClickListener(v -> { bounce(v); listener.onLaunch(p); });
        }

        h.cardRoot.setOnLongClickListener(v -> { HapticEngine.play(ctx, v, HapticEngine.PATTERN_EDIT_SAVE); listener.onLongPress(pid); return true; });
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        LinearLayout cardRoot;
        CheckBox cbSelect;
        TextView tvName, tvStatus, tvMeta, tvRuntime;
        Button btnCopyUser, btnCopyToken, btnCardVault;
        ImageButton btnResume, btnLaunch, btnMore;

        VH(@NonNull View v) {
            super(v);
            cardRoot = v.findViewById(R.id.cardRoot);
            cbSelect = v.findViewById(R.id.cbSelect);
            tvName = v.findViewById(R.id.tvProfileName);
            tvStatus = v.findViewById(R.id.tvProfileStatus);
            tvMeta = v.findViewById(R.id.tvProfileMeta);
            tvRuntime = v.findViewById(R.id.tvProfileRuntime);
            btnCopyUser = v.findViewById(R.id.btnCopyUser);
            btnCopyToken = v.findViewById(R.id.btnCopyToken);
            btnCardVault = v.findViewById(R.id.btnCardVault);
            btnResume = v.findViewById(R.id.btnResume);
            btnLaunch = v.findViewById(R.id.btnLaunch);
            btnMore = v.findViewById(R.id.btnMore);
        }
    }
}
