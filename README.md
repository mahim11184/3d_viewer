# Quick 3D

A free, browser-based 3D model viewer. No account, upload server, or installation required.

## Supported formats

- **GLB / glTF** — including external resources when the model and its texture / binary files are selected together
- **OBJ** — optional matching MTL material file and textures
- **FBX** — including embedded/available animations
- **STL**
- **PLY**
- **3MF**
- **DAE (Collada)**

## Viewer features

- Drag-and-drop or file-picker loading
- Orbit, zoom, and pan camera controls
- Fit / reset camera
- Wireframe mode
- Grid floor toggle
- Auto-rotate
- Studio, dark, light, and black backgrounds
- Model scaling
- Animation playback for supported animated files
- Model statistics (meshes, vertices, triangles, materials)
- Screenshot export (PNG)
- Download the original model file
- Responsive desktop and mobile layout

## Run locally

Open `index.html` in a modern browser with internet access. Three.js and its format loaders are loaded from jsDelivr.

## Publish with GitHub Pages

1. Open the repository **Settings → Pages**.
2. Under **Build and deployment**, choose **Deploy from a branch**.
3. Select **main** and **/(root)**, then save.
4. Open the published Pages URL after deployment finishes.

Files are processed locally in the browser; this project does not upload model files to a server.
