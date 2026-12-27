package com.novastream.iptv.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import android.content.Context
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY isActive DESC, createdAt DESC")
    fun observeAll(): Flow<List<XtreamAccountEntity>>

    @Query("SELECT * FROM accounts WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<XtreamAccountEntity?>

    @Query("SELECT * FROM accounts WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): XtreamAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: XtreamAccountEntity): Long

    @Update
    suspend fun update(account: XtreamAccountEntity)

    @Query("UPDATE accounts SET isActive = 0")
    suspend fun clearActiveFlags()

    @Query("UPDATE accounts SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: Long)

    @Transaction
    suspend fun setActiveAccount(id: Long) {
        clearActiveFlags()
        markActive(id)
    }

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites WHERE accountId = :accountId ORDER BY addedAt DESC")
    fun observeForAccount(accountId: Long): Flow<List<FavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE accountId = :accountId AND itemId = :itemId AND contentType = :contentType")
    suspend fun remove(accountId: Long, itemId: String, contentType: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE accountId = :accountId AND itemId = :itemId AND contentType = :contentType)")
    suspend fun isFavorite(accountId: Long, itemId: String, contentType: String): Boolean

    @Query("DELETE FROM favorites WHERE accountId = :accountId")
    suspend fun deleteForAccount(accountId: Long)
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history WHERE accountId = :accountId ORDER BY updatedAt DESC LIMIT 30")
    fun observeForAccount(accountId: Long): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE accountId = :accountId AND itemId = :itemId AND contentType = :contentType LIMIT 1")
    suspend fun findItem(accountId: Long, itemId: String, contentType: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE accountId = :accountId AND itemId = :itemId AND contentType = :contentType")
    suspend fun remove(accountId: Long, itemId: String, contentType: String)

    @Query("DELETE FROM watch_history WHERE accountId = :accountId")
    suspend fun deleteForAccount(accountId: Long)
}

@Database(
    entities = [
        XtreamAccountEntity::class,
        FavoriteEntity::class,
        WatchHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchHistoryDao(): WatchHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "novastream_iptv.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
