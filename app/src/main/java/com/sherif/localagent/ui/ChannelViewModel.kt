package com.sherif.localagent.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sherif.localagent.MidoApp
import com.sherif.localagent.channel.ChannelApproval
import com.sherif.localagent.channel.ChannelServer
import com.sherif.localagent.channel.ChannelState
import kotlinx.coroutines.launch

/** حالة شاشة القناة — بتقرأ من ChannelState وChannelApproval مباشرة. */
class ChannelViewModel(app: Application) : AndroidViewModel(app) {
    private val db = (app as MidoApp).database

    val enabled = ChannelState.enabled
    val online = ChannelState.online
    val address = ChannelState.address
    val usbMode = ChannelState.usbMode
    val pairingCode = ChannelState.pairingCode
    val pendingApprovals = ChannelApproval.pending

    fun setEnabled(value: Boolean) {
        ChannelState.setEnabled(value)
        if (value) ChannelServer.start() else ChannelServer.stop()
    }

    fun setUsbMode(value: Boolean) {
        ChannelState.setUsbMode(value)
        ChannelServer.reevaluateBinding()
    }

    fun resolveApproval(id: String, approved: Boolean) {
        viewModelScope.launch { ChannelApproval.resolve(id, approved, db) }
    }

    fun refreshBinding() {
        ChannelServer.reevaluateBinding()
    }
}
