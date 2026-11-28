package com.sherif.localagent.service

import android.content.Context
import com.sherif.localagent.brain.CommandRouter
import com.sherif.localagent.identity.MidoIdentity
import com.sherif.localagent.memory.AppDatabase
import com.sherif.localagent.memory.TaskLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * منفّذ المهام — دورة حياة أي أمر:
 * خمول ← تنفيذ خطوة بخطوة مع تحقق ← إبلاغ «خلصت» + سطر واحد ← عودة للخمول.
 * كل تنفيذ بيتسجل في السجل (مفيش حاجة بتتعمل في الضلمة).
 */
class TaskRunner(private val context: Context, private val db: AppDatabase) {

    /** نفّذ أمر نصي من شريف، ورجّع تقرير مختصر (خلصت + سطر واحد). */
    suspend fun run(command: String): String = withContext(Dispatchers.IO) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return@withContext "اكتب الأمر الأول."

        val route = CommandRouter.route(trimmed)
        AgentState.setBusy(route.displayName)
        val startedAt = System.currentTimeMillis()
        try {
            val summary = route.routine.execute(context, db)
            val report = MidoIdentity.doneReport(summary)
            log(route.displayName, trimmed, report, ok = true, startedAt)
            report
        } catch (e: Exception) {
            // عند أي فشل: وقّف، وبلّغ، وما تكمّلش بالتخمين (قاعدة التصميم).
            val report = "ما خلصتش — ${e.message ?: "حصلت مشكلة"}"
            log(route.displayName, trimmed, report, ok = false, startedAt)
            report
        } finally {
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
