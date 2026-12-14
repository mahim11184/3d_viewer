package com.mahim.quick3d

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.content.ContentValues
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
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
import android.widget.PopupMenu
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.AdError
import com.google.android.filament.Filament
import com.google.android.filament.Skybox
import com.google.android.filament.utils.KTX1Loader
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import java.nio.ByteBuffer
import kotlin.math.roundToInt


private class GridOverlay(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(72, 30, 110, 160)
        strokeWidth = 1.2f
        style = Paint.Style.STROKE
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val horizon = h * 0.60f
        val path = Path()
        for (i in -8..8) {
            val x = w / 2f + i * w / 16f
            path.moveTo(w / 2f + (x - w / 2f) * 0.08f, horizon)
            path.lineTo(x, h)
        }
        for (i in 1..9) {
            val t = i / 9f
            val y = horizon + (h - horizon) * t * t
            path.moveTo(0f, y)
            path.lineTo(w, y)
        }
        canvas.drawPath(path, paint)
    }
}

class MainActivity : Activity(), Choreographer.FrameCallback {
    private var modelViewer: ModelViewer? = null
    private lateinit var surfaceView: SurfaceView
    private lateinit var status: TextView
    private lateinit var modelBadge: TextView
    private lateinit var emptyHint: LinearLayout
    private lateinit var openFileButton: Button
    private lateinit var studioButton: Button
    private lateinit var optionsButton: Button
    private lateinit var exposureValue: TextView
    private lateinit var rewardButton: Button
    private var rewardedAd: RewardedAd? = null
    private var adLoading = false
    private var frameRunning = false
    private var modelName: String? = null
    private var autoRotate = false
    private var backgroundPreset = 0
    private var lightIntensity = 1.0f
    private var wireframeEnabled = false
    private var gridEnabled = true
    private var shadowsEnabled = true
    private var modelScale = 1.0f
    private var rotationAngle = 0f
    private var gridOverlayView: View? = null
    private var rewardedAd: RewardedAd? = null
    private var adsInitialized = false
    private var auroraUnlocked = false
    private lateinit var rewardButton: Button

    private companion object {
        const val ADMOB_APP_ID = "ca-app-pub-7265515878614953~2331825189"
        const val LIVE_REWARDED_AD_UNIT_ID = "ca-app-pub-7265515878614953/3720928471"
        const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    }

