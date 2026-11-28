package com.sherif.localagent

/**
 * جسر JNI إلى llama.cpp — المرحلة 2، الخطوة 1: تحميل النموذج فقط.
 * المكتبة النيتف (llamabridge) بتتبني من app/src/main/cpp عبر CMake.
 * مصدر llama.cpp بييجي وقت البناء (CI) من الوسم المثبّت b12826 —
 * مش submodule (مسار الرفع بالمتصفح مبيقدرش يعمل gitlink)، شوف
 * خطوة Clone في .github/workflows/android.yml.
 * التوليد (nativeGenerate) ييجي في الخطوة 2 مع شاشة القياس.
 */
object LlamaBridge {
    init {
        System.loadLibrary("llamabridge")
    }

    /** تحميل نموذج GGUF من مسار ملف. يرجع مقبض (handle) أو 0 عند الفشل. */
    external fun nativeLoadModel(path: String, nCtx: Int, nBatch: Int, nThreads: Int): Long

    /** تحرير النموذج والسياق. */
    external fun nativeFreeModel(handle: Long)
}
