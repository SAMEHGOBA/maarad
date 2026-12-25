package com.sam.maarad;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

/** Turns any picture we can read into a JPG and saves it in Pictures/maarad. */
public class ConvertActivity extends Activity {

    private static final int REQ_PICK = 21;
    private static final int REQ_WRITE = 22;

    private ImageView preview;
    private TextView pickInfo;
    private TextView lblQuality;
    private TextView status;
    private SeekBar sbQuality;
    private Button btnShareOut;

    private Uri input;
    private Uri output;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_convert);

        preview = (ImageView) findViewById(R.id.preview);
        pickInfo = (TextView) findViewById(R.id.pickInfo);
        lblQuality = (TextView) findViewById(R.id.lblQuality);
        status = (TextView) findViewById(R.id.status);
        sbQuality = (SeekBar) findViewById(R.id.sbQuality);
        btnShareOut = (Button) findViewById(R.id.btnShareOut);

        sbQuality.setProgress(Prefs.jpgQuality(this) - 40);
        updateQualityLabel();
        sbQuality.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) { updateQualityLabel(); }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });

        ImageButton back = (ImageButton) findViewById(R.id.btnBack);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        Button pick = (Button) findViewById(R.id.btnPick);
        pick.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickImage(); }
        });
        Button save = (Button) findViewById(R.id.btnSave);
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { convert(); }
        });
        btnShareOut.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { shareOutput(); }
        });

        String extra = getIntent() == null ? null : getIntent().getStringExtra("uri");
        if (extra != null && extra.length() > 0) setInput(Uri.parse(extra));
    }

    private void updateQualityLabel() {
        int q = 40 + sbQuality.getProgress();
        lblQuality.setText("جودة الـJPG: " + q + "%");
    }

    private int quality() {
        return 40 + sbQuality.getProgress();
    }

    private void pickImage() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, REQ_PICK);
        } catch (Throwable t) {
            status.setText("مش لاقي برنامج لاختيار الصور");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK && res == RESULT_OK && data != null && data.getData() != null) {
            Uri u = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable t) { }
            setInput(u);
        }
    }

    private void setInput(Uri u) {
        input = u;
        output = null;
        btnShareOut.setVisibility(View.GONE);
        status.setText("");
        MediaRepo.Item it = MediaRepo.fromUri(this, u);
        String line = it.name;
        if (it.size > 0) line = line + " · " + ImageUtil.sizeText(it.size);
        if (it.mime != null && it.mime.length() > 0) line = line + " · " + it.mime;
        pickInfo.setText(line);
        preview.setImageDrawable(null);
        new Thread(new Runnable() {
            public void run() {
                final Bitmap b = ImageUtil.decode(getApplicationContext(), input, 1000);
                ui.post(new Runnable() {
                    public void run() {
                        if (b != null) preview.setImageBitmap(b);
                        else status.setText("مش عارف أقرا الصورة دي");
                    }
                });
            }
        }).start();
    }

    private void convert() {
        if (input == null) {
            status.setText("اختار صورة الأول");
            return;
        }
        if (Build.VERSION.SDK_INT < 29) {
            if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_WRITE);
                return;
            }
        }
        status.setText("بتحوّل…");
        final int q = quality();
        Prefs.setJpgQuality(this, q);
        new Thread(new Runnable() {
            public void run() {
                Bitmap full = ImageUtil.decode(getApplicationContext(), input, 4096);
                if (full == null) {
                    ui.post(new Runnable() {
                        public void run() { status.setText("مش عارف أقرا الصورة دي"); }
                    });
                    return;
                }
                final String hint = MediaRepo.fromUri(getApplicationContext(), input).name;
                Uri out = null;
                String err = null;
                try {
                    out = ImageUtil.saveJpg(getApplicationContext(), full, q, hint);
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final Uri res = out;
                final String error = err;
                ui.post(new Runnable() {
                    public void run() {
                        if (res != null) {
                            output = res;
                            status.setText("اتحفظت في Pictures/maarad\n" + hint.replaceAll("\\.[A-Za-z0-9]+$", "") + ".jpg");
                            btnShareOut.setVisibility(View.VISIBLE);
                        } else {
                            status.setText("الحفظ فشل" + (error == null ? "" : ": " + error));
                        }
                    }
                });
            }
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_WRITE && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            convert();
        } else if (code == REQ_WRITE) {
            status.setText("محتاج صلاحية التخزين عشان يحفظ الصورة");
        }
    }

    private void shareOutput() {
        if (output == null) return;
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("image/jpeg");
            send.putExtra(Intent.EXTRA_STREAM, output);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, getString(R.string.share)));
        } catch (Throwable t) { }
    }
}
