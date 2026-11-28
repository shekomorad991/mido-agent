package com.sherif.localagent.service

import android.content.Context
import com.sherif.localagent.brain.CommandRouter
import com.sherif.localagent.channel.ChannelApproval
import com.sherif.localagent.channel.ChannelJobs
import com.sherif.localagent.channel.ChannelJobStatus
import com.sherif.localagent.identity.MidoIdentity
import com.sherif.localagent.memory.AppDatabase
import com.sherif.localagent.memory.TaskLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/** مصدر الأمر — بيحدد قواعد الموافقة: اللي شريف كتبه بنفسه على التليفون
 *  موافقته هي الدوسة نفسها؛ اللي جاي من القناة لازم موافقة صريحة على
 *  التليفون لأي فعل لا رجعة فيه. */
enum class CommandSource { LOCAL, CHANNEL }

/** نتيجة محاولة مسك الـ slot الواحد (للمسارات اللي مش روتين، زي /brain/ask). */
sealed interface SlotOutcome<out T> {
    data class Taken<T>(val value: T) : SlotOutcome<T>
    data object Busy : SlotOutcome<Nothing>
}

/**
 * منفّذ المهام — دورة حياة أي أمر:
 * خمول ← تنفيذ خطوة بخطوة مع تحقق ← إبلاغ «خلصت» + سطر واحد ← عودة للخمول.
 * كل تنفيذ بيتسجل في السجل (مفيش حاجة بتتعمل في الضلمة).
 * مهمة واحدة بس في المرة — لو شريف داس مرتين، التانية بتستنى برسالة واضحة.
 *
 * (تصحيحات مراجعة كلود 28 نوفمبر 2026: الإلغاء مبيتبلعش وبيتسجل،
 *  ومهام متزامنة ممنوعة بالـ Mutex.)
 * (المرحلة 3 — قناة الوكلاء: بوابة الموافقة جوه التنفيذ نفسه، مش في
 *  طبقة HTTP؛ والـ Mutex بيفضل ممسوك طول انتظار الموافقة عشان مفيش
 *  أمر تاني يغيّر الشاشة في النص.)
 */
class TaskRunner(private val context: Context, private val db: AppDatabase) {

    companion object {
        private val mutex = Mutex()

        /** محاولة غير حاجبة لمسك الـ slot — لمسار القناة (423 لو مشغول). */
        fun tryLockSlot(): Boolean = mutex.tryLock()

        /** فك الـ slot — المتصل اللي مسكه بنفسه بس هو اللي يفكه. */
        fun unlockSlot() {
            if (mutex.isLocked) mutex.unlock()
        }

        /** الـ slot مشغول؟ (فحص سريع قبل المحاولة). */
        fun isBusy(): Boolean = mutex.isLocked

        /**
         * شغّل كتلة تحت نفس الـ slot الواحد — لمسارات مش روتين (زي /brain/ask:
         * سياقات llama.cpp مش آمنة للخيوط المتزامنة). بيرجع Busy لو الـ slot
         * مشغول، من غير ما يستنى.
         */
        suspend fun <T> withSlot(block: suspend () -> T): SlotOutcome<T> {
            if (!mutex.tryLock()) return SlotOutcome.Busy
            try {
                return SlotOutcome.Taken(block())
            } finally {
                mutex.unlock()
            }
        }
    }

    /** نفّذ أمر نصي من شريف، ورجّع تقرير مختصر (خلصت + سطر واحد). */
    suspend fun run(command: String, source: CommandSource = CommandSource.LOCAL): String {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return "اكتب الأمر الأول."
        return runInternal(CommandRouter.route(trimmed), trimmed, source, null, acquireSlot = true)
    }

    /**
     * نفّذ روتين معيّن مباشرة (من غير توجيه بالكلمات) — للمخ المحلي
     * (المرحلة 2): المخ حدد النية، والتنفيذ بيكمل من هنا بنفس الضمانات.
     */
    suspend fun runRoute(
        route: CommandRouter.Route,
        command: String,
        source: CommandSource = CommandSource.LOCAL
    ): String {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return "اكتب الأمر الأول."
        return runInternal(route, trimmed, source, null, acquireSlot = true)
    }

