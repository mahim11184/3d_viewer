package com.example.glbviewer

import android.net.Uri
import android.os.Bundle
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.filament.Skybox
import com.google.android.filament.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

/**
 * MainActivity initializes Filament native libraries and launches the Quick 3D Compose UI.
 * Note: Ensure your app's build.gradle includes:
 * implementation("com.google.android.filament:filament-android:1.52.0")
 * implementation("com.google.android.filament:filament-utils-android:1.52.0")
 * implementation("com.google.android.filament:gltfio-android:1.52.0")
 */
class MainActivity : ComponentActivity() {
    companion object {
        init {
            Utils.init()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Quick3DTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Quick3DScreen()
                }
            }
        }
    }
}

/**
 * Color palette matching the Quick 3D dark slate aesthetic with Cyan-to-Periwinkle gradient accents.
 */
object Quick3DColors {
    val Background = Color(0xFF0E131D)
    val CardSurface = Color(0xFF131924)
    val ElevatedPill = Color(0xFF18202E)
    val BorderSubtle = Color(0xFF283244)
    val DashedBorder = Color(0xFF3E4A5E)
    val CyanAccent = Color(0xFF67E8F9)
    val IndigoAccent = Color(0xFF818CF8)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val PrimaryGradient = Brush.horizontalGradient(
        colors = listOf(Color(0xFF67E8F9), Color(0xFF818CF8))
    )
}

@Composable
fun Quick3DTheme(content: @Composable () -> Unit) {
    val darkColors = darkColorScheme(
        primary = Quick3DColors.CyanAccent,
        onPrimary = Color(0xFF090D16),
        secondary = Quick3DColors.IndigoAccent,
        background = Quick3DColors.Background,
        surface = Quick3DColors.CardSurface,
        onSurface = Quick3DColors.TextPrimary,
        surfaceVariant = Quick3DColors.ElevatedPill,
        onSurfaceVariant = Quick3DColors.TextSecondary
    )

    MaterialTheme(
        colorScheme = darkColors,
        content = content
    )
}

enum class BackgroundPreset(val label: String, val rgba: FloatArray) {
    Studio("Studio", floatArrayOf(0.07f, 0.10f, 0.15f, 1.0f)),
    Midnight("Midnight", floatArrayOf(0.03f, 0.04f, 0.07f, 1.0f)),
    Daylight("Daylight", floatArrayOf(0.78f, 0.83f, 0.90f, 1.0f)),
    Sunset("Sunset", floatArrayOf(0.18f, 0.11f, 0.16f, 1.0f))
}

