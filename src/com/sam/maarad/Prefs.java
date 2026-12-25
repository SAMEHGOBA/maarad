package com.sam.maarad;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** All of the app's settings live here. Nothing hidden, nothing locked. */
public final class Prefs {
    private static final String NAME = "maarad";

    /** Set when a setting changed that the grid should pick up on the next resume. */
    public static volatile boolean needReload = false;

    private Prefs() { }

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    /** Screen brightness used while a picture is on screen: 0.2 - 1.0. */
    public static float brightness(Context c) {
        float v = sp(c).getFloat("brightness", 0.95f);
        if (v < 0.2f) v = 0.2f;
        if (v > 1f) v = 1f;
        return v;
    }

    public static void setBrightness(Context c, float v) {
        sp(c).edit().putFloat("brightness", v).apply();
    }

    public static boolean restoreBrightness(Context c) {
        return sp(c).getBoolean("restore_brightness", true);
    }

    public static void setRestoreBrightness(Context c, boolean v) {
        sp(c).edit().putBoolean("restore_brightness", v).apply();
    }

    public static int columns(Context c) {
        int v = sp(c).getInt("columns", 3);
        if (v < 2) v = 2;
        if (v > 5) v = 5;
        return v;
    }

    public static void setColumns(Context c, int v) {
        sp(c).edit().putInt("columns", v).apply();
    }

    /** 0 = newest first, 1 = oldest first, 2 = by name. */
    public static int sort(Context c) {
        return sp(c).getInt("sort", 0);
    }

    public static void setSort(Context c, int v) {
        sp(c).edit().putInt("sort", v).apply();
    }

    public static boolean showHidden(Context c) {
        return sp(c).getBoolean("hidden", true);
    }

    public static void setShowHidden(Context c, boolean v) {
        sp(c).edit().putBoolean("hidden", v).apply();
    }

    public static boolean subfolders(Context c) {
        return sp(c).getBoolean("subfolders", true);
    }

    public static void setSubfolders(Context c, boolean v) {
        sp(c).edit().putBoolean("subfolders", v).apply();
    }

    public static int jpgQuality(Context c) {
        int v = sp(c).getInt("quality", 92);
        if (v < 40) v = 40;
        if (v > 100) v = 100;
        return v;
    }

    public static void setJpgQuality(Context c, int v) {
        sp(c).edit().putInt("quality", v).apply();
    }

    public static List<String> folders(Context c) {
        List<String> out = new ArrayList<String>();
        String raw = sp(c).getString("folders", "");
        if (raw == null || raw.length() == 0) return out;
        String[] parts = raw.split("\n");
        for (String p : parts) {
            if (p != null && p.trim().length() > 0) out.add(p.trim());
        }
        return out;
    }

    public static void addFolder(Context c, String uri) {
        List<String> list = folders(c);
        if (list.contains(uri)) return;
        list.add(uri);
        save(c, list);
    }

    public static void removeFolder(Context c, String uri) {
        List<String> list = folders(c);
        list.remove(uri);
        save(c, list);
    }

    private static void save(Context c, List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(list.get(i));
        }
        sp(c).edit().putString("folders", sb.toString()).apply();
    }

    /** "media" for every picture on the phone, or a tree uri for one chosen folder. */
    public static String source(Context c) {
        String s = sp(c).getString("source", "media");
        return s == null || s.length() == 0 ? "media" : s;
    }

    public static void setSource(Context c, String s) {
        sp(c).edit().putString("source", s).apply();
    }
}
