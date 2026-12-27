package com.novastream.iptv.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import android.view.KeyEvent as AndroidKeyEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs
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
    val playPauseFocusRequester = remember { FocusRequester() }
    val seekBarFocusRequester = remember { FocusRequester() }

    val exoPlayer = remember(context) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("IPTVSmartersPlayer")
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
    LaunchedEffect(playback.streamUrl, playback.itemId, playback.startPositionMs) {
        playerError = null
        isBuffering = true
        val mediaItem = MediaItem.fromUri(playback.streamUrl)
        if (playback.startPositionMs > 0L && playback.contentType != ContentType.LIVE) {
            exoPlayer.setMediaItem(mediaItem, playback.startPositionMs)
        } else {
            exoPlayer.setMediaItem(mediaItem)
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

    // Auto-hide controls after 7 seconds of inactivity (never hide while dialogs or drawer are open)
    LaunchedEffect(showControls, interactionTick, showChannelDrawer, showAudioDialog, showSubtitleDialog) {
        if (showControls && !showChannelDrawer && !showAudioDialog && !showSubtitleDialog) {
            delay(7000L)
            showControls = false
        }
    }

    // CRITICAL FOR ANDROID TV BOX: Ensure the player ALWAYS holds D-Pad focus!
    LaunchedEffect(showControls, showChannelDrawer, showAudioDialog, showSubtitleDialog) {
        if (showControls && !showChannelDrawer && !showAudioDialog && !showSubtitleDialog) {
            delay(120L)
            runCatching { playPauseFocusRequester.requestFocus() }
        } else if (!showControls && !showChannelDrawer && !showAudioDialog && !showSubtitleDialog) {
            delay(60L)
            runCatching { rootFocusRequester.requestFocus() }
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
        } else if (showControls) {
            showControls = false
        } else {
            viewModel.savePlaybackProgress(playback, currentPosMs, durationMs)
            onClose()
        }
    }

    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var gestureHudTick by remember { mutableIntStateOf(0) }
    var currentBrightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0f..1f } ?: 0.6f
        )
    }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    LaunchedEffect(gestureHudTick) {
        if (gestureHudText != null) {
            delay(1100L)
            gestureHudText = null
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
                        if (!showControls && !showChannelDrawer) {
                            if (playback.contentType == ContentType.LIVE) zapChannel(1)
                            else showControls = true
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!showControls && !showChannelDrawer) {
                            if (playback.contentType == ContentType.LIVE) zapChannel(-1)
                            else showControls = true
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT, AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        if (!showControls && !showChannelDrawer) {
                            if (playback.contentType != ContentType.LIVE) {
                                val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs.coerceAtLeast(0L))
                                exoPlayer.seekTo(target)
                                currentPosMs = target
                                gestureHudText = "+10s ⏩"
                                gestureHudTick++
                            }
                            showControls = true
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                        if (!showControls && !showChannelDrawer) {
                            if (playback.contentType != ContentType.LIVE) {
                                val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(target)
                                currentPosMs = target
                                gestureHudText = "⏪ -10s"
                                gestureHudTick++
                            }
                            showControls = true
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, AndroidKeyEvent.KEYCODE_SPACE -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        showControls = true
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER, AndroidKeyEvent.KEYCODE_MENU -> {
                        if (!showControls && !showChannelDrawer) {
                            showControls = true
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .pointerInput(playback.itemId, playback.contentType, durationMs) {
                detectTapGestures(
                    onTap = {
                        if (showChannelDrawer) {
                            showChannelDrawer = false
                        } else {
                            showControls = !showControls
                            interactionTick++
                        }
                    },
                    onDoubleTap = { offset ->
                        if (playback.contentType != ContentType.LIVE) {
                            val isRight = offset.x > size.width / 2f
                            val delta = if (isRight) 10_000L else -10_000L
                            val target = (exoPlayer.currentPosition + delta)
                                .coerceIn(0L, durationMs.coerceAtLeast(0L))
                            exoPlayer.seekTo(target)
                            currentPosMs = target
                            gestureHudText = if (isRight) "+10s ⏩" else "⏪ -10s"
                            gestureHudTick++
                        } else {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            showControls = true
                            interactionTick++
                        }
                    }
                )
            }
            .pointerInput(playback.itemId, playback.contentType, durationMs) {
                var dragMode = 0 // 0=none, 1=seek, 2=brightness(left), 3=volume(right), 4=swipeDownClose(center)
                var startX = 0f
                var totalDx = 0f
                var totalDy = 0f
                var initialSeekPos = 0L
                var initialVolume = 0f
                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

                detectDragGestures(
                    onDragStart = { offset ->
                        dragMode = 0
                        startX = offset.x
                        totalDx = 0f
                        totalDy = 0f
                        initialSeekPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        initialVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol
                    },
                    onDragEnd = {
                        if (dragMode == 1 && playback.contentType != ContentType.LIVE) {
                            val deltaMs = ((totalDx / size.width.coerceAtLeast(1)) * 120_000f).toLong()
                            val target = (initialSeekPos + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(0L))
                            exoPlayer.seekTo(target)
                            currentPosMs = target
                        } else if (dragMode == 4 && totalDy > size.height * 0.22f) {
                            viewModel.savePlaybackProgress(playback, currentPosMs, durationMs)
                            onClose()
                        }
                        dragMode = 0
                    },
                    onDragCancel = { dragMode = 0 },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalDx += dragAmount.x
                        totalDy += dragAmount.y

                        if (dragMode == 0 && (abs(totalDx) > 24f || abs(totalDy) > 24f)) {
                            dragMode = if (abs(totalDx) > abs(totalDy)) {
                                if (playback.contentType != ContentType.LIVE) 1 else 0
                            } else {
                                val third = size.width / 3f
                                when {
                                    startX < third -> 2 // Left: Brightness
                                    startX > third * 2f -> 3 // Right: Volume
                                    else -> 4 // Center: Swipe down to close (like YouTube)
                                }
                            }
                        }

                        when (dragMode) {
                            1 -> {
                                val deltaMs = ((totalDx / size.width.coerceAtLeast(1)) * 120_000f).toLong()
                                val target = (initialSeekPos + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(0L))
                                val sign = if (deltaMs >= 0) "+" else "-"
                                gestureHudText = "${formatTime(target)} ($sign${abs(deltaMs / 1000L)}s)"
                                gestureHudTick++
                            }
                            2 -> {
                                val delta = -dragAmount.y / size.height.coerceAtLeast(1)
                                currentBrightness = (currentBrightness + delta).coerceIn(0.05f, 1f)
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    lp.screenBrightness = currentBrightness
                                    win.attributes = lp
                                }
                                gestureHudText = "☀ ${(currentBrightness * 100).toInt()}%"
                                gestureHudTick++
                            }
                            3 -> {
                                val delta = -totalDy / size.height.coerceAtLeast(1)
                                val newFrac = (initialVolume + delta).coerceIn(0f, 1f)
                                val volIndex = (newFrac * maxVol).toInt().coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volIndex, 0)
                                gestureHudText = "🔊 ${(newFrac * 100).toInt()}%"
                                gestureHudTick++
                            }
                            4 -> {
                                if (totalDy > 40f) {
                                    gestureHudText = if (strings.isArabic) "⬇ اسحب للأسفل للإغلاق" else "⬇ Swipe down to close"
                                    gestureHudTick++
                                }
                            }
                        }
                    }
                )
            }
    ) {
        // Video Surface (non-focusable so TV D-Pad stays on our Compose controls!)
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    isFocusable = false
                    isFocusableInTouchMode = false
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

        // YouTube-style Gesture Feedback HUD (Volume, Brightness, Seek, Swipe-down)
        if (gestureHudText != null && !isInPipMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text(
                    text = gestureHudText!!,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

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

        // Pro Controls Overlay (forced LTR like YouTube TV so Left=Rewind & Right=Forward even in Arabic UI)
        AnimatedVisibility(
            visible = showControls && !isInPipMode && !showChannelDrawer,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                val hasSeekBar = playback.contentType != ContentType.LIVE && durationMs > 0L
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.78f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.88f)
                                )
                            )
                        )
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 22.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlayerActionButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.focusProperties { down = playPauseFocusRequester },
                            onClick = {
                                viewModel.savePlaybackProgress(playback, currentPosMs, durationMs)
                                onClose()
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (playback.contentType == ContentType.LIVE) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(NovaColors.AccentRed)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    text = playback.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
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

                        // Premium Glassmorphic Settings Pills
                        if (playback.contentType == ContentType.LIVE && playback.liveChannelList.isNotEmpty()) {
                            PlayerActionButton(
                                icon = Icons.AutoMirrored.Rounded.List,
                                label = strings.channelsList,
                                contentDescription = strings.channelsList,
                                modifier = Modifier.focusProperties { down = playPauseFocusRequester },
                                onClick = { showChannelDrawer = true }
                            )
                        }
                        PlayerActionButton(
                            icon = Icons.Rounded.AspectRatio,
                            label = aspectMode.name,
                            contentDescription = strings.aspectRatio,
                            modifier = Modifier.focusProperties { down = playPauseFocusRequester },
                            onClick = {
                                aspectMode = when (aspectMode) {
                                    AspectRatioMode.FIT -> AspectRatioMode.FILL
                                    AspectRatioMode.FILL -> AspectRatioMode.ZOOM
                                    AspectRatioMode.ZOOM -> AspectRatioMode.FIT
                                }
                                interactionTick++
                            }
                        )
                        PlayerActionButton(
                            icon = Icons.Rounded.GraphicEq,
                            label = strings.audioTrack,
                            contentDescription = strings.audioTrack,
                            modifier = Modifier.focusProperties { down = playPauseFocusRequester },
                            onClick = { showAudioDialog = true }
                        )
                        PlayerActionButton(
                            icon = Icons.Rounded.Subtitles,
                            label = strings.subtitles,
                            contentDescription = strings.subtitles,
                            modifier = Modifier.focusProperties { down = playPauseFocusRequester },
                            onClick = { showSubtitleDialog = true }
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                            PlayerActionButton(
                                icon = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = strings.pipMode,
                                modifier = Modifier.focusProperties { down = playPauseFocusRequester },
                                onClick = {
                                    runCatching {
                                        val params = PictureInPictureParams.Builder()
                                            .setAspectRatio(Rational(16, 9))
                                            .build()
                                        activity.enterPictureInPictureMode(params)
                                    }
                                }
                            )
                        }
                    }

                    // Center Playback Controls (Replay 10s / Glowing Play-Pause Orb / Forward 10s)
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (playback.contentType == ContentType.LIVE) {
                            PlayerActionButton(
                                icon = Icons.Rounded.SkipPrevious,
                                contentDescription = null,
                                sizeDp = 58,
                                iconSizeDp = 30,
                                onClick = { zapChannel(-1); interactionTick++ }
                            )
                        } else {
                            PlayerActionButton(
                                icon = Icons.Rounded.Replay10,
                                contentDescription = null,
                                sizeDp = 58,
                                iconSizeDp = 30,
                                modifier = if (hasSeekBar) Modifier.focusProperties { down = seekBarFocusRequester } else Modifier,
                                onClick = {
                                    val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                    exoPlayer.seekTo(target)
                                    currentPosMs = target
                                    gestureHudText = "⏪ -10s"
                                    gestureHudTick++
                                    interactionTick++
                                }
                            )
                        }

                        PlayerActionButton(
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            sizeDp = 76,
                            iconSizeDp = 42,
                            isPrimaryOrb = true,
                            modifier = Modifier
                                .focusRequester(playPauseFocusRequester)
                                .then(
                                    if (hasSeekBar) Modifier.focusProperties { down = seekBarFocusRequester }
                                    else Modifier
                                ),
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                interactionTick++
                            }
                        )

                        if (playback.contentType == ContentType.LIVE) {
                            PlayerActionButton(
                                icon = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                sizeDp = 58,
                                iconSizeDp = 30,
                                onClick = { zapChannel(1); interactionTick++ }
                            )
                        } else {
                            PlayerActionButton(
                                icon = Icons.Rounded.Forward10,
                                contentDescription = null,
                                sizeDp = 58,
                                iconSizeDp = 30,
                                modifier = if (hasSeekBar) Modifier.focusProperties { down = seekBarFocusRequester } else Modifier,
                                onClick = {
                                    val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs.coerceAtLeast(0L))
                                    exoPlayer.seekTo(target)
                                    currentPosMs = target
                                    gestureHudText = "+10s ⏩"
                                    gestureHudTick++
                                    interactionTick++
                                }
                            )
                        }
                    }

                    // Bottom Bar (TV-Focusable & Scrubbable Seek Bar for VOD/Series)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasSeekBar) {
                            TvSeekBar(
                                currentPosMs = currentPosMs,
                                durationMs = durationMs,
                                isArabic = strings.isArabic,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(seekBarFocusRequester)
                                    .focusProperties { up = playPauseFocusRequester },
                                onSeekTo = { target ->
                                    currentPosMs = target
                                    exoPlayer.seekTo(target)
                                    interactionTick++
                                },
                                onTogglePlayPause = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                    interactionTick++
                                },
                                onHudMessage = { msg ->
                                    gestureHudText = msg
                                    gestureHudTick++
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(formatTime(currentPosMs), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(aspectMode.name, color = NovaColors.AccentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(formatTime(durationMs), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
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

@Composable
private fun PlayerActionButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    sizeDp: Int = 44,
    iconSizeDp: Int = 22,
    isPrimaryOrb: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.12f else 1f,
        label = "playerBtnScale"
    )
    val shape = if (label != null) RoundedCornerShape(50) else CircleShape
    val bgBrush = when {
        isPrimaryOrb && isFocused -> Brush.linearGradient(listOf(NovaColors.AccentGold, Color(0xFFFBBF24)))
        isPrimaryOrb -> Brush.linearGradient(listOf(NovaColors.Primary, NovaColors.PrimaryDark))
        isFocused -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.95f), Color(0xFFE2E8F0)))
        else -> Brush.linearGradient(listOf(Color(0xFF0F172A).copy(alpha = 0.72f), Color(0xFF1E293B).copy(alpha = 0.68f)))
    }
    val borderColor = when {
        isFocused -> if (isPrimaryOrb) Color.White else NovaColors.Primary
        isPrimaryOrb -> Color.White.copy(alpha = 0.45f)
        else -> Color.White.copy(alpha = 0.2f)
    }
    val tint = when {
        isPrimaryOrb -> Color(0xFF041421)
        isFocused -> Color(0xFF0B0E14)
        else -> Color.White
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(scale)
            .then(if (label != null) Modifier.height(42.dp) else Modifier.size(sizeDp.dp))
            .clip(shape)
            .background(bgBrush)
            .border(width = if (isFocused) 2.5.dp else 1.dp, color = borderColor, shape = shape)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .then(if (label != null) Modifier.padding(horizontal = 14.dp) else Modifier)
    ) {
        if (label != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
                Text(text = label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSizeDp.dp)
            )
        }
    }
}

