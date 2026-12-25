package com.sam.maarad;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.List;

/** Everything the app can be told to do, in one plain screen. No locks, nothing hidden. */
public class SettingsActivity extends Activity {

    private static final int REQ_TREE = 31;

    private TextView lblBright;
    private TextView lblColumns;
    private TextView lblQuality;
    private TextView ver;
    private TextView updStatus;
    private SeekBar sbBright;
    private SeekBar sbColumns;
    private SeekBar sbQuality;
    private CheckBox cbRestore;
    private CheckBox cbHidden;
    private CheckBox cbSub;
    private Spinner spSort;
    private LinearLayout foldersBox;
    private Button btnInstall;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_settings);

        lblBright = (TextView) findViewById(R.id.lblBright);
        lblColumns = (TextView) findViewById(R.id.lblColumns);
        lblQuality = (TextView) findViewById(R.id.lblQuality);
        ver = (TextView) findViewById(R.id.ver);
        updStatus = (TextView) findViewById(R.id.updStatus);
        sbBright = (SeekBar) findViewById(R.id.sbBright);
        sbColumns = (SeekBar) findViewById(R.id.sbColumns);
        sbQuality = (SeekBar) findViewById(R.id.sbQuality);
        cbRestore = (CheckBox) findViewById(R.id.cbRestore);
        cbHidden = (CheckBox) findViewById(R.id.cbHidden);
        cbSub = (CheckBox) findViewById(R.id.cbSub);
        spSort = (Spinner) findViewById(R.id.spSort);
        foldersBox = (LinearLayout) findViewById(R.id.foldersBox);
        btnInstall = (Button) findViewById(R.id.btnInstall);

        ImageButton back = (ImageButton) findViewById(R.id.btnBack);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });

        sbBright.setProgress(Math.round(Prefs.brightness(this) * 100f) - 20);
        sbBright.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                float v = (20 + p) / 100f;
                Prefs.setBrightness(SettingsActivity.this, v);
                lblBright.setText("إضاءة العرض: " + Math.round(v * 100f) + "% من إضاءة الشاشة القصوى");
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        lblBright.setText("إضاءة العرض: " + Math.round(Prefs.brightness(this) * 100f) + "% من إضاءة الشاشة القصوى");

        cbRestore.setChecked(Prefs.restoreBrightness(this));
        cbRestore.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                Prefs.setRestoreBrightness(SettingsActivity.this, checked);
            }
        });

        sbColumns.setProgress(Prefs.columns(this) - 2);
        sbColumns.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int cols = 2 + p;
                Prefs.setColumns(SettingsActivity.this, cols);
                Prefs.needReload = true;
                lblColumns.setText("عدد الأعمدة في الشبكة: " + cols);
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        lblColumns.setText("عدد الأعمدة في الشبكة: " + Prefs.columns(this));

        final String[] sorts = new String[]{"الأحدث الأول", "الأقدم الأول", "بالاسم"};
        ArrayAdapter<String> sa = new ArrayAdapter<String>(this, R.layout.spinner_item, sorts);
        sa.setDropDownViewResource(R.layout.spinner_dropdown);
        spSort.setAdapter(sa);
        spSort.setSelection(Prefs.sort(this));
        spSort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Prefs.setSort(SettingsActivity.this, position);
                Prefs.needReload = true;
            }
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        cbHidden.setChecked(Prefs.showHidden(this));
        cbHidden.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                Prefs.setShowHidden(SettingsActivity.this, checked);
                Prefs.needReload = true;
            }
        });

        cbSub.setChecked(Prefs.subfolders(this));
        cbSub.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                Prefs.setSubfolders(SettingsActivity.this, checked);
                Prefs.needReload = true;
            }
        });

        sbQuality.setProgress(Prefs.jpgQuality(this) - 40);
        sbQuality.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int q = 40 + p;
                Prefs.setJpgQuality(SettingsActivity.this, q);
                lblQuality.setText("جودة الـJPG: " + q + "%");
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        lblQuality.setText("جودة الـJPG: " + Prefs.jpgQuality(this) + "%");

        Button add = (Button) findViewById(R.id.btnAddFolder);
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickFolder(); }
        });

        Button check = (Button) findViewById(R.id.btnCheck);
        check.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                updStatus.setText("بيتحقق…");
                Updater.check(SettingsActivity.this, true, updCb);
            }
        });
        btnInstall.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                updStatus.setText("بينزّل التحديث…");
                Updater.install(SettingsActivity.this, updCb);
            }
        });

        ver.setText("الإصدار الحالي: " + Updater.vname(this) + " (versionCode " + Updater.code(this) + ")");
        buildFolders();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Updater.onResume(this, updCb);
        Updater.restorePending(this, updCb);
    }

    private final Updater.Cb updCb = new Updater.Cb() {
        public void onState(String state, String version, long size) {
            if ("current".equals(state)) {
                updStatus.setText("إنت على آخر إصدار (" + version + ")");
                btnInstall.setVisibility(View.GONE);
            } else if ("new".equals(state)) {
                String s = version;
                if (size > 0) s = s + " · " + ImageUtil.sizeText(size);
                updStatus.setText("فيه إصدار أحدث: " + s);
                btnInstall.setVisibility(View.VISIBLE);
            } else if ("downloading".equals(state)) {
                updStatus.setText("بينزّل التحديث…");
            } else if ("ready".equals(state)) {
                updStatus.setText("افتح المثبّت ووافق على التحديث");
            } else if ("perm".equals(state)) {
                updStatus.setText("اسمح بتثبيت التطبيقات من معرض، وبعدها ارجع هنا");
            } else if ("badhash".equals(state) || "badsig".equals(state) || "badpkg".equals(state)) {
                updStatus.setText("الملف اللي نزل مش سليم، جرّب تاني");
            } else if ("oldver".equals(state)) {
                updStatus.setText("الإصدار اللي نزل مش أحدث من اللي عندك");
            } else if ("error".equals(state)) {
                updStatus.setText("مش عارف يوصل لصفحة الإصدارات دلوقتي");
            } else if ("noasset".equals(state)) {
                updStatus.setText("آخر إصدار منشور مفيهوش ملف APK");
            } else if ("fail".equals(state)) {
                updStatus.setText("التنزيل فشل، جرّب تاني");
            } else if ("busy".equals(state)) {
                updStatus.setText("فيه تنزيل شغال بالفعل");
            }
        }
    };

    private void pickFolder() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            startActivityForResult(i, REQ_TREE);
        } catch (Throwable t) { }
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
            Prefs.needReload = true;
            buildFolders();
        }
    }

    private void buildFolders() {
        foldersBox.removeAllViews();
        List<String> folders = Prefs.folders(this);
        if (folders.isEmpty()) {
            TextView tv = new TextView(this);
            tv.setText("مفيش مجلدات مضافة. أضف مجلد واختاره من الشريط في الشاشة الرئيسية.");
            tv.setTextColor(getResources().getColor(R.color.text2));
            tv.setTextSize(13);
            foldersBox.addView(tv);
            return;
        }
        for (int i = 0; i < folders.size(); i++) {
            final String uri = folders.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView tv = new TextView(this);
            tv.setText(MediaRepo.treeLabel(this, Uri.parse(uri)));
            tv.setTextColor(getResources().getColor(R.color.text));
            tv.setTextSize(14);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tv.setLayoutParams(lp);
            ImageButton del = new ImageButton(this);
            del.setImageResource(R.drawable.ic_close);
            del.setBackgroundColor(0);
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Prefs.removeFolder(SettingsActivity.this, uri);
                    if (uri.equals(Prefs.source(SettingsActivity.this))) Prefs.setSource(SettingsActivity.this, "media");
                    Prefs.needReload = true;
                    buildFolders();
                }
            });
            row.addView(tv);
            row.addView(del);
            foldersBox.addView(row);
        }
    }
}
