package com.rhktech.obsmobile

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage

enum class SourceType(val label: String) {
    SCREEN_CAPTURE("Screen Capture"),
    IMAGE("Picture / Image"),
    VIDEO("Video / Media"),
    CAMERA("Facecam"),
    TEXT("Text Overlay"),
    AUDIO("Audio Input")
}

data class SourceItem(
    val name: String,
    val type: SourceType,
    val visible: Boolean = true,
    val mediaUri: Uri? = null,
    val textContent: String = ""
)

data class SceneItem(
    val name: String,
    val sources: List<SourceItem>
)

private val ObsBgDark = Color(0xFF1E1F22)
private val ObsPanelBg = Color(0xFF2B2D31)
private val ObsListBg = Color(0xFF141517)
private val ObsBorder = Color(0xFF35373C)
private val ObsAccentRed = Color(0xFFC93434)
private val ObsYouTubeRed = Color(0xFFFF0000)
private val ObsTextPrimary = Color(0xFFE6E6E6)
private val ObsTextMuted = Color(0xFF9E9EA8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = ObsBgDark)) {
                OBSMobileApp()
            }
        }
    }
}

@Composable
fun OBSMobileApp() {
    val context = LocalContext.current

    var scenes by remember {
        mutableStateOf(
            listOf(
                SceneItem(
                    name = "Scene 1 - Gameplay",
                    sources = listOf(
                        SourceItem("Display Capture", SourceType.SCREEN_CAPTURE),
                        SourceItem("Mic / Aux", SourceType.AUDIO)
                    )
                ),
                SceneItem(
                    name = "Scene 2 - Media",
                    sources = listOf()
                )
            )
        )
    }

    var selectedSceneIndex by remember { mutableIntStateOf(0) }
    var isStreaming by remember { mutableStateOf(StreamService.isStreaming) }
    var isRecording by remember { mutableStateOf(ScreenRecordService.isRecording) }
    var micVolume by remember { mutableFloatStateOf(0.85f) }
    var deviceVolume by remember { mutableFloatStateOf(0.75f) }

    var showAddSceneDialog by remember { mutableStateOf(false) }
    var showAddSourcePicker by remember { mutableStateOf(false) }
    var showAddTextDialog by remember { mutableStateOf(false) }
    var showStreamDialog by remember { mutableStateOf(false) }

    var rtmpServerUrl by remember { mutableStateOf("rtmp://a.rtmp.youtube.com/live2") }
    var streamKey by remember { mutableStateOf("") }
    var pendingMode by remember { mutableStateOf("") } // "RECORD" or "STREAM"

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Scenes/Sources, 1 = Audio Mixer

    fun addSourceToCurrentScene(item: SourceItem) {
        val updated = scenes.toMutableList()
        val sc = updated.getOrNull(selectedSceneIndex) ?: return
        updated[selectedSceneIndex] = sc.copy(sources = sc.sources + item)
        scenes = updated
    }

    // Image Picker Launcher
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            addSourceToCurrentScene(
                SourceItem(
                    name = "Picture ${System.currentTimeMillis() % 1000}",
                    type = SourceType.IMAGE,
                    mediaUri = uri
                )
            )
        }
    }

    // Video Picker Launcher
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            addSourceToCurrentScene(
                SourceItem(
                    name = "Video ${System.currentTimeMillis() % 1000}",
                    type = SourceType.VIDEO,
                    mediaUri = uri
                )
            )
        }
    }

    // Screen Capture Permission Launcher (routes cleanly to STREAM ONLY or RECORD ONLY)
    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            if (pendingMode == "STREAM") {
                val fullUrl = rtmpServerUrl.trimEnd('/') + "/" + streamKey.trim()
                val streamIntent = Intent(context, StreamService::class.java).apply {
                    action = StreamService.ACTION_START
                    putExtra(StreamService.EXTRA_RESULT_CODE, result.resultCode)
                    putExtra(StreamService.EXTRA_DATA, result.data)
                    putExtra(StreamService.EXTRA_RTMP_URL, fullUrl)
                }
                ContextCompat.startForegroundService(context, streamIntent)
                isStreaming = true
                Toast.makeText(context, "Live Stream started (no file saved)", Toast.LENGTH_SHORT).show()
            } else if (pendingMode == "RECORD") {
                val recIntent = Intent(context, ScreenRecordService::class.java).apply {
                    action = ScreenRecordService.ACTION_START
                    putExtra(ScreenRecordService.EXTRA_RESULT_CODE, result.resultCode)
                    putExtra(ScreenRecordService.EXTRA_DATA, result.data)
                }
                ContextCompat.startForegroundService(context, recIntent)
                isRecording = true
                Toast.makeText(context, "Recording started → Movies/OBSMobile", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Screen capture permission denied", Toast.LENGTH_SHORT).show()
        }
        pendingMode = ""
    }

    // Audio & Notification Permissions Launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val audioOk = perms[Manifest.permission.RECORD_AUDIO] == true
        if (audioOk) {
            val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projectionLauncher.launch(mpm.createScreenCaptureIntent())
        } else {
            pendingMode = ""
            Toast.makeText(context, "Microphone permission is required", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestCaptureFor(mode: String) {
        pendingMode = mode
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    fun toggleScreenRecording() {
        if (isRecording) {
            val stopIntent = Intent(context, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_STOP
            }
            context.startService(stopIntent)
            isRecording = false
            Toast.makeText(context, "Saved MP4 to Movies/OBSMobile", Toast.LENGTH_SHORT).show()
        } else {
            requestCaptureFor("RECORD")
        }
    }

    fun toggleLiveStream() {
        if (isStreaming) {
            val stopIntent = Intent(context, StreamService::class.java).apply {
                action = StreamService.ACTION_STOP
            }
            context.startService(stopIntent)
            isStreaming = false
            Toast.makeText(context, "Live Stream stopped", Toast.LENGTH_SHORT).show()
        } else {
            showStreamDialog = true
        }
    }

    val currentSources = scenes.getOrNull(selectedSceneIndex)?.sources.orEmpty()
    val activeVideoSource = currentSources.lastOrNull { it.visible && it.type == SourceType.VIDEO && it.mediaUri != null }
    val activeImageSource = currentSources.lastOrNull { it.visible && it.type == SourceType.IMAGE && it.mediaUri != null }
    val activeTextSource = currentSources.lastOrNull { it.visible && it.type == SourceType.TEXT && it.textContent.isNotBlank() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsBgDark)
            .padding(8.dp)
    ) {
        // Top Header with Subscribe Button for @rhk_tech
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsPanelBg, RoundedCornerShape(8.dp))
                .border(1.dp, ObsBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "OBS Mobile Studio",
                    color = ObsTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when {
                        isStreaming && isRecording -> "LIVE (RTMP) & REC (MP4)"
                        isStreaming -> "LIVE | Streaming only (No file)"
                        isRecording -> "REC | Saving to Movies/OBSMobile"
                        else -> "Ready | 1080p60"
                    },
                    color = if (isStreaming || isRecording) Color(0xFFFF6B6B) else ObsTextMuted,
                    fontSize = 11.sp
                )
            }

            Button(
                onClick = {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://youtube.com/@rhk_tech")
                    )
                    context.startActivity(intent)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ObsYouTubeRed),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Subscribe",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Subscribe @rhk_tech",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Live 16:9 Program Preview Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0D0E10))
                .border(
                    width = if (isRecording || isStreaming) 2.dp else 1.dp,
                    color = if (isRecording || isStreaming) ObsAccentRed else ObsBorder,
                    shape = RoundedCornerShape(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                activeVideoSource != null -> {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(activeVideoSource.mediaUri)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                            }
                        },
                        update = { view ->
                            if (view.tag != activeVideoSource.mediaUri) {
                                view.tag = activeVideoSource.mediaUri
                                view.setVideoURI(activeVideoSource.mediaUri)
                                view.start()
                            }
                        }
                    )
                }
                activeImageSource != null -> {
                    AsyncImage(
                        model = activeImageSource.mediaUri,
                        contentDescription = activeImageSource.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                else -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = null,
                            tint = if (isRecording || isStreaming) ObsAccentRed else ObsTextMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = scenes.getOrNull(selectedSceneIndex)?.name ?: "No Scene",
                            color = ObsTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tap + in Sources to add Picture / Video / Screen",
                            color = ObsTextMuted,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            if (activeTextSource != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp)
                        .background(Color(0xAA000000), RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = activeTextSource.textContent,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick Add Media Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickSourceButton("Picture", Icons.Default.Image, Modifier.weight(1f)) {
                imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            QuickSourceButton("Video", Icons.Default.Movie, Modifier.weight(1f)) {
                videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            }
            QuickSourceButton("Text", Icons.Default.Title, Modifier.weight(1f)) {
                showAddTextDialog = true
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Dock Switcher Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TabChip("Scenes & Sources", activeTab == 0, Modifier.weight(1f)) { activeTab = 0 }
            TabChip("Audio Mixer", activeTab == 1, Modifier.weight(1f)) { activeTab = 1 }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Middle Panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (activeTab == 0) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Scenes Dock
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(ObsPanelBg, RoundedCornerShape(8.dp))
                            .border(1.dp, ObsBorder, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Scenes", color = ObsTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            IconButton(
                                onClick = { showAddSceneDialog = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add Scene", tint = ObsTextPrimary)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsListBg, RoundedCornerShape(6.dp))
                                .padding(4.dp)
                        ) {
                            itemsIndexed(scenes) { index, scene ->
                                val selected = index == selectedSceneIndex
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (selected) Color(0xFF3E424B) else Color.Transparent)
                                        .clickable { selectedSceneIndex = index }
                                        .padding(horizontal = 8.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = scene.name,
                                        color = if (selected) Color.White else ObsTextMuted,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    // Sources Dock
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(ObsPanelBg, RoundedCornerShape(8.dp))
                            .border(1.dp, ObsBorder, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sources", color = ObsTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            IconButton(
                                onClick = { showAddSourcePicker = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add Source", tint = ObsTextPrimary)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsListBg, RoundedCornerShape(6.dp))
                                .padding(4.dp)
                        ) {
                            itemsIndexed(currentSources) { sIdx, source ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = source.name,
                                            color = if (source.visible) ObsTextPrimary else ObsTextMuted,
                                            fontSize = 12.sp
                                        )
                                        Text(text = source.type.label, color = ObsTextMuted, fontSize = 10.sp)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            imageVector = if (source.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Toggle Visibility",
                                            tint = if (source.visible) ObsTextPrimary else ObsTextMuted,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable {
                                                    val updated = scenes.toMutableList()
                                                    val sc = updated[selectedSceneIndex]
                                                    val newSources = sc.sources.toMutableList()
                                                    newSources[sIdx] = source.copy(visible = !source.visible)
                                                    updated[selectedSceneIndex] = sc.copy(sources = newSources)
                                                    scenes = updated
                                                }
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete Source",
                                            tint = Color(0xFFFF6B6B),
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable {
                                                    val updated = scenes.toMutableList()
                                                    val sc = updated[selectedSceneIndex]
                                                    val newSources = sc.sources.toMutableList()
                                                    newSources.removeAt(sIdx)
                                                    updated[selectedSceneIndex] = sc.copy(sources = newSources)
                                                    scenes = updated
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Audio Mixer Dock
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsPanelBg, RoundedCornerShape(8.dp))
                        .border(1.dp, ObsBorder, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Audio Mixer", color = ObsTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    MixerChannel("Mic / Aux", micVolume) { micVolume = it }
                    MixerChannel("Device Audio", deviceVolume) { deviceVolume = it }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Controls Dock: COMPLETELY SEPARATE Start Stream (RTMP only) vs Start Rec (MP4 save only)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsPanelBg, RoundedCornerShape(8.dp))
                .border(1.dp, ObsBorder, RoundedCornerShape(8.dp))
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { toggleLiveStream() },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isStreaming) ObsAccentRed else Color(0xFF35373C)
                ),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = if (isStreaming) "Stop Stream" else "Start Stream",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Button(
                onClick = { toggleScreenRecording() },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) ObsAccentRed else Color(0xFF35373C)
                ),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = if (isRecording) "Stop Rec" else "Start Rec",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    // RTMP Live Stream Setup Dialog (Stream ONLY — does NOT save MP4)
    if (showStreamDialog) {
        AlertDialog(
            onDismissRequest = { showStreamDialog = false },
            title = { Text("Start Live Stream (RTMP)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Only streams live over the internet. No video file will be saved.",
                        fontSize = 12.sp,
                        color = ObsTextMuted
                    )
                    OutlinedTextField(
                        value = rtmpServerUrl,
                        onValueChange = { rtmpServerUrl = it },
                        label = { Text("RTMP Server URL") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = streamKey,
                        onValueChange = { streamKey = it },
                        label = { Text("Stream Key") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (rtmpServerUrl.isNotBlank() && streamKey.isNotBlank()) {
                        showStreamDialog = false
                        requestCaptureFor("STREAM")
                    } else {
                        Toast.makeText(context, "Enter RTMP URL and Stream Key", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Go Live") }
            },
            dismissButton = {
                TextButton(onClick = { showStreamDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Add Scene Dialog
    if (showAddSceneDialog) {
        var name by remember { mutableStateOf("Scene ${scenes.size + 1}") }
        AlertDialog(
            onDismissRequest = { showAddSceneDialog = false },
            title = { Text("Add Scene") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Scene Name") }) },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        scenes = scenes + SceneItem(name.trim(), emptyList())
                        selectedSceneIndex = scenes.lastIndex
                    }
                    showAddSceneDialog = false
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddSceneDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Add Source Type Picker Dialog
    if (showAddSourcePicker) {
        AlertDialog(
            onDismissRequest = { showAddSourcePicker = false },
            title = { Text("Add Source") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourcePickerOption("Screen Capture") {
                        showAddSourcePicker = false
                        addSourceToCurrentScene(SourceItem("Display Capture", SourceType.SCREEN_CAPTURE))
                    }
                    SourcePickerOption("Picture / Image (From Gallery)") {
                        showAddSourcePicker = false
                        imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    SourcePickerOption("Video / Media (Play on Canvas)") {
                        showAddSourcePicker = false
                        videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                    SourcePickerOption("Text Overlay") {
                        showAddSourcePicker = false
                        showAddTextDialog = true
                    }
                    SourcePickerOption("Audio Input (Mic)") {
                        showAddSourcePicker = false
                        addSourceToCurrentScene(SourceItem("Mic / Aux", SourceType.AUDIO))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAddSourcePicker = false }) { Text("Close") }
            }
        )
    }

    // Add Text Overlay Dialog
    if (showAddTextDialog) {
        var text by remember { mutableStateOf("LIVE NOW @rhk_tech") }
        AlertDialog(
            onDismissRequest = { showAddTextDialog = false },
            title = { Text("Add Text Overlay") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Overlay Text") }) },
            confirmButton = {
                TextButton(onClick = {
                    if (text.isNotBlank()) {
                        addSourceToCurrentScene(SourceItem("Text: ${text.take(12)}", SourceType.TEXT, textContent = text))
                    }
                    showAddTextDialog = false
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTextDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuickSourceButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = ObsPanelBg),
        shape = RoundedCornerShape(6.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = ObsTextPrimary, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, color = ObsTextPrimary, fontSize = 11.sp)
    }
}

@Composable
private fun SourcePickerOption(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(ObsPanelBg)
            .border(1.dp, ObsBorder, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, color = ObsTextPrimary, fontSize = 13.sp)
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Color(0xFF3E424B) else ObsPanelBg)
            .border(1.dp, ObsBorder, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else ObsTextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun MixerChannel(title: String, volume: Float, onVolumeChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = ObsTextPrimary, fontSize = 12.sp)
            Text("${(volume * 100).toInt()}%", color = ObsTextMuted, fontSize = 12.sp)
        }
        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            valueRange = 0f..1f
        )
    }
}
