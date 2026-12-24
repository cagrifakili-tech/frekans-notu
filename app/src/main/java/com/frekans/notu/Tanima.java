package com.frekans.notu;

import android.content.Context;
import com.k2fsa.sherpa.onnx.FeatureConfig;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizerResult;
import com.k2fsa.sherpa.onnx.OfflineStream;
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/** ATC telsiziyle eğitilmiş Parakeet modeli (sherpa-onnx ile, telefonda çalışır). */
final class Tanima {
    private static final String SURUM = "parakeet-karisim-06";
    private static final String[] DOSYA = {"encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt"};
    private final OfflineRecognizer r;

    Tanima(Context c) throws IOException {
        File d = kur(c);
        OfflineTransducerModelConfig t = new OfflineTransducerModelConfig();
        t.setEncoder(new File(d, DOSYA[0]).getPath());
        t.setDecoder(new File(d, DOSYA[1]).getPath());
        t.setJoiner(new File(d, DOSYA[2]).getPath());
        OfflineModelConfig m = new OfflineModelConfig();
        m.setTransducer(t);
        m.setTokens(new File(d, DOSYA[3]).getPath());
        m.setModelType("nemo_transducer");
        m.setNumThreads(2);                       // telefondaki iki büyük çekirdek
        FeatureConfig f = new FeatureConfig();
        f.setSampleRate(16000);
        OfflineRecognizerConfig k = new OfflineRecognizerConfig();
        k.setFeatConfig(f);
        k.setModelConfig(m);
        r = new OfflineRecognizer(null, k);       // null: dosyadan yükle, bellekte ikinci kopya olmasın
        yaz(new float[16000]);                    // ilk çalıştırma yavaş olur, konuşma gelmeden yapılsın
    }

    /** Modeli APK'dan bir kez çıkarır. Yarım kalırsa sonraki açılışta baştan alır. */
    private static File kur(Context c) throws IOException {
        File[] eski = c.getNoBackupFilesDir().listFiles((k, ad) -> ad.startsWith("parakeet-") && !ad.equals(SURUM));
        if (eski != null) for (File e : eski) { File[] f = e.listFiles(); if (f != null) for (File x : f) x.delete(); e.delete(); }
        File d = new File(c.getNoBackupFilesDir(), SURUM), ok = new File(d, "tamam");
        if (ok.exists()) return d;
        d.mkdirs();
        if (d.getUsableSpace() < 750L << 20) throw new IOException("Telefonda yer yok. En az 1 GB boş alan aç.");
        byte[] b = new byte[1 << 20];
        long n = 0;
        for (String x : DOSYA) {
            try (InputStream i = c.getAssets().open("model/" + x); FileOutputStream o = new FileOutputStream(new File(d, x))) {
                for (int q; (q = i.read(b)) > 0; ) {
                    o.write(b, 0, q);
                    if ((n += q) >> 26 != (n - q) >> 26) Log.status("İlk açılış: model hazırlanıyor (" + (n >> 20) + " MB)…");
                }
                o.getFD().sync();
            }
        }
        if (!ok.createNewFile()) throw new IOException("Model hazırlanamadı");
        return d;
    }

    static final class Yazi {
        String[] kelime = {};
        float[] ara = {};             // her kelimeden önceki sessizlik (sn)
    }

    Yazi yaz(float[] pcm) {
        if (pcm.length < 8000) pcm = Arrays.copyOf(pcm, 8000);
        OfflineStream s = r.createStream();
        try {
            s.acceptWaveform(pcm, 16000);
            r.decode(s);
            OfflineRecognizerResult x = r.getResult(s);
            Yazi y = new Yazi();
            String m = x.getText().trim();
            if (m.isEmpty()) return y;
            y.kelime = m.split("\\s+");
            y.ara = aralar(x.getTokens(), x.getTimestamps(), x.getDurations(), y.kelime.length);
            return y;
        } finally { s.release(); }
    }

    /** Parça zamanlarından kelime aralarını çıkarır. Kelime sayısı tutmazsa hepsi 0 (ara bilgisi yok) döner. */
    static float[] aralar(String[] t, float[] z, float[] d, int n) {
        float[] a = new float[n];
        if (t == null || z == null || t.length != z.length) return a;
        int k = -1;
        float son = 0;
        float[] g = new float[n];
        for (int i = 0; i < t.length; i++) {
            boolean yeni = t[i].startsWith(" ") || t[i].startsWith("\u2581") || i == 0;
            if (yeni && !t[i].trim().equals("") || yeni && t[i].length() > 0) {
                if (++k >= n) return a;
                g[k] = k == 0 ? 0 : Math.max(0, z[i] - son);
            }
            son = z[i] + (d != null && d.length == t.length ? d[i] : 0.08f);
        }
        return k == n - 1 ? g : a;
    }

    void kapat() { r.release(); }
}