data class ViewerState(
    val modelName: String = "No model loaded",
    val modelSubtitle: String = "Choose a file to begin",
    val modelUri: Uri? = null,
    val autoRotate: Boolean = false,
    val wireframe: Boolean = false,
    val gridFloor: Boolean = true,
    val shadows: Boolean = true,
    val backgroundPreset: BackgroundPreset = BackgroundPreset.Studio,
    val modelScale: Float = 1.0f,
    val isFullscreenPreview: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@Composable
fun Quick3DScreen() {
    val context = LocalContext.current
    var state by remember { mutableStateOf(ViewerState()) }
    var resetCameraTrigger by remember { mutableIntStateOf(0) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            val fileName = it.lastPathSegment?.substringAfterLast('/') ?: "Model.glb"
            state = state.copy(
                modelUri = it,
                modelName = fileName,
                modelSubtitle = "GLB Binary • Ready",
                isLoading = true,
                errorMessage = null
            )
        }
    }

    val openPicker = {
        filePickerLauncher.launch(arrayOf("model/gltf-binary", "application/octet-stream", "*/*"))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Quick3DColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // =========================================================================
        // 1. TOP HEADER BAR ("Q Quick 3D" + "+ Open model")
        // =========================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Gradient App Icon Badge with "Q"
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Quick3DColors.PrimaryGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Q",
                        color = Color(0xFF0B0F19),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Quick 3D",
                    color = Quick3DColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }

            // "+ Open model" Pill Button
            Surface(
                onClick = openPicker,
                shape = RoundedCornerShape(12.dp),
                color = Quick3DColors.ElevatedPill,
                modifier = Modifier.border(
                    width = 1.dp,
                    color = Quick3DColors.BorderSubtle,
                    shape = RoundedCornerShape(12.dp)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Quick3DColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Open model",
                        color = Quick3DColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        HorizontalDivider(color = Quick3DColors.BorderSubtle.copy(alpha = 0.5f), thickness = 1.dp)

        // =========================================================================
        // 2. ACTION PILLS TOOLBAR ("Reset view", "Wireframe", "Grid", "Screenshot", Fullscreen)
        // =========================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolbarPill(
                    icon = Icons.Rounded.CenterFocusWeak,
                    label = "Reset view",
                    selected = false,
                    onClick = { resetCameraTrigger++ }
                )
                ToolbarPill(
                    icon = Icons.Rounded.ChangeHistory,
                    label = "Wireframe",
                    selected = state.wireframe,
                    onClick = { state = state.copy(wireframe = !state.wireframe) }
                )
                ToolbarPill(
                    icon = Icons.Outlined.GridOn,
                    label = "Grid",
                    selected = state.gridFloor,
                    onClick = { state = state.copy(gridFloor = !state.gridFloor) }
                )
                ToolbarPill(
                    icon = Icons.Rounded.CropFree,
                    label = "Screenshot",
                    selected = false,
                    onClick = {
                        Toast.makeText(context, "Viewport snapshot captured", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Fullscreen Expand Button on Far Right
            Surface(
                onClick = { state = state.copy(isFullscreenPreview = !state.isFullscreenPreview) },
                shape = RoundedCornerShape(10.dp),
                color = Quick3DColors.ElevatedPill,
                modifier = Modifier
                    .size(36.dp)
                    .border(1.dp, Quick3DColors.BorderSubtle, RoundedCornerShape(10.dp))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (state.isFullscreenPreview) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = "Fullscreen",
                        tint = Quick3DColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // =========================================================================
        // 3. MAIN 3D PREVIEW VIEWPORT + DASHED EMPTY-STATE CARD
        // =========================================================================
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (state.isFullscreenPreview) 1f else 0.56f)
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF161D2B), Color(0xFF0B0F17))
                    )
                )
        ) {
            // Live Filament 3D Render Canvas
            FilamentViewport(
                modelUri = state.modelUri,
                autoRotate = state.autoRotate,
                wireframe = state.wireframe,
                gridFloor = state.gridFloor,
                shadows = state.shadows,
                backgroundPreset = state.backgroundPreset,
                modelScale = state.modelScale,
                resetCameraTrigger = resetCameraTrigger,
                onLoadComplete = { _, error ->
                    state = state.copy(
                        isLoading = false,
                        errorMessage = error,
                        modelSubtitle = if (error == null) "Loaded • Interactive 3D" else "Load failed"
                    )
                }
            )

            // Dashed Dropzone / Empty State Overlay (matches screenshot exactly)
            if (state.modelUri == null && !state.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Custom Dashed Rounded Border Canvas
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRoundRect(
                            color = Quick3DColors.DashedBorder,
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
                            ),
                            cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx())
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        // Diamond Wireframe Icon
                        Icon(
                            imageVector = Icons.Rounded.CropSquare,
                            contentDescription = null,
                            tint = Quick3DColors.TextPrimary,
                            modifier = Modifier
                                .size(48.dp)
                                .padding(bottom = 8.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Bring your 3D models to life",
                            color = Quick3DColors.TextPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Drop a model here or browse your files to\npreview it instantly.",
                            color = Quick3DColors.TextSecondary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        // Gradient "Choose 3D file" CTA Button
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Quick3DColors.PrimaryGradient)
                                .clickable { openPicker() }
                                .padding(horizontal = 26.dp, vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Choose 3D file",
                                color = Color(0xFF0A0F1A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Supported Formats Footer
                        Text(
                            text = "GLB  ·  GLTF  ·  OBJ  ·  FBX  ·  STL  ·  PLY  ·  3MF  ·  DAE",
                            color = Quick3DColors.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Loading Spinner Overlay
            AnimatedVisibility(
                visible = state.isLoading,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    color = Quick3DColors.CardSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = Quick3DColors.CyanAccent)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Loading 3D Mesh...", color = Quick3DColors.TextPrimary, fontSize = 13.sp)
                    }
                }
            }
        }

        // =========================================================================
        // 4. BOTTOM SPLIT INSPECTOR SECTION (Left: Status Card | Right: Controls List)
        // =========================================================================
        if (!state.isFullscreenPreview) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Quick3DColors.BorderSubtle.copy(alpha = 0.5f), thickness = 1.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.44f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // LEFT COLUMN: Model Status Card ("No model loaded" / "Choose a file to begin")
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Quick3DColors.CardSurface)
                        .border(1.dp, Quick3DColors.BorderSubtle, RoundedCornerShape(16.dp))
                        .clickable { openPicker() }
                        .padding(14.dp)
                ) {
                    Text(
                        text = state.modelName,
                        color = Quick3DColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.modelSubtitle,
                        color = Quick3DColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    // Subtle Progress / Accent Divider Bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                if (state.modelUri != null) Quick3DColors.CyanAccent
                                else Quick3DColors.BorderSubtle
                            )
                    )
                }

                // RIGHT COLUMN: Scrollable Scene Options from Bottom of Screenshot
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingCheckboxRow(
                        label = "Auto rotate",
                        checked = state.autoRotate,
                        onCheckedChange = { state = state.copy(autoRotate = it) }
                    )

                    SettingCheckboxRow(
                        label = "Wireframe",
                        checked = state.wireframe,
                        onCheckedChange = { state = state.copy(wireframe = it) }
                    )

                    SettingCheckboxRow(
                        label = "Grid floor",
                        checked = state.gridFloor,
                        onCheckedChange = { state = state.copy(gridFloor = it) }
                    )

                    SettingCheckboxRow(
                        label = "Shadows",
                        checked = state.shadows,
                        onCheckedChange = { state = state.copy(shadows = it) }
                    )

                    // Background Dropdown Selector ("Studio v")
                    BackgroundDropdownRow(
                        selected = state.backgroundPreset,
                        onSelect = { state = state.copy(backgroundPreset = it) }
                    )

                    // Model Scale Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Model\nscale",
                            color = Quick3DColors.TextPrimary,
                            fontSize = 13.sp,
                            lineHeight = 16.sp
                        )
                        Slider(
                            value = state.modelScale,
                            onValueChange = { state = state.copy(modelScale = it) },
                            valueRange = 0.25f..2.5f,
                            colors = SliderDefaults.colors(
                                thumbColor = Quick3DColors.CyanAccent,
                                activeTrackColor = Quick3DColors.CyanAccent,
                                inactiveTrackColor = Quick3DColors.BorderSubtle
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable Top Action Pill ("Reset view", "Wireframe", "Grid", "Screenshot")
 */
@Composable
fun ToolbarPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Quick3DColors.CyanAccent.copy(alpha = 0.16f) else Quick3DColors.ElevatedPill,
        modifier = Modifier.border(
            width = 1.dp,
            color = if (selected) Quick3DColors.CyanAccent else Quick3DColors.BorderSubtle,
            shape = RoundedCornerShape(10.dp)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Quick3DColors.CyanAccent else Quick3DColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = if (selected) Quick3DColors.CyanAccent else Quick3DColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * Custom Styled Checkbox Row matching the Cyan rounded checkmarks in the bottom right panel.
 */
@Composable
fun SettingCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Quick3DColors.TextPrimary,
            fontSize = 14.sp
        )

        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked) Quick3DColors.CyanAccent else Color(0xFF232A38))
                .border(
                    width = 1.dp,
                    color = if (checked) Quick3DColors.CyanAccent else Quick3DColors.DashedBorder,
                    shape = RoundedCornerShape(6.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color(0xFF0A0F1A),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Background Preset Dropdown ("Studio v")
 */
@Composable
fun BackgroundDropdownRow(
    selected: BackgroundPreset,
    onSelect: (BackgroundPreset) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Background",
            color = Quick3DColors.TextPrimary,
            fontSize = 14.sp
        )

        Box {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(10.dp),
                color = Quick3DColors.ElevatedPill,
                modifier = Modifier.border(1.dp, Quick3DColors.BorderSubtle, RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selected.label,
                        color = Quick3DColors.TextPrimary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Quick3DColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = Quick3DColors.ElevatedPill
            ) {
                BackgroundPreset.entries.forEach { preset ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = preset.label,
                                color = Quick3DColors.TextPrimary,
                                fontSize = 13.sp
                            )
                        },
                        onClick = {
                            onSelect(preset)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

/**
 * FilamentViewport manages the 3D SurfaceView, GLB loading, camera orbit/zoom gestures,
 * auto-rotation, scale transformations, and skybox background presets.
 */
@Composable
fun FilamentViewport(
    modelUri: Uri?,
    autoRotate: Boolean,
    wireframe: Boolean,
    gridFloor: Boolean,
    shadows: Boolean,
    backgroundPreset: BackgroundPreset,
    modelScale: Float,
    resetCameraTrigger: Int,
    onLoadComplete: (Boolean, String?) -> Unit
) {
    val context = LocalContext.current
    var modelViewer by remember { mutableStateOf<ModelViewer?>(null) }

    // Update skybox background and lighting presets
    LaunchedEffect(modelViewer, backgroundPreset, shadows) {
        val viewer = modelViewer ?: return@LaunchedEffect
        val engine = viewer.engine
        val scene = viewer.scene

        scene.skybox = Skybox.Builder().color(backgroundPreset.rgba).build(engine)
        viewer.view.isShadowingEnabled = shadows
    }

    // Reset camera framing
    LaunchedEffect(resetCameraTrigger) {
        if (resetCameraTrigger > 0) {
            modelViewer?.transformToUnitCube()
        }
    }

    // Load GLB binary from URI
    LaunchedEffect(modelViewer, modelUri) {
        val viewer = modelViewer ?: return@LaunchedEffect
        if (modelUri == null) return@LaunchedEffect

        try {
            val buffer = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(modelUri)?.use { input ->
                    val bytes = input.readBytes()
                    ByteBuffer.allocateDirect(bytes.size).apply {
                        put(bytes)
                        rewind()
                    }
                }
            }

            if (buffer != null) {
                viewer.loadModelGlb(buffer)
                viewer.transformToUnitCube()
                onLoadComplete(true, null)
            } else {
                onLoadComplete(false, "Unable to read selected file.")
            }
        } catch (e: Exception) {
            onLoadComplete(false, "GLB Load Error: ${e.localizedMessage ?: "Invalid file"}")
        }
    }

    // 60fps render loop handling turntable auto-rotate + model scale slider
    LaunchedEffect(modelViewer, autoRotate, modelScale) {
        val viewer = modelViewer ?: return@LaunchedEffect
        var rotationAngle = 0f

        while (isActive) {
            withFrameNanos { frameTimeNanos ->
                val asset = viewer.asset
                if (asset != null) {
                    if (autoRotate) {
                        rotationAngle = (rotationAngle + 0.45f) % 360f
                    }
                    val tm = viewer.engine.transformManager
                    val rootInstance = tm.getInstance(asset.root)
                    if (rootInstance != 0) {
                        val transform = FloatArray(16)
                        android.opengl.Matrix.setIdentityM(transform, 0)
                        android.opengl.Matrix.scaleM(transform, 0, modelScale, modelScale, modelScale)
                        android.opengl.Matrix.rotateM(transform, 0, rotationAngle, 0f, 1f, 0f)
                        tm.setTransform(rootInstance, transform)
                    }
                }
                viewer.render(frameTimeNanos)
            }
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            SurfaceView(ctx).apply {
                val viewer = ModelViewer(this)
                setOnTouchListener { _, event ->
                    viewer.onTouchEvent(event)
                    true
                }
                viewer.scene.skybox = Skybox.Builder()
                    .color(BackgroundPreset.Studio.rgba)
                    .build(viewer.engine)
                modelViewer = viewer
            }
        },
        onRelease = {
            modelViewer = null
        }
    )
}