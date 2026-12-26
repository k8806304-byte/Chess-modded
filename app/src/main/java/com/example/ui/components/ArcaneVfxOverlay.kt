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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.chess.ArcherArrowVfxEvent
import com.example.chess.BoardCell
import com.example.chess.ClearanceVfxEvent
import com.example.chess.CustomSkillVfxEvent
import com.example.chess.FireballVfxEvent
import com.example.chess.PendingBombardment
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.RailgunVfxEvent
import com.example.chess.RogueAnnihilateVfxEvent
import com.example.chess.RogueHurlVfxEvent
import com.example.chess.RookReviveVfxEvent
import com.example.chess.SnipeVfxEvent
import com.example.chess.SplitBoardHazard
import com.example.chess.SplitVfxEvent
import com.example.chess.TrampleVfxEvent
import com.example.studio.AbilityTargetMode
import com.example.studio.FrameEffectKind
import com.example.studio.TimelineCategory
import com.example.studio.TimelineClip
import com.example.studio.TimelineEffectKind
import kotlin.math.atan2
import com.example.ui.theme.AmberGold
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.cos
import kotlin.math.sin

private enum class ArcaneMatchFrameStyle {
  WHITE_IFRAME,
  BW_IMPACT,
  NEGATIVE_SNAP,
  CRIMSON_PARRY,
  COMIC_SHATTER,
}

