#include <jni.h>
#include <whisper.h>
#include <string>
#include <vector>
#include <atomic>
static std::atomic<bool> cancelled{false};
extern "C" JNIEXPORT void JNICALL Java_app_fidelkeys_voice_NativeVoice_cancel(JNIEnv*, jobject) { cancelled.store(true); }
extern "C" JNIEXPORT void JNICALL Java_app_fidelkeys_voice_NativeVoice_reset(JNIEnv*, jobject) { cancelled.store(false); }
extern "C" JNIEXPORT jbyteArray JNICALL Java_app_fidelkeys_voice_NativeVoice_decode(JNIEnv* env, jobject, jstring path, jfloatArray audio) {
    const char* p = env->GetStringUTFChars(path, nullptr);
    auto cp = whisper_context_default_params(); cp.use_gpu = false;
    auto* ctx = whisper_init_from_file_with_params(p, cp);
    env->ReleaseStringUTFChars(path, p);
    if (!ctx) return nullptr;
    std::vector<float> samples(env->GetArrayLength(audio));
    env->GetFloatArrayRegion(audio, 0, samples.size(), samples.data());
    auto params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.language = "am"; params.translate = false; params.n_threads = 2;
    params.print_progress = false; params.print_realtime = false; params.print_timestamps = false;
    params.no_context = true; params.abort_callback = [](void*) { return cancelled.load(); };
    std::string result;
    int rc = cancelled.load() ? -1 : whisper_full(ctx, params, samples.data(), samples.size());
    if (rc == 0) for (int i=0; i<whisper_full_n_segments(ctx); ++i) result += whisper_full_get_segment_text(ctx,i);
    whisper_free(ctx);
    if (rc != 0) return nullptr;
    auto bytes = env->NewByteArray(result.size());
    if (bytes) env->SetByteArrayRegion(bytes,0,result.size(),reinterpret_cast<const jbyte*>(result.data()));
    return bytes;
}
