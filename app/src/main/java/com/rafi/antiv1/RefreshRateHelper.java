package com.rafi.antiv1;

import android.app.Activity;
import android.os.Build;
import android.view.Display;
import android.view.Window;
import android.view.WindowManager;

public class RefreshRateHelper {
    public static int forceMaxRefreshRate(Activity act) {
        int bestHz = 60;
        if (act == null) return bestHz;
        try {
            Window w = act.getWindow();
            if (w == null) return bestHz;
            w.setFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
            if (Build.VERSION.SDK_INT >= 23) {
                Display d = (Build.VERSION.SDK_INT >= 30) ? act.getDisplay() : act.getWindowManager().getDefaultDisplay();
                if (d != null) {
                    Display.Mode[] modes = d.getSupportedModes();
                    Display.Mode best = d.getMode();
                    for (Display.Mode m : modes) {
                        if (m.getRefreshRate() > best.getRefreshRate()) best = m;
                    }
                    WindowManager.LayoutParams lp = w.getAttributes();
                    lp.preferredDisplayModeId = best.getModeId();
                    lp.preferredRefreshRate = Math.max(120.0f, best.getRefreshRate());
                    w.setAttributes(lp);
                    bestHz = Math.round(best.getRefreshRate());
                }
            }
        } catch (Throwable ignored) {}
        return bestHz;
    }
}
