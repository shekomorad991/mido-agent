package com.sherif.localagent.memory

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    @Insert
    suspend fun insert(routine: Routine): Long

    @Query("SELECT * FROM routines WHERE approved = 1 ORDER BY name")
    fun approvedRoutines(): Flow<List<Routine>>

    @Query("SELECT * FROM routines ORDER BY name")
    fun allRoutines(): Flow<List<Routine>>

    @Query("SELECT * FROM routines WHERE name = :name LIMIT 1")
    suspend fun byName(name: String): Routine?
}

@Dao
interface FactDao {
    @Insert
    suspend fun insert(fact: Fact): Long

    @Query("SELECT * FROM facts WHERE `key` = :key")
    suspend fun byKey(key: String): List<Fact>

    @Query("DELETE FROM facts WHERE `key` = :key AND value = :value")
    suspend fun delete(key: String, value: String)
}

@Dao
interface LessonDao {
    @Insert
    suspend fun insert(lesson: Lesson): Long

    @Query("SELECT * FROM lessons ORDER BY createdAt DESC")
    fun allLessons(): Flow<List<Lesson>>
}

@Dao
interface TaskLogDao {
    @Insert
    suspend fun insert(log: TaskLog): Long

    @Query("SELECT * FROM logs ORDER BY finishedAt DESC LIMIT :limit")
    fun recent(limit: Int = 20): Flow<List<TaskLog>>

    @Query("SELECT * FROM logs ORDER BY finishedAt DESC LIMIT :limit")
    suspend fun recentOnce(limit: Int = 20): List<TaskLog>
}

/** رموز جلسات قناة الوكلاء — بالهاش بس (المرحلة 3). */
@Dao
interface ChannelTokenDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(token: ChannelToken)

    @Query("SELECT * FROM channel_tokens WHERE tokenHash = :hash LIMIT 1")
    suspend fun byHash(hash: String): ChannelToken?

    @Query("DELETE FROM channel_tokens WHERE expiresAt <= :now")
    suspend fun deleteExpired(now: Long)

    @Query("DELETE FROM channel_tokens WHERE tokenHash = :hash")
    suspend fun deleteByHash(hash: String)

    @Query("SELECT * FROM channel_tokens ORDER BY createdAt DESC")
    suspend fun all(): List<ChannelToken>
}
