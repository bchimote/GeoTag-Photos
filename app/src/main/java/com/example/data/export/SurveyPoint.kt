package com.example.data.export

data class SurveyPoint(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double? = null,
    val description: String = "",
    val category: String = "Waypoint"
)
