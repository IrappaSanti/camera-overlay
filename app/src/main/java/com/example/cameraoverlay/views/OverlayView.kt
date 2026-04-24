package com.example.cameraoverlay.views

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.example.cameraoverlay.utils.ImageProcessingUtils
import java.text.SimpleDateFormat
import java.util.*

class OverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val images = mutableListOf<OverlayImage>()
    private val alignedImages = mutableListOf<AlignedImage>()
    
    private val backgroundPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    data class OverlayImage(
        val bitmap: Bitmap,
        val timestamp: String,
        val height: Float = 0f,
        val growthRate: Float = 0f,
        val dayNumber: Int = 0
    )

    data class AlignedImage(
        val bitmap: Bitmap,
        val timestamp: String,
        val height: Float,
        val growthRate: Float,
        val dayNumber: Int,
        val alpha: Int = 128
    )

    fun updateImages(imagesWithTimestamps: List<Pair<Bitmap, String>>) {
        images.clear()
        alignedImages.clear()
        
        // Sort images by timestamp (oldest first for proper overlay order)
        val sortedImages = imagesWithTimestamps.sortedBy { (_, timestamp) ->
            try {
                val format = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US)
                format.parse(timestamp)?.time ?: 0L
            } catch (e: Exception) {
                0L
            }
        }

        sortedImages.forEachIndexed { index, (bitmap, timestamp) ->
            val height = ImageProcessingUtils.calculateCropHeight(bitmap)
            val growthRate = if (index > 0) {
                val prevHeight = images[index - 1].height
                if (prevHeight > 0) (height - prevHeight) else 0f
            } else 0f

            val overlayImage = OverlayImage(
                bitmap = bitmap,
                timestamp = timestamp,
                height = height,
                growthRate = growthRate,
                dayNumber = index + 1
            )
            
            images.add(overlayImage)
            
            // Create aligned image for overlay
            val alignedBitmap = alignImage(bitmap, index)
            val alpha = if (index == 0) 255 else (128 - (index * 20)).coerceAtLeast(50)
            
            alignedImages.add(
                AlignedImage(
                    bitmap = alignedBitmap,
                    timestamp = timestamp,
                    height = height,
                    growthRate = growthRate,
                    dayNumber = index + 1,
                    alpha = alpha
                )
            )
        }
        
        invalidate()
    }

    private fun alignImage(bitmap: Bitmap, index: Int): Bitmap {
        // Use custom image processing for alignment
        if (index == 0) {
            // First image is the reference, enhance it
            return ImageProcessingUtils.enhanceImageForComparison(bitmap)
        } else {
            // Align subsequent images to the first one
            val referenceBitmap = if (alignedImages.isNotEmpty()) {
                alignedImages[0].bitmap
            } else {
                bitmap
            }
            
            val alignedBitmap = ImageProcessingUtils.alignImages(referenceBitmap, bitmap)
            return alignedBitmap
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        if (alignedImages.isEmpty()) return

        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        
        // Draw white background
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, backgroundPaint)

        // Draw aligned images in overlay
        alignedImages.forEachIndexed { index, alignedImage ->
            drawAlignedImage(canvas, alignedImage, viewWidth, viewHeight)
        }
    }

    private fun drawAlignedImage(canvas: Canvas, alignedImage: AlignedImage, viewWidth: Float, viewHeight: Float) {
        val bitmap = alignedImage.bitmap
        val scale = minOf(viewWidth / bitmap.width, viewHeight / bitmap.height)
        val scaledWidth = bitmap.width * scale
        val scaledHeight = bitmap.height * scale
        
        val left = (viewWidth - scaledWidth) / 2
        val top = (viewHeight - scaledHeight) / 2
        val right = left + scaledWidth
        val bottom = top + scaledHeight

        val paint = Paint().apply {
            isAntiAlias = true
            alpha = alignedImage.alpha
        }

        // Draw the aligned image
        canvas.drawBitmap(bitmap, null, RectF(left, top, right, bottom), paint)
    }


    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredWidth = suggestedMinimumWidth + paddingLeft + paddingRight
        val desiredHeight = suggestedMinimumHeight + paddingTop + paddingBottom

        val width = resolveSize(desiredWidth, widthMeasureSpec)
        val height = resolveSize(desiredHeight, heightMeasureSpec)

        setMeasuredDimension(width, height)
    }
}
