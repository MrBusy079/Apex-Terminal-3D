package com.apexterminal.markets3d.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.apexterminal.markets3d.data.LiveMarketRepository
import com.apexterminal.markets3d.data.LiveTvChannel
import com.apexterminal.markets3d.data.MarketCatalog
import com.apexterminal.markets3d.data.MarketQuote
import com.apexterminal.markets3d.data.VideoClip

/**
 * Native 1080p/720p HLS Live Financial TV Broadcast Center powered by Media3 ExoPlayer.
 * Streams Bloomberg TV US/Europe/Asia/Originals/Quicktake, Yahoo Finance Live, and CNA Asia,
 * plus live YouTube video clips from Bloomberg TV, CNBC TV, and Yahoo Finance.
 */
@OptIn(UnstableApi::class)
@Composable
fun LiveTvScreen(
    selectedChannel: LiveTvChannel,
    videoClips: List<VideoClip>,
    benchmarks: List<MarketQuote>,
    onSelectChannel: (LiveTvChannel) -> Unit,
    onSelectQuote: (MarketQuote) -> Unit,
    onRefreshClips: () -> Unit
) {
    val context = LocalContext.current
    var isMuted by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var streamError by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableStateOf(0) }

    val okHttpFactory = remember {
        OkHttpDataSource.Factory(LiveMarketRepository.defaultHttpClient())
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    streamError = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                streamError = "Stream interrupted (${error.errorCodeName}). Tap Retry or switch regional feed."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            (context as? Activity)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(selectedChannel.hlsUrl, reloadNonce) {
        isBuffering = true
        streamError = null
        val hlsSource = HlsMediaSource.Factory(okHttpFactory)
            .setAllowChunklessPreparation(true)
            .createMediaSource(MediaItem.fromUri(selectedChannel.hlsUrl))
        exoPlayer.setMediaSource(hlsSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(isFullscreen) {
        val act = context as? Activity
        act?.requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    if (isFullscreen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            VideoPlayerViewport(
                exoPlayer = exoPlayer,
                selectedChannel = selectedChannel,
                isBuffering = isBuffering,
                streamError = streamError,
                isMuted = isMuted,
                isFullscreen = true,
                onToggleMute = { isMuted = !isMuted },
                onToggleFullscreen = { isFullscreen = false },
                onRetry = { reloadNonce++ },
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalColors.Background),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Live Video Stage
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                VideoPlayerViewport(
                    exoPlayer = exoPlayer,
                    selectedChannel = selectedChannel,
                    isBuffering = isBuffering,
                    streamError = streamError,
                    isMuted = isMuted,
                    isFullscreen = false,
                    onToggleMute = { isMuted = !isMuted },
                    onToggleFullscreen = { isFullscreen = true },
                    onRetry = { reloadNonce++ },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                )
                // Broadcast Lower-Third Ticker Overlay
                LiveTickerTape(quotes = benchmarks, onSelectQuote = onSelectQuote)
            }
        }

        // Channel Information & Switcher Strip
        item {
            Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(TerminalColors.Crimson)
                        )
                        Text(
                            text = selectedChannel.name.uppercase(),
                            color = TerminalColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text(
                        text = selectedChannel.region.uppercase(),
                        color = Color(selectedChannel.accentColorHex),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(selectedChannel.accentColorHex).copy(alpha = 0.16f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = selectedChannel.tagline,
                    color = TerminalColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "LIVE GLOBAL BROADCAST CHANNELS (HLS HD)",
                    color = TerminalColors.Amber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (ch in MarketCatalog.liveTvChannels) {
                        val active = ch.id == selectedChannel.id
                        val accent = Color(ch.accentColorHex)
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent.copy(alpha = 0.18f) else TerminalColors.Surface)
                                .border(1.dp, if (active) accent else TerminalColors.Border, RoundedCornerShape(10.dp))
                                .clickable { onSelectChannel(ch) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Filled.LiveTv, contentDescription = null, tint = if (active) accent else TerminalColors.TextSecondary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = ch.shortName,
                                    color = if (active) Color.White else TerminalColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Text(
                                text = ch.region,
                                color = if (active) accent else TerminalColors.TextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        // Latest Broadcast Clips from Bloomberg TV, CNBC TV & Yahoo Finance YouTube Feeds
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LATEST BROADCAST INTERVIEWS & MARKET CLIPS",
                    color = TerminalColors.Cyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "REFRESH",
                    color = TerminalColors.Amber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.clickable(onClick = onRefreshClips)
                )
            }
        }

        items(videoClips, key = { it.id }) { clip ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(TerminalColors.Surface)
                    .border(1.dp, TerminalColors.Border, RoundedCornerShape(12.dp))
                    .clickable { Formatters.openExternalUrl(context, clip.watchUrl) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(116.dp)
                        .height(68.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = clip.thumbnailUrl,
                        contentDescription = clip.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Watch", tint = TerminalColors.Amber, modifier = Modifier.size(20.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = clip.channel.uppercase(),
                            color = TerminalColors.Amber,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(clip.publishedLabel, color = TerminalColors.TextMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = clip.title,
                        color = TerminalColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayerViewport(
    exoPlayer: ExoPlayer,
    selectedChannel: LiveTvChannel,
    isBuffering: Boolean,
    streamError: String?,
    isMuted: Boolean,
    isFullscreen: Boolean,
    onToggleMute: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    controllerAutoShow = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                if (view.player != exoPlayer) view.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top Live Broadcast HUD Overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(TerminalColors.Crimson))
                Text("LIVE • ${selectedChannel.shortName}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.72f)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleMute, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        contentDescription = "Audio",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onRetry, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Retry", tint = TerminalColors.Amber, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = "Fullscreen",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (isBuffering) {
            CircularProgressIndicator(
                color = TerminalColors.Amber,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center).size(36.dp)
            )
        }

        if (streamError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(18.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.85f))
                    .border(1.dp, TerminalColors.Amber, RoundedCornerShape(10.dp))
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(streamError, color = TerminalColors.TextPrimary, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "TAP TO RETRY STREAM",
                    color = TerminalColors.Amber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(TerminalColors.AmberDim)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}
