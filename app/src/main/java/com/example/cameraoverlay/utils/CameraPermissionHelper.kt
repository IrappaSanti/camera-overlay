package com.example.cameraoverlay.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment

object CameraPermissionHelper {

    private val REQUIRED_PERMISSIONS_BASE = arrayOf(
        Manifest.permission.CAMERA,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    private val REQUIRED_PERMISSIONS_LEGACY = arrayOf(
        Manifest.permission.CAMERA,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    private val REQUIRED_PERMISSIONS_ANDROID_13 = arrayOf(
        Manifest.permission.CAMERA,
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    fun getRequiredPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> REQUIRED_PERMISSIONS_ANDROID_13
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> REQUIRED_PERMISSIONS_BASE
            else -> REQUIRED_PERMISSIONS_LEGACY
        }
    }

    fun hasAllPermissions(context: Context): Boolean {
        return getRequiredPermissions().all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun requestPermissions(fragment: Fragment, requestCode: Int) {
        fragment.requestPermissions(getRequiredPermissions(), requestCode)
    }

    fun shouldShowRationale(fragment: Fragment): Boolean {
        return getRequiredPermissions().any { permission ->
            fragment.shouldShowRequestPermissionRationale(permission)
        }
    }
}