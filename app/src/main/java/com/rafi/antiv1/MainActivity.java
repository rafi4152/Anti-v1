package com.rafi.antiv1;

import android.animation.ValueAnimator;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private FrameLayout rootMainFrame;
    private LinearLayout rootMain, topBarMain, bottomBarMain, statsStripMain, searchBarBox;
    private View viewProfiles, viewMotivation, viewControlHub, bulkActionBar, djCornerFrameMain;
    private LinearLayout folderStrip, motivationContainer, controlHubContainer;
    private TextView tvAppTitle, tvEngineBadge, tvTrashCount, tvBulkLabel, tvStatTotal, tvStatRunning, tvStatLive, tvStatBanned;
    private Button btnBulkHub, btnTopChoco, btnTopEq;
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvProfiles;
    private LinearLayoutManager layoutManager;
    private ProfileAdapter adapter;
    private Parcelable savedRvState = null;
    private ValueAnimator djAnimator;

    private JSONArray profiles = new JSONArray(), trash = new JSONArray();
    private List<String> folders = new ArrayList<>();
    private final Set<String> selectedIds = new HashSet<>();

    private String currentFolder = "All", searchQuery = "", statusFilter = "ALL";
    private boolean selectMode = false;
    private int activeTab = 0;
    private int displayHz = 60;
    private EditText activeImportInput = null;
    private static final int REQ_IMPORT_FILE = 812;
    private static final int REQ_RESTORE_ZIP = 813;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable morphWatcher = new Runnable() {
        @Override public void run() {
            if (ThemeMorphEngine.checkAndAutoMorphIfDue(MainActivity.this)) {
                HapticEngine.play(MainActivity.this, HapticEngine.PATTERN_MORPH);
                applyThemeAndFont();
                refreshAll();
                if (activeTab == 2) renderControlHubTab();
                Toast.makeText(MainActivity.this, "🍫 অটো-মরফ: নতুন 3D চকলেট ও লাইটিং অ্যাপ্লাই হয়েছে!", Toast.LENGTH_SHORT).show();
            }
            handler.postDelayed(this, 30000L);
        }
    };

    private final Runnable motiPopupWatcher = new Runnable() {
        @Override public void run() {
            if (ConfigStore.isMotiPopupEnabled(MainActivity.this)) {
                MotivationEngine.showNonIntrusivePopupBanner(MainActivity.this, rootMainFrame);
            }
            long delayMs = ConfigStore.getMotiPopupMinutes(MainActivity.this) * 60L * 1000L;
            handler.postDelayed(this, Math.max(60000L, delayMs));
        }
    };

    private final Runnable liveRuntimeTicker = new Runnable() {
        @Override public void run() {
            if (activeTab == 0 && SlotManager.count(MainActivity.this) > 0 && adapter != null && rvProfiles != null && rvProfiles.getScrollState() == RecyclerView.SCROLL_STATE_IDLE) {
                adapter.notifyDataSetChanged();
            }
            handler.postDelayed(this, 15000L);
        }
    };

    private int bgCheckCursor = 0;
    private volatile boolean bgCheckBusy = false;
    private final java.util.Map<String, Long> bgLastCheckedMap = new java.util.concurrent.ConcurrentHashMap<>();
    private final Runnable bgUsernameMonitor = new Runnable() {
        @Override public void run() {
            boolean hasUnchecked = false;
            if (!bgCheckBusy && profiles != null && profiles.length() > 0 && (rvProfiles == null || rvProfiles.getScrollState() == RecyclerView.SCROLL_STATE_IDLE)) {
                final List<JSONObject> batch = new ArrayList<>();
                final boolean allowTok = ConfigStore.isAutoFetchUserFromToken(MainActivity.this);
                long now = System.currentTimeMillis();
                for (int i = 0; i < profiles.length() && batch.size() < 3; i++) {
                    JSONObject cand = profiles.optJSONObject(i);
                    if (cand == null) continue;
                    String st = cand.optString("x_status", "NEW");
                    String u = cand.optString("x_user", "").trim().replace("@", "");
                    String tk = cand.optString("auth_token", "").trim();
                    String cid = cand.optString("id", "");
                    long prev = bgLastCheckedMap.containsKey(cid) ? bgLastCheckedMap.get(cid) : 0L;
                    boolean canCheck = !u.isEmpty() || (allowTok && !tk.isEmpty());
                    if (canCheck && ("NEW".equals(st) || "CHECK".equals(st)) && (now - prev) >= 12000L) {
                        batch.add(cand); bgLastCheckedMap.put(cid, now); hasUnchecked = true;
                    }
                }
                if (batch.isEmpty() && ConfigStore.isAutoUserCheckEnabled(MainActivity.this)) {
                    int len = profiles.length();
                    for (int tries = 0; tries < len; tries++) {
                        JSONObject cand = profiles.optJSONObject((bgCheckCursor + tries) % len);
                        if (cand == null) continue;
                        String u = cand.optString("x_user", "").trim().replace("@", "");
                        String cid = cand.optString("id", "");
                        long prev = bgLastCheckedMap.containsKey(cid) ? bgLastCheckedMap.get(cid) : 0L;
                        if (!u.isEmpty() && (now - prev) >= 180000L) {
                            batch.add(cand); bgLastCheckedMap.put(cid, now); bgCheckCursor = (bgCheckCursor + tries + 1) % len; break;
                        }
                    }
                }
                if (!batch.isEmpty()) {
                    bgCheckBusy = true;
                    new Thread(() -> {
                        boolean anyChanged = false;
                        try {
                            java.util.concurrent.ExecutorService ex = java.util.concurrent.Executors.newFixedThreadPool(batch.size());
                            List<java.util.concurrent.Future<Boolean>> futs = new ArrayList<>();
                            for (final JSONObject item : batch) {
                                futs.add(ex.submit(() -> {
                                    try {
                                        String pid = item.optString("id");
                                        String uname = item.optString("x_user", "").trim().replace("@", "");
                                        String tok = item.optString("auth_token", "").trim();
                                        String oldSt = item.optString("x_status", "");
                                        AccountCheckerEngine.Result r = (!uname.isEmpty())
                                            ? AccountCheckerEngine.checkSingleTokenSafe("", uname, false)
                                            : AccountCheckerEngine.checkSingleTokenSafe(tok, "", allowTok);
                                        if ((!"CHECK".equals(r.status) && !r.status.equals(oldSt)) || (!r.username.isEmpty() && uname.isEmpty())) {
                                            JSONObject upd = new JSONObject();
                                            if (!"CHECK".equals(r.status)) upd.put("x_status", r.status);
                                            if (!r.username.isEmpty()) upd.put("x_user", r.username);
                                            ProfileDatabase.updateProfileFields(getApplicationContext(), pid, upd);
                                            return true;
                                        }
                                    } catch (Exception ignored) {}
                                    return false;
                                }));
                            }
                            for (java.util.concurrent.Future<Boolean> f : futs) {
                                try { if (Boolean.TRUE.equals(f.get(8500L, java.util.concurrent.TimeUnit.MILLISECONDS))) anyChanged = true; } catch (Exception ignored) { f.cancel(true); }
                            }
                            ex.shutdownNow();
                        } catch (Exception ignored) {
                        } finally {
                            bgCheckBusy = false;
                            if (anyChanged) handler.post(() -> { if (!isFinishing() && !isDestroyed()) { reloadData(); refreshAll(); } });
                        }
                    }).start();
                }
            }
            handler.postDelayed(this, hasUnchecked ? 5000L : 60000L);
        }
    };

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void bounce(View v) {
        HapticEngine.play(this, v, HapticEngine.PATTERN_TAP);
        if (!ConfigStore.isBounceAnim(this) || v == null) return;
        v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(45).withLayer().withEndAction(() ->
            v.animate().scaleX(1f).scaleY(1f).setDuration(65).withLayer().start()
        ).start();
    }

    private void copyClip(String lbl, String val) {
        if (val == null || val.trim().isEmpty()) { Toast.makeText(this, lbl + " খালি!", Toast.LENGTH_SHORT).show(); return; }
        ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(lbl, val));
        HapticEngine.play(this, HapticEngine.PATTERN_TAP);
        Toast.makeText(this, "📋 " + lbl + " কপি হয়েছে ✓", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        displayHz = RefreshRateHelper.forceMaxRefreshRate(this);
        setContentView(R.layout.activity_main);

        rootMainFrame = findViewById(R.id.rootMainFrame);
        rootMain = findViewById(R.id.rootMain);
        topBarMain = findViewById(R.id.topBarMain);
        bottomBarMain = findViewById(R.id.bottomBarMain);
        statsStripMain = findViewById(R.id.statsStripMain);
        searchBarBox = findViewById(R.id.searchBarBox);
        djCornerFrameMain = findViewById(R.id.djCornerFrameMain);

        viewProfiles = findViewById(R.id.viewProfiles);
        viewMotivation = findViewById(R.id.viewMotivation);
        viewControlHub = findViewById(R.id.viewControlHub);
        bulkActionBar = findViewById(R.id.bulkActionBar);
        folderStrip = findViewById(R.id.folderStrip);
        motivationContainer = findViewById(R.id.motivationContainer);
        controlHubContainer = findViewById(R.id.controlHubContainer);

        tvAppTitle = findViewById(R.id.tvAppTitle);
        tvEngineBadge = findViewById(R.id.tvEngineBadge);
        tvTrashCount = findViewById(R.id.tvTrashCount);
        tvBulkLabel = findViewById(R.id.tvBulkLabel);
        tvStatTotal = findViewById(R.id.tvStatTotal);
        tvStatRunning = findViewById(R.id.tvStatRunning);
        tvStatLive = findViewById(R.id.tvStatLive);
        tvStatBanned = findViewById(R.id.tvStatBanned);
        btnBulkHub = findViewById(R.id.btnBulkHub);
        btnTopChoco = findViewById(R.id.btnTopChoco);
        btnTopEq = findViewById(R.id.btnTopEq);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        rvProfiles = findViewById(R.id.rvProfiles);

        swipeRefresh.setColorSchemeColors(Color.parseColor("#F4C95D"), Color.parseColor("#10B981"));
        swipeRefresh.setProgressBackgroundColorSchemeColor(Color.parseColor("#2E1610"));
        swipeRefresh.setOnRefreshListener(() -> {
            HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
            savedRvState = layoutManager.onSaveInstanceState();
            reloadData();
            refreshAll();
            swipeRefresh.setRefreshing(false);
            Toast.makeText(this, "↻ রিফ্রেশ সম্পন্ন ✓", Toast.LENGTH_SHORT).show();
        });

        layoutManager = new LinearLayoutManager(this);
        rvProfiles.setLayoutManager(layoutManager);
        rvProfiles.setHasFixedSize(true);
        rvProfiles.setItemViewCacheSize(40);
        rvProfiles.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(RecyclerView rv, int st) {
                ThemeMorphEngine.IS_USER_SCROLLING = (st != RecyclerView.SCROLL_STATE_IDLE);
            }
        });
        adapter = new ProfileAdapter(this, new ProfileAdapter.Listener() {
            @Override public void onLaunch(JSONObject p) { launchSingleProfile(p); }
            @Override public void onStop(JSONObject p) { stopSingleProfileSilently(p); }
            @Override public void onVault(JSONObject p) {
                CookieEditorDialog.show(MainActivity.this, p, false, () -> {
                    reloadData(); refreshAll();
                    String pid = p.optString("id", "");
                    if (!pid.isEmpty() && (!p.optString("x_user", "").trim().isEmpty() || !p.optString("auth_token", "").trim().isEmpty())) {
                        runSafeLiveChecker(Collections.singletonList(pid));
                    }
                });
            }
            @Override public void onMore(JSONObject p) { showProfileOptions(p); }
            @Override public void onToggleSelect(String pid, boolean ch) {
                if (ch) selectedIds.add(pid); else selectedIds.remove(pid);
                btnBulkHub.setText("⚡ বাল্ক (" + selectedIds.size() + ")");
            }
            @Override public void onLongPress(String pid) {
                selectMode = true; selectedIds.add(pid); refreshAll();
            }
        });
        rvProfiles.setAdapter(adapter);

        btnTopChoco.setOnClickListener(v -> { bounce(v); showChocolateModePickerDialog(); });
        btnTopEq.setOnClickListener(v -> {
            bounce(v);
            EqualizerStudioDialog.show(this, () -> {
                applyThemeAndFont();
                refreshAll();
                if (activeTab == 2) renderControlHubTab();
            });
        });
        findViewById(R.id.btnTopTrash).setOnClickListener(v -> { bounce(v); showTrashManagerDialog(); });
        findViewById(R.id.btnTopBulk).setOnClickListener(v -> {
            bounce(v); selectMode = !selectMode;
            if (!selectMode) selectedIds.clear();
            refreshAll();
        });
        findViewById(R.id.btnSelectAll).setOnClickListener(v -> {
            bounce(v);
            for (JSONObject o : getFilteredProfiles()) selectedIds.add(o.optString("id"));
            refreshAll();
        });
        findViewById(R.id.btnBulkImport).setOnClickListener(v -> { bounce(v); showBulkImportDialog(); });
        findViewById(R.id.btnBulkExport).setOnClickListener(v -> {
            bounce(v);
            List<JSONObject> list = selectedIds.isEmpty() ? getFilteredProfiles() : getSelectedObjects();
            showMultiFormatExportDialog(list);
        });
        findViewById(R.id.btnBulkLaunch10).setOnClickListener(v -> { bounce(v); launchBatchAtomic(true); });
        btnBulkHub.setOnClickListener(v -> { bounce(v); showBulkActionHub(); });

        findViewById(R.id.statTotal).setOnClickListener(v -> { statusFilter = "ALL"; refreshAll(); });
        findViewById(R.id.statRunning).setOnClickListener(v -> showActiveSlotsDialog());
        findViewById(R.id.statLive).setOnClickListener(v -> { statusFilter = "LIVE"; refreshAll(); });
        findViewById(R.id.statBanned).setOnClickListener(v -> { statusFilter = "SUSPENDED"; refreshAll(); });

        EditText etSearch = findViewById(R.id.etSearch);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { searchQuery = s.toString().trim().toLowerCase(); bindRecycler(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        findViewById(R.id.btnFolderOrganize).setOnClickListener(v -> { bounce(v); showFolderOrganizeStudio(false); });
        findViewById(R.id.btnFolderManager).setOnClickListener(v -> { bounce(v); showBulkFolderManager(); });
        findViewById(R.id.btnQuickRun10).setOnClickListener(v -> { bounce(v); stopAllSlotsSilently(); Toast.makeText(this, "⏹ সব রানিং প্রোফাইল বন্ধ করা হয়েছে ✓", Toast.LENGTH_SHORT).show(); });

        findViewById(R.id.navProfiles).setOnClickListener(v -> { bounce(v); switchTab(0); });
        findViewById(R.id.navMotivation).setOnClickListener(v -> { bounce(v); switchTab(1); });
        findViewById(R.id.fabCreate).setOnClickListener(v -> { bounce(v); showCreateOrImportDialog(); });
        findViewById(R.id.navControlHub).setOnClickListener(v -> { bounce(v); switchTab(2); });

        askNonIntrusivePermissions();
    }

    private void applyThemeAndFont() {
        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(this);
        Typeface tf = ThemeMorphEngine.getFontTypeface(this, ConfigStore.getFontIndex(this));
        float density = getResources().getDisplayMetrics().density;

        rootMainFrame.setBackgroundColor(th.bgMain);
        android.graphics.drawable.Drawable hdBg = ThemeMorphEngine.loadHdBackdrop(this, th);
        if (hdBg != null) rootMain.setBackground(hdBg); else rootMain.setBackgroundColor(th.bgMain);
        topBarMain.setBackground(ThemeMorphEngine.make3DCardOriented(th.cardTop, th.bgBar, th.accent1, 0, density, th.orientation));
        bottomBarMain.setBackground(ThemeMorphEngine.make3DCardOriented(th.bgBar, th.cardBot, th.accent2, 0, density, th.orientation));
        if (statsStripMain != null) {
            statsStripMain.setBackground(ThemeMorphEngine.makeDeep3DCard(th.cardTop, th.cardMid, th.cardBot, th.accent1, th.radiusDp, th.borderDp, density, th.isLight));
        }
        if (searchBarBox != null) {
            searchBarBox.setBackground(ThemeMorphEngine.makeDeep3DCard(th.cardTop, th.cardMid, th.cardBot, th.accent2, th.radiusDp, th.borderDp, density, th.isLight));
        }

        tvAppTitle.setTextColor(th.txtPrimary);
        tvEngineBadge.setTextColor(th.accent1);
        ThemeMorphEngine.applyFontRecursive(rootMain, tf);

        if (djAnimator != null) { djAnimator.cancel(); djAnimator = null; }
        djAnimator = ThemeMorphEngine.attachGpuBorderRimLighting(this, djCornerFrameMain, th);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(morphWatcher);
        handler.removeCallbacks(motiPopupWatcher);
        handler.removeCallbacks(liveRuntimeTicker);
        handler.removeCallbacks(bgUsernameMonitor);
        if (layoutManager != null) savedRvState = layoutManager.onSaveInstanceState();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        displayHz = RefreshRateHelper.forceMaxRefreshRate(this);
        ThemeMorphEngine.checkAndAutoMorphIfDue(this);
        applyThemeAndFont();
        handler.removeCallbacks(morphWatcher);
        handler.postDelayed(morphWatcher, 30000L);
        handler.removeCallbacks(motiPopupWatcher);
        handler.removeCallbacks(liveRuntimeTicker);
        handler.postDelayed(motiPopupWatcher, 12000L);
        handler.removeCallbacks(liveRuntimeTicker);
        handler.postDelayed(liveRuntimeTicker, 1000L);
        handler.removeCallbacks(bgUsernameMonitor);
        handler.postDelayed(bgUsernameMonitor, 4000L);

        reloadData();
        if (profiles.length() == 0) {
            for (int i = 1; i <= 3; i++) profiles.put(ProfileDatabase.createNewProfile(this, i, "X Main"));
            ProfileDatabase.saveProfiles(this, profiles);
        }

        String[] ret = ConfigStore.consumeLastReturnedProfile(this);
        final String returnedPid = ret[0];
        final String returnedAction = ret[1];
        if (!returnedPid.isEmpty()) {
            // Stay inside the EXACT folder the user was working in! Never force reset to "All"!
            String targetFolder = currentFolder;
            for (int i = 0; i < profiles.length(); i++) {
                JSONObject o = profiles.optJSONObject(i);
                if (o != null && returnedPid.equals(o.optString("id"))) {
                    String pf = o.optString("folder", "X Main");
                    if (!"All".equals(currentFolder) && !pf.equals(currentFolder)) {
                        targetFolder = pf;
                    }
                    break;
                }
            }
            currentFolder = targetFolder;
            statusFilter = "ALL";
            searchQuery = "";
            if (activeTab != 0) switchTab(0);
            adapter.setHighlightPid(returnedPid, returnedAction);
        }
        refreshAll();

        if (!returnedPid.isEmpty()) {
            rvProfiles.post(() -> {
                int pos = adapter.indexOfPid(returnedPid);
                if (pos >= 0) {
                    layoutManager.scrollToPositionWithOffset(pos, dp(68));
                    rvProfiles.postDelayed(() -> adapter.notifyItemChanged(pos), 60);
                }
            });
        } else if (savedRvState != null) {
            rvProfiles.post(() -> layoutManager.onRestoreInstanceState(savedRvState));
        }

        if (activeTab == 1) renderMotivationTab();
        else if (activeTab == 2) renderControlHubTab();
    }

    private void askNonIntrusivePermissions() {
        if (Build.VERSION.SDK_INT >= 23) {
            List<String> req = new ArrayList<>();
            if (Build.VERSION.SDK_INT >= 33) {
                req.add("android.permission.POST_NOTIFICATIONS");
                req.add("android.permission.READ_MEDIA_IMAGES");
                req.add("android.permission.READ_MEDIA_VIDEO");
            } else {
                req.add("android.permission.WRITE_EXTERNAL_STORAGE");
                req.add("android.permission.READ_EXTERNAL_STORAGE");
            }
            List<String> need = new ArrayList<>();
            for (String p : req) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) need.add(p);
            if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 201);
        }
    }

    private void reloadData() {
        profiles = ProfileDatabase.loadProfiles(this);
        trash = ProfileDatabase.loadTrash(this);
        folders = ProfileDatabase.loadFolders(this);
    }

    private void switchTab(int idx) {
        activeTab = idx;
        viewProfiles.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
        viewMotivation.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
        viewControlHub.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);

        findViewById(R.id.navProfiles).setBackgroundResource(idx == 0 ? R.drawable.bg_btn_surface : 0);
        findViewById(R.id.navMotivation).setBackgroundResource(idx == 1 ? R.drawable.bg_btn_surface : 0);
        findViewById(R.id.navControlHub).setBackgroundResource(idx == 2 ? R.drawable.bg_btn_surface : 0);

        if (idx == 1) renderMotivationTab();
        else if (idx == 2) renderControlHubTab();
        else refreshAll();
    }

    private void refreshAll() {
        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(this);
        tvEngineBadge.setText(displayHz + "Hz • " + th.category + " • " + ConfigStore.getDefaultZoom(this) + "% Zoom");
        tvTrashCount.setText(String.valueOf(trash.length()));
        tvBulkLabel.setText(selectMode ? "✕" : "Bulk");
        bulkActionBar.setVisibility(selectMode ? View.VISIBLE : View.GONE);
        btnBulkHub.setText("⚡ বাল্ক (" + selectedIds.size() + ")");

        int tot = profiles.length(), live = 0, dead = 0;
        for (int i = 0; i < tot; i++) {
            String st = profiles.optJSONObject(i).optString("x_status", "NEW");
            if ("LIVE".equals(st)) live++; else if ("SUSPENDED".equals(st) || "DEAD".equals(st)) dead++;
        }
        tvStatTotal.setText(String.valueOf(tot));
        tvStatRunning.setText(SlotManager.count(this) + "/10");
        tvStatLive.setText(String.valueOf(live));
        tvStatBanned.setText(String.valueOf(dead));

        renderFolderStrip();
        bindRecycler();
    }

    private void renderFolderStrip() {
        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(this);
        Typeface tf = ThemeMorphEngine.getFontTypeface(this, ConfigStore.getFontIndex(this));
        folderStrip.removeAllViews();
        for (final String f : folders) {
            boolean act = f.equals(currentFolder);
            Button b = new Button(this);
            b.setText(f); b.setAllCaps(false); b.setTextSize(10.8f);
            b.setTypeface(tf, Typeface.BOLD);
            b.setTextColor(act ? Color.parseColor("#1A0B05") : th.txtPrimary);
            b.setBackgroundResource(act ? R.drawable.bg_btn_gold : R.drawable.bg_btn_surface);
            b.setPadding(dp(11), dp(2), dp(11), dp(2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30));
            lp.setMargins(0, 0, dp(5), 0);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> { bounce(v); currentFolder = f; refreshAll(); });
            folderStrip.addView(b);
        }
    }

    private List<JSONObject> getFilteredProfiles() {
        List<JSONObject> pinned = new ArrayList<>(), rest = new ArrayList<>();
        for (int i = 0; i < profiles.length(); i++) {
            JSONObject o = profiles.optJSONObject(i); if (o == null) continue;
            if (!"All".equals(currentFolder) && !currentFolder.equals(o.optString("folder", "X Main"))) continue;
            String st = o.optString("x_status", "NEW");
            if ("LIVE".equals(statusFilter) && !"LIVE".equals(st)) continue;
            if ("SUSPENDED".equals(statusFilter) && !"SUSPENDED".equals(st) && !"DEAD".equals(st)) continue;
            if (!searchQuery.isEmpty()) {
                String hay = (o.optString("name") + " " + o.optString("x_user") + " " + o.optString("auth_token") + " " + o.optString("fp_code") + " " + o.optString("note")).toLowerCase();
                if (!hay.contains(searchQuery)) continue;
            }
            if (o.optBoolean("pinned", false)) pinned.add(o); else rest.add(o);
        }
        pinned.addAll(rest);
        return pinned;
    }

    private void bindRecycler() {
        adapter.submitData(getFilteredProfiles(), selectMode, selectedIds);
    }

    private void showChocolateModePickerDialog() {
        int curMode = Math.abs(ConfigStore.getInt(this, "choco_mode_idx", 0)) % ThemeMorphEngine.CHOCOLATE_MODES.length;
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        for (int i = 0; i < ThemeMorphEngine.CHOCOLATE_MODES.length; i++) {
            final int idx = i;
            String[] cm = ThemeMorphEngine.CHOCOLATE_MODES[i];
            int fIdx = Integer.parseInt(cm[12]) % ThemeMorphEngine.FONT_NAMES.length;
            boolean isCur = (i == curMode);
            cards.add(new NeonCardDialogHelper.CardOption(
                (isCur ? "✅ " : "🍨 ") + cm[0],
                cm[1] + " • Font: " + ThemeMorphEngine.FONT_NAMES[fIdx],
                isCur ? "ACTIVE" : "APPLY",
                cm[5],
                cm[7],
                cm[10],
                () -> {
                    ThemeMorphEngine.selectChocolateMode(MainActivity.this, idx);
                    HapticEngine.play(MainActivity.this, HapticEngine.PATTERN_MORPH);
                    applyThemeAndFont();
                    refreshAll();
                    if (activeTab == 2) renderControlHubTab();
                    Toast.makeText(MainActivity.this, "🍫 Applied: " + cm[0], Toast.LENGTH_SHORT).show();
                }
            ));
        }
        NeonCardDialogHelper.showCardMenu(
            this,
            "🎨 20 Reference Designer & Melted Chocolate Themes",
            "আলাদা ফ্লেভার, ডিপ 3D গ্লেজ ও ফন্ট — প্রতি " + ConfigStore.getAutoMorphMinutes(this) + " মিনিট পর পর অটো-মরফ!",
            cards,
            "🎲 Random Morph",
            () -> {
                ThemeMorphEngine.ThemeSpec next = ThemeMorphEngine.morphNow(MainActivity.this);
                HapticEngine.play(MainActivity.this, HapticEngine.PATTERN_MORPH);
                applyThemeAndFont();
                refreshAll();
                if (activeTab == 2) renderControlHubTab();
                Toast.makeText(MainActivity.this, "🎭 Morphed: " + next.name, Toast.LENGTH_SHORT).show();
            }
        );
    }

    // GLOBAL AUTO-SCRIPT MANAGER (Add / Edit / Delete / Toggle ON-OFF!)
    private void showGlobalScriptsManager() {
        final JSONArray scripts = GlobalScriptEngine.loadScripts(this);
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        for (int i = 0; i < scripts.length(); i++) {
            final int idx = i;
            final JSONObject sc = scripts.optJSONObject(i);
            final boolean on = sc.optBoolean("enabled", true);
            cards.add(new NeonCardDialogHelper.CardOption(
                (on ? "🟢 " : "⚪ ") + sc.optString("name"),
                "Domain: " + sc.optString("domain", "*") + " • ট্যাপ করে ON/OFF, Edit বা Delete করো",
                on ? "ON" : "OFF",
                on ? "#0C3D31" : "#2E1610",
                on ? "#071E19" : "#1A0B07",
                on ? "#10B981" : "#94A3B8",
                () -> {
                    List<NeonCardDialogHelper.CardOption> acts = new ArrayList<>();
                    acts.add(new NeonCardDialogHelper.CardOption(
                        on ? "⏸️ এই স্ক্রিপ্ট OFF করো" : "▶️ এই স্ক্রিপ্ট ON করো",
                        "সব প্রোফাইলে অটো-রান টগল করো",
                        "TOGGLE", "#3B1D15", "#24110C", "#F4C95D",
                        () -> {
                            try { sc.put("enabled", !on); scripts.put(idx, sc); GlobalScriptEngine.saveScripts(this, scripts); showGlobalScriptsManager(); } catch (Exception ignored) {}
                        }
                    ));
                    acts.add(new NeonCardDialogHelper.CardOption(
                        "✏️ স্ক্রিপ্ট এডিট করো",
                        "নাম, ডোমেইন ফিল্টার বা JS কোড বদলাও",
                        "EDIT", "#142B59", "#0A1630", "#38BDF8",
                        () -> showAddOrEditGlobalScriptDialog(scripts, idx)
                    ));
                    acts.add(new NeonCardDialogHelper.CardOption(
                        "🗑️ স্ক্রিপ্ট ডিলিট করো",
                        "গ্লোবাল লিস্ট থেকে স্থায়ীভাবে মুছে ফেলো",
                        "DEL", "#450A0A", "#1F0505", "#EF4444",
                        () -> {
                            scripts.remove(idx);
                            GlobalScriptEngine.saveScripts(this, scripts);
                            HapticEngine.play(this, HapticEngine.PATTERN_DELETE_WIPE);
                            showGlobalScriptsManager();
                        }
                    ));
                    NeonCardDialogHelper.showCardMenu(this, "📜 " + sc.optString("name"), "Global Auto-Script Control", acts, null, null);
                }
            ));
        }
        NeonCardDialogHelper.showCardMenu(
            this,
            "📜 Global Auto-Script Studio (" + scripts.length() + " Scripts)",
            "চালু থাকা প্রতিটি স্ক্রিপ্ট সব প্রোফাইল ওপেন করলেই অটো রান হবে!",
            cards,
            "➕ নতুন Auto-Script",
            () -> showAddOrEditGlobalScriptDialog(scripts, -1)
        );
    }

    private void showAddOrEditGlobalScriptDialog(final JSONArray scripts, final int editIdx) {
        JSONObject old = (editIdx >= 0) ? scripts.optJSONObject(editIdx) : null;
        LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(10), dp(14), dp(10));
        final EditText eN = mkIn(this, "স্ক্রিপ্টের নাম (যেমন: Auto Dark / Auto Scroll)", old != null ? old.optString("name") : "");
        final EditText eD = mkIn(this, "ডোমেইন ফিল্টার (* = সব সাইট, অথবা x.com)", old != null ? old.optString("domain", "*") : "*");
        final EditText eC = mkIn(this, "JavaScript কোড পেস্ট করো...", old != null ? old.optString("code") : "");
        eC.setMinLines(5);
        lay.addView(eN); lay.addView(eD); lay.addView(eC);

        new AlertDialog.Builder(this).setTitle(editIdx >= 0 ? "✏️ Edit Global Auto-Script" : "➕ নতুন Global Auto-Script").setView(lay)
            .setPositiveButton("💾 সেভ করো ✓", (d, w) -> {
                try {
                    JSONObject obj = new JSONObject()
                        .put("id", old != null ? old.optString("id") : ("gs_" + System.currentTimeMillis()))
                        .put("name", eN.getText().toString().trim().isEmpty() ? "Custom Auto Script" : eN.getText().toString().trim())
                        .put("domain", eD.getText().toString().trim().isEmpty() ? "*" : eD.getText().toString().trim())
                        .put("enabled", old == null || old.optBoolean("enabled", true))
                        .put("code", eC.getText().toString().trim());
                    if (editIdx >= 0) scripts.put(editIdx, obj); else scripts.put(obj);
                    GlobalScriptEngine.saveScripts(this, scripts);
                    HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
                    Toast.makeText(this, "✅ Global Auto-Script সেভ হয়েছে!", Toast.LENGTH_SHORT).show();
                } catch (Exception ignored) {}
            })
            .setNegativeButton("বাতিল", null).show();
    }

    private void show300MFingerprintPersonaStudio() {
        Random r = new Random();
        final long[] avSeed = new long[]{Math.abs(r.nextLong()) + 1L};
        final int[] styleIdx = new int[]{ConfigStore.getAvatarStyleIdx(this)};
        final int[] sceneIdx = new int[]{ConfigStore.getAvatarSceneIdx(this)};
        final boolean[] isPostMode = new boolean[]{false};
        final boolean[] lockChar = new boolean[]{false};
        final boolean[] lockScene = new boolean[]{false};
        final boolean[] lockPersona = new boolean[]{false};
        final String[] langPref = new String[]{ConfigStore.getPersonaLang(this)};
        final JSONObject[] curFp = new JSONObject[]{FingerprintMatrixEngine.buildIdentityByNumber(avSeed[0])};
        final JSONObject[] curPe = new JSONObject[]{OfflineSpintaxEngine.buildPersonaBySeed(this, avSeed[0], langPref[0])};
        final String[] postCaption = new String[]{OfflineSpintaxEngine.genViralHook(this)};
        final android.graphics.Bitmap[] curBmp = new android.graphics.Bitmap[]{
            AnimeAvatarGenerator.generateMatureAnimeAvatar(avSeed[0], styleIdx[0], sceneIdx[0], curPe[0].optString("full_name", "X"), false, postCaption[0])
        };

        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(this);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(th.bgMain);
        LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(14), dp(14), dp(14));
        final AlertDialog dlg = new AlertDialog.Builder(this).setView(sv).create();

        TextView head = new TextView(this);
        head.setText("💎 100M+ Persona, Avatar & Viral X-Post Studio (Lock + Custom)");
        head.setTextColor(th.accent1); head.setTextSize(13f); head.setTypeface(null, Typeface.BOLD); head.setPadding(0, 0, 0, dp(8));
        lay.addView(head);

        final android.widget.ImageView ivAvatar = new android.widget.ImageView(this);
        ivAvatar.setImageBitmap(curBmp[0]);
        ivAvatar.setAdjustViewBounds(true);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(230), dp(185));
        ilp.gravity = android.view.Gravity.CENTER_HORIZONTAL; ilp.setMargins(0, 0, 0, dp(8));
        ivAvatar.setLayoutParams(ilp);
        lay.addView(ivAvatar);

        LinearLayout pickRow = new LinearLayout(this); pickRow.setOrientation(LinearLayout.HORIZONTAL);
        final Button bMode = new Button(this);
        bMode.setText("🖼️ 1:1 DP"); bMode.setTextColor(Color.parseColor("#1A0B05")); bMode.setAllCaps(false); bMode.setTextSize(9.5f); bMode.setTypeface(null, Typeface.BOLD);
        bMode.setBackgroundResource(R.drawable.bg_btn_gold);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, dp(35), 0.9f); mlp.setMargins(0, 0, dp(3), dp(6)); bMode.setLayoutParams(mlp);

        final Button bLang = new Button(this);
        bLang.setText("🌍 " + langPref[0]); bLang.setTextColor(Color.WHITE); bLang.setAllCaps(false); bLang.setTextSize(9.5f);
        bLang.setBackgroundResource(R.drawable.bg_btn_surface);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, dp(35), 0.85f); llp.setMargins(0, 0, dp(3), dp(6)); bLang.setLayoutParams(llp);

        final Button bSty = new Button(this);
        bSty.setText("🎭 " + (styleIdx[0] + 1) + "/18"); bSty.setTextColor(Color.WHITE); bSty.setAllCaps(false); bSty.setTextSize(9.5f);
        bSty.setBackgroundResource(R.drawable.bg_btn_purple);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(35), 0.95f); slp.setMargins(0, 0, dp(3), dp(6)); bSty.setLayoutParams(slp);

        final Button bScn = new Button(this);
        bScn.setText("🌆 " + (sceneIdx[0] + 1) + "/5"); bScn.setTextColor(Color.WHITE); bScn.setAllCaps(false); bScn.setTextSize(9.5f);
        bScn.setBackgroundResource(R.drawable.bg_btn_cyan);
        LinearLayout.LayoutParams sclp = new LinearLayout.LayoutParams(0, dp(35), 0.9f); sclp.setMargins(0, 0, 0, dp(6)); bScn.setLayoutParams(sclp);

        pickRow.addView(bMode); pickRow.addView(bLang); pickRow.addView(bSty); pickRow.addView(bScn);
        lay.addView(pickRow);

        LinearLayout lockRow = new LinearLayout(this); lockRow.setOrientation(LinearLayout.HORIZONTAL);
        CheckBox cbLChar = new CheckBox(this); cbLChar.setText("🔒 Art"); cbLChar.setTextColor(Color.WHITE); cbLChar.setTextSize(10f);
        cbLChar.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        cbLChar.setOnCheckedChangeListener((b, ch) -> lockChar[0] = ch);

        CheckBox cbLScn = new CheckBox(this); cbLScn.setText("🔒 Scene"); cbLScn.setTextColor(Color.WHITE); cbLScn.setTextSize(10f);
        cbLScn.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        cbLScn.setOnCheckedChangeListener((b, ch) -> lockScene[0] = ch);

        CheckBox cbLPer = new CheckBox(this); cbLPer.setText("🔒 Persona"); cbLPer.setTextColor(Color.WHITE); cbLPer.setTextSize(10f);
        cbLPer.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        cbLPer.setOnCheckedChangeListener((b, ch) -> lockPersona[0] = ch);
        lockRow.addView(cbLChar); lockRow.addView(cbLScn); lockRow.addView(cbLPer);
        lay.addView(lockRow);

        final EditText etPostCap = mkIn(this, "✍️ Viral X Post Caption (পোস্ট কার্ডে বসবে)", postCaption[0]);
        lay.addView(etPostCap);

        final TextView tvDetails = new TextView(this);
        tvDetails.setTextColor(Color.WHITE); tvDetails.setTextSize(11f);
        tvDetails.setBackgroundResource(R.drawable.bg_card_obsidian); tvDetails.setPadding(dp(11), dp(9), dp(11), dp(9));
        lay.addView(tvDetails);

        final Runnable rebuildArt = () -> {
            postCaption[0] = etPostCap.getText().toString().trim();
            curBmp[0] = AnimeAvatarGenerator.generateMatureAnimeAvatar(
                avSeed[0], styleIdx[0], sceneIdx[0], curPe[0].optString("full_name", "X"), isPostMode[0], postCaption[0]
            );
            ivAvatar.setImageBitmap(curBmp[0]);
            JSONObject f = curFp[0], p = curPe[0];
            tvDetails.setText(
                "👤 PERSONA (" + p.optString("lang") + " • " + p.optString("persona_code") + ")\n" +
                "• Name: " + p.optString("full_name") + "  |  @User: @" + p.optString("username") + "\n" +
                "• Pass: " + p.optString("password") + "  |  DOB: " + p.optString("dob") + "\n" +
                "• Bio: " + p.optString("bio") + "\n" +
                "• Web: " + p.optString("website") + "\n" +
                "🎨 ART: " + AnimeAvatarGenerator.STYLE_NAMES[styleIdx[0]] + " (" + (isPostMode[0] ? "1280x720 X-Post" : "1024x1024 DP") + ")\n" +
                "🛡️ FP: " + f.optString("fp_code") + " • " + f.optString("device_name")
            );
        };
        rebuildArt.run();

        bMode.setOnClickListener(v -> {
            isPostMode[0] = !isPostMode[0];
            bMode.setText(isPostMode[0] ? "🎬 16:9 Post" : "🖼️ 1:1 DP");
            rebuildArt.run();
        });

        bLang.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("🌍 Country / Language")
            .setItems(OfflineSpintaxEngine.LANG_LABELS, (d2, which) -> {
                langPref[0] = OfflineSpintaxEngine.LANG_CODES[which];
                ConfigStore.setPersonaLang(this, langPref[0]);
                bLang.setText("🌍 " + langPref[0]);
                if (!lockPersona[0]) curPe[0] = OfflineSpintaxEngine.buildPersonaBySeed(this, avSeed[0], langPref[0]);
                rebuildArt.run();
            }).show());

        bSty.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("🎭 18 Pro Templates (18M+ Variations)")
            .setItems(AnimeAvatarGenerator.STYLE_NAMES, (d2, which) -> {
                styleIdx[0] = which;
                ConfigStore.setAvatarStyleIdx(this, which);
                bSty.setText("🎭 " + (which + 1) + "/18");
                rebuildArt.run();
            }).show());

        bScn.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("🌆 5 Background Scenes")
            .setItems(AnimeAvatarGenerator.SCENE_NAMES, (d2, which) -> {
                sceneIdx[0] = which;
                ConfigStore.setAvatarSceneIdx(this, which);
                bScn.setText("🌆 " + (which + 1) + "/5");
                rebuildArt.run();
            }).show());

        Button bRoll = new Button(this);
        bRoll.setText("🎲 Generate Unlocked (100M+ Variations + New Post Hook)");
        bRoll.setTextColor(Color.parseColor("#1A0B05")); bRoll.setAllCaps(false); bRoll.setTypeface(null, Typeface.BOLD);
        bRoll.setBackgroundResource(R.drawable.bg_btn_gold);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38));
        rlp.setMargins(0, dp(8), 0, dp(6)); bRoll.setLayoutParams(rlp);
        bRoll.setOnClickListener(v -> {
            HapticEngine.play(this, v, HapticEngine.PATTERN_TAP);
            avSeed[0] = Math.abs(r.nextLong()) + 1L;
            if (!lockChar[0]) { styleIdx[0] = (int) (avSeed[0] % AnimeAvatarGenerator.STYLE_NAMES.length); bSty.setText("🎭 " + (styleIdx[0] + 1) + "/18"); }
            if (!lockScene[0]) { sceneIdx[0] = (int) ((avSeed[0] / 7L) % AnimeAvatarGenerator.SCENE_NAMES.length); bScn.setText("🌆 " + (sceneIdx[0] + 1) + "/5"); }
            if (!lockPersona[0]) {
                curFp[0] = FingerprintMatrixEngine.buildIdentityByNumber(avSeed[0]);
                curPe[0] = OfflineSpintaxEngine.buildPersonaBySeed(this, avSeed[0], langPref[0]);
                etPostCap.setText(OfflineSpintaxEngine.genViralHook(this));
            }
            rebuildArt.run();
        });
        lay.addView(bRoll);

        Button bSaveAv = new Button(this);
        bSaveAv.setText("📥 1-Click Save High-Res Image (~200KB Unique JPEG)");
        bSaveAv.setTextColor(Color.WHITE); bSaveAv.setAllCaps(false); bSaveAv.setTypeface(null, Typeface.BOLD);
        bSaveAv.setBackgroundResource(R.drawable.bg_btn_cyan);
        LinearLayout.LayoutParams avlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38));
        avlp.setMargins(0, 0, 0, dp(6)); bSaveAv.setLayoutParams(avlp);
        bSaveAv.setOnClickListener(v -> {
            try {
                rebuildArt.run();
                String tag = (isPostMode[0] ? "post_" : "dp_") + curPe[0].optString("username", "v2");
                File f = AnimeAvatarGenerator.saveAvatarToDownloads(this, curBmp[0], tag);
                HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
                Toast.makeText(this, "✅ সেভ হয়েছে: Download/Anti_V2_Avatars/" + f.getName() + " (" + (f.length()/1024) + " KB)", Toast.LENGTH_LONG).show();
            } catch (Exception e) { Toast.makeText(this, "❌ Error: " + e.getMessage(), Toast.LENGTH_SHORT).show(); }
        });
        lay.addView(bSaveAv);

        LinearLayout cpRow = new LinearLayout(this); cpRow.setOrientation(LinearLayout.HORIZONTAL);
        Button bCpU = new Button(this); bCpU.setText("📋 @User"); bCpU.setTextColor(Color.WHITE); bCpU.setAllCaps(false); bCpU.setTextSize(10f); bCpU.setBackgroundResource(R.drawable.bg_btn_surface);
        bCpU.setLayoutParams(new LinearLayout.LayoutParams(0, dp(34), 1f));
        bCpU.setOnClickListener(v -> copyClip("Username", curPe[0].optString("username")));
        Button bCpB = new Button(this); bCpB.setText("📋 Bio"); bCpB.setTextColor(Color.WHITE); bCpB.setAllCaps(false); bCpB.setTextSize(10f); bCpB.setBackgroundResource(R.drawable.bg_btn_surface);
        bCpB.setLayoutParams(new LinearLayout.LayoutParams(0, dp(34), 1f));
        bCpB.setOnClickListener(v -> copyClip("Bio", curPe[0].optString("bio")));
        Button bCpP = new Button(this); bCpP.setText("📋 Post"); bCpP.setTextColor(Color.WHITE); bCpP.setAllCaps(false); bCpP.setTextSize(10f); bCpP.setBackgroundResource(R.drawable.bg_btn_surface);
        bCpP.setLayoutParams(new LinearLayout.LayoutParams(0, dp(34), 1f));
        bCpP.setOnClickListener(v -> copyClip("Post Caption", etPostCap.getText().toString()));
        cpRow.addView(bCpU); cpRow.addView(bCpB); cpRow.addView(bCpP);
        LinearLayout.LayoutParams cplp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cplp.setMargins(0, 0, 0, dp(6)); cpRow.setLayoutParams(cplp);
        lay.addView(cpRow);

        Button bCreateProf = new Button(this);
        bCreateProf.setText("➕ এই FP + Persona দিয়ে নতুন প্রোফাইল বানাও ✓");
        bCreateProf.setTextColor(Color.parseColor("#1A0B05")); bCreateProf.setAllCaps(false); bCreateProf.setTypeface(null, Typeface.BOLD);
        bCreateProf.setBackgroundResource(R.drawable.bg_btn_primary);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40));
        clp.setMargins(0, 0, 0, dp(6)); bCreateProf.setLayoutParams(clp);
        bCreateProf.setOnClickListener(v -> {
            int serial = ProfileDatabase.getNextSerial(profiles, trash);
            String folder = "All".equals(currentFolder) ? "X Main" : currentFolder;
            JSONObject prof = ProfileDatabase.createNewProfile(this, serial, folder);
            try {
                JSONObject f = curFp[0], p = curPe[0];
                prof.put("name", p.optString("full_name"));
                prof.put("x_user", p.optString("username"));
                prof.put("x_pass", p.optString("password"));
                prof.put("ua", f.optString("ua"));
                prof.put("device_name", f.optString("device_name"));
                prof.put("chrome", f.optString("chrome"));
                prof.put("fp_code", f.optString("fp_code"));
                prof.put("canvas_hash", f.optString("canvas_hash"));
                prof.put("persona_code", p.optString("persona_code"));
                prof.put("note", "Lang: " + p.optString("lang") + " | Bio: " + p.optString("bio"));
            } catch (Exception ignored) {}
            profiles.put(prof);
            ProfileDatabase.saveProfiles(this, profiles);
            dlg.dismiss(); reloadData(); refreshAll();
            HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
            Toast.makeText(this, "✅ তৈরি হয়েছে: " + prof.optString("name"), Toast.LENGTH_LONG).show();
        });
        lay.addView(bCreateProf);

        sv.addView(lay); dlg.show();
    }

    private void showFolderOrganizeStudio(final boolean onlySelected) {
        final Set<String> scopeIds = (onlySelected && !selectedIds.isEmpty()) ? new HashSet<>(selectedIds) : null;
        final String scopeTitle = (scopeIds != null)
            ? ("🗂️ Bulk Organize (" + scopeIds.size() + " Selected in " + currentFolder + ")")
            : ("🗂️ Folder Organize: [" + currentFolder + "]");

        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        cards.add(new NeonCardDialogHelper.CardOption("🟢 Sort: LIVE → READY → DEAD", "লাইভ আইডিগুলো উপরে এবং ডেড আইডিগুলো নিচে সাজাও", "SORT", "#0C3D31", "#071E19", "#10B981", () -> applyOrganize("SORT_STATUS", scopeIds, null)));
        cards.add(new NeonCardDialogHelper.CardOption("🔢 Re-Index Serials (#1, #2...)", "সিরিয়াল নাম্বার ১ থেকে সুন্দর করে সাজাও", "INDEX", "#3B1D15", "#24110C", "#F4C95D", () -> applyOrganize("RENUMBER", scopeIds, null)));
        cards.add(new NeonCardDialogHelper.CardOption("📌 Auto-Pin All LIVE Accounts", "সব LIVE প্রোফাইল টপে পিন করো", "PIN", "#422E0B", "#1F1607", "#F59E0B", () -> applyOrganize("PIN_LIVE", scopeIds, null)));
        cards.add(new NeonCardDialogHelper.CardOption("🏷️ Batch Rename Prefix", "প্রোফাইলগুলোর নাম সিরিয়াল অনুযায়ী রিনেম করো", "RENAME", "#2E1954", "#160C2B", "#A855F7", () -> {
            final EditText et = mkIn(this, "নতুন নামের প্রিফিক্স", currentFolder);
            new AlertDialog.Builder(this).setTitle("🏷️ Batch Rename").setView(et)
                .setPositiveButton("রিনেম করো ✓", (d, w) -> applyOrganize("RENAME_PREFIX", scopeIds, et.getText().toString().trim()))
                .setNegativeButton("বাতিল", null).show();
        }));
        cards.add(new NeonCardDialogHelper.CardOption("🧹 Remove Duplicate Tokens", "ডুপ্লিকেট টোকেন বা ইউজার থাকলে Trash-এ সরাও", "DEDUP", "#142B59", "#0A1630", "#3B82F6", () -> applyOrganize("DEDUP", scopeIds, null)));
        cards.add(new NeonCardDialogHelper.CardOption("🗑️ Move All DEAD to Trash", "সব সাসপেন্ডেড আইডি এক ক্লিকে Trash-এ পাঠাও", "CLEAN", "#471435", "#220A1A", "#F43F5E", () -> applyOrganize("TRASH_DEAD", scopeIds, null)));
        NeonCardDialogHelper.showCardMenu(this, scopeTitle, "ফোল্ডার-স্কোপড অর্গানাইজার", cards, null, null);
    }

    private void applyOrganize(String mode, Set<String> scopeIds, String prefix) {
        String msg = ProfileDatabase.organizeScoped(this, currentFolder, scopeIds, mode, prefix);
        reloadData(); refreshAll();
        HapticEngine.play(this, HapticEngine.PATTERN_FUNNY);
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private void launchSingleProfile(JSONObject p) {
        if (layoutManager != null) savedRvState = layoutManager.onSaveInstanceState();
        if (ConfigStore.isUseCromiteCustomTabs(this) && CromiteBridge.isCromiteBrowserInstalled(this)) {
            CromiteBridge.openInCromiteCustomTab(this, p.optString("start_url", "https://x.com/home"));
            return;
        }
        int slot = SlotManager.allocateSlot(this, p);
        if (slot < 1) { Toast.makeText(this, "⚠️ সর্বোচ্চ ১০টি স্লট চালু আছে — আগে Active থেকে বন্ধ করো!", Toast.LENGTH_LONG).show(); return; }
        DailyPointsEngine.award(this, 10, "Open Profile");
        Intent in = new Intent(this, SlotManager.getSlotClass(slot));
        in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        in.putExtra("profile_json", p.toString());
        startActivity(in);
    }

    private void stopSingleProfileSilently(JSONObject p) {
        if (layoutManager != null) savedRvState = layoutManager.onSaveInstanceState();
        String pid = p.optString("id");
        int slot = SlotManager.stopAndGetSlot(this, pid);
        if (slot > 0) {
            Intent br = new Intent(BrowserActivity.ACTION_STOP_SLOT);
            br.setPackage(getPackageName()); br.putExtra("pid", pid); br.putExtra("slot", slot);
            sendBroadcast(br);
            if (Build.VERSION.SDK_INT >= 21) {
                try {
                    ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                    if (am != null) {
                        String targetCls = SlotManager.getSlotClass(slot).getName();
                        for (ActivityManager.AppTask t : am.getAppTasks()) {
                            ActivityManager.RecentTaskInfo info = t.getTaskInfo();
                            if (info != null && info.baseIntent != null && info.baseIntent.getComponent() != null && targetCls.equals(info.baseIntent.getComponent().getClassName())) t.finishAndRemoveTask();
                        }
                    }
                } catch (Throwable ignored) {}
            }
        }
        HapticEngine.play(this, HapticEngine.PATTERN_DELETE_WIPE);
        refreshAll();
        if (savedRvState != null) rvProfiles.post(() -> layoutManager.onRestoreInstanceState(savedRvState));
    }

    private void stopAllSlotsSilently() {
        SlotManager.stopAll(this);
        Intent br = new Intent(BrowserActivity.ACTION_STOP_SLOT);
        br.setPackage(getPackageName()); br.putExtra("stop_all", true);
        sendBroadcast(br);
        if (Build.VERSION.SDK_INT >= 21) {
            try {
                ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                if (am != null) {
                    for (ActivityManager.AppTask t : am.getAppTasks()) {
                        ActivityManager.RecentTaskInfo info = t.getTaskInfo();
                        if (info != null && info.baseIntent != null && info.baseIntent.getComponent() != null && info.baseIntent.getComponent().getClassName().contains("BrowserSlot")) t.finishAndRemoveTask();
                    }
                }
            } catch (Throwable ignored) {}
        }
        HapticEngine.play(this, HapticEngine.PATTERN_DELETE_WIPE);
        refreshAll();
    }

    private void launchBatchAtomic(boolean onlySelected) {
        int freeSlots = 10 - SlotManager.count(this);
        if (freeSlots <= 0) { Toast.makeText(this, "⚠️ সর্বোচ্চ ১০টি Active স্লট পূর্ণ আছে!", Toast.LENGTH_LONG).show(); return; }
        List<JSONObject> targets = new ArrayList<>();
        for (JSONObject o : getFilteredProfiles()) {
            if (onlySelected && !selectedIds.contains(o.optString("id"))) continue;
            if (!SlotManager.isRunning(this, o.optString("id"))) targets.add(o);
            if (targets.size() >= freeSlots) break;
        }
        if (targets.isEmpty()) { Toast.makeText(this, "⚠️ রান করার মতো নতুন প্রোফাইল নেই!", Toast.LENGTH_SHORT).show(); return; }
        List<Intent> batch = new ArrayList<>();
        for (JSONObject p : targets) {
            int slot = SlotManager.allocateSlot(this, p);
            if (slot > 0) {
                Intent in = new Intent(this, SlotManager.getSlotClass(slot));
                in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                in.putExtra("profile_json", p.toString());
                batch.add(in);
            }
        }
        if (!batch.isEmpty()) {
            DailyPointsEngine.award(this, batch.size() * 10, "Batch Launch x" + batch.size());
            HapticEngine.play(this, HapticEngine.PATTERN_FUNNY);
            startActivities(batch.toArray(new Intent[0]));
        }
    }

    private void showActiveSlotsDialog() {
        final List<String> pids = SlotManager.getRunningPids(this);
        if (pids.isEmpty()) { Toast.makeText(this, "কোনো স্লট চালু নেই!", Toast.LENGTH_SHORT).show(); return; }
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        for (int i = 0; i < profiles.length(); i++) {
            final JSONObject o = profiles.optJSONObject(i);
            if (o != null && pids.contains(o.optString("id"))) {
                cards.add(new NeonCardDialogHelper.CardOption("🟢 " + o.optString("name"), "ফোল্ডার: " + o.optString("folder"), "OPEN", "#0C3D31", "#071E19", "#00FF9D", () -> launchSingleProfile(o)));
            }
        }
        NeonCardDialogHelper.showCardMenu(this, "🟢 অ্যাক্টিভ স্লট (" + cards.size() + "/10)", "ট্যাপ করলে সরাসরি ওই স্লটে ঢুকবে", cards, "⏹ সব বন্ধ", this::stopAllSlotsSilently);
    }

    private void nuclearWipeProfile(JSONObject p) {
        String pid = p.optString("id");
        stopSingleProfileSilently(p);
        CookieVault.clearVault(this, pid);
        try {
            JSONObject fp = FingerprintMatrixEngine.buildIdentity(pid);
            JSONObject clr = new JSONObject()
                .put("auth_token", "").put("cookies_header", "").put("x_user", "")
                .put("x_status", "NEW").put("saved_tabs", new JSONArray())
                .put("ua", fp.optString("ua")).put("device_name", fp.optString("device_name")).put("chrome", fp.optString("chrome"))
                .put("fp_code", fp.optString("fp_code")).put("canvas_hash", fp.optString("canvas_hash"));
            ProfileDatabase.updateProfileFields(this, pid, clr);
            reloadData(); refreshAll();
            HapticEngine.play(this, HapticEngine.PATTERN_DELETE_WIPE);
            Toast.makeText(this, "🧹 Nuclear Wipe সম্পন্ন — নতুন 300M+ FP সিড সেট ✓", Toast.LENGTH_LONG).show();
        } catch (Exception ignored) {}
    }

    private void showBulkImportDialog() {
        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(this);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(th.bgMain);
        LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(14), dp(14), dp(14));
        final AlertDialog dlg = new AlertDialog.Builder(this).setView(sv).create();

        TextView h = new TextView(this); h.setText("📥 Bulk Import (Unlimited আইডি / টোকেন / JSON)");
        h.setTextColor(th.accent1); h.setTextSize(14f); h.setTypeface(null, Typeface.BOLD); h.setPadding(0, 0, 0, dp(6));
        lay.addView(h);

        final Spinner spF = new Spinner(this);
        List<String> fOpts = new ArrayList<>();
        for (String f : folders) if (!"All".equals(f)) fOpts.add(f);
        if (fOpts.isEmpty()) fOpts.add("X Main");
        spF.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, fOpts));
        if (!"All".equals(currentFolder) && fOpts.contains(currentFolder)) spF.setSelection(fOpts.indexOf(currentFolder));
        lay.addView(spF);

        final EditText etBulk = new EditText(this);
        etBulk.setHint("user1:pass1:token1\nauth_token=xxxx;\n...");
        etBulk.setTextColor(Color.WHITE); etBulk.setHintTextColor(Color.parseColor("#C8A998"));
        etBulk.setBackgroundResource(R.drawable.bg_input_dark); etBulk.setPadding(dp(10), dp(10), dp(10), dp(10));
        etBulk.setMinLines(5); etBulk.setTextSize(11.5f);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        elp.setMargins(0, dp(8), 0, dp(8)); etBulk.setLayoutParams(elp);
        lay.addView(etBulk);
        activeImportInput = etBulk;

        Button bPickFile = new Button(this); bPickFile.setText("📂 ফাইল থেকে লোড (.txt / .json)");
        bPickFile.setTextColor(Color.WHITE); bPickFile.setAllCaps(false); bPickFile.setBackgroundResource(R.drawable.bg_btn_surface);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38));
        flp.setMargins(0, 0, 0, dp(6)); bPickFile.setLayoutParams(flp);
        bPickFile.setOnClickListener(v -> {
            Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT); in.addCategory(Intent.CATEGORY_OPENABLE); in.setType("*/*");
            startActivityForResult(Intent.createChooser(in, "TXT বা JSON সিলেক্ট করো"), REQ_IMPORT_FILE);
        });
        lay.addView(bPickFile);

        Button bGo = new Button(this); bGo.setText("🚀 সবগুলো ইমপোর্ট করো ✓");
        bGo.setTextColor(Color.parseColor("#1A0B05")); bGo.setAllCaps(false); bGo.setTypeface(null, Typeface.BOLD); bGo.setBackgroundResource(R.drawable.bg_btn_primary);
        bGo.setOnClickListener(v -> {
            String raw = etBulk.getText().toString().trim();
            if (raw.isEmpty()) { Toast.makeText(this, "আগে ডাটা পেস্ট করো!", Toast.LENGTH_SHORT).show(); return; }
            String folder = spF.getSelectedItem() != null ? spF.getSelectedItem().toString() : "X Main";
            int added = ProfileDatabase.bulkImportRawText(this, raw, folder);
            activeImportInput = null; dlg.dismiss(); reloadData(); refreshAll();
            HapticEngine.play(this, HapticEngine.PATTERN_FUNNY);
            if (added > 0 && ConfigStore.isAutoFetchUserFromToken(this)) {
                Toast.makeText(this, "✅ " + added + "টি প্রোফাইল ইমপোর্ট হয়েছে — অটো @User ও Live চেক শুরু...", Toast.LENGTH_LONG).show();
                List<String> newIds = new ArrayList<>();
                for (int i = Math.max(0, profiles.length() - added); i < profiles.length(); i++) {
                    newIds.add(profiles.optJSONObject(i).optString("id"));
                }
                runSafeLiveChecker(newIds);
            } else {
                Toast.makeText(this, "✅ " + added + "টি প্রোফাইল সেফভাবে ইমপোর্ট হয়েছে ✓", Toast.LENGTH_LONG).show();
            }
        });
        lay.addView(bGo);

        Button bExp = new Button(this); bExp.setText("📤 সবগুলো এক্সপোর্ট করো (.txt / .json / CSV)");
        bExp.setTextColor(Color.WHITE); bExp.setAllCaps(false); bExp.setTypeface(null, Typeface.BOLD);
        bExp.setBackgroundResource(R.drawable.bg_btn_cyan);
        LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38));
        xlp.setMargins(0, dp(8), 0, 0); bExp.setLayoutParams(xlp);
        bExp.setOnClickListener(v -> {
            activeImportInput = null;
            dlg.dismiss();
            showMultiFormatExportDialog(getFilteredProfiles());
        });
        lay.addView(bExp);

        sv.addView(lay); dlg.show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_IMPORT_FILE && res == RESULT_OK && data != null && data.getData() != null && activeImportInput != null) {
            try {
                InputStream is = getContentResolver().openInputStream(data.getData());
                if (is != null) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"));
                    StringBuilder sb = new StringBuilder(); String l;
                    while ((l = br.readLine()) != null) sb.append(l).append("\n");
                    br.close(); is.close();
                    activeImportInput.setText(sb.toString().trim());
                    Toast.makeText(this, "📂 ফাইল লোড হয়েছে!", Toast.LENGTH_SHORT).show();
                }
            } catch (Exception e) { Toast.makeText(this, "❌ Error: " + e.getMessage(), Toast.LENGTH_SHORT).show(); }
        } else if (req == REQ_RESTORE_ZIP && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                int count = BackupZipManager.restoreFromZipUri(this, data.getData());
                reloadData(); applyThemeAndFont(); refreshAll();
                HapticEngine.play(this, HapticEngine.PATTERN_FUNNY);
                Toast.makeText(this, "✅ ZIP ব্যাকআপ থেকে " + count + "টি ফাইল রিস্টোর হয়েছে!", Toast.LENGTH_LONG).show();
            } catch (Exception e) { Toast.makeText(this, "❌ Restore ব্যর্থ: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
        }
    }

    private void showBulkFolderManager() {
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        cards.add(new NeonCardDialogHelper.CardOption("➕ বাল্ক ফোল্ডার তৈরি", "একসাথে অনেকগুলো ফোল্ডার তৈরি করো", "ADD", "#0C3D31", "#071E19", "#10B981", () -> {
            final EditText et = new EditText(this); et.setHint("প্রতি লাইনে একটি ফোল্ডার:\nX VIP\nX USA"); et.setMinLines(4);
            new AlertDialog.Builder(this).setTitle("➕ বাল্ক ফোল্ডার তৈরি").setView(et).setPositiveButton("তৈরি করো ✓", (d2, w2) -> {
                int add = 0;
                for (String line : et.getText().toString().split("\n")) {
                    String n = line.trim();
                    if (!n.isEmpty() && !folders.contains(n)) { folders.add(n); add++; }
                }
                ProfileDatabase.saveFolders(this, folders); refreshAll();
                Toast.makeText(this, "✓ " + add + "টি ফোল্ডার যোগ হয়েছে!", Toast.LENGTH_SHORT).show();
            }).setNegativeButton("বাতিল", null).show();
        }));
        cards.add(new NeonCardDialogHelper.CardOption("✏️ ফোল্ডার রিনেম করো", "কাস্টম ফোল্ডারের নাম বদলাও", "EDIT", "#3B1D15", "#24110C", "#F4C95D", () -> {
            final List<String> editable = new ArrayList<>();
            for (String f : folders) if (!"All".equals(f)) editable.add(f);
            if (editable.isEmpty()) return;
            new AlertDialog.Builder(this).setTitle("রিনেম ফোল্ডার").setItems(editable.toArray(new String[0]), (d2, idx) -> {
                final String oldN = editable.get(idx);
                final EditText et = new EditText(this); et.setText(oldN);
                new AlertDialog.Builder(this).setTitle("✏️ রিনেম: " + oldN).setView(et).setPositiveButton("সেভ ✓", (d3, w3) -> {
                    String nw = et.getText().toString().trim();
                    if (nw.isEmpty() || folders.contains(nw)) return;
                    folders.set(folders.indexOf(oldN), nw);
                    for (int i = 0; i < profiles.length(); i++) {
                        try { JSONObject o = profiles.getJSONObject(i); if (oldN.equals(o.optString("folder"))) { o.put("folder", nw); profiles.put(i, o); } } catch (Exception ignored) {}
                    }
                    ProfileDatabase.saveFolders(this, folders); ProfileDatabase.saveProfiles(this, profiles);
                    if (oldN.equals(currentFolder)) currentFolder = nw;
                    refreshAll();
                }).setNegativeButton("বাতিল", null).show();
            }).show();
        }));
        cards.add(new NeonCardDialogHelper.CardOption("🗑️ ফোল্ডার ডিলিট করো", "কাস্টম ফোল্ডার ডিলিট করো", "DEL", "#471435", "#220A1A", "#F43F5E", () -> {
            final List<String> editable = new ArrayList<>();
            for (String f : folders) if (!"All".equals(f) && !"X Main".equals(f)) editable.add(f);
            if (editable.isEmpty()) return;
            new AlertDialog.Builder(this).setTitle("🗑️ ফোল্ডার ডিলিট").setItems(editable.toArray(new String[0]), (d2, idx) -> {
                String del = editable.get(idx); folders.remove(del);
                for (int i = 0; i < profiles.length(); i++) {
                    try { JSONObject o = profiles.getJSONObject(i); if (del.equals(o.optString("folder"))) { o.put("folder", "X Main"); profiles.put(i, o); } } catch (Exception ignored) {}
                }
                ProfileDatabase.saveFolders(this, folders); ProfileDatabase.saveProfiles(this, profiles);
                if (del.equals(currentFolder)) currentFolder = "All";
                refreshAll();
            }).show();
        }));
        NeonCardDialogHelper.showCardMenu(this, "📁 বাল্ক ফোল্ডার ম্যানেজার", "কাস্টম ফোল্ডার তৈরি, রিনেম ও ম্যানেজ", cards, null, null);
    }

    private void showCreateOrImportDialog() {
        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(this);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(th.bgMain);
        LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(14), dp(14), dp(14));
        final AlertDialog dlg = new AlertDialog.Builder(this).setView(sv).create();

        TextView h = new TextView(this); h.setText("➕ নতুন Anti V1 প্রোফাইল (300M+ FP)");
        h.setTextColor(th.accent1); h.setTextSize(14f); h.setTypeface(null, Typeface.BOLD); h.setPadding(0, 0, 0, dp(8));
        lay.addView(h);

        final EditText etCount = mkIn(this, "কয়টি তৈরি করবে? (1, 10, 50, 200)", "1"); etCount.setInputType(InputType.TYPE_CLASS_NUMBER);
        final EditText etName = mkIn(this, "প্রোফাইল নাম (ঐচ্ছিক)", "");
        final EditText etSmart = mkIn(this, "ক্রেডেনশিয়াল/টোকেন (user:pass:token / auth_token)", "");
        etSmart.setMinLines(2);

        final Spinner spF = new Spinner(this);
        List<String> fOpts = new ArrayList<>();
        for (String f : folders) if (!"All".equals(f)) fOpts.add(f);
        spF.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, fOpts));
        if (!"All".equals(currentFolder) && fOpts.contains(currentFolder)) spF.setSelection(fOpts.indexOf(currentFolder));

        Button bCreate = new Button(this); bCreate.setText("🚀 তৈরি করো ✓"); bCreate.setTextColor(Color.parseColor("#1A0B05")); bCreate.setAllCaps(false); bCreate.setTypeface(null, Typeface.BOLD); bCreate.setBackgroundResource(R.drawable.bg_btn_primary);
        bCreate.setOnClickListener(v -> {
            int cnt = Math.max(1, Math.min(500, parseIntSafe(etCount.getText().toString(), 1)));
            String baseName = etName.getText().toString().trim();
            String smart = etSmart.getText().toString().trim();
            String folder = spF.getSelectedItem() != null ? spF.getSelectedItem().toString() : "X Main";

            if (smart.contains("\n") && cnt == 1) {
                int added = ProfileDatabase.bulkImportRawText(this, smart, folder);
                dlg.dismiss(); reloadData(); refreshAll();
                Toast.makeText(this, "✓ " + added + "টি প্রোফাইল ইমপোর্ট হয়েছে!", Toast.LENGTH_SHORT).show();
                return;
            }

            int serial = ProfileDatabase.getNextSerial(profiles, trash);
            for (int i = 0; i < cnt; i++) {
                JSONObject p = ProfileDatabase.createNewProfile(this, serial + i, folder);
                try {
                    if (!baseName.isEmpty()) p.put("name", cnt == 1 ? baseName : (baseName + " " + (i + 1)));
                    if (i == 0 && !smart.isEmpty()) CredentialParser.applyToProfile(p, CredentialParser.parseLine(smart));
                } catch (Exception ignored) {}
                profiles.put(p);
            }
            ProfileDatabase.saveProfiles(this, profiles);
            dlg.dismiss(); refreshAll();
            HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
            Toast.makeText(this, "✓ " + cnt + "টি প্রোফাইল তৈরি হয়েছে!", Toast.LENGTH_SHORT).show();
            if (!smart.isEmpty() && profiles.length() >= cnt) {
                List<String> createdIds = new ArrayList<>();
                for (int i = profiles.length() - cnt; i < profiles.length(); i++) {
                    createdIds.add(profiles.optJSONObject(i).optString("id"));
                }
                runSafeLiveChecker(createdIds);
            }
        });

        lay.addView(etCount); lay.addView(etName); lay.addView(etSmart); lay.addView(spF); lay.addView(bCreate);
        sv.addView(lay); dlg.show();
    }

    private EditText mkIn(MainActivity c, String hint, String val) {
        EditText e = new EditText(c); e.setHint(hint); e.setText(val); e.setTextColor(Color.WHITE); e.setHintTextColor(Color.parseColor("#C8A998"));
        e.setBackgroundResource(R.drawable.bg_input_dark); e.setPadding(dp(10), dp(8), dp(10), dp(8)); e.setTextSize(12f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT); lp.setMargins(0, 0, 0, dp(7)); e.setLayoutParams(lp);
        return e;
    }

    private int parseIntSafe(String s, int def) { try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; } }

    private void showProfileOptions(final JSONObject p) {
        final String pid = p.optString("id");
        final boolean pinned = p.optBoolean("pinned", false);
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        cards.add(new NeonCardDialogHelper.CardOption(pinned ? "📌 আনপিন করো" : "📌 টপে পিন করো", "টপে পিন বা আনপিন করো", "PIN", "#422E0B", "#1F1607", "#F59E0B", () -> {
            try { p.put("pinned", !pinned); ProfileDatabase.updateProfileField(this, pid, "pinned", String.valueOf(!pinned)); reloadData(); refreshAll(); } catch (Exception ignored) {}
        }));
        cards.add(new NeonCardDialogHelper.CardOption("⚡ Authentic Live Check", "X থেকে আসল LIVE/DEAD যাচাই করো", "LIVE", "#0C3D31", "#071E19", "#10B981", () -> runSafeLiveChecker(Collections.singletonList(pid))));
        cards.add(new NeonCardDialogHelper.CardOption("🍪 Compact Vault Editor", "টোকেন, কুকি ও ইউজারনেম এডিট", "VAULT", "#3B1D15", "#24110C", "#F4C95D", () -> CookieEditorDialog.show(this, p, false, () -> { reloadData(); refreshAll(); })));
        cards.add(new NeonCardDialogHelper.CardOption("✏️ নাম / URL / জুম এডিট", "নাম, স্টার্ট URL এবং জুম % বদলাও", "EDIT", "#142B59", "#0A1630", "#3B82F6", () -> {
            LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(10), dp(14), dp(10));
            final EditText eN = mkIn(this, "নাম", p.optString("name"));
            final EditText eU = mkIn(this, "Start URL", p.optString("start_url", "https://x.com/home"));
            final EditText eZ = mkIn(this, "Zoom % (Default 90)", String.valueOf(p.optInt("zoom_pct", ConfigStore.getDefaultZoom(this))));
            lay.addView(eN); lay.addView(eU); lay.addView(eZ);
            new AlertDialog.Builder(this).setTitle("✏️ এডিট প্রোফাইল").setView(lay).setPositiveButton("সেভ ✓", (d2, w2) -> {
                try {
                    ProfileDatabase.updateProfileFields(this, pid, new JSONObject()
                        .put("name", eN.getText().toString().trim())
                        .put("start_url", eU.getText().toString().trim())
                        .put("zoom_pct", Math.max(65, Math.min(125, parseIntSafe(eZ.getText().toString(), 90)))));
                    reloadData(); refreshAll();
                } catch (Exception ignored) {}
            }).setNegativeButton("বাতিল", null).show();
        }));
        cards.add(new NeonCardDialogHelper.CardOption("📁 ফোল্ডার পরিবর্তন", "বর্তমান: " + p.optString("folder", "X Main"), "MOVE", "#2E1954", "#160C2B", "#A855F7", () -> {
            final List<String> fOpts = new ArrayList<>();
            for (String f : folders) if (!"All".equals(f)) fOpts.add(f);
            new AlertDialog.Builder(this).setTitle("📁 ফোল্ডার বেছে নাও").setItems(fOpts.toArray(new String[0]), (d2, idx) -> {
                ProfileDatabase.updateProfileField(this, pid, "folder", fOpts.get(idx)); reloadData(); refreshAll();
            }).show();
        }));
        cards.add(new NeonCardDialogHelper.CardOption("🎭 300M+ FP ও UA রোটেট", "নতুন হার্ডওয়্যার সিড ও Chrome UA দাও", "SEED", "#152138", "#0C1322", "#38BDF8", () -> {
            JSONObject fp = FingerprintMatrixEngine.buildIdentity(pid);
            try {
                ProfileDatabase.updateProfileFields(this, pid, new JSONObject().put("ua", fp.optString("ua")).put("device_name", fp.optString("device_name")).put("chrome", fp.optString("chrome")).put("fp_code", fp.optString("fp_code")));
                reloadData(); refreshAll();
                Toast.makeText(this, "🎭 নতুন FP: " + fp.optString("fp_code"), Toast.LENGTH_SHORT).show();
            } catch (Exception ignored) {}
        }));
        cards.add(new NeonCardDialogHelper.CardOption("🧹 Nuclear Wipe", "কুকি ও ব্যান স্ট্যাটাস মুছে ফ্রেশ করো", "WIPE", "#471435", "#220A1A", "#EC4899", () -> nuclearWipeProfile(p)));
        cards.add(new NeonCardDialogHelper.CardOption("🗑️ Trash-এ পাঠাও", "Trash-এ সরাও", "TRASH", "#450A0A", "#1F0505", "#EF4444", () -> moveIdsToTrash(Collections.singleton(pid))));
        NeonCardDialogHelper.showCardMenu(this, "🍫 " + p.optString("name"), p.optString("device_name") + " • " + p.optString("fp_code"), cards, null, null);
    }

    // EXPANDED BULK EDITING HUB (Bulk Zoom, Bulk Start URL, Bulk Scripts, Bulk FP Rotate, Bulk Organize!)
    private void showBulkActionHub() {
        if (selectedIds.isEmpty()) { Toast.makeText(this, "আগে প্রোফাইল সিলেক্ট করো!", Toast.LENGTH_SHORT).show(); return; }
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        cards.add(new NeonCardDialogHelper.CardOption("🚀 সিলেক্টেড রান (১০ স্লট)", "আলাদা প্রসেসে ওপেন করো", "RUN", "#0C3D31", "#071E19", "#10B981", () -> launchBatchAtomic(true)));
        cards.add(new NeonCardDialogHelper.CardOption("📥 সিলেক্টেড প্রোফাইলগুলোতে কুকি/টোকেন বসাও", "যেই " + selectedIds.size() + "টি সিলেক্ট করছো ঠিক ওগুলোতেই লাইন বাই লাইন টোকেন/কুকি বসাবে!", "INJECT", "#0E3554", "#081A2E", "#00F5D4", () -> {
            final List<JSONObject> selList = getSelectedObjects();
            LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(10), dp(14), dp(10));
            TextView tv = new TextView(this);
            tv.setText("প্রতি লাইনে ১টা করে টোকেন/কুকি/combo পেস্ট করো (" + selList.size() + "টি সিলেক্টেড প্রোফাইলে ক্রমানুসারে বসবে):");
            tv.setTextColor(Color.WHITE); tv.setTextSize(11f); tv.setPadding(0, 0, 0, dp(6));
            final EditText et = mkIn(this, "line1: user:pass:token বা auth_token=...\nline2: ...", "");
            et.setMinLines(5);
            lay.addView(tv); lay.addView(et);
            new AlertDialog.Builder(this).setTitle("📥 Bulk Inject into " + selList.size() + " Selected").setView(lay)
                .setPositiveButton("⚡ বসিয়ে সেভ করো ✓", (d2, w2) -> {
                    String[] lines = et.getText().toString().trim().split("\\r?\\n");
                    List<String> valid = new ArrayList<>();
                    for (String ln : lines) if (!ln.trim().isEmpty()) valid.add(ln.trim());
                    int updated = 0;
                    List<String> idsToCheck = new ArrayList<>();
                    for (int i = 0; i < Math.min(selList.size(), valid.size()); i++) {
                        JSONObject targetProf = selList.get(i);
                        CredentialParser.Parsed parsed = CredentialParser.parseLine(valid.get(i));
                        CredentialParser.applyToProfile(targetProf, parsed);
                        try { targetProf.put("x_status", "CHECK"); } catch (Exception ignored) {}
                        String tpid = targetProf.optString("id");
                        CookieVault.clearVault(this, tpid);
                        ProfileDatabase.updateProfileFields(this, tpid, targetProf);
                        idsToCheck.add(tpid);
                        updated++;
                    }
                    reloadData(); refreshAll();
                    HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
                    Toast.makeText(this, "✅ " + updated + "টি সিলেক্টেড প্রোফাইলে কুকি/টোকেন বসানো হয়েছে!", Toast.LENGTH_LONG).show();
                    if (!idsToCheck.isEmpty() && ConfigStore.isAutoFetchUserFromToken(this)) {
                        runSafeLiveChecker(idsToCheck);
                    }
                })
                .setNegativeButton("বাতিল", null).show();
        }));
        cards.add(new NeonCardDialogHelper.CardOption("🔍 বাল্ক জুম ও Start URL এডিট", "সব সিলেক্টেড প্রোফাইলের জুম (যেমন 90%) ও URL এক ক্লিকে বদলাও", "EDIT", "#3B1D15", "#24110C", "#F4C95D", () -> {
            LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(10), dp(14), dp(10));
            final EditText eZ = mkIn(this, "সবার জন্য জুম % (যেমন: 90)", String.valueOf(ConfigStore.getDefaultZoom(this))); eZ.setInputType(InputType.TYPE_CLASS_NUMBER);
            final EditText eU = mkIn(this, "সবার জন্য Start URL (খালি রাখলে চেঞ্জ হবে না)", "");
            lay.addView(eZ); lay.addView(eU);
            new AlertDialog.Builder(this).setTitle("🔍 বাল্ক এডিট (" + selectedIds.size() + "টি)").setView(lay).setPositiveButton("অ্যাপ্লাই ✓", (d2, w2) -> {
                int z = Math.max(65, Math.min(125, parseIntSafe(eZ.getText().toString(), 90)));
                String u = eU.getText().toString().trim();
                for (String id : selectedIds) {
                    try {
                        JSONObject upd = new JSONObject().put("zoom_pct", z);
                        if (!u.isEmpty()) upd.put("start_url", u);
                        ProfileDatabase.updateProfileFields(this, id, upd);
                    } catch (Exception ignored) {}
                }
                reloadData(); refreshAll();
                HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
                Toast.makeText(this, "✅ " + selectedIds.size() + "টি প্রোফাইল আপডেট হয়েছে!", Toast.LENGTH_SHORT).show();
            }).setNegativeButton("বাতিল", null).show();
        }));
        cards.add(new NeonCardDialogHelper.CardOption("📜 Global Auto-Scripts ম্যানেজার", "সব প্রোফাইলের জন্য অটো-স্ক্রিপ্ট অ্যাড/রিমুভ করো", "SCRIPTS", "#142B59", "#0A1630", "#38BDF8", this::showGlobalScriptsManager));
        cards.add(new NeonCardDialogHelper.CardOption("🗂️ Bulk Organize", "সর্ট, রিনেম, পিন বা ডিডুপ করো", "ORGANIZE", "#2E1954", "#160C2B", "#A855F7", () -> showFolderOrganizeStudio(true)));
        cards.add(new NeonCardDialogHelper.CardOption("⚡ Authentic Live Check", "সিলেক্টেড আইডিগুলোর আসল স্ট্যাটাস যাচাই করো", "CHECK", "#0C3D31", "#071E19", "#34D399", () -> runSafeLiveChecker(new ArrayList<>(selectedIds))));
        cards.add(new NeonCardDialogHelper.CardOption("📁 অন্য ফোল্ডারে মুভ", "পছন্দের ফোল্ডারে পাঠাও", "MOVE", "#422E0B", "#1F1607", "#F59E0B", () -> {
            final List<String> fOpts = new ArrayList<>();
            for (String f : folders) if (!"All".equals(f)) fOpts.add(f);
            new AlertDialog.Builder(this).setTitle("কোন ফোল্ডারে নিবে?").setItems(fOpts.toArray(new String[0]), (d2, idx) -> {
                String dst = fOpts.get(idx);
                for (String id : selectedIds) ProfileDatabase.updateProfileField(this, id, "folder", dst);
                reloadData(); refreshAll();
            }).show();
        }));
        cards.add(new NeonCardDialogHelper.CardOption("🎭 সবার 300M+ FP ও UA রোটেট", "ইউনিক হার্ডওয়্যার সিড দাও", "ROTATE", "#152138", "#0C1322", "#60A5FA", () -> {
            for (String id : selectedIds) {
                JSONObject fp = FingerprintMatrixEngine.buildIdentity(id);
                try { ProfileDatabase.updateProfileFields(this, id, new JSONObject().put("ua", fp.optString("ua")).put("device_name", fp.optString("device_name")).put("chrome", fp.optString("chrome")).put("fp_code", fp.optString("fp_code"))); } catch (Exception ignored) {}
            }
            reloadData(); refreshAll();
        }));
        cards.add(new NeonCardDialogHelper.CardOption("📤 মাল্টি-ফরম্যাট এক্সপোর্ট / CSV", "কম্বো, টোকেন, কুকি, JSON বা CSV", "EXPORT", "#0E3554", "#081A2E", "#00E5FF", () -> showMultiFormatExportDialog(getSelectedObjects())));
        cards.add(new NeonCardDialogHelper.CardOption("🗑️ সিলেক্টেড Trash-এ পাঠাও", "Trash-এ সরাও", "TRASH", "#450A0A", "#1F0505", "#EF4444", () -> moveIdsToTrash(new HashSet<>(selectedIds))));
        NeonCardDialogHelper.showCardMenu(this, "⚡ বাল্ক এডিটিং ও কমান্ড হাব (" + selectedIds.size() + "টি)", "সব বাল্ক কন্ট্রোল এক জায়গায়", cards, null, null);
    }

    private List<JSONObject> getSelectedObjects() {
        List<JSONObject> out = new ArrayList<>();
        for (int i = 0; i < profiles.length(); i++) {
            JSONObject o = profiles.optJSONObject(i);
            if (o != null && selectedIds.contains(o.optString("id"))) out.add(o);
        }
        return out;
    }

    private void showMultiFormatExportDialog(final List<JSONObject> list) {
        if (list.isEmpty()) return;
        String[][] fmts = {
            {"user:pass:authtoken", "কম্বো ফরম্যাট কপি", "UPT", "#3B1D15", "#24110C", "#F4C95D"},
            {"auth_token=xxx;", "হেডার টোকেন কপি", "TOKEN", "#0C3D31", "#071E19", "#10B981"},
            {"Raw Token Only", "শুধু টোকেন কপি", "RAW_TOKEN", "#422E0B", "#1F1607", "#F59E0B"},
            {"Full Cookie Header", "সম্পূর্ণ কুকি হেডার কপি", "COOKIE_HEADER", "#2E1954", "#160C2B", "#A855F7"},
            {"Full JSON Backup", "সম্পূর্ণ JSON কপি", "JSON", "#142B59", "#0A1630", "#3B82F6"}
        };
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        for (final String[] f : fmts) cards.add(new NeonCardDialogHelper.CardOption(f[0], f[1], "COPY", f[3], f[4], f[5], () -> copyClip(f[0], ProfileDatabase.exportMultiFormat(list, f[2]))));
        cards.add(new NeonCardDialogHelper.CardOption("📊 Save as CSV File", "Download/Anti_V2_Exports-এ CSV সেভ করো", "CSV", "#0C3D31", "#071E19", "#34D399", () -> {
            try { File f = ProfileDatabase.exportCsvToDownloads(this, list); Toast.makeText(this, "📊 Saved: " + f.getName(), Toast.LENGTH_LONG).show(); }
            catch (Exception e) { Toast.makeText(this, "❌ Error: " + e.getMessage(), Toast.LENGTH_SHORT).show(); }
        }));
        NeonCardDialogHelper.showCardMenu(this, "📤 এক্সপোর্ট ফরম্যাট (" + list.size() + " প্রোফাইল)", "যেকোনো কার্ডে ট্যাপ করো", cards, null, null);
    }

    private void runSafeLiveChecker(final List<String> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) return;
        HapticEngine.play(this, HapticEngine.PATTERN_TAP);
        final boolean allowTok = ConfigStore.isAutoFetchUserFromToken(getApplicationContext());
        Toast.makeText(this, "⚡ টার্বো প্যারালাল চেক শুরু (" + targetIds.size() + "টি, 24 থ্রেড)...", Toast.LENGTH_SHORT).show();

        final JSONArray snap = ProfileDatabase.loadProfiles(getApplicationContext());
        final java.util.Map<String, JSONObject> byId = new java.util.HashMap<>();
        for (int i = 0; i < snap.length(); i++) {
            JSONObject o = snap.optJSONObject(i);
            if (o != null) byId.put(o.optString("id"), o);
        }

        new Thread(() -> {
            final long t0 = System.currentTimeMillis();
            final java.util.concurrent.atomic.AtomicInteger liveC = new java.util.concurrent.atomic.AtomicInteger(0);
            final java.util.concurrent.atomic.AtomicInteger deadC = new java.util.concurrent.atomic.AtomicInteger(0);
            final java.util.concurrent.atomic.AtomicInteger foundUsers = new java.util.concurrent.atomic.AtomicInteger(0);
            final java.util.concurrent.ConcurrentHashMap<String, AccountCheckerEngine.Result> resultsMap = new java.util.concurrent.ConcurrentHashMap<>();

            int poolSize = Math.min(24, Math.max(4, targetIds.size()));
            java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(poolSize);
            for (final String id : targetIds) {
                final JSONObject p = byId.get(id);
                if (p == null) continue;
                final String tok = p.optString("auth_token", "");
                final String usr = p.optString("x_user", "");
                if (tok.isEmpty() && usr.isEmpty()) continue;
                pool.submit(() -> {
                    try {
                        AccountCheckerEngine.Result r = AccountCheckerEngine.checkSingleTokenSafe(tok, usr, allowTok || usr.isEmpty());
                        resultsMap.put(id, r);
                        if ("LIVE".equals(r.status)) liveC.incrementAndGet();
                        else if ("SUSPENDED".equals(r.status)) deadC.incrementAndGet();
                        if (!r.username.isEmpty() && usr.isEmpty()) foundUsers.incrementAndGet();
                    } catch (Throwable ignored) {}
                });
            }
            pool.shutdown();
            try { pool.awaitTermination(25, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException ignored) {}

            // Single atomic batch DB write so 100-1000 profiles never contend on disk IO!
            try {
                JSONArray latest = ProfileDatabase.loadProfiles(getApplicationContext());
                for (int i = 0; i < latest.length(); i++) {
                    JSONObject o = latest.optJSONObject(i);
                    if (o == null) continue;
                    AccountCheckerEngine.Result r = resultsMap.get(o.optString("id"));
                    if (r != null) {
                        if (!"CHECK".equals(r.status)) o.put("x_status", r.status);
                        if (!r.username.isEmpty()) o.put("x_user", r.username);
                        latest.put(i, o);
                    }
                }
                ProfileDatabase.saveProfiles(getApplicationContext(), latest);
            } catch (Exception ignored) {}

            final long sec = Math.max(1L, (System.currentTimeMillis() - t0) / 1000L);
            handler.post(() -> {
                reloadData(); refreshAll();
                Toast.makeText(MainActivity.this,
                    "⚡ " + sec + "s-এ সম্পন্ন: 🟢 " + liveC.get() + " Live • 🚫 " + deadC.get() + " Suspended" +
                    (foundUsers.get() > 0 ? (" • 🔑 " + foundUsers.get() + " @User পাওয়া গেছে") : ""),
                    Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private void moveIdsToTrash(Set<String> ids) {
        JSONArray keep = new JSONArray();
        for (int i = 0; i < profiles.length(); i++) {
            JSONObject o = profiles.optJSONObject(i); if (o == null) continue;
            if (ids.contains(o.optString("id"))) { SlotManager.stopAndGetSlot(this, o.optString("id")); trash.put(o); }
            else keep.put(o);
        }
        profiles = keep;
        ProfileDatabase.saveProfiles(this, profiles); ProfileDatabase.saveTrash(this, trash);
        selectedIds.clear(); selectMode = false;
        HapticEngine.play(this, HapticEngine.PATTERN_DELETE_WIPE);
        refreshAll();
    }

    private void showTrashManagerDialog() {
        if (trash.length() == 0) { Toast.makeText(this, "Trash খালি!", Toast.LENGTH_SHORT).show(); return; }
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        for (int i = 0; i < trash.length(); i++) {
            final int idx = i; final JSONObject item = trash.optJSONObject(i);
            cards.add(new NeonCardDialogHelper.CardOption("🗑️ " + item.optString("name"), "২-ক্লিক সেফটি: ট্যাপ করে Restore বা Delete নিশ্চিত করো", "CONFIRM", "#471435", "#220A1A", "#FB7185", () -> {
                new AlertDialog.Builder(this)
                    .setTitle("🛡️ ২-ক্লিক সেফটি কনফার্মেশন")
                    .setMessage("প্রোফাইল: " + item.optString("name") + "\nভুল ক্লিক এড়াতে নিশ্চিত করো কী করতে চাও:")
                    .setPositiveButton("♻️ হ্যাঁ, রিস্টোর করো", (d2, w2) -> {
                        JSONArray nextT = new JSONArray();
                        for (int j = 0; j < trash.length(); j++) if (j != idx) nextT.put(trash.optJSONObject(j));
                        trash = nextT; if (item != null) profiles.put(item);
                        ProfileDatabase.saveProfiles(this, profiles); ProfileDatabase.saveTrash(this, trash);
                        refreshAll(); Toast.makeText(this, "♻️ রিস্টোর হয়েছে ✓", Toast.LENGTH_SHORT).show();
                    })
                    .setNeutralButton("🔥 স্থায়ী ডিলিট", (d2, w2) -> {
                        JSONArray nextT = new JSONArray();
                        for (int j = 0; j < trash.length(); j++) if (j != idx) nextT.put(trash.optJSONObject(j));
                        trash = nextT; ProfileDatabase.saveTrash(this, trash);
                        refreshAll(); Toast.makeText(this, "🔥 স্থায়ীভাবে ডিলিট হয়েছে ✓", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("বাতিল", null).show();
            }));
        }
        NeonCardDialogHelper.showCardMenu(this, "🗑️ Trash Vault (" + trash.length() + ")", "২-ক্লিক সেফটি চালু (ভুল ট্যাপে রিস্টোর/ডিলিট হবে না)", cards, "🔥 সব ডিলিট", () -> {
            new AlertDialog.Builder(this)
                .setTitle("⚠️ সব ট্র্যাশ স্থায়ীভাবে মুছবে?")
                .setMessage(trash.length() + "টি প্রোফাইল স্থায়ীভাবে মুছে যাবে। নিশ্চিত?")
                .setPositiveButton("হ্যাঁ, সব মুছো", (d2, w2) -> {
                    trash = new JSONArray(); ProfileDatabase.saveTrash(this, trash); refreshAll();
                    Toast.makeText(this, "🔥 ট্র্যাশ খালি করা হয়েছে ✓", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("বাতিল", null).show();
        });
    }

    private void showGlobalDedupHistoryDialog() {
        final JSONArray hist = HistoryManager.loadHistory(this);
        if (hist.length() == 0) { Toast.makeText(this, "হিস্ট্রি খালি!", Toast.LENGTH_SHORT).show(); return; }
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        for (int i = 0; i < hist.length(); i++) {
            final JSONObject h = hist.optJSONObject(i);
            cards.add(new NeonCardDialogHelper.CardOption("🌐 " + h.optString("title"), h.optString("url"), h.optInt("visits", 1) + "x", "#3B1D15", "#24110C", "#F4C95D", () -> copyClip("URL", h.optString("url"))));
        }
        NeonCardDialogHelper.showCardMenu(this, "🕒 History (" + hist.length() + ")", "ট্যাপ করলে কপি হবে", cards, "🗑️ ক্লিয়ার", () -> HistoryManager.clearHistory(this));
    }

    private void showBookmarkletVaultManager() {
        final JSONArray bms = ProfileDatabase.loadBookmarklets(this);
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        for (int i = 0; i < bms.length(); i++) {
            final int idx = i; final JSONObject item = bms.optJSONObject(i);
            cards.add(new NeonCardDialogHelper.CardOption("🔖 " + item.optString("name"), "এডিট, কপি বা ডিলিট", "MANAGE", "#142B59", "#0A1630", "#3B82F6", () -> {
                List<NeonCardDialogHelper.CardOption> sub = new ArrayList<>();
                sub.add(new NeonCardDialogHelper.CardOption("✏️ এডিট", "নাম বা কোড বদলাও", "EDIT", "#3B1D15", "#24110C", "#F4C95D", () -> {
                    LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(10), dp(14), dp(10));
                    final EditText eN = mkIn(this, "নাম", item.optString("name"));
                    final EditText eC = mkIn(this, "কোড", item.optString("code")); eC.setMinLines(4);
                    lay.addView(eN); lay.addView(eC);
                    new AlertDialog.Builder(this).setTitle("✏️ এডিট Bookmarklet").setView(lay).setPositiveButton("সেভ ✓", (d3, w3) -> {
                        try { item.put("name", eN.getText().toString().trim()); item.put("code", eC.getText().toString().trim()); bms.put(idx, item); ProfileDatabase.saveBookmarklets(this, bms); } catch (Exception ignored) {}
                    }).setNegativeButton("বাতিল", null).show();
                }));
                sub.add(new NeonCardDialogHelper.CardOption("📋 কপি", "কোড কপি", "COPY", "#422E0B", "#1F1607", "#F59E0B", () -> copyClip(item.optString("name"), item.optString("code"))));
                sub.add(new NeonCardDialogHelper.CardOption("🗑️ ডিলিট", "মুছে ফেলো", "DEL", "#450A0A", "#1F0505", "#EF4444", () -> { bms.remove(idx); ProfileDatabase.saveBookmarklets(this, bms); }));
                NeonCardDialogHelper.showCardMenu(this, "🔖 " + item.optString("name"), "অ্যাকশন বেছে নাও", sub, null, null);
            }));
        }
        NeonCardDialogHelper.showCardMenu(this, "🔖 Bookmarklet Vault (" + bms.length() + ")", "অ্যাড, এডিট ও ডিলিট", cards, "➕ নতুন যোগ", () -> {
            LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(10), dp(14), dp(10));
            final EditText eN = mkIn(this, "স্ক্রিপ্টের নাম", "");
            final EditText eC = mkIn(this, "JavaScript কোড", ""); eC.setMinLines(4);
            lay.addView(eN); lay.addView(eC);
            new AlertDialog.Builder(this).setTitle("➕ নতুন Bookmarklet").setView(lay).setPositiveButton("সেভ ✓", (d2, w2) -> {
                try { bms.put(new JSONObject().put("name", eN.getText().toString().trim()).put("code", eC.getText().toString().trim())); ProfileDatabase.saveBookmarklets(this, bms); } catch (Exception ignored) {}
            }).setNegativeButton("বাতিল", null).show();
        });
    }

    private void renderMotivationTab() {
        motivationContainer.removeAllViews();
        int pts = DailyPointsEngine.getTodayPoints(this), tgt = DailyPointsEngine.getDailyTarget(this);

        LinearLayout pCard = new LinearLayout(this); pCard.setOrientation(LinearLayout.VERTICAL);
        pCard.setBackgroundResource(R.drawable.bg_card_cyan); pCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        plp.setMargins(0, 0, 0, dp(10)); pCard.setLayoutParams(plp);

        TextView tRank = new TextView(this);
        tRank.setText("🏆 " + DailyPointsEngine.getRankBadge(this) + " • স্ট্রিক: " + DailyPointsEngine.getStreakDays(this) + " দিন • আজ: " + pts + "/" + tgt + " pts");
        tRank.setTextColor(Color.WHITE); tRank.setTextSize(12.5f); tRank.setTypeface(null, Typeface.BOLD);
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(tgt); pb.setProgress(Math.min(tgt, pts));
        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8));
        pblp.setMargins(0, dp(6), 0, dp(6)); pb.setLayoutParams(pblp);
        pCard.addView(tRank); pCard.addView(pb);
        motivationContainer.addView(pCard);

        LinearLayout qCard = new LinearLayout(this); qCard.setOrientation(LinearLayout.VERTICAL);
        qCard.setBackgroundResource(R.drawable.bg_card_gold); qCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        qlp.setMargins(0, 0, 0, dp(10)); qCard.setLayoutParams(qlp);

        TextView tQH = new TextView(this);
        tQH.setText("🔥 ৫০,০০০+ পাওয়ার মোটিভেশন ভল্ট (অটো পপআপ: প্রতি " + ConfigStore.getMotiPopupMinutes(this) + " মিনিট)");
        tQH.setTextColor(Color.parseColor("#FDE68A")); tQH.setTextSize(11.5f); tQH.setTypeface(null, Typeface.BOLD);
        final TextView tQuote = new TextView(this); tQuote.setText(MotivationEngine.getCurrentOrIdleQuote(this));
        tQuote.setTextColor(Color.WHITE); tQuote.setTextSize(14f); tQuote.setPadding(0, dp(8), 0, dp(10));

        LinearLayout bRow = new LinearLayout(this); bRow.setOrientation(LinearLayout.HORIZONTAL);
        Button bNext = new Button(this); bNext.setText("⚡ নতুন ডোজ (+১০)"); bNext.setTextColor(Color.parseColor("#1A0B05")); bNext.setAllCaps(false); bNext.setTypeface(null, Typeface.BOLD);
        bNext.setBackgroundResource(R.drawable.bg_btn_primary);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, dp(38), 1f); blp.setMargins(0, 0, dp(6), 0); bNext.setLayoutParams(blp);
        bNext.setOnClickListener(v -> { HapticEngine.play(this, v, HapticEngine.PATTERN_FUNNY); tQuote.setText(MotivationEngine.advanceQuoteOnRead(this, true)); refreshAll(); });

        Button bPopTest = new Button(this); bPopTest.setText("🔔 পপআপ টেস্ট"); bPopTest.setTextColor(Color.WHITE); bPopTest.setAllCaps(false); bPopTest.setTypeface(null, Typeface.BOLD);
        bPopTest.setBackgroundResource(R.drawable.bg_btn_purple);
        bPopTest.setLayoutParams(new LinearLayout.LayoutParams(0, dp(38), 1f));
        bPopTest.setOnClickListener(v -> MotivationEngine.showNonIntrusivePopupBanner(this, rootMainFrame, true));

        bRow.addView(bNext); bRow.addView(bPopTest);
        qCard.addView(tQH); qCard.addView(tQuote); qCard.addView(bRow);
        motivationContainer.addView(qCard);

        long earned = MotivationEngine.getBdtEarned(this), goal = MotivationEngine.getBdtGoal(this);
        LinearLayout bCard = new LinearLayout(this); bCard.setOrientation(LinearLayout.VERTICAL);
        bCard.setBackgroundResource(R.drawable.bg_card_emerald); bCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView tB = new TextView(this); tB.setText("💰 ইনকাম ট্র্যাকার: ৳" + earned + " / ৳" + goal);
        tB.setTextColor(Color.WHITE); tB.setTextSize(13f); tB.setTypeface(null, Typeface.BOLD);
        Button bAddBdt = new Button(this); bAddBdt.setText("➕ ইনকাম যোগ করো (+৫০ পয়েন্ট)"); bAddBdt.setTextColor(Color.parseColor("#1A0B05")); bAddBdt.setAllCaps(false); bAddBdt.setTypeface(null, Typeface.BOLD);
        bAddBdt.setBackgroundResource(R.drawable.bg_btn_gold);
        bAddBdt.setOnClickListener(v -> {
            final EditText et = mkIn(this, "কত টাকা ইনকাম হইছে? (BDT)", "1000"); et.setInputType(InputType.TYPE_CLASS_NUMBER);
            new AlertDialog.Builder(this).setTitle("💰 ইনকাম লগ করো").setView(et).setPositiveButton("যোগ করো ✓", (d, w) -> {
                MotivationEngine.addBdt(this, parseIntSafe(et.getText().toString(), 0));
                HapticEngine.play(this, HapticEngine.PATTERN_FUNNY);
                renderMotivationTab(); refreshAll();
            }).setNegativeButton("বাতিল", null).show();
        });
        bCard.addView(tB); bCard.addView(bAddBdt);
        motivationContainer.addView(bCard);

        // GAMIFIED INCOME EMPIRE & LEVEL-UP CALCULATOR
        LinearLayout gCard = new LinearLayout(this); gCard.setOrientation(LinearLayout.VERTICAL);
        gCard.setBackgroundResource(R.drawable.bg_card_purple); gCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        glp.setMargins(0, dp(10), 0, dp(10)); gCard.setLayoutParams(glp);

        int level = (int) Math.max(1, Math.min(99, 1 + (earned / 5000L)));
        long to100k = Math.max(0L, 100000L - earned);
        long toPc = Math.max(0L, 300000L - earned);
        TextView tGHead = new TextView(this);
        tGHead.setText("🎮 Income Empire Calculator • Lv." + level + " (" + DailyPointsEngine.getRankBadge(this) + ")");
        tGHead.setTextColor(Color.parseColor("#FDE68A")); tGHead.setTextSize(12.5f); tGHead.setTypeface(null, Typeface.BOLD);
        gCard.addView(tGHead);

        TextView tGProg = new TextView(this);
        tGProg.setText("🎯 ১ লাখ লক্ষ্য বাকি: ৳" + to100k + " • 💻 স্বপ্নের পিসি (৩ লাখ) বাকি: ৳" + toPc);
        tGProg.setTextColor(Color.WHITE); tGProg.setTextSize(10.8f); tGProg.setPadding(0, dp(3), 0, dp(7));
        gCard.addView(tGProg);

        // Quick 1-Tap Sale Combo Buttons (+500, +1000, +2500, +5000)
        LinearLayout qRow = new LinearLayout(this); qRow.setOrientation(LinearLayout.HORIZONTAL);
        int[] qAmts = {500, 1000, 2500, 5000};
        for (final int qa : qAmts) {
            Button bq = new Button(this);
            bq.setText("+৳" + qa); bq.setTextColor(Color.parseColor("#1A0B05")); bq.setAllCaps(false); bq.setTextSize(10f); bq.setTypeface(null, Typeface.BOLD);
            bq.setBackgroundResource(R.drawable.bg_btn_gold); bq.setPadding(dp(2), 0, dp(2), 0);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, dp(32), 1f); bl.setMargins(dp(2), 0, dp(2), dp(8)); bq.setLayoutParams(bl);
            bq.setOnClickListener(v -> {
                MotivationEngine.addBdt(this, qa);
                HapticEngine.play(this, v, HapticEngine.PATTERN_FUNNY);
                Toast.makeText(this, "💰 +৳" + qa + " যোগ হয়েছে! Keep Grinding! 🔥", Toast.LENGTH_SHORT).show();
                renderMotivationTab(); refreshAll();
            });
            qRow.addView(bq);
        }
        gCard.addView(qRow);

        final EditText etDailySales = mkIn(this, "প্রতিদিন কয়টা সেল/কনভার্শন? (যেমন: 8)", "8");
        etDailySales.setInputType(InputType.TYPE_CLASS_NUMBER);
        final EditText etPerSale = mkIn(this, "প্রতি সেলে লাভ (টাকায়, যেমন: 450)", "450");
        etPerSale.setInputType(InputType.TYPE_CLASS_NUMBER);
        final TextView tvCalcRes = new TextView(this);
        tvCalcRes.setTextColor(Color.parseColor("#00FF9D")); tvCalcRes.setTextSize(11.5f); tvCalcRes.setTypeface(null, Typeface.BOLD);
        tvCalcRes.setPadding(0, dp(4), 0, dp(4));

        Button bCalc = new Button(this);
        bCalc.setText("🧮 প্রোজেকশন ও টার্গেট হিসাব করো ⚡");
        bCalc.setTextColor(Color.parseColor("#04131C")); bCalc.setAllCaps(false); bCalc.setTypeface(null, Typeface.BOLD);
        bCalc.setBackgroundResource(R.drawable.bg_btn_cyan);
        bCalc.setOnClickListener(v -> {
            long ds = Math.max(1, parseIntSafe(etDailySales.getText().toString(), 8));
            long ps = Math.max(1, parseIntSafe(etPerSale.getText().toString(), 450));
            long daily = ds * ps;
            long weekly = daily * 7L;
            long monthly = daily * 30L;
            long days100k = (to100k <= 0) ? 0 : ((to100k + daily - 1) / daily);
            long daysPc = (toPc <= 0) ? 0 : ((toPc + daily - 1) / daily);
            tvCalcRes.setText(
                "📊 প্রতিদিন: ৳" + daily + " • সপ্তাহে: ৳" + weekly + " • মাসে: ৳" + monthly +
                "\n🚀 এই স্পিডে ১ লাখ হতে লাগবে: " + days100k + " দিন • পিসি (৩ লাখ): " + daysPc + " দিন!"
            );
            HapticEngine.play(this, v, HapticEngine.PATTERN_TAP);
        });
        gCard.addView(etDailySales); gCard.addView(etPerSale); gCard.addView(bCalc); gCard.addView(tvCalcRes);
        motivationContainer.addView(gCard);
    }

    private void renderControlHubTab() {
        controlHubContainer.removeAllViews();
        ThemeMorphEngine.ThemeSpec curTheme = ThemeMorphEngine.getActiveTheme(this);
        String curFont = ThemeMorphEngine.FONT_NAMES[ConfigStore.getFontIndex(this) % ThemeMorphEngine.FONT_NAMES.length];

        TextView title = new TextView(this);
        title.setText("🎛️ Anti V1 • Equalizer, 32 Deep Choco UI & Backup Hub");
        title.setTextColor(curTheme.accent1); title.setTextSize(14f); title.setTypeface(null, Typeface.BOLD); title.setPadding(0, 0, 0, dp(10));
        controlHubContainer.addView(title);

        addSettingCard("⚡ 5s Turbo Check All Accounts (Parallel)",
            "বর্তমান ফোল্ডারের সব আইডি একসাথে ২৪ থ্রেডে লাইভ/সাসপেন্ড ও @User চেক করো!",
            R.drawable.bg_card_emerald, "Check All",
            v -> { List<String> ids = new ArrayList<>(); for (JSONObject o : getFilteredProfiles()) ids.add(o.optString("id")); runSafeLiveChecker(ids); });

        addSettingCard("🤖 Edit Auto Account Creator Script",
            "অটো জন্মতারিখ, নাম, ইউজারনেম, অ্যাভাটার ও ২০ ফলো স্ক্রিপ্ট সরাসরি এডিট করো!",
            R.drawable.bg_card_cyan, "Edit JS",
            v -> showAutoCreatorScriptEditor());

        addSettingCard("🏥 ICU Room — Deep Self-Fix & Checker Lab",
            "সব রাস্তা বন্ধ হলে এখানে ঢুকে লাইভ HTTP ট্রেস, র কনফিগ, স্লট লক ও ১২oHz টার্বো ঠিক করো!",
            R.drawable.bg_card_banned, "Open ICU",
            v -> IcuRoomDialog.show(this, () -> { applyThemeAndFont(); reloadData(); refreshAll(); renderControlHubTab(); }));

        addSettingCard("🎛️ Full Equalizer & Optional Studio (+ 1-Click Reset)",
            "জুম (90%), ফন্ট স্কেল, কর্নার, বর্ডার, লাইটিং, অটো-মরফ (10m), মোটিভেশন (5m), অডিও ও হ্যাপটিক স্লাইডার!",
            R.drawable.bg_card_highlight, "Equalizer",
            v -> EqualizerStudioDialog.show(this, () -> { applyThemeAndFont(); refreshAll(); renderControlHubTab(); }));

        addSettingCard("🎨 20 Reference Designer & Melted Chocolate Themes",
            "সক্রিয়: " + curTheme.name + " • " + ThemeMorphEngine.getRemainingMorphMinutesText(this),
            R.drawable.bg_card_pink, "20 UI",
            v -> showChocolateModePickerDialog());

        addSettingCard("📜 Global Auto-Scripts (" + GlobalScriptEngine.loadScripts(this).length() + " Scripts)",
            "সব প্রোফাইলে অটো JS রান — ইচ্ছামতো স্ক্রিপ্ট অ্যাড, এডিট, ডিলিট ও ON/OFF করো!",
            R.drawable.bg_card_blue, "Scripts",
            v -> showGlobalScriptsManager());

        addSettingCard("🧬 300M+ Fingerprints & 256M+ Personas Studio",
            "৩০ কোটি+ রিয়েল হার্ডওয়্যার সিড ও ২৫.৬ কোটি+ পারসোনা জেনারেটর",
            R.drawable.bg_card_gold, "Open Studio",
            v -> show300MFingerprintPersonaStudio());

        addSettingCard("📦 Full Offline ZIP Backup & Restore",
            "এক ক্লিকে সব প্রোফাইল, কুকি ভল্ট, স্ক্রিপ্ট ও সেটিংস Download/Anti_V2_Backups-এ ZIP সেভ/রিস্টোর!",
            R.drawable.bg_card_emerald, "ZIP Backup",
            v -> showZipBackupDialog());

        addSettingCard("☁️ Firebase Cloud Backup & Restore",
            FirebaseBackupManager.getDbUrl(this).isEmpty() ? "ক্লাউড সিঙ্ক সেটআপ করো" : "কানেক্টেড ✓",
            R.drawable.bg_card_cyan, "Firebase",
            v -> showFirebaseBackupDialog());

        addSettingCard("🔤 ১২টি বান্ডেলড ডিজাইনার ফন্ট বাছাই",
            "সক্রিয় ফন্ট: " + curFont,
            R.drawable.bg_card_purple, "12 Fonts",
            v -> new AlertDialog.Builder(this).setTitle("🔤 ফন্ট সিলেক্ট করো").setItems(ThemeMorphEngine.FONT_NAMES, (d2, idx) -> {
                ConfigStore.setFontIndex(this, idx); applyThemeAndFont(); refreshAll(); renderControlHubTab();
            }).show());

        addSettingCard("🔖 Bookmarklet Vault (Add / Edit / Delete)",
            "কাস্টম বুকমার্কলেট ম্যানেজ করো",
            R.drawable.bg_card_blue, "Vault",
            v -> showBookmarkletVaultManager());

        addSettingCard("📥 Bulk Import & 📤 Multi-Format Export",
            "আনলিমিটেড আইডি ইমপোর্ট অথবা সব প্রোফাইল এক্সপোর্ট করো",
            R.drawable.bg_card_gold, "Import",
            v -> showBulkImportDialog());

        addSettingCard("🕒 Deduplicated History (" + HistoryManager.loadHistory(this).length() + " Unique)",
            "ভিজিট কাউন্টসহ অর্গানাইজড ব্রাউজিং হিস্ট্রি",
            R.drawable.bg_card_cyan, "History",
            v -> showGlobalDedupHistoryDialog());

        addSettingCard("✈️ SIM Airplane Mode IP রোটেশন",
            "এক ক্লিকে ফ্রেশ মোবাইল IP নাও",
            R.drawable.bg_card_emerald, "Airplane",
            v -> { try { startActivity(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)); } catch (Exception ignored) {} });
    }

    private void showAutoCreatorScriptEditor() {
        String cur = ConfigStore.getCustomAutoCreatorScript(this);
        if (cur == null || cur.trim().isEmpty()) {
            try {
                java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(getAssets().open("x_autofill_v2.js"), "UTF-8"));
                StringBuilder sb = new StringBuilder(); String ln;
                while ((ln = br.readLine()) != null) sb.append(ln).append("\n");
                br.close(); cur = sb.toString();
            } catch (Exception ignored) {}
        }
        LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(12), dp(10), dp(12), dp(10));
        final EditText et = mkIn(this, "Auto Account Creator JavaScript...", cur);
        et.setMinLines(10); et.setMaxLines(16); et.setTextSize(10.5f); et.setTypeface(Typeface.MONOSPACE);
        lay.addView(et);
        new AlertDialog.Builder(this)
            .setTitle("🤖 Auto Account Creator Script Editor")
            .setView(lay)
            .setPositiveButton("💾 Save Script ✓", (d, w) -> {
                ConfigStore.setCustomAutoCreatorScript(this, et.getText().toString());
                HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
                Toast.makeText(this, "✅ Auto Creator Script সেভ হয়েছে!", Toast.LENGTH_SHORT).show();
            })
            .setNeutralButton("↺ Reset Default", (d, w) -> {
                ConfigStore.setCustomAutoCreatorScript(this, "");
                Toast.makeText(this, "↺ ডিফল্ট Auto Creator Script রিস্টোর হয়েছে!", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("বাতিল", null).show();
    }

    private void showZipBackupDialog() {
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        cards.add(new NeonCardDialogHelper.CardOption(
            "📤 Export Full App ZIP Backup",
            "সব প্রোফাইল, কুকি ভল্ট, গ্লোবাল স্ক্রিপ্ট ও ইকুয়ালাইজার সেটিংস ZIP ফাইল হিসেবে সেভ করো",
            "EXPORT ZIP", "#0C3D31", "#071E19", "#10B981",
            () -> {
                try {
                    File z = BackupZipManager.exportFullZipBackup(this);
                    HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
                    Toast.makeText(this, "✅ সেভ হয়েছে: Download/Anti_V2_Backups/" + z.getName(), Toast.LENGTH_LONG).show();
                } catch (Exception e) { Toast.makeText(this, "❌ Error: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
            }
        ));
        cards.add(new NeonCardDialogHelper.CardOption(
            "📥 Restore from ZIP Backup File",
            "আগে সেভ করা Anti_V2_Full_Backup_*.zip সিলেক্ট করে সব ফেরত আনো",
            "RESTORE", "#3B1D15", "#24110C", "#F4C95D",
            () -> {
                Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                in.addCategory(Intent.CATEGORY_OPENABLE);
                in.setType("application/zip");
                startActivityForResult(Intent.createChooser(in, "Backup ZIP ফাইল সিলেক্ট করো"), REQ_RESTORE_ZIP);
            }
        ));
        NeonCardDialogHelper.showCardMenu(this, "📦 Offline Full ZIP Backup", "Download/Anti_V2_Backups ফোল্ডারে সেভ হয়", cards, null, null);
    }

    private void showFirebaseBackupDialog() {
        LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(12), dp(14), dp(12));
        final EditText eUrl = mkIn(this, "Firebase Realtime DB URL (https://xxx.firebaseio.com)", FirebaseBackupManager.getDbUrl(this));
        final EditText eSec = mkIn(this, "Database Secret / Auth Token (ঐচ্ছিক)", FirebaseBackupManager.getAuthSecret(this));
        lay.addView(eUrl); lay.addView(eSec);

        new AlertDialog.Builder(this).setTitle("☁️ Firebase Cloud Backup & Restore").setView(lay)
            .setPositiveButton("⬆️ Backup Now", (d, w) -> {
                FirebaseBackupManager.setDbUrl(this, eUrl.getText().toString());
                FirebaseBackupManager.setAuthSecret(this, eSec.getText().toString());
                Toast.makeText(this, "☁️ ব্যাকআপ আপলোড হচ্ছে...", Toast.LENGTH_SHORT).show();
                new Thread(() -> {
                    final String res = FirebaseBackupManager.backupNow(getApplicationContext());
                    handler.post(() -> { Toast.makeText(MainActivity.this, res, Toast.LENGTH_LONG).show(); renderControlHubTab(); });
                }).start();
            })
            .setNeutralButton("⬇️ Restore Now", (d, w) -> {
                FirebaseBackupManager.setDbUrl(this, eUrl.getText().toString());
                FirebaseBackupManager.setAuthSecret(this, eSec.getText().toString());
                Toast.makeText(this, "☁️ রিস্টোর হচ্ছে...", Toast.LENGTH_SHORT).show();
                new Thread(() -> {
                    final String res = FirebaseBackupManager.restoreNow(getApplicationContext());
                    handler.post(() -> { reloadData(); refreshAll(); renderControlHubTab(); Toast.makeText(MainActivity.this, res, Toast.LENGTH_LONG).show(); });
                }).start();
            })
            .setNegativeButton("বন্ধ", null).show();
    }

    private void addSettingCard(String title, String sub, int bgRes, String btnTxt, View.OnClickListener click) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.HORIZONTAL); c.setGravity(android.view.Gravity.CENTER_VERTICAL);
        c.setBackgroundResource(bgRes); c.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8)); c.setLayoutParams(lp);

        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView t1 = new TextView(this); t1.setText(title); t1.setTextColor(Color.WHITE); t1.setTextSize(12.0f); t1.setTypeface(null, Typeface.BOLD);
        TextView t2 = new TextView(this); t2.setText(sub); t2.setTextColor(Color.parseColor("#E2E8F0")); t2.setTextSize(10.0f); t2.setPadding(0, dp(2), 0, 0);
        col.addView(t1); col.addView(t2);

        Button b = new Button(this); b.setText(btnTxt); b.setTextColor(Color.parseColor("#1A0B05")); b.setAllCaps(false); b.setTextSize(10.5f); b.setTypeface(null, Typeface.BOLD);
        b.setBackgroundResource(R.drawable.bg_btn_gold);
        b.setOnClickListener(v -> { bounce(v); click.onClick(v); });

        c.addView(col); c.addView(b);
        controlHubContainer.addView(c);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(morphWatcher);
        handler.removeCallbacks(motiPopupWatcher);
        handler.removeCallbacks(liveRuntimeTicker);
        handler.removeCallbacks(bgUsernameMonitor);
        if (djAnimator != null) djAnimator.cancel();
        super.onDestroy();
    }
}
