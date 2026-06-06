package com.example.duriascan

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [RecommendationEntity::class], version = 1, exportSchema = false)
abstract class RecommendationDatabase : RoomDatabase() {
    abstract fun recommendationDao(): RecommendationDao

    companion object {
        @Volatile
        private var INSTANCE: RecommendationDatabase? = null

        fun getDatabase(context: Context): RecommendationDatabase {
            return INSTANCE ?: synchronized(this) {
                val inst = Room.databaseBuilder(
                    context.applicationContext,
                    RecommendationDatabase::class.java,
                    "recommendation_db"
                ).fallbackToDestructiveMigration() // change if you want migrations
                    .build()
                INSTANCE = inst
                inst
            }
        }
    }
}