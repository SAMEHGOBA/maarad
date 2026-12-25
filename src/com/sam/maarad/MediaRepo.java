package com.sam.maarad;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.provider.OpenableColumns;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Finds the pictures: either everything the phone knows about, or one folder the user picked. */
public final class MediaRepo {

    public static final int MAX_TREE_ITEMS = 8000;
    public static final int MAX_TREE_DEPTH = 6;

    public static class Item {
        public Uri uri;
        public String name = "";
        public String mime = "";
        public long size;
        public long date;
        public int width;
        public int height;
    }

    private MediaRepo() { }

    public static Comparator<Item> comparator(int sort) {
        if (sort == 1) {
            return new Comparator<Item>() {
                public int compare(Item a, Item b) { return a.date < b.date ? -1 : (a.date > b.date ? 1 : 0); }
            };
        }
        if (sort == 2) {
            return new Comparator<Item>() {
                public int compare(Item a, Item b) {
                    return String.CASE_INSENSITIVE_ORDER.compare(a.name == null ? "" : a.name, b.name == null ? "" : b.name);
                }
            };
        }
        return new Comparator<Item>() {
            public int compare(Item a, Item b) { return a.date > b.date ? -1 : (a.date < b.date ? 1 : 0); }
        };
    }

    public static List<Item> fromPhone(Context c, int sort) {
        List<Item> out = new ArrayList<Item>();
        String[] proj = new String[]{
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.MIME_TYPE,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT
        };
        String order = MediaStore.Images.Media.DATE_ADDED + (sort == 1 ? " ASC" : " DESC");
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, proj, null, null, order);
            if (cur != null) {
                int idCol = cur.getColumnIndex(MediaStore.Images.Media._ID);
                int nameCol = cur.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME);
                int mimeCol = cur.getColumnIndex(MediaStore.Images.Media.MIME_TYPE);
                int sizeCol = cur.getColumnIndex(MediaStore.Images.Media.SIZE);
                int dateCol = cur.getColumnIndex(MediaStore.Images.Media.DATE_ADDED);
                int wCol = cur.getColumnIndex(MediaStore.Images.Media.WIDTH);
                int hCol = cur.getColumnIndex(MediaStore.Images.Media.HEIGHT);
                while (cur.moveToNext()) {
                    Item it = new Item();
                    it.uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, String.valueOf(cur.getLong(idCol)));
                    it.name = nameCol >= 0 ? cur.getString(nameCol) : "";
                    it.mime = mimeCol >= 0 ? cur.getString(mimeCol) : "";
                    it.size = sizeCol >= 0 ? cur.getLong(sizeCol) : 0;
                    it.date = dateCol >= 0 ? cur.getLong(dateCol) * 1000L : 0;
                    it.width = wCol >= 0 ? cur.getInt(wCol) : 0;
                    it.height = hCol >= 0 ? cur.getInt(hCol) : 0;
                    out.add(it);
                }
            }
        } catch (Throwable t) {
            // permission missing or provider unhappy: fall through with what we have
        } finally {
            if (cur != null) cur.close();
        }
        if (sort == 2) Collections.sort(out, comparator(2));
        return out;
    }

    public static List<Item> fromTree(Context c, Uri treeUri, boolean recursive, boolean showHidden, int sort) {
        List<Item> out = new ArrayList<Item>();
        try {
            String rootId = DocumentsContract.getTreeDocumentId(treeUri);
            walk(c, treeUri, rootId, 0, recursive, showHidden, out);
        } catch (Throwable t) {
            // nothing readable
        }
        Collections.sort(out, comparator(sort));
        return out;
    }

    private static void walk(Context c, Uri treeUri, String docId, int depth, boolean recursive,
                             boolean showHidden, List<Item> out) {
        if (out.size() >= MAX_TREE_ITEMS) return;
        if (depth > MAX_TREE_DEPTH) return;
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId);
        String[] proj = new String[]{
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
        };
        Cursor cur = null;
        List<String> dirs = new ArrayList<String>();
        try {
            cur = c.getContentResolver().query(children, proj, null, null, null);
            if (cur == null) return;
            while (cur.moveToNext()) {
                String id = cur.getString(0);
                String name = cur.getString(1);
                String mime = cur.getString(2);
                long size = cur.getLong(3);
                long mod = cur.getLong(4);
                if (id == null) continue;
                boolean hidden = name != null && name.startsWith(".");
                if (mime != null && DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    if (recursive && (showHidden || !hidden)) dirs.add(id);
                    continue;
                }
                if (hidden && !showHidden) continue;
                if (mime == null || !mime.startsWith("image/")) continue;
                Item it = new Item();
                it.uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id);
                it.name = name == null ? "" : name;
                it.mime = mime;
                it.size = size;
                it.date = mod;
                out.add(it);
                if (out.size() >= MAX_TREE_ITEMS) break;
            }
        } catch (Throwable t) {
            return;
        } finally {
            if (cur != null) cur.close();
        }
        for (int i = 0; i < dirs.size(); i++) {
            if (out.size() >= MAX_TREE_ITEMS) return;
            walk(c, treeUri, dirs.get(i), depth + 1, recursive, showHidden, out);
        }
    }

    /** A readable name for the folder the user picked, e.g. "Camera". */
    public static String treeLabel(Context c, Uri treeUri) {
        try {
            String id = DocumentsContract.getTreeDocumentId(treeUri);
            Uri doc = DocumentsContract.buildDocumentUriUsingTree(treeUri, id);
            Cursor cur = c.getContentResolver().query(doc,
                    new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null);
            if (cur != null) {
                try {
                    if (cur.moveToFirst()) {
                        String n = cur.getString(0);
                        if (n != null && n.length() > 0) return n;
                    }
                } finally {
                    cur.close();
                }
            }
            int colon = id.indexOf(':');
            String tail = colon >= 0 ? id.substring(colon + 1) : id;
            int slash = tail.lastIndexOf('/');
            if (slash >= 0 && slash + 1 < tail.length()) tail = tail.substring(slash + 1);
            if (tail.length() == 0) tail = "المجلد";
            return tail;
        } catch (Throwable t) {
            return "مجلد";
        }
    }

    /** One picture handed to us by another app. */
    public static Item fromUri(Context c, Uri uri) {
        Item it = new Item();
        it.uri = uri;
        ContentResolver cr = c.getContentResolver();
        Cursor cur = null;
        try {
            it.mime = cr.getType(uri) == null ? "" : cr.getType(uri);
            cur = cr.query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null);
            if (cur != null && cur.moveToFirst()) {
                it.name = cur.getString(0) == null ? "" : cur.getString(0);
                it.size = cur.getLong(1);
            }
        } catch (Throwable t) {
            // ignore, name stays empty
        } finally {
            if (cur != null) cur.close();
        }
        if (it.name == null || it.name.length() == 0) {
            String s = uri.getLastPathSegment();
            it.name = s == null ? "صورة" : s;
        }
        return it;
    }
}
