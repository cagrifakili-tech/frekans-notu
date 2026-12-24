package com.frekans.notu;

/** 16 kHz sesi telsiz konuşmalarına böler: ses yükselince başlar, kısa sessizlikte biter; uzun konuşmada ilk küçük arada böler. */
final class Segmenter {
    interface Out { void segment(float[] pcm); }

    private static final int F = 480;                 // 30 ms
    private static final int PRE = 10, HANG = 12, KISA = 5, UZUN = 9_000 / 30, MIN = 10, MAX = 20_000 / 30;

    private final Out out;
    private final float[] frame = new float[F];
    private final float[] pre = new float[PRE * F];
    private final float[] seg = new float[(PRE + MAX) * F];
    private int fill, preN, segN, frames, loud, quiet, onset;
    private boolean on;
    private final float[] recent = new float[8_000 / 30];   // son 8 saniyenin ses düzeyleri
    private int recentN;
    volatile float level;

    Segmenter(Out out) { this.out = out; }

    void push(float[] x, int n) {
        for (int i = 0; i < n; i++) {
            frame[fill++] = x[i];
            if (fill == F) { fill = 0; step(); }
        }
    }

    private void step() {
        double e = 0;
        for (float v : frame) e += v * v;
        float r = (float) Math.sqrt(e / F);
        level = r;
        // Taban gürültü = son 8 saniyenin en sessiz anı; sürekli cızırtı böylece konuşma sayılmaz.
        recent[(recentN++ & 0x7fffffff) % recent.length] = r;
        float floor = r;
        for (int i = Math.min(recentN, recent.length) - 1; i >= 0; i--) floor = Math.min(floor, recent[i]);
        boolean voice = r > Math.max(0.006f, floor * 2f);

        if (!on) {
            onset = voice ? onset + 1 : 0;
            if (preN == PRE) { System.arraycopy(pre, F, pre, 0, (PRE - 1) * F); preN--; }
            System.arraycopy(frame, 0, pre, preN++ * F, F);
            if (onset >= 3) {
                on = true; loud = onset; quiet = 0; frames = 0;
                System.arraycopy(pre, 0, seg, 0, preN * F);
                segN = preN * F; preN = 0;
            }
            return;
        }
        System.arraycopy(frame, 0, seg, segN, F);
        segN += F; frames++;
        if (voice) { loud++; quiet = 0; } else quiet++;
        if (quiet >= (frames > UZUN ? KISA : HANG) || frames >= MAX) flush();
    }

    void flush() {
        if (on && loud >= MIN) out.segment(java.util.Arrays.copyOf(seg, segN));
        on = false; onset = 0; segN = 0; preN = 0;
    }
}
