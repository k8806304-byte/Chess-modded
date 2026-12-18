package com.example.ui.components

import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface as AndroidSurface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.chess.BrilliantMoveEvent
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

val BrilliantCyan = Color(0xFF22D3EE)
val BrilliantCyanDeep = Color(0xFF0891B2)
val BrilliantCyanGlow = Color(0xFF67E8F9)

/** Pulsing cyan glow behind a piece that just played a Brilliant (!!) move. */
@Composable
fun BrilliantPieceGlow(
  squareSideDp: Dp,
  modifier: Modifier = Modifier,
) {
  val infinite = rememberInfiniteTransition(label = "brilliant_cyan_glow")
  val pulse by
    infinite.animateFloat(
      initialValue = 0.55f,
      targetValue = 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "brilliant_pulse",
    )

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  BrilliantCyan.copy(alpha = 0.62f * pulse),
                  BrilliantCyanDeep.copy(alpha = 0.34f * pulse),
                  Color.Transparent,
                )
            )
        )
        .border(
          width = (squareSideDp * 0.08f).coerceIn(1.8.dp, 3.dp),
          color = BrilliantCyanGlow.copy(alpha = 0.78f + 0.22f * pulse),
          shape = RoundedCornerShape(4.dp),
        )
        .testTag("brilliant_piece_glow"),
  )
}

/** Crisp chess-analysis style cyan `!!` badge pinned to the corner of a brilliant square. */
@Composable
fun BrilliantSquareBadge(
  squareSideDp: Dp,
  modifier: Modifier = Modifier,
) {
  val badgeSize = (squareSideDp * 0.36f).coerceIn(13.dp, 22.dp)
  Box(
    modifier =
      modifier
        .padding(1.5.dp)
        .size(badgeSize)
        .shadow(4.dp, CircleShape, ambientColor = BrilliantCyan, spotColor = BrilliantCyan)
        .clip(CircleShape)
        .background(BrilliantCyanDeep)
        .border(1.dp, BrilliantCyanGlow, CircleShape)
        .testTag("brilliant_cell_badge"),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = "!!",
      fontFamily = JetBrainsMonoFontFamily,
      fontSize = (badgeSize.value * 0.54f).coerceIn(7f, 12f).sp,
      fontWeight = FontWeight.ExtraBold,
      color = Color.White,
      maxLines = 1,
    )
  }
}

/**
 * Floating compact video box playing the exact attached MP4 (`res/raw/brilliant_video.mp4`)
 * beside the glowing cyan brilliant piece with audio ON by default.
 */
@Composable
fun BrilliantVideoFloatingBox(
  event: BrilliantMoveEvent?,
  visible: Boolean,
  anchorCenterXPx: Float,
  anchorCenterYPx: Float,
  cellSizePx: Float,
  containerWidthPx: Float,
  containerHeightPx: Float,
  isGamePaused: Boolean,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val boxWidthDp = 148.dp
  val boxHeightDp = 144.dp
  val boxWidthPx = with(density) { boxWidthDp.toPx() }
  val boxHeightPx = with(density) { boxHeightDp.toPx() }
  val gapPx = with(density) { 8.dp.toPx() }
  val marginPx = with(density) { 6.dp.toPx() }

  // Place immediately beside the brilliant piece (right if piece is in left half, else left)
  val placeOnRight = anchorCenterXPx < containerWidthPx * 0.5f
  val rawX =
    if (placeOnRight) anchorCenterXPx + cellSizePx * 0.56f + gapPx
    else anchorCenterXPx - cellSizePx * 0.56f - gapPx - boxWidthPx
  val clampedX = rawX.coerceIn(marginPx, (containerWidthPx - boxWidthPx - marginPx).coerceAtLeast(marginPx))
  val clampedY =
    (anchorCenterYPx - boxHeightPx * 0.5f)
      .coerceIn(marginPx, (containerHeightPx - boxHeightPx - marginPx).coerceAtLeast(marginPx))

  Box(modifier = Modifier.fillMaxSize()) {
    if (visible && event != null) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onDismiss,
            )
            .testTag("brilliant_video_backdrop")
      )
    }

    AnimatedVisibility(
      visible = visible && event != null,
      enter = scaleIn(spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f)) + fadeIn(tween(180)),
      exit = scaleOut(tween(160)) + fadeOut(tween(160)),
      modifier =
        modifier.offset {
          IntOffset(clampedX.roundToInt(), clampedY.roundToInt())
        },
    ) {
      if (event != null) {
        BrilliantVideoCard(
          event = event,
          widthDp = boxWidthDp,
          heightDp = boxHeightDp,
          isGamePaused = isGamePaused,
          onDismiss = onDismiss,
        )
      }
    }
  }
}