@Composable
fun ArcaneVfxOverlay(
  arcaneMode: Boolean,
  splitHazard: SplitBoardHazard?,
  halfBarrierCols: Set<Int>,
  pendingBombardments: List<PendingBombardment>,
  lastSplitVfx: SplitVfxEvent?,
  lastFireballVfx: FireballVfxEvent?,
  lastClearanceVfx: ClearanceVfxEvent?,
  lastTrampleVfx: TrampleVfxEvent? = null,
  lastSnipeVfx: SnipeVfxEvent?,
  lastRailgunVfx: RailgunVfxEvent?,
  lastCustomSkillVfx: CustomSkillVfxEvent? = null,
  lastRogueAnnihilateVfx: RogueAnnihilateVfxEvent? = null,
  lastRogueHurlVfx: RogueHurlVfxEvent? = null,
  lastRookReviveVfx: RookReviveVfxEvent? = null,
  activeTurnColor: PieceColor,
  rowBoundsY: (Int) -> Pair<Float, Float>,
  halfSeamSegmentForCol: (Int) -> Pair<Offset, Offset>,
  centerForCell: (BoardCell) -> Offset,
  cellRadiusPx: Float,
  modifier: Modifier = Modifier,
) {
  if (!arcaneMode && lastCustomSkillVfx == null) return

  val splitAnim = remember { Animatable(1f) }
  val fireballAnim = remember { Animatable(1f) }
  val clearanceAnim = remember { Animatable(1f) }
  val trampleAnim = remember { Animatable(1f) }
  val snipeAnim = remember { Animatable(1f) }
  val railgunAnim = remember { Animatable(1f) }
  val customSkillAnim = remember { Animatable(1f) }
  val annihilateAnim = remember { Animatable(1f) }
  val hurlAnim = remember { Animatable(1f) }
  val reviveAnim = remember { Animatable(1f) }
  val textMeasurer = rememberTextMeasurer()

  LaunchedEffect(lastSplitVfx?.id) {
    if (lastSplitVfx != null) {
      splitAnim.snapTo(0f)
      splitAnim.animateTo(1f, tween(durationMillis = 760, easing = LinearEasing))
    }
  }

  LaunchedEffect(lastFireballVfx?.id) {
    if (lastFireballVfx != null) {
      fireballAnim.snapTo(0f)
      fireballAnim.animateTo(1f, tween(durationMillis = 720, easing = FastOutSlowInEasing))
    }
  }

  LaunchedEffect(lastClearanceVfx?.id) {
    if (lastClearanceVfx != null) {
      clearanceAnim.snapTo(0f)
      clearanceAnim.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }
  }

  LaunchedEffect(lastTrampleVfx?.id) {
    if (lastTrampleVfx != null) {
      trampleAnim.snapTo(0f)
      trampleAnim.animateTo(1f, tween(durationMillis = 740, easing = FastOutSlowInEasing))
    }
  }

  LaunchedEffect(lastSnipeVfx?.id) {
    if (lastSnipeVfx != null) {
      snipeAnim.snapTo(0f)
      snipeAnim.animateTo(1f, tween(durationMillis = 680, easing = LinearEasing))
    }
  }

  LaunchedEffect(lastRailgunVfx?.id) {
    if (lastRailgunVfx != null) {
      railgunAnim.snapTo(0f)
      railgunAnim.animateTo(1f, tween(durationMillis = 740, easing = LinearEasing))
    }
  }

  LaunchedEffect(lastCustomSkillVfx?.id) {
    if (lastCustomSkillVfx != null) {
      val duration = lastCustomSkillVfx.ability.totalTimelineMs.coerceIn(400, 60_000)
      customSkillAnim.snapTo(0f)
      customSkillAnim.animateTo(1f, tween(durationMillis = duration, easing = LinearEasing))
    }
  }

  LaunchedEffect(lastRogueAnnihilateVfx?.id) {
    if (lastRogueAnnihilateVfx != null) {
      annihilateAnim.snapTo(0f)
      annihilateAnim.animateTo(1f, tween(durationMillis = 680, easing = LinearEasing))
    }
  }

  LaunchedEffect(lastRogueHurlVfx?.id) {
    if (lastRogueHurlVfx != null) {
      hurlAnim.snapTo(0f)
      hurlAnim.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
    }
  }

  LaunchedEffect(lastRookReviveVfx?.id) {
    if (lastRookReviveVfx != null) {
      reviveAnim.snapTo(0f)
      reviveAnim.animateTo(1f, tween(durationMillis = 760, easing = FastOutSlowInEasing))
    }
  }

  Canvas(modifier = modifier.fillMaxSize()) {
    // 1. Persistent Split Board Hazard Seam
    if (splitHazard != null && splitHazard.rows.isNotEmpty()) {
      val minR = splitHazard.rows.min()
      val maxR = splitHazard.rows.max()
      val (topY, _) = rowBoundsY(minR)
      val (_, bottomY) = rowBoundsY(maxR)
      val midY = (topY + bottomY) * 0.5f

      drawRect(
        color = Color.Black.copy(alpha = 0.30f),
        topLeft = Offset(0f, topY),
        size = Size(size.width, (bottomY - topY).coerceAtLeast(1f)),
      )
      drawLine(
        color = Color.White.copy(alpha = 0.88f),
        start = Offset(0f, midY),
        end = Offset(size.width, midY),
        strokeWidth = 3.2f,
      )
      drawLine(
        color = Color(0xFFEF4444).copy(alpha = 0.72f),
        start = Offset(0f, topY),
        end = Offset(size.width, topY),
        strokeWidth = 1.6f,
      )
      drawLine(
        color = Color(0xFFEF4444).copy(alpha = 0.72f),
        start = Offset(0f, bottomY),
        end = Offset(size.width, bottomY),
        strokeWidth = 1.6f,
      )
    }

    // 1b. Persistent Rook Half Barrier
    if (halfBarrierCols.isNotEmpty()) {
      val dashWhite = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
      for (col in halfBarrierCols) {
        val (segStart, segEnd) = halfSeamSegmentForCol(col)
        drawLine(Color.Black.copy(alpha = 0.92f), segStart, segEnd, strokeWidth = 4.4f, cap = StrokeCap.Butt)
        drawLine(
          color = Color.White.copy(alpha = 0.96f),
          start = segStart,
          end = segEnd,
          strokeWidth = 2.6f,
          cap = StrokeCap.Butt,
          pathEffect = dashWhite,
        )
        drawCircle(color = Color.White, radius = 3.2f, center = segStart)
        drawCircle(color = Color.Black, radius = 1.8f, center = segStart)
        drawCircle(color = Color.White, radius = 3.2f, center = segEnd)
        drawCircle(color = Color.Black, radius = 1.8f, center = segEnd)
      }
    }

    // 2. Persistent Red Circle Bombardment Warning Zones
    for (bomb in pendingBombardments) {
      for (cell in bomb.targetCells) {
        val c = centerForCell(cell)
        drawCircle(Color(0xFFEF4444).copy(alpha = 0.25f), radius = cellRadiusPx * 0.88f, center = c)
        drawCircle(Color(0xFFEF4444).copy(alpha = 0.94f), radius = cellRadiusPx * 0.88f, center = c, style = Stroke(width = 3f))
        drawCircle(Color(0xFFFCA5A5).copy(alpha = 0.78f), radius = cellRadiusPx * 0.50f, center = c, style = Stroke(width = 1.6f))
        drawLine(Color(0xFFFCA5A5).copy(alpha = 0.65f), Offset(c.x - cellRadiusPx, c.y), Offset(c.x + cellRadiusPx, c.y), strokeWidth = 1.2f)
        drawLine(Color(0xFFFCA5A5).copy(alpha = 0.65f), Offset(c.x, c.y - cellRadiusPx), Offset(c.x, c.y + cellRadiusPx), strokeWidth = 1.2f)

        val badge =
          textMeasurer.measure(
            text = "${bomb.turnsRemaining}",
            style = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color.White),
          )
        drawText(textLayoutResult = badge, topLeft = Offset(c.x - badge.size.width / 2f, c.y - badge.size.height / 2f))
      }
    }

    // 3. Split Chess I-Frames + Shatter
    val splitT = splitAnim.value
    if (lastSplitVfx != null && splitT < 1f) {
      val minR = lastSplitVfx.rows.minOrNull() ?: 3
      val maxR = lastSplitVfx.rows.maxOrNull() ?: 4
      val (topY, _) = rowBoundsY(minR)
      val (_, bottomY) = rowBoundsY(maxR)
      val midY = (topY + bottomY) * 0.5f

      when {
        splitT < 0.14f -> {
          drawArcaneMatchFrame(ArcaneMatchFrameStyle.WHITE_IFRAME, progress = splitT / 0.14f, focal = Offset(size.width * 0.5f, midY))
          drawLine(Color.Black, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 12f)
        }
        splitT < 0.36f -> {
          drawArcaneMatchFrame(ArcaneMatchFrameStyle.COMIC_SHATTER, progress = (splitT - 0.14f) / 0.22f, focal = Offset(size.width * 0.5f, midY))
          drawRect(Color.White, topLeft = Offset(0f, midY - 7f), size = Size(size.width, 14f))
          val tear =
            Path().apply {
              moveTo(0f, midY)
              for (i in 1..8) {
                val x = size.width * i / 8f
                val dy = if (i % 2 == 0) -18f else 18f
                lineTo(x, midY + dy)
              }
            }
          drawPath(tear, Color.Black, style = Stroke(width = 3.5f, join = StrokeJoin.Miter))
        }
        else -> {
          val fade = ((1f - splitT) / 0.64f).coerceIn(0f, 1f)
          drawRect(Color.White.copy(alpha = 0.32f * fade), topLeft = Offset(0f, topY), size = Size(size.width, (bottomY - topY).coerceAtLeast(2f)))
          drawLine(AmberGold.copy(alpha = 0.85f * fade), Offset(0f, midY), Offset(size.width, midY), strokeWidth = 10f * fade)
          drawLine(Color.White.copy(alpha = fade), Offset(0f, midY), Offset(size.width, midY), strokeWidth = 4f * fade)
        }
      }
    }

    // 4. Bombardment Fireball Volley
    val fireT = fireballAnim.value
    if (lastFireballVfx != null && fireT < 1f) {
      val origin = lastFireballVfx.fromCell?.let(centerForCell) ?: Offset(size.width / 2f, size.height / 2f)
      val travelT = (fireT / 0.56f).coerceIn(0f, 1f)
      val burstT = ((fireT - 0.56f) / 0.44f).coerceIn(0f, 1f)

      if (fireT in 0.54f..0.68f) {
        drawArcaneMatchFrame(ArcaneMatchFrameStyle.CRIMSON_PARRY, progress = (fireT - 0.54f) / 0.14f, focal = origin)
      }

      for (target in lastFireballVfx.targetCells) {
        val dst = centerForCell(target)
        if (fireT < 0.58f) {
          val cur = Offset(origin.x + (dst.x - origin.x) * travelT, origin.y + (dst.y - origin.y) * travelT)
          drawLine(Color(0xFFDC2626).copy(alpha = 0.65f), origin, cur, strokeWidth = 10f, cap = StrokeCap.Round)
          drawLine(Color(0xFFF97316).copy(alpha = 0.92f), origin, cur, strokeWidth = 4.5f, cap = StrokeCap.Round)
          drawCircle(
            brush = Brush.radialGradient(listOf(Color.White, AmberGold, Color(0xFFDC2626), Color.Transparent), center = cur, radius = cellRadiusPx * 0.85f),
            radius = cellRadiusPx * 0.85f,
            center = cur,
          )
        } else {
          val fade = (1f - burstT).coerceIn(0f, 1f)
          drawCircle(
            brush = Brush.radialGradient(
              listOf(Color.White.copy(alpha = fade), AmberGold.copy(alpha = 0.85f * fade), Color(0xFFEF4444).copy(alpha = 0.6f * fade), Color.Transparent),
              center = dst,
              radius = cellRadiusPx * (0.7f + burstT * 1.45f),
            ),
            radius = cellRadiusPx * (0.7f + burstT * 1.45f),
            center = dst,
          )
          drawCircle(Color.White.copy(alpha = fade * 0.9f), radius = cellRadiusPx * (0.5f + burstT * 1.6f), center = dst, style = Stroke(width = 3.5f * fade))
        }
      }
    }

    // 5. Queen Clearance (NO frame effects!)
    val clearT = clearanceAnim.value
    if (lastClearanceVfx != null && clearT < 1f && lastClearanceVfx.path.size >= 2) {
      val pts = lastClearanceVfx.path.map(centerForCell)
      val alpha = (1f - clearT).coerceIn(0f, 1f)

      val trailPath =
        Path().apply {
          moveTo(pts.first().x, pts.first().y)
          for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
        }
      drawPath(trailPath, Color(0xFF38BDF8).copy(alpha = 0.55f * alpha), style = Stroke(width = 14f * alpha + 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
      drawPath(trailPath, Color.White.copy(alpha = 0.96f * alpha), style = Stroke(width = 5.5f * alpha + 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))

      val ghostSize = cellRadiusPx * 1.55f
      val queenGhost = Piece(activeTurnColor, PieceType.QUEEN)
      for (i in 0 until pts.size - 1) {
        val p = pts[i]
        drawCircle(Color.White.copy(alpha = 0.82f * alpha), radius = cellRadiusPx * (0.55f + clearT * 0.8f), center = p, style = Stroke(width = 2.8f * alpha))
        if (i > 0) {
          val cr = cellRadiusPx * 0.65f
          drawLine(AmberGold.copy(alpha = alpha), Offset(p.x - cr, p.y - cr), Offset(p.x + cr, p.y + cr), strokeWidth = 3.5f * alpha, cap = StrokeCap.Round)
          drawLine(AmberGold.copy(alpha = alpha), Offset(p.x + cr, p.y - cr), Offset(p.x - cr, p.y + cr), strokeWidth = 3.5f * alpha, cap = StrokeCap.Round)
        }
        translate(left = p.x - ghostSize / 2f, top = p.y - ghostSize / 2f) {
          drawChessPiece(piece = queenGhost, boxSize = ghostSize, alpha = 0.45f * alpha)
        }
      }
    }

    // 5b. Knight / Horse Trample
    val trampleT = trampleAnim.value
    if (lastTrampleVfx != null && trampleT < 1f && lastTrampleVfx.path.size >= 2) {
      val pts = lastTrampleVfx.path.map(centerForCell)
      val alpha = (1f - trampleT).coerceIn(0f, 1f)
      val hoofDash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), trampleT * 36f)
      val tramplePath =
        Path().apply {
          moveTo(pts.first().x, pts.first().y)
          for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
        }
      drawPath(
        path = tramplePath,
        color = Color(0xFFF97316).copy(alpha = 0.65f * alpha),
        style = Stroke(width = 11f * alpha + 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = hoofDash),
      )
      drawPath(
        path = tramplePath,
        color = Color.White.copy(alpha = 0.90f * alpha),
        style = Stroke(width = 3.6f * alpha + 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
      val ghostSize = cellRadiusPx * 1.48f
      val knightGhost = Piece(activeTurnColor, PieceType.KNIGHT)
      for (i in 1 until pts.size - 1) {
        val p = pts[i]
        drawCircle(
          color = Color(0xFFF97316).copy(alpha = 0.72f * alpha),
          radius = cellRadiusPx * (0.48f + trampleT * 0.65f),
          center = p,
          style = Stroke(width = 3.2f * alpha),
        )
        translate(left = p.x - ghostSize / 2f, top = p.y - ghostSize / 2f) {
          drawChessPiece(piece = knightGhost, boxSize = ghostSize, alpha = 0.42f * alpha)
        }
      }
      lastTrampleVfx.killedCells.map(centerForCell).forEach { kp ->
        val cr = cellRadiusPx * 0.62f
        drawLine(Color(0xFFEF4444).copy(alpha = alpha), Offset(kp.x - cr, kp.y - cr), Offset(kp.x + cr, kp.y + cr), strokeWidth = 4.2f * alpha, cap = StrokeCap.Round)
        drawLine(Color(0xFFEF4444).copy(alpha = alpha), Offset(kp.x + cr, kp.y - cr), Offset(kp.x - cr, kp.y + cr), strokeWidth = 4.2f * alpha, cap = StrokeCap.Round)
      }
    }

    // 6. Bishop Snipe
    val snipeT = snipeAnim.value
    if (lastSnipeVfx != null && snipeT < 1f) {
      val origin = centerForCell(lastSnipeVfx.fromCell)
      val targets = lastSnipeVfx.targetCells.map(centerForCell)
      when {
        snipeT < 0.14f -> {
          drawArcaneMatchFrame(ArcaneMatchFrameStyle.WHITE_IFRAME, progress = snipeT / 0.14f, focal = origin)
          targets.forEach { dst ->
            drawLine(Color.Black, origin, dst, strokeWidth = 6f, cap = StrokeCap.Round)
            drawCircle(Color.Black, radius = cellRadiusPx * 0.78f, center = dst, style = Stroke(4f))
          }
        }
        snipeT < 0.36f -> {
          drawArcaneMatchFrame(ArcaneMatchFrameStyle.BW_IMPACT, progress = (snipeT - 0.14f) / 0.22f, focal = origin)
          targets.forEach { dst ->
            drawLine(Color.White, origin, dst, strokeWidth = 8f, cap = StrokeCap.Round)
            val r = cellRadiusPx * 0.74f
            drawLine(Color.White, Offset(dst.x - r, dst.y - r), Offset(dst.x + r, dst.y + r), strokeWidth = 4.5f)
            drawLine(Color.White, Offset(dst.x + r, dst.y - r), Offset(dst.x - r, dst.y + r), strokeWidth = 4.5f)
            drawCircle(Color.White, radius = cellRadiusPx * 0.92f, center = dst, style = Stroke(3.2f))
          }
        }
        else -> {
          val fade = ((1f - snipeT) / 0.64f).coerceIn(0f, 1f)
          targets.forEach { dst ->
            drawLine(Color(0xFF38BDF8).copy(alpha = 0.9f * fade), origin, dst, strokeWidth = 8f * fade, cap = StrokeCap.Round)
            drawLine(Color.White.copy(alpha = fade), origin, dst, strokeWidth = 3f * fade, cap = StrokeCap.Round)
            drawCircle(Color(0xFF38BDF8).copy(alpha = 0.75f * fade), radius = cellRadiusPx * (0.65f + (1f - fade) * 0.9f), center = dst, style = Stroke(width = 3.5f * fade))
            drawCircle(Color.White.copy(alpha = fade), radius = cellRadiusPx * (0.4f + (1f - fade) * 0.4f), center = dst, style = Stroke(width = 2f * fade))
          }
        }
      }
    }

    // 7. Bishop Straight Railgun
    val railT = railgunAnim.value
    if (lastRailgunVfx != null && railT < 1f && lastRailgunVfx.rayCells.isNotEmpty()) {
      val startPt = centerForCell(lastRailgunVfx.fromCell)
      val endPt = centerForCell(lastRailgunVfx.rayCells.last())
      when {
        railT < 0.14f -> {
          drawArcaneMatchFrame(ArcaneMatchFrameStyle.WHITE_IFRAME, progress = railT / 0.14f, focal = startPt)
          drawLine(Color.Black, startPt, endPt, strokeWidth = 12f, cap = StrokeCap.Round)
        }
        railT < 0.36f -> {
          drawArcaneMatchFrame(ArcaneMatchFrameStyle.CRIMSON_PARRY, progress = (railT - 0.14f) / 0.22f, focal = startPt)
          drawLine(Color.White, startPt, endPt, strokeWidth = 16f, cap = StrokeCap.Round)
          lastRailgunVfx.rayCells.forEach { cell ->
            val p = centerForCell(cell)
            drawCircle(Color.White, radius = cellRadiusPx * 0.72f, center = p, style = Stroke(3.2f))
          }
        }
        else -> {
          val fade = ((1f - railT) / 0.64f).coerceIn(0f, 1f)
          drawLine(Color(0xFF06B6D4).copy(alpha = 0.62f * fade), startPt, endPt, strokeWidth = 24f * fade, cap = StrokeCap.Round)
          drawLine(Color(0xFF22D3EE).copy(alpha = 0.90f * fade), startPt, endPt, strokeWidth = 14f * fade, cap = StrokeCap.Round)
          drawLine(Color.White.copy(alpha = fade), startPt, endPt, strokeWidth = 6f * fade, cap = StrokeCap.Round)
          lastRailgunVfx.rayCells.forEachIndexed { idx, cell ->
            val p = centerForCell(cell)
            drawCircle(
              color = (if (idx % 2 == 0) Color(0xFF22D3EE) else Color.White).copy(alpha = 0.78f * fade),
              radius = cellRadiusPx * (0.45f + (1f - fade) * 0.65f),
              center = p,
              style = Stroke(width = 2.6f * fade),
            )
          }
        }
      }
    }

    // 8. Custom Piece Timeline Skill VFX Playback (NO auto-POP fallback)
    val customT = customSkillAnim.value
    if (lastCustomSkillVfx != null && customT < 1f) {
      val clips = lastCustomSkillVfx.ability.timelineClips
      val totalMs = lastCustomSkillVfx.ability.totalTimelineMs.coerceIn(400, 60_000)
      val renderMs = (customT * totalMs).toInt()
      drawTimelineClipVfx(
        clips = clips,
        renderMs = renderMs,
        originPt = centerForCell(lastCustomSkillVfx.fromCell),
        targetPts = lastCustomSkillVfx.hitCells.map(centerForCell),
        cellPx = cellRadiusPx * 2.15f,
        liveOriginPt = centerForCell(lastCustomSkillVfx.endCell),
      )
    }

    // 9. King Rogue Mode: Annihilate Beam (Black outside + White inside, 3-cell wide laser, NO frame effect!)
    val annT = annihilateAnim.value
    if (lastRogueAnnihilateVfx != null && annT < 1f) {
      val startPt = centerForCell(lastRogueAnnihilateVfx.fromCell)
      val toPt = centerForCell(lastRogueAnnihilateVfx.toCell)
      val dx = toPt.x - startPt.x
      val dy = toPt.y - startPt.y
      val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
      val beamEnd = Offset(startPt.x + (dx / len) * (size.maxDimension * 1.45f), startPt.y + (dy / len) * (size.maxDimension * 1.45f))
      val reach = (annT * 2.8f).coerceAtMost(1f)
      val curEnd = Offset(startPt.x + (beamEnd.x - startPt.x) * reach, startPt.y + (beamEnd.y - startPt.y) * reach)
      val fade = (1f - ((annT - 0.35f) / 0.65f).coerceIn(0f, 1f))
      val cellW = cellRadiusPx * 2.0f
      // 3-cell wide outer pure Black laser + pure White core inside
      drawLine(
        color = Color.Black.copy(alpha = 0.96f * fade),
        start = startPt,
        end = curEnd,
        strokeWidth = (cellW * 3.0f) * (0.85f + fade * 0.15f),
        cap = StrokeCap.Round,
      )
      drawLine(
        color = Color.White.copy(alpha = 0.98f * fade),
        start = startPt,
        end = curEnd,
        strokeWidth = (cellW * 1.45f) * fade,
        cap = StrokeCap.Round,
      )
      lastRogueAnnihilateVfx.wakeCells.forEach { wc ->
        val p = centerForCell(wc)
        drawCircle(color = Color.Black.copy(alpha = 0.55f * fade), radius = cellRadiusPx * 0.72f, center = p)
        drawCircle(color = Color.White.copy(alpha = 0.85f * fade), radius = cellRadiusPx * 0.34f, center = p)
      }
    }

    // 10. King Rogue Mode: Hurl (piece launched fast from offscreen edge onto target!)
    val hurlT = hurlAnim.value
    if (lastRogueHurlVfx != null && hurlT < 1f) {
      val targetPt = centerForCell(lastRogueHurlVfx.targetCell)
      val startX = if (lastRogueHurlVfx.spawnEdgeCell.col < 0) -cellRadiusPx * 2.5f else size.width + cellRadiusPx * 2.5f
      val startPt = Offset(startX, targetPt.y)
      val travelT = (hurlT / 0.58f).coerceIn(0f, 1f)
      val pieceSize = cellRadiusPx * 1.9f
      if (hurlT < 0.62f) {
        val cur = Offset(startPt.x + (targetPt.x - startPt.x) * travelT, startPt.y + (targetPt.y - startPt.y) * travelT)
        drawLine(Color.White.copy(alpha = 0.78f), startPt, cur, strokeWidth = cellRadiusPx * 0.45f, cap = StrokeCap.Round)
        drawLine(Color.Black.copy(alpha = 0.55f), startPt, cur, strokeWidth = cellRadiusPx * 0.85f, cap = StrokeCap.Round)
        translate(left = cur.x - pieceSize / 2f, top = cur.y - pieceSize / 2f) {
          drawChessPiece(piece = lastRogueHurlVfx.hurledPiece, boxSize = pieceSize, alpha = 0.95f)
        }
      } else {
        val impT = ((hurlT - 0.62f) / 0.38f).coerceIn(0f, 1f)
        val fade = (1f - impT).coerceIn(0f, 1f)
        drawCircle(Color.White.copy(alpha = 0.90f * fade), radius = cellRadiusPx * (0.65f + impT * 1.3f), center = targetPt, style = Stroke(5f * fade))
        val cr = cellRadiusPx * 0.75f
        drawLine(Color(0xFFEF4444).copy(alpha = fade), Offset(targetPt.x - cr, targetPt.y - cr), Offset(targetPt.x + cr, targetPt.y + cr), strokeWidth = 5f * fade)
        drawLine(Color(0xFFEF4444).copy(alpha = fade), Offset(targetPt.x + cr, targetPt.y - cr), Offset(targetPt.x - cr, targetPt.y + cr), strokeWidth = 5f * fade)
      }
    }

    // 11. Rook Revive — glowing yellow golden pillar & radiant sunburst rings
    val revT = reviveAnim.value
    if (lastRookReviveVfx != null && revT < 1f) {
      val fade = if (revT < 0.25f) revT / 0.25f else ((1f - revT) / 0.75f).coerceIn(0f, 1f)
      lastRookReviveVfx.revivedCells.forEach { cell ->
        val pt = centerForCell(cell)
        val auraR = cellRadiusPx * (0.85f + revT * 1.05f)
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              Color(0xFFFFFFFF).copy(alpha = 0.90f * fade),
              Color(0xFFFEF08A).copy(alpha = 0.84f * fade),
              Color(0xFFFACC15).copy(alpha = 0.48f * fade),
              Color.Transparent,
            ),
            center = pt,
            radius = auraR,
          ),
          radius = auraR,
          center = pt,
        )
        // Rising golden sanctuary beam
        val beamW = cellRadiusPx * (1.25f - revT * 0.45f)
        val beamH = cellRadiusPx * (2.6f * (1f - revT * 0.25f))
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(
              Color.Transparent,
              Color(0xFFFEF08A).copy(alpha = 0.55f * fade),
              Color(0xFFFACC15).copy(alpha = 0.72f * fade),
              Color.Transparent,
            ),
            startY = pt.y - beamH,
            endY = pt.y + cellRadiusPx * 0.85f,
          ),
          topLeft = Offset(pt.x - beamW * 0.5f, pt.y - beamH),
          size = Size(beamW, beamH + cellRadiusPx * 0.85f),
        )
        drawCircle(
          color = Color(0xFFFEF08A).copy(alpha = 0.94f * fade),
          radius = cellRadiusPx * (0.45f + revT * 0.85f),
          center = pt,
          style = Stroke(width = 4.2f * fade + 1f),
        )
        drawCircle(
          color = AmberGold.copy(alpha = 0.82f * fade),
          radius = cellRadiusPx * (0.72f + revT * 1.15f),
          center = pt,
          style = Stroke(width = 2.6f * fade + 0.8f),
        )
        for (i in 0 until 8) {
          val ang = Math.toRadians(i * 45.0 + revT * 35.0)
          val sr = cellRadiusPx * (0.35f + revT * 0.95f)
          drawCircle(
            color = Color(0xFFFEF08A).copy(alpha = fade),
            radius = (3.5f * fade + 1f),
            center = Offset(pt.x + (cos(ang) * sr).toFloat(), pt.y + (sin(ang) * sr).toFloat()),
          )
        }
      }
    }
  }
}

