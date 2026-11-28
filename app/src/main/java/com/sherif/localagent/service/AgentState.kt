package com.sherif.localagent.service

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** حالة ميدو الحالية — بتتشارك بين الخدمة والواجهة. */
sealed class AgentStatus {
    /** خمول: مستني مهمة. */
    data object Idle : AgentStatus()

    /** بينفذ مهمة دلوقتي. */
    data class Busy(val taskName: String) : AgentStatus()
}

/** حالة واحدة مشتركة لكل التطبيق (الخدمة بتحدّثها، والواجهة بتقرأها). */
object AgentState {
    private val _status = MutableStateFlow<AgentStatus>(AgentStatus.Idle)
    val status: StateFlow<AgentStatus> = _status

    /** المهمة الجارية دلوقتي — عشان «إيقاف فوري» يلغيها فعلًا مش بس يغيّر الحالة. */
    @Volatile
    private var currentJob: Job? = null

    fun attach(job: Job?) {
        currentJob = job
    }

    fun cancelRunning() {
        currentJob?.cancel()
    }

    fun setBusy(taskName: String) {
        _status.value = AgentStatus.Busy(taskName)
    }

    fun setIdle() {
        _status.value = AgentStatus.Idle
    }
}
