package com.sam.maarad;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Looks at the public GitHub release feed for this app and installs a newer build. */
public final class Updater {

    public interface Cb {
        void onState(String state, String version, long size);
    }

    private static final String API = "https://api.github.com/repos/SAMEHGOBA/maarad/releases/latest";
    private static final String PREFS = "maarad_upd";

    private static String lastUrl = "";
    private static String lastVer = "";
    private static String lastSha = "";
    private static long lastSize = 0;
    private static boolean busy = false;
    private static boolean downloaded = false;
    private static boolean awaitingPerm = false;
    private static Cb cb;
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private Updater() { }

    private static void emit(final String state, final String version, final long size) {
        final Cb c = cb;
        if (c == null) return;
        UI.post(new Runnable() {
            public void run() {
                try { c.onState(state, version, size); } catch (Throwable t) { }
            }
        });
    }

    static int code(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    static String vname(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }

    static int cmp(String a, String b) {
        String[] x = a.split("[^0-9]+");
        String[] y = b.split("[^0-9]+");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int p = i < x.length && x[i].length() > 0 ? Integer.parseInt(x[i]) : 0;
            int q = i < y.length && y[i].length() > 0 ? Integer.parseInt(y[i]) : 0;
            if (p != q) return p > q ? 1 : -1;
        }
        return 0;
    }

