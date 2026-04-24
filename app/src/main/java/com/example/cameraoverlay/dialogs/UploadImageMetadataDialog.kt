package com.example.cameraoverlay.dialogs

import android.app.Dialog
import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.fragment.app.DialogFragment
import com.example.cameraoverlay.databinding.DialogUploadImageMetadataBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class UploadImageMetadataDialog : DialogFragment() {

    private var _binding: DialogUploadImageMetadataBinding? = null
    private val binding get() = _binding!!

    private var uploadedBitmap: Bitmap? = null
    private var onMetadataEnteredCallback: ((String, String) -> Unit)? = null

    companion object {
        fun newInstance(
            bitmap: Bitmap,
            onMetadataEntered: (String, String) -> Unit
        ): UploadImageMetadataDialog {
            val dialog = UploadImageMetadataDialog()
            dialog.uploadedBitmap = bitmap
            dialog.onMetadataEnteredCallback = onMetadataEntered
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
        _binding = DialogUploadImageMetadataBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupViews()
        setupClickListeners()
    }

    private fun setupViews() {
        // Display the uploaded image
        uploadedBitmap?.let { bitmap ->
            binding.uploadedImageView.setImageBitmap(bitmap)
        }

        // Set default values
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        binding.imageNameEditText.setText("uploaded_image_$timeStamp")
        binding.farmerNameEditText.setText("Farmer")
    }

    private fun setupClickListeners() {
        binding.saveButton.setOnClickListener {
            saveMetadata()
        }

        binding.cancelButton.setOnClickListener {
            dismiss()
        }
    }

    private fun saveMetadata() {
        val imageName = binding.imageNameEditText.text.toString().trim()
        val farmerName = binding.farmerNameEditText.text.toString().trim()

        if (imageName.isEmpty()) {
            binding.imageNameEditText.error = "Image name is required"
            return
        }

        if (farmerName.isEmpty()) {
            binding.farmerNameEditText.error = "Farmer name is required"
            return
        }

        onMetadataEnteredCallback?.invoke(imageName, farmerName)
        dismiss()
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
