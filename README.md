# Quick 3D

Quick 3D is a browser-based 3D model viewer packaged as a real Android APK using **Capacitor**.

## Android app
- Uses the existing Three.js viewer inside Capacitor's Android WebView shell.
- The viewer is bundled locally in the APK; it is not a PWA or a browser shortcut.
- Supports GLB, GLTF, OBJ/MTL, FBX, STL, PLY, 3MF and DAE through the included Three.js loaders.
- Uses Android's file picker through the web file input.
- The APK is built automatically by GitHub Actions.

## Build
GitHub Actions installs Capacitor, generates the Android platform, and runs `assembleDebug`.
Download the `Quick-3D-Capacitor-APK` artifact from the latest successful workflow run.

## Notes
Some formats may need companion files (for example OBJ with MTL and textures). The viewer uses remote Three.js modules from jsDelivr, so an internet connection is required when those modules are first loaded.
