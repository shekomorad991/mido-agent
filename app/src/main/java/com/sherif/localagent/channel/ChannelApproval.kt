package com.sherif.localagent.channel

import com.sherif.localagent.memory.AppDatabase
import com.sherif.localagent.memory.Fact
import com.sherif.localagent.memory.Lesson
import com.sherif.localagent.memory.Routine
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withTimeoutOrNull

/** طلب موافقة معلّق — بيظهر في واجهة القناة على التليفون للموافقة أو الرفض. */
data class ApprovalRequest(
    val id: String,
    val description: String,
    val kind: ChannelApproval.ApprovalKind,
    /** بيانات إضافية حسب النوع: WRITE_SCOPE ← tokenHash؛ ESCALATION ← task/decision_proposal/lesson_proposal؛ HELP ← kind/title/content. */
    val payload: Map<String, String> = emptyMap(),
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * بوابة الموافقة — النقطة الوحيدة اللي بتكمل الانتظار أو بتطبّق الأثر الجانبي.
 * - أمر لا رجعة فيه: TaskRunner بيستنى هنا 120 ث والـ Mutex ممسوك؛ الرفض أو
 *   انتهاء الوقت بيتسجل كفشل صريح، وحالة المهمة بتبقى DENIED/EXPIRED.
 * - صلاحية كتابة: العميل بياخد 403 وبيرجع يجرب بعد ما شريف يوافق هنا.
 * - تصعيد/مساعدة: المحتوى جاي من برّه ومش موثوق — الدرس أو المساعدة
 *   بيتحفظوا بس بعد موافقة شريف هنا، ومفيش حاجة بتتنفذ تلقائيًا أبدًا.
 */
object ChannelApproval {
    /** نوع طلب الموافقة المعلّق على التليفون. */
    enum class ApprovalKind { COMMAND, WRITE_SCOPE, ESCALATION, HELP }

    const val APPROVAL_TIMEOUT_MS = 120_000L

    private val _pending = MutableStateFlow<List<ApprovalRequest>>(emptyList())
    val pending: StateFlow<List<ApprovalRequest>> = _pending

    private val waiters = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()

    /** استنى موافقة شريف على فعل لا رجعة فيه — بيرجع true لو وافق في 120 ث. */
    suspend fun requestApproval(
        jobId: String?,
        description: String,
        kind: ApprovalKind = ApprovalKind.COMMAND
    ): Boolean {
        val id = jobId ?: UUID.randomUUID().toString()
        val deferred = CompletableDeferred<Boolean>()
        waiters[id] = deferred
        _pending.value = _pending.value + ApprovalRequest(id, description, kind)
        if (jobId != null) ChannelJobs.setStatus(jobId, ChannelJobStatus.AWAITING_APPROVAL)
        ChannelEvents.emit(ChannelEvent(type = "approval", id = id, text = "awaiting_approval"))
        val completed = withTimeoutOrNull(APPROVAL_TIMEOUT_MS) { deferred.await() }
        waiters.remove(id)
        _pending.value = _pending.value.filterNot { it.id == id }
        val approved = completed == true
        if (jobId != null) {
            ChannelJobs.setStatus(
                jobId,
                when {
                    approved -> ChannelJobStatus.RUNNING
                    completed == null -> ChannelJobStatus.EXPIRED
                    else -> ChannelJobStatus.DENIED
                }
            )
        }
        ChannelEvents.emit(ChannelEvent(type = "approval", id = id, text = if (approved) "approved" else "denied"))
        return approved
    }

    /** اطلب صلاحية كتابة لرمز قراءة — من غير انتظار: العميل بيرجع يجرب بعد الموافقة. */
    fun askWriteScope(tokenHash: String, sourceIp: String) {
        val id = "write:$tokenHash"
        if (_pending.value.any { it.id == id }) return
        _pending.value = _pending.value + ApprovalRequest(
            id = id,
            description = "جهاز $sourceIp بيطلب صلاحية الكتابة في القناة",
            kind = ApprovalKind.WRITE_SCOPE,
            payload = mapOf("tokenHash" to tokenHash)
        )
        ChannelEvents.emit(ChannelEvent(type = "approval", id = id, text = "awaiting_approval"))
    }

    /** سجّل تصعيد معلّق للمراجعة على التليفون — المحتوى جاي من برّه ومش موثوق. */
    fun addEscalation(jobId: String, task: String, decisionProposal: String?, lessonProposal: String?) {
        _pending.value = _pending.value + ApprovalRequest(
            id = jobId,
            description = "تصعيد للمراجعة: ${task.take(120)}",
            kind = ApprovalKind.ESCALATION,
            payload = mapOf(
                "task" to task,
                "decision_proposal" to (decisionProposal ?: ""),
                "lesson_proposal" to (lessonProposal ?: "")
            )
        )
        ChannelEvents.emit(ChannelEvent(type = "approval", id = jobId, text = "awaiting_approval"))
    }

    /** سجّل عرض مساعدة معلّق للمراجعة. */
    fun addHelp(jobId: String, kind: String, title: String, content: String) {
        _pending.value = _pending.value + ApprovalRequest(
            id = jobId,
            description = "مساعدة معروضة: $title",
            kind = ApprovalKind.HELP,
            payload = mapOf("kind" to kind, "title" to title, "content" to content)
        )
        ChannelEvents.emit(ChannelEvent(type = "approval", id = jobId, text = "awaiting_approval"))
    }

    /**
     * حسم طلب معلّق من الواجهة — دي النقطة الوحيدة اللي بتكمل الـ Deferred
     * أو بتطبّق الأثر الجانبي (ترقية رمز، حفظ درس، حفظ مساعدة).
     * الأثر الجانبي بيحصل بس بعد موافقة شريف الصريحة هنا.
     */
    suspend fun resolve(id: String, approved: Boolean, db: AppDatabase): Boolean {
        val request = _pending.value.firstOrNull { it.id == id } ?: return false
        _pending.value = _pending.value.filterNot { it.id == id }
        when (request.kind) {
            ApprovalKind.COMMAND -> {
                waiters.remove(id)?.complete(approved)
            }
            ApprovalKind.WRITE_SCOPE -> {
                if (approved) {
                    ChannelAuth.upgradeToWrite(request.payload["tokenHash"] ?: "", db)
                }
            }
            ApprovalKind.ESCALATION -> {
                // الدرس بيتحفظ بس بعد المراجعة هنا — والمحتوى جاي من برّه،
                // فبيتحفظ كمقترح من مصدر REMOTE، ومبيتنفذش أبدًا تلقائيًا.
                val lesson = request.payload["lesson_proposal"].orEmpty()
                if (approved && lesson.isNotBlank()) {
                    db.lessonDao().insert(
                        Lesson(
                            title = request.payload["task"].orEmpty().take(80),
                            rule = lesson,
                            source = "REMOTE"
                        )
                    )
                }
                ChannelJobs.setStatus(
                    id,
                    if (approved) ChannelJobStatus.DONE else ChannelJobStatus.DENIED,
                    if (approved) {
                        request.payload["decision_proposal"].orEmpty()
                            .ifBlank { "اتقبل من غير اقتراح مكتوب" }
                    } else {
                        "اترفض"
                    }
                )
            }
            ApprovalKind.HELP -> {
                if (approved) {
                    val kind = request.payload["kind"].orEmpty()
                    val title = request.payload["title"].orEmpty()
                    val content = request.payload["content"].orEmpty()
                    when (kind) {
                        "lesson" -> db.lessonDao().insert(
                            Lesson(title = title.take(80), rule = content, source = "REMOTE")
                        )
                        "routine" -> db.routineDao().insert(
                            // روتين معروض بيتحفظ غير معتمد — مبيشتغلش لحد ما شريف يعتمده.
                            Routine(name = title, triggerWords = "", stepsJson = content, approved = false)
                        )
                        "fact" -> db.factDao().insert(Fact(key = "help", value = content))
                    }
                }
                ChannelJobs.setStatus(
                    id,
                    if (approved) ChannelJobStatus.DONE else ChannelJobStatus.DENIED,
                    if (approved) "اتحفظ بعد المراجعة" else "اترفض"
                )
            }
        }
        ChannelEvents.emit(ChannelEvent(type = "approval", id = id, text = if (approved) "approved" else "denied"))
        return true
    }
}
