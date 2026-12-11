package com.rafi.antiv1;

import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class BackupZipManager {

    public static File exportFullZipBackup(Context c) throws Exception {
        File outDir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Anti_V2_Backups");
        if (!outDir.exists()) outDir.mkdirs();
        File zipFile = new File(outDir, "Anti_V2_Full_Backup_" + System.currentTimeMillis() + ".zip");
        File dbRoot = ProfileDatabase.getDbRoot(c);
        ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile));
        zipDirRecursive(dbRoot, "", zos);
        zos.flush();
        zos.close();
        return zipFile;
    }

    private static void zipDirRecursive(File folder, String prefix, ZipOutputStream zos) throws Exception {
        File[] files = folder.listFiles();
        if (files == null) return;
        byte[] buf = new byte[16384];
        for (File f : files) {
            if (f.getName().endsWith(".tmp")) continue;
            String entryName = prefix.isEmpty() ? f.getName() : (prefix + "/" + f.getName());
            if (f.isDirectory()) {
                zipDirRecursive(f, entryName, zos);
            } else {
                zos.putNextEntry(new ZipEntry(entryName));
                FileInputStream fis = new FileInputStream(f);
                int n;
                while ((n = fis.read(buf)) > 0) zos.write(buf, 0, n);
                fis.close();
                zos.closeEntry();
            }
        }
    }

    public static int restoreFromZipUri(Context c, Uri uri) throws Exception {
        File dbRoot = ProfileDatabase.getDbRoot(c);
        InputStream is = c.getContentResolver().openInputStream(uri);
        if (is == null) return 0;
        ZipInputStream zis = new ZipInputStream(new BufferedInputStream(is));
        ZipEntry ze;
        int restoredFiles = 0;
        byte[] buf = new byte[16384];
        String canonicalRoot = dbRoot.getCanonicalPath();
        while ((ze = zis.getNextEntry()) != null) {
            String name = ze.getName();
            if (name == null || name.contains("..")) continue;
            File out = new File(dbRoot, name);
            if (!out.getCanonicalPath().startsWith(canonicalRoot)) continue;
            if (ze.isDirectory()) {
                out.mkdirs();
            } else {
                File p = out.getParentFile();
                if (p != null && !p.exists()) p.mkdirs();
                FileOutputStream fos = new FileOutputStream(out);
                int n;
                while ((n = zis.read(buf)) > 0) fos.write(buf, 0, n);
                fos.flush();
                fos.close();
                restoredFiles++;
            }
            zis.closeEntry();
        }
        zis.close();
        return restoredFiles;
    }
}
