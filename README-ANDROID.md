# Quick 3D for Android

Quick 3D is an Android app wrapper for the repository's Three.js model viewer.

## Supported formats
GLB, GLTF, OBJ (with optional MTL and texture files), FBX, STL, PLY, 3MF and DAE.

## Build an APK
1. Open the Actions tab in GitHub.
2. Run the Build Quick 3D Android APK workflow, or push a change to Android app files.
3. Open the completed workflow run.
4. Download the Quick-3D-Android-APK artifact.
5. Extract it and install app-debug.apk on Android.

The Android document picker supports multi-select so companion files such as MTL and textures can be selected with an OBJ model.

## Notes
- Android 6.0 (API 23) or newer.
- Internet is currently required to load Three.js modules from jsDelivr.
- Model files are selected locally and are not uploaded to a server.
- The debug APK is for testing, not a Play Store release build.
