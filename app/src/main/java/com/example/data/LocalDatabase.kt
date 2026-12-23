package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val category: String,
    val tagsJoined: String,
    val pinned: Boolean,
    val updatedAtMs: Long
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val details: String,
    val priority: String,
    val status: String,
    val category: String,
    val repeatRule: String,
    val dueEpochMs: Long,
    val overnightAllowed: Boolean,
    val lastResult: String,
    val updatedAtMs: Long
)

@Entity(tableName = "audit_logs")
data class AuditEntity(
    @PrimaryKey val id: String,
    val module: String,
    val action: String,
    val riskLevel: String,
    val status: String,
    val reason: String,
    val verified: Boolean,
    val updatedAtMs: Long
)

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY pinned DESC, updatedAtMs DESC")
    fun observeAll(): Flow<List<MemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MemoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM memories WHERE category = :category")
    suspend fun clearCategory(category: String)

    @Query("DELETE FROM memories")
    suspend fun clearAll()
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM tasks")
    suspend fun clearAll()
}

@Dao
interface AuditDao {
    @Query("SELECT * FROM audit_logs ORDER BY updatedAtMs DESC LIMIT 200")
    fun observeAll(): Flow<List<AuditEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<AuditEntity>)

    @Query("DELETE FROM audit_logs")
    suspend fun clearAll()
}

@Database(
    entities = [MemoryEntity::class, TaskEntity::class, AuditEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ItachiDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun taskDao(): TaskDao
    abstract fun auditDao(): AuditDao

    companion object {
        @Volatile
        private var INSTANCE: ItachiDatabase? = null

        fun getInstance(context: Context): ItachiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ItachiDatabase::class.java,
                    "itachi_local_cache.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
