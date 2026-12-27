package com.starboyzind.metaforgepro.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "metadata_presets")
data class MetadataPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val encryptedPayloadJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "edit_history")
data class EditHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaUri: String,
    val fileName: String,
    val encryptedDiffSummary: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val encryptedOriginalName: String,
    val vaultFilePath: String,
    val thumbFilePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Dao
interface PresetDao {
    @Query("SELECT * FROM metadata_presets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MetadataPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(preset: MetadataPresetEntity): Long

    @Delete
    suspend fun delete(preset: MetadataPresetEntity)
}

@Dao
interface EditHistoryDao {
    @Query("SELECT * FROM edit_history ORDER BY timestamp DESC LIMIT 100")
    fun observeRecent(): Flow<List<EditHistoryEntity>>

    @Insert
    suspend fun insert(entry: EditHistoryEntity)

    @Query("DELETE FROM edit_history")
    suspend fun clearAll()
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<VaultItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: VaultItemEntity): Long

    @Delete
    suspend fun delete(item: VaultItemEntity)
}

@Database(
    entities = [
        MetadataPresetEntity::class,
        EditHistoryEntity::class,
        VaultItemEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao
    abstract fun editHistoryDao(): EditHistoryDao
    abstract fun vaultDao(): VaultDao
}
