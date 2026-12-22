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

    static String transcribe(long handle, float[] pcm, boolean fast) {
        // Kısa konuşmada 30 saniyelik pencerenin tamamını işlememek hız kazandırır.
        int ctx = 0;
        if (fast) {
            int need = (int) Math.ceil(pcm.length / 16000.0 * 50) + 64;
            ctx = Math.min(1500, Math.max(768, need));
        }
        // whisper.cpp 1 saniyeden kısa sesi atlar: sessizlikle doldur.
        if (pcm.length < 17600) pcm = java.util.Arrays.copyOf(pcm, 17600);
        byte[] b = run(handle, pcm, Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() - 2)), ctx);
        return b == null ? null : clean(new String(b, StandardCharsets.UTF_8));
    }

    static String clean(String s) {
        s = s.replaceAll("\\[[^\\]]*\\]|\\([^)]*\\)", " ").replaceAll("\\s+", " ").trim();
        return s.matches("[\\p{Punct}\\s]*") ? "" : s;
    }
}
