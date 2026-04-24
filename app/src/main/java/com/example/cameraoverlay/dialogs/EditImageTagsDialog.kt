package com.example.cameraoverlay.dialogs

import android.app.Dialog
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.fragment.app.DialogFragment
import com.example.cameraoverlay.databinding.DialogEditImageTagsBinding
import com.example.cameraoverlay.utils.ImageUtils

class EditImageTagsDialog : DialogFragment() {

    private var _binding: DialogEditImageTagsBinding? = null
    private val binding get() = _binding!!

    private var currentImageName: String? = null
    private var currentFarmerName: String? = null
    private var onSaveCallback: ((String, String) -> Unit)? = null

    companion object {
        fun newInstance(
            imageName: String?,
            farmerName: String?,
            onSave: (String, String) -> Unit
        ): EditImageTagsDialog {
            val dialog = EditImageTagsDialog()
            dialog.currentImageName = imageName
            dialog.currentFarmerName = farmerName
            dialog.onSaveCallback = onSave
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
        _binding = DialogEditImageTagsBinding.inflate(inflater, container, false)

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Set current values
        binding.imageNameEditText.setText(currentImageName ?: "")
        binding.farmerNameEditText.setText(currentFarmerName ?: "")

        binding.saveButton.setOnClickListener {
            val imageName = binding.imageNameEditText.text.toString().trim()
            val farmerName = binding.farmerNameEditText.text.toString().trim()

            currentImageName?.let { it1 ->
                ImageUtils.updateImageMetadataBackgroundReference(requireContext(),
                    it1,imageName)
            }
            
            if (imageName.isNotEmpty() && farmerName.isNotEmpty()) {
                onSaveCallback?.invoke(imageName, farmerName)
                dismiss()
            } else {
                // Show error message
                if (imageName.isEmpty()) {
                    binding.imageNameEditText.error = "Image name is required"
                }
                if (farmerName.isEmpty()) {
                    binding.farmerNameEditText.error = "Farmer name is required"
                }
            }

        }

        binding.cancelButton.setOnClickListener {
            dismiss()
        }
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
