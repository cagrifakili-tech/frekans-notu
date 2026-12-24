package com.frekans.notu;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Dinlenen meydanın bilgisi: kule/departure adları. Model yabancı adları benzetince buradan düzeltilir. */
final class Meydan {
    final String kod, ad, kule, yaklasma;
    final boolean abd;
    final double enlem, boylam;

    private Meydan(String kod, String ad, String kule, String yaklasma, boolean abd, double enlem, double boylam) {
        this.enlem = enlem; this.boylam = boylam;
        this.kod = kod; this.ad = ad; this.kule = kule; this.yaklasma = yaklasma; this.abd = abd;
    }

    static final Meydan[] HEPSI = {
        new Meydan("", "Genel (meydan seçilmedi)", null, null, false, 0, 0),
        new Meydan("KSFO", "San Francisco (KSFO)", "san francisco", "norcal", true, 37.619, -122.375),
        new Meydan("KJFK", "New York JFK (KJFK)", "kennedy", "new york", true, 40.640, -73.779),
    };

    static Meydan bul(String kod) {
        for (Meydan m : HEPSI) if (m.kod.equals(kod)) return m;
        return HEPSI[0];
    }

    private static final Set<String> KULE = new HashSet<>(Arrays.asList("tower", "ground", "delivery", "ramp"));
    private static final Set<String> RADAR = new HashSet<>(Arrays.asList("departure", "approach"));
    private static final Set<String> BEKLE = new HashSet<>(Arrays.asList("wait", "weight", "week", "weak", "way"));

    /** y: düzeltilmiş kelimeler (yerinde değişir, düzeltilene * eklenir; bir yere birden çok kelime yazılabilir). */
    void duzelt(String[] y) {
        for (int i = 0; i < y.length; i++) {
            String w = y[i], s = i + 1 < y.length ? y[i + 1] : "", o = i > 0 ? y[i - 1] : "";
            // "line up and wait": "runway 1 right for wait", "line up for weak"...
            if (BEKLE.contains(w) && i > 1 && (o.equals("for") || o.equals("and") || o.equals("54") || o.equals("4"))) {
                String oo = y[i - 2];
                if (oo.equals("up") && !(o.equals("and") && w.equals("wait"))) {
                    if (!o.equals("and")) y[i - 1] = "and*";
                    if (!w.equals("wait")) y[i] = "wait*";
                } else if (!o.equals("and") && (oo.equals("left") || oo.equals("right") || oo.equals("center") || oo.equals("runway") || oo.matches("\\d{1,2}")) ) {
                    y[i - 1] = "line* up* and*";
                    if (!w.equals("wait")) y[i] = "wait*";
                }
            }
            if (w.equals("when") && (s.equals("calm") || s.matches("\\d{3}"))) y[i] = "wind*";
            if (!abd) continue;
            if (w.equals("skytravel")) y[i] = "skywest*";
            if (w.equals("unit") && s.matches("\\d{2,4}")) y[i] = "united*";
            boolean k = KULE.contains(w), r = RADAR.contains(w);
            if ((k || r) && i > 0) {
                String ad = k ? kule : yaklasma;
                if (r && o.equals(w)) continue;
                int b = i - 1;
                if (i > 1 && !tanidik(o) && !tanidik(y[i - 2]) || i > 1 && y[i - 2].equals("nor")) b = i - 2;
                String eski = b == i - 1 ? o : y[b] + " " + o;
                if (eski.equals(ad) || o.endsWith("*")) continue;
                if (b == i - 1 && tanidik(o)) continue;
                y[b] = ad.replace(" ", "* ") + "*";
                if (b == i - 2) y[i - 1] = "";
            }
        }
    }

    /** Kule adının önünde olağan duran kelimeler: bunlar bozuk meydan adı değildir. */
    private static boolean tanidik(String w) {
        // "shamrock tower" gibi: şirket adı numarasız kule önünde anlamsızdır, o yüzden şirketler tanıdık sayılmaz.
        return w.isEmpty() || Telsiz.num(w) || Telsiz.ALFA.contains(w) || Telsiz.KELIME.contains(w) || KULE.contains(w) || RADAR.contains(w)
                || w.equals("heavy") || w.equals("super");
    }
}
