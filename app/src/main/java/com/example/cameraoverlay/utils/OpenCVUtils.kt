package com.example.cameraoverlay.utils

import android.graphics.*
import android.util.Log
import kotlin.math.*

object ImageProcessingUtils {
    
    private const val TAG = "ImageProcessingUtils"

    fun alignImages(referenceBitmap: Bitmap, targetBitmap: Bitmap): Bitmap {
        try {
            // Simple alignment based on center positioning and scaling
            val refWidth = referenceBitmap.width
            val refHeight = referenceBitmap.height
            val targetWidth = targetBitmap.width
            val targetHeight = targetBitmap.height

            // Calculate scale to match reference size
            val scaleX = refWidth.toFloat() / targetWidth
            val scaleY = refHeight.toFloat() / targetHeight
            val scale = minOf(scaleX, scaleY)

            // Create scaled target bitmap
            val scaledWidth = (targetWidth * scale).toInt()
            val scaledHeight = (targetHeight * scale).toInt()
            
            val scaledTarget = Bitmap.createScaledBitmap(targetBitmap, scaledWidth, scaledHeight, true)

            // Create output bitmap with reference dimensions
            val alignedBitmap = Bitmap.createBitmap(refWidth, refHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(alignedBitmap)

            // Center the scaled target on the reference canvas
            val left = (refWidth - scaledWidth) / 2f
            val top = (refHeight - scaledHeight) / 2f

            canvas.drawBitmap(scaledTarget, left, top, null)

            return alignedBitmap

        } catch (e: Exception) {
            Log.e(TAG, "Error aligning images", e)
            return targetBitmap
        }
    }

    fun calculateCropHeight(bitmap: Bitmap): Float {
        try {
            // Enhanced height calculation using edge detection
            val width = bitmap.width
            val height = bitmap.height
            
            // Convert to grayscale for analysis
            val grayBitmap = convertToGrayscale(bitmap)
            
            // Find vertical edges (plant boundaries)
            val edges = detectVerticalEdges(grayBitmap)
            
            // Find the tallest vertical structure (plant)
            val plantHeight = findTallestStructure(edges, width, height)
            
            if (plantHeight > 0) {
                // Convert pixels to centimeters (assuming 1cm per 20 pixels as reference)
                val pixelToCmRatio = 0.05f
                val realHeight = plantHeight * pixelToCmRatio
                return realHeight.coerceIn(5f, 100f)
            }
            
            // Fallback to aspect ratio calculation
            return calculateBasicHeight(bitmap)

        } catch (e: Exception) {
            Log.e(TAG, "Error calculating crop height", e)
            return calculateBasicHeight(bitmap)
        }
    }

    private fun convertToGrayscale(bitmap: Bitmap): Bitmap {
        val grayBitmap = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(grayBitmap)
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply {
                setSaturation(0f) // Convert to grayscale
            })
        }
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return grayBitmap
    }

    private fun detectVerticalEdges(bitmap: Bitmap): Array<IntArray> {
        val width = bitmap.width
        val height = bitmap.height
        val edges = Array(height) { IntArray(width) }
        
        // Simple vertical edge detection using Sobel operator
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val gx = getPixelIntensity(pixels, x - 1, y - 1, width) * -1 +
                        getPixelIntensity(pixels, x - 1, y, width) * -2 +
                        getPixelIntensity(pixels, x - 1, y + 1, width) * -1 +
                        getPixelIntensity(pixels, x + 1, y - 1, width) * 1 +
                        getPixelIntensity(pixels, x + 1, y, width) * 2 +
                        getPixelIntensity(pixels, x + 1, y + 1, width) * 1
                
                edges[y][x] = abs(gx)
            }
        }
        
        return edges
    }

    private fun getPixelIntensity(pixels: IntArray, x: Int, y: Int, width: Int): Int {
        if (x < 0 || x >= width || y < 0 || y >= pixels.size / width) return 0
        val pixel = pixels[y * width + x]
        return Color.red(pixel) // Use red channel as intensity
    }

    private fun findTallestStructure(edges: Array<IntArray>, width: Int, height: Int): Int {
        var maxHeight = 0
        val threshold = 50 // Edge detection threshold
        
        for (x in 0 until width) {
            var currentHeight = 0
            var maxHeightAtX = 0
            
            for (y in 0 until height) {
                if (edges[y][x] > threshold) {
                    currentHeight++
                } else {
                    maxHeightAtX = maxOf(maxHeightAtX, currentHeight)
                    currentHeight = 0
                }
            }
            maxHeightAtX = maxOf(maxHeightAtX, currentHeight)
            maxHeight = maxOf(maxHeight, maxHeightAtX)
        }
        
        return maxHeight
    }

    private fun calculateBasicHeight(bitmap: Bitmap): Float {
        // Fallback calculation based on aspect ratio
        val aspectRatio = bitmap.height.toFloat() / bitmap.width.toFloat()
        val baseHeight = aspectRatio * 100f
        val variation = (bitmap.width % 10) * 0.5f
        return (baseHeight + variation).coerceIn(5f, 60f)
    }

    fun enhanceImageForComparison(bitmap: Bitmap): Bitmap {
        try {
            // Apply contrast and brightness enhancement
            val enhancedBitmap = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(enhancedBitmap)
            val paint = Paint().apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix().apply {
                    // Create a matrix that increases contrast and brightness
                    val matrix = floatArrayOf(
                        1.2f, 0f, 0f, 0f, 20f,  // Red: scale=1.2, offset=20
                        0f, 1.2f, 0f, 0f, 20f,  // Green: scale=1.2, offset=20
                        0f, 0f, 1.2f, 0f, 20f,  // Blue: scale=1.2, offset=20
                        0f, 0f, 0f, 1f, 0f      // Alpha: unchanged
                    )
                    set(matrix)
                })
            }
            canvas.drawBitmap(bitmap, 0f, 0f, paint)
            return enhancedBitmap

        } catch (e: Exception) {
            Log.e(TAG, "Error enhancing image", e)
            return bitmap
        }
    }
}
