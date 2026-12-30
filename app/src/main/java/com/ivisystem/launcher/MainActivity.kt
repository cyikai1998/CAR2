package com.ivisystem.launcher

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private var isPausedForSystemUi = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private lateinit var carServer: CarSyncWebSocketServer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveCockpit()
        val audioManager = AudioControlManager(this)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.TAIWAN
                ttsReady = true
            }
        }

        carServer = CarSyncWebSocketServer(
            port = CarSyncWebSocketServer.DEFAULT_PORT,
            onAlert = { alertText ->
                if (ttsReady && !isPausedForSystemUi) {
                    runOnUiThread {
                        tts?.speak(alertText, TextToSpeech.QUEUE_FLUSH, null, "ivi_radar_alert")
                    }
                }
            }
        )
        carServer.startSafely()

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF0B0D10),
                    surface = Color(0xFF13161B),
                    primary = Color(0xFFF59E0B),
                    onBackground = Color(0xFFF4F5F7),
                    onSurface = Color(0xFFF4F5F7)
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    IviLauncherScreen(audioManager = audioManager, carServer = carServer)
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // 當原車倒車影像 (R 檔) 或行車紀錄器切到前景時，自動標記暫停並禮讓系統畫面與音訊焦點
        isPausedForSystemUi = true
        tts?.stop()
    }

    override fun onResume() {
        super.onResume()
        isPausedForSystemUi = false
        enableImmersiveCockpit()
        carServer.refreshAddress()
    }

    override fun onDestroy() {
        carServer.stopSafely()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    private fun enableImmersiveCockpit() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}

