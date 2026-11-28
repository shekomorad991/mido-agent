package com.sherif.localagent

/**
 * جسر JNI إلى llama.cpp — المرحلة 2.
 * المكتبة النيتف (llamabridge) بتتبني من app/src/main/cpp عبر CMake.
 * مصدر llama.cpp بييجي وقت البناء (CI) من الوسم المثبّت b12826 —
 * مش submodule (مسار الرفع بالمتصفح مبيقدرش يعمل gitlink)، شوف
 * خطوة Clone في .github/workflows/android.yml.
 * التوليد بيستخدم API الحديث في b12826 (batch_ext + llama_process) —
 * القديم (llama_batch_get_one / llama_decode) DEPRECATED في الوسم ده.
 */
object LlamaBridge {
    init {
        System.loadLibrary("llamabridge")
    }

    /** استقبال كل قطعة نص مولّدة فور توليدها (بيتنادى من خيط التوليد). */
    fun interface TokenCallback {
        fun onToken(text: String)
    }

    /** تحميل نموذج GGUF من مسار ملف. يرجع مقبض (handle) أو 0 عند الفشل. */
    external fun nativeLoadModel(path: String, nCtx: Int, nBatch: Int, nThreads: Int): Long

    /** تحرير النموذج والسياق. */
    external fun nativeFreeModel(handle: Long)

    /** تغيير عدد الخيوط من غير إعادة تحميل (للمسح بين 2 و4). */
    external fun nativeSetThreads(handle: Long, nThreads: Int)

    /**
     * توليد greedy مقيّد بقواعد GBNF — الناتج لازم يطابق القواعد حرفيًا
     * (JSON صحيح بالشكل المطلوب). نفس نتيجة nativeGenerate (3 قيم)، و-1 فشل.
     */
    external fun nativeGenerateJson(
        handle: Long,
        prompt: String,
        maxTokens: Int,
        grammar: String,
        callback: TokenCallback
    ): FloatArray

    /**
     * توليد greedy من برومبت. يرجع FloatArray من 3 قيم:
     * [0] TTFT بالمللي ثانية (من بداية التوليد لحد أول رمز)،
     * [1] كلمات/ثانية في فك التشفير،
     * [2] ذروة ذاكرة العملية VmHWM بالميجابايت.
     * أي قيمة -1 معناها فشل. النص المولّد بيوصل قطعة قطعة عبر callback.
     */
    external fun nativeGenerate(
        handle: Long,
        prompt: String,
        maxTokens: Int,
        callback: TokenCallback
    ): FloatArray
}
