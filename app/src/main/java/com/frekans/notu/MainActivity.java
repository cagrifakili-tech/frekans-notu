package com.frekans.notu;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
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
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(14, 20, 27), FG = Color.rgb(226, 232, 238), DIM = Color.rgb(150, 163, 175);
    private TextView status, text;
    private ScrollView scroll;
    private Button go, yer;
    private LinearLayout cubuk;
    private String secili = "", cubukHali = "";      // secili: süzülen çağrı adının anahtarı, boşsa hepsi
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

        cubuk = new LinearLayout(this);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(cubuk);
        root.addView(hs);

        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        LinearLayout ust = new LinearLayout(this);
        go = button("Başlat", v -> { if (Log.running) stop(); else begin(); });
        yer = button("", v -> meydanSec());
        ust.addView(go, half);
        ust.addView(yer, half);
        root.addView(ust);
        LinearLayout row = new LinearLayout(this);
        row.addView(button("Paylaş", v -> share()), half);
        row.addView(button("Temizle", v -> new AlertDialog.Builder(this).setMessage("Bütün kayıt silinsin mi?")
                .setPositiveButton("Sil", (d, w) -> { secili = ""; Log.clear(this); }).setNegativeButton("Vazgeç", null).show()), half);
        row.addView(button("Ayarlar", v -> ayarlar()), half);
        root.addView(row);
        TextView warn = label(12, DIM);
        warn.setText("* = uygulamanın düzelttiği kelime, ? = konuşan kesin değil. Eğitim amaçlıdır; metin, çağrı adı ve ATC/PİLOT ayrımı hatalı olabilir, gerçek uçuşta kullanma. Uçak listesi: adsb.lol (ODbL)");
        root.addView(warn);
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); Log.listener = this::refresh; refresh(); tick.run(); }
    @Override protected void onPause() { Log.listener = null; meter.removeCallbacks(tick); super.onPause(); }

    private void refresh() {
        boolean bottom = !scroll.canScrollVertically(1);
        status.setText(Log.status);
        go.setText(Log.running ? "Durdur" : "Başlat");
        yer.setEnabled(!Log.running);
        String kod = prefs.getString("meydan", "");
        yer.setText(kod.isEmpty() ? "Meydan seç" : kod);
        String all = Log.read(this);
        if (all.length() > 60000) all = all.substring(all.indexOf('\n', all.length() - 60000) + 1);
        cubukYap(all);
        boolean ham = prefs.getBoolean("asil", false);
        String anahtar = ham + secili + all;
        if (!anahtar.equals(gosterilen)) {
            gosterilen = anahtar;
            SpannableStringBuilder b = bicimle(all, ham, secili);
            if (b.length() == 0) b.append(all.isEmpty() ? "Meydanı seç, Başlat'a bas, sonra LiveATC'yi tarayıcıda açıp yayını çal."
                    : "Bu çağrı adı henüz duyulmadı. Duyulunca burada yazacak.");
            text.setText(b);
            if (bottom) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    /** Alttaki çubuk: Hepsi, listeden seç, son duyulan çağrı adları (en yeni solda). */
    private void cubukYap(String all) {
        LinkedHashMap<String, String> son = new LinkedHashMap<>();
        String[] l = all.split("\n");
        for (int i = l.length - 1; i >= 0 && son.size() < 20; i--) {
            String[] x = l[i].split("\t", -1);
            if (x.length < 5 || x[3].isEmpty()) continue;
            String o = son.get(x[3]);
            if (o == null || Character.isDigit(o.charAt(0)) && !Character.isDigit(x[4].charAt(0))) son.put(x[3], x[4]);
        }
        if (!secili.isEmpty() && !son.containsKey(secili)) son.put(secili, seciliAd);
        String hal = secili + son;
        if (hal.equals(cubukHali)) return;
        cubukHali = hal;
        cubuk.removeAllViews();
        cubuk.addView(dugme("Hepsi", secili.isEmpty(), v -> sec("", "")));
        cubuk.addView(dugme("＋ Seç", false, v -> listedenSec()));
        for (Map.Entry<String, String> e : son.entrySet())
            cubuk.addView(dugme(e.getValue().toUpperCase(Locale.ROOT), e.getKey().equals(secili),
                    v -> { if (e.getKey().equals(secili)) sec("", ""); else sec(e.getKey(), e.getValue()); }));
    }

    private String seciliAd = "";

    private void sec(String anahtar, String ad) { secili = anahtar; seciliAd = ad; refresh(); scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN)); }

    /** Meydan çevresindeki uçaklar + elle yazma. */
    private void listedenSec() {
        List<String> u = Telsiz.ucaklar.hepsi();
        EditText e = new EditText(this);
        e.setHint("Çağrı adı ya da numara: united 790");
        e.setSingleLine(true);
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(u.isEmpty() ? "Çağrı adını yaz" : "Çevredeki uçaklar (" + u.size() + ")").setView(e)
                .setPositiveButton("Süz", (d, w) -> {
                    String k = Rakam.cevir(e.getText().toString());
                    if (!k.isEmpty()) sec(Telsiz.anahtar(k), k);
                }).setNegativeButton("Vazgeç", null);
        if (!u.isEmpty()) b.setItems(u.toArray(new String[0]), (d, i) -> sec(Telsiz.anahtar(u.get(i)), u.get(i)));
        b.show();
    }

    private void meydanSec() {
        String[] ad = new String[Meydan.HEPSI.length];
        int s = 0;
        for (int i = 0; i < ad.length; i++) { ad[i] = Meydan.HEPSI[i].ad; if (Meydan.HEPSI[i].kod.equals(prefs.getString("meydan", ""))) s = i; }
        new AlertDialog.Builder(this).setTitle("Hangi meydanı dinliyorsun?").setSingleChoiceItems(ad, s, (d, i) -> {
            prefs.edit().putString("meydan", Meydan.HEPSI[i].kod).apply();
            d.dismiss();
            refresh();
        }).show();
    }

    private void ayarlar() {
        String[] ad = {"Mikrofondan dinle (telefon sesi yakalanamıyorsa)", "Modelin düzeltilmemiş yazısını göster",
                "Canlı uçak listesini kullan (internet ister)"}, k = {"mic", "asil", "canli"};
        boolean[] v = {prefs.getBoolean(k[0], false), prefs.getBoolean(k[1], false), prefs.getBoolean(k[2], true)};
        new AlertDialog.Builder(this).setTitle("Ayarlar (dinleme ayarları sonraki Başlat'ta geçerli olur)")
                .setMultiChoiceItems(ad, v, (d, i, on) -> { prefs.edit().putBoolean(k[i], on).apply(); refresh(); })
                .setPositiveButton("Tamam", null).show();
    }

    private Button dugme(String s, boolean on, View.OnClickListener l) {
        Button b = button(s, l);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setTextSize(13);
        b.setTextColor(on ? BG : FG);
        b.setBackgroundTintList(ColorStateList.valueOf(on ? Color.rgb(94, 208, 190) : Color.rgb(38, 50, 62)));
        return b;
    }

    /** Kayıt satırı: konuşan TAB düzeltilmiş TAB asıl. Küçük harf = emin değil. Eski sürüm satırları olduğu gibi kalır. */
    private static SpannableStringBuilder bicimle(String all, boolean ham, String suz) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        for (String l : all.split("\n")) {
            String[] x = l.split("\t", -1);
            if (l.isEmpty() || !suz.isEmpty() && (x.length < 5 || !x[3].equals(suz))) continue;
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
        if (prefs.getBoolean("mic", false)) { launch(new Intent().putExtra(CaptureService.MIC, true)); return; }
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
        startForegroundService(new Intent(this, CaptureService.class).putExtras(extras));
    }

    private void stop() { startService(new Intent(this, CaptureService.class).setAction(CaptureService.STOP)); }

    private void share() {
        String all = bicimle(Log.read(this), prefs.getBoolean("asil", false), secili).toString();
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
}
