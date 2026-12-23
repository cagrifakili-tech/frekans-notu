#include <jni.h>
#include <unistd.h>
#include <atomic>
#include <string>
#include "whisper.h"

// Modeli APK içindeki yerinden (fd + başlangıç + uzunluk) okur; ayrıca kopyalamaz.
struct Src { int fd; off64_t pos, end; };
static size_t src_read(void *c, void *out, size_t n) {
    auto *s = (Src *) c; size_t done = 0;
    while (done < n && s->pos < s->end) {
        size_t want = n - done;
        if ((off64_t) want > s->end - s->pos) want = (size_t) (s->end - s->pos);
        ssize_t r = pread64(s->fd, (char *) out + done, want, s->pos);
        if (r <= 0) break;
        done += r; s->pos += r;
    }
    return done;
}
static bool src_eof(void *c) { auto *s = (Src *) c; return s->pos >= s->end; }
static void src_close(void *) {}

static std::atomic<bool> g_abort{false};

extern "C" JNIEXPORT jlong JNICALL
Java_com_frekans_notu_Whisper_open(JNIEnv *, jclass, jint fd, jlong off, jlong len) {
    Src s{fd, (off64_t) off, (off64_t) (off + len)};
    whisper_model_loader l{&s, src_read, src_eof, src_close};
    whisper_context_params p = whisper_context_default_params();
    p.use_gpu = false;
    return (jlong) whisper_init_with_params(&l, p);
}

extern "C" JNIEXPORT void JNICALL
Java_com_frekans_notu_Whisper_close(JNIEnv *, jclass, jlong h) { whisper_free((whisper_context *) h); }

extern "C" JNIEXPORT void JNICALL
Java_com_frekans_notu_Whisper_abort(JNIEnv *, jclass, jboolean v) { g_abort = v; }

// UTF-8 bayt dizisi döner; yarım karakterler JVM'yi çökertmesin diye String'i Java kurar.
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_frekans_notu_Whisper_run(JNIEnv *env, jclass, jlong h, jfloatArray pcm, jint threads, jint audioCtx) {
    auto *ctx = (whisper_context *) h;
    whisper_full_params p = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    p.n_threads = threads;
    p.language = "en";
    p.translate = false;
    p.no_context = true;
    p.no_timestamps = true;
    p.single_segment = true;
    p.suppress_blank = true;
    p.temperature_inc = 0.0f;   // takılınca tekrar tekrar deneyip telefonu kilitlemesin
    p.audio_ctx = audioCtx;
    p.print_progress = p.print_realtime = p.print_timestamps = p.print_special = false;
    p.abort_callback = [](void *) { return g_abort.load(); };

    jsize n = env->GetArrayLength(pcm);
    // Süreye göre üst sınır: model aynı şeyi tekrarlamaya başlarsa zaman kaybettirmesin.
    p.max_tokens = 16 + (int) (n / 16000.0f * 9);
    jfloat *d = env->GetFloatArrayElements(pcm, nullptr);
    int rc = whisper_full(ctx, p, d, n);
    env->ReleaseFloatArrayElements(pcm, d, JNI_ABORT);
    if (rc != 0) return nullptr;
    std::string out;
    for (int i = 0; i < whisper_full_n_segments(ctx); i++) out += whisper_full_get_segment_text(ctx, i);
    jbyteArray r = env->NewByteArray((jsize) out.size());
    env->SetByteArrayRegion(r, 0, (jsize) out.size(), (const jbyte *) out.data());
    return r;
}
