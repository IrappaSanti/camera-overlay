## CameraOverlay

An Android (Kotlin + XML Views) app that helps users take consistent photos over time by showing a **reference image overlay** on top of the live camera preview, with transparency control and basic alignment feedback. It also stores captured/uploaded photos with metadata and provides a gallery + overlay-comparison view.

---

## Active screens (current navigation flow)

The app is a **single-activity** app (`MainActivity`) using the **Navigation Component** with 3 active fragments:

- **Camera Overlay** (`CameraOverlayFragment`) — capture + overlay workflow (start destination)
- **Photo Gallery** (`PhotoGalleryFragment`) — browse/manage saved photos + upload
- **Overlay Comparison** (`OverlayComparisonFragment`) — stack/overlay multiple saved photos

Navigation is defined in `app/src/main/res/navigation/nav_graph.xml`.

---

## Key features (active)

### 1) Camera preview + capture (CameraX)

- Live preview using `androidx.camera.view.PreviewView`
- Capture using `ImageCapture` (CameraX)
- Temporary capture saved to cache, then shown as a preview
- User confirms:
  - **Accept** → saved to internal storage + metadata persisted
  - **Reject** → temp file cleaned up

### 2) Reference image overlay on live preview

- User selects a previously saved image as “background/reference”
- The reference image is shown on top of the camera preview
- **Overlay toggle** (show/hide)
- **Transparency slider** (alpha 0–1 via SeekBar)

### 3) Alignment feedback (simple similarity score)

After capture (when a reference image is selected), the app compares the captured bitmap with the reference bitmap and shows a toast:

- “Good alignment” / “Fair alignment” / “Poor alignment”

Implementation is a lightweight pixel-difference comparison on downscaled bitmaps (see `ImageUtils.calculateImageSimilarity`).

### 4) Save photo + metadata (internal storage)

When a photo is accepted:

- A **JPG file** is saved under internal app storage (`context.filesDir`)
- A **JSON metadata file** is saved alongside it (`<filename>.json`)
- Metadata includes:
  - image display name
  - farmer name
  - date/time
  - optional GPS (lat/long)
  - optional “background/reference” image name + timestamp

### 5) Photo gallery (RecyclerView grid)

- Grid of captured/uploaded photos
- Empty state UI when no photos exist
- Tap photo → detail dialog:
  - view image
  - view metadata
  - edit tags
  - delete photo
- Toolbar menu: **Delete all photos**

### 6) Edit tags (Image name + farmer name)

- Edit dialog updates metadata JSON for the selected photo
- If the photo name is used as a “reference” by other photos, those references are updated too

### 7) Upload image from device gallery

- Pick a single image from device gallery
- Enter metadata (image name + farmer name)
- Saved into the app the same way as captured photos (internal JPG + metadata JSON)

### 8) Overlay comparison (stack multiple photos)

- Loads all saved photos and draws them stacked with decreasing alpha
- Includes simple bitmap “alignment” to the first image (scale + center)

Implemented by the custom `OverlayView`.

---

## Tech stack

### Language / build

- **Kotlin**
- **Android Gradle Plugin**
- **compileSdk/targetSdk**: 34, **minSdk**: 24
- **ViewBinding** enabled

### AndroidX + UI

- **Fragments**
- **Navigation Component**
- **Material Components**
- **RecyclerView** + **CardView**
- **ConstraintLayout**

### Camera

- **CameraX**
  - `camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`, `camera-extensions`

### Images + metadata

- **EXIF**: `androidx.exifinterface` (read/write EXIF, GPS tagging)
- **Base64** encoding for storing image bytes inside JSON metadata
- **org.json** for JSON persistence

### Location

- Android `LocationManager.getLastKnownLocation()` is used (requires location permissions)

### Included dependencies not currently used in the active flow

- `com.google.android.gms:play-services-location` (present, but current code uses `LocationManager`, not FusedLocationProviderClient)
- `com.google.ar:core` (present, but not referenced in current code)

---

## Permissions

Declared in `app/src/main/AndroidManifest.xml` and requested at runtime via `CameraPermissionHelper`.

- **CAMERA** — required for camera preview/capture
- **ACCESS_FINE_LOCATION / ACCESS_COARSE_LOCATION** — used to attach location data to captured/uploaded images
- **READ_MEDIA_IMAGES** (Android 13+) — used for gallery selection/upload
- **READ_EXTERNAL_STORAGE / WRITE_EXTERNAL_STORAGE** (legacy) — only for older Android versions

Note: current permission logic requests camera and location together for the camera screen.

---

## Data storage details

### Files created per saved photo

Saved photos are stored in internal storage:

- `filesDir/<filename>.jpg` (example: `overlay_20260128_101530.jpg`)
- `filesDir/<filename>.jpg.json` (example: `overlay_20260128_101530.jpg.json`)

### How photos are discovered

The app scans internal storage for image files matching:

- `overlay_*.jpg`

For each JPG, it tries to load a corresponding JSON metadata file. Images without valid metadata are skipped in the gallery list.

### Metadata contents

Metadata JSON includes at least:

- `filename`
- `imageData` (Base64-encoded JPEG bytes)
- `imageName`
- `farmerName`
- `dateTime`
- `latitude`, `longitude`
- `backgroundImageName`, `backgroundImageDateTime` (optional)

---

## How to run (Android Studio)

### Prerequisites

- Android Studio (recent version recommended)
- Android SDK Platform 34 installed

### Steps

1. Open the project folder in Android Studio.
2. Let Gradle sync finish.
3. Run the `app` configuration on a device/emulator.
   - Camera features require a device or an emulator with camera support.

### Runtime requirements

- Grant Camera + Location permissions for full functionality.
- For uploading images from the gallery, grant media read permission as prompted.

---

## Code map (where to look)

- `app/src/main/java/com/example/cameraoverlay/MainActivity.kt`
- `app/src/main/java/com/example/cameraoverlay/fragments/CameraOverlayFragment.kt`
- `app/src/main/java/com/example/cameraoverlay/fragments/PhotoGalleryFragment.kt`
- `app/src/main/java/com/example/cameraoverlay/fragments/OverlayComparisonFragment.kt`
- `app/src/main/java/com/example/cameraoverlay/utils/ImageUtils.kt`
- `app/src/main/java/com/example/cameraoverlay/views/OverlayView.kt`
- `app/src/main/java/com/example/cameraoverlay/dialogs/*`
- `app/src/main/res/layout/*`

---

## Known limitations / notes

- Location uses `LocationManager.getLastKnownLocation()`, which can return null or stale data depending on device settings.
- Photo deletion currently deletes the JPG file; metadata JSON may remain orphaned (but is ignored because the gallery scan starts from JPG files).
- Some dependencies (ARCore, play-services-location) are included but not used in the active feature flow.

