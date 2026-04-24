package com.example.cameraoverlay.fragments

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.common.util.concurrent.ListenableFuture
import com.example.cameraoverlay.R
import com.example.cameraoverlay.adapters.BackgroundImageAdapter
import com.example.cameraoverlay.data.ImageData
import com.example.cameraoverlay.databinding.FragmentCameraOverlayBinding
import com.example.cameraoverlay.dialogs.BackgroundSelectionDialog
import com.example.cameraoverlay.utils.CameraPermissionHelper
import com.example.cameraoverlay.utils.ImageUtils
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class CameraOverlayFragment : Fragment() {

    private var _binding: FragmentCameraOverlayBinding? = null
    private val binding get() = _binding!!

    private var imageCapture: ImageCapture? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private lateinit var cameraExecutor: ExecutorService

    private var capturedImageBitmap: Bitmap? = null
    private var currentOverlayBitmap: Bitmap? = null
    private var tempImagePath: String? = null
    private val capturedImages = mutableListOf<Bitmap>()
    private var isOverlayVisible = false
    private var selectedBackgroundUri: Uri? = null
    private var backgroundSelectionDialog: BackgroundSelectionDialog? = null
    private var selectedBackgroundImageName: String? = null
    private var selectedBackgroundImageDateTime: String? = null

    // Gallery picker launcher
    private val galleryPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                selectedBackgroundUri = uri
                loadSelectedBackgroundImage(uri)
            }
        }
    }

    companion object {
        private const val TAG = "CameraOverlay"
        private const val REQUEST_CODE_PERMISSIONS = 10
        private const val ALIGNMENT_THRESHOLD = 0.6f // 60% similarity for good alignment
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCameraOverlayBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupClickListeners()
        cameraExecutor = Executors.newSingleThreadExecutor()

        if (CameraPermissionHelper.hasAllPermissions(requireContext())) {
            startCamera()
        } else {
            CameraPermissionHelper.requestPermissions(this, REQUEST_CODE_PERMISSIONS)
        }

        loadSavedImages()
        updateOverlay()
    }

    private fun setupClickListeners() {
        binding.captureButton.setOnClickListener { takePhoto() }
        binding.acceptButton.setOnClickListener { acceptPhoto() }
        binding.rejectButton.setOnClickListener { rejectPhoto() }
        binding.openGalleryButton.setOnClickListener { openPhotoGallery() }
        binding.toggleOverlaySwitch.setOnCheckedChangeListener { _, isChecked ->
            toggleOverlay(isChecked)
        }
        binding.selectBackgroundButton.setOnClickListener { selectBackgroundImage() }

        binding.transparencySeekBar.setOnSeekBarChangeListener(object :
            SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                binding.overlayImageView.alpha = progress / 100f
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    private fun startCamera() {
        val cameraProviderFuture: ListenableFuture<ProcessCameraProvider> =
            ProcessCameraProvider.getInstance(requireContext())

        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()

                val preview = Preview.Builder()
                    .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                    .build()
                    .also {
                        it.setSurfaceProvider(binding.viewFinder.surfaceProvider)
                    }

                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                    .build()

                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                cameraProvider?.unbindAll()
                cameraProvider?.bindToLifecycle(
                    this, cameraSelector, preview, imageCapture
                )

            } catch (exc: Exception) {
                Log.e(TAG, "Use case binding failed", exc)
                showError("Failed to start camera: ${exc.message}")
            }

        }, ContextCompat.getMainExecutor(requireContext()))
    }

    private fun takePhoto() {
        val imageCapture = imageCapture ?: return

        showLoading(true)

        val outputFileOptions =
            ImageCapture.OutputFileOptions.Builder(createTempImageFile()).build()

        imageCapture.takePicture(
            outputFileOptions,
            ContextCompat.getMainExecutor(requireContext()),
            object : ImageCapture.OnImageSavedCallback {
                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Photo capture failed: ${exception.message}", exception)
                    showLoading(false)
                    showError("Failed to capture photo")
                }

                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    tempImagePath = output.savedUri?.path
                    loadCapturedImage()
                    showConfirmationButtons()
                    showLoading(false)
                }
            }
        )
    }

    private fun loadCapturedImage() {
        tempImagePath?.let { path ->
            try {
                val bitmap = ImageUtils.correctImageOrientation(path)
                capturedImageBitmap = bitmap?.let { ImageUtils.compressBitmap(it) }

                // Display the captured image
                capturedImageBitmap?.let { capturedBitmap ->
                    binding.capturedImageView.setImageBitmap(capturedBitmap)
                    binding.capturedImageView.visibility = View.VISIBLE
                }

                checkAlignmentAndUpdateUI()

            } catch (e: Exception) {
                Log.e(TAG, "Error loading captured image", e)
                showError("Error processing captured image")
            }
        }
    }

    private fun checkAlignmentAndUpdateUI() {
        currentOverlayBitmap?.let { overlay ->
            capturedImageBitmap?.let { captured ->
                val similarity = ImageUtils.calculateImageSimilarity(overlay, captured)
                updateCaptureButtonForAlignment(similarity)

                val alignmentText = when {
                    similarity >= ALIGNMENT_THRESHOLD -> "✓ Good alignment!"
                    similarity >= 0.4f -> "~ Fair alignment"
                    else -> "✗ Poor alignment"
                }

                Toast.makeText(requireContext(), alignmentText, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateCaptureButtonForAlignment(similarity: Float) {
        if (similarity >= ALIGNMENT_THRESHOLD) {
            binding.captureButton.setColorFilter(
                ContextCompat.getColor(requireContext(), R.color.green_500)
            )
            binding.acceptButton.setColorFilter(
                ContextCompat.getColor(requireContext(), R.color.green_500)
            )
        } else {
            binding.captureButton.clearColorFilter()
            binding.acceptButton.clearColorFilter()
        }
    }

    private fun showConfirmationButtons() {
        binding.controlsLayout.visibility = View.GONE
        binding.confirmLayout.visibility = View.VISIBLE

        // Reset button states
        binding.acceptButton.clearColorFilter()
        binding.rejectButton.clearColorFilter()
    }

    private fun hideConfirmationButtons() {
        binding.controlsLayout.visibility = View.VISIBLE
        binding.confirmLayout.visibility = View.GONE
        binding.capturedImageView.visibility = View.GONE
        binding.captureButton.clearColorFilter()
        binding.acceptButton.clearColorFilter()
    }

    private fun acceptPhoto() {
        capturedImageBitmap?.let { bitmap ->
            // Add compressed bitmap to captured images list
            val compressedBitmap = ImageUtils.compressBitmap(bitmap)
            capturedImages.add(compressedBitmap)

            // Get current GPS location
            val (latitude, longitude) = ImageUtils.getCurrentLocation(requireContext())

            val fileName = ImageUtils.saveBitmapToInternalStorage(
                requireContext(),
                compressedBitmap,
                null,
                latitude,
                longitude
            )
            if (fileName != null) {
                // Only store background reference data if background image is selected AND toggle is ON
                val backgroundImageName = if (isOverlayVisible && currentOverlayBitmap != null) {
                    selectedBackgroundImageName
                } else {
                    null
                }
                val backgroundImageDateTime = if (isOverlayVisible && currentOverlayBitmap != null) {
                    selectedBackgroundImageDateTime
                } else {
                    null
                }

                // Create ImageData and save metadata
                val imageData = ImageData(
                    filename = fileName,
                    imageData = ImageUtils.bitmapToBase64(compressedBitmap),
                    imageName = fileName.removeSuffix(".jpg"),
                    farmerName = "Farmer",
                    dateTime = ImageUtils.extractImageMetadata(requireContext(), fileName).dateTime,
                    latitude = latitude,
                    longitude = longitude,
                    backgroundImageName = backgroundImageName,
                    backgroundImageDateTime = backgroundImageDateTime
                )
                ImageUtils.saveImageMetadata(requireContext(), imageData)

                updateOverlay()
                // Reset toggle to OFF after capture to require manual selection for next photo
                resetToggleAfterCapture()
                showSuccess("Photo saved successfully!")
                updateGalleryButtonBadge()
            } else {
                showError("Failed to save photo")
            }
        }

        cleanupTempImage()
        hideConfirmationButtons()
        capturedImageBitmap = null
    }

    private fun rejectPhoto() {
        cleanupTempImage()
        hideConfirmationButtons()
        capturedImageBitmap = null
    }

    private fun updateOverlay() {
        // First, sync the captured images list with storage
        loadSavedImages()

        // Get the most recent image from storage - only use images that have valid metadata
        val imageDataList = ImageUtils.getAllImageData(requireContext())

        android.util.Log.d(TAG, "updateOverlay: Found ${imageDataList.size} captured images with metadata")

        // Show/hide toggle and select background buttons based on gallery content
        if (imageDataList.isNotEmpty()) {
            binding.toggleLayout.visibility = View.VISIBLE
            binding.selectBackgroundButton.visibility = View.VISIBLE
        } else {
            binding.toggleLayout.visibility = View.GONE
            binding.selectBackgroundButton.visibility = View.GONE
        }

        // Only show overlay if user has manually selected a background image
        // Don't automatically load the most recent image as overlay
        if (currentOverlayBitmap != null) {
            binding.overlayImageView.setImageBitmap(currentOverlayBitmap)
            binding.overlayImageView.visibility = if (isOverlayVisible) View.VISIBLE else View.GONE
            binding.transparencySeekBar.visibility = View.VISIBLE
            binding.transparencyLabel.visibility = View.VISIBLE
            binding.transparencySeekBar.progress = 50
            binding.overlayImageView.alpha = 0.5f
        } else {
            binding.overlayImageView.visibility = View.GONE
            binding.transparencySeekBar.visibility = View.GONE
            binding.transparencyLabel.visibility = View.GONE
            // Only reset toggle if no background is selected
            binding.toggleOverlaySwitch.isChecked = false
            isOverlayVisible = false
        }
    }

    private fun loadSavedImages() {
        // Sync captured images list with storage - only use images with valid metadata
        capturedImages.clear()
        val imageDataList = ImageUtils.getAllImageData(requireContext())
        imageDataList.forEach { imageData ->
            // Convert Base64 image data back to Bitmap
            val bitmap = ImageUtils.base64ToBitmap(imageData.imageData)
            if (bitmap != null) {
                capturedImages.add(bitmap)
            }
        }
        android.util.Log.d(TAG, "loadSavedImages: Loaded ${capturedImages.size} captured images from storage")
        updateGalleryButtonBadge()
    }

    private fun updateGalleryButtonBadge() {
        val imageCount = ImageUtils.getAllImageData(requireContext()).size
        binding.openGalleryButton.contentDescription = "Open Gallery ($imageCount photos)"
    }

    private fun createTempImageFile(): File {
        return File(requireContext().cacheDir, "temp_capture_${System.currentTimeMillis()}.jpg")
    }

    private fun cleanupTempImage() {
        tempImagePath?.let { path ->
            try {
                File(path).delete()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to delete temp image: $path", e)
            }
        }
        tempImagePath = null
    }

    private fun openPhotoGallery() {
        try {
            findNavController().navigate(R.id.action_cameraOverlay_to_photoGallery)
        } catch (e: Exception) {
            Log.e(TAG, "Navigation failed", e)
            showError("Failed to open gallery")
        }
    }

    private fun toggleOverlay(isVisible: Boolean) {
        isOverlayVisible = isVisible
        if (isOverlayVisible) {
            binding.overlayImageView.visibility = View.VISIBLE
            binding.transparencySeekBar.visibility = View.VISIBLE
            binding.transparencyLabel.visibility = View.VISIBLE
        } else {
            binding.overlayImageView.visibility = View.GONE
            binding.transparencySeekBar.visibility = View.GONE
            binding.transparencyLabel.visibility = View.GONE
        }
    }

    private fun selectBackgroundImage() {
        // Check if fragment is still attached
        if (!isAdded || isDetached) return

        // Dismiss any existing dialog first
        backgroundSelectionDialog?.dismiss()

        backgroundSelectionDialog = BackgroundSelectionDialog.newInstance { bitmap, imageName, dateTime ->
            if (isAdded && !isDetached) {
                currentOverlayBitmap = bitmap
                binding.overlayImageView.setImageBitmap(bitmap)
                // Automatically turn toggle ON when background is selected
                isOverlayVisible = true
                binding.toggleOverlaySwitch.isChecked = true
                binding.overlayImageView.visibility = View.VISIBLE
                binding.transparencySeekBar.visibility = View.VISIBLE
                binding.transparencyLabel.visibility = View.VISIBLE
                binding.transparencySeekBar.progress = 50
                binding.overlayImageView.alpha = 0.5f

                // Store background image reference info from selected image
                selectedBackgroundImageName = imageName ?: "Selected Background"
                selectedBackgroundImageDateTime = dateTime ?: java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", java.util.Locale.US).format(java.util.Date())

                showSuccess("Background image selected")
            }
        }
        backgroundSelectionDialog?.show(parentFragmentManager, "background_selection")
    }

    private fun loadSelectedBackgroundImage(uri: Uri) {
        try {
            val inputStream = requireContext().contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (bitmap != null) {
                currentOverlayBitmap = bitmap
                binding.overlayImageView.setImageBitmap(bitmap)
                // Automatically turn toggle ON when background is selected
                isOverlayVisible = true
                binding.toggleOverlaySwitch.isChecked = true
                binding.overlayImageView.visibility = View.VISIBLE
                binding.transparencySeekBar.visibility = View.VISIBLE
                binding.transparencyLabel.visibility = View.VISIBLE
                binding.transparencySeekBar.progress = 50
                binding.overlayImageView.alpha = 0.5f

                // Store background image reference info
                selectedBackgroundImageName = "Selected Background"
                selectedBackgroundImageDateTime = java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", java.util.Locale.US).format(java.util.Date())

                showSuccess("Background image selected")
            } else {
                showError("Failed to load selected image")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading selected background image", e)
            showError("Error loading selected image")
        }
    }

    private fun showLoading(show: Boolean) {
        binding.loadingIndicator.visibility = if (show) View.VISIBLE else View.GONE
        binding.captureButton.isEnabled = !show
    }

    private fun showError(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    private fun showSuccess(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    private fun resetToggleAfterCapture() {
        // Reset toggle to OFF and clear current overlay after each capture
        isOverlayVisible = false
        binding.toggleOverlaySwitch.isChecked = false
        currentOverlayBitmap = null
        selectedBackgroundImageName = null
        selectedBackgroundImageDateTime = null
        binding.overlayImageView.visibility = View.GONE
        binding.transparencySeekBar.visibility = View.GONE
        binding.transparencyLabel.visibility = View.GONE
    }

    fun refreshAllDialogs() {
        // Refresh background selection dialog if it's showing and fragment is attached
        if (isAdded && !isDetached) {
            backgroundSelectionDialog?.refreshImages()
        }

        // Also refresh the overlay to show updated data
        updateOverlay()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_PERMISSIONS) {
            if (CameraPermissionHelper.hasAllPermissions(requireContext())) {
                startCamera()
            } else {
                showError("Camera permissions are required for this feature")
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Sync captured images list with storage and update overlay
        loadSavedImages()
        updateOverlay()
        refreshAllDialogs()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Clean up dialogs to prevent crashes
        backgroundSelectionDialog?.dismiss()
        backgroundSelectionDialog = null
        _binding = null
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanupTempImage()
        cameraExecutor.shutdown()
    }
}
