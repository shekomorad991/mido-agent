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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sherif.localagent.identity.MidoIdentity
import com.sherif.localagent.service.AgentStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * الشاشة الرئيسية — زي المعاينة المعتمدة بالظبط:
 * حالة الخمول + حقل أمر نصي + روتينات سريعة + آخر المهام + شريط تنقل سفلي.
 * كل النصوص بالمصري — ميدو بيكلم شريف بلغته.
 * (التبويبات غير الرئيسية «لسه في المراحل الجاية» في المرحلة 1.)
 */
@Composable
fun MainScreen(viewModel: MainViewModel = viewModel()) {
    val status by viewModel.status.collectAsState()
    val recent by viewModel.recentTasks.collectAsState()
    val lastReport by viewModel.lastReport.collectAsState()

    var command by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) }
    var showBenchmark by remember { mutableStateOf(false) }
    var showChannel by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    if (showBenchmark) {
        BenchmarkScreen(onBack = { showBenchmark = false })
        return
    }

    if (showChannel) {
        ChannelScreen(onBack = { showChannel = false })
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text("الرئيسية") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = { comingSoon(scope, snackbar) },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text("الروتينات") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = { comingSoon(scope, snackbar) },
                    icon = { Icon(Icons.Filled.School, contentDescription = null) },
                    label = { Text("التعلم") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = { comingSoon(scope, snackbar) },
                    icon = { Icon(Icons.Filled.History, contentDescription = null) },
                    label = { Text("السجل") }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4; showChannel = true },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text("الإعدادات") }
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ——— الترويسة: ميدو + حالته ———
            item {
                Text(
                    text = MidoIdentity.NAME,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                val brainReady by viewModel.brainReady.collectAsState()
                StatusCard(status, brainReady)
            }
            // ——— حقل الأمر ———
            item {
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("اكتب أمرك هنا…") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (command.isNotBlank()) {
                                viewModel.runCommand(command)
                                command = ""
                            }
                        }
                    )
                )
            }
            item {
                Button(
                    onClick = {
                        if (command.isBlank()) return@Button
                        viewModel.runCommand(command)
                        command = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("نفّذ")
                }
            }
            // ——— آخر تقرير (خلصت + سطر واحد) ———
            if (lastReport.isNotEmpty()) {
                item {
                    Text(text = lastReport, style = MaterialTheme.typography.bodyLarge)
                }
            }
            // ——— روتينات سريعة ———
            item {
                Text(
                    text = "روتينات سريعة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = { viewModel.runCommand("افتح الجيميل") },
                        label = { Text("افتح الجيميل") }
                    )
                    AssistChip(
                        onClick = { viewModel.runCommand("نظّف الملفات المؤقتة") },
                        label = { Text("نظّف الملفات المؤقتة") }
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = { scope.launch { snackbar.showSnackbar("لسه في المراحل الجاية") } },
                        label = { Text("صوّر وابعت لصديقي") }
                    )
                    AssistChip(
                        onClick = { scope.launch { snackbar.showSnackbar("لسه في المراحل الجاية") } },
                        label = { Text("تقرير الصباح") }
                    )
                }
            }
            // ——— المخ المحلي: قياس الأداء (المرحلة 2) ———
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "المخ المحلي",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "قياس أداء النموذج على جهازك (سرعة + ذاكرة + حرارة)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { showBenchmark = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("قياس المخ المحلي")
                        }
                    }
                }
            }
            // ——— قناة الوكلاء (المرحلة 3) ———
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "قناة الوكلاء",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "وصّل الكمبيوتر والوكلاء بميدو عبر Tailscale أو WireGuard — بموافقتك",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { showChannel = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("قناة الوكلاء")
                        }
                    }
                }
            }
            // ——— آخر المهام ———
            item {
                Text(
                    text = "آخر المهام",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (recent.isEmpty()) {
                item {
                    Text(
                        text = "لسه مفيش مهام — أول مهمة هتظهر هنا",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                items(recent) { log ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = (if (log.success) "✓ " else "✗ ") + log.taskName,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = log.result, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

/** بطاقة حالة ميدو: خمول ولا بينفذ — مع سطر يوضح وضع المخ المحلي. */
@Composable
private fun StatusCard(status: AgentStatus, brainReady: Boolean) {
    val text = when (status) {
        is AgentStatus.Idle -> "ميدو في انتظار مهمة"
        is AgentStatus.Busy -> "ميدو بينفذ: ${status.taskName}"
    }
    val sub = when (status) {
        is AgentStatus.Idle ->
            if (brainReady) "المخ المحلي: شغال — بيفهم الأوامر الحرة"
            else "المخ المحلي: لسه في المرحلة 2 — دلوقتي روتينات ثابتة بس"
        is AgentStatus.Busy -> "بيشتغل… هيبلغك لما يخلص"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = sub, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun comingSoon(scope: CoroutineScope, snackbar: SnackbarHostState) {
    scope.launch { snackbar.showSnackbar("لسه في المراحل الجاية") }
}
