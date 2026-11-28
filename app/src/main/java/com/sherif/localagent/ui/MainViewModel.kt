package com.sherif.localagent.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sherif.localagent.MidoApp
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

    /** نفّذ أمر نصي من شريف. */
    fun runCommand(command: String) {
        viewModelScope.launch {
            _lastReport.value = "ميدو بينفذ…"
            _lastReport.value = runner.run(command)
        }
    }
}
