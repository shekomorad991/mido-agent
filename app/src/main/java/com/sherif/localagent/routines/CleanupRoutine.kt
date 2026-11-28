package com.sherif.localagent.routines

import android.content.Context
import com.sherif.localagent.memory.AppDatabase
import java.io.File
import kotlin.math.roundToInt

/**
 * روتين التنظيف — هيكل المرحلة 1.
 * القاعدة الذهبية من التصميم: التنظيف من القايمة البيضاء بس،
 * وهي مجلدات بيحددها شريف بنفسه الأول (Facts بمفتاح "whitelist_folder").
 * القايمة بتبدأ فاضية — يعني الروتين مش بيمسح أي حاجة لحد ما شريف يضيف مجلدات.
 * المسموح مسحه داخل المجلدات دي: ملفات مؤقتة (*.tmp) ومجلدات الكاش بس.
 * الصور والمستندات محظورة تمامًا.
 */
object CleanupRoutine : Routine {

    override val name: String = "تنظيف الملفات المؤقتة"

    const val WHITELIST_KEY = "whitelist_folder"

    /** أسماء وامتدادات الملفات اللي تعتبر «مؤقتة بلا قيمة». */
    private val junkNames = setOf("cache", ".tmp", ".temp")
    private val junkExtensions = setOf("tmp", "temp", "log")

    override suspend fun execute(context: Context, db: AppDatabase): String {
        // 1) اقرأ القايمة البيضاء من الذاكرة المحلية.
        val folders = db.factDao().byKey(WHITELIST_KEY).map { it.value }
        if (folders.isEmpty()) {
            return "القايمة البيضاء فاضية — ضيف مجلدات الأول من الإعدادات"
        }

        // 2) امسح المؤقتات بس من المجلدات دي — ولا حاجة تانية.
        var deletedFiles = 0
        var freedBytes = 0L
        for (path in folders) {
            val dir = File(path)
            if (!dir.exists() || !dir.isDirectory) continue
            val (count, bytes) = cleanDir(dir)
            deletedFiles += count
            freedBytes += bytes
        }

        // 3) بلّغ بالمحذوف والمساحة (سطر واحد).
        val freedMb = (freedBytes / 1024.0 / 1024.0 * 10).roundToInt() / 10.0
        return "اتمسح $deletedFiles ملف مؤقت — اتحرر $freedMb ميجا"
    }

    /** امسح الملفات المؤقتة داخل مجلد واحد (ومجلداته الفرعية). */
    private fun cleanDir(dir: File): Pair<Int, Long> {
        var count = 0
        var bytes = 0L
        val children = dir.listFiles() ?: return 0 to 0L
        for (child in children) {
            if (child.isDirectory) {
                // مجلد كاش بالاسم: امسح محتواه كله (هو كاش).
                if (child.name.lowercase() in junkNames) {
                    val (c, b) = deleteRecursively(child)
                    count += c
                    bytes += b
                } else {
                    val (c, b) = cleanDir(child)
                    count += c
                    bytes += b
                }
            } else if (isJunkFile(child)) {
                val size = child.length()
                if (child.delete()) {
                    count++
                    bytes += size
                }
            }
        }
        return count to bytes
    }

    private fun isJunkFile(file: File): Boolean {
        val name = file.name.lowercase()
        return junkNames.any { name.endsWith(it) } ||
            file.extension.lowercase() in junkExtensions
    }

    private fun deleteRecursively(dir: File): Pair<Int, Long> {
        var count = 0
        var bytes = 0L
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                val (c, b) = deleteRecursively(child)
                count += c
                bytes += b
            } else {
                val size = child.length()
                if (child.delete()) {
                    count++
                    bytes += size
                }
            }
        }
        // المجلد نفسه بيتمسح بعد ما يفضى — مش بنعدّه ملف.
        dir.delete()
        return count to bytes
    }
}
