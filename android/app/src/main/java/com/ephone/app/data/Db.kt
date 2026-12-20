package com.ephone.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "studio_scripts")
data class StudioScript(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val storyBackground: String = "",
    val storyGoal: String = "",
    val openingRemark: String = "",
    val character1Identity: String = "",
    val character2Identity: String = "",
)

@Entity(tableName = "studio_history")
data class StudioHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scriptName: String = "",
    val storyGoal: String = "",
    val novelContent: String = "",
    val timestamp: Long = 0,
    val role1: String = "",
    val role2: String = "",
)

@Dao
interface StudioDao {
    @Query("SELECT * FROM studio_scripts ORDER BY id DESC")
    fun scripts(): Flow<List<StudioScript>>

    @Query("SELECT * FROM studio_scripts")
    suspend fun allScripts(): List<StudioScript>

    @Query("SELECT * FROM studio_scripts WHERE id = :id")
    suspend fun script(id: Long): StudioScript?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveScript(s: StudioScript): Long

    @Delete
    suspend fun deleteScript(s: StudioScript)

    @Query("DELETE FROM studio_scripts")
    suspend fun clearScripts()

    @Query("SELECT * FROM studio_history ORDER BY timestamp DESC")
    fun histories(): Flow<List<StudioHistory>>

    @Query("SELECT * FROM studio_history")
    suspend fun allHistories(): List<StudioHistory>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveHistory(h: StudioHistory): Long

    @Delete
    suspend fun deleteHistory(h: StudioHistory)

    @Query("DELETE FROM studio_history")
    suspend fun clearHistories()
}

@Database(entities = [StudioScript::class, StudioHistory::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun studio(): StudioDao

    companion object {
        @Volatile
        private var inst: AppDb? = null

        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "ephone.db")
                .fallbackToDestructiveMigration()
                .build()
                .also { inst = it }
        }
    }
}
