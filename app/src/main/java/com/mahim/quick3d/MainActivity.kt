package com.mahim.quick3d

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.google.android.filament.Filament
import com.google.android.filament.Skybox
import com.google.android.filament.utils.KTX1Loader
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import java.nio.ByteBuffer
import kotlin.math.roundToInt

class MainActivity : Activity(), Choreographer.FrameCallback {
    private var modelViewer: ModelViewer? = null
    private lateinit var surfaceView: SurfaceView
    private lateinit var status: TextView
    private lateinit var modelBadge: TextView
    private lateinit var emptyHint: LinearLayout
    private lateinit var rotateButton: Button
    private lateinit var studioButton: Button
    private lateinit var exposureValue: TextView
    private var frameRunning = false
    private var modelName: String? = null
    private var autoRotate = true
    private var studioSky = true
    private var lightIntensity = 1.0f
    private var rotationAngle = 0f
    private val pickModel = 1201

    private val ink = Color.rgb(241, 245, 249)
    private val muted = Color.rgb(148, 163, 184)
    private val cyan = Color.rgb(56, 189, 248)
    private val panel = Color.rgb(19, 26, 42)
    private val base = Color.rgb(11, 15, 25)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = base
        window.navigationBarColor = base
        window.decorView.systemUiVisibility = 0
        buildStudioUi()
        handleIncomingIntent(intent)
    }

    private fun buildStudioUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(6), dp(16), dp(10))
            background = solid(base)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(10), dp(2), dp(14))
        }
        val brand = TextView(this).apply {
            text = "◈"
            textSize = 27f
            setTextColor(cyan)
            typeface = Typeface.DEFAULT_BOLD
        }
        header.addView(brand, LinearLayout.LayoutParams(dp(34), dp(42)))
        val heading = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        heading.addView(label("QUICK 3D", 16f, ink, true))
        heading.addView(label("MODEL STUDIO", 10f, muted, true))
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        val open = actionButton("＋  OPEN MODEL", true)
        open.setOnClickListener { openModelPicker() }
        header.addView(open)
        root.addView(header)

        val stage = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(30, 41, 59), Color.rgb(9, 13, 22))
            ).apply { cornerRadius = dp(24).toFloat(); setStroke(dp(1), 0x22FFFFFF) }
            clipToOutline = true
        }
        surfaceView = SurfaceView(this).apply {
            setZOrderOnTop(false)
            setBackgroundColor(Color.TRANSPARENT)
        }
        stage.addView(surfaceView, FrameLayout.LayoutParams(-1, -1))

        modelBadge = label("●   NO MODEL LOADED", 11f, ink, true).apply {
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = rounded(Color.rgb(15, 23, 42), 12, 0x33FFFFFF)
        }
        stage.addView(modelBadge, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply {
            setMargins(dp(12), dp(12), dp(12), 0)
        })

        val reset = actionButton("◎", false).apply {
            textSize = 23f
            setOnClickListener { resetCamera() }
        }
        stage.addView(reset, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.END).apply {
            setMargins(0, dp(10), dp(10), 0)
        })

        emptyHint = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(14), dp(18), dp(14))
            background = rounded(Color.rgb(15, 23, 42), 16, 0x22FFFFFF)
            addView(label("Interactive 3D Preview Ready", 14f, ink, true))
            addView(label("Drag to orbit  •  Pinch to zoom", 11f, muted, false).apply {
                setPadding(0, dp(6), 0, 0)
            })
            addView(label("Open a model to get started", 11f, muted, false))
        }
        stage.addView(emptyHint, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            setMargins(dp(14), 0, dp(14), dp(18))
        })
        root.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            bottomMargin = dp(14)
        })

        val inspector = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(12))
            background = rounded(panel, 20, 0x18FFFFFF)
        }
        inspector.addView(label("STUDIO CONTROLS", 11f, muted, true))
        val toggles = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(8))
        }
        rotateButton = actionButton("↻  TURNTABLE ON", false).apply {
            setOnClickListener {
                autoRotate = !autoRotate
                text = if (autoRotate) "↻  TURNTABLE ON" else "↻  TURNTABLE OFF"
                alpha = if (autoRotate) 1f else 0.62f
            }
        }
        studioButton = actionButton("☼  STUDIO SKY", false).apply {
            setOnClickListener {
                studioSky = !studioSky
                text = if (studioSky) "☼  STUDIO SKY" else "☼  DARK SKY"
                updateStudioLighting()
            }
        }
        toggles.addView(rotateButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            rightMargin = dp(6)
        })
        toggles.addView(studioButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            leftMargin = dp(6)
        })
        inspector.addView(toggles)

        val exposureRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        exposureRow.addView(label("☼", 18f, cyan, true))
        exposureRow.addView(label("  EXPOSURE", 11f, muted, true))
        val slider = SeekBar(this).apply {
            max = 230
            progress = 80
            progressTintList = android.content.res.ColorStateList.valueOf(cyan)
            thumbTintList = android.content.res.ColorStateList.valueOf(cyan)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    lightIntensity = 0.2f + progress / 100f
                    exposureValue.text = String.format("%.1fx", lightIntensity)
                    updateStudioLighting()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        exposureRow.addView(slider, LinearLayout.LayoutParams(0, dp(38), 1f).apply {
            leftMargin = dp(8); rightMargin = dp(6)
        })
        exposureValue = label("1.0x", 11f, ink, true)
        exposureRow.addView(exposureValue)
        inspector.addView(exposureRow)
        root.addView(inspector)

        status = label("READY  •  MULTI-FORMAT 3D VIEWER", 10f, muted, true).apply {
            setPadding(dp(4), dp(10), dp(4), 0)
            maxLines = 1
        }
        root.addView(status)
        setContentView(root)
    }

    private fun label(textValue: String, size: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = textValue
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
        }

    private fun solid(color: Int) = GradientDrawable().apply { setColor(color) }

    private fun rounded(color: Int, radiusDp: Int, stroke: Int) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            setStroke(dp(1), stroke)
        }

    private fun actionButton(textValue: String, primary: Boolean) =
        Button(this).apply {
            text = textValue
            isAllCaps = false
            textSize = if (primary) 11f else 10f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(if (primary) Color.rgb(0, 35, 52) else ink)
            background = rounded(if (primary) cyan else Color.rgb(30, 41, 59), 13, 0x22FFFFFF)
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(10), dp(4), dp(10), dp(4))
            stateListAnimator = null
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
                "model/gltf-binary", "model/gltf+json", "application/octet-stream",
                "application/x-glb", "application/x-gltf", "application/x-fbx",
                "model/obj", "model/stl", "model/ply"
            ))
        }
        startActivityForResult(intent, pickModel)
    }

    @Deprecated("Uses Android document picker for broad compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickModel && resultCode == Activity.RESULT_OK) data?.data?.let(::loadModel)
    }

    private fun getOrCreateViewer(): ModelViewer {
        modelViewer?.let { return it }
        Filament.init()
        Utils.init()
        val viewer = ModelViewer(surfaceView)
        val environment = "envs/default_env/default_env"
        val indirectLight = KTX1Loader.createIndirectLight(
            viewer.engine, readCompressedAsset("${environment}_ibl.ktx")
        )
        indirectLight.intensity = 30_000.0f * lightIntensity
        viewer.scene.setIndirectLight(indirectLight)
        viewer.scene.setSkybox(makeSkybox(viewer))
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

    private fun makeSkybox(viewer: ModelViewer): Skybox {
        val color = if (studioSky) floatArrayOf(0.08f, 0.11f, 0.18f, 1f)
                    else floatArrayOf(0.025f, 0.035f, 0.06f, 1f)
        return Skybox.Builder().color(color).build(viewer.engine)
    }

    private fun updateStudioLighting() {
        val viewer = modelViewer ?: return
        viewer.scene.skybox = makeSkybox(viewer)
        viewer.scene.indirectLight?.intensity = 30_000f * lightIntensity
    }

    private fun resetCamera() {
        modelViewer?.transformToUnitCube()
        rotationAngle = 0f
    }

    private fun readCompressedAsset(assetName: String): ByteBuffer {
        assets.open(assetName).use { input -> return ByteBuffer.wrap(input.readBytes()) }
    }

    private fun loadModel(uri: Uri) {
        status.text = "LOADING  •  READING MODEL…"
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
                        if (extension == "gltf") viewer.loadModelGltf(buffer) { _ -> null }
                        else viewer.loadModelGlb(buffer)
                        viewer.transformToUnitCube()
                        modelName = name
                        status.text = "LOADED  •  $name"
                        modelBadge.text = "●   $name"
                        emptyHint.visibility = View.GONE
                    } catch (error: Throwable) {
                        status.text = "RENDERER ERROR"
                        Toast.makeText(this, error.message ?: "Model loading failed", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    status.text = "UNABLE TO OPEN MODEL"
                    Toast.makeText(this, error.message ?: "Unsupported model", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun queryDisplayName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) return cursor.getString(0) }
        return uri.lastPathSegment
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!frameRunning) return
        try {
            val viewer = modelViewer
            if (viewer != null) {
                if (autoRotate && viewer.asset != null) {
                    rotationAngle = (rotationAngle + 0.35f) % 360f
                    val tm = viewer.engine.transformManager
                    val instance = tm.getInstance(viewer.asset!!.root)
                    if (instance != 0) {
                        val matrix = FloatArray(16)
                        android.opengl.Matrix.setIdentityM(matrix, 0)
                        android.opengl.Matrix.rotateM(matrix, 0, rotationAngle, 0f, 1f, 0f)
                        tm.setTransform(instance, matrix)
                    }
                }
                viewer.render(frameTimeNanos)
            }
            Choreographer.getInstance().postFrameCallback(this)
        } catch (error: Throwable) {
            frameRunning = false
            runOnUiThread {
                status.text = "3D ENGINE STOPPED"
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

    private external fun nativeConvertToGlb(input: ByteArray, extension: String): ByteArray?
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
