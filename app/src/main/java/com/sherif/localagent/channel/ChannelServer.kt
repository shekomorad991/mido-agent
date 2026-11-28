package com.sherif.localagent.channel

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.sherif.localagent.memory.AppDatabase
import com.sherif.localagent.service.TaskRunner
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.bearer
import io.ktor.server.cio.CIO
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/**
 * سيرفر قناة الوكلاء — Ktor CIO على البورت 18780، بيشتغل من خدمة الخمول.
 * - بيربط على IP خاص بس: Tailscale (100.64.0.0/10) أولًا، بعدين
 *   WireGuard (10.6.0.0/24). عمره ما بيربط على 0.0.0.0، وعمره ما بيرجع
 *   بصمت لعنوان تاني — لو مفيش عنوان خاص، السيرفر بيقف والإشعار بيقول
 *   «القناة مش متصلة».
 * - loopback (127.0.0.1) بس لما وضع USB شغال صراحة في التطبيق.
 * - أي طلب جاي من عنوان برّه النطاقات دي بيترفض بـ 403 قبل أي توجيه.
 * - إعادة تقييم الربط على تغييرات الشبكة (ConnectivityManager callbacks):
 *   العنوان اتغير ← إعادة ربط؛ العنوان اختفى ← إيقاف + «server offline».
 */
object ChannelServer {
    const val PORT = 18780
    const val MAX_BODY_BYTES = 256 * 1024
    const val COMMAND_WAIT_MS = 20_000L
    const val HANDLER_TIMEOUT_MS = 60_000L

    lateinit var appContext: Context
        private set
    lateinit var db: AppDatabase
        private set
    lateinit var runner: TaskRunner
        private set

    /** نطاق السيرفر — المهام البعيدة (زي تنفيذ أمر القناة) بتشتغل هنا. */
    val serverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var server: ApplicationEngine? = null
    private var boundIp: String? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        db = AppDatabase.getInstance(appContext)
        runner = TaskRunner(appContext, db)
        ThermalGuard.init(appContext)
        registerNetworkCallback()
    }

    fun isRunning(): Boolean = server != null

    fun currentAddress(): String? = boundIp?.let { "$it:$PORT" }

    /** شغّل السيرفر على أول IP خاص متاح — من غير رجوع صامت لأي عنوان تاني. */
    fun start() {
        if (server != null) return
        val ip = choosePrivateIp() ?: run {
            ChannelState.setOnline(false)
            return
        }
        bind(ip)
    }

    fun stop() {
        server?.stop(1000, 2000)
        server = null
        boundIp = null
        ChannelState.setOnline(false)
    }

    /** أعد تقييم الربط — بيتنده من مراقب الشبكة ومن الواجهة. */
    fun reevaluateBinding() {
        if (!ChannelState.enabled.value) return
        val ip = choosePrivateIp()
        if (ip == null) {
            stop()
            return
        }
        if (ip == boundIp && server != null) return
        stop()
        bind(ip)
    }

    private fun bind(ip: String) {
        try {
            val engine = embeddedServer(CIO, host = ip, port = PORT) {
                module()
            }
            engine.start(wait = false)
            server = engine
            boundIp = ip
            ChannelState.setOnline(true, "$ip:$PORT")
        } catch (_: Exception) {
            // الربط فشل (العنوان اختفى بين الاختيار والربط مثلًا) — مش شغال، ومفيش رجوع صامت.
            server = null
            boundIp = null
            ChannelState.setOnline(false)
        }
    }

    /**
     * اختار IP خاص: Tailscale أولًا، بعدين WireGuard، بعدين loopback
     * لو وضع USB شغال. بيرجع null لو مفيش عنوان مناسب — والسيرفر بيقف.
     */
    fun choosePrivateIp(): String? {
        val addresses = privateAddresses()
        addresses.firstOrNull { isTailscaleIp(it) }?.let { return it }
        addresses.firstOrNull { isWireGuardIp(it) }?.let { return it }
        if (ChannelState.usbMode.value) return "127.0.0.1"
        return null
    }

    private fun privateAddresses(): List<String> {
        val out = ArrayList<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return out
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        out += addr.hostAddress ?: continue
                    }
                }
            }
        } catch (_: Exception) {
            // مفيش عناوين — السيرفر مش هيشتغل.
        }
        return out
    }

    private fun registerNetworkCallback() {
        if (networkCallback != null) return
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                serverScope.launch { reevaluateBinding() }
            }

            override fun onLost(network: Network) {
                serverScope.launch { reevaluateBinding() }
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                serverScope.launch { reevaluateBinding() }
            }
        }
        networkCallback = callback
        cm.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
    }

    private fun Application.module() {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; encodeDefaults = true })
        }
        install(StatusPages) {
            exception<Throwable> { call, _ ->
                // 500 عامة — مفيش stack traces بتطلع برّه أبدًا.
                call.respond(HttpStatusCode.InternalServerError, ErrorBody("internal_error"))
            }
        }
        install(Authentication) {
            bearer("channel-auth") {
                realm = "mido"
                authenticate { tokenCredential ->
                    ChannelAuth.validateToken(
                        tokenCredential.token,
                        request.origin.remoteHost,
                        db
                    )
                }
            }
        }
        // حارس الـ IP — قبل أي توجيه: أي عنوان برّه النطاقات الخاصة بيترفض.
        intercept(ApplicationCallPipeline.Call) {
            val ip = call.request.origin.remoteHost
            if (!isAllowedRemote(ip)) {
                call.respond(HttpStatusCode.Forbidden, ErrorBody("ip_not_allowed"))
                finish()
            }
        }
        routing {
            channelRoutes()
        }
    }
}

/**
 * Tailscale CGNAT: 100.64.0.0/10 = 100.64.x.x – 100.127.x.x.
 * مش بادئة "100." — معظم 100.x عناوين عامة.
 */
fun isTailscaleIp(ip: String): Boolean {
    val p = ip.split(".").mapNotNull { it.toIntOrNull() }
    return p.size == 4 && p[0] == 100 && p[1] in 64..127
}

/** WireGuard (DanHub): 10.6.0.0/24. */
fun isWireGuardIp(ip: String): Boolean {
    val p = ip.split(".").mapNotNull { it.toIntOrNull() }
    return p.size == 4 && p[0] == 10 && p[1] == 6 && p[2] == 0
}

fun isLoopbackIp(ip: String): Boolean = ip == "127.0.0.1" || ip == "::1"

/** الطلب ده جاي من عنوان مسموح؟ (loopback بس في وضع USB). */
fun isAllowedRemote(ip: String): Boolean =
    isTailscaleIp(ip) || isWireGuardIp(ip) || (ChannelState.usbMode.value && isLoopbackIp(ip))