    private val rewardedAdUnitId: String
        get() = if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            TEST_REWARDED_AD_UNIT_ID
        } else {
            LIVE_REWARDED_AD_UNIT_ID
        }
    
    private val pickModel = 1201

    private val ink = Color.rgb(15, 23, 42)
    private val muted = Color.rgb(100, 116, 139)
    private val cyan = Color.rgb(2, 132, 199)
    private val panel = Color.rgb(255, 255, 255)
    private val base = Color.rgb(245, 248, 252)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = base
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        buildStudioUi()
        handleIncomingIntent(intent)
        initializeAds()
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

        // Full toolbar from the reference UI: reset, wireframe, grid, screenshot and fullscreen.

        val stage = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(232, 244, 252), Color.rgb(248, 250, 252))
            ).apply { cornerRadius = dp(24).toFloat(); setStroke(dp(1), 0x22FFFFFF) }
            clipToOutline = true
        }
        surfaceView = SurfaceView(this).apply {
            setZOrderOnTop(false)
            setBackgroundColor(Color.TRANSPARENT)
        }
        stage.addView(surfaceView, FrameLayout.LayoutParams(-1, -1))
        val gridOverlay = GridOverlay(this).apply { visibility = if (gridEnabled) View.VISIBLE else View.GONE }
        gridOverlayView = gridOverlay
        stage.addView(gridOverlay, FrameLayout.LayoutParams(-1, -1))

        modelBadge = label("●   NO MODEL LOADED", 11f, ink, true).apply {
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = rounded(Color.rgb(255, 255, 255), 12, 0x220F172A)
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
            background = rounded(Color.rgb(255, 255, 255), 16, 0x220F172A)
            addView(label("Interactive 3D Preview Ready", 14f, ink, true))
            addView(label("Drag to orbit  •  Pinch to zoom", 11f, muted, false).apply {
                setPadding(0, dp(6), 0, 0)
            })
            addView(label("Open a model to get started", 11f, muted, false))
            addView(actionButton("＋  ADD FILE", true).apply {
                setOnClickListener { openModelPicker() }
            }, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(10) })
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
        val optionsHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        optionsHeader.addView(label("OPTIONS", 11f, muted, true), LinearLayout.LayoutParams(0, -2, 1f))
        optionsButton = actionButton("⚙  MORE OPTIONS", false).apply {
            setOnClickListener { showOptionsMenu(this) }
        }
        optionsHeader.addView(optionsButton)
        inspector.addView(optionsHeader)
        val toggles = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(8))
        }
        openFileButton = actionButton("＋  OPEN FILE", false).apply {
            setOnClickListener { openModelPicker() }
        }
        studioButton = actionButton("☼  BACKGROUND", false).apply {
            setOnClickListener {
                backgroundPreset = (backgroundPreset + 1) % if (auroraUnlocked) 5 else 4
                updateStudioLighting()
                text = "☼  " + backgroundName()
            }
        }
        toggles.addView(openFileButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            rightMargin = dp(6)
        })
        toggles.addView(studioButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            leftMargin = dp(6)
        })
        inspector.addView(toggles)

        // Scene controls adapted from AI_README/3d_glb_model_viewer (1).kt
        val sceneOptions = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(4))
        }
        val autoRotateRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        autoRotateRow.addView(label("Auto rotate", 13f, ink, false), LinearLayout.LayoutParams(0, dp(40), 1f))
        val autoRotateToggle = Button(this).apply {
            text = "OFF"
            isAllCaps = false
            textSize = 10f
            setOnClickListener {
                autoRotate = !autoRotate
                text = if (autoRotate) "ON" else "OFF"
            }
        }
        autoRotateRow.addView(autoRotateToggle, LinearLayout.LayoutParams(dp(72), dp(36)))
        sceneOptions.addView(autoRotateRow)

        val scaleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        scaleRow.addView(label("Model scale", 13f, ink, false), LinearLayout.LayoutParams(dp(92), dp(40)))
        val scaleValue = label("1.0x", 11f, ink, true)
        val scaleSlider = SeekBar(this).apply {
            max = 225
            progress = 75
            progressTintList = android.content.res.ColorStateList.valueOf(cyan)
            thumbTintList = android.content.res.ColorStateList.valueOf(cyan)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    modelScale = 0.25f + progress / 100f
                    scaleValue.text = String.format("%.2fx", modelScale)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        scaleRow.addView(scaleSlider, LinearLayout.LayoutParams(0, dp(38), 1f))
        scaleRow.addView(scaleValue, LinearLayout.LayoutParams(dp(48), dp(38)))
        sceneOptions.addView(scaleRow)
        inspector.addView(sceneOptions)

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
        // Remaining reference controls: shadows, wireframe, grid and background preset.
        val referenceControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        fun optionToggle(caption: String, initial: Boolean, changed: (Boolean) -> Unit): Button {
            var enabled = initial
            return actionButton("$caption  ${if (enabled) "ON" else "OFF"}", false).apply {
                setOnClickListener {
                    enabled = !enabled
                    text = "$caption  ${if (enabled) "ON" else "OFF"}"
                    changed(enabled)
                }
            }
        }
        referenceControls.addView(optionToggle("SHADOWS", shadowsEnabled) { enabled ->
            shadowsEnabled = enabled
            modelViewer?.view?.setShadowingEnabled(enabled)
        }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
        referenceControls.addView(optionToggle("WIREFRAME", wireframeEnabled) { enabled ->
            wireframeEnabled = enabled
            Toast.makeText(this, "Wireframe rendering needs a mesh-edge renderer; this switch is not yet connected.", Toast.LENGTH_LONG).show()
        }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { leftMargin = dp(4); rightMargin = dp(4) })
        referenceControls.addView(optionToggle("GRID", gridEnabled) { enabled ->
            gridEnabled = enabled
            gridOverlayView?.visibility = if (enabled) View.VISIBLE else View.GONE
        }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { leftMargin = dp(4) })
        inspector.addView(referenceControls)

        rewardButton = actionButton("▶  WATCH AD • UNLOCK AURORA", true).apply {
            setOnClickListener { showRewardedAd() }
        }
        inspector.addView(rewardButton, LinearLayout.LayoutParams(-1, dp(42)).apply {
            topMargin = dp(8)
        })
        rewardButton = actionButton("▶  WATCH AD  •  SAVE SCREENSHOT", true).apply {
            setOnClickListener { showRewardedAd() }
        }
        inspector.addView(rewardButton, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(8) })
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
            background = rounded(if (primary) cyan else Color.rgb(239, 246, 252), 13, 0x220F172A)
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(10), dp(4), dp(10), dp(4))
            stateListAnimator = null
        }

    private fun initializeAds() {
        Thread {
            try {
                MobileAds.initialize(
                    this,
                    InitializationConfig.Builder(ADMOB_APP_ID).build()
                ) {
                    runOnUiThread {
                        adsInitialized = true
                        loadRewardedAd()
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    rewardButton.text = "ADS UNAVAILABLE"
                    rewardButton.isEnabled = false
                }
            }
        }.start()
    }

    private fun loadRewardedAd() {
        if (!adsInitialized || rewardedAd != null || isFinishing) return
        RewardedAd.load(
            AdRequest.Builder(rewardedAdUnitId).build(),
            object : AdLoadCallback<RewardedAd> {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    runOnUiThread {
                        if (!auroraUnlocked) rewardButton.text = "▶  WATCH AD • UNLOCK AURORA"
                        rewardButton.isEnabled = true
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    rewardedAd = null
                    runOnUiThread {
                        if (!auroraUnlocked) rewardButton.text = "RETRY AD • UNLOCK AURORA"
                        rewardButton.isEnabled = true
                    }
                }
            }
        )
    }

    private fun showRewardedAd() {
        if (auroraUnlocked) {
            Toast.makeText(this, "Aurora studio background is already unlocked.", Toast.LENGTH_SHORT).show()
            return
        }
        val ad = rewardedAd
        if (ad == null) {
            rewardButton.text = "LOADING REWARDED AD…"
            rewardButton.isEnabled = false
            loadRewardedAd()
            Toast.makeText(this, "The ad is not ready yet. Try again shortly.", Toast.LENGTH_SHORT).show()
            return
        }

        rewardedAd = null
        ad.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdDismissedFullScreenContent() {
                loadRewardedAd()
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                runOnUiThread {
                    Toast.makeText(this@MainActivity, "Ad could not be shown. Please try again.", Toast.LENGTH_LONG).show()
                }
                loadRewardedAd()
            }
        }
        ad.show(this) {
            runOnUiThread {
                auroraUnlocked = true
                backgroundPreset = 4
                studioButton.text = "☼  AURORA"
                rewardButton.text = "✓  AURORA UNLOCKED"
                rewardButton.isEnabled = false
                updateStudioLighting()
                Toast.makeText(this, "Reward earned! Aurora background unlocked.", Toast.LENGTH_LONG).show()
            }
        }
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
        viewer.view.setShadowingEnabled(shadowsEnabled)
        viewer.scene.setSkybox(makeSkybox(viewer))
        modelViewer = viewer
        // Let Filament's ModelViewer camera manipulator handle drag + pinch gestures.
        // Return its result instead of consuming every event unconditionally.
        surfaceView.setOnTouchListener { _, event: MotionEvent ->
            viewer.onTouchEvent(event)
        }
        if (!frameRunning) {
            frameRunning = true
            Choreographer.getInstance().postFrameCallback(this)
        }
        return viewer
    }

    private fun backgroundName(): String = when (backgroundPreset) {
        1 -> "DAYLIGHT"
        2 -> "MIDNIGHT"
        3 -> "SUNSET"
        4 -> "AURORA"
        else -> "STUDIO"
    }

    private fun makeSkybox(viewer: ModelViewer): Skybox {
        val color = when (backgroundPreset) {
            1 -> floatArrayOf(0.88f, 0.92f, 0.97f, 1f)
            2 -> floatArrayOf(0.035f, 0.045f, 0.075f, 1f)
            3 -> floatArrayOf(0.34f, 0.20f, 0.24f, 1f)
            4 -> floatArrayOf(0.10f, 0.34f, 0.42f, 1f)
            else -> floatArrayOf(0.72f, 0.82f, 0.94f, 1f)
        }
        return Skybox.Builder().color(color).build(viewer.engine)
    }

    private fun updateStudioLighting() {
        val viewer = modelViewer ?: return
        viewer.scene.skybox = makeSkybox(viewer)
        viewer.scene.indirectLight?.intensity = 30_000f * lightIntensity
    }

    private fun showOptionsMenu(anchor: View) {
        PopupMenu(this, anchor).apply {
            menu.add("Background: Studio").setOnMenuItemClickListener {
                backgroundPreset = 0; studioButton.text = "☼  STUDIO"; updateStudioLighting(); true
            }
            menu.add("Background: Daylight").setOnMenuItemClickListener {
                backgroundPreset = 1; studioButton.text = "☼  DAYLIGHT"; updateStudioLighting(); true
            }
            menu.add("Background: Midnight").setOnMenuItemClickListener {
                backgroundPreset = 2; studioButton.text = "☼  MIDNIGHT"; updateStudioLighting(); true
            }
            menu.add("Background: Sunset").setOnMenuItemClickListener {
                backgroundPreset = 3; studioButton.text = "☼  SUNSET"; updateStudioLighting(); true
            }
            if (auroraUnlocked) {
                menu.add("Background: Aurora").setOnMenuItemClickListener {
                    backgroundPreset = 4; studioButton.text = "☼  AURORA"; updateStudioLighting(); true
                }
            }
            menu.add("Reset view").setOnMenuItemClickListener { resetCamera(); true }
            show()
        }
    }


    private fun initializeAds() {
        // Debug builds use Google's official test unit. The live unit is only used by release builds.
        MobileAds.initialize(this) {
            loadRewardedAd()
        }
    }

    private fun rewardedAdUnitId(): String =
        if (BuildConfig.DEBUG) "ca-app-pub-3940256099942544/5224354917"
        else "ca-app-pub-7265515878614953/3720928471"

    private fun loadRewardedAd() {
        if (adLoading || isFinishing || isDestroyed) return
        adLoading = true
        RewardedAd.load(
            this,
            rewardedAdUnitId(),
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    adLoading = false
                    rewardedAd = ad
                    updateRewardButton()
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    adLoading = false
                    rewardedAd = null
                    updateRewardButton()
                }
            }
        )
    }

    private fun updateRewardButton() {
        if (!::rewardButton.isInitialized) return
        rewardButton.isEnabled = true
        rewardButton.alpha = 1f
        rewardButton.text = when {
            modelName == null -> "▶  OPEN A MODEL TO UNLOCK SCREENSHOT"
            rewardedAd != null -> "▶  WATCH AD  •  SAVE SCREENSHOT"
            adLoading -> "LOADING REWARDED AD…"
            else -> "↻  RELOAD REWARDED AD"
        }
    }

    private fun showRewardedAd() {
        if (modelName == null) {
            Toast.makeText(this, "Open a 3D model first.", Toast.LENGTH_SHORT).show()
            return
        }
        val ad = rewardedAd
        if (ad == null) {
            Toast.makeText(this, "Ad is not ready yet. Loading…", Toast.LENGTH_SHORT).show()
            loadRewardedAd()
            return
        }
        rewardedAd = null
        updateRewardButton()
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadRewardedAd()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Toast.makeText(this@MainActivity, "Ad could not be shown: ${error.message}", Toast.LENGTH_LONG).show()
                loadRewardedAd()
            }
        }
        ad.show(this) {
            Toast.makeText(this, "Reward earned! Saving screenshot…", Toast.LENGTH_SHORT).show()
            captureScreenshot()
        }
    }

    private fun captureScreenshot() {
        if (Build.VERSION.SDK_INT < 24) {
            Toast.makeText(this, "Screenshot needs Android 7 or newer", Toast.LENGTH_SHORT).show()
            return
        }
        val bitmap = Bitmap.createBitmap(surfaceView.width.coerceAtLeast(1), surfaceView.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        PixelCopy.request(surfaceView, bitmap, { result ->
            if (result != PixelCopy.SUCCESS) {
                bitmap.recycle()
                Toast.makeText(this, "Could not capture viewport", Toast.LENGTH_SHORT).show()
                return@request
            }
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "Quick3D-${System.currentTimeMillis()}.png")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Quick3D")
                }
                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create image")
                contentResolver.openOutputStream(uri)?.use { output ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                } ?: throw IllegalStateException("Could not save image")
                Toast.makeText(this, "Screenshot saved to Pictures/Quick3D", Toast.LENGTH_LONG).show()
            } catch (error: Exception) {
                Toast.makeText(this, error.message ?: "Screenshot failed", Toast.LENGTH_LONG).show()
            } finally {
                bitmap.recycle()
            }
        }, Handler(Looper.getMainLooper()))
    }

    private fun resetCamera() {
        modelScale = 1.0f
        rotationAngle = 0f
        modelViewer?.transformToUnitCube()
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
                if (extension.isBlank()) {
                    throw IllegalArgumentException("The selected file has no model extension.")
                }
                val supportedExtensions = setOf("gltf", "glb", "fbx", "obj", "dae", "stl", "ply", "3ds", "x", "blend", "off", "wrl", "x3d", "md2", "md3", "md5mesh", "bvh")
                if (extension !in supportedExtensions) throw IllegalArgumentException("Unsupported format: .$extension")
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
                        updateRewardButton()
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
                // Do not rewrite the model root transform every frame.
                // ModelViewer's camera manipulator owns orbit and pinch-to-zoom;
                // replacing the root matrix here can fight model framing and controls.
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
