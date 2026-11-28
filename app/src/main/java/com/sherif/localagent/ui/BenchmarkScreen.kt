package com.sherif.localagent.ui

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Process
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sherif.localagent.LlamaBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * نتيجة قياس واحدة (لعدد خيوط معيّن).
 * nCtx=1024 وnBatch=256 ثابتين (حكم كلود) — المتغير الوحيد هو الخيوط.
 */
data class BenchResult(
    val threads: Int,
    val loadMs: Long = 0,
    val ttftMs: Float = 0f,
    val tokPerSec: Float = 0f,
    val peakRamMb: Float = 0f,
    val pssMb: Float = 0f,
    val batteryTempC: Float = 0f,
    val generatedText: String = "",
    val error: String = ""
)

/**
 * قياس المخ المحلي (المرحلة 2، الخطوة 2 — حكم كلود):
 * تحميل النموذج من التخزين → مسح الخيوط {2, 4} → توليد greedy قصير
 * → تقرير زمن التحميل + TTFT + كلمات/ثانية + ذروة الذاكرة + حرارة البطارية.
 * التوقع (كلود): ~3.5 كلمة/ثانية، ~1.2–1.4 جيجا ذاكرة.
 * التشغيل كله على خيط خلفي؛ شاشة القياس لوحدها، مش شاشة رئيسية.
 */
class BenchmarkViewModel(app: Application) : AndroidViewModel(app) {

    val modelPath = MutableStateFlow("/sdcard/Download/Qwen2.5-1.5B-Instruct-Q4_K_M.gguf")
    val prompt = MutableStateFlow("اكتب ثلاث جمل قصيرة عن ريغا، عاصمة لاتفيا:")
    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running
    private val _liveText = MutableStateFlow("")
    val liveText: StateFlow<String> = _liveText
    private val _results = MutableStateFlow<List<BenchResult>>(emptyList())
    val results: StateFlow<List<BenchResult>> = _results

    fun run() {
        if (_running.value) return
        viewModelScope.launch(Dispatchers.Default) {
            _running.value = true
            _liveText.value = ""
            _results.value = emptyList()
            val out = mutableListOf<BenchResult>()
            val path = modelPath.value.trim()
            val file = File(path)
            if (!file.exists()) {
                out += BenchResult(
                    threads = 0,
                    error = "ملف النموذج مش موجود: $path — نزّل ملف الـ 986 ميجا في Downloads الأول"
                )
                _results.value = out
                _running.value = false
                return@launch
            }

            // 1) تحميل النموذج (n_ctx=1024, n_batch=256 — حكم كلود).
            val tLoad0 = System.currentTimeMillis()
            val handle = try {
                LlamaBridge.nativeLoadModel(path, 1024, 256, 2)
            } catch (e: UnsatisfiedLinkError) {
                0L
            }
            val loadMs = System.currentTimeMillis() - tLoad0
            if (handle == 0L) {
                out += BenchResult(threads = 0, error = "تحميل النموذج فشل — اتأكد إن الملف GGUF سليم وكامل")
                _results.value = out
                _running.value = false
                return@launch
            }

            try {
                val batteryTemp = readBatteryTempC()
                val pssMb = readPssMb()
                // 2) مسح الخيوط {2, 4} (حكم كلود: متثبّتش على رقم واحد).
                for (threads in listOf(2, 4)) {
                    LlamaBridge.nativeSetThreads(handle, threads)
                    val generated = StringBuilder()
                    val res = LlamaBridge.nativeGenerate(
                        handle, prompt.value, 32
                    ) { piece ->
                        generated.append(piece)
                        _liveText.value = generated.toString()
                    }
                    if (res[0] < 0) {
                        out += BenchResult(
                            threads = threads,
                            loadMs = if (threads == 2) loadMs else 0,
                            error = "التوليد فشل عند $threads خيوط"
                        )
                    } else {
                        out += BenchResult(
                            threads = threads,
                            loadMs = if (threads == 2) loadMs else 0,
                            ttftMs = res[0],
                            tokPerSec = res[1],
                            peakRamMb = res[2],
                            pssMb = pssMb,
                            batteryTempC = batteryTemp,
                            generatedText = generated.toString()
                        )
                    }
                    _results.value = out.toList()
                }
            } finally {
                LlamaBridge.nativeFreeModel(handle)
            }
            _running.value = false
        }
    }

