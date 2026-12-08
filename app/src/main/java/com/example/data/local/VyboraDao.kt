package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteFilterDao {
    @Query("SELECT filterId FROM favorite_filters ORDER BY savedAtMillis DESC")
    fun observeFavoriteIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: FavoriteFilterEntity)

    @Query("DELETE FROM favorite_filters WHERE filterId = :filterId")
    suspend fun removeFavorite(filterId: String)
}

@Dao
interface FilterPackCacheDao {
    @Query("SELECT packId FROM filter_pack_cache")
    fun observeCachedPackIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markPackCached(entity: FilterPackCacheEntity)

    @Query("DELETE FROM filter_pack_cache")
    suspend fun clearAllCachedPacks()
}

@Dao
interface RewardedUnlockDao {
    @Query("SELECT * FROM rewarded_unlocks WHERE expiresAtMillis > :nowMillis")
    fun observeActiveUnlocks(nowMillis: Long): Flow<List<RewardedUnlockEntity>>

    @Query("SELECT COUNT(*) FROM rewarded_unlocks WHERE rewardTransactionId = :txId")
    suspend fun countByTransaction(txId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnlock(entity: RewardedUnlockEntity)

    @Query("DELETE FROM rewarded_unlocks WHERE expiresAtMillis <= :nowMillis")
    suspend fun pruneExpired(nowMillis: Long)
}

@Dao
interface CreationRecordDao {
    @Query("SELECT * FROM creation_records ORDER BY createdAtMillis DESC")
    fun observeAllCreations(): Flow<List<CreationRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCreation(entity: CreationRecordEntity): Long

    @Query("DELETE FROM creation_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM creation_records WHERE uriString = :uriString")
    suspend fun deleteByUri(uriString: String)
}
