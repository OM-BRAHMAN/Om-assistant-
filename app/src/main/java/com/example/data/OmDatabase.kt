package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactAliasDao {
    @Query("SELECT * FROM contact_aliases ORDER BY spokenName ASC")
    fun observeAll(): Flow<List<ContactAliasEntity>>

    @Query("SELECT * FROM contact_aliases ORDER BY spokenName ASC")
    suspend fun getAll(): List<ContactAliasEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(alias: ContactAliasEntity)

    @Delete
    suspend fun delete(alias: ContactAliasEntity)
}

@Dao
interface CommandLogDao {
    @Query("SELECT * FROM command_logs ORDER BY timestampMillis DESC LIMIT 100")
    fun observeRecent(): Flow<List<CommandLogEntity>>

    @Query(
        "SELECT commandText FROM command_logs WHERE succeeded = 1 " +
            "GROUP BY commandText ORDER BY COUNT(*) DESC LIMIT 6"
    )
    fun observeFrequentCommands(): Flow<List<String>>

    @Insert
    suspend fun insert(entry: CommandLogEntity)

    @Query("DELETE FROM command_logs")
    suspend fun clearAll()
}

@Dao
interface MemoryFactDao {
    @Query("SELECT * FROM memory_facts ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<MemoryFactEntity>>

    @Query("SELECT * FROM memory_facts ORDER BY updatedAtMillis DESC")
    suspend fun getAll(): List<MemoryFactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(fact: MemoryFactEntity)

    @Delete
    suspend fun delete(fact: MemoryFactEntity)

    @Query("DELETE FROM memory_facts")
    suspend fun clearAll()
}

@Dao
interface VoiceShortcutDao {
    @Query("SELECT * FROM voice_shortcuts ORDER BY usageCount DESC, triggerPhrase ASC")
    fun observeAll(): Flow<List<VoiceShortcutEntity>>

    @Query("SELECT * FROM voice_shortcuts ORDER BY usageCount DESC, triggerPhrase ASC")
    suspend fun getAll(): List<VoiceShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(shortcut: VoiceShortcutEntity)

    @Query("UPDATE voice_shortcuts SET usageCount = usageCount + 1, lastUsedMillis = :now WHERE id = :id")
    suspend fun incrementUsage(id: Long, now: Long = System.currentTimeMillis())

    @Delete
    suspend fun delete(shortcut: VoiceShortcutEntity)

    @Query("DELETE FROM voice_shortcuts")
    suspend fun clearAll()
}

@Dao
interface CallTranscriptDao {
    @Query("SELECT * FROM call_transcripts ORDER BY timestampMillis DESC LIMIT 50")
    fun observeAll(): Flow<List<CallTranscriptEntity>>

    @Query("SELECT * FROM call_transcripts ORDER BY timestampMillis DESC")
    suspend fun getAll(): List<CallTranscriptEntity>

    @Insert
    suspend fun insert(entry: CallTranscriptEntity): Long

    @Delete
    suspend fun delete(entry: CallTranscriptEntity)

    @Query("DELETE FROM call_transcripts")
    suspend fun clearAll()
}

@Database(
    entities = [
        ContactAliasEntity::class,
        CommandLogEntity::class,
        MemoryFactEntity::class,
        VoiceShortcutEntity::class,
        CallTranscriptEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class OmDatabase : RoomDatabase() {
    abstract fun contactAliasDao(): ContactAliasDao
    abstract fun commandLogDao(): CommandLogDao
    abstract fun memoryFactDao(): MemoryFactDao
    abstract fun voiceShortcutDao(): VoiceShortcutDao
    abstract fun callTranscriptDao(): CallTranscriptDao

    companion object {
        @Volatile
        private var INSTANCE: OmDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `memory_facts` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`detail` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`updatedAtMillis` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `voice_shortcuts` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`triggerPhrase` TEXT NOT NULL, " +
                        "`expandedCommand` TEXT NOT NULL, " +
                        "`usageCount` INTEGER NOT NULL, " +
                        "`lastUsedMillis` INTEGER NOT NULL)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `call_transcripts` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`timestampMillis` INTEGER NOT NULL, " +
                        "`contactName` TEXT NOT NULL, " +
                        "`phoneNumber` TEXT NOT NULL, " +
                        "`deliveredMessage` TEXT NOT NULL, " +
                        "`recipientConfirmed` INTEGER NOT NULL, " +
                        "`transcriptText` TEXT NOT NULL, " +
                        "`summaryText` TEXT NOT NULL, " +
                        "`callStatusLabel` TEXT NOT NULL)"
                )
            }
        }

        fun getInstance(context: Context): OmDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OmDatabase::class.java,
                    "om_assistant_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
