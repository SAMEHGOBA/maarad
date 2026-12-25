package com.sam.maarad;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.List;

/** The grid. Fast to open: nothing is scanned until the window is up. */
public class MainActivity extends Activity {

    private static final int REQ_PERM = 11;
    private static final int REQ_TREE = 12;

    private GridView grid;
    private ProgressBar progress;
    private TextView empty;
    private TextView banner;
    private LinearLayout chips;
    private GridAdapter adapter;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private int loadSeq = 0;
    private String loadedSource = null;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        grid = (GridView) findViewById(R.id.grid);
        progress = (ProgressBar) findViewById(R.id.progress);
        empty = (TextView) findViewById(R.id.empty);
        banner = (TextView) findViewById(R.id.banner);
        chips = (LinearLayout) findViewById(R.id.chips);

        adapter = new GridAdapter(this, thumbPx());
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                ViewerActivity.open(MainActivity.this, adapter.items(), position);
            }
        });

        ImageButton settings = (ImageButton) findViewById(R.id.btnSettings);
        settings.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        ImageButton convert = (ImageButton) findViewById(R.id.btnConvert);
        convert.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, ConvertActivity.class));
            }
        });
        banner.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Updater.install(MainActivity.this, updCb);
            }
        });

        ensurePermission();
        buildChips();
        load();
        Updater.check(this, false, updCb);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Prefs.source(this).equals(loadedSource) || Prefs.needReload) {
            Prefs.needReload = false;
            buildChips();
            load();
        }
        Updater.onResume(this, updCb);
    }

    private final Updater.Cb updCb = new Updater.Cb() {
        public void onState(String state, String version, long size) {
            if (!"new".equals(state)) return;
            if (banner == null) return;
            banner.setText("فيه تحديث " + version + " — اضغط عشان تنزّله");
            banner.setVisibility(View.VISIBLE);
        }
    };

    private int thumbPx() {
        int w = getResources().getDisplayMetrics().widthPixels;
        int cols = Prefs.columns(this);
        int px = w / cols;
        return px < 120 ? 120 : px;
    }

    private boolean hasMediaPermission() {
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                return checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED;
            }
            return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return true;
        }
    }

    private void ensurePermission() {
        if (hasMediaPermission()) return;
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES}, REQ_PERM);
            } else {
                requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQ_PERM);
            }
        } catch (Throwable t) { }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_PERM) load();
    }

    private void buildChips() {
        chips.removeAllViews();
        String src = Prefs.source(this);
        addChip(getString(R.string.all_images), "media", "media".equals(src));
        List<String> folders = Prefs.folders(this);
        for (int i = 0; i < folders.size(); i++) {
            String f = folders.get(i);
            addChip(MediaRepo.treeLabel(this, Uri.parse(f)), f, f.equals(src));
        }
        addChip("+", "__add__", false);
    }

    private void addChip(String label, final String key, boolean selected) {
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tv.setLayoutParams(lp);
        tv.setText(label);
        tv.setTextSize(14);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(14), dp(7), dp(14), dp(7));
        tv.setBackgroundResource(R.drawable.chip_bg);
        tv.setTextColor(getResources().getColor(R.color.text));
        tv.setSelected(selected);
        tv.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if ("__add__".equals(key)) {
                    pickFolder();
                    return;
                }
                Prefs.setSource(MainActivity.this, key);
                buildChips();
                load();
            }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.leftMargin = dp(6);
        p.rightMargin = dp(6);
        tv.setLayoutParams(p);
        chips.addView(tv);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void pickFolder() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            startActivityForResult(i, REQ_TREE);
        } catch (Throwable t) {
            empty.setText("مش لاقي ملفات الجهاز على الجهاز ده");
            empty.setVisibility(View.VISIBLE);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_TREE && res == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable t) { }
            Prefs.addFolder(this, uri.toString());
            Prefs.setSource(this, uri.toString());
            buildChips();
            load();
        }
    }

    private void applyColumns() {
        int cols = Prefs.columns(this);
        if (grid.getNumColumns() != cols) grid.setNumColumns(cols);
        adapter.setThumbPx(thumbPx());
    }

    private void load() {
        applyColumns();
        final String src = Prefs.source(this);
        final int sort = Prefs.sort(this);
        final boolean hidden = Prefs.showHidden(this);
        final boolean sub = Prefs.subfolders(this);
        final int seq = ++loadSeq;
        loadedSource = src;
        progress.setVisibility(View.VISIBLE);
        empty.setVisibility(View.GONE);
        new Thread(new Runnable() {
            public void run() {
                final List<MediaRepo.Item> list;
                if ("media".equals(src)) {
                    list = MediaRepo.fromPhone(MainActivity.this, sort);
                } else {
                    list = MediaRepo.fromTree(MainActivity.this, Uri.parse(src), sub, hidden, sort);
                }
                ui.post(new Runnable() {
                    public void run() {
                        if (seq != loadSeq) return;
                        adapter.setItems(list);
                        progress.setVisibility(View.GONE);
                        if (list.isEmpty()) {
                            empty.setVisibility(View.VISIBLE);
                            empty.setText("مفيش صور هنا");
                        } else {
                            empty.setVisibility(View.GONE);
                        }
                    }
                });
            }
        }).start();
    }
}
