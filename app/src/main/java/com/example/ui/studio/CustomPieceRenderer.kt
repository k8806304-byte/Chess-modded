package com.example.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import com.example.chess.PieceColor
import com.example.studio.BuilderTool
import com.example.studio.CustomPiecePart
import com.example.studio.NormalizedPoint
import com.example.studio.PartFillRole
import com.example.ui.components.pieceColorsFor
import com.example.ui.theme.AmberGold
import kotlin.math.hypot

@Composable
fun CustomPieceGraphic(
  parts: List<CustomPiecePart>,
  color: PieceColor = PieceColor.WHITE,
  modifier: Modifier = Modifier,
  alpha: Float = 1f,
) {
  Canvas(modifier = modifier.fillMaxSize()) {
    drawCustomPieceParts(
      parts = parts,
      color = color,
      boxSize = minOf(size.width, size.height),
      alpha = alpha,
    )
  }
}

fun DrawScope.drawCustomPieceParts(
  parts: List<CustomPiecePart>,
  color: PieceColor,
  boxSize: Float,
  alpha: Float = 1f,
  highlightPartId: String? = null,
  isolateHighlight: Boolean = false,
) {
  if (parts.isEmpty() || boxSize <= 0f) return
  val scaleFactor = boxSize / 100f
  val (baseFill, baseStroke, baseDetail) = pieceColorsFor(color)
  val goldColor = AmberGold

  scale(scaleFactor, scaleFactor, pivot = Offset.Zero) {
    for (part in parts) {
      if (!part.visible || part.points.isEmpty()) continue
      val isHighlighted = part.id == highlightPartId
      val partAlpha =
        if (isolateHighlight && highlightPartId != null && !isHighlighted) alpha * 0.24f
        else alpha

      val customCol = part.customColorArgb?.let { Color(it) }
      val fillColor =
        (customCol
          ?: when (part.fillRole) {
            PartFillRole.PRIMARY_BODY -> baseFill
            PartFillRole.ACCENT_GOLD -> goldColor
            PartFillRole.OUTLINE_DETAIL -> baseDetail
          }).copy(alpha = partAlpha)
      val strokeColor =
        if (customCol != null && !part.filled) customCol.copy(alpha = partAlpha)
        else baseStroke.copy(alpha = partAlpha)
      val strokeStyle =
        Stroke(
          width = part.strokeWidth.coerceIn(1f, 8f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round,
        )

      if (
        part.mirrored &&
          part.filled &&
          !part.closed &&
          (part.tool == BuilderTool.CURVE || part.tool == BuilderTool.STRAIGHT) &&
          part.points.size >= 2
      ) {
        drawMirroredUnifiedPath(
          tool = part.tool,
          points = part.points,
          fillColor = fillColor,
          strokeColor = strokeColor,
          strokeStyle = strokeStyle,
        )
      } else {
        drawSinglePartGeometry(
          part = part,
          points = part.points,
          fillColor = fillColor,
          strokeColor = strokeColor,
          strokeStyle = strokeStyle,
        )
        if (part.mirrored) {
          val mirroredPts = part.points.map { NormalizedPoint(100f - it.x, it.y) }
          drawSinglePartGeometry(
            part = part,
            points = mirroredPts,
            fillColor = fillColor,
            strokeColor = strokeColor,
            strokeStyle = strokeStyle,
          )
        }
      }

      if (isHighlighted) {
        part.points.forEachIndexed { idx, pt ->
          val isLast = idx == part.points.lastIndex
          drawCircle(
            color = if (isLast) Color(0xFF22D3EE) else AmberGold,
            radius = if (isLast) 4.0f else 2.8f,
            center = Offset(pt.x, pt.y),
          )
          drawCircle(
            color = Color(0xFF14110F),
            radius = if (isLast) 1.8f else 1.3f,
            center = Offset(pt.x, pt.y),
          )
        }
      }
    }
  }
}

private fun DrawScope.drawMirroredUnifiedPath(
  tool: BuilderTool,
  points: List<NormalizedPoint>,
  fillColor: Color,
  strokeColor: Color,
  strokeStyle: Stroke,
) {
  val mirrorReversed = points.reversed().map { NormalizedPoint(100f - it.x, it.y) }
  val combined = points + mirrorReversed
  val path = buildOpenOrClosedPath(tool, combined, closed = true)
  drawPath(path, fillColor)

  val leftOutline = buildOpenOrClosedPath(tool, points, closed = false)
  val rightOutline = buildOpenOrClosedPath(tool, points.map { NormalizedPoint(100f - it.x, it.y) }, closed = false)
  drawPath(leftOutline, strokeColor, style = strokeStyle)
  drawPath(rightOutline, strokeColor, style = strokeStyle)
}

private fun buildOpenOrClosedPath(
  tool: BuilderTool,
  points: List<NormalizedPoint>,
  closed: Boolean,
): Path {
  return Path().apply {
    moveTo(points[0].x, points[0].y)
    if (tool == BuilderTool.STRAIGHT || points.size == 2) {
      for (i in 1 until points.size) {
        lineTo(points[i].x, points[i].y)
      }
    } else {
      for (i in 1 until points.size - 1) {
        val midX = (points[i].x + points[i + 1].x) * 0.5f
        val midY = (points[i].y + points[i + 1].y) * 0.5f
        quadraticTo(points[i].x, points[i].y, midX, midY)
      }
      val last = points.last()
      lineTo(last.x, last.y)
    }
    if (closed && points.size >= 3) close()
  }
}

private fun DrawScope.drawSinglePartGeometry(
  part: CustomPiecePart,
  points: List<NormalizedPoint>,
  fillColor: Color,
  strokeColor: Color,
  strokeStyle: Stroke,
) {
  if (points.isEmpty()) return
  when (part.tool) {
    BuilderTool.CIRCLE -> {
      val center = Offset(points[0].x, points[0].y)
      val radius =
        if (points.size >= 2) {
          hypot(points[1].x - points[0].x, points[1].y - points[0].y).coerceIn(3f, 45f)
        } else {
          10f
        }
      if (part.filled) {
        drawCircle(color = fillColor, radius = radius, center = center)
      }
      drawCircle(color = strokeColor, radius = radius, center = center, style = strokeStyle)
    }

    BuilderTool.BLOCK -> {
      val p0 = points[0]
      val p1 = points.getOrElse(1) { NormalizedPoint(p0.x + 22f, p0.y + 12f) }
      val left = minOf(p0.x, p1.x)
      val top = minOf(p0.y, p1.y)
      val w = kotlin.math.abs(p1.x - p0.x).coerceAtLeast(6f)
      val h = kotlin.math.abs(p1.y - p0.y).coerceAtLeast(6f)
      val r = CornerRadius(4f, 4f)
      if (part.filled) {
        drawRoundRect(color = fillColor, topLeft = Offset(left, top), size = Size(w, h), cornerRadius = r)
      }
      drawRoundRect(
        color = strokeColor,
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = r,
        style = strokeStyle,
      )
    }

    BuilderTool.STRAIGHT,
    BuilderTool.CURVE -> {
      if (points.size == 1) {
        drawCircle(color = strokeColor, radius = 3.2f, center = Offset(points[0].x, points[0].y))
        return
      }
      if (part.filled && points.size >= 3) {
        val fillPath = buildOpenOrClosedPath(part.tool, points, closed = true)
        drawPath(fillPath, fillColor)
      }
      val strokePath = buildOpenOrClosedPath(part.tool, points, closed = part.closed)
      drawPath(strokePath, strokeColor, style = strokeStyle)
    }
  }
}
