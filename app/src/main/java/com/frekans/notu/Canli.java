package com.frekans.notu;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** adsb.lol'dan (açık veri, ODbL) meydan çevresindeki uçakları 30 saniyede bir alır. İnternete yalnız meydanın konumu gider. */
final class Canli extends Thread {
    private final Meydan m;
    private volatile boolean dur;
    Canli(Meydan m) { super("canli"); this.m = m; }

    @Override public void run() {
        int hata = 0;
        while (!dur) {
            try { Telsiz.ucaklar.koy(al()); hata = 0; Log.changed(); }
            catch (Exception e) { hata++; android.util.Log.w("KALP", "canlı liste alınamadı: " + e); }
            try { sleep(hata == 0 ? 30000 : Math.min(300000, 30000L << Math.min(hata, 4))); } catch (InterruptedException e) { return; }
        }
    }

    void dur() { dur = true; interrupt(); }

    private List<String> al() throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(String.format(Locale.ROOT,
                "https://api.adsb.lol/v2/lat/%.3f/lon/%.3f/dist/30", m.enlem, m.boylam)).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setRequestProperty("User-Agent", "KALP-Android/0.6 (github.com/cagrifakili-tech/frekans-notu)");
        try (InputStream i = c.getInputStream()) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = i.read(b)) > 0 && o.size() < 4_000_000; ) o.write(b, 0, n);
            JSONArray a = new JSONObject(o.toString("UTF-8")).getJSONArray("ac");
            List<String> l = new ArrayList<>();
            for (int k = 0; k < a.length(); k++) {
                String f = a.getJSONObject(k).optString("flight", "").trim();
                if (!f.isEmpty()) l.add(f);
            }
            android.util.Log.i("KALP", "canlı liste: " + l.size() + " uçak");
            return l;
        } finally { c.disconnect(); }
    }
}
