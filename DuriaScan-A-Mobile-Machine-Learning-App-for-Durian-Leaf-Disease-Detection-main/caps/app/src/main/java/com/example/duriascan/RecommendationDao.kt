package com.example.duriascan

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface RecommendationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecommendation(rec: RecommendationEntity): Long

    @Query("SELECT * FROM recommendations WHERE disease_name = :diseaseName LIMIT 1")
    suspend fun getRecommendationByDisease(diseaseName: String): RecommendationEntity?

    @Query("SELECT * FROM recommendations ORDER BY disease_name")
    suspend fun getAllRecommendations(): List<RecommendationEntity>

    @Query("DELETE FROM recommendations WHERE id = :id")
    suspend fun deleteById(id: Long)

    // 🔹 Added for showing saved data in RecAndTipsScreen
    @Query("SELECT * FROM recommendations ORDER BY id DESC")
    suspend fun getAllStatic(): List<RecommendationEntity>

    // ✅ Add this to fix line 196 (update)
    @Update
    suspend fun updateRecommendation(rec: RecommendationEntity)

    // ✅ Add this to fix line 230 (delete)
    @Delete
    suspend fun deleteRecommendation(rec: RecommendationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(recs: List<RecommendationEntity>)

    @Query("DELETE FROM recommendations")
    suspend fun clearAll()

}
