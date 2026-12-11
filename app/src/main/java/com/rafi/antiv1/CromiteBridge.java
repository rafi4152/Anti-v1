package com.rafi.antiv1;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.webkit.WebView;
import androidx.browser.customtabs.CustomTabsIntent;

public class CromiteBridge {
    public static final String PKG_CROMITE = "org.cromite.cromite";
    public static final String PKG_CROMITE_WV = "org.cromite.webview";
    public static final String OFFICIAL_RELEASES = "https://github.com/uazo/cromite/releases";

    public static boolean isCromiteBrowserInstalled(Context c) { return isPkg(c, PKG_CROMITE); }
    public static boolean isCromiteWebViewInstalled(Context c) { return isPkg(c, PKG_CROMITE_WV); }

    private static boolean isPkg(Context c, String pkg) {
        try { c.getPackageManager().getPackageInfo(pkg, 0); return true; }
        catch (Exception e) { return false; }
    }

    public static String getActiveWebViewEngineInfo(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                PackageInfo pi = WebView.getCurrentWebViewPackage();
                if (pi != null) {
                    boolean cr = pi.packageName != null && pi.packageName.toLowerCase().contains("cromite");
                    return (cr ? "🛡️ CROMITE WEBVIEW ACTIVE: " : "⚡ Hardened Chromium: ") + pi.packageName + " (" + pi.versionName + ")";
                }
            }
        } catch (Throwable ignored) {}
        return "⚡ Hardened Isolated Chromium Core";
    }

    public static boolean openInCromiteCustomTab(Context c, String url) {
        if (!isCromiteBrowserInstalled(c)) return false;
        try {
            CustomTabsIntent cti = new CustomTabsIntent.Builder().setShowTitle(true).build();
            cti.intent.setPackage(PKG_CROMITE);
            cti.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            cti.launchUrl(c, Uri.parse(url == null || url.isEmpty() ? "https://x.com/home" : url));
            return true;
        } catch (Exception e) { return false; }
    }
}
