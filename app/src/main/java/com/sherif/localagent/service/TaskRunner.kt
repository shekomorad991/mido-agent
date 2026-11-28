package com.sherif.localagent.service

import android.content.Context
import com.sherif.localagent.brain.CommandRouter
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

/**
 * منفّذ المهام — دورة حياة أي أمر:
 * خمول ← تنفيذ خطوة بخطوة مع تحقق ← إبلاغ «خلصت» + سطر واحد ← عودة للخمول.
 * كل تنفيذ بيتسجل في السجل (مفيش حاجة بتتعمل في الضلمة).
 * مهمة واحدة بس في المرة — لو شريف داس مرتين، التانية بتستنى برسالة واضحة.
 *
 * (تصحيحات مراجعة كلود 28 نوفمبر 2026: الإلغاء مبيتبلعش وبيتسجل،
 *  ومهام متزامنة ممنوعة بالـ Mutex.)
 */
class TaskRunner(private val context: Context, private val db: AppDatabase) {

    private companion object {
        val mutex = Mutex()
    }

    /** نفّذ أمر نصي من شريف، ورجّع تقرير مختصر (خلصت + سطر واحد). */
    suspend fun run(command: String): String {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return "اكتب الأمر الأول."
        return runInternal(CommandRouter.route(trimmed), trimmed)
    }

    /**
     * نفّذ روتين معيّن مباشرة (من غير توجيه بالكلمات) — للمخ المحلي
     * (المرحلة 2): المخ حدد النية، والتنفيذ بيكمل من هنا بنفس الضمانات.
     */
    suspend fun runRoute(route: CommandRouter.Route, command: String): String {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return "اكتب الأمر الأول."
        return runInternal(route, trimmed)
    }

    private suspend fun runInternal(route: CommandRouter.Route, command: String): String {
        if (!mutex.tryLock()) return "ميدو لسه شغال على مهمة — استنى لما يخلص"
        try {
            return withContext(Dispatchers.IO) { execute(route, command) }
        } catch (e: CancellationException) {
            if (currentCoroutineContext().isActive) return "اتوقف بأمر من شريف" else throw e
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun execute(route: CommandRouter.Route, command: String): String {
        AgentState.setBusy(route.displayName)
        AgentState.attach(currentCoroutineContext()[Job])
        val startedAt = System.currentTimeMillis()
        try {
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
