package com.example.cameraoverlay.dialogs

import android.app.Dialog
import android.content.DialogInterface
import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.GridLayoutManager
import com.example.cameraoverlay.R
import com.example.cameraoverlay.adapters.BackgroundImageAdapter
import com.example.cameraoverlay.data.ImageData
import com.example.cameraoverlay.databinding.DialogBackgroundSelectionBinding
import com.example.cameraoverlay.utils.ImageUtils

class BackgroundSelectionDialog : DialogFragment() {

    private var _binding: DialogBackgroundSelectionBinding? = null
    private val binding get() = _binding!!

    private lateinit var backgroundAdapter: BackgroundImageAdapter
    private var onImageSelectedCallback: ((Bitmap, String?, String?) -> Unit)? = null

    companion object {
        fun newInstance(onImageSelected: (Bitmap, String?, String?) -> Unit): BackgroundSelectionDialog {
            val dialog = BackgroundSelectionDialog()
            dialog.onImageSelectedCallback = onImageSelected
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
        _binding = DialogBackgroundSelectionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        loadImages()
        setupClickListeners()
    }

    private fun setupRecyclerView() {
        backgroundAdapter = BackgroundImageAdapter { bitmap, imageName, dateTime ->
            onImageSelectedCallback?.invoke(bitmap, imageName, dateTime)
            dismiss()
        }

        binding.imagesRecyclerView.apply {
            layoutManager = GridLayoutManager(requireContext(), 2).apply {
                spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int): Int = 1
                }
            }
            adapter = backgroundAdapter
            setHasFixedSize(true)
        }
    }

    private fun loadImages() {
        try {
            val imageDataList = ImageUtils.getAllImageData(requireContext())
            if (imageDataList.isEmpty()) {
                binding.emptyTextView.visibility = View.VISIBLE
                binding.imagesRecyclerView.visibility = View.GONE
            } else {
                binding.emptyTextView.visibility = View.GONE
                binding.imagesRecyclerView.visibility = View.VISIBLE
                backgroundAdapter.updateImages(imageDataList)
            }
        } catch (e: Exception) {
            binding.emptyTextView.visibility = View.VISIBLE
            binding.imagesRecyclerView.visibility = View.GONE
        }
    }

    fun refreshImages() {
        if (isAdded && !isDetached) {
            loadImages()
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh images when dialog resumes to show any changes
        loadImages()
    }

    private fun setupClickListeners() {
        binding.closeButton.setOnClickListener {
            dismiss()
        }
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

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        // Clean up any pending operations
    }
}
