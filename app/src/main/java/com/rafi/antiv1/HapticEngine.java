package com.rafi.antiv1;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.HapticFeedbackConstants;
import android.view.View;

public class HapticEngine {
    public static final int PATTERN_TAP = 1;
    public static final int PATTERN_EDIT_SAVE = 2;
    public static final int PATTERN_DELETE_WIPE = 3;
    public static final int PATTERN_SUSPENDED = 4;
    public static final int PATTERN_FUNNY = 5;
    public static final int PATTERN_MORPH = 6;

    private static long lastAudioMs = 0L;

    private static Vibrator getVibrator(Context c) {
        if (c == null) return null;
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager vm = (VibratorManager) c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) return vm.getDefaultVibrator();
            }
            return (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void playSoftAudioTone(Context c, int pattern) {
        if (c == null || !ConfigStore.isAudioEnabled(c)) return;
        int vol = ConfigStore.getAudioVolumePct(c);
        if (vol <= 0) return;
        long now = System.currentTimeMillis();
        if (now - lastAudioMs < 85L) return;
        lastAudioMs = now;
        try {
            final int toneType;
            final int dur;
            if (pattern == PATTERN_EDIT_SAVE || pattern == PATTERN_FUNNY) { toneType = ToneGenerator.TONE_PROP_ACK; dur = 45; }
            else if (pattern == PATTERN_DELETE_WIPE || pattern == PATTERN_SUSPENDED) { toneType = ToneGenerator.TONE_PROP_NACK; dur = 65; }
            else if (pattern == PATTERN_MORPH) { toneType = ToneGenerator.TONE_PROP_BEEP2; dur = 50; }
            else { toneType = ToneGenerator.TONE_PROP_BEEP; dur = 24; }
            final int safeVol = Math.max(10, Math.min(85, vol));
            new Thread(() -> {
                try {
                    ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_MUSIC, safeVol);
                    tg.startTone(toneType, dur);
                    Thread.sleep(dur + 40);
                    tg.release();
                } catch (Throwable ignored) {}
            }).start();
        } catch (Throwable ignored) {}
    }

    public static void play(Context c, int pattern) {
        play(c, null, pattern);
    }

    public static void play(Context c, View anchorView, int pattern) {
        playSoftAudioTone(c, pattern);
        if (c != null && !ConfigStore.isHapticEnabled(c)) return;
        int strength = (c != null) ? ConfigStore.getHapticStrengthPct(c) : 85;
        if (strength <= 0) return;

        if (anchorView != null) {
            try {
                anchorView.performHapticFeedback(
                    pattern == PATTERN_DELETE_WIPE || pattern == PATTERN_SUSPENDED
                        ? HapticFeedbackConstants.LONG_PRESS
                        : HapticFeedbackConstants.VIRTUAL_KEY,
                    HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
                );
            } catch (Throwable ignored) {}
        }
        Vibrator v = getVibrator(c);
        if (v == null || !v.hasVibrator()) return;

        int amp = Math.max(80, Math.min(255, Math.round(255f * (strength / 100f))));
        long[] timings;
        int[] amps;
        switch (pattern) {
            case PATTERN_EDIT_SAVE:
                timings = new long[]{0, 45, 45, 75};
                amps = new int[]{0, amp, 0, amp};
                break;
            case PATTERN_DELETE_WIPE:
                timings = new long[]{0, 90, 50, 120};
                amps = new int[]{0, amp, 0, amp};
                break;
            case PATTERN_SUSPENDED:
                timings = new long[]{0, 150, 70, 180};
                amps = new int[]{0, amp, 0, amp};
                break;
            case PATTERN_FUNNY:
                timings = new long[]{0, 40, 35, 45, 35, 85};
                amps = new int[]{0, amp, 0, amp, 0, amp};
                break;
            case PATTERN_MORPH:
                timings = new long[]{0, 50, 35, 90};
                amps = new int[]{0, amp, 0, amp};
                break;
            default:
                timings = new long[]{0, 38};
                amps = new int[]{0, amp};
                break;
        }

        try {
            if (Build.VERSION.SDK_INT >= 26) {
                AudioAttributes aa = new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build();
                if (v.hasAmplitudeControl()) {
                    v.vibrate(VibrationEffect.createWaveform(timings, amps, -1), aa);
                } else {
                    v.vibrate(VibrationEffect.createWaveform(timings, -1), aa);
                }
            } else {
                v.vibrate(timings, -1);
            }
        } catch (Throwable ignored) {}
    }
}
