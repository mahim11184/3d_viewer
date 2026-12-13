package com.mahim.quick3d

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.filament.Filament
import com.google.android.filament.Skybox
import com.google.android.filament.EntityManager
import com.google.android.filament.utils.KTX1Loader
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import java.nio.ByteBuffer

class MainActivity : Activity(), Choreographer.FrameCallback {
    private var modelViewer: ModelViewer? = null
    private lateinit var surfaceView: SurfaceView
    private lateinit var status: TextView
    private var frameRunning = false
    private var modelName: String? = null
    private val pickModel = 1201

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(248, 250, 253)
        window.navigationBarColor = Color.rgb(248, 250, 253)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(248, 250, 253))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(14), dp(16), dp(14))
            setBackgroundColor(Color.WHITE)
        }
        val title = TextView(this).apply {
            text = "Quick 3D"
            textSize = 21f
            setTextColor(Color.rgb(23, 32, 51))
            typeface = android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.BOLD
            )
        }
        header.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val openButton = Button(this).apply {
            text = "Open model"
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(8, 145, 178)))
            setOnClickListener { openModelPicker() }
        }
        header.addView(openButton)
        root.addView(header)

        val viewerFrame = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(248, 250, 253))
        }
        surfaceView = SurfaceView(this)
        viewerFrame.addView(surfaceView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        val emptyHint = TextView(this).apply {
            text = "Your 3D workspace\n\nOpen FBX, OBJ, PLY, STL, GLB or another 3D model"
            gravity = Gravity.CENTER
            textSize = 17f
            setLineSpacing(dp(5).toFloat(), 1f)
            setTextColor(Color.rgb(100, 116, 139))
            isClickable = false
        }
        viewerFrame.addView(emptyHint, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        root.addView(viewerFrame, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        status = TextView(this).apply {
            text = "Ready • Multi-format 3D viewer"
            textSize = 13f
            setTextColor(Color.rgb(71, 85, 105))
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setBackgroundColor(Color.WHITE)
        }
        root.addView(status)

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(Color.WHITE)
        }
        val openAgain = Button(this).apply {
            text = "＋  Open file"
            isAllCaps = false
            setOnClickListener { openModelPicker() }
        }
        val info = Button(this).apply {
            text = "Model info"
            isAllCaps = false
            setOnClickListener {
                Toast.makeText(
                    this@MainActivity, modelName ?: "No model loaded", Toast.LENGTH_SHORT
                ).show()
            }
        }
        footer.addView(openAgain, LinearLayout.LayoutParams(0, dp(52), 1f))
        footer.addView(info, LinearLayout.LayoutParams(0, dp(52), 1f))
        root.addView(footer)
        setContentView(root)

        // Handles a model selected from a file manager when Android creates this Activity.
        handleIncomingIntent(intent)
    }

    override fun onNewIntent(newIntent: Intent) {
        super.onNewIntent(newIntent)
        setIntent(newIntent)
        // Handles a second file opened while Quick 3D is already running.
        handleIncomingIntent(newIntent)
    }

    private fun handleIncomingIntent(openIntent: Intent?) {
        if (openIntent == null) return
        val uri: Uri? = openIntent.data
            ?: openIntent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            ?: if (openIntent.action == Intent.ACTION_SEND) {
                @Suppress("DEPRECATION")
                openIntent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
            } else null
        if (uri != null) loadModel(uri)
    }

    private fun openModelPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "model/gltf-binary",
                "model/gltf+json",
                "application/octet-stream",
                "application/x-glb",
                "application/x-gltf"
            ))
        }
        startActivityForResult(intent, pickModel)
    }

    @Deprecated("Uses the Android document picker for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickModel && resultCode == Activity.RESULT_OK) {
            data?.data?.let(::loadModel)
        }
    }


    // Start Filament only when the user actually opens a model. This keeps the
    // launcher screen usable on devices where the GPU/native renderer cannot start.
    private fun getOrCreateViewer(): ModelViewer {
        modelViewer?.let { return it }
        Filament.init()
        Utils.init()
        val viewer = ModelViewer(surfaceView)

        // Real image-based lighting illuminates PBR surfaces from every direction.
        // The old directional-light-only setup left model undersides nearly black.
        val environment = "envs/default_env/default_env"
        val indirectLight = KTX1Loader.createIndirectLight(
            viewer.engine, readCompressedAsset("${environment}_ibl.ktx")
        )
        indirectLight.intensity = 30_000.0f
        viewer.scene.setIndirectLight(indirectLight)

        // Keep the studio IBL for reflections and lighting, but use a clean
        // pale blue studio backdrop instead of the busy photographic skybox.
        val studioSkybox = Skybox.Builder()
            .color(0.91f, 0.95f, 0.99f, 1.0f)
            .build(viewer.engine)
        viewer.scene.setSkybox(studioSkybox)

        modelViewer = viewer
        surfaceView.setOnTouchListener { _, event: MotionEvent ->
            viewer.onTouchEvent(event)
            true
        }
        if (!frameRunning) {
            frameRunning = true
            Choreographer.getInstance().postFrameCallback(this)
        }
        return viewer
    }

    private fun readCompressedAsset(assetName: String): ByteBuffer {
        assets.open(assetName).use { input ->
            return ByteBuffer.wrap(input.readBytes())
        }
    }

    private fun loadModel(uri: Uri) {
        status.text = "Reading model…"
        Thread {
            try {
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Android could not read this file")
                val name = queryDisplayName(uri) ?: "model.glb"
                val extension = name.substringAfterLast('.', "").lowercase()
                val supported = setOf("glb", "gltf", "fbx", "obj", "ply", "stl", "dae", "3ds", "blend")
                if (extension !in supported) {
                    throw IllegalArgumentException("Supported: FBX, OBJ, PLY, STL, DAE, 3DS, BLEND, GLB and GLTF.")
                }
                val renderBytes = if (extension == "glb" || extension == "gltf") {
                    bytes
                } else {
                    System.loadLibrary("quick3d_importer")
                    nativeConvertToGlb(bytes, extension)
                        ?: throw IllegalArgumentException("Could not import this $extension file. It may be damaged or use unsupported features.")
                }
                runOnUiThread {
                    try {
                        val buffer = ByteBuffer.allocateDirect(renderBytes.size)
                        buffer.put(renderBytes)
                        buffer.flip()
                        val viewer = getOrCreateViewer()
                        if (extension == "gltf") {
                            viewer.loadModelGltf(buffer) { _ -> null }
                        } else {
                            viewer.loadModelGlb(buffer)
                        }
                        viewer.transformToUnitCube()
                        modelName = name
                        status.text = "Loaded • $name"
                        findHint()?.visibility = View.GONE
                    } catch (error: Throwable) {
                        status.text = "Could not start 3D renderer"
                        Toast.makeText(
                            this, error.message ?: "Model loading failed", Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    status.text = "Unable to open model"
                    Toast.makeText(
                        this, error.message ?: "Unsupported model", Toast.LENGTH_LONG
                    ).show()
                }
            }
        }.start()
    }

    private fun findHint(): View? {
        val root = findViewById<ViewGroup>(android.R.id.content)
        fun search(view: View): View? {
            if (view is TextView && view.text.toString().startsWith("Your 3D workspace")) return view
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    search(view.getChildAt(i))?.let { return it }
                }
            }
            return null
        }
        return search(root)
    }

    private fun queryDisplayName(uri: Uri): String? {
        contentResolver.query(
            uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getString(0)
        }
        return uri.lastPathSegment
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!frameRunning) return
        try {
            modelViewer?.render(frameTimeNanos)
            Choreographer.getInstance().postFrameCallback(this)
        } catch (error: Throwable) {
            frameRunning = false
            runOnUiThread {
                status.text = "3D engine stopped"
                Toast.makeText(this, error.message ?: "Rendering failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (modelViewer != null && !frameRunning) {
            frameRunning = true
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onPause() {
        frameRunning = false
        Choreographer.getInstance().removeFrameCallback(this)
        super.onPause()
    }

    override fun onDestroy() {
        frameRunning = false
        Choreographer.getInstance().removeFrameCallback(this)
        super.onDestroy()
    }

    private external fun nativeConvertToGlb(input: ByteArray, extension: String): ByteArray?\n\n    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
