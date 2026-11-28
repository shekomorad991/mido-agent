package com.sherif.localagent.channel

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.serialization.Serializable

/** حدث واحد بيتبث عبر /events (SSE): حالة مهمة، طلب موافقة، سطر سجل. */
@Serializable
data class ChannelEvent(
    val type: String,           // "job" | "approval" | "log"
    val id: String? = null,
    val text: String? = null,
    val at: Long = System.currentTimeMillis()
)

/** بث أحداث القناة — من غير replay: اللي يتصل متأخر مبياخدش القديم. */
object ChannelEvents {
    private val _flow = MutableSharedFlow<ChannelEvent>(replay = 0, extraBufferCapacity = 64)
    val flow: SharedFlow<ChannelEvent> = _flow

    fun emit(event: ChannelEvent) {
        _flow.tryEmit(event)
    }
}
