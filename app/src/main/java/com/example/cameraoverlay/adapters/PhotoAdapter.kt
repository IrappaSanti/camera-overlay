package com.example.cameraoverlay.adapters

import android.graphics.Bitmap
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.FragmentManager
import androidx.recyclerview.widget.RecyclerView
import com.example.cameraoverlay.R
import com.example.cameraoverlay.databinding.ItemPhotoBinding
import com.example.cameraoverlay.data.ImageData
import com.example.cameraoverlay.dialogs.EditImageTagsDialog
import com.example.cameraoverlay.utils.ImageUtils
import java.text.SimpleDateFormat
import java.util.*

class PhotoAdapter(
    private val onItemClick: (Int) -> Unit,
    private val onTagsEdit: (Int, String, String) -> Unit,
    private val fragmentManager: FragmentManager
) : RecyclerView.Adapter<PhotoAdapter.PhotoViewHolder>() {

    private val photos = mutableListOf<ImageData>()

    fun updatePhotos(newPhotos: List<ImageData>) {
        photos.clear()
        photos.addAll(newPhotos)
        notifyDataSetChanged()
    }

    fun updatePhotoAt(position: Int, imageData: ImageData) {
        if (position >= 0 && position < photos.size) {
            photos[position] = imageData
            notifyItemChanged(position)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PhotoViewHolder {
        val binding = ItemPhotoBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return PhotoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PhotoViewHolder, position: Int) {
        holder.bind(photos[position], position)
    }

    override fun getItemCount(): Int = photos.size

    inner class PhotoViewHolder(private val binding: ItemPhotoBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(imageData: ImageData, position: Int) {
            // Convert Base64 image data back to Bitmap for display
            val bitmap = ImageUtils.base64ToBitmap(imageData.imageData)
            if (bitmap != null) {
                Log.d("PhotoAdapter", "Binding bitmap at position $position, size: ${bitmap.width}x${bitmap.height}")
                binding.photoImageView.setImageBitmap(bitmap)
            } else {
                Log.e("PhotoAdapter", "Failed to convert Base64 to bitmap at position $position")
            }
            binding.timestampTextView.text = imageData.dateTime ?: "Unknown"
            binding.imageNameTextView.text = imageData.imageName
            binding.farmerNameTextView.text = imageData.farmerName
            if (imageData.backgroundImageName != null) {
                binding.refImageNameTextView.text = "Ref : ${imageData.backgroundImageName}"
            } else {
                binding.refImageNameTextView.text = "Ref : No Reference"
            }

            binding.root.setOnClickListener {
                onItemClick(position)
            }

            // Make the entire tags layout clickable
            val tagsLayout = binding.root.findViewById<LinearLayout>(R.id.tagsLayout)
            tagsLayout?.setOnClickListener {
                showEditTagsDialog(position, imageData.imageName, imageData.farmerName)
            }
        }

        private fun showEditTagsDialog(position: Int, currentImageName: String, currentFarmerName: String) {
            val dialog = EditImageTagsDialog.newInstance(
                currentImageName,
                currentFarmerName
            ) { imageName, farmerName ->
                onTagsEdit(position, imageName, farmerName)
            }
            dialog.show(fragmentManager, "edit_tags")
        }
    }
}