/** Shared Timeline VFX renderer used by both match ArcaneVfxOverlay and AbilityBuilderPanel. */
fun DrawScope.drawTimelineClipVfx(
  clips: List<TimelineClip>,
  renderMs: Int,
  originPt: Offset,
  targetPts: List<Offset>,
  cellPx: Float,
  liveOriginPt: Offset = originPt,
) {
  val activeClips = clips.filter { renderMs in it.startMs..(it.startMs + it.durationMs) }
  if (activeClips.isEmpty()) return

  val activeImpactClips =
    activeClips.filter {
      it.category == TimelineCategory.FRAME_EFFECT &&
        (it.frameKind == FrameEffectKind.IMPACT_FRAME || it.frameKind == FrameEffectKind.SLASH_FRAME)
    }
  val impactWhiteActive = activeImpactClips.isNotEmpty()
  val invertActive =
    activeClips.any {
      it.category == TimelineCategory.FRAME_EFFECT && it.frameKind == FrameEffectKind.INVERT
    }

  // 1. Draw Impact / Slash Frame backdrop(s) first so VFX render white on top of the stark frame!
  for (clip in activeImpactClips) {
    val progress = ((renderMs - clip.startMs).toFloat() / clip.durationMs.coerceAtLeast(1)).coerceIn(0f, 1f)
    if (clip.frameKind == FrameEffectKind.SLASH_FRAME) {
      drawSlashFrameEffect(
        frameColor = Color(clip.accentHue.argb),
        progress = progress,
        focal = originPt,
      )
    } else {
      drawImpactFrameEffect(
        frameColor = Color(clip.accentHue.argb),
        progress = progress,
        focal = originPt,
      )
    }
  }

  // 2. Draw Effects (Beam, Pop) & Skills
  val activeEffectsAndSkills =
    activeClips
      .filter { it.category != TimelineCategory.FRAME_EFFECT }
      .sortedWith(compareBy<TimelineClip> { it.laneIndex }.thenBy { it.startMs })

  val baseTargets = targetPts.ifEmpty { listOf(originPt) }

  for (clip in activeEffectsAndSkills) {
    val progress = ((renderMs - clip.startMs).toFloat() / clip.durationMs.coerceAtLeast(1)).coerceIn(0f, 1f)
    val baseAccent = Color(clip.accentHue.argb)
    val accent = if (impactWhiteActive) Color.White else baseAccent

    when (clip.category) {
      TimelineCategory.EFFECT -> {
        val count = clip.multiple.coerceIn(1, 6)
        val expandedTargets = expandMultiTargets(baseTargets, count, cellPx)

        when (clip.effectKind) {
          TimelineEffectKind.BEAM -> {
            val fade = (1f - progress * 0.45f).coerceIn(0f, 1f)
            val spdScale = (clip.speed.coerceIn(10, 200) / 28f).coerceAtLeast(0.35f)
            val reach = if (clip.instant) 1f else (progress * spdScale).coerceAtMost(1f)
            val beamOrigin = if (clip.sourceToTargetPos) originPt else liveOriginPt
            val beamTargets = if (clip.sourceToTargetPos) listOf(baseTargets.last()) else expandedTargets
            beamTargets.forEachIndexed { idx, dst ->
              val spreadAngle = if (clip.sourceToTargetPos) 0f else (idx - (count - 1) * 0.5f) * 0.14f
              val startOff =
                if (clip.sourceToTargetPos) {
                  beamOrigin
                } else {
                  Offset(
                    beamOrigin.x + (cos(spreadAngle.toDouble()) * cellPx * 0.08f * idx).toFloat(),
                    beamOrigin.y + (sin(spreadAngle.toDouble()) * cellPx * 0.08f * idx).toFloat(),
                  )
                }
              val cur = Offset(startOff.x + (dst.x - startOff.x) * reach, startOff.y + (dst.y - startOff.y) * reach)
              val outerWidth = if (impactWhiteActive) 22f * fade else 18f * fade
              drawLine(accent.copy(alpha = 0.65f * fade), startOff, cur, strokeWidth = outerWidth, cap = StrokeCap.Round)
              drawLine(accent.copy(alpha = 0.96f * fade), startOff, cur, strokeWidth = 10f * fade, cap = StrokeCap.Round)
              drawLine(Color.White.copy(alpha = fade), startOff, cur, strokeWidth = 4.4f * fade, cap = StrokeCap.Round)
              if (reach >= 0.92f) {
                drawCircle(
                  Color.White.copy(alpha = fade * 0.90f),
                  radius = cellPx * (0.28f + progress * 0.35f),
                  center = dst,
                  style = Stroke(2.8f),
                )
              }
            }
          }

          TimelineEffectKind.POP -> {
            expandedTargets.forEachIndexed { idx, dst ->
              val stagger = ((progress - idx * 0.07f).coerceIn(0f, 1f))
              val fade = (1f - stagger).coerceIn(0f, 1f)
              if (fade > 0f) {
                drawPopBurstAt(dst, cellPx, stagger, fade, accent, forcePureWhite = impactWhiteActive)
              }
            }
          }

          TimelineEffectKind.GRAB -> {
            val dst = baseTargets.last()
            val mode = clip.grabMode.coerceIn(1, 3)
            val fade = (1f - progress * 0.28f).coerceIn(0f, 1f)
            val beamColor = if (impactWhiteActive) Color.White else accent
            when (mode) {
              1 -> {
                // 1: Throw — stays locked onto target for hold duration, then fires throw surge after hold
                if (progress < 0.72f) {
                  val holdP = progress / 0.72f
                  drawLine(beamColor.copy(alpha = 0.45f * fade), liveOriginPt, dst, strokeWidth = 12f, cap = StrokeCap.Round)
                  drawLine(Color.White.copy(alpha = 0.95f), liveOriginPt, dst, strokeWidth = 4.2f, cap = StrokeCap.Round)
                  val gripR = cellPx * (0.48f - holdP * 0.10f)
                  drawCircle(beamColor.copy(alpha = 0.92f), radius = gripR, center = dst, style = Stroke(3.6f))
                  drawCircle(Color.White.copy(alpha = 0.85f), radius = gripR * 0.64f, center = dst, style = Stroke(2.0f))
                } else {
                  val relP = (progress - 0.72f) / 0.28f
                  val relFade = (1f - relP).coerceIn(0f, 1f)
                  val dx = dst.x - liveOriginPt.x
                  val dy = dst.y - liveOriginPt.y
                  val pushEnd = Offset(dst.x + dx * (0.45f + relP * 0.9f), dst.y + dy * (0.45f + relP * 0.9f))
                  drawLine(beamColor.copy(alpha = 0.88f * relFade), dst, pushEnd, strokeWidth = 14f * relFade, cap = StrokeCap.Round)
                  drawLine(Color.White.copy(alpha = relFade), dst, pushEnd, strokeWidth = 5.5f * relFade, cap = StrokeCap.Round)
                  drawCircle(beamColor.copy(alpha = relFade), radius = cellPx * (0.42f + relP * 0.75f), center = pushEnd, style = Stroke(3.4f * relFade))
                }
              }

              2 -> {
                // 2: Pull — tether grips target and reels ghost rings back toward caster
                drawLine(beamColor.copy(alpha = 0.55f * fade), liveOriginPt, dst, strokeWidth = 10f * fade, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.92f * fade), liveOriginPt, dst, strokeWidth = 3.8f * fade, cap = StrokeCap.Round)
                for (ringIdx in 0..2) {
                  val frac = ((progress + ringIdx * 0.22f) % 1f)
                  val pt = Offset(dst.x + (liveOriginPt.x - dst.x) * frac, dst.y + (liveOriginPt.y - dst.y) * frac)
                  drawCircle(beamColor.copy(alpha = (1f - frac) * 0.9f), radius = cellPx * (0.36f - frac * 0.14f), center = pt, style = Stroke(3.0f))
                }
              }

              else -> {
                // 3: Hold — steady double containment tether + clamping diamond around target
                drawLine(beamColor.copy(alpha = 0.42f * fade), liveOriginPt, dst, strokeWidth = 11f * fade, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.90f * fade), liveOriginPt, dst, strokeWidth = 3.5f * fade, cap = StrokeCap.Round)
                val pulseR = cellPx * (0.46f + sin(progress * 18f) * 0.05f)
                val clampDiamond =
                  Path().apply {
                    moveTo(dst.x, dst.y - pulseR)
                    lineTo(dst.x + pulseR, dst.y)
                    lineTo(dst.x, dst.y + pulseR)
                    lineTo(dst.x - pulseR, dst.y)
                    close()
                  }
                drawPath(clampDiamond, beamColor.copy(alpha = 0.30f * fade))
                drawPath(clampDiamond, beamColor.copy(alpha = 0.95f * fade), style = Stroke(3.5f))
                drawCircle(Color.White.copy(alpha = 0.85f * fade), radius = pulseR * 0.62f, center = dst, style = Stroke(2.2f))
              }
            }
          }

          TimelineEffectKind.EXPANDING_CIRCLE -> {
            val circleColor = if (impactWhiteActive) Color.White else accent
            baseTargets.forEach { dst ->
              val radProgress =
                if (clip.freezePulse) {
                  when {
                    progress < 0.25f -> (progress / 0.25f) * 0.75f
                    progress < 0.85f -> 0.75f
                    else -> 0.75f + ((progress - 0.85f) / 0.15f) * 0.25f
                  }
                } else {
                  progress
                }
              val fade =
                if (clip.freezePulse && progress in 0.20f..0.85f) 0.95f
                else (1f - progress * 0.85f).coerceIn(0f, 1f)
              val outerR = cellPx * (0.28f + radProgress * 1.45f)
              drawCircle(
                color = circleColor.copy(alpha = 0.22f * fade),
                radius = outerR,
                center = dst,
              )
              drawCircle(
                color = circleColor.copy(alpha = 0.96f * fade),
                radius = outerR,
                center = dst,
                style = Stroke(width = 4.6f * fade + 1.2f),
              )
              drawCircle(
                color = Color.White.copy(alpha = 0.90f * fade),
                radius = outerR * 0.68f,
                center = dst,
                style = Stroke(width = 2.4f * fade),
              )
              if (clip.freezePulse) {
                // Crystalline frost ticks when Frozen is enabled
                for (i in 0 until 6) {
                  val ang = Math.toRadians(i * 60.0)
                  val sx = dst.x + (cos(ang) * outerR * 0.84f).toFloat()
                  val sy = dst.y + (sin(ang) * outerR * 0.84f).toFloat()
                  val ex = dst.x + (cos(ang) * outerR * 1.08f).toFloat()
                  val ey = dst.y + (sin(ang) * outerR * 1.08f).toFloat()
                  drawLine(Color.White.copy(alpha = fade), Offset(sx, sy), Offset(ex, ey), strokeWidth = 2.5f, cap = StrokeCap.Round)
                }
              }
            }
          }

          TimelineEffectKind.ENCIRCLE -> {
            val circleColor = if (impactWhiteActive) Color.White else accent
            val spdScale = (clip.speed.coerceIn(10, 200) / 50f).coerceIn(0.2f, 4f)
            val shrinkT = (progress * spdScale).coerceIn(0f, 1f)
            val startR = cellPx * (0.55f + clip.circleSize.coerceIn(1, 6) * 0.35f)
            val curR = (startR * (1f - shrinkT)).coerceAtLeast(cellPx * 0.04f)
            val fade =
              if (shrinkT < 0.85f) 0.96f
              else ((1f - shrinkT) / 0.15f).coerceIn(0.25f, 0.96f)
            val centers = if (clip.toSelf) listOf(liveOriginPt) else baseTargets
            centers.forEach { center ->
              drawCircle(
                color = circleColor.copy(alpha = 0.18f * fade),
                radius = curR,
                center = center,
              )
              drawCircle(
                color = circleColor.copy(alpha = fade),
                radius = curR,
                center = center,
                style = Stroke(width = 4.4f),
              )
              drawCircle(
                color = Color.White.copy(alpha = 0.88f * fade),
                radius = curR * 0.88f,
                center = center,
                style = Stroke(width = 2.0f),
              )
              if (shrinkT > 0.78f) {
                val pinchAlpha = ((shrinkT - 0.78f) / 0.22f).coerceIn(0f, 1f)
                drawCircle(
                  color = Color.White.copy(alpha = 0.92f * pinchAlpha),
                  radius = cellPx * (0.20f * (1.1f - pinchAlpha * 0.6f)),
                  center = center,
                )
              }
            }
          }

          TimelineEffectKind.SWIRL -> {
            val mainColor = if (impactWhiteActive) Color.White else accent
            val sideColor = if (impactWhiteActive) Color.White else Color(clip.secondaryAccentHue.argb)
            val fade = (1f - progress * 0.25f).coerceIn(0.25f, 1f)
            val maxR = cellPx * (0.44f + clip.circleSize.coerceIn(1, 6) * 0.08f)
            val swirlCenters =
              when (clip.targetMode) {
                AbilityTargetMode.NEAR -> if (clip.isRanger) baseTargets else listOf(liveOriginPt) + baseTargets.take(2)
                AbilityTargetMode.TARGET -> baseTargets.take(clip.targetCount.coerceIn(1, 5))
                AbilityTargetMode.RANDOM -> baseTargets.take(clip.targetCount.coerceIn(1, 10))
              }
            swirlCenters.forEach { center ->
              // Soft dual-color base halo around the piece
              drawCircle(
                brush = Brush.radialGradient(
                  listOf(mainColor.copy(alpha = 0.30f * fade), sideColor.copy(alpha = 0.18f * fade), Color.Transparent),
                  center = center,
                  radius = maxR * 1.18f,
                ),
                radius = maxR * 1.18f,
                center = center,
              )
              // Two interleaved counter-phase spirals using Main color & Side color
              for (arm in 0..3) {
                val armColor = if (arm % 2 == 0) mainColor else sideColor
                val baseAngle = arm * 90.0 + progress * 540.0
                val spiral =
                  Path().apply {
                    for (k in 0..14) {
                      val t = k / 14f
                      val r = maxR * (0.18f + t * 0.85f)
                      val rad = Math.toRadians(baseAngle + t * 210.0)
                      val px = center.x + (cos(rad) * r).toFloat()
                      val py = center.y + (sin(rad) * r).toFloat()
                      if (k == 0) moveTo(px, py) else lineTo(px, py)
                    }
                  }
                drawPath(
                  path = spiral,
                  color = armColor.copy(alpha = 0.92f * fade),
                  style = Stroke(width = 4.6f, cap = StrokeCap.Round),
                )
                drawPath(
                  path = spiral,
                  color = Color.White.copy(alpha = 0.55f * fade),
                  style = Stroke(width = 1.6f, cap = StrokeCap.Round),
                )
              }
              drawCircle(
                color = lerp(mainColor, sideColor, (sin(progress * 10f) * 0.5f + 0.5f)).copy(alpha = 0.85f * fade),
                radius = cellPx * 0.12f,
                center = center,
              )
            }
          }

          TimelineEffectKind.AURA -> {
            val auraColor = if (impactWhiteActive) Color.White else accent
            val pulse = 0.85f + sin(progress * 12f) * 0.15f
            val baseR = cellPx * (0.42f + clip.circleSize.coerceIn(1, 6) * 0.24f) * pulse
            val fade = (1f - progress * 0.45f).coerceIn(0.15f, 1f)
            val centers = if (clip.toSelf) listOf(liveOriginPt) else baseTargets
            centers.forEach { center ->
              drawCircle(
                brush = Brush.radialGradient(
                  listOf(auraColor.copy(alpha = 0.48f * fade), auraColor.copy(alpha = 0.18f * fade), Color.Transparent),
                  center = center,
                  radius = baseR,
                ),
                radius = baseR,
                center = center,
              )
              drawCircle(
                color = auraColor.copy(alpha = 0.92f * fade),
                radius = baseR * 0.78f,
                center = center,
                style = Stroke(width = 3.2f),
              )
              drawCircle(
                color = Color.White.copy(alpha = 0.82f * fade),
                radius = baseR * 0.56f,
                center = center,
                style = Stroke(width = 1.6f),
              )
            }
          }

          TimelineEffectKind.RAY -> {
            val rayColor = if (impactWhiteActive) Color.White else accent
            val fade = (1f - progress * 0.65f).coerceIn(0.1f, 1f)
            val spearCount = clip.multiple.coerceIn(1, 6)
            baseTargets.forEach { center ->
              val reach = cellPx * (0.65f + progress * 0.95f)
              for (i in 0 until spearCount) {
                val angle = Math.toRadians(i * (360.0 / spearCount) + progress * 45.0)
                val sx = center.x - (cos(angle) * reach).toFloat()
                val sy = center.y - (sin(angle) * reach).toFloat()
                val ex = center.x + (cos(angle) * reach).toFloat()
                val ey = center.y + (sin(angle) * reach).toFloat()
                drawLine(rayColor.copy(alpha = 0.68f * fade), Offset(sx, sy), Offset(ex, ey), strokeWidth = 10f * fade, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = fade), Offset(sx, sy), Offset(ex, ey), strokeWidth = 3.6f * fade, cap = StrokeCap.Round)
              }
              drawCircle(Color.White.copy(alpha = fade), radius = cellPx * 0.22f, center = center)
            }
          }

          TimelineEffectKind.SLASH -> {
            val slashColor = if (impactWhiteActive) Color.White else accent
            val slashCount = clip.multiple.coerceIn(1, 6)
            baseTargets.forEach { center ->
              for (s in 0 until slashCount) {
                val localP = ((progress * 1.35f) - s * 0.14f).coerceIn(0f, 1f)
                if (localP <= 0f) continue
                val fade = (1f - localP * 0.72f).coerceIn(0.08f, 1f)
                val ang = Math.toRadians(-38.0 + s * 52.0)
                val span = cellPx * (0.82f + (s % 2) * 0.18f)
                val dx = (cos(ang) * span).toFloat()
                val dy = (sin(ang) * span).toFloat()
                val p1 = Offset(center.x - dx, center.y - dy)
                val p2 = Offset(center.x + dx, center.y + dy)
                val tip = Offset(p1.x + (p2.x - p1.x) * localP.coerceAtMost(1f), p1.y + (p2.y - p1.y) * localP.coerceAtMost(1f))
                drawLine(slashColor.copy(alpha = 0.75f * fade), p1, tip, strokeWidth = 12f * fade, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = fade), p1, tip, strokeWidth = 4.2f * fade, cap = StrokeCap.Round)
              }
            }
          }

          TimelineEffectKind.LIGHTNING -> {
            val boltColor = if (impactWhiteActive) Color.White else accent
            val fade = (1f - progress * 0.55f).coerceIn(0.12f, 1f)
            val branches = clip.multiple.coerceIn(1, 6)
            baseTargets.forEachIndexed { tIdx, dst ->
              for (b in 0 until branches) {
                val bolt =
                  Path().apply {
                    moveTo(liveOriginPt.x, liveOriginPt.y)
                    val segs = 5
                    for (step in 1 until segs) {
                      val frac = step.toFloat() / segs
                      val jitter = (((step * 17 + b * 31 + tIdx * 13 + (progress * 10f).toInt()) % 9) - 4) * cellPx * 0.09f
                      val bx = liveOriginPt.x + (dst.x - liveOriginPt.x) * frac + jitter
                      val by = liveOriginPt.y + (dst.y - liveOriginPt.y) * frac - jitter * 0.7f
                      lineTo(bx, by)
                    }
                    lineTo(dst.x, dst.y)
                  }
                drawPath(bolt, boltColor.copy(alpha = 0.78f * fade), style = Stroke(width = 7.5f * fade, cap = StrokeCap.Round, join = StrokeJoin.Miter))
                drawPath(bolt, Color.White.copy(alpha = fade), style = Stroke(width = 2.6f * fade, cap = StrokeCap.Round, join = StrokeJoin.Miter))
              }
              drawCircle(boltColor.copy(alpha = 0.45f * fade), radius = cellPx * 0.46f, center = dst)
            }
          }

          TimelineEffectKind.VORTEX -> {
            val vortexColor = if (impactWhiteActive) Color.White else accent
            val fade = (1f - progress * 0.35f).coerceIn(0.15f, 1f)
            val maxR = cellPx * (0.6f + clip.circleSize.coerceIn(1, 6) * 0.32f)
            val centers = if (clip.toSelf) listOf(liveOriginPt) else baseTargets
            centers.forEach { center ->
              drawCircle(vortexColor.copy(alpha = 0.24f * fade), radius = maxR * (1f - progress * 0.35f), center = center)
              for (arm in 0..3) {
                val spiral =
                  Path().apply {
                    val baseAng = arm * 90.0 + progress * 420.0
                    for (k in 0..10) {
                      val t = k / 10f
                      val r = maxR * (1f - t * 0.85f)
                      val rad = Math.toRadians(baseAng + k * 24.0)
                      val px = center.x + (cos(rad) * r).toFloat()
                      val py = center.y + (sin(rad) * r).toFloat()
                      if (k == 0) moveTo(px, py) else lineTo(px, py)
                    }
                  }
                drawPath(spiral, vortexColor.copy(alpha = 0.88f * fade), style = Stroke(width = 3.8f, cap = StrokeCap.Round))
              }
              drawCircle(Color.White.copy(alpha = fade), radius = cellPx * 0.16f, center = center)
            }
          }

          TimelineEffectKind.METEOR -> {
            val meteorColor = if (impactWhiteActive) Color.White else accent
            val impactScale = (0.6f + clip.circleSize.coerceIn(1, 6) * 0.28f)
            baseTargets.forEach { dst ->
              if (progress < 0.55f) {
                val fallT = progress / 0.55f
                val skyStart = Offset(dst.x - cellPx * 2.2f, dst.y - cellPx * 2.6f)
                val cur = Offset(skyStart.x + (dst.x - skyStart.x) * fallT, skyStart.y + (dst.y - skyStart.y) * fallT)
                drawLine(meteorColor.copy(alpha = 0.72f), skyStart, cur, strokeWidth = 14f, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.95f), skyStart, cur, strokeWidth = 5f, cap = StrokeCap.Round)
                drawCircle(
                  brush = Brush.radialGradient(listOf(Color.White, meteorColor, Color.Transparent), center = cur, radius = cellPx * 0.55f),
                  radius = cellPx * 0.55f,
                  center = cur,
                )
              } else {
                val blastT = (progress - 0.55f) / 0.45f
                val fade = (1f - blastT).coerceIn(0f, 1f)
                val r = cellPx * (0.45f + blastT * impactScale)
                drawCircle(meteorColor.copy(alpha = 0.34f * fade), radius = r, center = dst)
                drawCircle(meteorColor.copy(alpha = fade), radius = r, center = dst, style = Stroke(width = 5f * fade + 1.2f))
                drawCircle(Color.White.copy(alpha = fade), radius = r * 0.52f, center = dst, style = Stroke(width = 2.5f * fade))
              }
            }
          }

          TimelineEffectKind.NOVA -> {
            val novaColor = if (impactWhiteActive) Color.White else accent
            val fade = (1f - progress * 0.75f).coerceIn(0.08f, 1f)
            val reach = cellPx * (0.42f + progress * (0.5f + clip.circleSize.coerceIn(1, 6) * 0.25f))
            baseTargets.forEach { center ->
              drawCircle(
                brush = Brush.radialGradient(listOf(Color.White.copy(alpha = fade), novaColor.copy(alpha = 0.65f * fade), Color.Transparent), center = center, radius = reach),
                radius = reach,
                center = center,
              )
              for (i in 0 until 8) {
                val rad = Math.toRadians(i * 45.0 + progress * 30.0)
                val tipR = if (i % 2 == 0) reach * 1.18f else reach * 0.76f
                drawLine(
                  color = Color.White.copy(alpha = fade),
                  start = center,
                  end = Offset(center.x + (cos(rad) * tipR).toFloat(), center.y + (sin(rad) * tipR).toFloat()),
                  strokeWidth = if (i % 2 == 0) 4.2f * fade else 2.2f * fade,
                  cap = StrokeCap.Round,
                )
              }
              drawCircle(novaColor.copy(alpha = fade), radius = reach * 0.85f, center = center, style = Stroke(width = 3.2f * fade))
            }
          }

          null -> Unit
        }
      }

      // Skills have NO built-in VFX (visual effects come strictly from Effect & Frame Effects clips)
      TimelineCategory.SKILL -> Unit

      TimelineCategory.FRAME_EFFECT -> Unit
    }
  }

  // 3. Draw Invert Frame Effect LAST on the offscreen-composited board canvas so ONLY board + pieces + effects invert (GUI stays normal)!
  if (invertActive) {
    drawRect(color = Color.White, blendMode = BlendMode.Difference)
  }
}

