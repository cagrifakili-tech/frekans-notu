package com.frekans.notu;

import android.content.Context;
import com.k2fsa.sherpa.onnx.FeatureConfig;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/** ATC telsiziyle eğitilmiş Parakeet modeli (sherpa-onnx ile, telefonda çalışır). */
final class Tanima {
    private static final String SURUM = "parakeet-atc-1";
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

    String yaz(float[] pcm) {
        if (pcm.length < 8000) pcm = Arrays.copyOf(pcm, 8000);
        OfflineStream s = r.createStream();
        try {
            s.acceptWaveform(pcm, 16000);
            r.decode(s);
            return Rakam.cevir(r.getResult(s).getText());
        } finally { s.release(); }
    }

    void kapat() { r.release(); }
}
