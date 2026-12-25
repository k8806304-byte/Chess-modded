package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.chess.BoardCell
import com.example.chess.HellPathVfxEvent
import com.example.chess.IllusionTriggeredVfxEvent
import com.example.chess.IllusionaryBeamVfxEvent
import com.example.chess.JuggernautHitVfxEvent
import com.example.chess.MultiSnapshot
import com.example.chess.OrbDisconnectVfxEvent
import com.example.chess.UnstableOrbVfxEvent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Full-board violent VFX overlay for the Juggernaut Boss mode:
 * - Unstable Orb: propelled plasma sphere + writhing multi-branch lightning tendrils sticking to enemies
 * - Live Orb Tether & Disconnect snap VFX when an enemy moves past range 2
 * - Hell Path: violent jagged magma fissure, spiked flames, flying ember debris, blocker crush burst
 * - Illusionary Beam: faster, violent crackling Rainbow 3x3 beam, kill vaporize bursts, brief rainbow cell highlight on illusioned cells
 * - Boss Hit flash & Illusion vanish burst
 */
@Composable
fun JuggernautVfxOverlay(
  snapshot: MultiSnapshot,
  boardFlipped: Boolean,
  modifier: Modifier = Modifier,
) {
  val orbProgress = remember { Animatable(1f) }
  val disconnectProgress = remember { Animatable(1f) }
  val hellProgress = remember { Animatable(1f) }
  val beamProgress = remember { Animatable(1f) }
  val illusionFlashProgress = remember { Animatable(1f) }
  val hitProgress = remember { Animatable(1f) }
  val illusionProgress = remember { Animatable(1f) }

  val orbEvent: UnstableOrbVfxEvent? = snapshot.lastUnstableOrbVfx
  val disconnectEvent: OrbDisconnectVfxEvent? = snapshot.lastOrbDisconnectVfx
  val hellEvent: HellPathVfxEvent? = snapshot.lastHellPathVfx
  val beamEvent: IllusionaryBeamVfxEvent? = snapshot.lastIllusionaryBeamVfx
  val hitEvent: JuggernautHitVfxEvent? = snapshot.lastJuggernautHitVfx
  val illusionEvent: IllusionTriggeredVfxEvent? = snapshot.lastIllusionTriggeredVfx

  val hasPersistentTethers = snapshot.activeOrbCell != null && snapshot.orbTetheredCells.isNotEmpty()
  val hasScourgeFire = snapshot.scourgeFireTurns.isNotEmpty()

  val ambientTransition = rememberInfiniteTransition(label = "juggernaut_ambient")
  val ambientPhase by ambientTransition.animateFloat(
    initialValue = 0f,
    targetValue = (2.0 * PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(durationMillis = 1200, easing = LinearEasing), RepeatMode.Restart),
    label = "juggernaut_phase",
  )

  LaunchedEffect(orbEvent?.id) {
    if (orbEvent != null) {
      orbProgress.snapTo(0f)
      orbProgress.animateTo(1f, tween(durationMillis = 920, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(disconnectEvent?.id) {
    if (disconnectEvent != null) {
      disconnectProgress.snapTo(0f)
      disconnectProgress.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(hellEvent?.id) {
    if (hellEvent != null) {
      hellProgress.snapTo(0f)
      hellProgress.animateTo(1f, tween(durationMillis = 780, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(beamEvent?.id) {
    if (beamEvent != null) {
      beamProgress.snapTo(0f)
      // Faster & more violent beam!
      beamProgress.animateTo(1f, tween(durationMillis = 520, easing = FastOutLinearInEasing))
      illusionFlashProgress.snapTo(0f)
      illusionFlashProgress.animateTo(1f, tween(durationMillis = 760, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(hitEvent?.id) {
    if (hitEvent != null) {
      hitProgress.snapTo(0f)
      hitProgress.animateTo(1f, tween(durationMillis = 460, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(illusionEvent?.id) {
    if (illusionEvent != null) {
      illusionProgress.snapTo(0f)
      illusionProgress.animateTo(1f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
    }
  }

  val anyActive =
    hasPersistentTethers ||
      hasScourgeFire ||
      orbProgress.value < 1f ||
      disconnectProgress.value < 1f ||
      hellProgress.value < 1f ||
      beamProgress.value < 1f ||
      illusionFlashProgress.value < 1f ||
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

    val phase = ambientPhase

    // 0. Persistent Violent Scourge Fire fissures & spiked flame tongues overflowing cell bounds
    if (hasScourgeFire) {
      snapshot.scourgeFireTurns.forEach { (cell, turns) ->
        val c = centerOf(cell)
        val intensity = (turns / 4f).coerceIn(0.45f, 1f)
        drawViolentScourgeTile(center = c, cellW = cellW, cellH = cellH, phase = phase + cell.row * 1.3f + cell.col * 2.1f, intensity = intensity)
      }
    }

    // 0.5 Persistent Unstable Orb core + live sticking lightning tendrils (when not playing cast launch)
    val liveOrb = snapshot.activeOrbCell
    if (liveOrb != null && snapshot.orbTetheredCells.isNotEmpty() && orbProgress.value >= 1f) {
      val orbPt = centerOf(liveOrb)
      drawEnergyOrbCore(orbPt, cellW, phase, alpha = 0.92f)
      snapshot.orbTetheredCells.forEachIndexed { idx, tCell ->
        val dst = centerOf(tCell)
        drawLightningTendril(orbPt, dst, cellW, phase + idx * 1.9f, alpha = 0.92f, seed = idx + tCell.row * 7 + tCell.col * 13)
        // Tendril claw halo clinging to enemy
        drawCircle(
          color = Color(0xFF38BDF8).copy(alpha = 0.72f),
          radius = cellW * (0.34f + sin(phase * 3f + idx) * 0.04f),
          center = dst,
          style = Stroke(width = 2.6f),
        )
      }
    }

    // 1. Unstable Orb launch animation: propelled ball -> range-2 shockwave -> clinging lightning tendrils
    val op = orbProgress.value
    if (orbEvent != null && op < 1f) {
      val start = centerOf(orbEvent.fromCell)
      val dest = centerOf(orbEvent.orbCell)
      val travelFrac = (op / 0.36f).coerceIn(0f, 1f)
      val orbPos = Offset(start.x + (dest.x - start.x) * travelFrac, start.y + (dest.y - start.y) * travelFrac)
      val fade = if (op < 0.72f) 1f else ((1f - op) / 0.28f).coerceIn(0f, 1f)

      // Propulsion plasma tail while moving
      if (travelFrac < 1f) {
        drawLine(
          color = Color(0xFF0EA5E9).copy(alpha = 0.65f),
          start = start,
          end = orbPos,
          strokeWidth = cellW * 0.26f * (1f - travelFrac * 0.3f),
          cap = StrokeCap.Round,
        )
        drawLine(
          color = Color.White.copy(alpha = 0.95f),
          start = start,
          end = orbPos,
          strokeWidth = cellW * 0.09f,
          cap = StrokeCap.Round,
        )
      }

      drawEnergyOrbCore(orbPos, cellW * (0.85f + if (travelFrac >= 1f) 0.22f * sin(op * 24f) else 0f), phase, alpha = fade)

      if (op >= 0.34f) {
        val strikeT = ((op - 0.34f) / 0.66f).coerceIn(0f, 1f)
        // Debuffed range-2 shockwave rings
        val shockRadius = cellW * (0.3f + strikeT * 2.15f)
        drawCircle(
          color = Color(0xFF22D3EE).copy(alpha = (1f - strikeT) * 0.65f),
          radius = shockRadius,
          center = dest,
          style = Stroke(width = cellW * 0.12f * (1f - strikeT) + 1.5f),
        )
        drawCircle(
          color = Color(0xFF6366F1).copy(alpha = (1f - strikeT) * 0.42f),
          radius = shockRadius * 0.82f,
          center = dest,
          style = Stroke(width = 3f),
        )

        orbEvent.zappedCells.forEachIndexed { idx, target ->
          val end = centerOf(target)
          val tendrilReach = (strikeT * 2.8f).coerceIn(0f, 1f)
          val curEnd = Offset(dest.x + (end.x - dest.x) * tendrilReach, dest.y + (end.y - dest.y) * tendrilReach)
          drawLightningTendril(dest, curEnd, cellW, phase + idx * 1.7f + strikeT * 12f, alpha = fade, seed = idx + target.row * 5)
          if (tendrilReach >= 0.9f) {
            drawCircle(
              color = Color(0xFFFDE047).copy(alpha = fade * 0.9f),
              radius = cellW * (0.28f + strikeT * 0.18f),
              center = end,
              style = Stroke(width = 3.2f),
            )
          }
        }
      }
    }

    // 1.5 Lightning Tendril Disconnect snap VFX (when an enemy escapes range 2)
    val dp = disconnectProgress.value
    if (disconnectEvent != null && dp < 1f) {
      val orbPt = centerOf(disconnectEvent.orbCell)
      val fromPt = centerOf(disconnectEvent.toCell)
      val mid = Offset((orbPt.x + fromPt.x) * 0.5f, (orbPt.y + fromPt.y) * 0.5f)
      val fade = (1f - dp).coerceIn(0f, 1f)
      val retractA = Offset(mid.x + (orbPt.x - mid.x) * (0.15f + dp * 0.85f), mid.y + (orbPt.y - mid.y) * (0.15f + dp * 0.85f))
      val retractB = Offset(mid.x + (fromPt.x - mid.x) * (0.15f + dp * 0.85f), mid.y + (fromPt.y - mid.y) * (0.15f + dp * 0.85f))
      drawLightningTendril(orbPt, retractA, cellW * 0.8f, phase + dp * 16f, alpha = fade, seed = 41)
      drawLightningTendril(fromPt, retractB, cellW * 0.8f, phase + dp * 19f, alpha = fade, seed = 53)
      // Snap burst sparks at midpoint
      for (i in 0 until 8) {
        val ang = i * (PI / 4.0) + dp * 1.4
        val r = cellW * (0.08f + dp * 0.55f)
        drawCircle(
          color = (if (i % 2 == 0) Color(0xFF7DD3FC) else Color(0xFFFDE047)).copy(alpha = fade),
          radius = (cellW * 0.06f * fade).coerceAtLeast(1.5f),
          center = Offset(mid.x + (cos(ang) * r).toFloat(), mid.y + (sin(ang) * r).toFloat()),
        )
      }
      drawCircle(
        color = Color.White.copy(alpha = fade * 0.9f),
        radius = cellW * (0.12f + dp * 0.34f),
        center = mid,
        style = Stroke(width = 3f * fade + 1f),
      )
    }

    // 2. Hell Path — violent magma fissure, spiked flames & blocker obliteration
    val hp = hellProgress.value
    if (hellEvent != null && hellEvent.path.size >= 2 && hp < 1f) {
      val fade = (1f - hp).coerceIn(0f, 1f)
      val pts = hellEvent.path.map(::centerOf)
      val jaggedPath =
        Path().apply {
          moveTo(pts.first().x, pts.first().y)
          for (i in 1 until pts.size) {
            val prev = pts[i - 1]
            val cur = pts[i]
            val mx = (prev.x + cur.x) * 0.5f
            val my = (prev.y + cur.y) * 0.5f
            val dx = cur.x - prev.x
            val dy = cur.y - prev.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val jitter = (if (i % 2 == 0) 1f else -1f) * cellW * 0.22f
            lineTo(mx + (-dy / len) * jitter, my + (dx / len) * jitter)
            lineTo(cur.x, cur.y)
          }
        }
      // Scorched outer blast
      drawPath(
        path = jaggedPath,
        color = Color(0xFF450A0A).copy(alpha = fade * 0.85f),
        style = Stroke(width = cellW * 1.18f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
      )
      drawPath(
        path = jaggedPath,
        color = Color(0xFFDC2626).copy(alpha = fade * 0.80f),
        style = Stroke(width = cellW * 0.86f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
      )
      drawPath(
        path = jaggedPath,
        color = Color(0xFFF97316).copy(alpha = fade * 0.90f),
        style = Stroke(width = cellW * 0.48f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
      )
      drawPath(
        path = jaggedPath,
        color = Color(0xFFFEF08A).copy(alpha = fade * 0.96f),
        style = Stroke(width = cellW * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
      )
      // Flying magma debris embers along trail
      pts.forEachIndexed { idx, pt ->
        for (e in 0 until 6) {
          val ang = (idx * 1.1 + e * 1.05 + hp * 2.2)
          val dist = cellW * (0.22f + hp * (0.65f + (e % 3) * 0.25f))
          drawCircle(
            color = (if (e % 2 == 0) Color(0xFFFACC15) else Color(0xFFEF4444)).copy(alpha = fade),
            radius = cellW * (0.055f + (e % 2) * 0.03f) * fade + 1f,
            center = Offset(pt.x + (cos(ang) * dist).toFloat(), pt.y + (sin(ang) * dist).toFloat()),
          )
        }
      }
      // Blocker crush shockwave on the intended last position
      hellEvent.crushedCell?.let { cc ->
        val cpt = centerOf(cc)
        drawCircle(
          color = Color(0xFFDC2626).copy(alpha = fade * 0.5f),
          radius = cellW * (0.35f + hp * 1.05f),
          center = cpt,
        )
        drawCircle(
          color = Color(0xFFFEF08A).copy(alpha = fade),
          radius = cellW * (0.25f + hp * 0.85f),
          center = cpt,
          style = Stroke(width = 6f * fade + 1.5f),
        )
      }
    }

    // 3. Illusionary Beam — faster, violent crackling Rainbow 3x3 beam + kill vaporize + brief rainbow cell highlight
    val bp = beamProgress.value
    val rainbow =
      listOf(
        Color(0xFFFF1744),
        Color(0xFFFF9100),
        Color(0xFFFFEA00),
        Color(0xFF00E676),
        Color(0xFF00E5FF),
        Color(0xFF651FFF),
        Color(0xFFFF4081),
      )
    if (beamEvent != null && bp < 1f) {
      val fade = if (bp < 0.62f) 1f else ((1f - bp) / 0.38f).coerceIn(0f, 1f)
      val from = centerOf(beamEvent.fromCell)
      val through = centerOf(beamEvent.targetCell)
      val dx = through.x - from.x
      val dy = through.y - from.y
      val len = hypot(dx, dy).coerceAtLeast(1f)
      val ux = dx / len
      val uy = dy / len
      val nx = -uy
      val ny = ux
      val beamReach = hypot(size.width, size.height) * (0.45f + (bp * 2.2f).coerceAtMost(1f) * 1.2f)
      val end = Offset(from.x + ux * beamReach, from.y + uy * beamReach)

      // Outer violent flare
      val totalWidth = cellW * (3.1f + sin(bp * 40f) * 0.25f)
      rainbow.forEachIndexed { idx, color ->
        val t = (idx.toFloat() / (rainbow.size - 1)) - 0.5f
        val offX = nx * t * totalWidth
        val offY = ny * t * totalWidth
        drawLine(
          color = color.copy(alpha = fade * 0.78f),
          start = Offset(from.x + offX, from.y + offY),
          end = Offset(end.x + offX, end.y + offY),
          strokeWidth = totalWidth / rainbow.size * 1.4f,
          cap = StrokeCap.Round,
        )
      }
      // Violent crackling rainbow arcs running along the beam
      for (arcIdx in 0..2) {
        val side = if (arcIdx % 2 == 0) 1f else -1f
        val arcPath =
          Path().apply {
            val steps = 8
            for (s in 0..steps) {
              val f = s.toFloat() / steps
              val jag = if (s == 0 || s == steps) 0f else sin(s * 3.7f + bp * 38f + arcIdx * 2f) * cellW * 1.15f * side
              val px = from.x + (end.x - from.x) * f + nx * jag
              val py = from.y + (end.y - from.y) * f + ny * jag
              if (s == 0) moveTo(px, py) else lineTo(px, py)
            }
          }
        drawPath(
          path = arcPath,
          color = rainbow[(arcIdx * 2 + (bp * 12).toInt()) % rainbow.size].copy(alpha = fade * 0.95f),
          style = Stroke(width = cellW * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
        )
        drawPath(
          path = arcPath,
          color = Color.White.copy(alpha = fade),
          style = Stroke(width = cellW * 0.045f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
        )
      }
      // White-hot laser core + muzzle flash
      drawLine(
        color = Color.White.copy(alpha = fade * 0.95f),
        start = from,
        end = end,
        strokeWidth = cellW * 0.44f,
        cap = StrokeCap.Round,
      )
      drawCircle(
        brush = Brush.radialGradient(listOf(Color.White.copy(alpha = fade), Color(0xFFFF4081).copy(alpha = fade * 0.6f), Color.Transparent), center = from, radius = cellW * 1.3f),
        radius = cellW * 1.3f,
        center = from,
      )

      // Vaporize burst on every killed enemy (3–5)
      beamEvent.killedCells.forEachIndexed { idx, kc ->
        val kpt = centerOf(kc)
        drawCircle(
          color = Color(0xFFFF1744).copy(alpha = fade * 0.65f),
          radius = cellW * (0.28f + bp * 0.72f),
          center = kpt,
        )
        for (s in 0 until 6) {
          val ang = s * (PI / 3.0) + idx * 0.7 + bp * 2.5
          val sr = cellW * (0.12f + bp * 0.65f)
          drawLine(
            color = Color.White.copy(alpha = fade),
            start = kpt,
            end = Offset(kpt.x + (cos(ang) * sr).toFloat(), kpt.y + (sin(ang) * sr).toFloat()),
            strokeWidth = 4f * fade + 1f,
            cap = StrokeCap.Round,
          )
        }
      }
    }

    // Brief vivid rainbow highlight on the cell(s) that were illusioned
    val ifp = illusionFlashProgress.value
    if (beamEvent != null && (bp < 1f || ifp < 1f)) {
      val flashAlpha = if (bp < 1f) 0.95f else (1f - ifp).coerceIn(0f, 1f)
      val illList = beamEvent.illusionCells.ifEmpty { listOfNotNull(beamEvent.illusionCell) }
      illList.forEachIndexed { idx, illCell ->
        val pt = centerOf(illCell)
        val c1 = rainbow[(idx * 2 + (ifp * 10).toInt()) % rainbow.size]
        val c2 = rainbow[(idx * 2 + 3 + (ifp * 10).toInt()) % rainbow.size]
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(c1.copy(alpha = flashAlpha * 0.55f), c2.copy(alpha = flashAlpha * 0.55f)),
            start = Offset(pt.x - cellW * 0.5f, pt.y - cellH * 0.5f),
            end = Offset(pt.x + cellW * 0.5f, pt.y + cellH * 0.5f),
          ),
          topLeft = Offset(pt.x - cellW * 0.5f, pt.y - cellH * 0.5f),
          size = androidx.compose.ui.geometry.Size(cellW, cellH),
        )
        drawCircle(
          color = lerp(c1, Color.White, 0.35f).copy(alpha = flashAlpha),
          radius = cellW * (0.34f + ifp * 0.24f),
          center = pt,
          style = Stroke(width = 4.5f),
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
        val angle = (i * 45.0) * PI / 180.0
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

private fun DrawScope.drawEnergyOrbCore(center: Offset, cellW: Float, phase: Float, alpha: Float) {
  val pulse = 1f + sin(phase * 3f) * 0.1f
  val r = cellW * 0.58f * pulse
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        Color.White.copy(alpha = alpha),
        Color(0xFF22D3EE).copy(alpha = alpha * 0.92f),
        Color(0xFF6366F1).copy(alpha = alpha * 0.55f),
        Color.Transparent,
      ),
      center = center,
      radius = r * 1.45f,
    ),
    radius = r * 1.45f,
    center = center,
  )
  // Orbiting electric halo ring
  drawCircle(
    color = Color(0xFF7DD3FC).copy(alpha = alpha * 0.85f),
    radius = r * 0.72f,
    center = center,
    style = Stroke(width = 2.6f),
  )
  drawCircle(color = Color.White.copy(alpha = alpha), radius = cellW * 0.18f * pulse, center = center)
}

private fun DrawScope.drawLightningTendril(
  start: Offset,
  end: Offset,
  cellW: Float,
  phase: Float,
  alpha: Float,
  seed: Int,
) {
  val dx = end.x - start.x
  val dy = end.y - start.y
  val len = hypot(dx, dy).coerceAtLeast(1f)
  val nx = -dy / len
  val ny = dx / len

  val mainPath =
    Path().apply {
      moveTo(start.x, start.y)
      val segs = 6
      for (s in 1 until segs) {
        val t = s.toFloat() / segs
        val wobble = sin(phase * 4.5f + s * 2.3f + seed * 1.1f) * cellW * 0.19f
        lineTo(start.x + dx * t + nx * wobble, start.y + dy * t + ny * wobble)
      }
      lineTo(end.x, end.y)
    }
  // Outer electric cyan glow
  drawPath(
    path = mainPath,
    color = Color(0xFF0EA5E9).copy(alpha = alpha * 0.65f),
    style = Stroke(width = cellW * 0.15f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
  )
  drawPath(
    path = mainPath,
    color = Color(0xFF7DD3FC).copy(alpha = alpha * 0.95f),
    style = Stroke(width = cellW * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
  )
  drawPath(
    path = mainPath,
    color = Color.White.copy(alpha = alpha),
    style = Stroke(width = cellW * 0.032f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
  )
  // Secondary clinging sub-tendril fork
  val forkStartT = 0.42f
  val fx = start.x + dx * forkStartT
  val fy = start.y + dy * forkStartT
  val forkWobble = (if (seed % 2 == 0) 1f else -1f) * cellW * 0.24f * cos(phase * 3f + seed)
  val forkPath =
    Path().apply {
      moveTo(fx, fy)
      lineTo(fx + dx * 0.26f + nx * forkWobble, fy + dy * 0.26f + ny * forkWobble)
      lineTo(end.x + nx * forkWobble * 0.35f, end.y + ny * forkWobble * 0.35f)
    }
  drawPath(
    path = forkPath,
    color = Color(0xFFA78BFA).copy(alpha = alpha * 0.8f),
    style = Stroke(width = cellW * 0.045f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
  )
}

private fun DrawScope.drawViolentScourgeTile(
  center: Offset,
  cellW: Float,
  cellH: Float,
  phase: Float,
  intensity: Float,
) {
  val flicker = 0.82f + sin(phase * 3.8f) * 0.18f
  val baseR = cellW * 0.62f * flicker
  // Overflowing molten magma glow beyond chess square border
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        Color(0xFFFEF08A).copy(alpha = 0.62f * intensity),
        Color(0xFFEA580C).copy(alpha = 0.56f * intensity),
        Color(0xFF7F1D1D).copy(alpha = 0.42f * intensity),
        Color.Transparent,
      ),
      center = center,
      radius = baseR * 1.15f,
    ),
    radius = baseR * 1.15f,
    center = center,
  )
  // Jagged scorched earth cracks
  val crackColor = Color(0xFF450A0A).copy(alpha = 0.78f * intensity)
  val magmaColor = Color(0xFFFACC15).copy(alpha = 0.88f * intensity)
  for (i in 0 until 4) {
    val ang = i * (PI / 2.0) + 0.45 + (if (i % 2 == 0) 0.12 else -0.12)
    val midX = center.x + (cos(ang) * cellW * 0.25f).toFloat()
    val midY = center.y + (sin(ang) * cellH * 0.25f).toFloat()
    val endX = center.x + (cos(ang + 0.28) * cellW * 0.56f).toFloat()
    val endY = center.y + (sin(ang + 0.28) * cellH * 0.56f).toFloat()
    val crack = Path().apply {
      moveTo(center.x, center.y)
      lineTo(midX, midY)
      lineTo(endX, endY)
    }
    drawPath(crack, crackColor, style = Stroke(width = 4.2f, cap = StrokeCap.Round))
    drawPath(crack, magmaColor, style = Stroke(width = 1.6f, cap = StrokeCap.Round))
  }
  // Spiked violent flame tongues licking upward
  for (f in 0 until 3) {
    val fx = center.x + (f - 1) * cellW * 0.24f
    val spikeH = cellH * (0.34f + 0.16f * sin(phase * 4.5f + f * 1.9f)) * intensity
    val flame = Path().apply {
      moveTo(fx - cellW * 0.12f, center.y + cellH * 0.32f)
      lineTo(fx, center.y + cellH * 0.32f - spikeH * 1.55f)
      lineTo(fx + cellW * 0.12f, center.y + cellH * 0.32f)
      close()
    }
    drawPath(flame, Color(0xFFDC2626).copy(alpha = 0.72f * intensity))
    drawLine(
      color = Color(0xFFFEF08A).copy(alpha = 0.85f * intensity),
      start = Offset(fx, center.y + cellH * 0.28f),
      end = Offset(fx, center.y + cellH * 0.28f - spikeH),
      strokeWidth = 2.2f,
      cap = StrokeCap.Round,
    )
  }
}