private fun expandMultiTargets(
  baseTargets: List<Offset>,
  count: Int,
  cellPx: Float,
): List<Offset> {
  if (count <= 1) return baseTargets
  val out = mutableListOf<Offset>()
  for (i in 0 until maxOf(count, baseTargets.size)) {
    val anchor = baseTargets[i % baseTargets.size]
    val pass = i / baseTargets.size
    if (pass == 0 && i < baseTargets.size) {
      out.add(anchor)
    } else {
      val ang = Math.toRadians((i * 72.0) + 24.0)
      val dist = cellPx * (0.58f + (pass * 0.25f))
      out.add(Offset(anchor.x + (cos(ang) * dist).toFloat(), anchor.y + (sin(ang) * dist).toFloat()))
    }
  }
  return out.take(maxOf(count, baseTargets.size))
}

private fun DrawScope.drawPopBurstAt(
  center: Offset,
  cellPx: Float,
  progress: Float,
  fade: Float,
  accent: Color,
  forcePureWhite: Boolean = false,
) {
  val snapScale = if (progress < 0.25f) progress / 0.25f * 1.15f else 1.15f - (progress - 0.25f) * 0.3f
  val coreR = cellPx * 0.38f * snapScale.coerceAtLeast(0.1f)
  val burstColor = if (forcePureWhite) Color.White else accent
  drawCircle(color = burstColor.copy(alpha = 0.36f * fade), radius = coreR * 1.45f, center = center)
  drawCircle(color = burstColor.copy(alpha = 0.96f * fade), radius = coreR, center = center, style = Stroke(width = 4.2f * fade + 1f))
  drawCircle(color = Color.White.copy(alpha = 0.95f * fade), radius = coreR * 0.48f, center = center)
  for (i in 0 until 8) {
    val rad = Math.toRadians(i * 45.0)
    val d1 = cellPx * (0.35f + progress * 0.55f)
    val d2 = cellPx * (0.58f + progress * 0.80f)
    drawLine(
      color = burstColor.copy(alpha = fade),
      start = Offset(center.x + (cos(rad) * d1).toFloat(), center.y + (sin(rad) * d1).toFloat()),
      end = Offset(center.x + (cos(rad) * d2).toFloat(), center.y + (sin(rad) * d2).toFloat()),
      strokeWidth = 3.6f * fade + 1f,
      cap = StrokeCap.Round,
    )
    drawCircle(
      color = Color.White.copy(alpha = fade * 0.92f),
      radius = (3.5f * fade + 1.5f),
      center = Offset(center.x + (cos(rad + 0.2) * (d2 + 4f)).toFloat(), center.y + (sin(rad + 0.2) * (d2 + 4f)).toFloat()),
    )
  }
}

