# Add project specific ProGuard rules here.

# CameraX
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# Navigation Component
-keep class androidx.navigation.** { *; }
-dontwarn androidx.navigation.**

# ExifInterface
-keep class androidx.exifinterface.** { *; }
-dontwarn androidx.exifinterface.**

# Keep all fragments
-keep public class * extends androidx.fragment.app.Fragment

# Keep all activities
-keep public class * extends androidx.appcompat.app.AppCompatActivity

# Keep all dialog fragments
-keep public class * extends androidx.fragment.app.DialogFragment

# Keep bitmap related classes
-keep class android.graphics.** { *; }

# Keep file operations
-keep class java.io.** { *; }