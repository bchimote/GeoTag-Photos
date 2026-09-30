package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "geo_photos")
data class GeoPhotoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val filePath: String,
    val mediaStoreUri: String? = null,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double? = null,
    val accuracy: Float? = null,
    val heading: Float? = null,
    val cardinalDirection: String? = null,
    val address: String? = null,
    val locality: String? = null,
    val country: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val note: String = "",
    val stampStyle: String = "SURVEYOR",
    val stampPosition: String = "BOTTOM_LEFT"
)
