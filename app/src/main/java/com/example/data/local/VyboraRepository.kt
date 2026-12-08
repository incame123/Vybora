package com.example.data.local

import android.content.Context
import android.net.Uri
import com.example.data.model.CreationItem
import com.example.data.model.CreationType
import com.example.media.MediaStoreHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class VyboraRepository(
    private val context: Context,
    private val database: VyboraDatabase,
) {
    private val favoriteDao = database.favoriteFilterDao()
    private val packCacheDao = database.filterPackCacheDao()
    private val unlockDao = database.rewardedUnlockDao()
    private val creationDao = database.creationRecordDao()

    val favoriteFilterIds: Flow<Set<String>> = favoriteDao.observeFavoriteIds().map { it.toSet() }

    val cachedPackIds: Flow<Set<String>> = packCacheDao.observeCachedPackIds().map {
        it.toSet() + setOf("pack_core_free")
    }

    fun observeActiveRewardedUnlocks(): Flow<Map<String, Long>> =
        unlockDao.observeActiveUnlocks(System.currentTimeMillis()).map { list ->
            list.associate { it.unlockKey to it.expiresAtMillis }
        }

    val creations: Flow<List<CreationItem>> = creationDao.observeAllCreations().map { entities ->
        entities.map { entity ->
            CreationItem(
                id = entity.id,
                uriString = entity.uriString,
                displayName = entity.displayName,
                type = runCatching { CreationType.valueOf(entity.type) }.getOrDefault(CreationType.PHOTO),
                filterName = entity.filterName,
                notes = entity.notes,
                createdAtMillis = entity.createdAtMillis,
            )
        }
    }

    suspend fun toggleFavorite(filterId: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            favoriteDao.removeFavorite(filterId)
        } else {
            favoriteDao.insertFavorite(FavoriteFilterEntity(filterId = filterId))
        }
    }

    suspend fun cacheFilterPack(packId: String) = withContext(Dispatchers.IO) {
        // Persist shader preset bundle metadata into app cache directory and Room
        val cacheDir = File(context.cacheDir, "filter_packs").apply { mkdirs() }
        val marker = File(cacheDir, "$packId.vpack")
        marker.writeText("vybora_pack=$packId;cached=${System.currentTimeMillis()}")
        packCacheDao.markPackCached(FilterPackCacheEntity(packId = packId))
    }

    suspend fun clearPackCache() = withContext(Dispatchers.IO) {
        File(context.cacheDir, "filter_packs").deleteRecursively()
        packCacheDao.clearAllCachedPacks()
    }

    /**
     * Grants a verified 24-hour temporary unlock for a filter or pack after Unity Ads
     * confirms COMPLETED callback. Prevents duplicate transaction grants.
     */
    suspend fun grantVerifiedRewardedUnlock(
        unlockKey: String,
        transactionId: String,
        durationMillis: Long = 24L * 60L * 60L * 1000L,
    ): Boolean {
        if (unlockDao.countByTransaction(transactionId) > 0) {
            return false
        }
        val now = System.currentTimeMillis()
        unlockDao.pruneExpired(now)
        unlockDao.upsertUnlock(
            RewardedUnlockEntity(
                unlockKey = unlockKey,
                grantedAtMillis = now,
                expiresAtMillis = now + durationMillis,
                rewardTransactionId = transactionId,
            ),
        )
        return true
    }

    suspend fun recordCreation(
        uri: Uri,
        displayName: String,
        type: CreationType,
        filterName: String? = null,
        notes: String? = null,
    ): Long {
        return creationDao.insertCreation(
            CreationRecordEntity(
                uriString = uri.toString(),
                displayName = displayName,
                type = type.name,
                filterName = filterName,
                notes = notes,
            ),
        )
    }

    suspend fun deleteCreation(item: CreationItem) {
        withContext(Dispatchers.IO) {
            runCatching { MediaStoreHelper.deleteMediaUri(context, Uri.parse(item.uriString)) }
            creationDao.deleteById(item.id)
        }
    }
}
