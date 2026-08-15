package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * 1. Session Lock Entity: Enforces a strict single-device limit per activation code.
 * Ensures that once an activation code is bound to a specific hardware UUID (deviceId),
 * no secondary devices can use the same session concurrently.
 */
@Entity(tableName = "user_sessions")
data class UserSession(
    @PrimaryKey
    val activationCode: String,
    
    @ColumnInfo(name = "device_id")
    val deviceId: String,
    
    @ColumnInfo(name = "last_active_timestamp")
    val lastActiveTimestamp: Long,
    
    @ColumnInfo(name = "session_token")
    val sessionToken: String,
    
    @ColumnInfo(name = "is_locked")
    val isLocked: Boolean = true,
    
    @ColumnInfo(name = "lease_duration_ms")
    val leaseDurationMs: Long = 300000L // 5 minutes heartbeat lease
)

/**
 * 2. E2EE Chat Message Entity: Encrypted Chat Messages.
 * Uses AES-GCM (256-bit) encryption on the client device prior to dispatch.
 * Decryption can only be performed by holders of the corresponding private keys.
 */
@Entity(tableName = "encrypted_messages")
data class EncryptedChatMessage(
    @PrimaryKey
    val messageId: String,
    
    @ColumnInfo(name = "channel_id")
    val channelId: String,
    
    @ColumnInfo(name = "sender_id")
    val senderId: String,
    
    @ColumnInfo(name = "sender_username")
    val senderUsername: String,
    
    // Base64 encoded AES-GCM-256 payload
    @ColumnInfo(name = "encrypted_payload")
    val encryptedPayload: String,
    
    // Base64 encoded 12-byte initialization vector (IV) for AES-GCM
    @ColumnInfo(name = "initialization_vector")
    val initializationVector: String,
    
    // Ephemeral ECDH Public Key used by the sender for the shared secret derivation
    @ColumnInfo(name = "sender_ephemeral_key")
    val senderEphemeralKey: String,
    
    @ColumnInfo(name = "timestamp")
    val timestamp: Long
)

/**
 * Premium Database DAOs
 */
@Dao
interface PremiumDatabaseDao {

    // --- Session Lock Operations ---
    @Query("SELECT * FROM user_sessions WHERE activationCode = :code LIMIT 1")
    suspend fun getSessionByCode(code: String): UserSession?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSession(session: UserSession)

    @Query("DELETE FROM user_sessions WHERE activationCode = :code")
    suspend fun clearSession(code: String)

    @Query("UPDATE user_sessions SET last_active_timestamp = :timestamp WHERE activationCode = :code")
    suspend fun updateHeartbeat(code: String, timestamp: Long)

    // --- E2EE Chat Operations ---
    @Query("SELECT * FROM encrypted_messages WHERE channel_id = :chanId ORDER BY timestamp ASC")
    fun getMessagesForChannel(chanId: String): Flow<List<EncryptedChatMessage>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessage(message: EncryptedChatMessage)

    @Query("DELETE FROM encrypted_messages WHERE channel_id = :chanId")
    suspend fun clearChannelHistory(chanId: String)
}

/**
 * Premium App Local Persistence Database
 */
@Database(
    entities = [UserSession::class, EncryptedChatMessage::class],
    version = 1,
    exportSchema = false
)
abstract class PremiumDatabase : RoomDatabase() {
    abstract val premiumDatabaseDao: PremiumDatabaseDao

    companion object {
        @Volatile
        private var INSTANCE: PremiumDatabase? = null

        fun getInstance(context: android.content.Context): PremiumDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    PremiumDatabase::class.java,
                    "premium_live_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }

        /**
         * Raw SQL DDL Schemas to easily reproduce the exact tables in native SQLite/MySQL
         */
        const val SQL_CREATE_USER_SESSIONS_TABLE = """
            CREATE TABLE IF NOT EXISTS `user_sessions` (
                `activationCode` TEXT NOT NULL, 
                `device_id` TEXT NOT NULL, 
                `last_active_timestamp` INTEGER NOT NULL, 
                `session_token` TEXT NOT NULL, 
                `is_locked` INTEGER NOT NULL, 
                `lease_duration_ms` INTEGER NOT NULL, 
                PRIMARY KEY(`activationCode`)
            );
        """

        const val SQL_CREATE_ENCRYPTED_MESSAGES_TABLE = """
            CREATE TABLE IF NOT EXISTS `encrypted_messages` (
                `messageId` TEXT NOT NULL, 
                `channel_id` TEXT NOT NULL, 
                `sender_id` TEXT NOT NULL, 
                `sender_username` TEXT NOT NULL, 
                `encrypted_payload` TEXT NOT NULL, 
                `initialization_vector` TEXT NOT NULL, 
                `sender_ephemeral_key` TEXT NOT NULL, 
                `timestamp` INTEGER NOT NULL, 
                PRIMARY KEY(`messageId`)
            );
        """
    }
}