private fun DrawScope.drawImpactFrameEffect(
  frameColor: Color,
  progress: Float,
  focal: Offset,
) {
  val p = progress.coerceIn(0f, 1f)
  val isBrightFrame = (frameColor.red + frameColor.green + frameColor.blue) / 3f > 0.72f
  val contrastLine = if (isBrightFrame) Color.Black else Color.White

  // Split-second stark white inversion spike on frame 0..0.14 before locking onto stark impact silhouette
  if (p < 0.14f) {
    drawRect(color = contrastLine.copy(alpha = 0.96f))
    drawRect(color = frameColor.copy(alpha = 0.85f), topLeft = Offset(0f, focal.y - 6f), size = Size(size.width, 12f))
    drawCircle(color = frameColor, radius = size.minDimension * (0.14f - p) * 2.2f, center = focal, style = Stroke(width = 6f))
    return
  }

  // Stark high-contrast anime silhouette backdrop (Pop & Beam render white over this)
  drawRect(color = frameColor.copy(alpha = 0.97f))

  // Asymmetric thick & razor-thin manga speedlines converging onto impact focal
  for (i in 0 until 28) {
    val jitter = ((i * 37) % 11) - 5
    val ang = i * (360.0 / 28.0) + jitter * 0.8 + p * 8.0
    val rad = Math.toRadians(ang)
    val isMajor = i % 4 == 0
    val inner = size.minDimension * (if (isMajor) 0.10f else 0.22f + (i % 3) * 0.05f)
    val outer = size.minDimension * 0.98f
    drawLine(
      color = contrastLine.copy(alpha = if (isMajor) 0.94f else if (i % 2 == 0) 0.58f else 0.26f),
      start = Offset(focal.x + (cos(rad) * inner).toFloat(), focal.y + (sin(rad) * inner).toFloat()),
      end = Offset(focal.x + (cos(rad) * outer).toFloat(), focal.y + (sin(rad) * outer).toFloat()),
      strokeWidth = if (isMajor) 6.4f * (1f - p * 0.3f) else 1.8f,
      cap = StrokeCap.Round,
    )
  }

  // Jagged starburst shatter polygon
  val star =
    Path().apply {
      for (i in 0 until 16) {
        val rad = Math.toRadians(i * 22.5 + p * 6.0)
        val spikeScale = if (i % 4 == 0) 0.34f else if (i % 2 == 0) 0.21f else 0.06f
        val rr = size.minDimension * (spikeScale + p * 0.09f)
        val px = focal.x + (cos(rad) * rr).toFloat()
        val py = focal.y + (sin(rad) * rr).toFloat()
        if (i == 0) moveTo(px, py) else lineTo(px, py)
      }
      close()
    }
  drawPath(star, contrastLine.copy(alpha = 0.22f))
  drawPath(star, contrastLine.copy(alpha = 0.96f), style = Stroke(width = 3.8f, join = StrokeJoin.Miter))

  // Expanding fracture shockwave ring & sharp cross slash
  drawCircle(
    color = contrastLine.copy(alpha = (1f - p) * 0.9f),
    radius = size.minDimension * (0.12f + p * 0.42f),
    center = focal,
    style = Stroke(width = (5.5f * (1f - p * 0.5f)).coerceAtLeast(1.5f)),
  )
  val slashR = size.minDimension * 0.46f
  drawLine(
    color = contrastLine.copy(alpha = 0.95f),
    start = Offset(focal.x - slashR, focal.y + slashR * 0.42f),
    end = Offset(focal.x + slashR, focal.y - slashR * 0.42f),
    strokeWidth = (8.5f * (1f - p * 0.45f)).coerceAtLeast(2.2f),
    cap = StrokeCap.Round,
  )
  drawCircle(color = contrastLine, radius = size.minDimension * 0.045f * (1f - p * 0.4f), center = focal)
}

