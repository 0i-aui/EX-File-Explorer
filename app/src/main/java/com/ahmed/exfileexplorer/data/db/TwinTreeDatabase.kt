package com.ahmed.exfileexplorer.data.db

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

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val path: String,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "servers")
data class ServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val protocol: String,
    val host: String,
    val port: Int,
    val username: String,
    val encryptedPassword: String,
    val startDirectory: String = "/",
    val authMethod: String = "password", // password | key | prompt
    val encryptedPrivateKeyPem: String = "",
    val encryptedPassphrase: String = "",
    val knownHostFingerprint: String = "",
    val lastConnectedAt: Long = 0L
)

@Entity(tableName = "trash")
data class TrashEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val originalPath: String,
    val trashFilePath: String,
    val size: Long,
    val isDirectory: Boolean,
    val deletedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_profiles")
data class SyncProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sourcePath: String,
    val targetPath: String,
    val mode: String = "one_way", // one_way | two_way
    val conflictRule: String = "newer_wins", // newer_wins | overwrite | skip
    val lastSyncAt: Long = 0L,
    val lastSummary: String = ""
)

@Dao
interface TwinTreeDao {
    @Query("SELECT * FROM favorites ORDER BY sortOrder ASC, createdAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(item: FavoriteEntity): Long

    @Query("UPDATE favorites SET title = :title WHERE id = :id")
    suspend fun renameFavorite(id: Long, title: String)

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun deleteFavorite(id: Long)

    @Query("SELECT * FROM servers ORDER BY protocol ASC, name ASC")
    fun observeServers(): Flow<List<ServerEntity>>

    @Query("SELECT * FROM servers WHERE id = :id LIMIT 1")
    suspend fun getServerById(id: Long): ServerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertServer(server: ServerEntity): Long

    @Query("DELETE FROM servers WHERE id = :id")
    suspend fun deleteServer(id: Long)

    @Query("UPDATE servers SET knownHostFingerprint = :fingerprint, lastConnectedAt = :ts WHERE id = :id")
    suspend fun updateHostFingerprint(id: Long, fingerprint: String, ts: Long = System.currentTimeMillis())

    @Query("SELECT * FROM trash ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<TrashEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrash(entry: TrashEntity): Long

    @Query("DELETE FROM trash WHERE id = :id")
    suspend fun deleteTrash(id: Long)

    @Query("DELETE FROM trash")
    suspend fun clearTrash()

    @Query("SELECT * FROM sync_profiles ORDER BY id DESC")
    fun observeSyncProfiles(): Flow<List<SyncProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncProfile(profile: SyncProfileEntity): Long

    @Query("DELETE FROM sync_profiles WHERE id = :id")
    suspend fun deleteSyncProfile(id: Long)

    @Query("UPDATE sync_profiles SET lastSyncAt = :ts, lastSummary = :summary WHERE id = :id")
    suspend fun updateSyncResult(id: Long, ts: Long, summary: String)
}

@Database(
    entities = [
        FavoriteEntity::class,
        ServerEntity::class,
        TrashEntity::class,
        SyncProfileEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TwinTreeDatabase : RoomDatabase() {
    abstract fun dao(): TwinTreeDao

    companion object {
        @Volatile private var instance: TwinTreeDatabase? = null

        fun getInstance(context: Context): TwinTreeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TwinTreeDatabase::class.java,
                    "twintree.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
