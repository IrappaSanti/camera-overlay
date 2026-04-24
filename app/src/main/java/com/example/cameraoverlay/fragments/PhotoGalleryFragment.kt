package com.example.cameraoverlay.fragments

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import com.example.cameraoverlay.R
import com.example.cameraoverlay.adapters.PhotoAdapter
import com.example.cameraoverlay.data.ImageData
import com.example.cameraoverlay.databinding.FragmentPhotoGalleryBinding
import com.example.cameraoverlay.dialogs.PhotoDetailDialog
import com.example.cameraoverlay.dialogs.UploadImageMetadataDialog
import com.example.cameraoverlay.utils.ImageUtils

class PhotoGalleryFragment : Fragment() {

    private var _binding: FragmentPhotoGalleryBinding? = null
    private val binding get() = _binding!!

    private lateinit var photoAdapter: PhotoAdapter
    private val photos = mutableListOf<ImageData>()

    // Gallery picker launcher
    private val galleryPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                loadSelectedImageFromGallery(uri)
            }
        }
    }

    companion object {
        private const val TAG = "PhotoGallery"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPhotoGalleryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initViews()
        setupToolbar()
        setupRecyclerView()
        loadPhotos()
    }

    private fun initViews() {
        // Since we're using ViewBinding, views are directly accessible from binding
        binding.overlayButton.setOnClickListener {
            openOverlayComparison()
        }
        
        binding.uploadPhotoButton.setOnClickListener {
            openGalleryPicker()
        }
    }

    private fun setupToolbar() {
        binding.toolbar.title = "Captured Photos"
        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        binding.toolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }

        binding.toolbar.inflateMenu(R.menu.gallery_menu)
        binding.toolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_delete_all -> {
                    showDeleteAllDialog()
                    true
                }
                else -> false
            }
        }
    }

    private fun setupRecyclerView() {
        photoAdapter = PhotoAdapter(
            onItemClick = { position ->
                showPhotoDetails(position)
            },
            onTagsEdit = { position, imageName, farmerName ->
                // Update the image data in the photos list
                if (position < photos.size) {
                    val imageData = photos[position]
                    val updatedImageData = imageData.copy(
                        imageName = imageName,
                        farmerName = farmerName
                    )
                    photos[position] = updatedImageData
                    
                    // Update the adapter's internal data and notify UI
                    photoAdapter.updatePhotoAt(position, updatedImageData)
                    
                    // Update the metadata using the new method
                    ImageUtils.updateImageMetadata(requireContext(), imageData.filename, imageName, farmerName)
                    
                    // Notify other components that data has changed
                    notifyDataChanged()
                }
            },
            fragmentManager = parentFragmentManager
        )

        binding.photosRecyclerView.apply {
            layoutManager = GridLayoutManager(requireContext(), 2).apply {
                spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int): Int = 1
                }
            }
            adapter = photoAdapter
            setHasFixedSize(true)
        }
    }

    private fun loadPhotos() {
        try {
            photos.clear()
            val imageDataList = ImageUtils.getAllImageData(requireContext())
            Log.d(TAG, "Loaded ${imageDataList.size} images from storage")
            photos.addAll(imageDataList)
            updateUI()
        } catch (e: Exception) {
            Log.e(TAG, "Error loading photos", e)
            showError("Error loading photos")
        }
    }

    private fun updateUI() {
        Log.d(TAG, "updateUI: photos.size = ${photos.size}")
        
        if (photos.isEmpty()) {
            binding.photosRecyclerView.visibility = View.GONE
            binding.emptyTextView.visibility = View.VISIBLE
            Log.d(TAG, "Showing empty state")
        } else {
            binding.photosRecyclerView.visibility = View.VISIBLE
            binding.emptyTextView.visibility = View.GONE
            photoAdapter.updatePhotos(photos)
            Log.d(TAG, "Updated adapter with ${photos.size} photos")
        }

        binding.toolbar.title = "Captured Photos (${photos.size})"
    }

    private fun showPhotoDetails(position: Int) {
        if (position < photos.size) {
            val imageData = photos[position]
            // Convert Base64 image data back to Bitmap for display
            val bitmap = ImageUtils.base64ToBitmap(imageData.imageData)
            val dialog = bitmap?.let {
                PhotoDetailDialog.newInstance(
                    it,
                    imageData.filename,
                    onDelete = { filename ->
                        deletePhoto(filename)
                    },
                    onDataChanged = {
                        // Refresh the data when metadata is updated
                        notifyDataChanged()
                    }
                )
            }
            if (dialog != null) {
                dialog.show(parentFragmentManager, "photo_detail")
            }
        }
    }

    private fun deletePhoto(filename: String) {
        try {
            if (ImageUtils.deleteBitmapFromInternalStorage(requireContext(), filename)) {
                loadPhotos()
                showSuccess("Photo deleted")
            } else {
                showError("Failed to delete photo")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting photo: $filename", e)
            showError("Error deleting photo")
        }
    }

    private fun showDeleteAllDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete All Photos")
            .setMessage("Are you sure you want to delete all captured photos? This action cannot be undone.")
            .setPositiveButton("Delete All") { _, _ ->
                deleteAllPhotos()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteAllPhotos() {
        try {
            var deletedCount = 0
            photos.forEach { (filename, _) ->
                if (ImageUtils.deleteBitmapFromInternalStorage(requireContext(), filename)) {
                    deletedCount++
                }
            }

            if (deletedCount > 0) {
                loadPhotos()
                showSuccess("Deleted $deletedCount photos")
            } else {
                showError("Failed to delete photos")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting all photos", e)
            showError("Error deleting photos")
        }
    }

    private fun showError(message: String) {
        android.widget.Toast.makeText(requireContext(), message, android.widget.Toast.LENGTH_LONG).show()
    }

    private fun showSuccess(message: String) {
        android.widget.Toast.makeText(requireContext(), message, android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun notifyDataChanged() {
        // Refresh the current screen data
        loadPhotos()
        
        // Notify parent fragment (CameraOverlayFragment) that data has changed
        parentFragment?.let { parent ->
            if (parent is CameraOverlayFragment) {
                parent.refreshAllDialogs()
            }
        }
        
        Log.d(TAG, "Data changed - tags updated and screens refreshed")
    }

    private fun openOverlayComparison() {
        try {
            val imagesWithTimestamps = ImageUtils.getAllSavedImagesWithTimestamps(requireContext())
            if (imagesWithTimestamps.isEmpty()) {
                showError("No photos available for overlay comparison")
                return
            }
            findNavController().navigate(R.id.action_photoGallery_to_overlayComparison)
        } catch (e: Exception) {
            Log.e(TAG, "Navigation to overlay comparison failed", e)
            showError("Failed to open overlay comparison")
        }
    }

    private fun openGalleryPicker() {
        try {
            val intent = Intent(Intent.ACTION_PICK).apply {
                type = "image/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, false) // Only allow single selection
            }
            galleryPickerLauncher.launch(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open gallery picker", e)
            showError("Failed to open gallery")
        }
    }

    private fun loadSelectedImageFromGallery(uri: Uri) {
        try {
            val inputStream = requireContext().contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (bitmap != null) {
                // Show metadata editing dialog for the uploaded image
                showUploadImageMetadataDialog(bitmap)
            } else {
                showError("Failed to load selected image")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading selected image from gallery", e)
            showError("Error loading selected image")
        }
    }

    private fun showUploadImageMetadataDialog(bitmap: Bitmap) {
        val dialog = UploadImageMetadataDialog.newInstance(bitmap) { imageName, farmerName ->
            // Save the uploaded image with metadata
            saveUploadedImage(bitmap, imageName, farmerName)
        }
        dialog.show(parentFragmentManager, "upload_metadata")
    }

    private fun saveUploadedImage(bitmap: Bitmap, imageName: String, farmerName: String) {
        try {
            // Compress the bitmap
            val compressedBitmap = ImageUtils.compressBitmap(bitmap)
            
            // Get current GPS location
            val (latitude, longitude) = ImageUtils.getCurrentLocation(requireContext())
            
            // Save the bitmap to internal storage
            val fileName = ImageUtils.saveBitmapToInternalStorage(
                requireContext(),
                compressedBitmap,
                null,
                latitude,
                longitude
            )
            
            if (fileName != null) {
                // Create ImageData and save metadata
                val imageData = ImageData(
                    filename = fileName,
                    imageData = ImageUtils.bitmapToBase64(compressedBitmap),
                    imageName = imageName,
                    farmerName = farmerName,
                    dateTime = ImageUtils.extractImageMetadata(requireContext(), fileName).dateTime,
                    latitude = latitude,
                    longitude = longitude,
                    backgroundImageName = null, // No background reference for uploaded images
                    backgroundImageDateTime = null
                )
                ImageUtils.saveImageMetadata(requireContext(), imageData)
                
                // Refresh the gallery
                loadPhotos()
                showSuccess("Image uploaded successfully!")
                
                // Notify parent fragment about data changes
                notifyDataChanged()
            } else {
                showError("Failed to save uploaded image")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error saving uploaded image", e)
            showError("Error saving uploaded image")
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh data when fragment resumes to show any changes from other screens
        loadPhotos()
    }

    override fun onStart() {
        super.onStart()
        loadPhotos()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
