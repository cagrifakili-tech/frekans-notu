package com.frekans.notu;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Yazılan metin ve durum; servis yazar, ekran okur. */
final class Log {
    static volatile boolean running;
    static volatile String status = "Hazır";
    static volatile float level;
    static Runnable listener;                       // yalnızca ana iş parçacığı
    private static final Handler UI = new Handler(Looper.getMainLooper());

    static File file(Context c) { return new File(c.getFilesDir(), "kayit.txt"); }

    static synchronized String read(Context c) {
        try { return new String(Files.readAllBytes(file(c).toPath()), StandardCharsets.UTF_8); }
        catch (Exception e) { return ""; }
    }

    static synchronized void add(Context c, String line) {
        if (c.getResources().getBoolean(R.bool.sinav)) android.util.Log.i("KALP", "SATIR " + line);
        try (FileOutputStream o = new FileOutputStream(file(c), true)) {
            o.write((line + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { status = "Kaydedilemedi: " + e.getMessage(); }
        changed();
    }

    static synchronized void clear(Context c) { file(c).delete(); changed(); }

    static void status(String s) { android.util.Log.i("KALP", s); status = s; changed(); }

    static void changed() { UI.post(() -> { if (listener != null) listener.run(); }); }
}
