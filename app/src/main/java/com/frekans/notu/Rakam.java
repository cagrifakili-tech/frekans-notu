package com.frekans.notu;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * "ONE THREE THREE DECIMAL THREE NINE" → "133.39", "FORTY SIX TWENTY THREE" → "4623".
 * Yalnız yazım biçimi değişir, hiçbir rakam atılmaz ya da eklenmez.
 */
final class Rakam {
    /** Yazıya çevrilen parça ve geldiği kelimeler [bas, son). */
    static final class Parca {
        final String yazi; final int bas, son;
        Parca(String y, int b, int s) { yazi = y; bas = b; son = s; }
    }

    private static final List<String> BIR = Arrays.asList("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine");
    private static final List<String> ONLU = Arrays.asList("ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
            "seventeen", "eighteen", "nineteen");
    private static final List<String> ONLAR = Arrays.asList("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety");

    static String temiz(String w) { return w.toLowerCase(Locale.ROOT).replaceAll("^[^\\p{L}0-9]+|[^\\p{L}0-9]+$", ""); }

    /** Kelimenin rakam karşılığı ya da null. Onluklar ("forty") arkasından birlik gelirse iki kelime birlikte okunur. */
    private static String oku(String w) {
        if (w.equals("niner")) return "9";
        if (BIR.contains(w)) return "" + BIR.indexOf(w);
        if (ONLU.contains(w)) return "" + (10 + ONLU.indexOf(w));
        if (ONLAR.contains(w)) return ONLAR.indexOf(w) + 2 + "0";
        return w.matches("\\d+") ? w : null;
    }

    static List<Parca> cevir(String[] ham) {
        String[] w = new String[ham.length];
        for (int i = 0; i < w.length; i++) w[i] = temiz(ham[i]);
        List<Parca> o = new ArrayList<>();
        for (int i = 0; i < w.length; ) {
            if (oku(w[i]) == null) { if (!w[i].isEmpty()) o.add(new Parca(w[i], i, i + 1)); i++; continue; }
            String once = i > 0 ? w[i - 1] : "";
            StringBuilder b = new StringBuilder();
            int j = i;
            j = topla(w, j, 99, b);
            String g = b.toString(), x = j < w.length ? w[j] : "";
            boolean devam = j + 1 < w.length && oku(w[j + 1]) != null;
            if (devam && (x.equals("decimal") || x.equals("point"))) {
                StringBuilder k = new StringBuilder();
                int q = topla(w, j + 1, 3, k);
                int bol = Math.max(0, g.length() - 3);                          // "722 133.390"
                if (bol > 0) o.add(new Parca(g.substring(0, bol), i, j));
                o.add(new Parca(g.substring(bol) + "." + k, i, q));
                i = q;
            } else if (x.equals("thousand") && g.length() <= 2) {
                int v = Integer.parseInt(g) * 1000;
                j++;
                if (j + 1 < w.length && BIR.indexOf(w[j]) > 0 && w[j + 1].equals("hundred")) { v += BIR.indexOf(w[j]) * 100; j += 2; }
                o.add(new Parca(String.valueOf(v), i, j));
                i = j;
            } else if (x.equals("hundred") && g.length() == 1 && !g.equals("0")) {
                o.add(new Parca(g + "00", i, j + 1));
                i = j + 1;
            } else if (g.matches("1(1[89]|2\\d|3[0-6])\\d\\d[05]")) {         // 133860 → 133.860: ondalık söylenmeden okunan frekans
                o.add(new Parca(g.substring(0, 3) + "." + g.substring(3), i, j));
                i = j;
            } else {
                int n = once.equals("heading") || once.equals("level") ? 3 : once.equals("runway") ? 2 : once.equals("squawk") ? 4
                        : once.equals("qnh") || once.equals("altimeter") ? (g.startsWith("1") ? 4 : once.equals("qnh") ? 3 : 4) : g.length();
                // "runway 1 left" gibi tek rakamlı pist olduğu gibi kalır.
                if (g.length() > n) { o.add(new Parca(g.substring(0, n), i, j)); o.add(new Parca(g.substring(n), i, j)); }
                else o.add(new Parca(g, i, j));
                i = j;
            }
        }
        return o;
    }

    private static int topla(String[] w, int j, int enCok, StringBuilder b) {
        while (j < w.length && b.length() < enCok) {
            String r = oku(w[j]);
            if (r == null) break;
            if (ONLAR.contains(w[j]) && j + 1 < w.length && BIR.indexOf(w[j + 1]) > 0) { b.append(r.charAt(0)).append(BIR.indexOf(w[j + 1])); j += 2; }
            else if (ONLAR.contains(w[j]) && j + 1 < w.length && w[j + 1].matches("[1-9]")) { b.append(r.charAt(0)).append(w[j + 1]); j += 2; }
            else { b.append(r); j++; }
        }
        return j;
    }

    static String cevir(String s) {
        StringBuilder b = new StringBuilder();
        for (Parca p : cevir(s.trim().split("\\s+"))) b.append(b.length() > 0 ? " " : "").append(p.yazi);
        return b.toString();
    }
}
