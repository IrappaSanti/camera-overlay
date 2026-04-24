package com.example.cameraoverlay.adapters

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.cameraoverlay.R
import com.example.cameraoverlay.data.ImageData
import com.example.cameraoverlay.utils.ImageUtils

class BackgroundImageAdapter(
    private val onImageClick: (Bitmap, String?, String?) -> Unit
) : RecyclerView.Adapter<BackgroundImageAdapter.BackgroundImageViewHolder>() {

    private var images = listOf<ImageData>()

    fun updateImages(newImages: List<ImageData>) {
        images = newImages
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BackgroundImageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_background_image, parent, false)
        return BackgroundImageViewHolder(view)
    }

    override fun onBindViewHolder(holder: BackgroundImageViewHolder, position: Int) {
        holder.bind(images[position], onImageClick)
    }

    override fun getItemCount(): Int = images.size

    class BackgroundImageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageView: ImageView = itemView.findViewById(R.id.imageView)
        private val imageNameTextView: TextView = itemView.findViewById(R.id.imageNameTextView)
        private val farmerNameTextView: TextView = itemView.findViewById(R.id.farmerNameTextView)
        private val timestampTextView: TextView = itemView.findViewById(R.id.timestampTextView)
        private val refImageName: TextView = itemView.findViewById(R.id.refImageNameTextView)

        fun bind(imageData: ImageData, onImageClick: (Bitmap, String?, String?) -> Unit) {
            // Convert Base64 image data back to Bitmap for display
            val bitmap = ImageUtils.base64ToBitmap(imageData.imageData)
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap)
            }
            imageNameTextView.text = imageData.imageName
            farmerNameTextView.text = imageData.farmerName
            timestampTextView.text = imageData.dateTime ?: "Unknown"
            if (imageData.backgroundImageName != null){
                refImageName.text = "Ref : ${imageData.backgroundImageName}"
            }
            else{
                refImageName.text = "Ref : No Reference"
            }
            
            itemView.setOnClickListener {
                bitmap?.let { 
                    onImageClick(it, imageData.imageName, imageData.dateTime)
                }
            }
        }
    }
}