private fun DrawScope.drawSlashFrameEffect(
  frameColor: Color,
  progress: Float,
  focal: Offset,
) {
  val p = progress.coerceIn(0f, 1f)
  val isBright = (frameColor.red + frameColor.green + frameColor.blue) / 3f > 0.72f
  val edgeColor = if (isBright) Color.Black else Color.White
  drawRect(color = frameColor.copy(alpha = 0.92f * (1f - p * 0.25f)))
  val span = size.maxDimension * 0.9f
  val p1 = Offset(focal.x - span * 0.65f, focal.y + span * 0.48f)
  val p2 = Offset(focal.x + span * 0.65f, focal.y - span * 0.48f)
  drawLine(edgeColor, p1, p2, strokeWidth = 22f * (1f - p * 0.4f), cap = StrokeCap.Round)
  drawLine(frameColor, p1, p2, strokeWidth = 7f * (1f - p * 0.4f), cap = StrokeCap.Round)
  drawCircle(edgeColor.copy(alpha = 1f - p), radius = size.minDimension * (0.12f + p * 0.32f), center = focal, style = Stroke(width = 4f))
}

private fun DrawScope.drawArcaneMatchFrame(
  kind: ArcaneMatchFrameStyle,
  progress: Float,
  focal: Offset,
) {
  val p = progress.coerceIn(0f, 1f)
  when (kind) {
    ArcaneMatchFrameStyle.WHITE_IFRAME -> {
      drawRect(color = Color.White.copy(alpha = 0.94f - p * 0.22f))
      val ringR = size.minDimension * (0.14f + p * 0.46f)
      drawCircle(color = Color.Black.copy(alpha = 0.72f), radius = ringR, center = focal, style = Stroke(width = 5f * (1f - p * 0.5f)))
      drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = ringR * 0.62f, center = focal, style = Stroke(width = 2.2f))
      val span = size.minDimension * 0.42f
      drawLine(Color.Black.copy(alpha = 0.45f), Offset(focal.x - span, focal.y), Offset(focal.x + span, focal.y), strokeWidth = 2f)
      drawLine(Color.Black.copy(alpha = 0.45f), Offset(focal.x, focal.y - span), Offset(focal.x, focal.y + span), strokeWidth = 2f)
      val m = size.minDimension * 0.06f
      drawRect(Color.Black.copy(alpha = 0.85f), topLeft = Offset(m, m), size = Size(size.width - m * 2f, size.height - m * 2f), style = Stroke(width = 3.5f))
    }

    ArcaneMatchFrameStyle.BW_IMPACT -> drawImpactFrameEffect(Color.Black, p, focal)

    ArcaneMatchFrameStyle.NEGATIVE_SNAP -> {
      drawRect(color = Color(0xFFE2E8F0).copy(alpha = 0.84f))
      drawRect(color = Color(0xFF22D3EE).copy(alpha = 0.45f), topLeft = Offset(size.width * 0.03f, size.height * 0.04f), size = Size(size.width * 0.94f, size.height * 0.92f), style = Stroke(width = 5f))
      drawRect(color = Color(0xFFEF4444).copy(alpha = 0.45f), topLeft = Offset(size.width * 0.05f, size.height * 0.04f), size = Size(size.width * 0.90f, size.height * 0.92f), style = Stroke(width = 5f))
      drawRect(color = Color.Black, topLeft = Offset(size.width * 0.04f, size.height * 0.04f), size = Size(size.width * 0.92f, size.height * 0.92f), style = Stroke(width = 7f))
      drawLine(Color.Black, Offset(0f, focal.y), Offset(size.width, focal.y), strokeWidth = 4f)
    }

    ArcaneMatchFrameStyle.CRIMSON_PARRY -> {
      drawRect(color = Color(0xFF140306).copy(alpha = 0.90f))
      val slashLen = size.minDimension * 0.82f
      drawLine(Color(0xFFEF4444), Offset(focal.x - slashLen * 0.62f, focal.y + slashLen * 0.46f), Offset(focal.x + slashLen * 0.62f, focal.y - slashLen * 0.46f), strokeWidth = 16f * (1f - p * 0.35f), cap = StrokeCap.Round)
      drawLine(Color.White, Offset(focal.x - slashLen * 0.54f, focal.y + slashLen * 0.40f), Offset(focal.x + slashLen * 0.54f, focal.y - slashLen * 0.40f), strokeWidth = 5.5f, cap = StrokeCap.Round)
    }

    ArcaneMatchFrameStyle.COMIC_SHATTER -> {
      drawRect(color = Color(0xFF09090B).copy(alpha = 0.88f))
      for (i in 0 until 10) {
        val a1 = Math.toRadians(i * 36.0 + p * 8.0)
        val a2 = Math.toRadians(i * 36.0 + 16.0 + p * 8.0)
        val rInner = size.minDimension * (0.04f + p * 0.08f)
        val rOuter = size.minDimension * 0.84f
        val shard =
          Path().apply {
            moveTo(focal.x + (cos(a1) * rInner).toFloat(), focal.y + (sin(a1) * rInner).toFloat())
            lineTo(focal.x + (cos(a1) * rOuter).toFloat(), focal.y + (sin(a1) * rOuter).toFloat())
            lineTo(focal.x + (cos(a2) * rOuter).toFloat(), focal.y + (sin(a2) * rOuter).toFloat())
            close()
          }
        drawPath(shard, Color.White.copy(alpha = if (i % 2 == 0) 0.88f else 0.32f))
        drawPath(shard, Color.Black, style = Stroke(width = 2.2f, join = StrokeJoin.Miter))
      }
      drawCircle(Color.White, radius = size.minDimension * (0.06f + p * 0.08f), center = focal)
    }
  }
}
