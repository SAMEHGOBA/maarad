package com.sam.maarad;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Decoding and JPG writing. Uses ImageDecoder when the phone has it, BitmapFactory otherwise. */
public final class ImageUtil {

    private ImageUtil() { }

    private static void close(Object o) {
        try {
            if (o instanceof InputStream) ((InputStream) o).close();
            else if (o instanceof OutputStream) ((OutputStream) o).close();
        } catch (Throwable t) { }
    }

    /** Decodes at most about req pixels on the long side. Returns null when the file is not a picture we can read. */
    public static Bitmap decode(Context c, Uri uri, int req) {
        if (uri == null) return null;
        if (req < 64) req = 64;
        if (Build.VERSION.SDK_INT >= 28) {
            Bitmap b = decodeNew(c, uri, req);
            if (b != null) return b;
        }
        return decodeOld(c, uri, req);
    }

    private static Bitmap decodeNew(Context c, Uri uri, final int req) {
        try {
            ImageDecoder.Source src = ImageDecoder.createSource(c.getContentResolver(), uri);
            return ImageDecoder.decodeBitmap(src, new ImageDecoder.OnHeaderDecodedListener() {
                @Override
                public void onHeaderDecoded(ImageDecoder decoder, ImageDecoder.ImageInfo info, ImageDecoder.Source source) {
                    int w = info.getSize().getWidth();
                    int h = info.getSize().getHeight();
                    int longSide = Math.max(w, h);
                    int sample = 1;
                    while (longSide / (sample * 2) >= req) sample *= 2;
                    if (sample > 1) decoder.setTargetSampleSize(sample);
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                }
            });
        } catch (Throwable t) {
            return null;
        }
    }

    private static Bitmap decodeOld(Context c, Uri uri, int req) {
        ContentResolver cr = c.getContentResolver();
        InputStream in = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            in = cr.openInputStream(uri);
            if (in == null) return null;
            BitmapFactory.decodeStream(in, null, bounds);
            close(in);
            in = null;
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            int longSide = Math.max(bounds.outWidth, bounds.outHeight);
            while (longSide / (sample * 2) >= req) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            in = cr.openInputStream(uri);
            if (in == null) return null;
            Bitmap b = BitmapFactory.decodeStream(in, null, opts);
            close(in);
            in = null;
            if (b == null) return null;
            return rotateForExif(cr, uri, b);
        } catch (Throwable t) {
            return null;
        } finally {
            close(in);
        }
    }

    private static Bitmap rotateForExif(ContentResolver cr, Uri uri, Bitmap b) {
        InputStream in = null;
        try {
            in = cr.openInputStream(uri);
            if (in == null) return b;
            ExifInterface ex = new ExifInterface(in);
            int o = ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            Matrix m = new Matrix();
            if (o == ExifInterface.ORIENTATION_ROTATE_90) m.postRotate(90);
            else if (o == ExifInterface.ORIENTATION_ROTATE_180) m.postRotate(180);
            else if (o == ExifInterface.ORIENTATION_ROTATE_270) m.postRotate(270);
            else if (o == ExifInterface.ORIENTATION_FLIP_HORIZONTAL) m.postScale(-1f, 1f);
            else if (o == ExifInterface.ORIENTATION_FLIP_VERTICAL) m.postScale(1f, -1f);
            else return b;
            Bitmap out = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
            if (out != b) b.recycle();
            return out;
        } catch (Throwable t) {
            return b;
        } finally {
            close(in);
        }
    }

    public static String sizeText(long bytes) {
        if (bytes <= 0) return "";
        if (bytes < 1024) return bytes + " بايت";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format("%.0f كيلوبايت", kb);
        double mb = kb / 1024.0;
        return String.format("%.1f ميجا", mb);
    }

    public static String safeName(String s) {
        if (s == null) return "image";
        int dot = s.lastIndexOf('.');
        if (dot > 0) s = s.substring(0, dot);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length() && sb.length() < 40; i++) {
            char ch = s.charAt(i);
            if (Character.isLetterOrDigit(ch) || ch == '-' || ch == '_') sb.append(ch);
            else if (ch == ' ') sb.append('_');
        }
        if (sb.length() == 0) sb.append("image");
        return sb.toString();
    }

    /** Writes the bitmap as a JPG into Pictures/maarad and returns its uri. */
    public static Uri saveJpg(Context c, Bitmap bmp, int quality, String nameHint) throws Exception {
        String name = safeName(nameHint) + "-" + System.currentTimeMillis() + ".jpg";
        ContentResolver cr = c.getContentResolver();
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/maarad");
            v.put(MediaStore.Images.Media.IS_PENDING, 1);
            Uri out = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (out == null) throw new Exception("insert failed");
            OutputStream os = cr.openOutputStream(out);
            if (os == null) throw new Exception("open failed");
            try {
                if (!bmp.compress(Bitmap.CompressFormat.JPEG, quality, os)) throw new Exception("compress failed");
            } finally {
                close(os);
            }
            v.clear();
            v.put(MediaStore.Images.Media.IS_PENDING, 0);
            cr.update(out, v, null, null);
            return out;
        }
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "maarad");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("mkdir failed");
        File f = new File(dir, name);
        FileOutputStream fos = new FileOutputStream(f);
        try {
            if (!bmp.compress(Bitmap.CompressFormat.JPEG, quality, fos)) throw new Exception("compress failed");
        } finally {
            close(fos);
        }
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DATA, f.getAbsolutePath());
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        Uri out = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (out == null) out = Uri.fromFile(f);
        return out;
    }
}