    public static void check(final Context ctx, final boolean manual, Cb callback) {
        cb = callback;
        final SharedPreferences sp = ctx.getSharedPreferences(PREFS, 0);
        long last = sp.getLong("last", 0);
        if (!manual && System.currentTimeMillis() - last < 24L * 3600L * 1000L) return;
        new Thread(new Runnable() {
            public void run() {
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(API).openConnection();
                    c.setConnectTimeout(9000);
                    c.setReadTimeout(9000);
                    c.setRequestProperty("User-Agent", "maarad-android");
                    c.setRequestProperty("Accept", "application/vnd.github+json");
                    if (c.getResponseCode() != 200) {
                        if (manual) emit("error", "", 0);
                        return;
                    }
                    StringBuilder sb = new StringBuilder();
                    BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                    r.close();
                    JSONObject o = new JSONObject(sb.toString());
                    String tag = o.optString("tag_name", "");
                    String body = o.optString("body", "");
                    String ver = tag.replaceFirst("^[vV]", "").trim();
                    int relCode = 0;
                    Matcher m = Pattern.compile("versionCode\\s*[:=]\\s*([0-9]+)").matcher(body);
                    if (m.find()) {
                        try { relCode = Integer.parseInt(m.group(1)); } catch (Throwable t) { }
                    }
                    String url = "";
                    long size = 0;
                    JSONArray assets = o.optJSONArray("assets");
                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject x = assets.getJSONObject(i);
                            if (x.optString("name", "").toLowerCase().endsWith(".apk")) {
                                url = x.optString("browser_download_url", "");
                                size = x.optLong("size", 0);
                                break;
                            }
                        }
                    }
                    lastSha = "";
                    Matcher ms = Pattern.compile("(?i)sha-?256[^0-9a-f]{0,12}([0-9a-f]{64})").matcher(body);
                    if (ms.find()) lastSha = ms.group(1).toLowerCase();
                    if (url.length() == 0) {
                        if (manual) emit("noasset", ver, 0);
                        return;
                    }
                    boolean newer = relCode > 0 ? relCode > code(ctx) : cmp(ver, vname(ctx)) > 0;
                    sp.edit().putLong("last", System.currentTimeMillis()).apply();
                    if (!newer) {
                        sp.edit().remove("p_url").remove("p_ver").remove("p_sha").remove("p_size").apply();
                        if (manual) emit("current", vname(ctx), 0);
                        return;
                    }
                    lastUrl = url;
                    lastVer = ver;
                    lastSize = size;
                    downloaded = false;
                    sp.edit().putString("p_url", url).putString("p_ver", ver)
                            .putString("p_sha", lastSha).putLong("p_size", size).apply();
                    emit("new", ver, size);
                } catch (Throwable t) {
                    if (manual) emit("error", "", 0);
                } finally {
                    try { if (c != null) c.disconnect(); } catch (Throwable t) { }
                }
            }
        }).start();
    }

    public static void restorePending(Context ctx, Cb callback) {
        cb = callback;
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS, 0);
            String url = sp.getString("p_url", "");
            String ver = sp.getString("p_ver", "");
            long size = sp.getLong("p_size", 0);
            if (url == null || url.length() == 0 || ver == null || ver.length() == 0) return;
            if (cmp(ver, vname(ctx)) <= 0) {
                sp.edit().remove("p_url").remove("p_ver").remove("p_sha").remove("p_size").apply();
                return;
            }
            lastUrl = url;
            lastVer = ver;
            lastSha = sp.getString("p_sha", "");
            lastSize = size;
            downloaded = false;
            emit("new", ver, size);
        } catch (Throwable t) { }
    }

    private static String sha256(File f) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            FileInputStream in = new FileInputStream(f);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            in.close();
            StringBuilder sb = new StringBuilder();
            for (byte x : md.digest()) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static byte[] ownCert(PackageManager pm, String pkg) {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
                if (pi.signingInfo == null) return null;
                android.content.pm.Signature[] sg = pi.signingInfo.getApkContentsSigners();
                return sg != null && sg.length > 0 ? sg[0].toByteArray() : null;
            }
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES);
            return pi.signatures != null && pi.signatures.length > 0 ? pi.signatures[0].toByteArray() : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static byte[] fileCert(PackageManager pm, String path) {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES);
                if (pi == null || pi.signingInfo == null) return null;
                android.content.pm.Signature[] sg = pi.signingInfo.getApkContentsSigners();
                return sg != null && sg.length > 0 ? sg[0].toByteArray() : null;
            }
            PackageInfo pi = pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES);
            if (pi == null || pi.signatures == null || pi.signatures.length == 0) return null;
            return pi.signatures[0].toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    private static String verify(Context c, File f) {
        try {
            PackageManager pm = c.getPackageManager();
            String pkg = c.getPackageName();
            PackageInfo dl = pm.getPackageArchiveInfo(f.getAbsolutePath(), 0);
            if (dl == null || dl.packageName == null || !pkg.equals(dl.packageName)) return "badpkg";
            if (dl.versionCode <= code(c)) return "oldver";
            byte[] a = ownCert(pm, pkg);
            byte[] b = fileCert(pm, f.getAbsolutePath());
            if (a == null || b == null || !java.util.Arrays.equals(a, b)) return "badsig";
            return null;
        } catch (Throwable t) {
            return "badpkg";
        }
    }

    public static void install(final Activity a, Cb callback) {
        cb = callback;
        if (lastUrl.length() == 0) {
            emit("fail", "", 0);
            return;
        }
        if (busy) {
            emit("busy", "", 0);
            return;
        }
        final File f = new File(a.getCacheDir(), ApkProvider.FILE);
        if (downloaded && f.exists() && f.length() > 0) {
            openInstaller(a);
            return;
        }
        busy = true;
        emit("downloading", lastVer, lastSize);
        new Thread(new Runnable() {
            public void run() {
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(lastUrl).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(20000);
                    c.setInstanceFollowRedirects(true);
                    c.setRequestProperty("User-Agent", "maarad-android");
                    if (c.getResponseCode() != 200) throw new IOException("http " + c.getResponseCode());
                    InputStream in = c.getInputStream();
                    FileOutputStream out = new FileOutputStream(f);
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    out.flush();
                    out.close();
                    in.close();
                    downloaded = f.length() > 0;
                } catch (Throwable t) {
                    downloaded = false;
                } finally {
                    try { if (c != null) c.disconnect(); } catch (Throwable t) { }
                    busy = false;
                }
                if (!downloaded) {
                    emit("fail", "", 0);
                    return;
                }
                String bad = null;
                if (lastSize > 0 && f.length() != lastSize) bad = "badhash";
                else if (lastSha.length() == 64 && !lastSha.equalsIgnoreCase(sha256(f))) bad = "badhash";
                if (bad == null) bad = verify(a, f);
                if (bad != null) {
                    try { f.delete(); } catch (Throwable t) { }
                    downloaded = false;
                    emit(bad, "", 0);
                    return;
                }
                UI.post(new Runnable() {
                    public void run() { openInstaller(a); }
                });
            }
        }).start();
    }

    public static void onResume(final Activity a, Cb callback) {
        cb = callback;
        if (!awaitingPerm) return;
        try {
            if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) return;
        } catch (Throwable t) {
            return;
        }
        File f = new File(a.getCacheDir(), ApkProvider.FILE);
        if (!f.exists() || f.length() == 0) {
            awaitingPerm = false;
            return;
        }
        awaitingPerm = false;
        emit("resume", lastVer, lastSize);
        UI.post(new Runnable() {
            public void run() { openInstaller(a); }
        });
    }

    private static void openInstaller(Activity a) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
                boolean opened = false;
                try {
                    Intent s = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName()));
                    s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    a.startActivity(s);
                    opened = true;
                } catch (Throwable t) {
                    try {
                        Intent s2 = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                        s2.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        a.startActivity(s2);
                        opened = true;
                    } catch (Throwable t2) { }
                }
                awaitingPerm = opened;
                emit(opened ? "perm" : "permfail", "", 0);
                return;
            }
            Uri u = Uri.parse("content://" + ApkProvider.AUTHORITY + "/" + ApkProvider.FILE);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(u, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            emit("ready", lastVer, lastSize);
        } catch (Throwable t) {
            emit("fail", "", 0);
        }
    }
}
