package com.sherif.localagent.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sherif.localagent.channel.ChannelApproval
import com.sherif.localagent.channel.ChannelAuth
import com.sherif.localagent.channel.ChannelState

/**
 * شاشة قناة الوكلاء — من تبويب الإعدادات أو من بطاقة القناة في الرئيسية.
 * كل النصوص بالمصري، والثيم الداكن زي باقي التطبيق.
 * (المرحلة 3 — قناة الوكلاء.)
 */
@Composable
fun ChannelScreen(viewModel: ChannelViewModel = viewModel(), onBack: () -> Unit) {
    val enabled by viewModel.enabled.collectAsState()
    val online by viewModel.online.collectAsState()
    val address by viewModel.address.collectAsState()
    val usbMode by viewModel.usbMode.collectAsState()
    val pending by viewModel.pendingApprovals.collectAsState()
    var showPair by remember { mutableStateOf(false) }

    if (showPair) {
        PairScreen(onBack = { showPair = false })
        return
    }

    Scaffold { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Button(onClick = onBack) { Text("رجوع") }
            }
            item {
                Text(
                    text = "قناة الوكلاء",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                Text(
                    text = "وصّل الكمبيوتر والوكلاء بميدو عبر شبكتك الخاصة (Tailscale أو WireGuard) — من غير إنترنت عام، وبموافقتك على كل كتابة.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            // ——— التشغيل والحالة ———
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "القناة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Switch(
                                checked = enabled,
                                onCheckedChange = { viewModel.setEnabled(it) }
                            )
                        }
                        Text(
                            text = when {
                                !enabled -> "مطفية — مفيش حاجة بتسمع على التليفون"
                                online -> "شغالة على ${address ?: ""}"
                                else -> "مفعلة بس مش متصلة — مفيش عنوان خاص (شغّل Tailscale أو WireGuard)"
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (enabled && !online) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { viewModel.refreshBinding() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("إعادة المحاولة")
                            }
                        }
                    }
                }
            }
            // ——— الاقتران ———
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "الاقتران",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "كود 6 أرقام لمرة واحدة — بيتولد بس وشاشة الاقتران مفتوحة، وبيبطل بعد 10 دقايق أو 5 محاولات غلط. الكود بيدي صلاحية قراءة بس.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { showPair = true },
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("إظهار كود الاقتران")
                        }
                    }
                }
            }
            // ——— وضع USB ———
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "وضع USB",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Switch(
                                checked = usbMode,
                                onCheckedChange = { viewModel.setUsbMode(it) }
                            )
                        }
                        Text(
                            text = "تحذير: وضع USB بيسمح لأي تطبيق على التليفون يوصل للقناة عبر loopback — الحماية الوحيدة هي الرمز. شغّله بس لو محتاجه.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            // ——— طلبات معلّقة ———
            item {
                Text(
                    text = "طلبات معلّقة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (pending.isEmpty()) {
                item {
                    Text(
                        text = "مفيش طلبات معلّقة — أي أمر أو اقتراح من برّه هيظهر هنا الأول",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                items(pending) { req ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(text = req.description, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = approvalKindLabel(req.kind),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { viewModel.resolveApproval(req.id, true) }) {
                                    Text("موافق")
                                }
                                OutlinedButton(onClick = { viewModel.resolveApproval(req.id, false) }) {
                                    Text("رفض")
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    text = "الرموز بتتحفظ كهاش بس، وبتنتهي بعد 24 ساعة (قراءة) أو 8 ساعات (كتابة). قفل الجلسة من هنا أو من الجهاز التاني بيقطع الوصول فورًا.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

private fun approvalKindLabel(kind: ChannelApproval.ApprovalKind): String = when (kind) {
    ChannelApproval.ApprovalKind.COMMAND -> "أمر لا رجعة فيه — محتاج موافقتك"
    ChannelApproval.ApprovalKind.WRITE_SCOPE -> "طلب صلاحية كتابة"
    ChannelApproval.ApprovalKind.ESCALATION -> "تصعيد للمراجعة — المحتوى جاي من برّه"
    ChannelApproval.ApprovalKind.HELP -> "مساعدة معروضة — بتتحفظ بس بعد موافقتك"
}

/**
 * شاشة كود الاقتران — الكود بيتولد بس والشاشة دي مفتوحة، وبيبطل
 * لحظة ما تتقفل (DisposableEffect).
 */
@Composable
private fun PairScreen(onBack: () -> Unit) {
    val code by ChannelState.pairingCode.collectAsState()

    LaunchedEffect(Unit) {
        ChannelState.setPairingCode(ChannelAuth.generatePairingCode())
    }
    DisposableEffect(Unit) {
        onDispose {
            ChannelAuth.clearPairingCode()
            ChannelState.setPairingCode(null)
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(onClick = onBack) { Text("رجوع") }
            Text(
                text = "كود الاقتران",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "اكتب الكود ده على الكمبيوتر — لمرة واحدة، وبيبطل بعد 10 دقايق. اقفل الشاشة دي والكود بيبطل فورًا.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = code ?: "…",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "الكود بيدي صلاحية قراءة بس. الكتابة محتاجة موافقتك هنا بعد الاقتران.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
