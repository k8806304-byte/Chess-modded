package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.chess.BoardCell
import com.example.chess.HellPathVfxEvent
import com.example.chess.IllusionTriggeredVfxEvent
import com.example.chess.IllusionaryBeamVfxEvent
import com.example.chess.JuggernautHitVfxEvent
import com.example.chess.MultiSnapshot
import com.example.chess.UnstableOrbVfxEvent
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Full-board VFX overlay for the Juggernaut Boss mode:
 * - Unstable Orb: energized plasma sphere + arcing lightning bolts to zapped enemies
 * - Hell Path: scorching molten charge trail & embers
 * - Illusionary Beam: wide Rainbow 3x3 spectral beam sweeping along any angle
 * - Boss Hit flash & Illusion vanish burst
 */
@Composable
fun JuggernautVfxOverlay(
  snapshot: MultiSnapshot,
  boardFlipped: Boolean,
  modifier: Modifier = Modifier,
) {
  val orbProgress = remember { Animatable(1f) }
  val hellProgress = remember { Animatable(1f) }
  val beamProgress = remember { Animatable(1f) }
  val hitProgress = remember { Animatable(1f) }
  val illusionProgress = remember { Animatable(1f) }

  val orbEvent: UnstableOrbVfxEvent? = snapshot.lastUnstableOrbVfx
  val hellEvent: HellPathVfxEvent? = snapshot.lastHellPathVfx
  val beamEvent: IllusionaryBeamVfxEvent? = snapshot.lastIllusionaryBeamVfx
  val hitEvent: JuggernautHitVfxEvent? = snapshot.lastJuggernautHitVfx
  val illusionEvent: IllusionTriggeredVfxEvent? = snapshot.lastIllusionTriggeredVfx

  LaunchedEffect(orbEvent?.id) {
    if (orbEvent != null) {
      orbProgress.snapTo(0f)
      orbProgress.animateTo(1f, tween(durationMillis = 850, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(hellEvent?.id) {
    if (hellEvent != null) {
      hellProgress.snapTo(0f)
      hellProgress.animateTo(1f, tween(durationMillis = 750, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(beamEvent?.id) {
    if (beamEvent != null) {
      beamProgress.snapTo(0f)
      beamProgress.animateTo(1f, tween(durationMillis = 950, easing = LinearEasing))
    }
  }
  LaunchedEffect(hitEvent?.id) {
    if (hitEvent != null) {
      hitProgress.snapTo(0f)
      hitProgress.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(illusionEvent?.id) {
    if (illusionEvent != null) {
      illusionProgress.snapTo(0f)
      illusionProgress.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }
  }

  val anyActive =
    orbProgress.value < 1f ||
      hellProgress.value < 1f ||
      beamProgress.value < 1f ||
      hitProgress.value < 1f ||
      illusionProgress.value < 1f

  if (!anyActive) return

  Canvas(modifier = modifier.fillMaxSize()) {
    val rows = snapshot.gridSizeRows.coerceAtLeast(1)
    val cols = snapshot.gridCols.coerceAtLeast(1)
    val cellW = size.width / cols
    val cellH = size.height / rows

    fun centerOf(cell: BoardCell): Offset {
      val vr = if (boardFlipped) (rows - 1 - cell.row) else cell.row
      val vc = if (boardFlipped) (cols - 1 - cell.col) else cell.col
      return Offset((vc + 0.5f) * cellW, (vr + 0.5f) * cellH)
    }

    // 1. Unstable Orb + 3-cell lightning arcs
    val op = orbProgress.value
    if (orbEvent != null && op < 1f) {
      val center = centerOf(orbEvent.orbCell)
      val fade = (1f - op).coerceIn(0f, 1f)
      val shockRadius = cellW * (0.4f + op * 3.1f)
      drawCircle(
        color = Color(0xFF38BDF8).copy(alpha = fade * 0.35f),
        radius = shockRadius,
        center = center,
        style = Stroke(width = cellW * 0.14f * fade + 1f),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                Color.White.copy(alpha = fade),
                Color(0xFF22D3EE).copy(alpha = fade * 0.9f),
                Color(0xFF6366F1).copy(alpha = fade * 0.4f),
                Color.Transparent,
              ),
            center = center,
            radius = cellW * 0.85f,
          ),
        radius = cellW * 0.85f,
        center = center,
      )
      // Arcing lightning bolts to each zapped enemy
      orbEvent.zappedCells.forEachIndexed { idx, target ->
        val end = centerOf(target)
        val dx = end.x - center.x
        val dy = end.y - center.y
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len
        val jitter = if (idx % 2 == 0) 1f else -1f
        val path =
          Path().apply {
            moveTo(center.x, center.y)
            val p1 = Offset(center.x + dx * 0.32f + nx * cellW * 0.24f * jitter, center.y + dy * 0.32f + ny * cellW * 0.24f * jitter)
            val p2 = Offset(center.x + dx * 0.66f - nx * cellW * 0.22f * jitter, center.y + dy * 0.66f - ny * cellW * 0.22f * jitter)
            lineTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
            lineTo(end.x, end.y)
          }
        drawPath(
          path = path,
          color = Color(0xFF7DD3FC).copy(alpha = fade * 0.95f),
          style = Stroke(width = cellW * 0.11f, cap = StrokeCap.Round),
        )
        drawPath(
          path = path,
          color = Color.White.copy(alpha = fade),
          style = Stroke(width = cellW * 0.045f, cap = StrokeCap.Round),
        )
        drawCircle(
          color = Color(0xFFFDE047).copy(alpha = fade * 0.8f),
          radius = cellW * (0.28f + op * 0.2f),
          center = end,
          style = Stroke(width = 3f),
        )
      }
    }

    // 2. Hell Path molten charge burst
    val hp = hellProgress.value
    if (hellEvent != null && hellEvent.path.size >= 2 && hp < 1f) {
      val fade = (1f - hp).coerceIn(0f, 1f)
      val path =
        Path().apply {
          hellEvent.path.forEachIndexed { idx, cell ->
            val pt = centerOf(cell)
            if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
          }
        }
      drawPath(
        path = path,
        color = Color(0xFFEA580C).copy(alpha = fade * 0.65f),
        style = Stroke(width = cellW * 0.82f, cap = StrokeCap.Round),
      )
      drawPath(
        path = path,
        color = Color(0xFFFACC15).copy(alpha = fade * 0.85f),
        style = Stroke(width = cellW * 0.36f, cap = StrokeCap.Round),
      )
    }

    // 3. Illusionary Beam — sweeping Rainbow 3x3 spectral beam along any angle
    val bp = beamProgress.value
    if (beamEvent != null && bp < 1f) {
      val fade = if (bp < 0.7f) 1f else ((1f - bp) / 0.3f).coerceIn(0f, 1f)
      val from = centerOf(beamEvent.fromCell)
      val through = centerOf(beamEvent.targetCell)
      val dx = through.x - from.x
      val dy = through.y - from.y
      val len = hypot(dx, dy).coerceAtLeast(1f)
      val ux = dx / len
      val uy = dy / len
      val nx = -uy
      val ny = ux
      val beamReach = hypot(size.width, size.height) * (0.25f + bp.coerceAtMost(0.6f) * 1.6f)
      val end = Offset(from.x + ux * beamReach, from.y + uy * beamReach)

      val rainbow =
        listOf(
          Color(0xFFEF4444),
          Color(0xFFF97316),
          Color(0xFFFACC15),
          Color(0xFF22C55E),
          Color(0xFF06B6D4),
          Color(0xFF6366F1),
          Color(0xFFEC4899),
        )
      val totalWidth = cellW * 2.75f
      rainbow.forEachIndexed { idx, color ->
        val t = (idx.toFloat() / (rainbow.size - 1)) - 0.5f
        val offX = nx * t * totalWidth
        val offY = ny * t * totalWidth
        drawLine(
          color = color.copy(alpha = fade * 0.6f),
          start = Offset(from.x + offX, from.y + offY),
          end = Offset(end.x + offX, end.y + offY),
          strokeWidth = totalWidth / rainbow.size * 1.25f,
          cap = StrokeCap.Round,
        )
      }
      // Bright prismatic core
      drawLine(
        color = Color.White.copy(alpha = fade * 0.85f),
        start = from,
        end = end,
        strokeWidth = cellW * 0.32f,
        cap = StrokeCap.Round,
      )
      // Highlight the 1 randomly chosen illusion target
      beamEvent.illusionCell?.let { illCell ->
        val pt = centerOf(illCell)
        val ringColor = lerp(Color(0xFF22D3EE), Color(0xFFE879F9), bp)
        drawCircle(
          color = ringColor.copy(alpha = fade * 0.9f),
          radius = cellW * (0.36f + bp * 0.28f),
          center = pt,
          style = Stroke(width = 4f),
        )
      }
    }

    // 4. Boss Hit impact ring
    val hitP = hitProgress.value
    if (hitEvent != null && hitP < 1f) {
      val pt = centerOf(hitEvent.cell)
      val fade = (1f - hitP).coerceIn(0f, 1f)
      drawCircle(
        color = Color(0xFFEF4444).copy(alpha = fade * 0.55f),
        radius = cellW * (0.3f + hitP * 0.65f),
        center = pt,
      )
      drawCircle(
        color = Color.White.copy(alpha = fade * 0.9f),
        radius = cellW * (0.2f + hitP * 0.5f),
        center = pt,
        style = Stroke(width = 3.5f),
      )
    }

    // 5. Illusion vanished shimmer burst
    val illP = illusionProgress.value
    if (illusionEvent != null && illP < 1f) {
      val pt = centerOf(illusionEvent.cell)
      val fade = (1f - illP).coerceIn(0f, 1f)
      val sparkColors = listOf(Color(0xFF22D3EE), Color(0xFFC084FC), Color(0xFFF472B6), Color(0xFFFDE047))
      for (i in 0 until 8) {
        val angle = (i * 45.0) * Math.PI / 180.0
        val dist = cellW * (0.18f + illP * 0.65f)
        val sx = pt.x + (cos(angle) * dist).toFloat()
        val sy = pt.y + (sin(angle) * dist).toFloat()
        drawCircle(
          color = sparkColors[i % sparkColors.size].copy(alpha = fade),
          radius = cellW * 0.08f * fade + 1.5f,
          center = Offset(sx, sy),
        )
      }
      drawCircle(
        color = Color(0xFFE879F9).copy(alpha = fade * 0.8f),
        radius = cellW * (0.28f + illP * 0.45f),
        center = pt,
        style = Stroke(width = 3f),
      )
    }
  }
}