@Composable
fun BrilliantVideoCard(
  event: BrilliantMoveEvent,
  widthDp: Dp = 148.dp,
  heightDp: Dp = 144.dp,
  isGamePaused: Boolean = false,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color.Black,
    shadowElevation = 14.dp,
    modifier =
      modifier
        .size(width = widthDp, height = heightDp)
        .shadow(
          elevation = 12.dp,
          shape = RoundedCornerShape(14.dp),
          ambientColor = BrilliantCyan,
          spotColor = BrilliantCyan,
        )
        .border(2.dp, BrilliantCyan, RoundedCornerShape(14.dp))
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onDismiss)
        .testTag("brilliant_video_box"),
  ) {
    BrilliantRawVideoPlayer(
      playbackKey = event.id,
      isMuted = false,
      isPaused = isGamePaused,
      onComplete = onDismiss,
      modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
    )
  }
}

/**
 * Hardware-accelerated TextureView + MediaPlayer wrapper that plays `res/raw/brilliant_video.mp4`
 * directly with sound enabled by default and proper lifecycle cleanup.
 */
@Composable
fun BrilliantRawVideoPlayer(
  playbackKey: Any,
  isMuted: Boolean,
  isPaused: Boolean,
  onComplete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val latestMuted by rememberUpdatedState(isMuted)
  val latestPaused by rememberUpdatedState(isPaused)
  val latestOnComplete by rememberUpdatedState(onComplete)

  androidx.compose.runtime.key(playbackKey) {
    var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }

    fun releaseQuietly(mp: MediaPlayer?) {
      if (mp == null) return
      isPrepared = false
      runCatching { mp.setOnPreparedListener(null) }
      runCatching { mp.setOnCompletionListener(null) }
      runCatching { mp.setOnErrorListener(null) }
      runCatching { mp.reset() }
      runCatching { mp.release() }
    }

    LaunchedEffect(isMuted, playerRef, isPrepared, hasError) {
      val mp = playerRef ?: return@LaunchedEffect
      if (!isPrepared || hasError) return@LaunchedEffect
      val vol = if (isMuted) 0f else 1f
      runCatching { mp.setVolume(vol, vol) }
    }

    LaunchedEffect(isPaused, playerRef, isPrepared, hasError) {
      val mp = playerRef ?: return@LaunchedEffect
      if (!isPrepared || hasError) return@LaunchedEffect
      runCatching {
        if (isPaused) {
          if (mp.isPlaying) mp.pause()
        } else {
          if (!mp.isPlaying) mp.start()
        }
      }
    }

    DisposableEffect(lifecycleOwner, playerRef) {
      val observer =
        LifecycleEventObserver { _, event ->
          val mp = playerRef ?: return@LifecycleEventObserver
          if (!isPrepared || hasError) return@LifecycleEventObserver
          when (event) {
            Lifecycle.Event.ON_PAUSE -> runCatching { if (mp.isPlaying) mp.pause() }
            Lifecycle.Event.ON_RESUME ->
              runCatching { if (!latestPaused && !mp.isPlaying) mp.start() }
            else -> Unit
          }
        }
      lifecycleOwner.lifecycle.addObserver(observer)
      onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
      onDispose {
        releaseQuietly(playerRef)
        playerRef = null
      }
    }

    AndroidView(
      modifier = modifier,
      factory = { ctx ->
        TextureView(ctx).apply {
          isOpaque = true
          surfaceTextureListener =
            object : TextureView.SurfaceTextureListener {
              private var activeSurface: AndroidSurface? = null
              private var surfaceDestroyed = false

              override fun onSurfaceTextureAvailable(
                surfaceTexture: SurfaceTexture,
                width: Int,
                height: Int,
              ) {
                surfaceDestroyed = false
                val surf = AndroidSurface(surfaceTexture)
                activeSurface = surf
                val uri = Uri.parse("android.resource://${context.packageName}/${R.raw.brilliant_video}")
                runCatching {
                  val mp =
                    MediaPlayer().apply {
                      setAudioAttributes(
                        AudioAttributes.Builder()
                          .setUsage(AudioAttributes.USAGE_MEDIA)
                          .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                          .build()
                      )
                      setDataSource(ctx, uri)
                      setSurface(surf)
                      isLooping = false
                      setOnErrorListener { _, _, _ ->
                        hasError = true
                        isPrepared = false
                        true
                      }
                      setOnPreparedListener { ready ->
                        if (surfaceDestroyed || playerRef !== ready) return@setOnPreparedListener
                        hasError = false
                        isPrepared = true
                        val vol = if (latestMuted) 0f else 1f
                        runCatching { ready.setVolume(vol, vol) }
                        if (!latestPaused) {
                          runCatching { ready.start() }
                        }
                      }
                      setOnCompletionListener {
                        if (!hasError) {
                          latestOnComplete()
                        }
                      }
                      prepareAsync()
                    }
                  playerRef = mp
                }
              }

              override fun onSurfaceTextureSizeChanged(
                surface: SurfaceTexture,
                width: Int,
                height: Int,
              ) = Unit

              override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                surfaceDestroyed = true
                releaseQuietly(playerRef)
                playerRef = null
                runCatching { activeSurface?.release() }
                activeSurface = null
                return true
              }

              override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
            }
        }
      },
    )
  }
}
