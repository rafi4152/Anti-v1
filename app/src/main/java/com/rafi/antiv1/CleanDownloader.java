package com.rafi.antiv1;

import android.app.DownloadManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.webkit.CookieManager;
import android.webkit.URLUtil;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class CleanDownloader {
    private static final String CH_ID = "antiv1_dl_ch";

    private static File resolveDownloadDir() {
        File dl = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Anti_V1");
        if (!dl.exists()) dl.mkdirs();
        return dl;
    }

    private static void notifyUser(Context c, int id, String title, String msg, boolean ongoing) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel(CH_ID, "Anti V1 Downloads", NotificationManager.IMPORTANCE_HIGH));
            Notification.Builder b = (Build.VERSION.SDK_INT >= 26) ? new Notification.Builder(c, CH_ID) : new Notification.Builder(c);
            b.setSmallIcon(android.R.drawable.stat_sys_download_done)
             .setContentTitle(title).setContentText(msg).setOngoing(ongoing).setAutoCancel(!ongoing);
            nm.notify(id, b.build());
        } catch (Throwable ignored) {}
    }

    private static HttpURLConnection openWithRedirects(String urlStr, String ua) throws Exception {
        String cur = urlStr;
        for (int hops = 0; hops < 6; hops++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(cur).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(18000);
            conn.setReadTimeout(45000);
            conn.setRequestProperty("User-Agent", (ua != null && !ua.isEmpty()) ? ua : FingerprintMatrixEngine.generateValidatedMobileUA());
            conn.setRequestProperty("Accept", "*/*");
            conn.setRequestProperty("Referer", "https://x.com/");
            conn.setRequestProperty("Origin", "https://x.com");
            String ck = CookieManager.getInstance().getCookie(cur);
            if (ck != null && !ck.isEmpty()) conn.setRequestProperty("Cookie", ck);
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) break;
                cur = loc.startsWith("http") ? loc : new URL(new URL(cur), loc).toString();
                continue;
            }
            return conn;
        }
        return (HttpURLConnection) new URL(cur).openConnection();
    }

    private static void fallbackSystemDownloadManager(Context c, String urlStr, String fileName, String ua) {
        try {
            DownloadManager dm = (DownloadManager) c.getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm == null) return;
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(urlStr));
            req.setTitle(fileName);
            req.setDescription("Anti V1 Download");
            req.addRequestHeader("Referer", "https://x.com/");
            req.addRequestHeader("User-Agent", (ua != null && !ua.isEmpty()) ? ua : FingerprintMatrixEngine.generateValidatedMobileUA());
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Anti_V1/" + fileName);
            dm.enqueue(req);
        } catch (Throwable ignored) {}
    }

    public static String startCleanDownload(final Context c, final String urlStr, final String mime, final String ua) {
        if (urlStr == null || !urlStr.startsWith("http")) return "⚠️ ভুল ডাউনলোড লিংক!";
        String low = urlStr.toLowerCase();
        final boolean isMp4 = low.contains(".mp4") || low.contains(".webm") || low.contains("video.twimg.com");
        final boolean isImg = !isMp4 && (low.contains(".jpg") || low.contains(".jpeg") || low.contains(".png") || low.contains(".webp") || low.contains("pbs.twimg.com"));
        String fn = URLUtil.guessFileName(urlStr, null, isMp4 ? "video/mp4" : (isImg ? "image/jpeg" : mime));
        if (isMp4 && !fn.toLowerCase().endsWith(".mp4")) fn = "AntiV1_Video_" + System.currentTimeMillis() + ".mp4";
        if (isImg && !fn.toLowerCase().endsWith(".jpg") && !fn.toLowerCase().endsWith(".png")) fn = "AntiV1_Image_" + System.currentTimeMillis() + ".jpg";
        final String safeName = fn.replaceAll("[^a-zA-Z0-9._-]", "_");
        final int nid = (int) (System.currentTimeMillis() % 100000);

        notifyUser(c, nid, "📥 ডাউনলোড হচ্ছে (Download/Anti_V1)", safeName, true);
        DailyPointsEngine.award(c, 10, "Media Download");

        new Thread(() -> {
            try {
                File dir = resolveDownloadDir();
                File out = new File(dir, safeName);
                HttpURLConnection conn = openWithRedirects(urlStr, ua);
                int code = conn.getResponseCode();
                if (code >= 400) {
                    conn.disconnect();
                    fallbackSystemDownloadManager(c, urlStr, safeName, ua);
                    notifyUser(c, nid, "📥 System DownloadManager-এ পাঠানো হয়েছে", safeName, false);
                    return;
                }

                InputStream is = new BufferedInputStream(conn.getInputStream(), 65536);
                long totalWritten = 0;
                if (isImg) {
                    Bitmap bmp = BitmapFactory.decodeStream(is); is.close();
                    if (bmp != null) {
                        FileOutputStream fos = new FileOutputStream(out);
                        bmp.compress(Bitmap.CompressFormat.JPEG, 95, fos);
                        fos.flush(); fos.close(); bmp.recycle();
                        totalWritten = out.length();
                    }
                } else {
                    FileOutputStream fos = new FileOutputStream(out);
                    byte[] buf = new byte[65536]; int n;
                    while ((n = is.read(buf)) > 0) {
                        fos.write(buf, 0, n);
                        totalWritten += n;
                    }
                    is.close();
                    fos.flush(); fos.close();
                }

                if (totalWritten < 512) {
                    if (out.exists()) out.delete();
                    fallbackSystemDownloadManager(c, urlStr, safeName, ua);
                    notifyUser(c, nid, "📥 DownloadManager ব্যাকআপে চালু", safeName, false);
                    return;
                }

                MediaScannerConnection.scanFile(c, new String[]{ out.getAbsolutePath() }, new String[]{ isMp4 ? "video/mp4" : "image/jpeg" }, null);
                notifyUser(c, nid, "✅ সেভ সম্পন্ন (Download/Anti_V1)", safeName + " (" + (totalWritten / 1024) + " KB)", false);
            } catch (Exception e) {
                fallbackSystemDownloadManager(c, urlStr, safeName, ua);
                notifyUser(c, nid, "📥 DownloadManager ব্যাকআপে চালু", safeName, false);
            }
        }).start();
        return "📥 Download/Anti_V1 ফোল্ডারে সেভ হচ্ছে: " + safeName;
    }
}
