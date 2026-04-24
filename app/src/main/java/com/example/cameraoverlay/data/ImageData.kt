package com.example.cameraoverlay.data

data class ImageData(
    val filename: String,
    val imageData: String, // Base64 encoded image data as UTF-8 string
    val imageName: String,
    val farmerName: String,
    val dateTime: String?,
    val latitude: Double?,
    val longitude: Double?,
    val backgroundImageName: String? = null,
    val backgroundImageDateTime: String? = null
)
