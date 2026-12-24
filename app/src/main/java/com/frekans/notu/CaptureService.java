package com.frekans.notu;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;

public class CaptureService extends Service {
    static final String STOP = "stop", MIC = "mic", CODE = "code", DATA = "data";
    private static final int RATE = 16000, MAX_QUEUE = 40;

    private static final class Clip {
        final float[] pcm; final Date at;
        Clip(float[] p, Date a) { pcm = p; at = a; }
    }

    private final LinkedBlockingDeque<Clip> queue = new LinkedBlockingDeque<>();
    private volatile boolean capturing, cancelled;
    private volatile int dropped;
    private boolean started;
    private MediaProjection projection;
    private Canli canli;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent in, int flags, int id) {
        if (in == null || STOP.equals(in.getAction())) {
            if (!started) { stopSelf(); return START_NOT_STICKY; }
            if (capturing) { capturing = false; Log.status("Kalanlar yazılıyor… (iptal için tekrar bas)"); }
            else { cancelled = true; }
            return START_NOT_STICKY;
        }
        if (started) return START_NOT_STICKY;

        boolean mic = in.getBooleanExtra(MIC, false);
        try {
            startForeground(1, notification(), mic ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    : ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            if (!mic) {
                Intent data = in.getParcelableExtra(DATA);
                projection = getSystemService(MediaProjectionManager.class)
                        .getMediaProjection(in.getIntExtra(CODE, 0), data);
                projection.registerCallback(new MediaProjection.Callback() {
                    @Override public void onStop() { capturing = false; }
                }, new Handler(Looper.getMainLooper()));
            }
            AudioRecord rec = recorder(mic);
            started = capturing = Log.running = true;
            new Thread(() -> capture(rec, mic), "ses").start();
            android.content.SharedPreferences ayar = getSharedPreferences("ayar", MODE_PRIVATE);
            Telsiz.meydan = Meydan.bul(ayar.getString("meydan", ""));
            if (!Telsiz.meydan.kod.isEmpty() && ayar.getBoolean("canli", true)) { canli = new Canli(Telsiz.meydan); canli.start(); }
            new Thread(() -> work(), "yazi").start();
        } catch (Exception e) {
            Log.running = false;
            Log.status("Başlatılamadı: " + e.getMessage());
            if (projection != null) projection.stop();
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private AudioRecord recorder(boolean mic) {
        AudioFormat f = new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build();
        int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord.Builder b = new AudioRecord.Builder().setAudioFormat(f)
                .setBufferSizeInBytes(Math.max(min, RATE * 2 * 2));
        if (mic) b.setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION);
        else b.setAudioPlaybackCaptureConfig(new AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build());
        AudioRecord r = b.build();
        if (r.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException("ses kaydı açılamadı");
        return r;
    }

    private void capture(AudioRecord rec, boolean mic) {
        Segmenter seg = new Segmenter(pcm -> {
            if (queue.size() >= MAX_QUEUE) { queue.pollFirst(); dropped++; }
            queue.add(new Clip(pcm, new Date(System.currentTimeMillis() - pcm.length * 1000L / RATE)));
        });
        short[] s = new short[1600];
        float[] x = new float[s.length];
        long zero = 0;
        boolean warned = false;
        try {
            rec.startRecording();
            while (capturing) {
                int n = rec.read(s, 0, s.length);
                if (n < 0) { Log.status("Ses okunamadı (" + n + ")"); break; }
                boolean any = false;
                for (int i = 0; i < n; i++) { x[i] = s[i] / 32768f; any |= s[i] != 0; }
                zero = any ? 0 : zero + n;
                if (zero > RATE * 20L && !warned) {
                    warned = true;
                    Log.status(mic ? "Mikrofondan ses gelmiyor"
                            : "Ses gelmiyor. Yayın çalıyorsa o uygulama yakalamaya izin vermiyor; tarayıcıyı ya da Mikrofon'u dene.");
                } else if (any && warned) { warned = false; Log.status("Dinliyor"); }
                seg.push(x, n);
                Log.level = seg.level;
            }
        } catch (Exception e) {
            Log.status("Ses hatası: " + e.getMessage());
        } finally {
            seg.flush();
            capturing = false;
            Log.level = 0;
            rec.release();
            if (projection != null) projection.stop();
        }
    }

    private void work() {
        Tanima t = null;
        try {
            Log.status("Model yükleniyor…");
            t = new Tanima(this);
            if (Telsiz.AGIRLIK.isEmpty()) try (java.io.InputStream in = getAssets().open("agirlik.txt")) { Telsiz.yukle(in); }
            if (getResources().getBoolean(R.bool.sinav)) sinav();
            Log.status("Dinliyor");
            Telsiz telsiz = new Telsiz();
            while (!cancelled && (capturing || !queue.isEmpty())) {
                Clip c = queue.poll(300, TimeUnit.MILLISECONDS);
                if (c == null) continue;
                long t0 = System.currentTimeMillis();
                Tanima.Yazi y = t.yaz(c.pcm);
                if (cancelled) break;
                for (Telsiz.Sonuc s : telsiz.cozumle(y.kelime, y.ara, c.at.getTime()))
                    Log.add(this, (s.kim == 'K' ? "K" : s.emin ? "" + s.kim : "" + Character.toLowerCase(s.kim))
                            + "\t" + s.metin + "\t" + s.asil + "\t" + s.anahtar + "\t" + s.cagri.replace("*", ""));
                float ses = c.pcm.length / (float) RATE;
                Log.status(String.format(Locale.ROOT, "%s · gecikme %.1f sn · %.1f sn ses → %.1f sn işlem · sırada %d%s",
                        capturing ? "Dinliyor" : "Kalanlar yazılıyor",
                        Math.max(0, (System.currentTimeMillis() - c.at.getTime()) / 1000f - ses), ses,
                        (System.currentTimeMillis() - t0) / 1000f, queue.size(),
                        dropped > 0 ? " · atlanan " + dropped : ""));
            }
            Log.status("Durdu");
        } catch (Throwable e) {
            android.util.Log.e("KALP", "hata", e);
            Log.status("Hata: " + e.getMessage());
        } finally {
            capturing = false;
            if (t != null) t.kapat();
            if (canli != null) canli.dur();
            Log.running = false;
            Log.changed();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
    }

    /** Yalnız otomatik sınama derlemesinde: hazır bir kaydı mikrofondan gelmiş gibi sıraya koyar. */
    private void sinav() throws java.io.IOException {
        java.io.File f = new java.io.File(getFilesDir(), "sinav.f32");
        if (!f.exists()) return;
        java.nio.FloatBuffer b = java.nio.ByteBuffer.wrap(java.nio.file.Files.readAllBytes(f.toPath()))
                .order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
        float[] x = new float[b.remaining()];
        b.get(x);
        queue.add(new Clip(x, new Date()));
    }

    private Notification notification() {
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("dinleme", "Dinleme", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, CaptureService.class).setAction(STOP),
                PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "dinleme").setSmallIcon(R.drawable.ic_app)
                .setContentTitle("KALP dinliyor").setContentIntent(open).setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Durdur", stop).build()).build();
    }

    @Override public void onDestroy() { capturing = false; super.onDestroy(); }
}
