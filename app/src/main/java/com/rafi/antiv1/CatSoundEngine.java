package com.rafi.antiv1;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;

public class CatSoundEngine {
    public static final String[] CAT_FACES = new String[]{"😸", "😻", "😹", "😼", "🙀", "🐱", "😺"};
    private static int faceIdx = 0;
    private static long lastPlayMs = 0L;

    public static String nextFace() {
        faceIdx = (faceIdx + 1) % CAT_FACES.length;
        return CAT_FACES[faceIdx];
    }

    public static String currentFace() {
        return CAT_FACES[faceIdx % CAT_FACES.length];
    }

    // Plays a gentle, 20%-softer synthesized cat "Meow~" PCM sweep (non-blocking)
    public static void playSoftMeow(final Context c) {
        if (c == null || !ConfigStore.isAudioEnabled(c)) return;
        int eq = ConfigStore.getMeowVolEq(c); // -50..150, default 35 (subtle)
        final float norm = Math.max(0f, Math.min(1f, (eq + 50f) / 200f));
        if (norm <= 0.03f) return;

        long now = System.currentTimeMillis();
        if (now - lastPlayMs < 260L) return;
        lastPlayMs = now;

        new Thread(() -> {
            AudioTrack track = null;
            try {
                final int sampleRate = 22050;
                final int durMs = 260;
                final int numSamples = (sampleRate * durMs) / 1000;
                short[] pcm = new short[numSamples];
                double phase = 0.0;
                // Keep amplitude 20% quieter & soft (max ~5200 out of 32767)
                double peak = 5200.0 * norm;
                for (int i = 0; i < numSamples; i++) {
                    double t = (double) i / numSamples;
                    // Classic cute cat meow contour: rise 560Hz -> 940Hz -> fall 460Hz
                    double freq = (t < 0.30)
                        ? (560.0 + (t / 0.30) * 380.0)
                        : (940.0 - ((t - 0.30) / 0.70) * 480.0);
                    double env = (t < 0.12) ? (t / 0.12) : Math.pow(1.0 - t, 0.85);
                    phase += (2.0 * Math.PI * freq) / sampleRate;
                    double wave = 0.72 * Math.sin(phase) + 0.28 * Math.sin(phase * 2.0);
                    pcm[i] = (short) (wave * env * peak);
                }

                int bufBytes = numSamples * 2;
                if (Build.VERSION.SDK_INT >= 23) {
                    track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                        .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                        .setBufferSizeInBytes(bufBytes)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build();
                } else {
                    track = new AudioTrack(AudioManager.STREAM_MUSIC, sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        bufBytes, AudioTrack.MODE_STATIC);
                }
                track.write(pcm, 0, pcm.length);
                track.play();
                Thread.sleep(durMs + 60);
            } catch (Throwable ignored) {
            } finally {
                if (track != null) {
                    try { track.stop(); track.release(); } catch (Throwable ignored) {}
                }
            }
        }).start();
    }
}
