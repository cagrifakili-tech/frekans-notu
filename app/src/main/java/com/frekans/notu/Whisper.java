package com.frekans.notu;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** whisper.cpp köprüsü. */
final class Whisper {
    static {
        String cpu = "";
        try { cpu = new String(Files.readAllBytes(Paths.get("/proc/cpuinfo")), StandardCharsets.UTF_8); }
        catch (Exception ignored) { }
        // Yeni işlemcilerde hızlı sürüm, eskilerde uyumlu sürüm.
        System.loadLibrary(cpu.contains("asimddp") && cpu.contains("asimdhp") ? "atc_v82" : "atc");
    }

    static native long open(int fd, long offset, long length);
    static native void close(long handle);
    static native void abort(boolean value);
    private static native byte[] run(long handle, float[] pcm, int threads, int audioCtx);

    static int threads = 2;

    /** Bu telefonda en hızlı iş parçacığı sayısını ölçerek seçer (büyük/küçük çekirdekler yüzünden "çok" her zaman hızlı değil). */
    static void tune(long handle) {
        float[] x = new float[17600];
        for (int i = 0; i < x.length; i++) x[i] = (float) (0.05 * Math.sin(i * 0.1));
        run(handle, x, 2, 384);                     // ısınma
        long best = Long.MAX_VALUE;
        int max = Runtime.getRuntime().availableProcessors();
        for (int n = 2; n <= Math.min(8, max); n += 2) {
            long t = System.nanoTime();
            run(handle, x, n, 384);
            t = System.nanoTime() - t;
            if (t < best * 0.95) { best = t; threads = n; }
        }
    }

    static String transcribe(long handle, float[] pcm, boolean fast) {
        // Kısa konuşmada 30 saniyelik pencerenin tamamını işlememek hız kazandırır.
        int ctx = 0;
        if (fast) {
            int need = (int) Math.ceil(pcm.length / 16000.0 * 50) + 64;
            ctx = Math.min(1500, Math.max(768, need));
        }
        // whisper.cpp 1 saniyeden kısa sesi atlar: sessizlikle doldur.
        if (pcm.length < 17600) pcm = java.util.Arrays.copyOf(pcm, 17600);
        byte[] b = run(handle, pcm, threads, ctx);
        return b == null ? null : clean(new String(b, StandardCharsets.UTF_8));
    }

    static String clean(String s) {
        s = s.replaceAll("\\[[^\\]]*\\]|\\([^)]*\\)", " ").replaceAll("\\s+", " ").trim();
        return s.matches("[\\p{Punct}\\s]*") ? "" : s;
    }
}
