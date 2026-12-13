package com.mahim.quick3d

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Choreographer
import android.view.SurfaceView
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.filament.Filament
import com.google.android.filament.utils.ModelViewer
import java.nio.ByteBuffer

class MainActivity : Activity(), Choreographer.FrameCallback {
    private lateinit var modelViewer: ModelViewer
    private lateinit var surfaceView: SurfaceView
    private lateinit var status: TextView
    private var frameRunning = false
    private var modelName: String? = null
    private val pickModel = 1201

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(248, 250, 253)
        window.navigationBarColor = Color.rgb(248, 250, 253)
        window.decorView.systemUiVisibility = 0

        Filament.init()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(248, 250, 253))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(14), dp(16), dp(14))
            setBackgroundColor(Color.rgb(255, 255, 255))
        }
        val title = TextView(this).apply {
            text = "Quick 3D"
            textSize = 21f
            setTextColor(Color.rgb(23, 32, 51))
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
        }
        header.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val openButton = Button(this).apply {
            text = "Open model"
            isAllCaps = false
            setTextColor(Color.rgb(23, 32, 51))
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
            text = "Your 3D workspace\n\nOpen a GLB model to begin"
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
            text = "Ready • GLB native rendering"
            textSize = 13f
            setTextColor(Color.rgb(71, 85, 105))
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setBackgroundColor(Color.rgb(255, 255, 255))
        }
        root.addView(status)
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(Color.rgb(255, 255, 255))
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
                val name = modelName ?: "No model loaded"
                Toast.makeText(this@MainActivity, name, Toast.LENGTH_SHORT).show()
            }
        }
        footer.addView(openAgain, LinearLayout.LayoutParams(0, dp(52), 1f))
        footer.addView(info, LinearLayout.LayoutParams(0, dp(52), 1f))
        root.addView(footer)
        setContentView(root)

        modelViewer = ModelViewer(surfaceView)
        surfaceView.setOnTouchListener { _, event ->
            modelViewer.onTouchEvent(event)
            true
        }
        viewerFrame.tag = emptyHint

        // Android file managers launch the app with ACTION_VIEW and a content:// URI.
        handleIncomingModelIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingModelIntent(intent)
    }

    private fun handleIncomingModelIntent(incoming: Intent?) {
        if (incoming?.action != Intent.ACTION_VIEW) return
        val uri = incoming.data ?: return
        // The calling file manager grants temporary read access to this URI.
        loadModel(uri)
    }

    private fun openModelPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "model/gltf-binary", "model/gltf+json", "application/octet-stream"
            ))
        }
        startActivityForResult(intent, pickModel)
    }

    @Deprecated("Uses the platform document picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != pickModel || resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        loadModel(uri)
    }

    private fun loadModel(uri: Uri) {
        status.text = "Reading model…"
        Thread {
            try {
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Could not read selected file")
                val name = queryDisplayName(uri) ?: "model"
                val extension = name.substringAfterLast('.', "").lowercase()
                if (extension != "glb" && extension != "gltf") {
                    throw IllegalArgumentException(
                        "Native renderer currently supports GLB and embedded-resource GLTF. OBJ, FBX, STL, PLY, 3MF and DAE need native importers."
                    )
                }
                runOnUiThread {
                    try {
                        val buffer = ByteBuffer.allocateDirect(bytes.size)
                        buffer.put(bytes)
                        buffer.flip()
                        if (extension == "glb") {
                            modelViewer.loadModelGlb(buffer)
                        } else {
                            modelViewer.loadModelGltf(buffer) { resourceUri ->
                                null
                            }
                        }
                        modelViewer.transformToUnitCube()
                        modelName = name
                        status.text = "Loaded • $name"
                        val frame = (surfaceView.parent as? ViewGroup)?.parent as? ViewGroup
                        val hint = findHint()
                        hint?.visibility = View.GONE
                    } catch (e: Exception) {
                        status.text = "Could not load model"
                        Toast.makeText(this, e.message ?: "Model loading failed", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "Unable to open model"
                    Toast.makeText(this, e.message ?: "Unsupported model", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun findHint(): View? {
        val root = findViewById<ViewGroup>(android.R.id.content)
        fun search(view: View): View? {
            if (view is TextView && view.text.toString().startsWith("Your 3D workspace")) return view
            if (view is ViewGroup) for (i in 0 until view.childCount) {
                val found = search(view.getChildAt(i))
                if (found != null) return found
            }
            return null
        }
        return search(root)
    }

    private fun queryDisplayName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) return cursor.getString(0)
            }
        return uri.lastPathSegment
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!frameRunning) return
        modelViewer.render(frameTimeNanos)
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onResume() {
        super.onResume()
        if (::modelViewer.isInitialized && !frameRunning) {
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

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
