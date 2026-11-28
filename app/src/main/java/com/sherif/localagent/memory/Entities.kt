package com.sherif.localagent.memory

import androidx.room.Entity
import androidx.room.PrimaryKey

/** مسار (روتين) متعلم ومعتمد — خطوات ثابتة لمهمة متكررة. */
@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,            // مثال: «افتح الجيميل»
    val triggerWords: String,    // كلمات مفتاحية مفصولة بفاصلة — المرحلة 1: مطابقة بسيطة
    val stepsJson: String,       // خطوات الروتين (JSON) — المرحلة 2: بتتولد من التعلم
    val approved: Boolean = false, // لا مسار بلا اعتماد
    val createdAt: Long = System.currentTimeMillis()
)

/** حقيقة ثابتة عن شريف أو جهازه (مثال: مجلدات القايمة البيضاء للتنظيف). */
@Entity(tableName = "facts")
data class Fact(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val key: String,             // مثال: "whitelist_folder"
    val value: String,           // مثال: "/storage/emulated/0/Android/data/.../cache"
    val createdAt: Long = System.currentTimeMillis()
)

/** درس مستخلص — قاعدة عامة من تصعيد سابق لدان (المرحلة 3) أو تصحيح من شريف. */
@Entity(tableName = "lessons")
data class Lesson(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val rule: String,            // القاعدة بصيغة قابلة للتطبيق المباشر
    val source: String,          // "DAN" أو "SHERIF" أو "PENDING"
    val createdAt: Long = System.currentTimeMillis()
)

/** سجل تنفيذ — كل مهمة بوقتها وخطواتها ونتيجتها. */
@Entity(tableName = "logs")
data class TaskLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskName: String,
    val command: String,
    val result: String,
    val success: Boolean,
    val startedAt: Long,
    val finishedAt: Long
)
