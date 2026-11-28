package com.sherif.localagent.escalation

/**
 * قناة التصعيد إلى دان — هيكل المرحلة 1 (TODO حقيقي في المرحلة 3).
 * الصيغة المنظمة المتفق عليها في التصميم (القسم 4):
 * المهمة + حالة الشاشة + اللي اتجرّب + واقف فين + القرار المطلوب.
 * رد دان دايمًا جزأين: الحل + الدرس المحفوظ.
 *
 * في المرحلة 1 مفيش تصعيد فعلي — لو حاجة صعبة، ميدو بيقف ويبلّغ شريف.
 */
object EscalationStub {

    /** هل التصعيد متاح؟ لا — لسه في المرحلة 3. */
    const val AVAILABLE = false

    /**
     * ابعت طلب تصعيد منظم لدان.
     * TODO (المرحلة 3): الإرسال الفعلي عبر رابط Tailscale أو ترحيل واتساب.
     */
    fun escalate(
        task: String,
        screenSummary: String,
        tried: List<String>,
        stuckAt: String,
        decisionNeeded: String
    ): String {
        return "التصعيد لدان لسه مش متنفذ — بييجي في المرحلة 3. وقفت عند النقطة الآمنة."
    }
}