@Composable
fun IviLauncherScreen(
    audioManager: AudioControlManager,
    carServer: CarSyncWebSocketServer
) {
    val context = LocalContext.current
    val localNowPlaying by MediaSyncService.nowPlaying.collectAsState()
    val radarState by carServer.radarState.collectAsState()
    val remoteMedia by carServer.mediaState.collectAsState()
    val connectedPhones by carServer.connectedPhones.collectAsState()
    val serverAddress by carServer.serverAddress.collectAsState()

    val hasRemoteMedia = connectedPhones > 0 && remoteMedia.trackTitle.isNotBlank()
    val displayTitle = if (hasRemoteMedia) remoteMedia.trackTitle else localNowPlaying.title
    val displayArtist = if (hasRemoteMedia) remoteMedia.trackArtist else localNowPlaying.artist
    val displayPlaying = if (hasRemoteMedia) remoteMedia.isPlaying else localNowPlaying.isPlaying
    val isOverspeed = radarState.connected && radarState.speedKmh > radarState.limitKmh

    var mediaVol by remember { mutableIntStateOf(audioManager.getVolumePercent(AudioControlManager.STREAM_MEDIA)) }
    var showDrawer by remember { mutableStateOf(false) }

    val timeString = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0D10))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left Driver Dock Rail
        Column(
            modifier = Modifier
                .width(76.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF13161B))
                .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(18.dp))
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(timeString, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White)

            Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = { showDrawer = false }) {
                    Icon(Icons.Default.Dashboard, contentDescription = "主桌面", tint = Color(0xFFF59E0B))
                }
                IconButton(onClick = { NavigationBridge.openGoogleMapsNavigation(context) }) {
                    Icon(Icons.Default.Navigation, contentDescription = "Google Maps", tint = Color.White)
                }
                IconButton(onClick = { NavigationBridge.openSpeedCamera(context) }) {
                    Icon(Icons.Default.Speed, contentDescription = "神盾測速照相", tint = Color.White)
                }
                IconButton(onClick = { showDrawer = !showDrawer }) {
                    Icon(Icons.Default.Apps, contentDescription = "同步 App", tint = Color.White)
                }
            }

            IconButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) {
                Icon(Icons.Default.Settings, contentDescription = "權限設定", tint = Color(0xFF94A3B8))
            }
        }

        // Main Cockpit Area
        if (showDrawer) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF13161B))
                    .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Text("已同步手機 App 與車機應用", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Spacer(Modifier.height(16.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(DefaultApps.items) { app ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1A1F27))
                                .clickable { NavigationBridge.launchApp(context, app.packageName, app.splitScreen) }
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, tint = Color(0xFFF59E0B))
                            Spacer(Modifier.height(8.dp))
                            Text(app.label, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Navigation Card with Floating Simplified Aegis Overlay & Live Hotspot WS Address
                    Box(
                        modifier = Modifier
                            .weight(1.9f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF13161B))
                            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { NavigationBridge.openGoogleMapsNavigation(context) }
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(0.62f)) {
                                Text("Google Maps 導航整合", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                Spacer(Modifier.height(6.dp))
                                Text("套件：${BuildConfig.MAPS_PKG} · 點擊啟動即時導航", fontSize = 13.sp, color = Color(0xFF94A3B8))
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // Live Offline LAN / Hotspot WebSocket Address Bar
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF1A1F27))
                                        .border(
                                            1.dp,
                                            if (connectedPhones > 0) Color(0x6610B981) else Color(0x26FFFFFF),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { carServer.refreshAddress() }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        if (connectedPhones > 0) Icons.Default.Smartphone else Icons.Default.Wifi,
                                        contentDescription = null,
                                        tint = if (connectedPhones > 0) Color(0xFF34D399) else Color(0xFFFBBF24),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (connectedPhones > 0) {
                                            "手機已連線 ($connectedPhones 台) · $serverAddress"
                                        } else {
                                            "手機熱點直連位址：$serverAddress（點此重新偵測 IP）"
                                        },
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (connectedPhones > 0) Color(0xFFA7F3D0) else Color(0xFFE2E8F0),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Button(onClick = { NavigationBridge.openGoogleMapsNavigation(context) }) {
                                    Text("開啟 Google Maps 導航")
                                }
                            }
                        }

                        // Floating Simplified Aegis Speed Camera Overlay (top-right over map)
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(14.dp)
                                .clickable { NavigationBridge.openSpeedCamera(context) },
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xE612161C)
                        ) {
                            Row(
                                modifier = Modifier
                                    .border(
                                        1.5.dp,
                                        if (isOverspeed) Color(0xFFEF4444) else Color(0x66F59E0B),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(Color.White)
                                        .border(3.5.dp, Color(0xFFDC2626), RoundedCornerShape(20.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${radarState.limitKmh}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                }
                                Column {
                                    Text(
                                        text = if (radarState.connected) {
                                            "${radarState.speedKmh} km/h"
                                        } else {
                                            "神盾測速"
                                        },
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isOverspeed) Color(0xFFF87171) else Color(0xFFFBBF24)
                                    )
                                    Text(
                                        text = if (radarState.connected && radarState.distanceM > 0) {
                                            "${radarState.cameraLabel} · ${radarState.distanceM}m"
                                        } else {
                                            radarState.cameraLabel
                                        },
                                        fontSize = 11.sp,
                                        color = Color(0xCCFFFFFF),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Right Column: Audio & Media Sync Card (Remote Phone YT Music + Local Fallback)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF13161B))
                            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(20.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (hasRemoteMedia) "來自手機 · YT Music Advanced" else "車機媒體控制",
                                fontSize = 11.sp,
                                color = if (hasRemoteMedia) Color(0xFF34D399) else Color(0xFF64748B)
                            )
                            Text(displayTitle, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(displayArtist, fontSize = 12.sp, color = Color(0xFF94A3B8), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            IconButton(onClick = {
                                if (connectedPhones > 0) carServer.sendMediaControl("previous")
                                MediaSyncService.skipPrevious()
                            }) {
                                Icon(Icons.Default.SkipPrevious, contentDescription = "上一首")
                            }
                            IconButton(onClick = {
                                if (connectedPhones > 0) {
                                    carServer.sendMediaControl(if (displayPlaying) "pause" else "play")
                                }
                                MediaSyncService.togglePlayPause()
                            }) {
                                Icon(
                                    if (displayPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "播放/暫停",
                                    tint = Color(0xFFF59E0B)
                                )
                            }
                            IconButton(onClick = {
                                if (connectedPhones > 0) carServer.sendMediaControl("next")
                                MediaSyncService.skipNext()
                            }) {
                                Icon(Icons.Default.SkipNext, contentDescription = "下一首")
                            }
                        }
                        Slider(
                            value = mediaVol.toFloat(),
                            onValueChange = {
                                mediaVol = it.toInt()
                                audioManager.setVolumePercent(AudioControlManager.STREAM_MEDIA, mediaVol)
                            },
                            valueRange = 0f..100f
                        )
                    }
                }

                // Bottom Pinned Phone Apps Dock
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF13161B))
                        .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(18.dp))
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DefaultApps.items.filter { it.pinned }.take(6).forEach { app ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clickable { NavigationBridge.launchApp(context, app.packageName, app.splitScreen) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1E232B)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text(app.label, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
