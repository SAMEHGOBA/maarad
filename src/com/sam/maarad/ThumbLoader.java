package com.sam.maarad;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small, bounded thumbnail cache so the grid scrolls without choking. */
public final class ThumbLoader {

    private static ThumbLoader instance;

    private final Context app;
    private final LruCache<String, Bitmap> cache;
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private final Handler ui = new Handler(Looper.getMainLooper());

    private ThumbLoader(Context c) {
        app = c.getApplicationContext();
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024L / 8L);
        if (maxKb < 8192) maxKb = 8192;
        cache = new LruCache<String, Bitmap>(maxKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value == null ? 0 : value.getByteCount() / 1024;
            }
        };
    }

    public static synchronized ThumbLoader get(Context c) {
        if (instance == null) instance = new ThumbLoader(c);
        return instance;
    }

    public void clear() {
        cache.evictAll();
    }

    public void load(final ImageView view, final Uri uri, final int px) {
        final String key = uri.toString() + "#" + px;
        view.setTag(key);
        Bitmap cached = cache.get(key);
        if (cached != null && !cached.isRecycled()) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageDrawable(null);
        pool.execute(new Runnable() {
            public void run() {
                final Bitmap b = ImageUtil.decode(app, uri, px);
                if (b != null) cache.put(key, b);
                ui.post(new Runnable() {
                    public void run() {
                        if (b != null && key.equals(view.getTag())) view.setImageBitmap(b);
                    }
                });
            }
        });
    }
}
