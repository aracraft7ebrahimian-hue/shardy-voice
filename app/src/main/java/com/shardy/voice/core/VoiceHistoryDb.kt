package com.shardy.voice.core

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "voice_history")
data class VoiceHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val text: String,
    val languageCode: String = "fa",
    val durationSeconds: Float = 0f,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface VoiceHistoryDao {
    @Query("SELECT * FROM voice_history ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<VoiceHistoryEntity>>

    @Query("SELECT * FROM voice_history WHERE text LIKE '%' || :query || '%' ORDER BY createdAtMillis DESC")
    fun search(query: String): Flow<List<VoiceHistoryEntity>>

    @Insert
    suspend fun insert(entity: VoiceHistoryEntity): Long

    @Query("DELETE FROM voice_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM voice_history")
    suspend fun deleteAll()
}

@Database(entities = [VoiceHistoryEntity::class], version = 1, exportSchema = false)
abstract class VoiceHistoryDatabase : RoomDatabase() {
    abstract fun dao(): VoiceHistoryDao

    companion object {
        fun build(context: Context): VoiceHistoryDatabase =
            Room.databaseBuilder(context.applicationContext, VoiceHistoryDatabase::class.java, "shardy_voice.db")
                .build()
    }
}

interface VoiceHistoryStore {
    suspend fun add(text: String, languageCode: String, durationSeconds: Float): Long
    suspend fun deleteById(id: Long)
    suspend fun deleteAll()
    fun observeAll(): Flow<List<VoiceHistoryEntity>>
    fun search(query: String): Flow<List<VoiceHistoryEntity>>
}

class VoiceHistoryRepository(private val dao: VoiceHistoryDao) : VoiceHistoryStore {
    override fun observeAll(): Flow<List<VoiceHistoryEntity>> = dao.observeAll()

    override fun search(query: String): Flow<List<VoiceHistoryEntity>> {
        val clean = query.trim()
        return if (clean.isEmpty()) dao.observeAll() else dao.search(clean)
    }

    override suspend fun add(text: String, languageCode: String, durationSeconds: Float): Long {
        val clean = text.trim()
        if (clean.isEmpty()) return -1L
        return dao.insert(
            VoiceHistoryEntity(
                text = clean,
                languageCode = languageCode,
                durationSeconds = durationSeconds,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteById(id: Long) = dao.deleteById(id)

    override suspend fun deleteAll() = dao.deleteAll()
}

/**
 * Pure in-memory history manager & Persian-aware search helper (used in unit tests).
 */
object VoiceHistoryManagerHelper {
    fun normalizeForSearch(text: String): String =
        text.lowercase()
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('ة', 'ه')
            .replace("\u200c", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun filterItems(items: List<VoiceHistoryEntity>, query: String): List<VoiceHistoryEntity> {
        val q = normalizeForSearch(query)
        if (q.isEmpty()) return items.sortedByDescending { it.createdAtMillis }
        return items
            .filter { normalizeForSearch(it.text).contains(q) }
            .sortedByDescending { it.createdAtMillis }
    }
}
