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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextOverflow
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
  val boxWidthDp = 138.dp
  val boxHeightDp = 134.dp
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

@Composable
fun BrilliantVideoCard(
  event: BrilliantMoveEvent,
  widthDp: Dp = 138.dp,
  heightDp: Dp = 134.dp,
  isGamePaused: Boolean = false,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isMuted by remember(event.id) { mutableStateOf(false) }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFF06111B),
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
        .testTag("brilliant_video_box"),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      BrilliantRawVideoPlayer(
        playbackKey = event.id,
        isMuted = isMuted,
        isPaused = isGamePaused,
        onComplete = onDismiss,
        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
      )

      // Subtle top gradient scrim for legible controls
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .align(Alignment.TopCenter)
            .background(
              Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
              )
            )
            .padding(bottom = 14.dp),
      )

      // Mute button pinned TopStart with full 48dp accessible touch target
      Box(
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .size(48.dp)
            .clip(CircleShape)
            .clickable { isMuted = !isMuted }
            .padding(6.dp)
            .testTag("brilliant_video_mute"),
        contentAlignment = Alignment.TopStart,
      ) {
        Box(
          modifier =
            Modifier
              .size(24.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.66f))
              .border(0.8.dp, if (isMuted) Color(0xFF94A3B8) else BrilliantCyanGlow, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = if (isMuted) "Unmute Brilliant Video" else "Mute Brilliant Video",
            tint = if (isMuted) Color(0xFFCBD5E1) else BrilliantCyanGlow,
            modifier = Modifier.size(14.dp),
          )
        }
      }

      // Close button pinned TopEnd with full 48dp accessible touch target
      Box(
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .size(48.dp)
            .clip(CircleShape)
            .clickable { onDismiss() }
            .padding(6.dp)
            .testTag("brilliant_video_close"),
        contentAlignment = Alignment.TopEnd,
      ) {
        Box(
          modifier =
            Modifier
              .size(24.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.66f))
              .border(0.8.dp, Color.White.copy(alpha = 0.45f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close Brilliant Video",
            tint = Color.White,
            modifier = Modifier.size(14.dp),
          )
        }
      }

      // Bottom cyan notation + reason caption
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .background(
              Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
              )
            )
            .padding(horizontal = 6.dp, vertical = 5.dp),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(2.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = BrilliantCyanDeep.copy(alpha = 0.92f),
            modifier = Modifier.border(0.8.dp, BrilliantCyanGlow, RoundedCornerShape(6.dp)),
          ) {
            Text(
              text = "!! ${event.notation}",
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 8.5.sp,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            )
          }
          Text(
            text = event.reason,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = BrilliantCyanGlow,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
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

  var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }

  LaunchedEffect(isMuted, playerRef) {
    val vol = if (isMuted) 0f else 1f
    runCatching { playerRef?.setVolume(vol, vol) }
  }

  LaunchedEffect(isPaused, playerRef) {
    val mp = playerRef ?: return@LaunchedEffect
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
        when (event) {
          Lifecycle.Event.ON_PAUSE -> runCatching { if (mp.isPlaying) mp.pause() }
          Lifecycle.Event.ON_RESUME -> runCatching { if (!latestPaused && !mp.isPlaying) mp.start() }
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  DisposableEffect(playbackKey) {
    onDispose {
      runCatching {
        playerRef?.stop()
        playerRef?.reset()
        playerRef?.release()
      }
      playerRef = null
    }
  }

  AndroidView(
    modifier = modifier,
    factory = { ctx ->
      TextureView(ctx).apply {
        isOpaque = false
        surfaceTextureListener =
          object : TextureView.SurfaceTextureListener {
            private var activeSurface: AndroidSurface? = null

            override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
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
                    setOnPreparedListener { ready ->
                      val vol = if (latestMuted) 0f else 1f
                      ready.setVolume(vol, vol)
                      if (!latestPaused) ready.start()
                    }
                    setOnCompletionListener {
                      latestOnComplete()
                    }
                    prepareAsync()
                  }
                playerRef = mp
              }
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
              runCatching {
                playerRef?.stop()
                playerRef?.reset()
                playerRef?.release()
              }
              playerRef = null
              activeSurface?.release()
              activeSurface = null
              return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
          }
      }
    },
    update = { /* Replayed via DisposableEffect key changes if needed */ },
  )
}
