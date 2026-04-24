package com.example.cameraoverlay.dialogs

import android.app.Dialog
import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.fragment.app.DialogFragment
import com.example.cameraoverlay.databinding.DialogPhotoDetailBinding
import com.example.cameraoverlay.utils.ImageUtils
import com.example.cameraoverlay.utils.ImageMetadata

class PhotoDetailDialog : DialogFragment() {

    private var _binding: DialogPhotoDetailBinding? = null
    private val binding get() = _binding!!

    private var photoBitmap: Bitmap? = null
    private var filename: String? = null
    private var onDeleteCallback: ((String) -> Unit)? = null
    private var onDataChangedCallback: (() -> Unit)? = null

    companion object {
        fun newInstance(
            bitmap: Bitmap,
            filename: String,
            onDelete: (String) -> Unit,
            onDataChanged: (() -> Unit)? = null
        ): PhotoDetailDialog {
            val dialog = PhotoDetailDialog()
            dialog.photoBitmap = bitmap
            dialog.filename = filename
            dialog.onDeleteCallback = onDelete
            dialog.onDataChangedCallback = onDataChanged
            return dialog
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogPhotoDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        photoBitmap?.let { bitmap ->
            binding.fullSizeImageView.setImageBitmap(bitmap)
        }

        // Load and display metadata
        filename?.let { name ->
            val imageData = ImageUtils.loadImageMetadata(requireContext(), name)
            if (imageData != null) {
                displayImageData(imageData)
            } else {
                // Fallback to old metadata extraction if ImageData doesn't exist
                val metadata = ImageUtils.extractImageMetadata(requireContext(), name)
                displayMetadata(metadata)
            }
        }

        binding.closeButton.setOnClickListener {
            dismiss()
        }

        binding.editButton.setOnClickListener {
            showEditTagsDialog()
        }

        binding.deleteButton.setOnClickListener {
            showDeleteConfirmation()
        }

        // Allow dismissing by clicking on the image
        binding.fullSizeImageView.setOnClickListener {
            dismiss()
        }
    }

    private fun displayMetadata(metadata: ImageMetadata) {
        binding.dateTimeText.text = metadata.dateTime ?: "Unknown"
        binding.locationText.text = metadata.location ?: "Unknown"
        binding.imageNameText.text = metadata.imageName ?: "Unknown"
        binding.farmerNameText.text = metadata.farmerName ?: "Unknown"
        
        // Hide background reference section for old metadata format
        binding.backgroundReferenceSection.visibility = View.GONE
    }

    private fun displayImageData(imageData: com.example.cameraoverlay.data.ImageData) {
        binding.dateTimeText.text = imageData.dateTime ?: "Unknown"
        binding.locationText.text = if (imageData.latitude != null && imageData.longitude != null) {
            String.format("%.6f, %.6f", imageData.latitude, imageData.longitude)
        } else "Unknown"
        binding.imageNameText.text = imageData.imageName
        binding.farmerNameText.text = imageData.farmerName
        
        // Show background reference section if background info exists
        if (imageData.backgroundImageName != null && imageData.backgroundImageDateTime != null) {
            binding.backgroundReferenceSection.visibility = View.VISIBLE
            binding.backgroundImageNameText.text = imageData.backgroundImageName
            binding.backgroundImageDateTimeText.text = imageData.backgroundImageDateTime
        } else {
            binding.backgroundReferenceSection.visibility = View.GONE
        }
    }

    private fun showEditTagsDialog() {
        filename?.let { name ->
            val imageData = ImageUtils.loadImageMetadata(requireContext(), name)
            if (imageData != null) {
                val dialog = EditImageTagsDialog.newInstance(
                    imageData.imageName,
                    imageData.farmerName
                ) { imageName, farmerName ->
                    // Update the displayed metadata
                    binding.imageNameText.text = imageName
                    binding.farmerNameText.text = farmerName
                    
                    // Update the metadata using the new method
                    ImageUtils.updateImageMetadata(requireContext(), imageData.filename, imageName, farmerName)
                    
                    // Notify that data has changed
                    onDataChangedCallback?.invoke()
                }
                dialog.show(parentFragmentManager, "edit_tags")
            }
        }
    }

    private fun showDeleteConfirmation() {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Delete Photo")
            .setMessage("Are you sure you want to delete this photo?")
            .setPositiveButton("Delete") { _, _ ->
                filename?.let { name ->
                    onDeleteCallback?.invoke(name)
                    dismiss()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
