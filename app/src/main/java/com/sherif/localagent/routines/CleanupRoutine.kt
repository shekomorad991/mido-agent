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
 * المسموح مسحه داخل المجلدات دي: ملفات مؤقتة (*.tmp / *.temp) ومجلدات الكاش بس.
 * الصور والمستندات والوسائط محظورة تمامًا — حتى لو كانت جوه مجلد كاش.
 *
 * (تصحيحات مراجعة كلود 28 نوفمبر 2026: حارس الجذر والروابط الرمزية،
 *  حماية الامتدادات، وإزالة مطابقة الأسماء الواسعة، وتسجيل مسارات المحذوفات.)
 */
object CleanupRoutine : Routine {

    override val name: String = "تنظيف الملفات المؤقتة"

    /** الحذف لا رجعة فيه — أي أمر تنظيف جاي من القناة بيستنى موافقة شريف. */
    override val isIrreversible: Boolean = true

    const val WHITELIST_KEY = "whitelist_folder"

    /** أسماء مجلدات الكاش — بيتعامل مع محتواها بس، مش المجلد نفسه ككتلة. */
    private val cacheDirNames = setOf("cache", ".cache", ".tmp", ".temp")

    /** الامتدادات المؤقتة الوحيدة اللي بتتمسح كملفات. */
    private val junkExtensions = setOf("tmp", "temp")

    /** امتدادات محمية — مبتتمسحش أبدًا حتى جوه مجلد كاش. */
    private val protectedExtensions = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "dng", "raw",
        "mp4", "mkv", "mov", "3gp", "avi", "mp3", "m4a", "wav", "flac", "aac", "ogg",
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "odt", "ods",
        "csv", "zip", "rar", "7z", "apk"
    )

    /** أسماء جذور ممنوعة — أي مسار فيه واحد منها بيترفض كله. */
    private val forbiddenRootNames = setOf(
        "dcim", "pictures", "documents", "download", "movies", "music", "whatsapp"
    )

    override suspend fun execute(context: Context, db: AppDatabase): String {
        // 1) اقرأ القايمة البيضاء من الذاكرة المحلية.
        val folders = db.factDao().byKey(WHITELIST_KEY).map { it.value }
        if (folders.isEmpty()) {
            return "القايمة البيضاء فاضية — مفيش مجلدات للتنظيف (إضافة المجلدات من الإعدادات في المراحل الجاية)"
        }

        // 2) امسح المؤقتات بس من المجلدات دي — ولا حاجة تانية.
        var deletedFiles = 0
        var freedBytes = 0L
        val deletedPaths = ArrayList<String>()
        for (path in folders) {
            val root = try {
                File(path).canonicalFile
            } catch (_: Exception) {
                continue
            }
            if (!root.isDirectory || isForbiddenRoot(root)) continue
            val (count, bytes, paths) = cleanDir(root, root)
            deletedFiles += count
            freedBytes += bytes
            deletedPaths += paths
        }

        // 3) بلّغ بالمحذوف والمساحة — والمسارات نفسها (مفيش حاجة من ورا شريف).
        val freedMb = (freedBytes / 1024.0 / 1024.0 * 10).roundToInt() / 10.0
        val report = StringBuilder("اتمسح $deletedFiles ملف مؤقت — اتحرر $freedMb ميجا")
        if (deletedPaths.isNotEmpty()) {
            report.append("\n").append(deletedPaths.take(10).joinToString("\n"))
            if (deletedPaths.size > 10) {
                report.append("\n…و ${deletedPaths.size - 10} ملف آخر")
            }
        }
        return report.toString()
    }

    /** الجذر ده ممنوع؟ (قصير أوي، أو فيه مجلد محمي زي DCIM أو Download). */
    private fun isForbiddenRoot(root: File): Boolean {
        val parts = root.path.split('/').filter { it.isNotEmpty() }
        return parts.size < 4 || parts.any { it.lowercase() in forbiddenRootNames }
    }

    /** الملف ده لسه جوه الجذر؟ (بيمنع الهروب بالروابط الرمزية). */
    private fun isInside(root: File, f: File): Boolean = try {
        f.canonicalPath.startsWith(root.canonicalPath + File.separator)
    } catch (_: Exception) {
        false
    }

    /** امسح الملفات المؤقتة داخل مجلد واحد (ومجلداته الفرعية). */
    private fun cleanDir(dir: File, root: File): Triple<Int, Long, List<String>> {
        var count = 0
        var bytes = 0L
        val paths = ArrayList<String>()
        val children = dir.listFiles() ?: return Triple(0, 0L, emptyList())
        for (child in children) {
            if (!isInside(root, child)) continue
            if (child.isDirectory) {
                val (c, b, p) = if (child.name.lowercase() in cacheDirNames) {
                    deleteCacheDir(child, root)
                } else {
                    cleanDir(child, root)
                }
                count += c
                bytes += b
                paths += p
            } else if (child.extension.lowercase() in junkExtensions) {
                val size = child.length()
                if (child.delete()) {
                    count++
                    bytes += size
                    paths += child.path
                }
            }
        }
        return Triple(count, bytes, paths)
    }

    /** امسح محتوى مجلد كاش — بس الملفات غير المحمية، مش كل حاجة. */
    private fun deleteCacheDir(dir: File, root: File): Triple<Int, Long, List<String>> {
        var count = 0
        var bytes = 0L
        val paths = ArrayList<String>()
        dir.listFiles()?.forEach { child ->
            if (!isInside(root, child)) return@forEach
            if (child.isDirectory) {
                val (c, b, p) = deleteCacheDir(child, root)
                count += c
                bytes += b
                paths += p
            } else if (child.extension.lowercase() !in protectedExtensions) {
                val size = child.length()
                if (child.delete()) {
                    count++
                    bytes += size
                    paths += child.path
                }
            }
        }
        dir.delete() // بينجح بس لو المجلد فضي فعلًا
        return Triple(count, bytes, paths)
    }
}
