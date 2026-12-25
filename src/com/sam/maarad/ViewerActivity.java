package com.sam.maarad;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** One picture, big. Screen brightness goes up here and comes back exactly on the way out. */
public class ViewerActivity extends Activity {

    static List<MediaRepo.Item> pending;
    static int pendingIndex;

    private ImageView image;
    private View topBar;
    private View bottomBar;
    private TextView title;
    private TextView name;
    private TextView info;

    private final List<MediaRepo.Item> items = new ArrayList<MediaRepo.Item>();
    private int index = 0;
    private int generation = 0;
    private boolean chrome = true;

    private float originalBrightness = -1f;
    private boolean haveOriginal = false;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private GestureDetector gestures;

    public static void open(Activity from, List<MediaRepo.Item> list, int position) {
        pending = list;
        pendingIndex = position;
        from.startActivity(new Intent(from, ViewerActivity.class));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_viewer);

        image = (ImageView) findViewById(R.id.image);
        topBar = findViewById(R.id.topBar);
        bottomBar = findViewById(R.id.bottomBar);
        title = (TextView) findViewById(R.id.title);
        name = (TextView) findViewById(R.id.name);
        info = (TextView) findViewById(R.id.info);

        try {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            originalBrightness = lp.screenBrightness;
            haveOriginal = true;
        } catch (Throwable t) {
            haveOriginal = false;
        }

        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                toggleChrome();
                return true;
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) return false;
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > 80 && Math.abs(vx) > 100) {
                    step(dx < 0 ? 1 : -1);
                    return true;
                }
                return false;
            }
        });

        image.setClickable(true);
        image.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent e) {
                return gestures.onTouchEvent(e);
            }
        });

        ImageButton back = (ImageButton) findViewById(R.id.btnBack);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        ImageButton share = (ImageButton) findViewById(R.id.btnShare);
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { shareCurrent(); }
        });
        ImageButton convert = (ImageButton) findViewById(R.id.btnConvert);
        convert.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                MediaRepo.Item it = current();
                if (it == null) return;
                Intent i = new Intent(ViewerActivity.this, ConvertActivity.class);
                i.putExtra("uri", it.uri.toString());
                startActivity(i);
            }
        });

        readIntent();
        if (items.isEmpty()) {
            finish();
            return;
        }
        show(index);
    }

    private void readIntent() {
        Intent in = getIntent();
        Uri data = null;
        if (in != null) {
            data = in.getData();
            if (data == null && Intent.ACTION_SEND.equals(in.getAction())) {
                Object extra = in.getParcelableExtra(Intent.EXTRA_STREAM);
                if (extra instanceof Uri) data = (Uri) extra;
            }
        }
        if (data != null) {
            items.add(MediaRepo.fromUri(this, data));
            index = 0;
            return;
        }
        if (pending != null && !pending.isEmpty()) {
            items.addAll(pending);
            index = pendingIndex;
            if (index < 0) index = 0;
            if (index >= items.size()) index = items.size() - 1;
        }
    }

    private MediaRepo.Item current() {
        if (index < 0 || index >= items.size()) return null;
        return items.get(index);
    }

    private void step(int delta) {
        int next = index + delta;
        if (next < 0 || next >= items.size()) return;
        show(next);
    }

    private void show(int position) {
        index = position;
        final MediaRepo.Item it = items.get(position);
        title.setText(it.name);
        name.setText(it.name);
        StringBuilder sb = new StringBuilder();
        sb.append(position + 1).append(" / ").append(items.size());
        if (it.size > 0) sb.append(" · ").append(ImageUtil.sizeText(it.size));
        info.setText(sb.toString());
        image.setImageDrawable(null);
        final int my = ++generation;
        new Thread(new Runnable() {
            public void run() {
                final Bitmap bmp = ImageUtil.decode(getApplicationContext(), it.uri, 2600);
                ui.post(new Runnable() {
                    public void run() {
                        if (my != generation) {
                            return;
                        }
                        if (bmp == null) {
                            image.setImageDrawable(null);
                            info.setText("مش عارف أفتح الصورة دي");
                            return;
                        }
                        image.setImageBitmap(bmp);
                        StringBuilder sb = new StringBuilder();
                        sb.append(index + 1).append(" / ").append(items.size());
                        sb.append(" · ").append(bmp.getWidth()).append("×").append(bmp.getHeight());
                        if (it.size > 0) sb.append(" · ").append(ImageUtil.sizeText(it.size));
                        info.setText(sb.toString());
                    }
                });
            }
        }).start();
    }

    private void toggleChrome() {
        chrome = !chrome;
        int v = chrome ? View.VISIBLE : View.GONE;
        topBar.setVisibility(v);
        bottomBar.setVisibility(v);
    }

    private void shareCurrent() {
        MediaRepo.Item it = current();
        if (it == null) return;
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType(it.mime != null && it.mime.length() > 0 ? it.mime : "image/*");
            send.putExtra(Intent.EXTRA_STREAM, it.uri);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, getString(R.string.share)));
        } catch (Throwable t) { }
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = Prefs.brightness(this);
            getWindow().setAttributes(lp);
        } catch (Throwable t) { }
    }

    @Override
    protected void onPause() {
        super.onPause();
        restoreBrightness();
    }

    private void restoreBrightness() {
        if (!haveOriginal) return;
        if (!Prefs.restoreBrightness(this)) return;
        try {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = originalBrightness;
            getWindow().setAttributes(lp);
        } catch (Throwable t) { }
    }
}
