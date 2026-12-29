package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface StudioDao {
    // Projects
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAllProjects(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    fun observeProject(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProject(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProject(id: String)

    // Files
    @Query("SELECT * FROM files WHERE projectId = :projectId ORDER BY category, path")
    fun observeFiles(projectId: String): Flow<List<StudioFileEntity>>

    @Query("SELECT * FROM files WHERE projectId = :projectId ORDER BY category, path")
    suspend fun getFiles(projectId: String): List<StudioFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFile(file: StudioFileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFiles(files: List<StudioFileEntity>)

    @Query("DELETE FROM files WHERE id = :fileId")
    suspend fun deleteFile(fileId: String)

    @Query("DELETE FROM files WHERE projectId = :projectId")
    suspend fun clearFiles(projectId: String)

    // Snapshots
    @Query("SELECT * FROM snapshots WHERE projectId = :projectId ORDER BY createdAt DESC LIMIT 30")
    fun observeSnapshots(projectId: String): Flow<List<SnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: SnapshotEntity)

    @Query("SELECT * FROM snapshots WHERE id = :snapshotId LIMIT 1")
    suspend fun getSnapshot(snapshotId: String): SnapshotEntity?

    @Query("DELETE FROM snapshots WHERE projectId = :projectId")
    suspend fun clearSnapshots(projectId: String)

    // Messages
    @Query("SELECT * FROM messages WHERE projectId = :projectId ORDER BY createdAt ASC")
    fun observeMessages(projectId: String): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: ChatMessageEntity)

    @Query("DELETE FROM messages WHERE projectId = :projectId")
    suspend fun clearMessages(projectId: String)

    // Mock DB (scoped per projectId)
    @Query("SELECT * FROM mock_db WHERE projectId = :projectId ORDER BY collectionKey ASC")
    fun observeMockDb(projectId: String): Flow<List<MockDbEntity>>

    @Query("SELECT * FROM mock_db WHERE projectId = :projectId")
    suspend fun getMockDb(projectId: String): List<MockDbEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMockCollection(entity: MockDbEntity)

    @Query("DELETE FROM mock_db WHERE projectId = :projectId")
    suspend fun clearMockDb(projectId: String)

    // Isolated Secrets (encrypted via AndroidKeyStore AES-256-GCM)
    @Query("SELECT * FROM secrets")
    suspend fun getAllSecrets(): List<SecretEntity>

    @Query("SELECT * FROM secrets WHERE keyName = :keyName LIMIT 1")
    suspend fun getSecret(keyName: String): SecretEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSecret(secret: SecretEntity)

    @Query("DELETE FROM secrets WHERE keyName = :keyName")
    suspend fun deleteSecret(keyName: String)
}

@Database(
    entities = [
        ProjectEntity::class,
        StudioFileEntity::class,
        SnapshotEntity::class,
        ChatMessageEntity::class,
        MockDbEntity::class,
        SecretEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class ArtyverseDatabase : RoomDatabase() {
    abstract fun studioDao(): StudioDao

    companion object {
        @Volatile
        private var INSTANCE: ArtyverseDatabase? = null

        fun getInstance(context: Context): ArtyverseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArtyverseDatabase::class.java,
                    STUDIO_DB_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
