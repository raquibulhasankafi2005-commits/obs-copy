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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OBSMobileApp() {
    val context = LocalContext.current

    var scenes by remember {
        mutableStateOf(
            listOf(
                SceneItem(
                    name = "Scene 1 - Gameplay",
                    sources = listOf(SourceItem("Mic / Aux", SourceType.AUDIO))
                ),
                SceneItem(
                    name = "Scene 2 - Media",
                    sources = emptyList()
                )
            )
        )
    }

    var selectedSceneIndex by remember { mutableIntStateOf(0) }
    var activeTab by remember { mutableIntStateOf(0) }

    var isStreaming by remember { mutableStateOf(StreamService.isStreaming) }
    var isRecording by remember { mutableStateOf(ScreenRecordService.isRecording) }

    // Saved Screen Capture permission token (granted immediately when selecting Screen Capture source)
    var savedProjResultCode by remember { mutableStateOf<Int?>(null) }
    var savedProjData by remember { mutableStateOf<Intent?>(null) }
    var pendingAction by remember { mutableStateOf("") } // "ADD_SOURCE", "STREAM", "RECORD"

    // Settings state
    var showSettings by remember { mutableStateOf(false) }
    var showStreamDialog by remember { mutableStateOf(false) }
    var showAddSceneDialog by remember { mutableStateOf(false) }
    var showAddSourcePicker by remember { mutableStateOf(false) }
    var showAddTextDialog by remember { mutableStateOf(false) }

    var rtmpServerUrl by remember { mutableStateOf("rtmp://a.rtmp.youtube.com/live2") }
    var streamKey by remember { mutableStateOf("") }
    var videoBitrateKbps by remember { mutableStateOf("2500") }
    var fps by remember { mutableIntStateOf(60) }
    var outputFormat by remember { mutableStateOf("MP4") }
    var sampleRate by remember { mutableStateOf("48000 Hz") }
    var keyframeSec by remember { mutableStateOf("2s") }
    var micVolume by remember { mutableFloatStateOf(0.85f) }
    var deviceVolume by remember { mutableFloatStateOf(0.75f) }

    fun addSource(item: SourceItem) {
        val updated = scenes.toMutableList()
        val sc = updated.getOrNull(selectedSceneIndex) ?: return
        updated[selectedSceneIndex] = sc.copy(sources = sc.sources + item)
        scenes = updated
    }

    fun hasVisibleScreenSource(): Boolean {
        return scenes.getOrNull(selectedSceneIndex)?.sources
            ?.any { it.visible && it.type == SourceType.SCREEN_CAPTURE } == true
    }

    fun startMediaLive(url: String) {
        ContextCompat.startForegroundService(
            context,
            Intent(context, StreamService::class.java).apply {
                action = StreamService.ACTION_START
                putExtra(StreamService.EXTRA_URL, url)
                putExtra(StreamService.EXTRA_USE_SCREEN, false)
                putExtra(StreamService.EXTRA_BITRATE, (videoBitrateKbps.toIntOrNull() ?: 2500) * 1000)
                putExtra(StreamService.EXTRA_FPS, fps)
            }
        )
        isStreaming = true
        Toast.makeText(context, "Live started (Media / Canvas mode — no screen capture)", Toast.LENGTH_SHORT).show()
    }

    fun startScreenLive(url: String, code: Int, data: Intent) {
        ContextCompat.startForegroundService(
            context,
            Intent(context, StreamService::class.java).apply {
                action = StreamService.ACTION_START
                putExtra(StreamService.EXTRA_URL, url)
                putExtra(StreamService.EXTRA_USE_SCREEN, true)
                putExtra(StreamService.EXTRA_CODE, code)
                putExtra(StreamService.EXTRA_DATA, data)
                putExtra(StreamService.EXTRA_BITRATE, (videoBitrateKbps.toIntOrNull() ?: 2500) * 1000)
                putExtra(StreamService.EXTRA_FPS, fps)
            }
        )
        isStreaming = true
        Toast.makeText(context, "Screen Live started (RTMP)", Toast.LENGTH_SHORT).show()
    }

    fun startLocalRecording(code: Int, data: Intent) {
        ContextCompat.startForegroundService(
            context,
            Intent(context, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_START
                putExtra(ScreenRecordService.EXTRA_CODE, code)
                putExtra(ScreenRecordService.EXTRA_DATA, data)
                putExtra(ScreenRecordService.EXTRA_BITRATE, (videoBitrateKbps.toIntOrNull() ?: 6000) * 1000)
                putExtra(ScreenRecordService.EXTRA_FPS, fps)
            }
        )
        isRecording = true
        Toast.makeText(context, "Recording started → Movies/OBSMobile", Toast.LENGTH_SHORT).show()
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) addSource(SourceItem("Picture ${System.currentTimeMillis() % 1000}", SourceType.IMAGE, mediaUri = uri))
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) addSource(SourceItem("Video ${System.currentTimeMillis() % 1000}", SourceType.VIDEO, mediaUri = uri))
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            savedProjResultCode = result.resultCode
            savedProjData = result.data

            when (pendingAction) {
                "ADD_SOURCE" -> {
                    addSource(SourceItem("Display Capture", SourceType.SCREEN_CAPTURE))
                    Toast.makeText(context, "Screen Capture added & ready!", Toast.LENGTH_SHORT).show()
                }
                "STREAM" -> {
                    val fullUrl = rtmpServerUrl.trimEnd('/') + "/" + streamKey.trim()
                    startScreenLive(fullUrl, result.resultCode, result.data!!)
                }
                "RECORD" -> {
                    startLocalRecording(result.resultCode, result.data!!)
                }
            }
        } else {
            Toast.makeText(context, "Screen capture permission not granted", Toast.LENGTH_SHORT).show()
        }
        pendingAction = ""
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    fun requestScreenPermission(actionAfter: String) {
        pendingAction = actionAfter
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permLauncher.launch(perms.toTypedArray())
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
        // Header with Settings + Subscribe @rhk_tech
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsPanelBg, RoundedCornerShape(8.dp))
                .border(1.dp, ObsBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("OBS Mobile Studio", color = ObsTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = when {
                        isStreaming && isRecording -> "LIVE & REC | 1080p$fps"
                        isStreaming -> StreamService.statusText
                        isRecording -> "REC | Movies/OBSMobile"
                        else -> "Ready | 1080p$fps"
                    },
                    color = if (isStreaming || isRecording) Color(0xFFFF6B6B) else ObsTextMuted,
                    fontSize = 11.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { showSettings = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = ObsTextPrimary)
                }
                Button(
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://youtube.com/@rhk_tech")))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ObsYouTubeRed),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Subscribe @rhk_tech", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // 16:9 Program Preview Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0D0E10))
                .border(
                    width = if (isStreaming || isRecording) 2.dp else 1.dp,
                    color = if (isStreaming || isRecording) ObsAccentRed else ObsBorder,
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
                                val mc = MediaController(ctx)
                                mc.setAnchorView(this)
                                setMediaController(mc)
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
                            tint = if (hasVisibleScreenSource()) Color(0xFF4CAF50) else ObsTextMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (hasVisibleScreenSource()) "Display Capture Ready" else (scenes.getOrNull(selectedSceneIndex)?.name ?: "No Scene"),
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
                    Text(activeTextSource.textContent, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Quick Add Bar
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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

        Spacer(Modifier.height(8.dp))

        // Tabs
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TabChip("Scenes & Sources", activeTab == 0, Modifier.weight(1f)) { activeTab = 0 }
            TabChip("Audio Mixer", activeTab == 1, Modifier.weight(1f)) { activeTab = 1 }
        }

        Spacer(Modifier.height(8.dp))

        // Middle Panels
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (activeTab == 0) {
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Scenes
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
                            IconButton(onClick = { showAddSceneDialog = true }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Add, contentDescription = "Add Scene", tint = ObsTextPrimary)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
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
                                    Text(scene.name, color = if (selected) Color.White else ObsTextMuted, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Sources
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
                            IconButton(onClick = { showAddSourcePicker = true }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Add, contentDescription = "Add Source", tint = ObsTextPrimary)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsListBg, RoundedCornerShape(6.dp))
                                .padding(4.dp)
                        ) {
                            itemsIndexed(currentSources) { sIdx, source ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(source.name, color = if (source.visible) ObsTextPrimary else ObsTextMuted, fontSize = 12.sp)
                                        Text(source.type.label, color = ObsTextMuted, fontSize = 10.sp)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            imageVector = if (source.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Toggle",
                                            tint = if (source.visible) ObsTextPrimary else ObsTextMuted,
                                            modifier = Modifier.size(18.dp).clickable {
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
                                            contentDescription = "Delete",
                                            tint = Color(0xFFFF6B6B),
                                            modifier = Modifier.size(18.dp).clickable {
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

        Spacer(Modifier.height(8.dp))

        // Bottom Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsPanelBg, RoundedCornerShape(8.dp))
                .border(1.dp, ObsBorder, RoundedCornerShape(8.dp))
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    if (isStreaming) {
                        context.startService(Intent(context, StreamService::class.java).apply { action = StreamService.ACTION_STOP })
                        isStreaming = false
                    } else {
                        showStreamDialog = true
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (isStreaming) ObsAccentRed else Color(0xFF35373C)),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(if (isStreaming) "Stop Stream" else "Start Stream", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = {
                    if (isRecording) {
                        context.startService(Intent(context, ScreenRecordService::class.java).apply { action = ScreenRecordService.ACTION_STOP })
                        isRecording = false
                        Toast.makeText(context, "Saved to Movies/OBSMobile", Toast.LENGTH_SHORT).show()
                    } else {
                        val code = savedProjResultCode
                        val data = savedProjData
                        if (code != null && data != null) {
                            startLocalRecording(code, data)
                        } else {
                            requestScreenPermission("RECORD")
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (isRecording) ObsAccentRed else Color(0xFF35373C)),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(if (isRecording) "Stop Rec" else "Start Rec", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    // Go Live Dialog (Auto-uses Media/Canvas Live when no Screen Capture source is active!)
    if (showStreamDialog) {
        val screenSelected = hasVisibleScreenSource()
        AlertDialog(
            onDismissRequest = { showStreamDialog = false },
            title = { Text(if (screenSelected) "Go Live (Screen Capture)" else "Go Live (Media / Canvas)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (screenSelected)
                            "Active scene has Display Capture — will stream your screen via RTMP."
                        else
                            "No Display Capture in this scene — will stream your Video / Picture / Text directly without asking for Screen Capture permission.",
                        fontSize = 12.sp,
                        color = ObsTextMuted
                    )
                    OutlinedTextField(value = rtmpServerUrl, onValueChange = { rtmpServerUrl = it }, label = { Text("RTMP Server URL") }, singleLine = true)
                    OutlinedTextField(value = streamKey, onValueChange = { streamKey = it }, label = { Text("Stream Key") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val fullUrl = if (streamKey.isBlank()) rtmpServerUrl.trim() else rtmpServerUrl.trimEnd('/') + "/" + streamKey.trim()
                    showStreamDialog = false
                    if (screenSelected) {
                        val code = savedProjResultCode
                        val data = savedProjData
                        if (code != null && data != null) {
                            startScreenLive(fullUrl, code, data)
                        } else {
                            requestScreenPermission("STREAM")
                        }
                    } else {
                        startMediaLive(fullUrl)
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
            dismissButton = { TextButton(onClick = { showAddSceneDialog = false }) { Text("Cancel") } }
        )
    }

    // Add Source Picker — selecting Screen Capture requests permission RIGHT THEN
    if (showAddSourcePicker) {
        AlertDialog(
            onDismissRequest = { showAddSourcePicker = false },
            title = { Text("Add Source") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourcePickerOption("Screen Capture (Ask permission now)") {
                        showAddSourcePicker = false
                        requestScreenPermission("ADD_SOURCE")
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
                        addSource(SourceItem("Mic / Aux", SourceType.AUDIO))
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showAddSourcePicker = false }) { Text("Close") } }
        )
    }

    // Text Overlay Dialog
    if (showAddTextDialog) {
        var text by remember { mutableStateOf("LIVE NOW @rhk_tech") }
        AlertDialog(
            onDismissRequest = { showAddTextDialog = false },
            title = { Text("Add Text Overlay") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Overlay Text") }) },
            confirmButton = {
                TextButton(onClick = {
                    if (text.isNotBlank()) addSource(SourceItem("Text: ${text.take(12)}", SourceType.TEXT, textContent = text))
                    showAddTextDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddTextDialog = false }) { Text("Cancel") } }
        )
    }

    // OBS Studio Settings Sheet
    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }, containerColor = ObsPanelBg) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("OBS Studio Settings", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                OutlinedTextField(value = rtmpServerUrl, onValueChange = { rtmpServerUrl = it }, label = { Text("Stream Server URL") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = videoBitrateKbps, onValueChange = { videoBitrateKbps = it }, label = { Text("Video Bitrate (kbps)") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60).forEach { f ->
                        FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f FPS") })
                    }
                    listOf("MP4", "MKV").forEach { fmt ->
                        FilterChip(selected = outputFormat == fmt, onClick = { outputFormat = fmt }, label = { Text(fmt) })
                    }
                }
                Text("Audio: $sampleRate  |  Keyframe: $keyframeSec  |  Path: Movies/OBSMobile", color = ObsTextMuted, fontSize = 12.sp)
                Button(onClick = { showSettings = false }, modifier = Modifier.fillMaxWidth()) { Text("Save & Close") }
            }
        }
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
        Spacer(Modifier.width(4.dp))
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
        Text(label, color = if (selected) Color.White else ObsTextMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun MixerChannel(title: String, volume: Float, onVolumeChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = ObsTextPrimary, fontSize = 12.sp)
            Text("${(volume * 100).toInt()}%", color = ObsTextMuted, fontSize = 12.sp)
        }
        Slider(value = volume, onValueChange = onVolumeChange, valueRange = 0f..1f)
    }
}
