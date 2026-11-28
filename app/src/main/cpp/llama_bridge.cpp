// ميدو — جسر JNI إلى llama.cpp (المرحلة 2).
// كل أسماء الدوال هنا اتحققت ضد llama.h في الوسم المثبّت b12826:
// - التحميل: llama_backend_init, llama_model_default_params,
//   llama_model_load_from_file, llama_init_from_model, llama_model_get_vocab.
// - التحميل بـ mmap صراحة: model_params.load_mode = LLAMA_LOAD_MODE_MMAP
//   (حقل use_mmap القديم مش موجود في b12826).
// - الخيوط: ctx_params.n_threads / n_threads_batch، وllama_set_n_threads
//   لتغييرها من غير إعادة تحميل (للمسح بين 2 و4 خيوط).
// - التوليد (API الحديث في b12826 — القديم DEPRECATED):
//   llama_tokenize, llama_batch_ext_init/add_token/set_pos/
//   set_output_logits/clear/free, llama_process(ctx, LLAMA_PROCESS_TYPE_DECODE),
//   llama_sampler_chain_default_params/init/add, llama_sampler_init_greedy,
//   llama_sampler_sample, llama_vocab_is_eog, llama_token_to_piece,
//   llama_sampler_free.
// - التوليد المقيّد (للمخ المحلي): llama_sampler_init_grammar
//   (GBNF — بيرجع NULL لو القواعد فيها خطأ) — بيتحط في السلسلة قبل greedy.
// - مسح ذاكرة KV قبل كل توليد: llama_get_memory + llama_memory_clear
//   (اسم kv_cache اتغير لـ memory في الوسم ده).
// - ذروة الذاكرة: VmHWM من /proc/self/status (بتتقري في نهاية التوليد).
#include <jni.h>
#include <android/log.h>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <string>
#include <vector>
#include "llama.h"

#define LOG_TAG "LlamaBridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

struct BridgeHandle {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    const llama_vocab * vocab = nullptr;
};

