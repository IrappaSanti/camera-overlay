package com.example.cameraoverlay.fragments

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.cameraoverlay.R
import com.example.cameraoverlay.databinding.FragmentOverlayComparisonBinding
import com.example.cameraoverlay.utils.ImageUtils

class OverlayComparisonFragment : Fragment() {

    private var _binding: FragmentOverlayComparisonBinding? = null
    private val binding get() = _binding!!

    companion object {
        private const val TAG = "OverlayComparison"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOverlayComparisonBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initViews()
        loadImages()
    }

    private fun initViews() {
        binding.captureNewPhotoButton.setOnClickListener {
            navigateToCamera()
        }
        
        binding.backButton.setOnClickListener {
            findNavController().navigateUp()
        }
    }

    private fun loadImages() {
        try {
            showLoading(true)
            
            val imagesWithTimestamps = ImageUtils.getAllSavedImagesWithTimestamps(requireContext())
            Log.d(TAG, "Loaded ${imagesWithTimestamps.size} images for overlay comparison")
            
            if (imagesWithTimestamps.isEmpty()) {
                showEmptyState()
            } else {
                showOverlayView()
                binding.overlayView.updateImages(imagesWithTimestamps)
            }
            
            showLoading(false)
        } catch (e: Exception) {
            Log.e(TAG, "Error loading images for overlay comparison", e)
            showError("Error loading images for overlay comparison")
            showLoading(false)
        }
    }

    private fun showEmptyState() {
        binding.overlayView.visibility = View.GONE
        binding.emptyTextView.visibility = View.VISIBLE
    }

    private fun showOverlayView() {
        binding.overlayView.visibility = View.VISIBLE
        binding.emptyTextView.visibility = View.GONE
    }

    private fun navigateToCamera() {
        try {
            findNavController().navigate(R.id.action_overlayComparison_to_cameraOverlay)
        } catch (e: Exception) {
            Log.e(TAG, "Navigation to camera failed", e)
            showError("Failed to open camera")
        }
    }

    private fun showLoading(show: Boolean) {
        binding.loadingIndicator.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun showError(message: String) {
        android.widget.Toast.makeText(requireContext(), message, android.widget.Toast.LENGTH_LONG).show()
    }

    override fun onResume() {
        super.onResume()
        loadImages()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
