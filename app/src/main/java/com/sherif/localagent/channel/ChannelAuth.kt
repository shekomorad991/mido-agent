package com.sherif.localagent.channel

import com.sherif.localagent.memory.AppDatabase
import com.sherif.localagent.memory.ChannelToken
import io.ktor.server.auth.Principal
import java.security.MessageDigest
import java.security.SecureRandom

/** صلاحية رمز جلسة — القراءة آمنة تتوسع، والكتابة مقيدة دايمًا. */
enum class ChannelScope { READ, WRITE }

/** هوية الطلب بعد التحقق — بتتحط في Ktor principal. */
data class ChannelPrincipal(
    val scope: ChannelScope,
    val tokenHash: String,
    val sourceIp: String
) : Principal

/**
 * مصادقة القناة — رموز عشوائية + كود اقتران لمرة واحدة.
 * - الرمز: 32 بايت عشوائي (SecureRandom) بصيغة hex — بيتسلم مرة واحدة
 *   وقت الاقتران، وبعدها مفيش أي نسخة منه على الجهاز؛ اللي بيتخزن في
 *   Room هو الهاش (SHA-256) بس.
 * - كود الاقتران: 6 أرقام، لمرة واحدة، صلاحية 10 دقايق، وبيتولد بس
 *   وشاشة الاقتران مفتوحة على التليفون. المقارنة بـ MessageDigest.isEqual
 *   (مقاومة للتوقيت). 5 محاولات غلط بتبطل الكود — لازم كود جديد من التليفون.
 * - الاقتران بيدي صلاحية قراءة بس. الكتابة محتاجة موافقة شريف على
 *   التليفون (ChannelApproval)، وبعدها كل فعل لا رجعة فيه محتاج موافقة لوحده.
 * - الصلاحية: رموز القراءة 24 ساعة، رموز الكتابة 8 ساعات. الرمز مربوط
 *   بـ IP المصدر — رمز من جهاز تاني مبيشتغلش.
 */
object ChannelAuth {
    const val READ_TOKEN_TTL_MS = 24 * 60 * 60 * 1000L
    const val WRITE_TOKEN_TTL_MS = 8 * 60 * 60 * 1000L
    private const val PAIRING_CODE_TTL_MS = 10 * 60 * 1000L
    private const val MAX_PAIRING_ATTEMPTS = 5

    // حالة كود الاقتران — في الذاكرة بس، عمرها ما بتتحفظ ولا بتتسجل.
    @Volatile
    private var pairingCodeBytes: ByteArray? = null

    @Volatile
    private var pairingCodeExpiresAt: Long = 0

    @Volatile
    private var pairingAttempts: Int = 0

    /** ولّد كود اقتران جديد (6 أرقام) — بتتنده بس وشاشة الاقتران مفتوحة. */
    fun generatePairingCode(): String {
        val code = (100000 + SecureRandom().nextInt(900000)).toString()
        pairingCodeBytes = code.toByteArray(Charsets.UTF_8)
        pairingCodeExpiresAt = System.currentTimeMillis() + PAIRING_CODE_TTL_MS
        pairingAttempts = 0
        return code
    }

    /** امسح كود الاقتران — عند قفل شاشة الاقتران أو بعد استخدامه/إبطاله. */
    fun clearPairingCode() {
        pairingCodeBytes = null
        pairingCodeExpiresAt = 0
        pairingAttempts = 0
    }

    /** فيه كود اقتران نشط دلوقتي؟ */
    fun hasActivePairingCode(): Boolean =
        pairingCodeBytes != null && System.currentTimeMillis() < pairingCodeExpiresAt

    /**
     * بدّل كود اقتران برمز قراءة. بيرجع الرمز الخام (بيتسلم مرة واحدة)،
     * أو null لو الكود غلط/منتهي/مبطل.
     */
    suspend fun redeemPairingCode(code: String, sourceIp: String, db: AppDatabase): String? {
        val expected = pairingCodeBytes ?: return null
        if (System.currentTimeMillis() > pairingCodeExpiresAt) {
            clearPairingCode()
            return null
        }
        val ok = MessageDigest.isEqual(code.trim().toByteArray(Charsets.UTF_8), expected)
        if (!ok) {
            pairingAttempts++
            if (pairingAttempts >= MAX_PAIRING_ATTEMPTS) clearPairingCode()
            return null
        }
        // لمرة واحدة — حتى لو صح، ميتستخدمش تاني.
        clearPairingCode()
        val raw = generateToken()
        db.channelTokenDao().insert(
            ChannelToken(
                tokenHash = sha256Hex(raw),
                scope = "read",
                sourceIp = sourceIp,
                expiresAt = System.currentTimeMillis() + READ_TOKEN_TTL_MS
            )
        )
        return raw
    }

    /** تحقق من رمز Bearer — بيرجع الـ principal أو null. */
    suspend fun validateToken(raw: String, sourceIp: String, db: AppDatabase): ChannelPrincipal? {
        val hash = sha256Hex(raw)
        db.channelTokenDao().deleteExpired(System.currentTimeMillis())
        val row = db.channelTokenDao().byHash(hash) ?: return null
        if (row.expiresAt <= System.currentTimeMillis()) return null
        if (row.sourceIp != sourceIp) return null
        return ChannelPrincipal(
            scope = if (row.scope == "write") ChannelScope.WRITE else ChannelScope.READ,
            tokenHash = hash,
            sourceIp = sourceIp
        )
    }

    /** رقّي رمز قراءة لكتابة — بعد موافقة شريف على التليفون بس. */
    suspend fun upgradeToWrite(tokenHash: String, db: AppDatabase) {
        val row = db.channelTokenDao().byHash(tokenHash) ?: return
        db.channelTokenDao().insert(
            row.copy(
                scope = "write",
                expiresAt = System.currentTimeMillis() + WRITE_TOKEN_TTL_MS
            )
        )
    }

    /** رمز جلسة جديد: 32 بايت عشوائي بصيغة hex (64 حرف). */
    fun generateToken(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