@Composable
private fun TvSeekBar(
    currentPosMs: Long,
    durationMs: Long,
    isArabic: Boolean,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onHudMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val fraction = if (durationMs > 0L) (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (isFocused) {
            Text(
                text = if (isArabic) "◀ ▶ اضغط أو استمر بالضغط للتجري السريع" else "◀ ▶ Press or hold Left/Right to scrub",
                color = NovaColors.AccentGold,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .onFocusChanged { isFocused = it.isFocused }
                .focusable()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown || durationMs <= 0L) return@onPreviewKeyEvent false
                    val repeat = keyEvent.nativeKeyEvent.repeatCount
                    val stepMs = when {
                        repeat >= 12 -> 60_000L
                        repeat >= 5 -> 30_000L
                        else -> 15_000L
                    }
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT, AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            val target = (currentPosMs + stepMs).coerceIn(0L, durationMs)
                            onSeekTo(target)
                            onHudMessage("${formatTime(target)} / ${formatTime(durationMs)} ⏩")
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                            val target = (currentPosMs - stepMs).coerceIn(0L, durationMs)
                            onSeekTo(target)
                            onHudMessage("⏪ ${formatTime(target)} / ${formatTime(durationMs)}")
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER -> {
                            onTogglePlayPause()
                            true
                        }
                        else -> false
                    }
                }
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0L && size.width > 0) {
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeekTo((frac * durationMs).toLong())
                        }
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        if (durationMs > 0L && size.width > 0) {
                            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val target = (frac * durationMs).toLong()
                            onSeekTo(target)
                            onHudMessage("${formatTime(target)} / ${formatTime(durationMs)}")
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
            ) {
                val trackHeight = if (isFocused) 6.dp.toPx() else 4.dp.toPx()
                val centerY = size.height / 2f
                val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

                // Subtle translucent cinema track
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.24f),
                    topLeft = Offset(0f, centerY - trackHeight / 2f),
                    size = Size(size.width, trackHeight),
                    cornerRadius = corner
                )
                // Active progress bar (glowing cyan or gold when focused)
                val activeWidth = size.width * fraction
                val activeColor = if (isFocused) NovaColors.AccentGold else NovaColors.Primary
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, centerY - trackHeight / 2f),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = corner
                )
                // Sleek small circular dot thumb with soft outer halo on focus
                val thumbRadius = if (isFocused) 8.dp.toPx() else 5.5.dp.toPx()
                val cx = activeWidth.coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
                if (isFocused) {
                    drawCircle(
                        color = NovaColors.AccentGold.copy(alpha = 0.32f),
                        radius = thumbRadius * 1.75f,
                        center = Offset(cx, centerY)
                    )
                }
                drawCircle(
                    color = Color.White,
                    radius = thumbRadius,
                    center = Offset(cx, centerY)
                )
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
