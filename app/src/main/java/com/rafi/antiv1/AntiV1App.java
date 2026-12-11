package com.rafi.antiv1;

import android.app.Application;
import android.os.Build;
import android.webkit.WebView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

public class AntiV1App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                String proc = Application.getProcessName();
                if (proc != null && proc.contains(":")) {
                    String suffix = proc.substring(proc.lastIndexOf(':') + 1).replaceAll("[^a-zA-Z0-9_]", "_");
                    if (!suffix.isEmpty()) WebView.setDataDirectorySuffix("antiv2_" + suffix);
                }
            } catch (Throwable ignored) {}
        }

        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, ex) -> {
            try {
                File logFile = new File(ProfileDatabase.getDbRoot(getApplicationContext()), "icu_crash_log.txt");
                StringWriter sw = new StringWriter();
                ex.printStackTrace(new PrintWriter(sw));
                String raw = sw.toString();
                String entry = "=== CRASH " + ProfileDatabase.bdTime() + " [" + thread.getName() + "] ===\n"
                    + raw.substring(0, Math.min(2500, raw.length())) + "\n\n";
                FileOutputStream fos = new FileOutputStream(logFile, true);
                fos.write(entry.getBytes("UTF-8"));
                fos.close();
            } catch (Throwable ignored) {}
            if (prev != null) prev.uncaughtException(thread, ex);
        });
    }
}
