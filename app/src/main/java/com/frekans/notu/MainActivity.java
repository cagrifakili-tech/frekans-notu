package com.frekans.notu;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(14, 20, 27), FG = Color.rgb(226, 232, 238), DIM = Color.rgb(150, 163, 175);
    private TextView status, text;
    private ScrollView scroll;
    private Button go;
    private Switch mic, fast;
    private ProgressBar meter;
    private SharedPreferences prefs;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            meter.setProgress((int) Math.min(100, Math.sqrt(Log.level) * 180));
            meter.postDelayed(this, 100);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("ayar", MODE_PRIVATE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        int p = dp(16);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(p, p, p, p);

        status = label(14, DIM);
        root.addView(status);
        meter = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        root.addView(meter);

        text = label(17, FG);
        text.setTypeface(Typeface.MONOSPACE);
        text.setTextIsSelectable(true);
        text.setPadding(0, dp(8), 0, dp(8));
        scroll = new ScrollView(this);
        scroll.addView(text);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        mic = toggle("Mikrofondan dinle (telefon sesi yakalanamıyorsa)", "mic", false);
        fast = toggle("Hızlı işleme (yazı bozuksa kapat)", "fast", true);
        root.addView(mic);
        root.addView(fast);

        go = button("Başlat", v -> { if (Log.running) stop(); else begin(); });
        root.addView(go);
        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        row.addView(button("Paylaş", v -> share()), half);
        row.addView(button("Temizle", v -> new AlertDialog.Builder(this).setMessage("Bütün kayıt silinsin mi?")
                .setPositiveButton("Sil", (d, w) -> Log.clear(this)).setNegativeButton("Vazgeç", null).show()), half);
        root.addView(row);
        TextView warn = label(12, DIM);
        warn.setText("Eğitim ve merak amaçlıdır. Metin hatalı olabilir; gerçek uçuşta kullanma.");
        root.addView(warn);
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); Log.listener = this::refresh; refresh(); tick.run(); }
    @Override protected void onPause() { Log.listener = null; meter.removeCallbacks(tick); super.onPause(); }

    private void refresh() {
        boolean bottom = !scroll.canScrollVertically(1);
        status.setText(Log.status);
        go.setText(Log.running ? "Durdur" : "Başlat");
        mic.setEnabled(!Log.running);
        fast.setEnabled(!Log.running);
        String all = Log.read(this);
        if (all.length() > 20000) all = "…" + all.substring(all.length() - 20000);
        if (all.isEmpty()) all = "Başlat'a bas, sonra LiveATC'yi tarayıcıda açıp yayını çal.";
        if (!all.contentEquals(text.getText())) {
            text.setText(all);
            if (bottom) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    private void begin() {
        String[] need = Build.VERSION.SDK_INT >= 33
                ? new String[]{Manifest.permission.RECORD_AUDIO, "android.permission.POST_NOTIFICATIONS"}
                : new String[]{Manifest.permission.RECORD_AUDIO};
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(need, 1);
            return;
        }
        if (mic.isChecked()) { launch(new Intent().putExtra(CaptureService.MIC, true)); return; }
        MediaProjectionManager m = getSystemService(MediaProjectionManager.class);
        startActivityForResult(Build.VERSION.SDK_INT >= 34
                ? m.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
                : m.createScreenCaptureIntent(), 2);
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin();
        else Log.status("Ses izni gerekli. Ayarlar > Uygulamalar'dan mikrofon iznini aç.");
    }

    @Override protected void onActivityResult(int req, int code, Intent data) {
        if (req != 2) return;
        if (code == RESULT_OK && data != null)
            launch(new Intent().putExtra(CaptureService.CODE, code).putExtra(CaptureService.DATA, data));
        else Log.status("Telefon sesini yakalama izni verilmedi");
    }

    private void launch(Intent extras) {
        startForegroundService(new Intent(this, CaptureService.class).putExtras(extras)
                .putExtra(CaptureService.FAST, fast.isChecked()));
    }

    private void stop() { startService(new Intent(this, CaptureService.class).setAction(CaptureService.STOP)); }

    private void share() {
        String all = Log.read(this);
        // Android paylaşımda çok büyük metni taşıyamaz.
        if (all.length() > 100000) all = all.substring(all.length() - 100000);
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, all), "Kaydı paylaş"));
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private TextView label(int sp, int color) {
        TextView t = new TextView(this); t.setTextSize(sp); t.setTextColor(color); return t;
    }
    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setOnClickListener(l); return b;
    }
    private Switch toggle(String s, String key, boolean def) {
        Switch w = new Switch(this);
        w.setText(s); w.setTextColor(FG); w.setMinHeight(dp(48)); w.setChecked(prefs.getBoolean(key, def));
        w.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean(key, on).apply());
        return w;
    }
}
