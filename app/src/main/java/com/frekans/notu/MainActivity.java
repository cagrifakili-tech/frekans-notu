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
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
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
    private Switch mic, fast, asil;
    private String gosterilen = "";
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
        text.setTextIsSelectable(true);
        text.setPadding(0, dp(8), 0, dp(8));
        scroll = new ScrollView(this);
        scroll.addView(text);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        mic = toggle("Mikrofondan dinle (telefon sesi yakalanamıyorsa)", "mic", false);
        fast = toggle("Hızlı işleme (yazı bozuksa kapat)", "fast", true);
        root.addView(mic);
        root.addView(fast);
        asil = toggle("Modelin düzeltilmemiş yazısını göster", "asil", false);
        asil.setOnClickListener(v -> refresh());
        root.addView(asil);

        go = button("Başlat", v -> { if (Log.running) stop(); else begin(); });
        root.addView(go);
        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        row.addView(button("Paylaş", v -> share()), half);
        row.addView(button("Temizle", v -> new AlertDialog.Builder(this).setMessage("Bütün kayıt silinsin mi?")
                .setPositiveButton("Sil", (d, w) -> Log.clear(this)).setNegativeButton("Vazgeç", null).show()), half);
        root.addView(row);
        TextView warn = label(12, DIM);
        warn.setText("* = uygulamanın düzelttiği kelime, ? = konuşan kesin değil. Eğitim amaçlıdır; metin ve ATC/PİLOT ayrımı hatalı olabilir, gerçek uçuşta kullanma.");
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
        String anahtar = asil.isChecked() + all;
        if (!anahtar.equals(gosterilen)) {
            gosterilen = anahtar;
            text.setText(bicimle(all, asil.isChecked()));
            if (bottom) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    /** Kayıt satırı: konuşan TAB düzeltilmiş TAB asıl. Küçük harf = emin değil. Eski sürüm satırları olduğu gibi kalır. */
    private static SpannableStringBuilder bicimle(String all, boolean ham) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        for (String l : all.split("\n")) {
            String[] x = l.split("\t", -1);
            if (x.length < 3 || x[0].length() != 1) {
                b.append(l.replaceFirst("^\\d\\d:\\d\\d:\\d\\d  ", "")).append("\n\n");
                continue;
            }
            char k = x[0].charAt(0);
            String ad = k == 'A' ? "ATC" : k == 'a' ? "ATC?" : k == 'P' ? "PİLOT" : k == 'p' ? "PİLOT?" : "ATC/PİLOT";
            int renk = k == 'A' || k == 'a' ? Color.rgb(94, 208, 190) : k == 'K' ? DIM : Color.rgb(255, 190, 92);
            int n = b.length();
            b.append(ad).append(" : ");
            b.setSpan(new ForegroundColorSpan(renk), n, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new StyleSpan(Typeface.BOLD), n, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (ham) b.append(x[2]);
            else for (String w : x[1].split(" ")) {
                n = b.length();
                b.append(w);
                if (w.endsWith("*")) b.setSpan(new UnderlineSpan(), n, b.length() - 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                b.append(' ');
            }
            b.append("\n\n");
        }
        return b;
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
        String all = bicimle(Log.read(this), asil.isChecked()).toString();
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
