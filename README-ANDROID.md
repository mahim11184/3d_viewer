# Quick 3D — Native Android

Quick 3D is an Android application written in Kotlin with Google's Filament real-time 3D renderer. The Android APK does **not** contain a WebView, HTML viewer, PWA, or browser wrapper.

## Current native model support
- GLB (binary glTF): supported by Filament's native glTF loader.
- GLTF JSON: supported when resources are embedded; external companion resources are not yet resolved by the native Android picker.

## Not yet implemented
OBJ, MTL, FBX, STL, PLY, 3MF and DAE require native importers/conversion pipelines. They are not claimed as supported in this native APK yet.

## Controls
- Open model: Android Storage Access Framework file picker.
- Drag on the model: orbit camera.
- Pinch: zoom.
- Pan: move camera target.

## Build APK
1. Open GitHub Actions.
2. Run **Build Quick 3D Android APK** or push a change under app/.
3. Download the **Quick-3D-Android-APK** artifact from the successful run.
4. Extract and install app-debug.apk.

## Technical
- Kotlin Android Activity and native Android UI widgets.
- Google Filament + gltfio native rendering libraries.
- No Internet permission is required by the app.
- Minimum Android version: Android 6.0 (API 23).
- Debug APK is for testing, not Play Store distribution.
