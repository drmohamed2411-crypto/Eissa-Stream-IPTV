package com.novastream.iptv.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.os.Build
import android.util.Rational
import android.view.KeyEvent as AndroidKeyEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.novastream.iptv.data.local.AspectRatioMode
import com.novastream.iptv.data.local.ContentType
import com.novastream.iptv.ui.ActivePlayback
import com.novastream.iptv.ui.MainViewModel
import com.novastream.iptv.ui.components.FocusableCard
import com.novastream.iptv.ui.i18n.LocalStrings
import com.novastream.iptv.ui.theme.NovaColors
import kotlinx.coroutines.delay

private data class TrackOption(
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int
)

@OptIn(UnstableApi::class)
@Composable
fun ProMediaPlayerScreen(
    playback: ActivePlayback,
    viewModel: MainViewModel,
    isInPipMode: Boolean,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val strings = LocalStrings.current
    val settings by viewModel.settings.collectAsState()
    val epgCache by viewModel.epgCache.collectAsState()

    var showControls by remember { mutableStateOf(true) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var aspectMode by remember { mutableStateOf(settings.defaultAspectRatio) }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var currentPosMs by remember { mutableLongStateOf(playback.startPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var interactionTick by remember { mutableIntStateOf(0) }

    val rootFocusRequester = remember { FocusRequester() }

    val exoPlayer = remember(context) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("NovaStreamIPTV/1.0 (Android)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(25_000)

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build().apply {
                playWhenReady = true
            }
    }

    // Load media whenever playback item changes
    LaunchedEffect(playback.streamUrl, playback.itemId) {
        playerError = null
        isBuffering = true
        val mediaItem = MediaItem.fromUri(playback.streamUrl)
        exoPlayer.setMediaItem(mediaItem)
        if (playback.startPositionMs > 0L && playback.contentType != ContentType.LIVE) {
            exoPlayer.seekTo(playback.startPositionMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = error.localizedMessage ?: "Playback failed (${error.errorCodeName})"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            viewModel.savePlaybackProgress(
                playback,
                exoPlayer.currentPosition.coerceAtLeast(0L),
                exoPlayer.duration.coerceAtLeast(0L)
            )
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Periodic position update & progress saving
    LaunchedEffect(exoPlayer, playback.itemId) {
        var counter = 0
        while (true) {
            delay(1000L)
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            if (dur > 0L) durationMs = dur
            counter++
            if (counter % 10 == 0 && playback.contentType != ContentType.LIVE && currentPosMs > 3000L) {
                viewModel.savePlaybackProgress(playback, currentPosMs, durationMs)
            }
        }
    }

    // Auto-hide controls after 5 seconds of inactivity
    LaunchedEffect(showControls, interactionTick, showChannelDrawer) {
        if (showControls && !showChannelDrawer) {
            delay(5000L)
            showControls = false
        }
    }

    fun zapChannel(delta: Int) {
        if (playback.contentType != ContentType.LIVE || playback.liveChannelList.isEmpty()) return
        val size = playback.liveChannelList.size
        val nextIdx = (playback.liveChannelIndex + delta + size) % size
        viewModel.playLiveChannel(playback.liveChannelList[nextIdx], playback.liveChannelList)
    }

    BackHandler {
        if (showChannelDrawer) {
            showChannelDrawer = false
        } else {
            viewModel.savePlaybackProgress(playback, currentPosMs, durationMs)
            onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                interactionTick++
                when (keyEvent.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_CHANNEL_UP -> {
                        zapChannel(1); true
                    }
                    AndroidKeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        zapChannel(-1); true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        if (!showControls && !showChannelDrawer && playback.contentType == ContentType.LIVE) {
                            zapChannel(1); true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!showControls && !showChannelDrawer && playback.contentType == ContentType.LIVE) {
                            zapChannel(-1); true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT, AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        if (!showControls && playback.contentType != ContentType.LIVE) {
                            exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs.coerceAtLeast(0L)))
                            showControls = true
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                        if (!showControls && playback.contentType != ContentType.LIVE) {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            showControls = true
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, AndroidKeyEvent.KEYCODE_SPACE -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        showControls = true
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER -> {
                        if (!showControls) {
                            showControls = true
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .clickable {
                if (showChannelDrawer) {
                    showChannelDrawer = false
                } else {
                    showControls = !showControls
                    interactionTick++
                }
            }
    ) {
        // Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { playerView ->
                playerView.resizeMode = when (aspectMode) {
                    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering) {
            CircularProgressIndicator(
                color = NovaColors.Primary,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (playerError != null && !isInPipMode) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.8f))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(playerError!!, color = NovaColors.AccentRed, fontSize = 14.sp)
                TextButton(onClick = {
                    playerError = null
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                }) {
                    Text(strings.retry, color = NovaColors.Primary, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Pro Controls Overlay (hidden automatically in PiP mode)
        AnimatedVisibility(
            visible = showControls && !isInPipMode && !showChannelDrawer,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.78f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        viewModel.savePlaybackProgress(playback, currentPosMs, durationMs)
                        onClose()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White)
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (playback.contentType == ContentType.LIVE) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(NovaColors.AccentRed)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = playback.title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val epgNow = if (playback.contentType == ContentType.LIVE) {
                            epgCache[playback.itemId.toIntOrNull()]?.firstOrNull()?.decodedTitle()
                        } else null
                        val sub = epgNow?.takeIf { it.isNotBlank() } ?: playback.subtitle
                        if (sub.isNotBlank() && sub != "LIVE") {
                            Text(sub, color = NovaColors.Primary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    // Quick Action Buttons
                    if (playback.contentType == ContentType.LIVE && playback.liveChannelList.isNotEmpty()) {
                        IconButton(onClick = { showChannelDrawer = true }) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = strings.channelsList, tint = Color.White)
                        }
                    }
                    IconButton(onClick = {
                        aspectMode = when (aspectMode) {
                            AspectRatioMode.FIT -> AspectRatioMode.FILL
                            AspectRatioMode.FILL -> AspectRatioMode.ZOOM
                            AspectRatioMode.ZOOM -> AspectRatioMode.FIT
                        }
                        interactionTick++
                    }) {
                        Icon(Icons.Default.AspectRatio, contentDescription = strings.aspectRatio, tint = Color.White)
                    }
                    IconButton(onClick = { showAudioDialog = true }) {
                        Icon(Icons.Default.Audiotrack, contentDescription = strings.audioTrack, tint = Color.White)
                    }
                    IconButton(onClick = { showSubtitleDialog = true }) {
                        Icon(Icons.Default.ClosedCaption, contentDescription = strings.subtitles, tint = Color.White)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                        IconButton(onClick = {
                            runCatching {
                                val params = PictureInPictureParams.Builder()
                                    .setAspectRatio(Rational(16, 9))
                                    .build()
                                activity.enterPictureInPictureMode(params)
                            }
                        }) {
                            Icon(Icons.Default.PictureInPictureAlt, contentDescription = strings.pipMode, tint = Color.White)
                        }
                    }
                }

                // Center Playback Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (playback.contentType == ContentType.LIVE) {
                        IconButton(
                            onClick = { zapChannel(-1); interactionTick++ },
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    } else {
                        IconButton(
                            onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                interactionTick++
                            },
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(Icons.Default.FastRewind, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }

                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            interactionTick++
                        },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(NovaColors.Primary)
                    ) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color(0xFF041421),
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    if (playback.contentType == ContentType.LIVE) {
                        IconButton(
                            onClick = { zapChannel(1); interactionTick++ },
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    } else {
                        IconButton(
                            onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs.coerceAtLeast(0L)))
                                interactionTick++
                            },
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(Icons.Default.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }

                // Bottom Bar (Seek bar for VOD/Series, aspect label)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    if (playback.contentType != ContentType.LIVE && durationMs > 0L) {
                        Slider(
                            value = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                            onValueChange = { frac ->
                                val target = (frac * durationMs).toLong()
                                currentPosMs = target
                                exoPlayer.seekTo(target)
                                interactionTick++
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = NovaColors.Primary,
                                activeTrackColor = NovaColors.Primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatTime(currentPosMs), color = Color.White, fontSize = 12.sp)
                            Text(aspectMode.name, color = NovaColors.AccentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(formatTime(durationMs), color = Color.White, fontSize = 12.sp)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${strings.aspectRatio}: ${aspectMode.name}",
                                color = NovaColors.AccentGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("CH▲ / CH▼", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Quick Channel Switcher Drawer inside Live TV Player
        AnimatedVisibility(
            visible = showChannelDrawer && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(300.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NovaColors.Surface.copy(alpha = 0.95f))
                    .padding(14.dp)
            ) {
                Text(
                    text = strings.channelsList,
                    color = NovaColors.Primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(playback.liveChannelList) { idx, ch ->
                        val isCurrent = idx == playback.liveChannelIndex
                        FocusableCard(
                            onClick = {
                                viewModel.playLiveChannel(ch, playback.liveChannelList)
                                showChannelDrawer = false
                            },
                            selected = isCurrent,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${idx + 1}. ${ch.name}",
                                color = if (isCurrent) NovaColors.Primary else NovaColors.TextPrimary,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Audio Track Selector Dialog
    if (showAudioDialog) {
        val options = remember(exoPlayer.currentTracks) {
            extractTracks(exoPlayer, C.TRACK_TYPE_AUDIO)
        }
        TrackPickerDialog(
            title = strings.audioTrack,
            options = options,
            includeOff = false,
            offLabel = strings.off,
            autoLabel = strings.auto,
            onDismiss = { showAudioDialog = false },
            onSelectAuto = {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .build()
                showAudioDialog = false
            },
            onSelectOff = { showAudioDialog = false },
            onSelectTrack = { opt ->
                val group = exoPlayer.currentTracks.groups.getOrNull(opt.groupIndex)?.mediaTrackGroup
                if (group != null) {
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setOverrideForType(TrackSelectionOverride(group, listOf(opt.trackIndex)))
                        .build()
                }
                showAudioDialog = false
            }
        )
    }

    // Subtitle Track Selector Dialog
    if (showSubtitleDialog) {
        val options = remember(exoPlayer.currentTracks) {
            extractTracks(exoPlayer, C.TRACK_TYPE_TEXT)
        }
        TrackPickerDialog(
            title = strings.subtitles,
            options = options,
            includeOff = true,
            offLabel = strings.off,
            autoLabel = strings.auto,
            onDismiss = { showSubtitleDialog = false },
            onSelectAuto = {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .build()
                showSubtitleDialog = false
            },
            onSelectOff = {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
                showSubtitleDialog = false
            },
            onSelectTrack = { opt ->
                val group = exoPlayer.currentTracks.groups.getOrNull(opt.groupIndex)?.mediaTrackGroup
                if (group != null) {
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setOverrideForType(TrackSelectionOverride(group, listOf(opt.trackIndex)))
                        .build()
                }
                showSubtitleDialog = false
            }
        )
    }
}

private fun extractTracks(player: ExoPlayer, trackType: Int): List<TrackOption> {
    val result = mutableListOf<TrackOption>()
    player.currentTracks.groups.forEachIndexed { gIdx, group ->
        if (group.type == trackType) {
            for (tIdx in 0 until group.length) {
                val fmt = group.getTrackFormat(tIdx)
                val label = listOfNotNull(
                    fmt.label?.takeIf { it.isNotBlank() },
                    fmt.language?.takeIf { it.isNotBlank() }?.uppercase(),
                    fmt.sampleMimeType?.substringAfter("/")?.uppercase()
                ).joinToString(" • ").ifBlank { "Track ${result.size + 1}" }
                result.add(TrackOption(label, gIdx, tIdx))
            }
        }
    }
    return result
}

@Composable
private fun TrackPickerDialog(
    title: String,
    options: List<TrackOption>,
    includeOff: Boolean,
    offLabel: String,
    autoLabel: String,
    onDismiss: () -> Unit,
    onSelectAuto: () -> Unit,
    onSelectOff: () -> Unit,
    onSelectTrack: (TrackOption) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NovaColors.SurfaceElevated,
        title = { Text(title, color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusableCard(onClick = onSelectAuto, modifier = Modifier.fillMaxWidth()) {
                    Text(autoLabel, color = NovaColors.Primary, modifier = Modifier.padding(12.dp))
                }
                if (includeOff) {
                    FocusableCard(onClick = onSelectOff, modifier = Modifier.fillMaxWidth()) {
                        Text(offLabel, color = NovaColors.TextSecondary, modifier = Modifier.padding(12.dp))
                    }
                }
                options.forEach { opt ->
                    FocusableCard(onClick = { onSelectTrack(opt) }, modifier = Modifier.fillMaxWidth()) {
                        Text(opt.label, color = NovaColors.TextPrimary, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK", color = NovaColors.Primary)
            }
        }
    )
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
