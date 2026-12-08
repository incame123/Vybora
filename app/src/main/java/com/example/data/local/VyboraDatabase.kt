package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteFilterEntity::class,
        FilterPackCacheEntity::class,
        RewardedUnlockEntity::class,
        CreationRecordEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class VyboraDatabase : RoomDatabase() {
    abstract fun favoriteFilterDao(): FavoriteFilterDao
    abstract fun filterPackCacheDao(): FilterPackCacheDao
    abstract fun rewardedUnlockDao(): RewardedUnlockDao
    abstract fun creationRecordDao(): CreationRecordDao

    companion object {
        @Volatile
        private var INSTANCE: VyboraDatabase? = null

        fun getInstance(context: Context): VyboraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VyboraDatabase::class.java,
                    "vybora_studio.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
