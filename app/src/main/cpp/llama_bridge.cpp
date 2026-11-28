// ميدو — جسر JNI إلى llama.cpp (المرحلة 2، الخطوة 1: تحميل النموذج فقط).
// كل أسماء الدوال هنا اتحققت ضد llama.h في الوسم المثبّت b12826:
// - التحميل: llama_backend_init, llama_model_default_params,
//   llama_model_load_from_file, llama_init_from_model.
// - التحميل بـ mmap صراحة: model_params.load_mode = LLAMA_LOAD_MODE_MMAP
//   (حقل use_mmap القديم مش موجود في b12826).
// - الخيوط: ctx_params.n_threads / n_threads_batch (موجودة في
//   llama_context_params في b12826).
// - التنظيف: llama_free (السياق), llama_model_free, llama_backend_free.
// التوليد (tokenize/decode/sampling) ييجي في الخطوة 2 مع شاشة القياس.
#include <jni.h>
#include <android/log.h>
#include "llama.h"

#define LOG_TAG "LlamaBridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

struct BridgeHandle {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
};

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_sherif_localagent_LlamaBridge_nativeLoadModel(
        JNIEnv * env, jobject /* thiz */, jstring path,
        jint n_ctx, jint n_batch, jint n_threads) {
    const char * model_path = env->GetStringUTFChars(path, nullptr);
    if (model_path == nullptr) return 0;

    llama_backend_init();

    llama_model_params model_params = llama_model_default_params();
    model_params.load_mode = LLAMA_LOAD_MODE_MMAP;
    llama_model * model = llama_model_load_from_file(model_path, model_params);
    env->ReleaseStringUTFChars(path, model_path);
    if (model == nullptr) {
        LOGE("llama_model_load_from_file failed");
        return 0;
    }

    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = (uint32_t) n_ctx;
    ctx_params.n_batch = (uint32_t) n_batch;
    ctx_params.n_threads = n_threads;
    ctx_params.n_threads_batch = n_threads;
    llama_context * ctx = llama_init_from_model(model, ctx_params);
    if (ctx == nullptr) {
        LOGE("llama_init_from_model failed");
        llama_model_free(model);
        return 0;
    }

    auto * handle = new BridgeHandle{model, ctx};
    LOGI("model loaded: n_ctx=%d n_batch=%d n_threads=%d", (int) n_ctx, (int) n_batch, (int) n_threads);
    return reinterpret_cast<jlong>(handle);
}

JNIEXPORT void JNICALL
Java_com_sherif_localagent_LlamaBridge_nativeFreeModel(
        JNIEnv * /* env */, jobject /* thiz */, jlong handle_ptr) {
    auto * handle = reinterpret_cast<BridgeHandle *>(handle_ptr);
    if (handle == nullptr) return;
    if (handle->ctx != nullptr) llama_free(handle->ctx);
    if (handle->model != nullptr) llama_model_free(handle->model);
    delete handle;
    llama_backend_free();
}

} // extern "C"
