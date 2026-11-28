package com.sherif.localagent.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sherif.localagent.MidoApp
import com.sherif.localagent.brain.CommandRouter
import com.sherif.localagent.brain.LocalBrain
import com.sherif.localagent.brain.code_helper.CodeHelper
import com.sherif.localagent.routines.UnknownRoutine
import com.sherif.localagent.memory.TaskLog
import com.sherif.localagent.service.AgentState
import com.sherif.localagent.service.AgentStatus
import com.sherif.localagent.service.TaskRunner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * حالة الشاشة الرئيسية — بسيطة عمدًا: ميدو هادي ومختصر.
 */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val db = (app as MidoApp).database
    private val runner = TaskRunner(app.applicationContext, db)

    /** حالة ميدو الحالية (خمول / بينفذ). */
    val status: StateFlow<AgentStatus> = AgentState.status

    /** آخر 10 مهام من السجل. */
    val recentTasks: StateFlow<List<TaskLog>> =
        db.taskLogDao().recent(10)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** آخر تقرير («خلصت — ...») يظهر تحت حقل الأمر. */
    private val _lastReport = MutableStateFlow("")
    val lastReport: StateFlow<String> = _lastReport

    /** هل ملف النموذج موجود على الجهاز — يعني المخ المحلي متاح؟ */
    val brainReady: StateFlow<Boolean> =
        MutableStateFlow(LocalBrain.isModelPresent())

    /**
     * نفّذ أمر نصي من شريف.
     * الترتيب (تصحيح شريف 28 نوفمبر 2026): الروتينات المعروفة الأول —
     * المطابقة بالكلمات فورية ومن غير ما النموذج يشتغل أصلًا. لو الأمر
     * مش معروف هناك، يروح للمخ المحلي يفهمه ويترجمه لفعل. لو المخ
     * معرفوش كمان، الرد الصريح «أمر غير معروف» — ميدو مبيألفش.
     * الترتيب ده بيخلي الأوامر المعروفة فورية (<1 ث)، والنموذج
     * (~7–11 ث) بيشتغل بس على الجديد والحر.
     */
    fun runCommand(command: String) {
        viewModelScope.launch {
            _lastReport.value = "ميدو بيفكر…"
            // 1) معروف؟ نفّذه فورًا من غير النموذج.
            val route = CommandRouter.route(command)
            if (route.routine !is UnknownRoutine) {
                _lastReport.value = runner.runRoute(route, command)
                return@launch
            }
            // 2) مش معروف → المخ يفهمه (لو ملف النموذج موجود).
            val decision = if (LocalBrain.isModelPresent()) {
                LocalBrain.classify(command)
            } else {
                null
            }
            _lastReport.value = when (decision) {
                is LocalBrain.BrainDecision.Route -> runner.run(decision.command)
                is LocalBrain.BrainDecision.Code ->
                    if (decision.question.isBlank()) {
                        runner.run(command)
                    } else {
                        runner.runRoute(
                            CommandRouter.Route("مساعدة برمجية", CodeHelper.asRoutine(decision.question)),
                            decision.question
                        )
                    }
                is LocalBrain.BrainDecision.NotReady ->
                    "لسه في المراحل الجاية — ${decision.feature}"
                null -> runner.run(command)
            }
        }
    }
}