    /** حرارة البطارية بالسيليزيوس (ACTION_BATTERY_CHANGED — حكم كلود: /sys مسدود بـ SELinux). */
    private fun readBatteryTempC(): Float {
        val app = getApplication<Application>()
        val intent = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        return temp / 10f
    }

    /** ذاكرة العملية PSS بالميجابايت (جنب VmHWM اللي جاي من النيتف — حكم كلود). */
    private fun readPssMb(): Float {
        val app = getApplication<Application>()
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val infos = am.getProcessMemoryInfo(intArrayOf(Process.myPid()))
        if (infos.isNullOrEmpty()) return -1f
        return infos[0].totalPss / 1024f
    }
}

@Composable
fun BenchmarkScreen(
    onBack: () -> Unit,
    viewModel: BenchmarkViewModel = viewModel()
) {
    val modelPath by viewModel.modelPath.collectAsState()
    val prompt by viewModel.prompt.collectAsState()
    val running by viewModel.running.collectAsState()
    val liveText by viewModel.liveText.collectAsState()
    val results by viewModel.results.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = onBack) { Text("← رجوع") }
        }
        item {
            Text(
                text = "قياس المخ المحلي",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            Text(
                text = "بيحمّل النموذج (Qwen2.5-1.5B) من التخزين وبيقيس سرعته وذاكرته على جهازك — التوقع حوالي 3.5 كلمة/ثانية و1.2–1.4 جيجا ذاكرة. التشغيل بياخد حوالي دقيقة.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        item {
            OutlinedTextField(
                value = modelPath,
                onValueChange = { viewModel.modelPath.value = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("مسار ملف النموذج") },
                singleLine = true,
                enabled = !running
            )
        }
        item {
            OutlinedTextField(
                value = prompt,
                onValueChange = { viewModel.prompt.value = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("برومبت القياس") },
                minLines = 2,
                maxLines = 3,
                enabled = !running
            )
        }
        item {
            Button(
                onClick = { viewModel.run() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !running
            ) {
                Text(if (running) "بيقيس…" else "ابدأ القياس")
            }
        }
        if (running) {
            item { CircularProgressIndicator() }
        }
        if (liveText.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = "النص المولّد", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = liveText, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        items(results) { r ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (r.error.isNotEmpty()) {
                        Text(text = "✗ ${r.error}", fontWeight = FontWeight.Bold)
                    } else {
                        Text(
                            text = if (r.threads == 0) "النتيجة" else "${r.threads} خيوط",
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (r.loadMs > 0) Text(text = "زمن التحميل: ${r.loadMs} مللي ثانية")
                        Text(text = "TTFT (أول رمز): ${r.ttftMs.toInt()} مللي ثانية")
                        Text(text = "السرعة: ${"%.1f".format(r.tokPerSec)} كلمة/ثانية")
                        Text(text = "ذروة الذاكرة (VmHWM): ${"%.0f".format(r.peakRamMb)} ميجا")
                        Text(text = "ذاكرة العملية (PSS): ${"%.0f".format(r.pssMb)} ميجا")
                        Text(text = "حرارة البطارية: ${"%.1f".format(r.batteryTempC)}°م")
                        if (r.generatedText.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = r.generatedText, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        val best = results.filter { it.error.isEmpty() }.maxByOrNull { it.tokPerSec }
        if (best != null && !running) {
            item {
                Text(
                    text = "الأسرع: ${best.threads} خيوط (${"%.1f".format(best.tokPerSec)} كلمة/ثانية)" +
                        if (best.tokPerSec >= 2.5f) " — ضمن التوقع ✓" else " — أبطأ من التوقع (2.5–5)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}