    /**
     * مسار القناة: المتصل مسك الـ slot بنفسه (tryLockSlot) وفتح مهمة
     * (ChannelJobs) — هنا التنفيذ بيكمل من غير ما يمسك الـ Mutex تاني،
     * والمتصل هو اللي بيفكه بعد ما يخلص. الـ jobId بيوصل للموافقة
     * عشان حالة المهمة تبقى «مستنية موافقة» والعميل يتابعها بالـ polling.
     */
    suspend fun runWithSlotHeld(
        route: CommandRouter.Route,
        command: String,
        source: CommandSource,
        jobId: String
    ): String {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return "اكتب الأمر الأول."
        return runInternal(route, trimmed, source, jobId, acquireSlot = false)
    }

    private suspend fun runInternal(
        route: CommandRouter.Route,
        command: String,
        source: CommandSource,
        jobId: String?,
        acquireSlot: Boolean
    ): String {
        if (acquireSlot && !mutex.tryLock()) return "ميدو لسه شغال على مهمة — استنى لما يخلص"
        try {
            return withContext(Dispatchers.IO) { execute(route, command, source, jobId) }
        } catch (e: CancellationException) {
            if (currentCoroutineContext().isActive) return "اتوقف بأمر من شريف" else throw e
        } finally {
            if (acquireSlot) mutex.unlock()
        }
    }

    private suspend fun execute(
        route: CommandRouter.Route,
        command: String,
        source: CommandSource,
        jobId: String?
    ): String {
        AgentState.setBusy(route.displayName)
        AgentState.attach(currentCoroutineContext()[Job])
        val startedAt = System.currentTimeMillis()
        try {
            // بوابة الموافقة — جوه التنفيذ مش في طبقة HTTP: أي فعل لا رجعة
            // فيه جاي من القناة بيستنى موافقة شريف على التليفون (120 ث)،
            // والـ Mutex بيفضل ممسوك طول الانتظار. الرفض أو انتهاء الوقت
            // بيتسجل كفشل صريح، مش كإنجاز.
            if (source == CommandSource.CHANNEL && route.routine.isIrreversible) {
                val approved = ChannelApproval.requestApproval(
                    jobId = jobId,
                    description = "أمر من القناة: ${route.displayName} — «$command»",
                    kind = ChannelApproval.ApprovalKind.COMMAND
                )
                if (!approved) {
                    val report = "اترفض — الأمر ده محتاج موافقتك على التليفون وموصلتش"
                    log(route.displayName, command, report, ok = false, startedAt)
                    return report
                }
            }
            val summary = route.routine.execute(context, db)
            val report = MidoIdentity.doneReport(summary)
            log(route.displayName, command, report, ok = true, startedAt)
            return report
        } catch (e: CancellationException) {
            // الإلغاء بيتسجل هو كمان — حتى لو اتوقف، لازم يظهر في السجل.
            withContext(NonCancellable) {
                log(route.displayName, command, "اتوقف بأمر من شريف", ok = false, startedAt)
            }
            throw e
        } catch (e: Exception) {
            // عند أي فشل: وقّف، وبلّغ، وما تكمّلش بالتخمين (قاعدة التصميم).
            val report = "ما خلصتش — ${e.message ?: "حصلت مشكلة"}"
            log(route.displayName, command, report, ok = false, startedAt)
            return report
        } finally {
            AgentState.attach(null)
            AgentState.setIdle()
        }
    }

    private suspend fun log(
        task: String,
        command: String,
        result: String,
        ok: Boolean,
        startedAt: Long
    ) {
        db.taskLogDao().insert(
            TaskLog(
                taskName = task,
                command = command,
                result = result,
                success = ok,
                startedAt = startedAt,
                finishedAt = System.currentTimeMillis()
            )
        )
    }
}