namespace {

// ذروة ذاكرة العملية (VmHWM) بالميجابايت، أو -1 لو مش متاحة.
float peak_ram_mb() {
    FILE * f = fopen("/proc/self/status", "r");
    if (f == nullptr) return -1.0f;
    char line[256];
    float mb = -1.0f;
    while (fgets(line, sizeof(line), f) != nullptr) {
        if (strncmp(line, "VmHWM:", 6) == 0) {
            long kb = 0;
            if (sscanf(line + 6, "%ld", &kb) == 1) mb = (float) kb / 1024.0f;
            break;
        }
    }
    fclose(f);
    return mb;
}

jfloatArray make_result(JNIEnv * env, float ttft_ms, float tok_per_sec, float ram_mb) {
    jfloatArray out = env->NewFloatArray(3);
    if (out == nullptr) return nullptr;
    float vals[3] = {ttft_ms, tok_per_sec, ram_mb};
    env->SetFloatArrayRegion(out, 0, 3, vals);
    return out;
}

// قلب التوليد — بيستخدمه nativeGenerate (حر) وnativeGenerateJson (مقيّد بقواعد GBNF).
// grammar_str == nullptr يعني توليد حر. prompt_text لازم يفضل صالح لحد ما ترجع.
jfloatArray generate_impl(
        JNIEnv * env, BridgeHandle * handle, const char * prompt_text,
        jint max_tokens, jobject callback, const char * grammar_str) {
    jmethodID on_token = nullptr;
    if (callback != nullptr) {
        jclass cb_class = env->GetObjectClass(callback);
        if (cb_class != nullptr) {
            on_token = env->GetMethodID(cb_class, "onToken", "(Ljava/lang/String;)V");
        }
    }

    using clock = std::chrono::steady_clock;
    auto t0 = clock::now();
    float ttft_ms = -1.0f;
    float tok_per_sec = -1.0f;
    int n_generated = 0;

    // مهم: مسح ذاكرة KV قبل كل توليد جديد. من غيره، رموز البرومبت
    // (المواضع 0..n-1) بتتصادم مع رموز التوليد السابق في نفس السياق،
    // وllama_process بيرفض الدفعة (رجع ≠ 0) — ده سبب فشل تشغيل 4 خيوط
    // في أول قياس على الهاتف (التشغيل الأول على سياق نظيف نجح، التاني فشل).
    llama_memory_clear(llama_get_memory(handle->ctx), true);

    // 1) ترميز البرومبت (BOS/EOS حسب إعدادات النموذج).
    std::vector<llama_token> prompt_tokens(1024);
    int n_prompt = llama_tokenize(
            handle->vocab, prompt_text, (int32_t) strlen(prompt_text),
            prompt_tokens.data(), (int32_t) prompt_tokens.size(), true, false);
    if (n_prompt <= 0) {
        LOGE("llama_tokenize failed: %d", n_prompt);
        return make_result(env, -1.0f, -1.0f, peak_ram_mb());
    }

    // 2) دفعة البرومبت: كل الرموز بمواضعها، وlogits للرمز الأخير بس.
    llama_batch_ext * batch = llama_batch_ext_init(handle->ctx);
    if (batch == nullptr) return make_result(env, -1.0f, -1.0f, peak_ram_mb());
    for (int i = 0; i < n_prompt; i++) {
        int32_t idx = llama_batch_ext_add_token(batch, 0, prompt_tokens[i]);
        if (idx < 0) {
            LOGE("llama_batch_ext_add_token failed: %d", (int) idx);
            llama_batch_ext_free(batch);
            return make_result(env, -1.0f, -1.0f, peak_ram_mb());
        }
        llama_pos pos = i;
        llama_batch_ext_set_pos(batch, idx, &pos);
        if (i == n_prompt - 1) llama_batch_ext_set_output_logits(batch, idx, true);
    }

    // 3) معالجة البرومبت (prompt processing).
    if (llama_process(handle->ctx, LLAMA_PROCESS_TYPE_DECODE, batch) != 0) {
        LOGE("llama_process (prompt) failed");
        llama_batch_ext_free(batch);
        return make_result(env, -1.0f, -1.0f, peak_ram_mb());
    }

    // 4) سلسلة العيّنة: القواعد (لو موجودة) بتقيّد الرموز المسموحة،
    // وgreedy بيختار أعلاها احتمالًا — توليد حتمي، نفس النتيجة كل مرة.
    auto sparams = llama_sampler_chain_default_params();
    llama_sampler * smpl = llama_sampler_chain_init(sparams);
    if (smpl == nullptr) {
        llama_batch_ext_free(batch);
        return make_result(env, -1.0f, -1.0f, peak_ram_mb());
    }
    if (grammar_str != nullptr) {
        llama_sampler * grammar =
                llama_sampler_init_grammar(handle->vocab, grammar_str, "root");
        if (grammar == nullptr) {
            LOGE("llama_sampler_init_grammar failed — bad GBNF");
            llama_sampler_free(smpl);
            llama_batch_ext_free(batch);
            return make_result(env, -1.0f, -1.0f, peak_ram_mb());
        }
        llama_sampler_chain_add(smpl, grammar);
    }
    llama_sampler_chain_add(smpl, llama_sampler_init_greedy());

    // 5) حلقة التوليد: عيّنة → نص → أضف الرمز للدفعة → معالجة.
    int n_cur = n_prompt;
    auto t_first = t0;
    while (n_generated < max_tokens) {
        llama_token id = llama_sampler_sample(smpl, handle->ctx, -1);
        if (n_generated == 0) t_first = clock::now();
        if (llama_vocab_is_eog(handle->vocab, id)) break;

        if (on_token != nullptr) {
            char piece[64];
            int n_piece = llama_token_to_piece(
                    handle->vocab, id, piece, (int) sizeof(piece), 0, true);
            if (n_piece > 0) {
                jstring text = env->NewStringUTF(std::string(piece, (size_t) n_piece).c_str());
                if (text != nullptr) {
                    env->CallVoidMethod(callback, on_token, text);
                    env->DeleteLocalRef(text);
                }
            }
        }
        n_generated++;
        if (n_generated >= max_tokens) break;

        llama_batch_ext_clear(batch);
        int32_t idx = llama_batch_ext_add_token(batch, 0, id);
        if (idx < 0) break;
        llama_pos pos = n_cur;
        llama_batch_ext_set_pos(batch, idx, &pos);
        llama_batch_ext_set_output_logits(batch, idx, true);
        if (llama_process(handle->ctx, LLAMA_PROCESS_TYPE_DECODE, batch) != 0) break;
        n_cur++;
    }

    auto t_end = clock::now();
    llama_sampler_free(smpl);
    llama_batch_ext_free(batch);

    // TTFT = من بداية التوليد لحد أول رمز. كلمات/ثانية = رموز التوليد
    // على زمن فك التشفير (من أول رمز لآخر رمز).
    ttft_ms = (float) std::chrono::duration_cast<std::chrono::milliseconds>(t_first - t0).count();
    double decode_s = std::chrono::duration<double>(t_end - t_first).count();
    if (n_generated > 0) tok_per_sec = (float) (n_generated / (decode_s > 0.001 ? decode_s : 0.001));

    LOGI("generated %d tokens: ttft=%.0f ms, tok/s=%.2f", n_generated, ttft_ms, tok_per_sec);
    return make_result(env, ttft_ms, tok_per_sec, peak_ram_mb());
}

} // namespace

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

    auto * handle = new BridgeHandle{model, ctx, llama_model_get_vocab(model)};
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

