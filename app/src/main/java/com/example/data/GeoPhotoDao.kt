package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GeoPhotoDao {
    @Query("SELECT * FROM geo_photos ORDER BY timestamp DESC")
    fun getAllPhotos(): Flow<List<GeoPhotoEntity>>

    @Query("SELECT * FROM geo_photos WHERE id = :id LIMIT 1")
    fun getPhotoById(id: Long): Flow<GeoPhotoEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: GeoPhotoEntity): Long

    @Update
    suspend fun updatePhoto(photo: GeoPhotoEntity)

    @Delete
    suspend fun deletePhoto(photo: GeoPhotoEntity)

    @Query("DELETE FROM geo_photos WHERE id = :id")
    suspend fun deletePhotoById(id: Long)
}
