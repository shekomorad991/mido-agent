package com.sherif.localagent.hands

import android.content.Context
import android.hardware.camera2.CameraManager
import android.util.Log
import java.io.File

/**
 * مساعد الكاميرا (Camera2) — هيكل المرحلة 1 (TODO).
 * في المرحلة 1 الكاميرا لسه مش متنفذة: الروتين النموذجي (تصوير وإرسال واتساب)
 * بييجي بعد ما الأساس يثبت.
 *
 * اللي جاهز دلوقتي: فحص وجود الكاميرا بس.
 * اللي لسه: فتح الكاميرا، المعاينة، التحقق من الوضعية (ثبات + وجه في الإطار)،
 * والتقاط الصور — وده هيتنفذ في مرحلة لاحقة قبل روتين التصوير.
 */
object Camera2Helper {

    private const val TAG = "MidoCamera"

    /** هل الجهاز فيه كاميرا متاحة؟ */
    fun isCameraAvailable(context: Context): Boolean {
        return try {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            manager.cameraIdList.isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * التقط [count] صور وحفظها في مجلد التطبيق.
     * TODO (بعد المرحلة 1): التنفيذ الكامل بـ Camera2 + ImageReader.
     */
    fun capturePhotos(context: Context, count: Int): Result<List<File>> {
        Log.i(TAG, "capturePhotos: لسه مش متنفذ في المرحلة 1 (مطلوب $count صور)")
        return Result.failure(NotImplementedError("التصوير لسه مش متنفذ — بييجي بعد الأساس"))
    }
}
