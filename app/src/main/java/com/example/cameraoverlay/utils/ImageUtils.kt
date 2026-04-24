package com.example.cameraoverlay.utils

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.location.Location
import android.location.LocationManager
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.exifinterface.media.ExifInterface
import com.example.cameraoverlay.data.ImageData
import org.json.JSONObject
import java.io.*
import java.text.SimpleDateFormat
import java.util.*
import android.util.Base64

data class ImageMetadata(
    val dateTime: String?,
    val latitude: Double?,
    val longitude: Double?,
    val location: String?,
    val imageName: String?,
    val farmerName: String?
)

object ImageUtils {

    private const val COMPRESS_QUALITY = 85
    private const val MAX_IMAGE_SIZE = 1024

    /**
     * Converts a Bitmap to Base64 encoded UTF-8 string
     */
    fun bitmapToBase64(bitmap: Bitmap): String {
        return try {
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, COMPRESS_QUALITY, outputStream)
            val byteArray = outputStream.toByteArray()
            Base64.encodeToString(byteArray, Base64.DEFAULT)
        } catch (e: Exception) {
            Log.e("ImageUtils", "Error converting bitmap to Base64", e)
            ""
        }
    }

    /**
     * Converts a Base64 encoded UTF-8 string back to Bitmap
     */
    fun base64ToBitmap(base64String: String): Bitmap? {
        return try {
            val decodedBytes = Base64.decode(base64String, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
        } catch (e: Exception) {
            Log.e("ImageUtils", "Error converting Base64 to bitmap", e)
            null
        }
    }

    fun saveBitmapToInternalStorage(
        context: Context,
        bitmap: Bitmap,
        filename: String? = null,
        latitude: Double? = null,
        longitude: Double? = null
    ): String? {
        return try {
            val fileName = filename ?: generateFileName()
            val file = File(context.filesDir, fileName)

            val compressedBitmap = compressBitmap(bitmap)

            FileOutputStream(file).use { fos ->
                compressedBitmap.compress(Bitmap.CompressFormat.JPEG, COMPRESS_QUALITY, fos)
            }

            // Add GPS data to EXIF if coordinates are provided
            if (latitude != null && longitude != null) {
                addGpsToExif(file.absolutePath, latitude, longitude)
            }

            fileName
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun addGpsToExif(imagePath: String, latitude: Double, longitude: Double) {
        try {
            val exif = ExifInterface(imagePath)
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, convertToDMS(latitude))
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, if (latitude >= 0) "N" else "S")
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, convertToDMS(longitude))
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, if (longitude >= 0) "E" else "W")
            exif.saveAttributes()
        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error adding GPS to EXIF", e)
        }
    }

    private fun convertToDMS(coordinate: Double): String {
        val abs = kotlin.math.abs(coordinate)
        val degrees = abs.toInt()
        val minutes = ((abs - degrees) * 60).toInt()
        val seconds = ((abs - degrees) * 60 - minutes) * 60
        return "$degrees/1,$minutes/1,${(seconds * 1000).toInt()}/1000"
    }

    @RequiresPermission(allOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION])
    fun getCurrentLocation(context: Context): Pair<Double?, Double?> {
        return try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val location = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

            if (location != null) {
                Pair(location.latitude, location.longitude)
            } else {
                Pair(null, null)
            }
        } catch (e: Exception) {
            Log.e("ImageUtils", "Error getting location", e)
            Pair(null, null)
        }
    }

    fun saveImageMetadata(context: Context, imageData: ImageData) {
        try {
            val metadataFile = File(context.filesDir, "${imageData.filename}.json")
            val json = JSONObject().apply {
                put("filename", imageData.filename)
                put("imageData", imageData.imageData) // Base64 encoded image data
                put("imageName", imageData.imageName)
                put("farmerName", imageData.farmerName)
                put("dateTime", imageData.dateTime ?: "")
                put("latitude", imageData.latitude ?: 0.0)
                put("longitude", imageData.longitude ?: 0.0)
                put("backgroundImageName", imageData.backgroundImageName ?: "")
                put("backgroundImageDateTime", imageData.backgroundImageDateTime ?: "")
            }
            FileWriter(metadataFile).use { it.write(json.toString()) }
        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error saving metadata", e)
        }
    }

    fun updateImageMetadata(context: Context, filename: String, newImageName: String, newFarmerName: String) {
        try {
            val metadataFile = File(context.filesDir, "$filename.json")
            if (!metadataFile.exists()) {
                android.util.Log.w("ImageUtils", "Metadata file not found for: $filename")
                return
            }

            val jsonString = FileReader(metadataFile).use { it.readText() }
            val json = JSONObject(jsonString)

            // Update the metadata
            json.put("imageName", newImageName)
            json.put("farmerName", newFarmerName)

            // Save the updated metadata
            FileWriter(metadataFile).use { it.write(json.toString()) }

            android.util.Log.d("ImageUtils", "Updated metadata for: $filename")
        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error updating metadata for $filename", e)
        }
    }

    fun updateImageMetadataBackgroundReference(context: Context, oldName: String, updatedImageName: String) {
        try {
            // Get all metadata files (.json files)
            val metadataFiles = context.filesDir.listFiles { _, name ->
                name.endsWith(".json")
            }

            if (metadataFiles == null) {
                android.util.Log.w("ImageUtils", "No metadata files found in storage")
                return
            }

            var updatedCount = 0

            metadataFiles.forEach { file ->
                try {
                    val jsonString = FileReader(file).use { it.readText() }
                    val json = JSONObject(jsonString)

                    // Check if this metadata has backgroundImageName matching oldName
                    val backgroundImageName = json.optString("backgroundImageName", "")

                    if (backgroundImageName == oldName) {
                        // Update the backgroundImageName to the new name
                        json.put("backgroundImageName", updatedImageName)

                        // Save the updated metadata
                        FileWriter(file).use { it.write(json.toString()) }

                        updatedCount++
                        android.util.Log.d("ImageUtils", "Updated backgroundImageName in file: ${file.name} from '$oldName' to '$updatedImageName'")
                    }
                } catch (e: Exception) {
                    android.util.Log.e("ImageUtils", "Error processing metadata file: ${file.name}", e)
                }
            }

            android.util.Log.d("ImageUtils", "Updated backgroundImageName reference in $updatedCount metadata files")

        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error updating backgroundImageName references from '$oldName' to '$updatedImageName'", e)
        }
    }

    fun loadImageMetadata(context: Context, filename: String): ImageData? {
        return try {
            val metadataFile = File(context.filesDir, "$filename.json")
            if (!metadataFile.exists()) {
                android.util.Log.w("ImageUtils", "Metadata file not found for: $filename")
                return null
            }

            val jsonString = FileReader(metadataFile).use { it.readText() }
            val json = JSONObject(jsonString)

            // Load Base64 encoded image data
            val imageData = json.optString("imageData", "")
            if (imageData.isEmpty()) {
                android.util.Log.w("ImageUtils", "Image data not found for: $filename")
                return null
            }

            ImageData(
                filename = json.getString("filename"),
                imageData = imageData, // Base64 encoded image data
                imageName = json.getString("imageName"),
                farmerName = json.getString("farmerName"),
                dateTime = json.optString("dateTime").takeIf { it.isNotEmpty() },
                latitude = json.optDouble("latitude").takeIf { it != 0.0 },
                longitude = json.optDouble("longitude").takeIf { it != 0.0 },
                backgroundImageName = json.optString("backgroundImageName").takeIf { it.isNotEmpty() },
                backgroundImageDateTime = json.optString("backgroundImageDateTime").takeIf { it.isNotEmpty() }
            )
        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error loading metadata for $filename", e)
            null
        }
    }

    fun getAllImageData(context: Context): List<ImageData> {
        val imageDataList = mutableListOf<ImageData>()

        try {
            val files = context.filesDir.listFiles { _, name ->
                name.startsWith("overlay_") && name.endsWith(".jpg")
            }

            android.util.Log.d("ImageUtils", "Found ${files?.size ?: 0} image files in storage")

            files?.sortedByDescending { it.lastModified() }?.forEach { file ->
                val filename = file.name
                val imageData = loadImageMetadata(context, filename)
                if (imageData != null) {
                    imageDataList.add(imageData)
                    android.util.Log.d("ImageUtils", "Successfully loaded image data for: $filename")
                } else {
                    android.util.Log.w("ImageUtils", "No metadata found for image: $filename")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error loading image data", e)
        }

        android.util.Log.d("ImageUtils", "Returning ${imageDataList.size} images with valid metadata")
        return imageDataList
    }

    fun loadBitmapFromInternalStorage(context: Context, filename: String): Bitmap? {
        return try {
            val file = File(context.filesDir, filename)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)
            } else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun getAllSavedImages(context: Context): List<Pair<String, Bitmap>> {
        val images = mutableListOf<Pair<String, Bitmap>>()

        try {
            // Load all image data from metadata files
            val imageDataList = getAllImageData(context)
            android.util.Log.d("ImageUtils", "Found ${imageDataList.size} image data entries")

            imageDataList.forEach { imageData ->
                try {
                    // Convert Base64 image data back to Bitmap
                    val bitmap = base64ToBitmap(imageData.imageData)
                    if (bitmap != null) {
                        images.add(Pair(imageData.filename, bitmap))
                        android.util.Log.d("ImageUtils", "Successfully loaded image: ${imageData.filename}")
                    } else {
                        android.util.Log.w("ImageUtils", "Failed to convert Base64 to bitmap for: ${imageData.filename}")
                    }
                } catch (e: Exception) {
                    android.util.Log.e("ImageUtils", "Error loading image: ${imageData.filename}", e)
                    e.printStackTrace()
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error loading image data", e)
            e.printStackTrace()
        }

        android.util.Log.d("ImageUtils", "Returning ${images.size} images")
        return images
    }

    fun getAllSavedImagesWithTimestamps(context: Context): List<Pair<Bitmap, String>> {
        val images = mutableListOf<Pair<Bitmap, String>>()

        try {
            // Load all image data from metadata files
            val imageDataList = getAllImageData(context)
            android.util.Log.d("ImageUtils", "Found ${imageDataList.size} image data entries")

            imageDataList.forEach { imageData ->
                try {
                    // Convert Base64 image data back to Bitmap
                    val bitmap = base64ToBitmap(imageData.imageData)
                    if (bitmap != null) {
                        val timestamp = imageData.dateTime ?: "Unknown"
                        images.add(Pair(bitmap, timestamp))
                        android.util.Log.d("ImageUtils", "Successfully loaded image: ${imageData.filename} with timestamp: $timestamp")
                    } else {
                        android.util.Log.w("ImageUtils", "Failed to convert Base64 to bitmap for: ${imageData.filename}")
                    }
                } catch (e: Exception) {
                    android.util.Log.e("ImageUtils", "Error loading image: ${imageData.filename}", e)
                    e.printStackTrace()
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error loading image data", e)
            e.printStackTrace()
        }

        android.util.Log.d("ImageUtils", "Returning ${images.size} images with timestamps")
        return images
    }

    private fun extractTimestampFromFilename(filename: String): String {
        return try {
            // Extract timestamp from filename like "overlay_20231225_143000.jpg"
            val timestampPart = filename.removePrefix("overlay_").removeSuffix(".jpg")
            val inputFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
            val outputFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US)

            val date = inputFormat.parse(timestampPart)
            outputFormat.format(date ?: Date())
        } catch (e: Exception) {
            android.util.Log.w("ImageUtils", "Failed to parse timestamp from filename: $filename", e)
            "Unknown date"
        }
    }

    fun deleteBitmapFromInternalStorage(context: Context, filename: String): Boolean {
        return try {
            val file = File(context.filesDir, filename)
            file.delete()
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun compressBitmap(bitmap: Bitmap, maxSize: Int = MAX_IMAGE_SIZE): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        return if (width > maxSize || height > maxSize) {
            val ratio = if (width > height) {
                maxSize.toFloat() / width
            } else {
                maxSize.toFloat() / height
            }

            val newWidth = (width * ratio).toInt()
            val newHeight = (height * ratio).toInt()

            Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
        } else {
            bitmap
        }
    }

    fun rotateBitmap(bitmap: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun correctImageOrientation(imagePath: String): Bitmap? {
        return try {
            val bitmap = BitmapFactory.decodeFile(imagePath)
            val exif = ExifInterface(imagePath)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )

            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> rotateBitmap(bitmap, 90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> rotateBitmap(bitmap, 180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> rotateBitmap(bitmap, 270f)
                else -> bitmap
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun generateFileName(): String {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "overlay_${timeStamp}.jpg"
    }

    fun calculateImageSimilarity(bitmap1: Bitmap, bitmap2: Bitmap): Float {
        return try {
            val size = 50 // Reduce size for faster comparison
            val b1 = Bitmap.createScaledBitmap(bitmap1, size, size, false)
            val b2 = Bitmap.createScaledBitmap(bitmap2, size, size, false)

            var matchingPixels = 0
            val totalPixels = size * size
            val threshold = 50 // Color difference threshold

            for (x in 0 until size) {
                for (y in 0 until size) {
                    val pixel1 = b1.getPixel(x, y)
                    val pixel2 = b2.getPixel(x, y)

                    val r1 = (pixel1 shr 16) and 0xFF
                    val g1 = (pixel1 shr 8) and 0xFF
                    val bl1 = pixel1 and 0xFF

                    val r2 = (pixel2 shr 16) and 0xFF
                    val g2 = (pixel2 shr 8) and 0xFF
                    val bl2 = pixel2 and 0xFF

                    val diff = kotlin.math.abs(r1 - r2) + kotlin.math.abs(g1 - g2) + kotlin.math.abs(bl1 - bl2)

                    if (diff < threshold) {
                        matchingPixels++
                    }
                }
            }

            matchingPixels.toFloat() / totalPixels.toFloat()
        } catch (e: Exception) {
            e.printStackTrace()
            0f
        }
    }

    fun extractImageMetadata(context: Context, filename: String): ImageMetadata {
        return try {
            val file = File(context.filesDir, filename)
            if (!file.exists()) {
                return ImageMetadata(null, null, null, null, filename, null)
            }

            val exif = ExifInterface(file.absolutePath)

            // Extract date/time
            val dateTime = exif.getAttribute(ExifInterface.TAG_DATETIME)
            val formattedDateTime = if (dateTime != null) {
                try {
                    val inputFormat = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
                    val outputFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US)
                    val date = inputFormat.parse(dateTime)
                    outputFormat.format(date ?: Date())
                } catch (e: Exception) {
                    dateTime
                }
            } else {
                // Fallback to filename timestamp
                extractTimestampFromFilename(filename)
            }

            // Extract GPS coordinates
            val latLong = FloatArray(2)
            val hasLocation = exif.getLatLong(latLong)
            val latitude = if (hasLocation) latLong[0].toDouble() else null
            val longitude = if (hasLocation) latLong[1].toDouble() else null

            // Format location string
            val location = if (latitude != null && longitude != null) {
                String.format(Locale.US, "%.6f, %.6f", latitude, longitude)
            } else {
                null
            }

            // Extract image name and farmer name from filename or use defaults
            val imageName = filename.removeSuffix(".jpg")
            val farmerName = "Farmer" // Default value, can be customized later

            ImageMetadata(
                dateTime = formattedDateTime,
                latitude = latitude,
                longitude = longitude,
                location = location,
                imageName = imageName,
                farmerName = farmerName
            )
        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error extracting metadata for $filename", e)
            ImageMetadata(
                dateTime = extractTimestampFromFilename(filename),
                latitude = null,
                longitude = null,
                location = null,
                imageName = filename.removeSuffix(".jpg"),
                farmerName = "Farmer"
            )
        }
    }
}