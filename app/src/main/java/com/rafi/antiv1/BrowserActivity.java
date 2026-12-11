package com.rafi.antiv1;

import android.animation.ValueAnimator;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import java.io.ByteArrayInputStream;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebViewDatabase;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewFeature;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BrowserActivity extends AppCompatActivity {
    private TextView catReactionBubble;
    private long lastLiveToastMs = 0L;
    private long lastCatReactMs = 0L;
    private boolean deadAlertShown = false;

    public static final String ACTION_STOP_SLOT = "com.rafi.antiv1.ACTION_STOP_SLOT";

    private FrameLayout rootFrame, primarySlot, secondarySlot;
    private LinearLayout browserTopBar, brTabStrip, dualDividerBar;
    private TextView tvDualSecondName;
    private EditText etUrl;
    private ProgressBar progressBar;
    private View dimmerOverlay, djCornerFrameBrowser;
    private RealisticCatOrbView floatingOrb;
    private Button btnBrEngine;
    private int pendingCloseTabIdx = -1;
    private long pendingCloseTabTs = 0L;
    private ValueAnimator djAnimator;

    private final List<WebView> tabs = new ArrayList<>();
    private final List<String> tabTitles = new ArrayList<>();
    private final List<String> tabUrls = new ArrayList<>();
    private int activeTabIdx = 0;

    // Ad-Redirect Loop Shield Tracker
    private long redirectWindowStart = 0L;
    private int redirectHopCount = 0;
    private String lastRedirectHost = "";
    private boolean redirectDialogShowing = false;

    private WebView secondaryWeb;
    private JSONObject profile;
    private String activeLoadedPid = "";
    private volatile boolean sessionRestored = false;
    private boolean dualViewActive = false;

    private ValueCallback<Uri[]> pendingUpload;
    private PermissionRequest pendingWebPerm;
    private String pendingDlUrl;
    private static final int REQ_UPLOAD = 901, REQ_DL_PERM = 902, REQ_MEDIA_PERM = 903;
    private long lastBackMs = 0L;
    private final Map<String, String> jsCache = new HashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable browserMotiWatcher = new Runnable() {
        @Override public void run() {
            if (ConfigStore.isMotiPopupEnabled(BrowserActivity.this)) {
                MotivationEngine.showNonIntrusivePopupBanner(BrowserActivity.this, rootFrame);
            }
            long delayMs = ConfigStore.getMotiPopupMinutes(BrowserActivity.this) * 60L * 1000L;
            handler.postDelayed(this, Math.max(60000L, delayMs));
        }
    };

    private final BroadcastReceiver stopReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String tPid = intent.getStringExtra("pid");
            int tSlot = intent.getIntExtra("slot", -1);
            if ((tPid != null && tPid.equals(activeLoadedPid)) || (tSlot > 0 && tSlot == getSlotNumber()) || intent.getBooleanExtra("stop_all", false)) {
                saveSessionSnapshot();
                if (Build.VERSION.SDK_INT >= 21) finishAndRemoveTask();
                else finish();
            }
        }
    };

    protected int getSlotNumber() { return 0; }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void bounce(View v) {
        HapticEngine.play(this, v, HapticEngine.PATTERN_TAP);
        if (!ConfigStore.isBounceAnim(this) || v == null) return;
        v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(45).withLayer().withEndAction(() ->
            v.animate().scaleX(1f).scaleY(1f).setDuration(65).withLayer().start()
        ).start();
    }

    private void copyClip(String lbl, String val) {
        if (val == null || val.trim().isEmpty()) { Toast.makeText(this, lbl + " খালি!", Toast.LENGTH_SHORT).show(); return; }
        ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(lbl, val));
        HapticEngine.play(this, HapticEngine.PATTERN_TAP);
        Toast.makeText(this, "📋 " + lbl + " কপি হয়েছে ✓", Toast.LENGTH_SHORT).show();
    }

    private String loadAsset(String name) {
        if (jsCache.containsKey(name)) return jsCache.get(name);
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(getAssets().open(name), "UTF-8"));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = br.readLine()) != null) sb.append(l).append("\n");
            br.close();
            String res = sb.toString();
            jsCache.put(name, res);
            return res;
        } catch (Exception e) { return ""; }
    }

    private WebView curWeb() {
        return (tabs.isEmpty() || activeTabIdx < 0 || activeTabIdx >= tabs.size()) ? null : tabs.get(activeTabIdx);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(null);
        for (WebView w : tabs) { try { w.onResume(); w.resumeTimers(); } catch (Throwable ignored) {} }
        RefreshRateHelper.forceMaxRefreshRate(this);
        setContentView(R.layout.activity_browser);

        IntentFilter flt = new IntentFilter(ACTION_STOP_SLOT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(stopReceiver, flt, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(stopReceiver, flt);

        rootFrame = findViewById(R.id.browserRootFrame);
        browserTopBar = findViewById(R.id.browserTopBar);
        primarySlot = findViewById(R.id.primaryWebSlot);
        secondarySlot = findViewById(R.id.secondaryWebSlot);
        brTabStrip = findViewById(R.id.brTabStrip);
        dualDividerBar = findViewById(R.id.dualDividerBar);
        tvDualSecondName = findViewById(R.id.tvDualSecondName);
        etUrl = findViewById(R.id.etBrUrl);
        progressBar = findViewById(R.id.brProgress);
        dimmerOverlay = findViewById(R.id.dimmerOverlay);
        djCornerFrameBrowser = findViewById(R.id.djCornerFrameBrowser);
        floatingOrb = findViewById(R.id.floatingOrb);

        findViewById(R.id.btnBrBack).setOnClickListener(v -> { bounce(v); onBackPressed(); });
        // Dedicated Reload / Refresh Button right in Browser Top Bar!
        findViewById(R.id.btnBrReload).setOnClickListener(v -> {
            bounce(v);
            WebView w = curWeb();
            if (w != null) {
                w.reload();
                Toast.makeText(this, "↻ রিলোড হচ্ছে...", Toast.LENGTH_SHORT).show();
            }
        });
        btnBrEngine = findViewById(R.id.btnBrEngine);
        updateSearchEngineBadge();
        btnBrEngine.setOnClickListener(v -> {
            bounce(v);
            int nxt = (ConfigStore.getSearchEngineIndex(this) + 1) % 5;
            ConfigStore.setSearchEngineIndex(this, nxt);
            updateSearchEngineBadge();
            String[] names = {"Google", "DuckDuckGo", "Brave Search", "Bing", "Yandex"};
            Toast.makeText(this, "🔎 Search Engine: " + names[nxt], Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnBrTools).setOnClickListener(v -> { bounce(v); showBrowserToolsDrawer(); });
        findViewById(R.id.btnBrSites).setOnClickListener(v -> { bounce(v); showTop10ColorfulSitesModal(false); });
        findViewById(R.id.btnBrHome).setOnClickListener(v -> { bounce(v); minimizeToController(); });
        findViewById(R.id.btnBrStopSlot).setOnClickListener(v -> {
            HapticEngine.play(this, v, HapticEngine.PATTERN_DELETE_WIPE);
            stopAndReturnToController();
        });

        findViewById(R.id.btnDualBack2).setOnClickListener(v -> { bounce(v); if (secondaryWeb != null && secondaryWeb.canGoBack()) secondaryWeb.goBack(); });
        findViewById(R.id.btnDualSites2).setOnClickListener(v -> { bounce(v); showTop10ColorfulSitesModal(true); });
        findViewById(R.id.btnDualReload2).setOnClickListener(v -> { bounce(v); if (secondaryWeb != null) secondaryWeb.reload(); });
        findViewById(R.id.btnDualClose).setOnClickListener(v -> { bounce(v); setDualViewVisible(false); });

        etUrl.setOnEditorActionListener((v, actId, ev) -> {
            if (actId == EditorInfo.IME_ACTION_GO || actId == EditorInfo.IME_ACTION_DONE) {
                navigateSmart(curWeb(), etUrl.getText().toString().trim());
                etUrl.clearFocus();
                return true;
            }
            return false;
        });

        setupClampedGlobalOrb();
        applyBrowserChromeTheme();
        loadFromIntent(getIntent());
    }

    private void applyBrowserChromeTheme() {
        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(this);
        Typeface tf = ThemeMorphEngine.getFontTypeface(ConfigStore.getFontIndex(this));
        browserTopBar.setBackgroundColor(th.bgBar);
        ThemeMorphEngine.applyFontRecursive(browserTopBar, tf);
        if (djAnimator != null) { djAnimator.cancel(); djAnimator = null; }
        djAnimator = ThemeMorphEngine.attachGpuBorderRimLighting(this, djCornerFrameBrowser, th);
    }

    @Override
    protected void onResume() {
        super.onResume();
        RefreshRateHelper.forceMaxRefreshRate(this);
        applyBrowserChromeTheme();
        syncGlobalOrbState();
        handler.removeCallbacks(browserMotiWatcher);
        long delayMs = ConfigStore.getMotiPopupMinutes(this) * 60L * 1000L;
        handler.postDelayed(browserMotiWatcher, Math.max(60000L, delayMs));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        try {
            String raw = intent.getStringExtra("profile_json");
            if (raw != null && !raw.isEmpty()) {
                String inId = new JSONObject(raw).optString("id", "");
                if (!inId.isEmpty() && inId.equals(activeLoadedPid) && !tabs.isEmpty()) {
                    Toast.makeText(this, "⚡ রিজিউম হয়েছে (নো রিফ্রেশ!) ✓", Toast.LENGTH_SHORT).show();
                    return;
                }
            }
        } catch (Exception ignored) {}
        saveSessionSnapshot();
        loadFromIntent(intent);
    }

    private void syncGlobalOrbState() {
        dimmerOverlay.setAlpha(ConfigStore.getDimmerAlpha(this));
        floatingOrb.setAlpha(ConfigStore.getOrbOpacity(this));
        rootFrame.post(() -> {
            int pw = rootFrame.getWidth(), ph = rootFrame.getHeight();
            int ow = floatingOrb.getWidth(), oh = floatingOrb.getHeight();
            if (pw > 0 && ph > 0 && ow > 0 && oh > 0) {
                int m = dp(10);
                float maxX = Math.max(m, pw - ow - m);
                float maxY = Math.max(dp(74), ph - oh - m);
                float tx = ConfigStore.getOrbXRatio(this) * maxX;
                float ty = ConfigStore.getOrbYRatio(this) * maxY;
                floatingOrb.setX(Math.max(m, Math.min(maxX, tx)));
                floatingOrb.setY(Math.max(dp(74), Math.min(maxY, ty)));
            }
        });
    }

    private void setupClampedGlobalOrb() {
        floatingOrb.setOnTouchListener(new View.OnTouchListener() {
            float dX, dY, downRawX, downRawY;
            boolean moved;
            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                int pw = rootFrame.getWidth(), ph = rootFrame.getHeight(), m = dp(10);
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        dX = v.getX() - ev.getRawX(); dY = v.getY() - ev.getRawY();
                        downRawX = ev.getRawX(); downRawY = ev.getRawY(); moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.hypot(ev.getRawX() - downRawX, ev.getRawY() - downRawY) > dp(6)) moved = true;
                        float maxX = Math.max(m, pw - v.getWidth() - m);
                        float maxY = Math.max(dp(74), ph - v.getHeight() - m);
                        v.setX(Math.max(m, Math.min(maxX, ev.getRawX() + dX)));
                        v.setY(Math.max(dp(74), Math.min(maxY, ev.getRawY() + dY)));
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            String catLine = floatingOrb.triggerSpeakAndNextMood();
                            HapticEngine.play(BrowserActivity.this, v, HapticEngine.PATTERN_TAP);
                            CatSoundEngine.playSoftMeow(BrowserActivity.this);
                            Toast.makeText(BrowserActivity.this, catLine, Toast.LENGTH_SHORT).show();
                            v.animate().scaleX(1.16f).scaleY(1.16f).rotation(6f).setDuration(100)
                             .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(120).start()).start();
                            showMillionDollarOrbPanel();
                        } else {
                            float maxX2 = Math.max(m, pw - v.getWidth() - m);
                            float maxY2 = Math.max(dp(74), ph - v.getHeight() - m);
                            float snapX = (v.getX() + v.getWidth() / 2f < pw / 2f) ? m : maxX2;
                            v.animate().x(snapX).setDuration(120).withLayer().start();
                            ConfigStore.saveOrbPosRatio(BrowserActivity.this, snapX / Math.max(1f, maxX2), v.getY() / Math.max(1f, maxY2));
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void loadFromIntent(Intent intent) {
        sessionRestored = false;
        try {
            String raw = intent.getStringExtra("profile_json");
            profile = (raw != null && !raw.isEmpty()) ? new JSONObject(raw) : ProfileDatabase.createNewProfile(this, 1, "X Main");
        } catch (Exception e) { profile = ProfileDatabase.createNewProfile(this, 1, "X Main"); }

        final String pid = profile.optString("id", "def");
        activeLoadedPid = pid;
        int _ser = profile.optInt("serial", getSlotNumber());
        String _uTag = profile.optString("x_user", "").trim();
        String _nmClean = profile.optString("name", "ID").replace("#", "").trim();
        setTaskDescription(new ActivityManager.TaskDescription(_ser + " " + (_uTag.isEmpty() ? _nmClean : ("@" + _uTag))));

        for (WebView w : tabs) { try { w.stopLoading(); w.destroy(); } catch (Exception ignored) {} }
        tabs.clear(); tabTitles.clear(); tabUrls.clear();
        primarySlot.removeAllViews();

        final String fallbackHdr = profile.optString("cookies_header", "");
        final String startUrl = profile.optString("start_url", ConfigStore.getDefaultStartUrl(this));

        CookieVault.restoreAsync(this, pid, fallbackHdr, false, () -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed() || !pid.equals(activeLoadedPid)) return;
            sessionRestored = true;
            JSONArray savedTabs = profile.optJSONArray("saved_tabs");
            if (savedTabs != null && savedTabs.length() > 0) {
                for (int i = 0; i < Math.min(savedTabs.length(), 6); i++) {
                    JSONObject t = savedTabs.optJSONObject(i);
                    if (t != null && t.optString("url").startsWith("http")) {
                        createNewTab(t.optString("title", "X Tab"), t.optString("url"), true);
                    }
                }
            }
            if (tabs.isEmpty()) {
                createNewTab("X Home", startUrl.isEmpty() ? "https://x.com/home" : startUrl, true);
            }
            if (ConfigStore.isMultiViewEnabled(this)) setDualViewVisible(true);
            syncGlobalOrbState();
        }));
    }

    private boolean isTrustedCoreHost(String url) {
        if (url == null) return true;
        String l = url.toLowerCase();
        return l.contains("x.com") || l.contains("twitter.com") || l.contains("twimg.com")
            || l.contains("google.com") || l.contains("github.com") || l.contains("pixelscan.net")
            || l.contains("browserscan.net") || l.contains("cloudflare.com") || l.contains("arkoselabs.com")
            || l.contains("funcaptcha.com");
    }

    private boolean isLikelyAdRedirectUrl(String url) {
        if (url == null) return false;
        String l = url.toLowerCase();
        if (isTrustedCoreHost(l)) return false;
        return l.contains("popads") || l.contains("popcash") || l.contains("adsterra") || l.contains("monetag")
            || l.contains("doubleclick") || l.contains("propeller") || l.contains("clickadu")
            || l.contains("hilltopads") || l.contains("exoclick") || l.contains("trafficjunky")
            || l.contains("redirect") || l.contains("trk.") || l.contains("/click?");
    }

    private void promptCloseAdRedirectTab(final WebView wv, final String suspectUrl) {
        if (redirectDialogShowing || isFinishing()) return;
        redirectDialogShowing = true;
        try { if (wv != null) wv.stopLoading(); } catch (Exception ignored) {}
        HapticEngine.play(this, HapticEngine.PATTERN_SUSPENDED);

        new AlertDialog.Builder(this)
            .setTitle("🚨 অ্যাড রিডাইরেক্ট লুপ ধরা পড়েছে!")
            .setMessage("একটানা অ্যাড/রিডাইরেক্ট চলছে (" + (suspectUrl != null && suspectUrl.length() > 55 ? suspectUrl.substring(0, 55) + "..." : suspectUrl) + ")।\n\nভুলে কি অ্যাডে ক্লিক করেছো? এই ট্যাবটি কি এখনই ক্লোজ করে দিব?")
            .setCancelable(false)
            .setPositiveButton("🗑️ হ্যাঁ, ট্যাব ক্লোজ করো", (d, w) -> {
                redirectDialogShowing = false;
                redirectHopCount = 0;
                int idx = tabs.indexOf(wv);
                if (tabs.size() > 1 && idx >= 0) {
                    closeTab(idx);
                } else if (wv != null) {
                    wv.loadUrl("https://x.com/home");
                }
                Toast.makeText(this, "🛡️ অ্যাড ট্যাব ক্লোজ করে X Home-এ ফেরত আনা হয়েছে ✓", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("থাক, চালিয়ে যাও", (d, w) -> {
                redirectDialogShowing = false;
                redirectHopCount = 0;
            })
            .show();
    }

    private WebView buildHardenedWebView(final JSONObject prof, final boolean isPrimary) {
        final WebView wv = new WebView(this);
        wv.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        wv.setLayerType(View.LAYER_TYPE_NONE, null);
        wv.setInitialScale(0);

        WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setAllowContentAccess(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setSupportMultipleWindows(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(false); // Blocks popunder ad spam!
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setTextZoom(Math.max(80, Math.min(115, prof.optInt("zoom_pct", ConfigStore.getDefaultZoom(this)))));
        boolean mediaOn = ConfigStore.isMediaLoadEnabled(this);
        ws.setLoadsImagesAutomatically(mediaOn);
        ws.setBlockNetworkImage(!mediaOn);

        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                WebSettingsCompat.setRequestedWithHeaderOriginAllowList(ws, Collections.emptySet());
            }
        } catch (Throwable ignored) {}

        String realSystemUa = ws.getUserAgentString();
        String realChromeVer = StealthJsBuilder.extractChromeVersion(realSystemUa);
        String ua = prof.optString("ua", "").trim();
        if (!FingerprintMatrixEngine.isAuthenticUA(ua)) ua = FingerprintMatrixEngine.generateValidatedMobileUA();
        // Match real Chromium engine version to eliminate PixelScan version mismatch while masking real device model & ; wv)!
        ua = ua.replaceAll("Chrome/[0-9]+\\.[0-9]+\\.[0-9]+\\.[0-9]+", "Chrome/" + realChromeVer);
        ws.setUserAgentString(ua);
        final String finalEffectiveUa = ua;

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true);
        wv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        wv.setOnTouchListener((vw, ev) -> {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                ThemeMorphEngine.IS_USER_SCROLLING = true;
                reactAiCatSilent(false);
            } else if (act == MotionEvent.ACTION_MOVE) {
                ThemeMorphEngine.IS_USER_SCROLLING = true;
                reactAiCatSilent(true);
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                handler.postDelayed(() -> ThemeMorphEngine.IS_USER_SCROLLING = false, 260L);
            }
            return false;
        });
        wv.addJavascriptInterface(new B40Bridge(), "B40Bridge");
        wv.setDownloadListener((u, ua2, cd, mime, len) -> runOnUiThread(() -> triggerDownload(u, mime)));

        wv.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                try {
                    if (ConfigStore.isBlockAllMedia(getApplicationContext()) && req != null && req.getUrl() != null) {
                        String u = req.getUrl().toString().toLowerCase();
                        String curUrl = "";
                        try { curUrl = tabUrls.get(activeTabIdx).toLowerCase(); } catch (Exception ignored) {}
                        String myUser = profile != null ? profile.optString("x_user", "").trim().toLowerCase() : "";
                        boolean onOwnProfile = (!myUser.isEmpty() && curUrl.contains("/" + myUser)) || curUrl.contains("setup_profile") || curUrl.contains("/settings/profile");

                        boolean isVideoOrGif = u.contains("video.twimg.com") || u.contains("tweet_video") || u.contains("ext_tw_video") || u.contains("amplify_video")
                            || u.contains(".mp4") || u.contains(".m3u8") || u.contains(".m4s") || u.contains(".webm") || u.contains(".gif");
                        boolean isImgOrCard = u.contains("pbs.twimg.com/media") || u.contains("pbs.twimg.com/card_img") || u.contains("pbs.twimg.com/profile_banners")
                            || (!onOwnProfile && u.contains("pbs.twimg.com/profile_images"))
                            || (!onOwnProfile && (u.endsWith(".jpg") || u.endsWith(".jpeg") || u.endsWith(".png") || u.endsWith(".webp") || u.contains("format=jpg") || u.contains("format=png") || u.contains("format=webp")));

                        if (isVideoOrGif || isImgOrCard) {
                            return new WebResourceResponse("text/plain", "utf-8", 204, "No Content", null, new ByteArrayInputStream(new byte[0]));
                        }
                    }
                } catch (Throwable ignored) {}
                return super.shouldInterceptRequest(view, req);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (u.startsWith("intent://") || u.startsWith("twitter://") || u.startsWith("fb://") || u.contains("play.google.com/store")) return true;

                // AD-REDIRECT LOOP SHIELD: Keep inside 1 tab, block rapid redirect bursts & ask user to close!
                if (ConfigStore.isAdRedirectShield(BrowserActivity.this) && r.isForMainFrame() && !isTrustedCoreHost(u)) {
                    long now = System.currentTimeMillis();
                    String host = "";
                    try { host = Uri.parse(u).getHost(); } catch (Exception ignored) {}
                    if (host == null) host = "";

                    if (now - redirectWindowStart > 7000L) {
                        redirectWindowStart = now;
                        redirectHopCount = 1;
                    } else if (!host.equalsIgnoreCase(lastRedirectHost)) {
                        redirectHopCount++;
                    }
                    lastRedirectHost = host;

                    if (redirectHopCount >= 3 || isLikelyAdRedirectUrl(u)) {
                        runOnUiThread(() -> promptCloseAdRedirectTab(v, u));
                        return true; // Block endless redirects!
                    }
                }
                // Keep external clicks in SAME tab (no endless tab spawning!)
                return false;
            }
            @Override public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                super.doUpdateVisitedHistory(view, url, isReload);
                if (isPrimary) {
                    int idx = tabs.indexOf(view);
                    if (idx >= 0 && url != null && url.startsWith("http")) {
                        tabUrls.set(idx, url);
                        if (idx == activeTabIdx && !etUrl.hasFocus()) etUrl.setText(url);
                        if (url.contains("x.com") || url.contains("twitter.com")) {
                            String af = loadAsset("x_autofill_v2.js");
                            if (!af.isEmpty()) view.evaluateJavascript(af + ";if(window.__av2AfTick)window.__av2AfTick();", null);
                        }
                    }
                }
            }
            private boolean isSafeNoHookRoute(String u) {
                if (u == null) return false;
                String lo = u.toLowerCase();
                return lo.contains("setup_profile") || lo.contains("/settings/profile")
                    || lo.contains("/i/flow/") || lo.contains("challenges.cloudflare.com")
                    || lo.contains("arkoselabs.com") || lo.contains("pixelscan.net");
            }
            @Override public void onPageStarted(WebView v, String url, Bitmap fav) {
                if (isPrimary && tabs.indexOf(v) == activeTabIdx) {
                    if (url != null && url.startsWith("http") && !etUrl.hasFocus()) etUrl.setText(url);
                    progressBar.setProgress(25);
                }
                if (ConfigStore.isBlockAllMedia(getApplicationContext())) {
                    v.evaluateJavascript("(function(){if(window.__av2HardMute)return;window.__av2HardMute=1;try{HTMLMediaElement.prototype.play=function(){try{this.pause();}catch(e){}return Promise.resolve();};}catch(e){}})();", null);
                }
                if (!isSafeNoHookRoute(url)) {
                    v.evaluateJavascript(StealthJsBuilder.buildStealth(getApplicationContext(), prof, finalEffectiveUa), null);
                }
            }
            @Override public void onPageFinished(WebView v, String url) {
                if (isPrimary && tabs.indexOf(v) == activeTabIdx) {
                    progressBar.setProgress(0);
                    if (url != null && url.startsWith("http") && !etUrl.hasFocus()) etUrl.setText(url);
                    if (sessionRestored && url != null && url.contains("x.com")) saveSessionSnapshot();
                }
                if (url != null && url.startsWith("http") && !url.contains(".mp4")) {
                    HistoryManager.recordVisit(getApplicationContext(), url, v.getTitle(), prof.optString("name", "ANTI-V2"));
                }
                int zPct = prof.optInt("zoom_pct", ConfigStore.getDefaultZoom(getApplicationContext()));
                v.evaluateJavascript(StealthJsBuilder.buildZoomCss(zPct), null);
                if (ConfigStore.isBlockAllMedia(getApplicationContext())) {
                    v.evaluateJavascript("(function(){try{if(!document.getElementById('_av2_nm')){const st=document.createElement('style');st.id='_av2_nm';st.textContent='video,[data-testid=\\\"videoPlayer\\\"],[data-testid=\\\"videoComponent\\\"],[data-testid=\\\"tweetPhoto\\\"],[data-testid=\\\"card.wrapper\\\"] img,[data-testid=\\\"card.wrapper\\\"] video{display:none!important;visibility:hidden!important;height:0!important;}';(document.head||document.documentElement).appendChild(st);}document.querySelectorAll('video').forEach(x=>{try{x.pause();x.removeAttribute('src');x.load();}catch(e){}});}catch(e){}})();", null);
                }

                // Inject clean Auto-Persona detector on signup / i/jf / setup_profile / settings/profile (Zero fetch hooks!)
                if (url != null) {
                    String loU = url.toLowerCase();
                    if (loU.contains("x.com") || loU.contains("twitter.com")) {
                        String customAf = ConfigStore.getCustomAutoCreatorScript(getApplicationContext());
                        String af = (customAf != null && customAf.trim().length() > 30) ? customAf : loadAsset("x_autofill_v2.js");
                        if (!af.isEmpty()) v.evaluateJavascript(af, null);
                    }
                }
                if (!isSafeNoHookRoute(url)) {
                    String sn = loadAsset("x_sniffer_v4.js");
                    if (!sn.isEmpty()) v.evaluateJavascript(sn, null);
                    String au = loadAsset("x_automator_v4.js");
                    if (!au.isEmpty()) v.evaluateJavascript(au, null);
                    String gJs = GlobalScriptEngine.buildCombinedJsForUrl(getApplicationContext(), url);
                    if (!gJs.isEmpty()) v.evaluateJavascript(gJs, null);
                }
            }
        });

        wv.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) {
                if (isPrimary && tabs.indexOf(v) == activeTabIdx) progressBar.setProgress(p >= 100 ? 0 : p);
            }
            @Override public void onReceivedTitle(WebView v, String t) {
                if (isPrimary && t != null && !t.isEmpty()) {
                    int i = tabs.indexOf(v);
                    if (i >= 0) {
                        tabTitles.set(i, t.length() > 11 ? t.substring(0, 11) + ".." : t);
                        renderTabStrip();
                    }
                }
            }
            @Override public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                // Ad-Redirect Shield: Block automatic non-user popup windows!
                if (ConfigStore.isAdRedirectShield(BrowserActivity.this) && !isUserGesture) {
                    return false;
                }
                if (tabs.size() >= 6) {
                    Toast.makeText(BrowserActivity.this, "🛡️ পপআপ লিমিট (সর্বোচ্চ ৬ ট্যাব)", Toast.LENGTH_SHORT).show();
                    return false;
                }
                createNewTab("New Tab", "about:blank", false);
                WebView newWv = curWeb();
                if (newWv != null && resultMsg != null && resultMsg.obj instanceof WebView.WebViewTransport) {
                    ((WebView.WebViewTransport) resultMsg.obj).setWebView(newWv);
                    resultMsg.sendToTarget();
                    return true;
                }
                return false;
            }
            @Override public void onPermissionRequest(final PermissionRequest r) {
                runOnUiThread(() -> {
                    if (Build.VERSION.SDK_INT >= 23) {
                        List<String> need = new ArrayList<>();
                        for (String res : r.getResources()) {
                            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res) && checkSelfPermission("android.permission.CAMERA") != PackageManager.PERMISSION_GRANTED) need.add("android.permission.CAMERA");
                            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res) && checkSelfPermission("android.permission.RECORD_AUDIO") != PackageManager.PERMISSION_GRANTED) need.add("android.permission.RECORD_AUDIO");
                        }
                        if (!need.isEmpty()) {
                            pendingWebPerm = r;
                            requestPermissions(need.toArray(new String[0]), REQ_MEDIA_PERM);
                            return;
                        }
                    }
                    try { r.grant(r.getResources()); } catch (Exception ignored) {}
                });
            }
            @Override public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pendingUpload != null) pendingUpload.onReceiveValue(null);
                pendingUpload = cb;
                Intent in = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                in.addCategory(Intent.CATEGORY_OPENABLE);
                in.setType("*/*");
                String[] mimes = {"image/*", "video/*"};
                in.putExtra(Intent.EXTRA_MIME_TYPES, mimes);
                startActivityForResult(Intent.createChooser(in, "ছবি / ভিডিও সিলেক্ট করো"), REQ_UPLOAD);
                return true;
            }
        });
        return wv;
    }

    private void createNewTab(String title, String url, boolean loadNow) {
        WebView wv = buildHardenedWebView(profile, true);
        tabs.add(wv);
        tabTitles.add(title);
        tabUrls.add(url != null ? url : "https://x.com/home");
        primarySlot.addView(wv);
        switchTab(tabs.size() - 1);
        if (loadNow && url != null && !url.isEmpty() && !"about:blank".equals(url)) wv.loadUrl(url);
    }

    private void switchTab(int idx) {
        if (idx < 0 || idx >= tabs.size()) return;
        activeTabIdx = idx;
        pendingCloseTabIdx = -1;
        for (int i = 0; i < tabs.size(); i++) {
            WebView w = tabs.get(i);
            if (i == idx) {
                w.setVisibility(View.VISIBLE);
                try { w.onResume(); } catch (Throwable ignored) {}
            } else {
                w.setVisibility(View.GONE);
                try { w.onPause(); } catch (Throwable ignored) {}
            }
        }
        if (!etUrl.hasFocus()) etUrl.setText(tabUrls.get(idx));
        renderTabStrip();
    }

    private void closeTab(int idx) {
        if (tabs.size() <= 1) return;
        WebView w = tabs.remove(idx);
        primarySlot.removeView(w);
        try { w.destroy(); } catch (Exception ignored) {}
        tabTitles.remove(idx); tabUrls.remove(idx);
        if (activeTabIdx >= tabs.size()) activeTabIdx = tabs.size() - 1;
        switchTab(activeTabIdx);
    }

    private void renderTabStrip() {
        brTabStrip.removeAllViews();
        for (int i = 0; i < tabs.size(); i++) {
            final int ti = i; boolean act = (i == activeTabIdx);
            LinearLayout pill = new LinearLayout(this);
            pill.setOrientation(LinearLayout.HORIZONTAL); pill.setGravity(android.view.Gravity.CENTER_VERTICAL);
            pill.setBackgroundResource(act ? R.drawable.bg_btn_gold : R.drawable.bg_btn_surface);
            pill.setPadding(dp(7), dp(1), dp(6), dp(1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(22));
            lp.setMargins(0, 0, dp(4), 0); pill.setLayoutParams(lp);
            TextView t = new TextView(this);
            t.setText(tabTitles.get(i)); t.setTextColor(act ? Color.parseColor("#1A0B05") : Color.WHITE); t.setTextSize(9.5f); t.setTypeface(null, Typeface.BOLD);
            t.setOnClickListener(v -> { HapticEngine.play(this, v, HapticEngine.PATTERN_TAP); switchTab(ti); });
            TextView x = new TextView(this);
            x.setText(" ✕"); x.setTextColor(act ? Color.parseColor("#7F1D1D") : Color.parseColor("#FB7185")); x.setTextSize(9.5f); x.setTypeface(null, Typeface.BOLD);
            x.setOnClickListener(v -> {
                HapticEngine.play(this, v, HapticEngine.PATTERN_TAP);
                long now = System.currentTimeMillis();
                if (tabs.size() <= 1) { Toast.makeText(this, "শেষ ট্যাবটি বন্ধ করা যাবে না", Toast.LENGTH_SHORT).show(); return; }
                if (pendingCloseTabIdx == ti && (now - pendingCloseTabTs) < 3500L) {
                    pendingCloseTabIdx = -1;
                    closeTab(ti);
                } else {
                    pendingCloseTabIdx = ti;
                    pendingCloseTabTs = now;
                    Toast.makeText(this, "⚠️ নিশ্চিত ট্যাব বন্ধ করতে আরেকবার ✕ চাপো", Toast.LENGTH_SHORT).show();
                }
            });
            pill.addView(t); pill.addView(x); brTabStrip.addView(pill);
        }
        TextView add = new TextView(this);
        add.setText(" + "); add.setTextColor(Color.parseColor("#1A0B05")); add.setTextSize(11f); add.setTypeface(null, Typeface.BOLD);
        add.setGravity(android.view.Gravity.CENTER); add.setBackgroundResource(R.drawable.bg_btn_primary);
        add.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(22)));
        add.setOnClickListener(v -> { HapticEngine.play(this, v, HapticEngine.PATTERN_TAP); createNewTab("X Home", "https://x.com/home", true); });
        brTabStrip.addView(add);
    }

    private void setDualViewVisible(boolean show) {
        dualViewActive = show;
        if (!show) {
            dualDividerBar.setVisibility(View.GONE);
            secondarySlot.setVisibility(View.GONE);
            if (secondaryWeb != null) { try { secondaryWeb.stopLoading(); secondaryWeb.destroy(); } catch (Exception ignored) {} secondaryWeb = null; }
            secondarySlot.removeAllViews();
            return;
        }
        dualDividerBar.setVisibility(View.VISIBLE);
        secondarySlot.setVisibility(View.VISIBLE);
        if (secondaryWeb == null) {
            secondaryWeb = buildHardenedWebView(profile, false);
            secondarySlot.removeAllViews();
            secondarySlot.addView(secondaryWeb);
            tvDualSecondName.setText("⚡ View 2: X Ads Manager");
            secondaryWeb.loadUrl("https://ads.x.com/");
        }
    }

    private void showTop10ColorfulSitesModal(final boolean loadInView2) {
        JSONArray sites = ProfileDatabase.loadTop10Sites(this);
        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(this);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(th.bgMain);
        LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(12), dp(12), dp(12), dp(12));
        final AlertDialog dlg = new AlertDialog.Builder(this).setView(sv).create();

        TextView head = new TextView(this);
        head.setText(loadInView2 ? "🌐 View 2 সাইট" : "🌐 ১০টি গুরুত্বপূর্ণ X ও সিকিউরিটি সাইট");
        head.setTextColor(th.accent1); head.setTextSize(14f); head.setTypeface(null, Typeface.BOLD); head.setPadding(0, 0, 0, dp(10));
        lay.addView(head);

        for (int i = 0; i < sites.length(); i += 2) {
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, 0, 0, dp(8)); row.setLayoutParams(rlp);
            for (int j = 0; j < 2; j++) {
                if (i + j >= sites.length()) break;
                final JSONObject s = sites.optJSONObject(i + j); if (s == null) continue;
                LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
                c.setBackgroundResource(resolveColorCard(s.optString("color", "cyan")));
                c.setPadding(dp(12), dp(11), dp(12), dp(11));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                clp.setMargins(dp(3), 0, dp(3), 0); c.setLayoutParams(clp);
                TextView t1 = new TextView(this); t1.setText(s.optString("title")); t1.setTextColor(Color.WHITE); t1.setTextSize(12.2f); t1.setTypeface(null, Typeface.BOLD);
                TextView t2 = new TextView(this); t2.setText(s.optString("sub")); t2.setTextColor(Color.parseColor("#E2E8F0")); t2.setTextSize(10f); t2.setPadding(0, dp(2), 0, 0);
                c.addView(t1); c.addView(t2);
                c.setOnClickListener(v -> {
                    bounce(v); dlg.dismiss();
                    String url = s.optString("url", "https://x.com/home");
                    if (url.contains("/i/profile") && profile != null && !profile.optString("x_user").isEmpty()) url = "https://x.com/" + profile.optString("x_user");
                    if (loadInView2 && secondaryWeb != null) { tvDualSecondName.setText("⚡ View 2: " + s.optString("title")); secondaryWeb.loadUrl(url); }
                    else navigateSmart(curWeb(), url);
                });
                row.addView(c);
            }
            lay.addView(row);
        }
        sv.addView(lay); dlg.show();
    }

    private int resolveColorCard(String col) {
        if ("emerald".equals(col)) return R.drawable.bg_card_emerald;
        if ("gold".equals(col)) return R.drawable.bg_card_gold;
        if ("purple".equals(col)) return R.drawable.bg_card_purple;
        if ("pink".equals(col)) return R.drawable.bg_card_pink;
        if ("blue".equals(col)) return R.drawable.bg_card_blue;
        return R.drawable.bg_card_cyan;
    }

    private void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) { File[] kids = f.listFiles(); if (kids != null) for (File k : kids) deleteRecursive(k); }
        try { f.delete(); } catch (Exception ignored) {}
    }

    private void confirmAndNuclearWipe() {
        new AlertDialog.Builder(this)
            .setTitle("⚠️ ফুল ডাটা ওয়াইপ (ধাপ ১/২)")
            .setMessage("এই প্রোফাইলের সব কুকি, টোকেন, স্টোরেজ ও হিস্ট্রি মুছে নতুন 300M+ FP বসবে। সত্যিই ওয়াইপ করবে?")
            .setPositiveButton("হ্যাঁ, নিশ্চিত করো →", (d1, w1) -> {
                new AlertDialog.Builder(this)
                    .setTitle("💣 শেষ কনফার্মেশন (ধাপ ২/২)")
                    .setMessage("ডাটা একবার মুছলে ফেরত আসবে না! এখন কি ফুল ডাটা ক্লিয়ার করবো?")
                    .setPositiveButton("🧹 হ্যাঁ, এখনই ক্লিয়ার করো", (d2, w2) -> nuclearFaceCaptchaWipe())
                    .setNegativeButton("বাতিল", null).show();
            })
            .setNegativeButton("বাতিল", null).show();
    }

    private void nuclearFaceCaptchaWipe() {
        HapticEngine.play(this, HapticEngine.PATTERN_DELETE_WIPE);
        CookieVault.clearVault(this, activeLoadedPid);
        try {
            for (WebView w : tabs) { try { w.stopLoading(); w.clearCache(true); w.clearHistory(); w.clearFormData(); w.destroy(); } catch (Exception ignored) {} }
            tabs.clear(); tabTitles.clear(); tabUrls.clear(); primarySlot.removeAllViews();

            CookieManager cm = CookieManager.getInstance();
            cm.removeAllCookies(null); cm.removeSessionCookies(null); cm.flush();
            WebStorage.getInstance().deleteAllData();
            try { WebViewDatabase.getInstance(this).clearFormData(); WebViewDatabase.getInstance(this).clearHttpAuthUsernamePassword(); } catch (Throwable ignored) {}

            File dataDir = new File(getApplicationInfo().dataDir);
            File[] subDirs = dataDir.listFiles();
            if (subDirs != null) {
                String slotTag = "slot" + getSlotNumber();
                for (File d : subDirs) {
                    String n = d.getName();
                    if (n.contains("webview") && (n.endsWith(slotTag) || getSlotNumber() == 0)) {
                        deleteRecursive(new File(d, "Default/Local Storage"));
                        deleteRecursive(new File(d, "Default/IndexedDB"));
                        deleteRecursive(new File(d, "Default/Service Worker"));
                        deleteRecursive(new File(d, "Default/Session Storage"));
                        deleteRecursive(new File(d, "Default/GPUCache"));
                        deleteRecursive(new File(d, "Default/Cookies"));
                        deleteRecursive(new File(d, "Cache"));
                    }
                }
            }

            JSONObject freshFp = FingerprintMatrixEngine.buildIdentity(activeLoadedPid);
            JSONObject clr = new JSONObject()
                .put("auth_token", "").put("cookies_header", "").put("x_user", "")
                .put("x_status", "NEW").put("saved_tabs", new JSONArray())
                .put("ua", freshFp.optString("ua")).put("device_name", freshFp.optString("device_name")).put("chrome", freshFp.optString("chrome"))
                .put("fp_code", freshFp.optString("fp_code")).put("canvas_hash", freshFp.optString("canvas_hash"));
            ProfileDatabase.updateProfileFields(this, activeLoadedPid, clr);
            if (profile != null) {
                profile.put("auth_token", ""); profile.put("cookies_header", ""); profile.put("x_user", ""); profile.put("x_status", "NEW");
                profile.put("ua", freshFp.optString("ua")); profile.put("device_name", freshFp.optString("device_name"));
            }

            createNewTab("X Fresh", "https://x.com/i/flow/signup", true);
            new AlertDialog.Builder(this)
                .setTitle("💣 Deep Wipe সম্পন্ন ✓")
                .setMessage("সব কুকি/স্টোরেজ মুছে নতুন 300M+ FP " + freshFp.optString("fp_code") + " বসেছে! Airplane Mode ON/OFF করে ফ্রেশ IP নাও।")
                .setPositiveButton("✈️ Airplane Mode", (d, w) -> { try { startActivity(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)); } catch (Exception ignored) {} })
                .setNegativeButton("ঠিক আছে", null).show();
        } catch (Exception ignored) {}
    }


    private void toggleBrowserMediaLoad() {
        boolean next = !ConfigStore.isMediaLoadEnabled(this);
        ConfigStore.setMediaLoadEnabled(this, next);
        for (WebView w : tabs) {
            try {
                w.getSettings().setLoadsImagesAutomatically(next);
                w.getSettings().setBlockNetworkImage(!next);
            } catch (Throwable ignored) {}
        }
        WebView cw = curWeb();
        if (cw != null) cw.reload();
        Toast.makeText(this, next ? "🖼️ ছবি/ভিডিও লোড চালু হয়েছে ✓" : "⚡ Media Load OFF — আল্ট্রা স্মুথ মোড চালু!", Toast.LENGTH_LONG).show();
    }

    private void updateSearchEngineBadge() {
        if (btnBrEngine == null) return;
        String[] icons = {"G", "🦆", "🦁", "🔍", "Y"};
        btnBrEngine.setText(icons[ConfigStore.getSearchEngineIndex(this)]);
    }

    private void autofillPersonaInWebView(boolean retryUserOnly) {
        WebView cw = curWeb();
        if (cw == null) return;
        JSONObject pe = OfflineSpintaxEngine.buildPersonaBySeed(this, Math.abs(System.nanoTime()));
        String nm = pe.optString("full_name", "Elena Vega").replace("'", "");
        String us = pe.optString("username", "elena_v92").replace("'", "");
        String bio = pe.optString("bio", "Visual curator & design fan").replace("'", "");
        String web = pe.optString("website", "https://linktr.ee/" + us).replace("'", "");

        String js = "(function(){try{"
            + "const setVal=(el,val)=>{if(!el)return false;const proto=el.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;const d=Object.getOwnPropertyDescriptor(proto,'value');if(d&&d.set)d.set.call(el,val);else el.value=val;el.dispatchEvent(new Event('input',{bubbles:true}));el.dispatchEvent(new Event('change',{bubbles:true}));return true;};"
            + (retryUserOnly
                ? "const uIn=document.querySelector('input[name=\"username\"],input[autocomplete=\"username\"],input[name=\"text\"]');setVal(uIn,'" + us + "');"
                : "setVal(document.querySelector('input[name=\"displayName\"],input[name=\"name\"]'),'" + nm + "');"
                  + "setVal(document.querySelector('input[name=\"username\"],input[autocomplete=\"username\"]'),'" + us + "');"
                  + "setVal(document.querySelector('textarea[name=\"description\"],textarea'),'" + bio + "');"
                  + "setVal(document.querySelector('input[name=\"url\"],input[type=\"url\"]'),'" + web + "');")
            + "}catch(e){}})();";
        cw.evaluateJavascript(js, null);
        HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
        Toast.makeText(this, retryUserOnly ? ("🎲 New Short @User filled: @" + us) : ("⚡ Autofilled: " + nm + " (@" + us + ")"), Toast.LENGTH_LONG).show();
    }

    private void showInlineAnimeAvatarDialog() {
        final long[] seedBox = new long[]{Math.abs(System.nanoTime())};
        final int[] styleBox = new int[]{ConfigStore.getAvatarStyleIdx(this)};
        final Bitmap[] bmpBox = new Bitmap[]{AnimeAvatarGenerator.generateMatureAnimeAvatar(seedBox[0], styleBox[0])};

        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(this);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(th.bgMain);
        LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(14), dp(14), dp(14));
        final AlertDialog dlg = new AlertDialog.Builder(this).setView(sv).create();

        TextView tH = new TextView(this);
        tH.setText("🌸 10M+ Mature Japanese Anime Avatar (~200KB)");
        tH.setTextColor(th.accent1); tH.setTextSize(13.5f); tH.setTypeface(null, Typeface.BOLD); tH.setPadding(0, 0, 0, dp(8));
        lay.addView(tH);

        final android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setImageBitmap(bmpBox[0]);
        iv.setAdjustViewBounds(true);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(220), dp(220));
        ilp.gravity = android.view.Gravity.CENTER_HORIZONTAL; ilp.setMargins(0, 0, 0, dp(10));
        iv.setLayoutParams(ilp);
        lay.addView(iv);

        final Button bStyle = new Button(this);
        bStyle.setText("🎨 Style: " + AnimeAvatarGenerator.STYLE_NAMES[styleBox[0]]);
        bStyle.setTextColor(Color.WHITE); bStyle.setAllCaps(false); bStyle.setBackgroundResource(R.drawable.bg_btn_surface);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)); slp.setMargins(0, 0, 0, dp(6)); bStyle.setLayoutParams(slp);
        bStyle.setOnClickListener(v -> {
            styleBox[0] = (styleBox[0] + 1) % AnimeAvatarGenerator.STYLE_NAMES.length;
            ConfigStore.setAvatarStyleIdx(this, styleBox[0]);
            bStyle.setText("🎨 Style: " + AnimeAvatarGenerator.STYLE_NAMES[styleBox[0]]);
            bmpBox[0] = AnimeAvatarGenerator.generateMatureAnimeAvatar(seedBox[0], styleBox[0]);
            iv.setImageBitmap(bmpBox[0]);
        });
        lay.addView(bStyle);

        Button bRoll = new Button(this);
        bRoll.setText("🎲 Generate New Unique Anime Avatar");
        bRoll.setTextColor(Color.parseColor("#1A0B05")); bRoll.setAllCaps(false); bRoll.setTypeface(null, Typeface.BOLD); bRoll.setBackgroundResource(R.drawable.bg_btn_gold);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38)); rlp.setMargins(0, 0, 0, dp(6)); bRoll.setLayoutParams(rlp);
        bRoll.setOnClickListener(v -> {
            seedBox[0] = Math.abs(System.nanoTime());
            bmpBox[0] = AnimeAvatarGenerator.generateMatureAnimeAvatar(seedBox[0], styleBox[0]);
            iv.setImageBitmap(bmpBox[0]);
        });
        lay.addView(bRoll);

        Button bSave = new Button(this);
        bSave.setText("📥 1-Click Save (~200KB Unique JPEG)");
        bSave.setTextColor(Color.parseColor("#1A0B05")); bSave.setAllCaps(false); bSave.setTypeface(null, Typeface.BOLD); bSave.setBackgroundResource(R.drawable.bg_btn_primary);
        bSave.setOnClickListener(v -> {
            try {
                File f = AnimeAvatarGenerator.saveAvatarToDownloads(this, bmpBox[0], profile != null ? profile.optString("x_user", "v2") : "v2");
                HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
                Toast.makeText(this, "✅ সেভ হয়েছে: Download/Anti_V2_Avatars/" + f.getName() + " (" + (f.length()/1024) + " KB)", Toast.LENGTH_LONG).show();
            } catch (Exception e) { Toast.makeText(this, "❌ Error: " + e.getMessage(), Toast.LENGTH_SHORT).show(); }
        });
        lay.addView(bSave);

        sv.addView(lay); dlg.show();
    }


    private void reactAiCatSilent(boolean isScroll) {
        if (floatingOrb == null || !ConfigStore.isAiCatAgentEnabled(this)) return;
        long now = System.currentTimeMillis();
        if (now - lastCatReactMs < (isScroll ? 2400L : 1400L)) return;
        lastCatReactMs = now;
        runOnUiThread(() -> {
            try {
                if (isFinishing() || isDestroyed()) return;
                String[] tapFaces = {"😻", "👏😸", "😼", "🥳🐱", "✨😺", "😸"};
                String[] scrFaces = {"👀", "⚡😸", "🐾😺", "🔥😼"};
                String[] tapNotes = {"Nice tap! ✨", "Darun kaj! 🔥", "Keep going! 💪", "Sharp move! ⚡", "Safe & clean! 🛡️"};
                String[] scrNotes = {"Smooth scroll~ 🐾", "Watching feed 👀", "Focus mode! 🎯"};
                int idx = (int) ((now / 137L) % (isScroll ? scrFaces.length : tapFaces.length));
                floatingOrb.invalidate();
                floatingOrb.animate().scaleX(1.12f).scaleY(1.12f).setDuration(90)
                    .withEndAction(() -> floatingOrb.animate().scaleX(1f).scaleY(1f).setDuration(110).start()).start();

                if (catReactionBubble == null && rootFrame != null) {
                    catReactionBubble = new TextView(this);
                    catReactionBubble.setTextColor(Color.parseColor("#00F5D4"));
                    catReactionBubble.setTextSize(9.5f);
                    catReactionBubble.setTypeface(null, Typeface.BOLD);
                    catReactionBubble.setPadding(dp(7), dp(3), dp(7), dp(3));
                    android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                    bg.setColor(Color.parseColor("#CC0F172A"));
                    bg.setCornerRadius(dp(10));
                    bg.setStroke(dp(1), Color.parseColor("#00F5D4"));
                    catReactionBubble.setBackground(bg);
                    catReactionBubble.setClickable(false);
                    catReactionBubble.setFocusable(false);
                    catReactionBubble.setElevation(14f * getResources().getDisplayMetrics().density);
                    rootFrame.addView(catReactionBubble, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));
                }
                if (catReactionBubble != null) {
                    catReactionBubble.setText(isScroll ? scrNotes[idx % scrNotes.length] : tapNotes[idx % tapNotes.length]);
                    float bx = Math.max(dp(8), Math.min(rootFrame.getWidth() - dp(120), floatingOrb.getX() - dp(36)));
                    float by = Math.max(dp(56), floatingOrb.getY() - dp(28));
                    catReactionBubble.setX(bx);
                    catReactionBubble.setY(by);
                    catReactionBubble.setAlpha(0.95f);
                    catReactionBubble.setVisibility(View.VISIBLE);
                    catReactionBubble.animate().cancel();
                    catReactionBubble.animate().alpha(0f).setStartDelay(1100L).setDuration(300L).start();
                }
            } catch (Throwable ignored) {}
        });
    }

    private void showStrictDeadWarningDialog(String uname) {
        if (deadAlertShown || isFinishing() || isDestroyed()) return;
        deadAlertShown = true;
        if (floatingOrb != null) { floatingOrb.invalidate(); floatingOrb.animate().rotation(14f).setDuration(90).withEndAction(() -> floatingOrb.animate().rotation(0f).setDuration(90).start()).start(); }
        HapticEngine.play(this, HapticEngine.PATTERN_SUSPENDED);
        try {
            new AlertDialog.Builder(this)
                .setCancelable(false)
                .setTitle("🚨 100% নিশ্চিত: প্রোফাইল DEAD / SUSPENDED!")
                .setMessage("সকল দিক থেকে যাচাই করে নিশ্চিত হওয়া গেছে যে এই অ্যাকাউন্টটি" + (uname == null || uname.isEmpty() ? "" : (" (@" + uname + ")")) + " সাসপেন্ড/মৃত।\n\nঅযথা IP ও সময় নষ্ট না করে এখনই কি প্রোফাইলটি বন্ধ করতে চাও?")
                .setPositiveButton("⏹ হ্যাঁ, প্রোফাইল বন্ধ করো", (d, w) -> {
                    saveSessionSnapshot();
                    ConfigStore.setLastReturnedProfile(this, activeLoadedPid, "STOPPED");
                    SlotManager.stopAndGetSlot(this, activeLoadedPid);
                    if (Build.VERSION.SDK_INT >= 21) finishAndRemoveTask();
                    else finish();
                })
                .setNegativeButton("থাকুক, আমি দেখব", (d, w) -> {})
                .show();
        } catch (Throwable ignored) {}
    }

    private void showBrowserToolsDrawer() {
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        final boolean _mgOn = profile != null && profile.optBoolean("media_grabber_on", false);
        cards.add(new NeonCardDialogHelper.CardOption(_mgOn ? "📥 Media Grabber (এই প্রোফাইল): ON" : "📥 Media Grabber (এই প্রোফাইল): OFF", "এই প্রোফাইলের জন্য পার্মানেন্ট সেভ থাকবে (ডিফল্ট OFF)", _mgOn ? "ON" : "OFF", _mgOn ? "#065F46" : "#1E293B", "#090D16", _mgOn ? "#00FF9D" : "#94A3B8", () -> {
            boolean nxt = !_mgOn;
            try { if (profile != null) profile.put("media_grabber_on", nxt); } catch (Exception ignored) {}
            ProfileDatabase.updateProfileFields(this, activeLoadedPid, new JSONObject() {{ try { put("media_grabber_on", nxt); } catch (Exception ignored) {} }});
            Toast.makeText(this, nxt ? "✅ এই প্রোফাইলে Media Grabber পার্মানেন্ট ON হয়েছে!" : "🔕 এই প্রোফাইলে Media Grabber OFF করা হয়েছে!", Toast.LENGTH_LONG).show();
        }));
        cards.add(new NeonCardDialogHelper.CardOption("⚡ Autofill Multi-Country Persona", "নাম, ছোট @user (_ সহ), Bio ও Website অটো বসাও", "FILL", "#0C3D31", "#071E19", "#10B981", () -> autofillPersonaInWebView(false)));
        cards.add(new NeonCardDialogHelper.CardOption("🎲 Retry Short @Username", "ইউজারনেম না নিলে ছোট নতুন @user বসাও", "RETRY", "#3B1D15", "#24110C", "#F6C95E", () -> autofillPersonaInWebView(true)));
        cards.add(new NeonCardDialogHelper.CardOption("🌸 10M+ Japanese Anime Avatar", "ম্যাচিউর অ্যানিমে/এডিটোরিয়াল ~200KB প্রোফাইল পিকচার বানাও", "AVATAR", "#522258", "#1E0B21", "#F472B6", this::showInlineAnimeAvatarDialog));
        cards.add(new NeonCardDialogHelper.CardOption("🛠️ setup_profile Fallback 1 (/settings/profile)", "সেটআপ পেজ আটকালে সরাসরি সেটিংস প্রোফাইলে যাও (হুক-ফ্রি)", "FIX 1", "#142B59", "#0A1630", "#38BDF8", () -> { WebView cw = curWeb(); if (cw != null) cw.loadUrl("https://x.com/settings/profile"); }));
        cards.add(new NeonCardDialogHelper.CardOption("🛡️ setup_profile Fallback 2 (mobile.x.com)", "ক্যাশ ক্লিয়ার করে ক্লিন মোবাইল এডিট পেজ লোড করো", "FIX 2", "#2E1954", "#160C2B", "#A855F7", () -> { WebView cw = curWeb(); if (cw != null) { cw.clearCache(true); cw.loadUrl("https://mobile.x.com/settings/profile"); } }));
        cards.add(new NeonCardDialogHelper.CardOption("🔥 Safe Warmup Runner", "অটো স্ক্রল, লাইক, ফলো, কমেন্ট (Mix বা One-by-One)", "WARMUP", "#422E0B", "#1F1607", "#F59E0B", () -> { WebView cw = curWeb(); if (cw != null) cw.evaluateJavascript("if(window.__b40Auto)window.__b40Auto.open('mix','Safe Warmup Studio');", null); }));
        boolean _bm = ConfigStore.isBlockAllMedia(this);
        cards.add(new NeonCardDialogHelper.CardOption(_bm ? "🖼️ Media Blocker: ON (শুধু টেক্সট)" : "🖼️ Media Blocker: OFF (সব মিডিয়া চালু)", "ON করলে ছবি, ভিডিও, GIF ও ভিডিও কার্ড সম্পূর্ণ বন্ধ থাকবে!", _bm ? "ON" : "OFF", _bm ? "#065F46" : "#1E293B", "#090D16", _bm ? "#00FF9D" : "#38BDF8", () -> {
            boolean nxt = !ConfigStore.isBlockAllMedia(this);
            ConfigStore.setBlockAllMedia(this, nxt);
            for (WebView w : tabs) { try { w.getSettings().setBlockNetworkImage(nxt); w.getSettings().setMediaPlaybackRequiresUserGesture(nxt); w.reload(); } catch (Exception ignored) {} }
            Toast.makeText(this, nxt ? "🚫 সব মিডিয়া (ছবি/ভিডিও/GIF/কার্ড) বন্ধ — শুধু টেক্সট লোড হবে!" : "✅ মিডিয়া লোডিং চালু হয়েছে!", Toast.LENGTH_LONG).show();
        }));
        cards.add(new NeonCardDialogHelper.CardOption("🏥 ICU Room (Emergency Self-Fix)", "স্লট, ক্যাশ, লাইভ চেকার ল্যাব ও র কনফিগ এডিটর", "ICU", "#0F172A", "#050914", "#00F5D4", () -> IcuRoomDialog.show(this, this::applyBrowserChromeTheme)));
        cards.add(new NeonCardDialogHelper.CardOption("👤 My X Profile (/i/profile)", "সরাসরি নিজের X প্রোফাইল পেজে যাও", "PROFILE", "#0C3D31", "#071E19", "#34D399", () -> { WebView cw = curWeb(); if (cw != null) cw.loadUrl("https://x.com/i/profile"); }));
        cards.add(new NeonCardDialogHelper.CardOption(ConfigStore.isMediaLoadEnabled(this) ? "🖼️ Media Load: ON (বন্ধ করলে ফাস্ট হবে)" : "🚫 Media Load: OFF (চালু করো)", "ছবি/ভিডিও লোড ON/OFF করে স্মুথনেস ও ডেটা বাঁচাও", "MEDIA", "#142B59", "#0A1630", "#38BDF8", this::toggleBrowserMediaLoad));
        cards.add(new NeonCardDialogHelper.CardOption("🧹 Deep Wipe + Rotate FP (2-Step Safe)", "দুইবার কনফার্মেশনসহ সব কুকি/স্টোরেজ মুছবে", "WIPE", "#450A0A", "#1F0505", "#EF4444", this::confirmAndNuclearWipe));
        NeonCardDialogHelper.showCardMenu(this, "🛠️ Anti V2 Browser Tools", "Autofill • Anime Avatar • setup_profile Multi-Fallback • Wipe", cards, null, null);
    }

    private void showMillionDollarOrbPanel() {
        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(this);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(th.bgMain);
        LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(13), dp(13), dp(13), dp(13));
        final AlertDialog dlg = new AlertDialog.Builder(this).setView(sv).create();

        long startMs = profile != null ? profile.optLong("run_started_ms", 0L) : 0L;
        long elapsedMs = (startMs > 0L) ? (System.currentTimeMillis() - startMs) : 0L;
        String uNow = profile != null ? profile.optString("x_user", "") : "";
        int curZoom = profile != null ? profile.optInt("zoom_pct", ConfigStore.getDefaultZoom(this)) : 90;

        TextView head = new TextView(this);
        head.setText("🍫 " + (profile != null ? profile.optString("name") : "ANTI-V2") + (uNow.isEmpty() ? "" : (" (@" + uNow + ")")) + "\n⏱️ চলছে: " + SlotManager.formatDuration(elapsedMs) + " • Zoom: " + curZoom + "%");
        head.setTextColor(th.accent1); head.setTextSize(12.5f); head.setTypeface(null, Typeface.BOLD); head.setPadding(0, 0, 0, dp(9));
        lay.addView(head);

        // 1. Highlighted Hero Card: X Video Card Post
        LinearLayout heroCard = makeOrbCard("🎬 X Video Card Post (Highlighted)", "card:// XRay + Spintax + Auto Post + Pin (+30 pts)", R.drawable.bg_card_highlight, v -> {
            dlg.dismiss(); evalCur(loadAsset("x_card_v4.js") + ";if(window.__b40Card)window.__b40Card.open();");
        });
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(0, 0, 0, dp(8)); heroCard.setLayoutParams(hlp);
        lay.addView(heroCard);

        boolean mOn = ConfigStore.isMediaLoadEnabled(this);
        lay.addView(orbRow2(
            makeOrbCard(mOn ? "🖼️ Media: ON" : "🚫 Media: OFF", mOn ? "ছবি/ভিডিও বন্ধ করে সুপার স্মুথ করো" : "ছবি/ভিডিও আবার লোড চালু করো", mOn ? R.drawable.bg_card_cyan : R.drawable.bg_card_obsidian, v -> { dlg.dismiss(); toggleBrowserMediaLoad(); }),
            makeOrbCard("👤 My X Profile", "সরাসরি x.com/i/profile ওপেন", R.drawable.bg_card_emerald, v -> { dlg.dismiss(); WebView cw = curWeb(); if (cw != null) cw.loadUrl("https://x.com/i/profile"); })
        ));

        // 2. 1-Click All Data Reset & Deep Wipe + Cookie Vault
        lay.addView(orbRow2(
            makeOrbCard("💣 Safe Data Reset (2-Step)", "দুইবার কনফার্মেশনসহ ফুল ওয়াইপ", R.drawable.bg_card_banned, v -> { dlg.dismiss(); confirmAndNuclearWipe(); }),
            makeOrbCard("🍪 Cookie & Token Vault", "Live কুকি এডিট + @User + কপি", R.drawable.bg_card_gold, v -> {
                dlg.dismiss();
                CookieEditorDialog.show(this, profile, true, () -> {
                    CookieVault.restoreAsync(this, activeLoadedPid, profile.optString("cookies_header", ""), false, () -> runOnUiThread(() -> {
                        WebView cw = curWeb(); if (cw != null) cw.loadUrl("https://x.com/home");
                    }));
                });
            })
        ));

        // 3. Instant Live @User Check + Live Zoom Equalizer
        lay.addView(orbRow2(
            makeOrbCard("⚡ Instant @User & Live Check", "এখনই X থেকে লাইভ/সাসপেন্ড যাচাই", R.drawable.bg_card_emerald, v -> {
                dlg.dismiss();
                Toast.makeText(this, "🔍 লাইভ স্ট্যাটাস চেক হচ্ছে...", Toast.LENGTH_SHORT).show();
                new Thread(() -> {
                    AccountCheckerEngine.Result res = AccountCheckerEngine.checkSingleTokenSafe(
                        profile != null ? profile.optString("auth_token") : "",
                        profile != null ? profile.optString("x_user") : ""
                    );
                    try {
                        JSONObject upd = new JSONObject().put("x_status", res.status);
                        if (!res.username.isEmpty()) {
                            upd.put("x_user", res.username);
                            if (profile != null) profile.put("x_user", res.username);
                        }
                        if (profile != null) profile.put("x_status", res.status);
                        ProfileDatabase.updateProfileFields(getApplicationContext(), activeLoadedPid, upd);
                    } catch (Exception ignored) {}
                    runOnUiThread(() -> Toast.makeText(this, "✅ স্ট্যাটাস: " + res.status + (res.username.isEmpty() ? "" : (" (@" + res.username + ")")), Toast.LENGTH_LONG).show());
                }).start();
            }),
            makeOrbCard("🔍 Live Page Zoom (" + curZoom + "%)", "ট্যাপ করে জুম % পরিবর্তন করো", R.drawable.bg_card_cyan, v -> {
                dlg.dismiss();
                String[] opts = {"75% (Compact)", "85% (Wide)", "90% (Default Pro)", "95% (Balanced)", "100% (Native)"};
                int[] vals = {75, 85, 90, 95, 100};
                new AlertDialog.Builder(this).setTitle("🔍 পেজ জুম সিলেক্ট করো").setItems(opts, (d2, idx) -> {
                    int z = vals[idx];
                    try {
                        if (profile != null) profile.put("zoom_pct", z);
                        ProfileDatabase.updateProfileFields(this, activeLoadedPid, new JSONObject().put("zoom_pct", z));
                    } catch (Exception ignored) {}
                    WebView cw = curWeb();
                    if (cw != null) {
                        cw.setInitialScale(z);
                        cw.evaluateJavascript(StealthJsBuilder.buildZoomCss(z), null);
                    }
                    Toast.makeText(this, "🔍 Zoom: " + z + "% অ্যাপ্লাই হয়েছে ✓", Toast.LENGTH_SHORT).show();
                }).show();
            })
        ));

        // 4. Top 10 X Sites + Video/Image Sniffer
        lay.addView(orbRow2(
            makeOrbCard("🌐 ১০টি X ও Scan সাইট", "Ads / Home / PixelScan / Scan", R.drawable.bg_card_blue, v -> { dlg.dismiss(); showTop10ColorfulSitesModal(false); }),
            makeOrbCard("📥 Video & Image Sniffer", "HD/SD প্লে, লিংক কপি ও সেভ", R.drawable.bg_card_emerald, v -> { dlg.dismiss(); evalCur("if(window.__b40Sniff)window.__b40Sniff.scanCurrent();"); })
        ));

        // 5. X Storm Automator + 256M Persona/Spintax
        lay.addView(orbRow2(
            makeOrbCard("⚡ X Storm Runner", "তুফান Like / Follow / RT / Reply", R.drawable.bg_card_purple, v -> { dlg.dismiss(); showAntiBotPicker(); }),
            makeOrbCard("🎲 256M+ Persona & Hook", "অফলাইন Viral ক্যাপশন ও পারসোনা", R.drawable.bg_card_pink, v -> { dlg.dismiss(); showOfflineSpintaxModal(); })
        ));

        // 6. Custom JS / Bookmarklets + Global Auto-Scripts Runner
        lay.addView(orbRow2(
            makeOrbCard("🔖 Custom JS / BM", "১-ট্যাপে বুকমার্কলেট রান", R.drawable.bg_card_gold, v -> { dlg.dismiss(); showProtectedBookmarkletsDialog(); }),
            makeOrbCard("📜 Run Global Scripts", "সব গ্লোবাল অটো-স্ক্রিপ্ট এখনই চালাও", R.drawable.bg_card_cyan, v -> {
                dlg.dismiss();
                WebView cw = curWeb();
                String gJs = GlobalScriptEngine.buildCombinedJsForUrl(this, cw != null ? cw.getUrl() : "https://x.com");
                if (!gJs.isEmpty()) evalCur(gJs);
                Toast.makeText(this, "📜 Global Auto-Scripts রান হয়েছে ✓", Toast.LENGTH_SHORT).show();
            })
        ));

        // 7. Dual Multi-View + 32 Melted Choco UI Switcher
        lay.addView(orbRow2(
            makeOrbCard(dualViewActive ? "🪟 Dual View OFF" : "🪟 Dual View ON", "২ স্ক্রিনে একসাথে X চালান", R.drawable.bg_card_emerald, v -> { dlg.dismiss(); setDualViewVisible(!dualViewActive); }),
            makeOrbCard("🍨 Morph 3D Choco UI", "নতুন চকলেট ও বিয়ে-বাড়ি লাইটিং", R.drawable.bg_card_pink, v -> {
                dlg.dismiss();
                ThemeMorphEngine.ThemeSpec next = ThemeMorphEngine.morphNow(this);
                applyBrowserChromeTheme();
                Toast.makeText(this, "🍨 Switched: " + next.name, Toast.LENGTH_SHORT).show();
            })
        ));

        // 8. SIM IP + Stealth Audit + 50K Motivation Popup
        lay.addView(orbRow2(
            makeOrbCard("✈️ SIM IP & FP Audit", "Airplane IP + Stealth রিপোর্ট", R.drawable.bg_card_purple, v -> {
                dlg.dismiss();
                new AlertDialog.Builder(this).setTitle("🛡️ Anti V1 Stealth & SIM IP")
                    .setMessage(FingerprintMatrixEngine.getSelfAuditSummary(profile) + "\n\n" + CromiteBridge.getActiveWebViewEngineInfo(this))
                    .setPositiveButton("✈️ Airplane Mode", (d, w) -> { try { startActivity(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)); } catch (Exception ignored) {} })
                    .setNegativeButton("ঠিক আছে", null).show();
            }),
            makeOrbCard("🔥 50K Power Boost", "ফায়ার মোটিভেশন মেসেজ পপআপ", R.drawable.bg_card_gold, v -> {
                dlg.dismiss();
                MotivationEngine.showNonIntrusivePopupBanner(this, rootFrame, true);
            })
        ));

        // 9. History + Equalizer Studio
        lay.addView(orbRow2(
            makeOrbCard("🕒 Dedup History", "ভিজিট কাউন্টসহ অর্গানাইজড লগ", R.drawable.bg_card_blue, v -> { dlg.dismiss(); showDedupHistoryModal(); }),
            makeOrbCard("🎛️ Full Equalizer", "সব স্লাইডার ও অপশনাল সুইচ", R.drawable.bg_card_cyan, v -> {
                dlg.dismiss();
                EqualizerStudioDialog.show(this, this::applyBrowserChromeTheme);
            })
        ));

        // Screen Dimmer & Orb Opacity Sliders
        LinearLayout slCard = new LinearLayout(this); slCard.setOrientation(LinearLayout.VERTICAL);
        slCard.setBackgroundResource(R.drawable.bg_card_obsidian); slCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.setMargins(0, dp(2), 0, dp(9)); slCard.setLayoutParams(slp);

        final TextView tvDim = new TextView(this);
        tvDim.setText("🔆 স্ক্রিন ডিমার (লাইট): " + Math.round(ConfigStore.getDimmerAlpha(this) * 100) + "%");
        tvDim.setTextColor(Color.WHITE); tvDim.setTextSize(11.5f);
        SeekBar sbDim = new SeekBar(this); sbDim.setMax(75); sbDim.setProgress(Math.round(ConfigStore.getDimmerAlpha(this) * 100));
        sbDim.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                float a = p / 100f; ConfigStore.setDimmerAlpha(BrowserActivity.this, a);
                dimmerOverlay.setAlpha(a); tvDim.setText("🔆 স্ক্রিন ডিমার (লাইট): " + p + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });

        final TextView tvOp = new TextView(this);
        tvOp.setText("🔘 ফ্লোটিং বাটন অপাসিটি: " + Math.round(ConfigStore.getOrbOpacity(this) * 100) + "%");
        tvOp.setTextColor(Color.WHITE); tvOp.setTextSize(11.5f); tvOp.setPadding(0, dp(6), 0, 0);
        SeekBar sbOp = new SeekBar(this); sbOp.setMax(75); sbOp.setProgress(Math.max(0, Math.round(ConfigStore.getOrbOpacity(this) * 100) - 25));
        sbOp.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                int pct = p + 25; float a = pct / 100f; ConfigStore.setOrbOpacity(BrowserActivity.this, a);
                floatingOrb.setAlpha(a); tvOp.setText("🔘 ফ্লোটিং বাটন অপাসিটি: " + pct + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        slCard.addView(tvDim); slCard.addView(sbDim); slCard.addView(tvOp); slCard.addView(sbOp);
        lay.addView(slCard);

        Button bClose = new Button(this); bClose.setText("✕ বন্ধ করো"); bClose.setTextColor(Color.WHITE); bClose.setAllCaps(false);
        bClose.setBackgroundResource(R.drawable.bg_btn_danger);
        bClose.setOnClickListener(v -> dlg.dismiss());
        lay.addView(bClose);

        sv.addView(lay);
        dlg.show();
    }

    private LinearLayout orbRow2(View c1, View c2) {
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8)); r.setLayoutParams(lp);
        r.addView(c1); r.addView(c2); return r;
    }

    private LinearLayout makeOrbCard(String title, String sub, int bgRes, View.OnClickListener click) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundResource(bgRes); c.setPadding(dp(11), dp(10), dp(11), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0); c.setLayoutParams(lp);
        TextView t1 = new TextView(this); t1.setText(title); t1.setTextColor(Color.WHITE); t1.setTextSize(11.8f); t1.setTypeface(null, Typeface.BOLD);
        TextView t2 = new TextView(this); t2.setText(sub); t2.setTextColor(Color.parseColor("#E2E8F0")); t2.setTextSize(9.5f); t2.setPadding(0, dp(2), 0, 0);
        c.addView(t1); c.addView(t2);
        c.setOnClickListener(v -> { bounce(v); click.onClick(v); }); return c;
    }

    private void showOfflineSpintaxModal() {
        ThemeMorphEngine.ThemeSpec th = ThemeMorphEngine.getActiveTheme(this);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(th.bgMain);
        LinearLayout lay = new LinearLayout(this); lay.setOrientation(LinearLayout.VERTICAL); lay.setPadding(dp(14), dp(14), dp(14), dp(14));
        final AlertDialog dlg = new AlertDialog.Builder(this).setView(sv).create();

        TextView head = new TextView(this); head.setText("🎲 256M+ Persona & Viral Spintax Studio");
        head.setTextColor(th.accent1); head.setTextSize(14f); head.setTypeface(null, Typeface.BOLD);
        head.setPadding(0, 0, 0, dp(8)); lay.addView(head);

        final EditText etOut = new EditText(this);
        etOut.setHint("এখানে জেনারেট/অফলাইন বাটন চাপলে লিখবে...");
        etOut.setTextColor(Color.WHITE); etOut.setHintTextColor(Color.parseColor("#C8A998"));
        etOut.setBackgroundResource(R.drawable.bg_input_dark); etOut.setPadding(dp(10), dp(10), dp(10), dp(10));
        etOut.setMinLines(5); etOut.setTextSize(12f);
        lay.addView(etOut);

        LinearLayout r1 = orbRow2(
            makeOrbCard("🔥 Viral Hook", "র‍্যান্ডম X ক্যাপশন", R.drawable.bg_card_cyan, v -> etOut.setText(OfflineSpintaxEngine.genViralHook(this))),
            makeOrbCard("💬 Viral Reply", "কমেন্ট ড্রপ টেক্সট", R.drawable.bg_card_emerald, v -> etOut.setText(OfflineSpintaxEngine.genViralReply(this)))
        );
        r1.setPadding(0, dp(8), 0, 0); lay.addView(r1);

        lay.addView(orbRow2(
            makeOrbCard("👤 256M+ Persona", "নাম + @user + Pass + Bio", R.drawable.bg_card_gold, v -> etOut.setText(OfflineSpintaxEngine.genOfflineIdentitySummary(this))),
            makeOrbCard("🎲 Spin {a|b}", "বক্সের স্পিনট্যাক্স ঘোরাও", R.drawable.bg_card_purple, v -> etOut.setText(OfflineSpintaxEngine.spin(etOut.getText().toString())))
        ));

        lay.addView(orbRow2(
            makeOrbCard("📋 কপি করো", "ক্লিপবোর্ডে কপি", R.drawable.bg_card_pink, v -> copyClip("Persona/Spintax", etOut.getText().toString().trim())),
            makeOrbCard("✍️ পেজে বসাও", "X টেক্সট বক্সে ইনসার্ট", R.drawable.bg_card_blue, v -> {
                String t = etOut.getText().toString().trim().replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n");
                dlg.dismiss();
                evalCur("(()=>{let tb=document.querySelector('[data-testid=\"tweetTextarea_0\"],[role=\"textbox\"],textarea');if(tb){tb.focus();document.execCommand('insertText',false,'" + t + "');}})();");
            })
        ));

        sv.addView(lay); dlg.show();
    }

    private void showProtectedBookmarkletsDialog() {
        final JSONArray bms = ProfileDatabase.loadBookmarklets(this);
        if (bms.length() == 0) {
            Toast.makeText(this, "কোনো Bookmarklet সেভ নেই — Studio থেকে যোগ করো!", Toast.LENGTH_SHORT).show();
            return;
        }
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        for (int i = 0; i < bms.length(); i++) {
            final JSONObject item = bms.optJSONObject(i);
            cards.add(new NeonCardDialogHelper.CardOption(
                "🔖 " + item.optString("name"),
                "১-ট্যাপে নিরাপদ এক্সিকিউশন",
                "▶ RUN",
                "#3B1D15", "#24110C", "#F4C95D",
                () -> {
                    String c = item.optString("code", "").trim();
                    if (c.startsWith("javascript:")) c = c.substring(11);
                    HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
                    if (c.contains("__b40Card")) evalCur(loadAsset("x_card_v4.js") + ";" + c);
                    else evalCur(c);
                    Toast.makeText(this, "⚡ রান হয়েছে: " + item.optString("name"), Toast.LENGTH_SHORT).show();
                }
            ));
        }
        NeonCardDialogHelper.showCardMenu(this, "🔖 Custom JS / Bookmarklets", "Safe Run Mode", cards, null, null);
    }

    private void showDedupHistoryModal() {
        final JSONArray hist = HistoryManager.loadHistory(this);
        if (hist.length() == 0) {
            Toast.makeText(this, "এখনো কোনো ব্রাউজিং হিস্ট্রি জমা হয়নি!", Toast.LENGTH_SHORT).show();
            return;
        }
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        for (int i = 0; i < hist.length(); i++) {
            final JSONObject h = hist.optJSONObject(i);
            cards.add(new NeonCardDialogHelper.CardOption(
                "🌐 " + h.optString("title"),
                h.optString("url") + " • " + h.optString("time"),
                h.optInt("visits", 1) + "x",
                "#0E3554", "#081A2E", "#10B981",
                () -> createNewTab(h.optString("title", "History"), h.optString("url"), true)
            ));
        }
        NeonCardDialogHelper.showCardMenu(this, "🕒 Anti V1 History (" + hist.length() + ")", "ট্যাপ করলে নতুন ট্যাবে ওপেন হবে", cards, "🗑️ ক্লিয়ার", () -> {
            HistoryManager.clearHistory(this);
            Toast.makeText(this, "🗑️ হিস্ট্রি ক্লিয়ার হয়েছে!", Toast.LENGTH_SHORT).show();
        });
    }

    private void showAntiBotPicker() {
        String[][] items = {
            {"⚡ Storm Mix (Like+Bookmark+Follow+RT)", "সব অ্যাকশন একসাথে তুফান গতিতে", "STORM", "mix", "#2E1954", "#160C2B", "#A855F7"},
            {"❤️ Rapid Like (তুফান স্পিড)", "0ms ডিলেতে অটো লাইক", "LIKE", "like", "#471435", "#220A1A", "#EC4899"},
            {"🔖 Rapid Bookmark (তুফান স্পিড)", "দ্রুত বুকমার্ক বুস্ট", "SAVE", "bookmark", "#3B1D15", "#24110C", "#F4C95D"},
            {"➕ Rapid Follow (ফলোয়ার গ্রোথ)", "অটো ফলোয়ার গ্রোথ ইঞ্জিন", "GROW", "follow", "#0C3D31", "#071E19", "#10B981"},
            {"🔁 Rapid Repost / Retweet", "অটো রিট্যুইট বুস্ট", "RT", "retweet", "#422E0B", "#1F1607", "#F59E0B"},
            {"💬 Auto Smart Reply (Spintax)", "র‍্যান্ডম স্পিনট্যাক্স কমেন্ট", "REPLY", "reply", "#142B59", "#0A1630", "#3B82F6"},
            {"👀 Auto Feed Scroll & Engagement", "ন্যাচারাল ফিড স্ক্রল বুস্ট", "BOOST", "scroll", "#152138", "#0C1322", "#38BDF8"},
            {"🧹 Unfollow / Unlike ক্লিনার", "পুরানো ফলো/লাইক ক্লিন", "CLEAN", "unfollow", "#450A0A", "#1F0505", "#EF4444"}
        };
        List<NeonCardDialogHelper.CardOption> cards = new ArrayList<>();
        for (final String[] it : items) {
            cards.add(new NeonCardDialogHelper.CardOption(it[0], it[1], it[2], it[4], it[5], it[6], () -> {
                String code = loadAsset("x_automator_v4.js") + ";if(window.__b40Auto)window.__b40Auto.open('" + it[3] + "','" + it[0].substring(0, Math.min(22, it[0].length())) + "');";
                evalCur(code);
            }));
        }
        NeonCardDialogHelper.showCardMenu(this, "⚡ Anti V1 Storm Automation Studio", "ডিফল্ট 0ms তুফান স্পিড + মিনিমাইজ ও ড্র্যাগ সুবিধা", cards, null, null);
    }

    private void evalCur(String js) {
        WebView w = curWeb();
        if (w != null && js != null && !js.isEmpty()) w.evaluateJavascript(js, null);
    }

    private void navigateSmart(WebView w, String in) {
        if (w == null || in.isEmpty()) return;
        if (in.startsWith("http://") || in.startsWith("https://")) w.loadUrl(in);
        else if (!in.contains(" ") && in.contains(".")) w.loadUrl("https://" + in);
        else {
            String[] bases = {
                "https://www.google.com/search?q=",
                "https://duckduckgo.com/?q=",
                "https://search.brave.com/search?q=",
                "https://www.bing.com/search?q=",
                "https://yandex.com/search/?text="
            };
            String base = bases[ConfigStore.getSearchEngineIndex(this)];
            try { w.loadUrl(base + URLEncoder.encode(in, "UTF-8")); } catch (Exception e) { w.loadUrl(base + in); }
        }
    }

    private void saveSessionSnapshot() {
        if (!sessionRestored || activeLoadedPid.isEmpty()) return;
        CookieVault.snapshot(this, activeLoadedPid);
        try {
            JSONArray saved = new JSONArray();
            for (int i = 0; i < tabUrls.size(); i++) {
                String u = tabUrls.get(i);
                if (u != null && u.startsWith("http")) saved.put(new JSONObject().put("title", tabTitles.get(i)).put("url", u));
            }
            if (saved.length() > 0) ProfileDatabase.updateProfileFields(this, activeLoadedPid, new JSONObject().put("saved_tabs", saved));
        } catch (Exception ignored) {}
    }

    private void minimizeToController() {
        saveSessionSnapshot();
        ConfigStore.setLastReturnedProfile(this, activeLoadedPid, "MINIMIZED");
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
    }

    private void stopAndReturnToController() {
        saveSessionSnapshot();
        String pid = activeLoadedPid;
        SlotManager.stopAndGetSlot(this, pid);
        ConfigStore.setLastReturnedProfile(this, pid, "STOPPED");
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        if (Build.VERSION.SDK_INT >= 21) finishAndRemoveTask();
        else finish();
    }

    private void triggerDownload(String url, String mime) {
        if (Build.VERSION.SDK_INT < 29 && Build.VERSION.SDK_INT >= 23 && checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE") != PackageManager.PERMISSION_GRANTED) {
            pendingDlUrl = url;
            requestPermissions(new String[]{"android.permission.WRITE_EXTERNAL_STORAGE"}, REQ_DL_PERM);
            return;
        }
        WebView cw = curWeb();
        String ua = cw != null ? cw.getSettings().getUserAgentString() : FingerprintMatrixEngine.generateValidatedMobileUA();
        HapticEngine.play(this, HapticEngine.PATTERN_EDIT_SAVE);
        Toast.makeText(this, CleanDownloader.startCleanDownload(this, url, mime, ua), Toast.LENGTH_LONG).show();
    }

    private Uri copyToCache(Uri src) {
        try {
            String fn = "up_antiv1_" + System.currentTimeMillis();
            Cursor c = getContentResolver().query(src, null, null, null, null);
            if (c != null) {
                if (c.moveToFirst()) {
                    int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0 && c.getString(idx) != null) fn = c.getString(idx).replaceAll("[^a-zA-Z0-9._-]", "_");
                }
                c.close();
            }
            File dir = new File(getCacheDir(), "uploads"); if (!dir.exists()) dir.mkdirs();
            File dst = new File(dir, fn);
            InputStream is = getContentResolver().openInputStream(src); if (is == null) return src;
            FileOutputStream fos = new FileOutputStream(dst);
            byte[] b = new byte[8192]; int n;
            while ((n = is.read(b)) > 0) fos.write(b, 0, n);
            fos.close(); is.close();
            return Uri.fromFile(dst);
        } catch (Exception e) { return src; }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_UPLOAD && pendingUpload != null) {
            pendingUpload.onReceiveValue((res == RESULT_OK && data != null && data.getData() != null) ? new Uri[]{ copyToCache(data.getData()) } : null);
            pendingUpload = null;
        }
    }

    @Override public void onRequestPermissionsResult(int req, String[] p, int[] g) {
        super.onRequestPermissionsResult(req, p, g);
        if (req == REQ_DL_PERM && pendingDlUrl != null) { String u = pendingDlUrl; pendingDlUrl = null; triggerDownload(u, null); }
        if (req == REQ_MEDIA_PERM && pendingWebPerm != null) {
            try { pendingWebPerm.grant(pendingWebPerm.getResources()); } catch (Exception ignored) {}
            pendingWebPerm = null;
        }
    }

    @Override public void onBackPressed() {
        WebView cw = curWeb();
        if (cw != null && cw.canGoBack()) { cw.goBack(); return; }
        if (tabs.size() > 1) { closeTab(activeTabIdx); return; }
        long now = System.currentTimeMillis();
        if (now - lastBackMs < 2000) minimizeToController();
        else { lastBackMs = now; Toast.makeText(this, "← আবার Back চাপলে কন্ট্রোলারে মিনিমাইজ হবে", Toast.LENGTH_SHORT).show(); }
    }

    @Override protected void onPause() {
        handler.removeCallbacks(browserMotiWatcher);
        for (WebView w : tabs) { try { w.evaluateJavascript("document.querySelectorAll('video').forEach(v=>{try{v.pause();}catch(e){}});", null); } catch (Throwable ignored) {} }
        super.onPause();
        saveSessionSnapshot();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(browserMotiWatcher);
        try { unregisterReceiver(stopReceiver); } catch (Exception ignored) {}
        if (djAnimator != null) djAnimator.cancel();
        saveSessionSnapshot();
        for (WebView w : tabs) { try { w.destroy(); } catch (Exception ignored) {} }
        tabs.clear();
        if (secondaryWeb != null) { try { secondaryWeb.destroy(); } catch (Exception ignored) {} }
        super.onDestroy();
    }

    private class B40Bridge {
        @JavascriptInterface public void onUserAction(final String kind) {
            if (kind == null) return;
            runOnUiThread(() -> {
                if (floatingOrb == null || !ConfigStore.isAiCatAgentEnabled(BrowserActivity.this) || isFinishing() || isDestroyed()) return;
                try {
                    String note = "✨ Great move!";
                    if ("LIKE".equals(kind)) note = "❤️ Liked! 🔥";
                    else if ("COMMENT".equals(kind)) note = "💬 Commenting! ✨";
                    else if ("RETWEET".equals(kind)) note = "🔁 Reposted! ⚡";
                    else if ("BOOKMARK".equals(kind)) note = "🔖 Saved! 💎";
                    else if ("POST".equals(kind)) note = "🚀 Posted! 💰";
                    floatingOrb.invalidate();
                    floatingOrb.animate().scaleX(1.22f).scaleY(1.22f).rotation(10f).setDuration(90)
                        .withEndAction(() -> floatingOrb.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(110).start()).start();
                    if (catReactionBubble == null && rootFrame != null) {
                        catReactionBubble = new TextView(BrowserActivity.this);
                        catReactionBubble.setTextColor(Color.parseColor("#00F5D4"));
                        catReactionBubble.setTextSize(10f);
                        catReactionBubble.setTypeface(null, Typeface.BOLD);
                        catReactionBubble.setPadding(dp(8), dp(3), dp(8), dp(3));
                        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                        bg.setColor(Color.parseColor("#D90F172A")); bg.setCornerRadius(dp(10));
                        bg.setStroke(dp(1), Color.parseColor("#00F5D4"));
                        catReactionBubble.setBackground(bg); catReactionBubble.setClickable(false); catReactionBubble.setFocusable(false);
                        catReactionBubble.setElevation(14f * getResources().getDisplayMetrics().density);
                        rootFrame.addView(catReactionBubble, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));
                    }
                    if (catReactionBubble != null) {
                        catReactionBubble.setText(note);
                        catReactionBubble.setX(Math.max(dp(8), Math.min(rootFrame.getWidth() - dp(130), floatingOrb.getX() - dp(40))));
                        catReactionBubble.setY(Math.max(dp(56), floatingOrb.getY() - dp(30)));
                        catReactionBubble.setAlpha(0.98f); catReactionBubble.setVisibility(View.VISIBLE);
                        catReactionBubble.animate().cancel();
                        catReactionBubble.animate().alpha(0f).setStartDelay(1350L).setDuration(300L).start();
                    }
                } catch (Throwable ignored) {}
            });
        }
        @JavascriptInterface public void resolveTweetMedia(final String tid) {
            if (tid == null || !tid.matches("\\d{10,22}")) return;
            new Thread(() -> {
                java.util.LinkedHashSet<String> found = new java.util.LinkedHashSet<>();
                String[] apis = {
                    "https://api.fxtwitter.com/i/status/" + tid,
                    "https://api.vxtwitter.com/Twitter/status/" + tid
                };
                for (String api : apis) {
                    try {
                        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(api).openConnection();
                        c.setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; AntiV2Media/2.6)");
                        c.setConnectTimeout(4500); c.setReadTimeout(4500);
                        if (c.getResponseCode() == 200) {
                            BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                            StringBuilder sb = new StringBuilder(); String l;
                            while ((l = br.readLine()) != null) sb.append(l);
                            br.close();
                            String body = sb.toString().replace("\\/", "/");
                            java.util.regex.Matcher m = java.util.regex.Pattern.compile("https://video\\.twimg\\.com[^\"'\\s\\\\]+\\.mp4[^\"'\\s\\\\]*").matcher(body);
                            while (m.find()) {
                                String u = m.group(0);
                                if (!u.contains("init.mp4") && !u.contains("mp4a")) found.add(u);
                            }
                            if (!found.isEmpty()) break;
                        }
                    } catch (Throwable ignored) {}
                }
                final org.json.JSONArray arr = new org.json.JSONArray();
                for (String u : found) arr.put(u);
                runOnUiThread(() -> {
                    WebView cw = curWeb();
                    if (cw != null && !isFinishing()) {
                        cw.evaluateJavascript("if(window.__b40Sniff)window.__b40Sniff.openSheet(" + arr.toString() + ",'Video (Verified)');", null);
                    }
                });
            }).start();
        }
        @JavascriptInterface public boolean isMediaGrabberEnabled() {
            return profile != null && profile.optBoolean("media_grabber_on", false);
        }
        @JavascriptInterface public String getFreshPersonaJson() {
            try {
                JSONObject p = OfflineSpintaxEngine.buildPersonaBySeed(getApplicationContext(), Math.abs(System.nanoTime()));
                String cBio = ConfigStore.getCustomBio(getApplicationContext()).trim();
                String cLoc = ConfigStore.getCustomLocation(getApplicationContext()).trim();
                if (!cBio.isEmpty()) p.put("bio", cBio);
                if (!cLoc.isEmpty()) p.put("city", cLoc);
                return p.toString();
            } catch (Exception e) { return "{}"; }
        }
        @JavascriptInterface public String getGeneratedAvatarBase64() {
            try {
                long sd = AnimeAvatarGenerator.nextGuaranteedUniqueSeed();
                int tpl = ConfigStore.isAvatarTemplateLocked(getApplicationContext()) ? ConfigStore.getAvatarTemplateIdx(getApplicationContext()) : (int)(sd % 50L);
                Bitmap b = AnimeAvatarGenerator.generateStudioMedia(sd, tpl, 0, profile != null ? profile.optString("name", "X") : "X");
                String b64 = AnimeAvatarGenerator.bitmapToBase64Jpeg(b);
                b.recycle();
                return b64;
            } catch (Throwable e) { return ""; }
        }
        @JavascriptInterface public boolean isAutoPersonaFillEnabled() {
            return ConfigStore.isAutoPersonaFillEnabled(getApplicationContext());
        }
        @JavascriptInterface public void savePersonaCreds(String fullName, String user, String pass, String bio) {
            handler.post(() -> {
                if (activeLoadedPid.isEmpty()) return;
                try {
                    JSONObject upd = new JSONObject();
                    if (user != null && !user.trim().isEmpty()) {
                        String cu = user.trim().replace("@", "");
                        upd.put("x_user", cu);
                        if (profile != null) profile.put("x_user", cu);
                    }
                    if (pass != null && !pass.trim().isEmpty()) {
                        upd.put("x_pass", pass.trim());
                        if (profile != null) profile.put("x_pass", pass.trim());
                    }
                    if (fullName != null && !fullName.trim().isEmpty()) {
                        upd.put("name", fullName.trim());
                        if (profile != null) profile.put("name", fullName.trim());
                    }
                    if (bio != null && !bio.trim().isEmpty()) upd.put("note", "Bio: " + bio.trim());
                    ProfileDatabase.updateProfileFields(getApplicationContext(), activeLoadedPid, upd);
                    HapticEngine.play(BrowserActivity.this, HapticEngine.PATTERN_EDIT_SAVE);
                    Toast.makeText(BrowserActivity.this, "✅ পারসোনা প্রোফাইলে অটো সেভ হয়েছে (@" + (user == null ? "" : user) + ")", Toast.LENGTH_SHORT).show();
                } catch (Exception ignored) {}
            });
        }
        @JavascriptInterface public void onUserDetected(String u) {
            if (u == null || u.trim().isEmpty() || !sessionRestored || activeLoadedPid.isEmpty()) return;
            final String clean = u.trim().replace("@", "");
            final String pidSnap = activeLoadedPid;
            new Thread(() -> {
                String liveCheck = AccountCheckerEngine.checkPublicUserSafe(clean);
                final String nextSt = "SUSPENDED".equals(liveCheck) ? "SUSPENDED" : "LIVE";
                try {
                    JSONObject upd = new JSONObject().put("x_user", clean).put("x_status", nextSt);
                    if (profile != null && pidSnap.equals(profile.optString("id"))) {
                        profile.put("x_user", clean);
                        profile.put("x_status", nextSt);
                        if (profile.optString("name", "").startsWith("ANTI-V2")) {
                            profile.put("name", "@" + clean);
                            upd.put("name", "@" + clean);
                        }
                    }
                    ProfileDatabase.updateProfileFields(getApplicationContext(), pidSnap, upd);
                    runOnUiThread(() -> {
                        int _ser2 = profile != null ? profile.optInt("serial", getSlotNumber()) : getSlotNumber();
                        setTaskDescription(new ActivityManager.TaskDescription(_ser2 + " @" + clean));
                        if ("SUSPENDED".equals(nextSt)) {
                            showStrictDeadWarningDialog(clean);
                        } else {
                            long nowMs = System.currentTimeMillis();
                            if (nowMs - lastLiveToastMs >= 30L * 60L * 1000L) {
                                lastLiveToastMs = nowMs;
                                Toast.makeText(BrowserActivity.this, "✅ স্ট্যাটাস আপডেট (৩০ মি.): @" + clean + " LIVE", Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                } catch (Exception ignored) {}
            }).start();
        }
        @JavascriptInterface public void onAccountSuspended() {
            if (!sessionRestored || activeLoadedPid.isEmpty()) return;
            final String uCheck = profile != null ? profile.optString("x_user", "") : "";
            new Thread(() -> {
                String verify = uCheck.isEmpty() ? "SUSPENDED" : AccountCheckerEngine.checkPublicUserSafe(uCheck);
                if (!"LIVE".equals(verify)) {
                    try { if (profile != null) profile.put("x_status", "SUSPENDED"); } catch (Exception ignored) {}
                    ProfileDatabase.updateProfileField(getApplicationContext(), activeLoadedPid, "x_status", "SUSPENDED");
                    runOnUiThread(() -> showStrictDeadWarningDialog(uCheck));
                }
            }).start();
        }
        @JavascriptInterface public void onAccountLiveRecovered(String u) {
            if (!sessionRestored || activeLoadedPid.isEmpty()) return;
            String prev = profile != null ? profile.optString("x_status", "") : "";
            try {
                JSONObject upd = new JSONObject().put("x_status", "LIVE");
                if (u != null && !u.isEmpty()) upd.put("x_user", u);
                if (profile != null) {
                    profile.put("x_status", "LIVE");
                    if (u != null && !u.isEmpty()) profile.put("x_user", u);
                }
                ProfileDatabase.updateProfileFields(getApplicationContext(), activeLoadedPid, upd);
            } catch (Exception ignored) {}
            if ("SUSPENDED".equals(prev) || "DEAD".equals(prev)) {
                runOnUiThread(() -> {
                    HapticEngine.play(BrowserActivity.this, HapticEngine.PATTERN_EDIT_SAVE);
                    Toast.makeText(BrowserActivity.this, "🎉 সুখবর! অ্যাকাউন্ট আবার LIVE হয়েছে ✓", Toast.LENGTH_LONG).show();
                });
            }
        }
        @JavascriptInterface public void awardPoints(int pts, String label) {
            final String msg = DailyPointsEngine.award(getApplicationContext(), pts, label);
            runOnUiThread(() -> {
                HapticEngine.play(BrowserActivity.this, HapticEngine.PATTERN_FUNNY);
                Toast.makeText(BrowserActivity.this, msg, Toast.LENGTH_SHORT).show();
            });
        }
        @JavascriptInterface public void openInNewTab(String u) {
            if (u != null && u.startsWith("http")) {
                runOnUiThread(() -> {
                    HapticEngine.play(BrowserActivity.this, HapticEngine.PATTERN_TAP);
                    createNewTab("Media", u, true);
                });
            }
        }
        @JavascriptInterface public void downloadUrl(String u) {
            if (u != null && u.startsWith("http")) runOnUiThread(() -> triggerDownload(u, "video/mp4"));
        }
        @JavascriptInterface public void copyText(String lbl, String txt) {
            runOnUiThread(() -> copyClip(lbl, txt));
        }
    }
}
