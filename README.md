# Quick 3D

Quick 3D is a **native Android application** built with Kotlin and Google's Filament 3D engine.

- No Capacitor.
- No WebView.
- No HTML viewer or browser wrapper.
- Android-native file picker and file-opening intents.
- Native GLB rendering with Filament.
- Light Android interface.
- Package ID: `com.mahim.quick3d`.

## Model format support

- **GLB:** supported by the native Filament glTF loader.
- **GLTF:** embedded-resource files only; external companion resources are not yet resolved.
- OBJ/MTL, FBX, STL, PLY, 3MF and DAE are not implemented in this native build yet and must not be treated as supported.

## Open a model

Use **Open model** inside Quick 3D, or choose Quick 3D from Android's **Open with** menu for a GLB/GLTF file. Android file managers may label model files with different MIME types; the app registers common glTF and generic binary MIME types.

## Build

GitHub Actions builds the native Android project directly with Gradle. It does not install or generate Capacitor.

Download the `Quick-3D-Android-APK` artifact from the successful **Build Quick 3D Android APK** workflow run. The debug APK is for testing; use a permanent release keystore for store distribution and future updates.

Minimum Android version: Android 6.0 (API 23).
