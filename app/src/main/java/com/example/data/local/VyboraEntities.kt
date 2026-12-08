package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_filters")
data class FavoriteFilterEntity(
    @PrimaryKey val filterId: String,
    val savedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "filter_pack_cache")
data class FilterPackCacheEntity(
    @PrimaryKey val packId: String,
    val cachedAtMillis: Long = System.currentTimeMillis(),
    val version: Int = 1,
)

@Entity(tableName = "rewarded_unlocks")
data class RewardedUnlockEntity(
    @PrimaryKey val unlockKey: String, // filterId or "pack:<packId>"
    val grantedAtMillis: Long,
    val expiresAtMillis: Long,
    val rewardTransactionId: String,
)

@Entity(tableName = "creation_records")
data class CreationRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uriString: String,
    val displayName: String,
    val type: String, // PHOTO, VIDEO, EDITED, AI
    val filterName: String? = null,
    val notes: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
)
