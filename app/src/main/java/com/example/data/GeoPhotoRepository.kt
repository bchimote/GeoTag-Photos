package com.example.data

import kotlinx.coroutines.flow.Flow
import java.io.File

class GeoPhotoRepository(private val dao: GeoPhotoDao) {
    val allPhotos: Flow<List<GeoPhotoEntity>> = dao.getAllPhotos()

    fun getPhotoById(id: Long): Flow<GeoPhotoEntity?> = dao.getPhotoById(id)

    suspend fun insert(photo: GeoPhotoEntity): Long = dao.insertPhoto(photo)

    suspend fun update(photo: GeoPhotoEntity) = dao.updatePhoto(photo)

    suspend fun delete(photo: GeoPhotoEntity) {
        dao.deletePhoto(photo)
        try {
            val file = File(photo.filePath)
            if (file.exists()) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }

    suspend fun deleteById(id: Long, filePath: String?) {
        dao.deletePhotoById(id)
        if (filePath != null) {
            try {
                val file = File(filePath)
                if (file.exists()) {
                    file.delete()
                }
            } catch (_: Exception) {
            }
        }
    }
}