JNIEXPORT void JNICALL
Java_com_sherif_localagent_LlamaBridge_nativeSetThreads(
        JNIEnv * /* env */, jobject /* thiz */, jlong handle_ptr, jint n_threads) {
    auto * handle = reinterpret_cast<BridgeHandle *>(handle_ptr);
    if (handle == nullptr || handle->ctx == nullptr) return;
    llama_set_n_threads(handle->ctx, n_threads, n_threads);
    LOGI("threads set to %d", (int) n_threads);
}

JNIEXPORT jfloatArray JNICALL
Java_com_sherif_localagent_LlamaBridge_nativeGenerate(
        JNIEnv * env, jobject /* thiz */, jlong handle_ptr, jstring prompt,
        jint max_tokens, jobject callback) {
    auto * handle = reinterpret_cast<BridgeHandle *>(handle_ptr);
    if (handle == nullptr || handle->ctx == nullptr || handle->vocab == nullptr) {
        return make_result(env, -1.0f, -1.0f, -1.0f);
    }
    const char * prompt_text = env->GetStringUTFChars(prompt, nullptr);
    if (prompt_text == nullptr) return make_result(env, -1.0f, -1.0f, -1.0f);
    jfloatArray out = generate_impl(env, handle, prompt_text, max_tokens, callback, nullptr);
    env->ReleaseStringUTFChars(prompt, prompt_text);
    return out;
}

JNIEXPORT jfloatArray JNICALL
Java_com_sherif_localagent_LlamaBridge_nativeGenerateJson(
        JNIEnv * env, jobject /* thiz */, jlong handle_ptr, jstring prompt,
        jint max_tokens, jstring grammar, jobject callback) {
    auto * handle = reinterpret_cast<BridgeHandle *>(handle_ptr);
    if (handle == nullptr || handle->ctx == nullptr || handle->vocab == nullptr) {
        return make_result(env, -1.0f, -1.0f, -1.0f);
    }
    const char * prompt_text = env->GetStringUTFChars(prompt, nullptr);
    if (prompt_text == nullptr) return make_result(env, -1.0f, -1.0f, -1.0f);
    const char * grammar_str = env->GetStringUTFChars(grammar, nullptr);
    if (grammar_str == nullptr) {
        env->ReleaseStringUTFChars(prompt, prompt_text);
        return make_result(env, -1.0f, -1.0f, -1.0f);
    }
    jfloatArray out = generate_impl(env, handle, prompt_text, max_tokens, callback, grammar_str);
    env->ReleaseStringUTFChars(grammar, grammar_str);
    env->ReleaseStringUTFChars(prompt, prompt_text);
    return out;
}

} // extern "C"
