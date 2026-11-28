package com.sherif.localagent.channel

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** حالة مهمة قناة — العميل بيتابعها بالـ polling على GET /jobs/{id}. */
enum class ChannelJobStatus { RUNNING, AWAITING_APPROVAL, DONE, DENIED, EXPIRED }

data class ChannelJob(
    val id: String,
    val command: String,
    val status: ChannelJobStatus,
    val result: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * سجل مهام القناة (في الذاكرة بس — مش Room: المهمة بتنتهي بانتهاء
 * الجلسة، والتنفيذ نفسه متسجل أصلًا في جدول logs).
 */
object ChannelJobs {
    private const val MAX_AGE_MS = 10 * 60 * 1000L

    private val jobs = ConcurrentHashMap<String, ChannelJob>()
    private val waiters = ConcurrentHashMap<String, CompletableDeferred<ChannelJob>>()

    fun create(command: String): ChannelJob {
        prune()
        val job = ChannelJob(
            id = UUID.randomUUID().toString(),
            command = command,
            status = ChannelJobStatus.RUNNING
        )
        jobs[job.id] = job
        waiters[job.id] = CompletableDeferred()
        ChannelEvents.emit(ChannelEvent(type = "job", id = job.id, text = "running"))
        return job
    }

    fun get(id: String): ChannelJob? = jobs[id]

    fun setStatus(id: String, status: ChannelJobStatus, result: String? = null) {
        val old = jobs[id] ?: return
        val updated = old.copy(
            status = status,
            result = result ?: old.result,
            updatedAt = System.currentTimeMillis()
        )
        jobs[id] = updated
        ChannelEvents.emit(ChannelEvent(type = "job", id = id, text = status.name.lowercase()))
    }

    /**
     * أنهِ المهمة بنتيجة — لو حالتها النهائية رفض/انتهاء وقت، الحالة
     * بتفضل زي ما هي (مش DONE)، بس اللي مستني الـ await بيصحى برضه.
     */
    fun complete(id: String, result: String) {
        val old = jobs[id] ?: return
        val terminal = old.status == ChannelJobStatus.DENIED || old.status == ChannelJobStatus.EXPIRED
        val updated = if (terminal) {
            old.copy(updatedAt = System.currentTimeMillis())
        } else {
            old.copy(status = ChannelJobStatus.DONE, result = result, updatedAt = System.currentTimeMillis())
        }
        jobs[id] = updated
        ChannelEvents.emit(ChannelEvent(type = "job", id = id, text = updated.status.name.lowercase()))
        waiters[id]?.complete(updated)
    }

    /** استنى نتيجة المهمة لحد timeout — بيرجع null لو خلص الوقت (العميل يعمل polling). */
    suspend fun await(id: String, timeoutMs: Long): ChannelJob? {
        val deferred = waiters[id] ?: return get(id)
        return withTimeoutOrNull(timeoutMs) { deferred.await() }
    }

    private fun prune() {
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        jobs.entries.removeIf { it.value.updatedAt < cutoff }
        waiters.entries.removeIf { jobs[it.key] == null }
    }
}
