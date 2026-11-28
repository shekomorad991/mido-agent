package com.sherif.localagent.channel

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * حالة القناة المشتركة — الإعدادات محفوظة في SharedPreferences (مش في Room)
 * عشان تفضل حتى لو قاعدة البيانات اتمسحت أو اتبدلت.
 * القناة مطفية افتراضيًا، ووضع USB مطفي افتراضيًا.
 */
object ChannelState {
    private const val PREFS = "mido_channel"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_USB_MODE = "usb_mode"

    private var appContext: Context? = null

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled

    private val _usbMode = MutableStateFlow(false)
    val usbMode: StateFlow<Boolean> = _usbMode

    private val _online = MutableStateFlow(false)
    val online: StateFlow<Boolean> = _online

    private val _address = MutableStateFlow<String?>(null)
    val address: StateFlow<String?> = _address

    private val _pairingCode = MutableStateFlow<String?>(null)
    val pairingCode: StateFlow<String?> = _pairingCode

    fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = appContext!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _enabled.value = prefs.getBoolean(KEY_ENABLED, false)
        _usbMode.value = prefs.getBoolean(KEY_USB_MODE, false)
    }

    fun setEnabled(value: Boolean) {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            ?.edit()?.putBoolean(KEY_ENABLED, value)?.apply()
        _enabled.value = value
    }

    fun setUsbMode(value: Boolean) {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            ?.edit()?.putBoolean(KEY_USB_MODE, value)?.apply()
        _usbMode.value = value
    }

    fun setOnline(value: Boolean, address: String? = null) {
        _online.value = value
        _address.value = address
    }

    fun setPairingCode(code: String?) {
        _pairingCode.value = code
    }
}
