package com.frekans.notu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** "ONE THREE THREE DECIMAL THREE NINE ZERO" → "133.390". Yalnız yazım biçimi değişir, hiçbir rakam atılmaz ya da eklenmez. */
final class Rakam {
    private static final String[] AD = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine"};

    private static int rakam(String w) {
        if (w.equals("niner")) return 9;
        for (int i = 0; i < 10; i++) if (AD[i].equals(w)) return i;
        return w.length() == 1 && Character.isDigit(w.charAt(0)) ? w.charAt(0) - '0' : -1;
    }

    static String cevir(String s) {
        String[] w = s.toLowerCase(Locale.ROOT).trim().split("\\s+");
        List<String> o = new ArrayList<>();
        for (int i = 0; i < w.length; ) {
            if (rakam(w[i]) < 0) { o.add(w[i++]); continue; }
            String once = i > 0 ? w[i - 1] : "";
            StringBuilder b = new StringBuilder();
            int j = i;
            while (j < w.length && rakam(w[j]) >= 0) b.append(rakam(w[j++]));
            String g = b.toString(), x = j < w.length ? w[j] : "";
            boolean devam = j + 1 < w.length && rakam(w[j + 1]) >= 0;
            if (devam && (x.equals("decimal") || x.equals("point") && g.length() >= 3)) {
                StringBuilder k = new StringBuilder();
                int q = j + 1;
                while (q < w.length && rakam(w[q]) >= 0 && k.length() < 3) k.append(rakam(w[q++]));
                if (g.length() > 3) o.add(g.substring(0, g.length() - 3));       // "722 133.390"
                o.add(g.substring(Math.max(0, g.length() - 3)) + "." + k);
                i = q;
            } else if (x.equals("thousand") && g.length() <= 2) {
                int v = Integer.parseInt(g) * 1000;
                j++;
                if (j + 1 < w.length && rakam(w[j]) > 0 && w[j + 1].equals("hundred")) { v += rakam(w[j]) * 100; j += 2; }
                o.add(String.valueOf(v));
                i = j;
            } else if (x.equals("hundred") && g.length() == 1 && !g.equals("0")) {
                o.add(g + "00");
                i = j + 1;
            } else {
                int n = once.equals("heading") || once.equals("level") ? 3 : once.equals("runway") ? 2 : once.equals("squawk") ? 4
                        : once.equals("qnh") ? (g.startsWith("1") ? 4 : 3) : g.length();
                if (g.length() > n) { o.add(g.substring(0, n)); o.add(g.substring(n)); } else o.add(g);
                i = j;
            }
        }
        return String.join(" ", o);
    }
}
