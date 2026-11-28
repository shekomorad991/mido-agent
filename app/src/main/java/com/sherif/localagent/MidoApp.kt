package com.sherif.localagent

import android.app.Application
import com.sherif.localagent.channel.ChannelState
import com.sherif.localagent.memory.AppDatabase

/**
 * نقطة بداية التطبيق.
 * هنا بيتعمل قاعدة البيانات المحلية (Room) مرة واحدة وتتشارك مع باقي الطبقات.
 */
class MidoApp : Application() {

    /** قاعدة بيانات ميدو المحلية — كلها على الجهاز، مفيش حاجة بتطلع برّه. */
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    override fun onCreate() {
        super.onCreate()
        // حالة القناة المحفوظة (مفعلة/مطفية، وضع USB) — قبل ما الخدمة تقراها.
        ChannelState.init(this)
        // لا شغل تقيل هنا — ميدو خفيف: الخدمة بتتفتح من الشاشة الرئيسية بس.
    }
}
