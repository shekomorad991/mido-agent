package com.sherif.localagent.memory

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * قاعدة بيانات ميدو المحلية (Room/SQLite).
 * كل البيانات على الجهاز — مفيش مزامنة سحابية، ومفيش حاجة بتطلع برّه
 * إلا حزمة التصعيد المحددة (المرحلة 3).
 */
@Database(
    entities = [Routine::class, Fact::class, Lesson::class, TaskLog::class, ChannelToken::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun routineDao(): RoutineDao
    abstract fun factDao(): FactDao
    abstract fun lessonDao(): LessonDao
    abstract fun taskLogDao(): TaskLogDao
    abstract fun channelTokenDao(): ChannelTokenDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "mido.db"
                )
                    // المرحلة 1: قاعدة جديدة — عند تغيير المخطط في المراحل الجاية نعمل ترحيل سليم.
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }
}
