package com.example.ui.components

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
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.studio.CustomPieceModel
import com.example.ui.studio.drawCustomPieceParts
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BlackPieceDetail
import com.example.ui.theme.BlackPieceFill
import com.example.ui.theme.BlackPieceStroke
import com.example.ui.theme.BluePieceDetail
import com.example.ui.theme.BluePieceFill
import com.example.ui.theme.BluePieceStroke
import com.example.ui.theme.GreenPieceDetail
import com.example.ui.theme.GreenPieceFill
import com.example.ui.theme.GreenPieceStroke
import com.example.ui.theme.RedPieceDetail
import com.example.ui.theme.RedPieceFill
import com.example.ui.theme.RedPieceStroke
import com.example.ui.theme.SkyBluePieceDetail
import com.example.ui.theme.SkyBluePieceFill
import com.example.ui.theme.SkyBluePieceStroke
import com.example.ui.theme.WhitePieceDetail
import com.example.ui.theme.WhitePieceFill
import com.example.ui.theme.WhitePieceStroke

@Composable
fun ChessPieceGraphic(
  piece: Piece,
  modifier: Modifier = Modifier,
  alpha: Float = 1f,
  grayscale: Boolean = false,
  customModelsById: Map<String, CustomPieceModel> = emptyMap(),
) {
  Canvas(modifier = modifier.fillMaxSize()) {
    drawChessPiece(
      piece = piece,
      boxSize = minOf(size.width, size.height),
      alpha = alpha,
      grayscale = grayscale,
      customModelsById = customModelsById,
    )
  }
}

private fun Color.toDesaturatedGray(): Color {
  val lum = (0.299f * red + 0.587f * green + 0.114f * blue).coerceIn(0.18f, 0.78f)
  return Color(lum, lum, lum, alpha)
}

fun pieceColorsFor(color: PieceColor): Triple<Color, Color, Color> =
  when (color) {
    PieceColor.WHITE -> Triple(WhitePieceFill, WhitePieceStroke, WhitePieceDetail)
    PieceColor.BLACK -> Triple(BlackPieceFill, BlackPieceStroke, BlackPieceDetail)
    PieceColor.BLUE -> Triple(BluePieceFill, BluePieceStroke, BluePieceDetail)
    PieceColor.GREEN -> Triple(GreenPieceFill, GreenPieceStroke, GreenPieceDetail)
    PieceColor.RED -> Triple(RedPieceFill, RedPieceStroke, RedPieceDetail)
    PieceColor.SKY_BLUE -> Triple(SkyBluePieceFill, SkyBluePieceStroke, SkyBluePieceDetail)
  }

fun DrawScope.drawChessPiece(
  piece: Piece,
  boxSize: Float,
  alpha: Float = 1f,
  grayscale: Boolean = false,
  customModelsById: Map<String, CustomPieceModel> = emptyMap(),
) {
  if (piece.type == PieceType.CUSTOM) {
    val model = piece.customModelId?.let { customModelsById[it] }
    if (model != null && model.parts.isNotEmpty()) {
      drawCustomPieceParts(
        parts = model.parts,
        color = piece.color,
        boxSize = boxSize,
        alpha = alpha,
      )
      return
    }
  }

  val scaleFactor = boxSize / 100f
  val (rawFill, rawStroke, rawDetail) = pieceColorsFor(piece.color)
  val baseFill = if (grayscale) rawFill.toDesaturatedGray() else rawFill
  val baseStroke = if (grayscale) rawStroke.toDesaturatedGray() else rawStroke
  val baseDetail = if (grayscale) rawDetail.toDesaturatedGray() else rawDetail
  val fill = baseFill.copy(alpha = alpha)
  val stroke = baseStroke.copy(alpha = alpha)
  val detail = baseDetail.copy(alpha = alpha)

  scale(scaleFactor, scaleFactor, pivot = Offset.Zero) {
    val strokeStyle = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val detailStroke = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (piece.type) {
      PieceType.PAWN -> drawPawn(fill, stroke, detail, strokeStyle, detailStroke)
      PieceType.ROOK -> drawRook(fill, stroke, detail, strokeStyle, detailStroke)
      PieceType.ENHANCED_ROOK -> drawEnhancedRook(fill, stroke, detail, strokeStyle, detailStroke, alpha)
      PieceType.KNIGHT -> drawKnight(fill, stroke, detail, strokeStyle, detailStroke)
      PieceType.HORSE -> drawHorse(fill, stroke, detail, strokeStyle, detailStroke, alpha)
      PieceType.BISHOP -> drawBishop(fill, stroke, detail, strokeStyle, detailStroke)
      PieceType.ENHANCED_BISHOP -> drawEnhancedBishop(fill, stroke, detail, strokeStyle, detailStroke, alpha)
      PieceType.QUEEN -> drawQueen(fill, stroke, detail, strokeStyle, detailStroke)
      PieceType.KING -> drawKing(fill, stroke, detail, strokeStyle, detailStroke)
      PieceType.BARRICADE -> drawBarricade(fill, stroke, detail, strokeStyle, detailStroke)
      PieceType.CARRIAGE -> drawCarriage(fill, stroke, detail, strokeStyle, detailStroke, alpha, grayscale)
      PieceType.WALL -> drawWall(fill, stroke, detail, strokeStyle, detailStroke)
      PieceType.GATE -> drawGate(fill, stroke, detail, strokeStyle, detailStroke, alpha, grayscale)
      PieceType.MEDIC -> drawMedic(fill, stroke, detail, strokeStyle, detailStroke, alpha, grayscale)
      PieceType.ARCHER -> drawArcher(fill, stroke, detail, strokeStyle, detailStroke)
      PieceType.CHECKER_MAN -> drawCheckerMan(fill, stroke, detail, strokeStyle)
      PieceType.CHECKER_KING -> drawCheckerKing(fill, stroke, strokeStyle, detailStroke, alpha)
      PieceType.JUGGERNAUT -> {
        val (wFill, wStroke, wDetail) = pieceColorsFor(PieceColor.WHITE)
        val kf = (if (grayscale) wFill.toDesaturatedGray() else wFill).copy(alpha = alpha)
        val ks = (if (grayscale) wStroke.toDesaturatedGray() else wStroke).copy(alpha = alpha)
        val kd = (if (grayscale) wDetail.toDesaturatedGray() else wDetail).copy(alpha = alpha)
        drawKing(kf, ks, kd, strokeStyle, detailStroke)
      }
      PieceType.CUSTOM -> drawCustomFallback(fill, stroke, detail, strokeStyle, detailStroke, alpha)
    }
  }
}

private fun DrawScope.drawPawn(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
) {
  val body =
    Path().apply {
      moveTo(30f, 84f)
      lineTo(70f, 84f)
      lineTo(70f, 77f)
      cubicTo(65f, 72f, 59f, 65f, 56f, 50f)
      lineTo(61f, 46f)
      lineTo(39f, 46f)
      lineTo(44f, 50f)
      cubicTo(41f, 65f, 35f, 72f, 30f, 77f)
      close()
    }
  drawPath(body, fill)
  drawPath(body, stroke, style = strokeStyle)

  drawCircle(color = fill, radius = 12.5f, center = Offset(50f, 32f))
  drawCircle(color = stroke, radius = 12.5f, center = Offset(50f, 32f), style = strokeStyle)

  drawLine(detail, Offset(35f, 77f), Offset(65f, 77f), strokeWidth = 2.4f)
  drawLine(detail, Offset(42f, 49f), Offset(58f, 49f), strokeWidth = detailStroke.width)
}

private fun DrawScope.drawJuggernaut(
  strokeStyle: Stroke,
  alpha: Float,
) {
  val armorDark = Color(0xFF1A1026).copy(alpha = alpha)
  val armorRim = Color(0xFFA855F7).copy(alpha = alpha)
  val coreGlow = Color(0xFFFF4D6D).copy(alpha = alpha)
  val visorGlow = Color(0xFF38BDF8).copy(alpha = alpha)

  // Heavy fortress base & broad armored torso
  val body =
    Path().apply {
      moveTo(16f, 86f)
      lineTo(84f, 86f)
      lineTo(82f, 74f)
      lineTo(76f, 68f)
      lineTo(79f, 38f)
      lineTo(70f, 30f)
      lineTo(74f, 16f)
      lineTo(61f, 22f)
      lineTo(50f, 12f)
      lineTo(39f, 22f)
      lineTo(26f, 16f)
      lineTo(30f, 30f)
      lineTo(21f, 38f)
      lineTo(24f, 68f)
      lineTo(18f, 74f)
      close()
    }
  drawPath(body, armorDark)
  drawPath(body, armorRim, style = Stroke(width = 3.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))

  // Shoulder pauldrons
  drawCircle(color = Color(0xFF2B183D).copy(alpha = alpha), radius = 10f, center = Offset(24f, 48f))
  drawCircle(color = armorRim, radius = 10f, center = Offset(24f, 48f), style = Stroke(width = 2.6f))
  drawCircle(color = Color(0xFF2B183D).copy(alpha = alpha), radius = 10f, center = Offset(76f, 48f))
  drawCircle(color = armorRim, radius = 10f, center = Offset(76f, 48f), style = Stroke(width = 2.6f))

  // Glowing helmet visor
  drawRoundRect(
    color = visorGlow,
    topLeft = Offset(34f, 32f),
    size = Size(32f, 7.5f),
    cornerRadius = CornerRadius(4f, 4f),
  )

  // Molten unstable reactor core on chest
  drawCircle(color = coreGlow.copy(alpha = 0.35f * alpha), radius = 14f, center = Offset(50f, 58f))
  drawCircle(color = coreGlow, radius = 8.5f, center = Offset(50f, 58f))
  drawCircle(color = Color(0xFFFFE4E6).copy(alpha = alpha), radius = 3.5f, center = Offset(50f, 58f))

  // Base iron trim
  drawLine(armorRim, Offset(20f, 78f), Offset(80f, 78f), strokeWidth = strokeStyle.width * 0.85f)
}

private fun DrawScope.drawRook(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
) {
  val body =
    Path().apply {
      moveTo(25f, 84f)
      lineTo(75f, 84f)
      lineTo(75f, 76f)
      lineTo(68f, 70f)
      lineTo(64f, 40f)
      lineTo(71f, 34f)
      lineTo(71f, 20f)
      lineTo(62f, 20f)
      lineTo(62f, 27f)
      lineTo(54f, 27f)
      lineTo(54f, 20f)
      lineTo(46f, 20f)
      lineTo(46f, 27f)
      lineTo(38f, 27f)
      lineTo(38f, 20f)
      lineTo(29f, 20f)
      lineTo(29f, 34f)
      lineTo(36f, 40f)
      lineTo(32f, 70f)
      lineTo(25f, 76f)
      close()
    }
  drawPath(body, fill)
  drawPath(body, stroke, style = strokeStyle)

  drawLine(detail, Offset(32f, 75f), Offset(68f, 75f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(37f, 40f), Offset(63f, 40f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(34f, 69f), Offset(66f, 69f), strokeWidth = detailStroke.width)
}

private fun DrawScope.drawEnhancedRook(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
  alpha: Float,
) {
  // Armored fortress rook with side buttresses and gold anvil crest
  val accent = AmberGold.copy(alpha = alpha)
  val buttresses =
    Path().apply {
      moveTo(19f, 85f)
      lineTo(81f, 85f)
      lineTo(78f, 72f)
      lineTo(72f, 46f)
      lineTo(77f, 35f)
      lineTo(77f, 16f)
      lineTo(65f, 16f)
      lineTo(65f, 24f)
      lineTo(56f, 24f)
      lineTo(56f, 15f)
      lineTo(44f, 15f)
      lineTo(44f, 24f)
      lineTo(35f, 24f)
      lineTo(35f, 16f)
      lineTo(23f, 16f)
      lineTo(23f, 35f)
      lineTo(28f, 46f)
      lineTo(22f, 72f)
      close()
    }
  drawPath(buttresses, fill)
  drawPath(buttresses, stroke, style = strokeStyle)

  // Center shield emblem
  val shield =
    Path().apply {
      moveTo(50f, 43f)
      lineTo(60f, 49f)
      lineTo(57f, 63f)
      lineTo(50f, 68f)
      lineTo(43f, 63f)
      lineTo(40f, 49f)
      close()
    }
  drawPath(shield, accent.copy(alpha = alpha * 0.9f))
  drawPath(shield, stroke, style = detailStroke)

  drawLine(detail, Offset(25f, 76f), Offset(75f, 76f), strokeWidth = detailStroke.width)
  drawLine(accent, Offset(30f, 37f), Offset(70f, 37f), strokeWidth = 2.6f, cap = StrokeCap.Round)
}

private fun DrawScope.drawKnight(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
) {
  val silhouette =
    Path().apply {
      moveTo(26f, 84f)
      lineTo(74f, 84f)
      lineTo(74f, 76f)
      lineTo(68f, 71f)
      cubicTo(71f, 52f, 69f, 34f, 57f, 24f)
      lineTo(58f, 16f)
      lineTo(48f, 22f)
      lineTo(42f, 16f)
      lineTo(39f, 24f)
      cubicTo(30f, 31f, 22f, 41f, 21f, 49f)
      cubicTo(21f, 54f, 26f, 56f, 31f, 54f)
      lineTo(42f, 48f)
      cubicTo(42f, 56f, 36f, 64f, 32f, 71f)
      lineTo(26f, 76f)
      close()
    }
  drawPath(silhouette, fill)
  drawPath(silhouette, stroke, style = strokeStyle)

  drawCircle(color = stroke, radius = 2.4f, center = Offset(34f, 37f))
  val mane =
    Path().apply {
      moveTo(57f, 30f)
      cubicTo(64f, 40f, 64f, 54f, 60f, 67f)
    }
  drawPath(mane, detail, style = detailStroke)
  drawLine(detail, Offset(31f, 75f), Offset(69f, 75f), strokeWidth = detailStroke.width)
}

private fun DrawScope.drawHorse(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
  alpha: Float,
) {
  // Warhorse + mounted rider helmet & lance plume
  val accent = AmberGold.copy(alpha = alpha)
  drawKnight(fill, stroke, detail, strokeStyle, detailStroke)

  // Rider helm & cape sitting behind neck
  val rider =
    Path().apply {
      moveTo(54f, 44f)
      lineTo(72f, 44f)
      lineTo(77f, 66f)
      lineTo(58f, 68f)
      close()
    }
  drawPath(rider, accent.copy(alpha = alpha * 0.85f))
  drawPath(rider, stroke, style = detailStroke)

  drawCircle(color = fill, radius = 6.5f, center = Offset(63f, 35f))
  drawCircle(color = stroke, radius = 6.5f, center = Offset(63f, 35f), style = detailStroke)
  // Plume crest
  drawLine(accent, Offset(65f, 28f), Offset(76f, 20f), strokeWidth = 3.2f, cap = StrokeCap.Round)
}

private fun DrawScope.drawBishop(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
) {
  val body =
    Path().apply {
      moveTo(26f, 84f)
      lineTo(74f, 84f)
      lineTo(72f, 76f)
      cubicTo(65f, 73f, 59f, 67f, 58f, 60f)
      cubicTo(66f, 51f, 66f, 34f, 50f, 22f)
      cubicTo(34f, 34f, 34f, 51f, 42f, 60f)
      cubicTo(41f, 67f, 35f, 73f, 28f, 76f)
      close()
    }
  drawPath(body, fill)
  drawPath(body, stroke, style = strokeStyle)

  drawCircle(color = fill, radius = 4.5f, center = Offset(50f, 16.5f))
  drawCircle(color = stroke, radius = 4.5f, center = Offset(50f, 16.5f), style = strokeStyle)

  drawLine(detail, Offset(44f, 36f), Offset(54f, 46f), strokeWidth = 2.8f, cap = StrokeCap.Round)
  drawLine(detail, Offset(41f, 60f), Offset(59f, 60f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(32f, 75f), Offset(68f, 75f), strokeWidth = detailStroke.width)
}

private fun DrawScope.drawEnhancedBishop(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
  alpha: Float,
) {
  val accent = AmberGold.copy(alpha = alpha)
  // Twin wing halo behind bishop
  drawArc(
    color = accent,
    startAngle = -155f,
    sweepAngle = 130f,
    useCenter = false,
    topLeft = Offset(22f, 16f),
    size = Size(56f, 46f),
    style = Stroke(width = 3.0f, cap = StrokeCap.Round),
  )

  drawBishop(fill, stroke, detail, strokeStyle, detailStroke)

  // Criss-cross emblem in mitre center
  drawLine(accent, Offset(50f, 33f), Offset(50f, 49f), strokeWidth = 2.8f, cap = StrokeCap.Round)
  drawLine(accent, Offset(42f, 41f), Offset(58f, 41f), strokeWidth = 2.8f, cap = StrokeCap.Round)
}

private fun DrawScope.drawQueen(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
) {
  val body =
    Path().apply {
      moveTo(26f, 84f)
      lineTo(74f, 84f)
      lineTo(72f, 75f)
      lineTo(66f, 68f)
      lineTo(79f, 32f)
      lineTo(63f, 48f)
      lineTo(64f, 24f)
      lineTo(54f, 45f)
      lineTo(50f, 20f)
      lineTo(46f, 45f)
      lineTo(36f, 24f)
      lineTo(37f, 48f)
      lineTo(21f, 32f)
      lineTo(34f, 68f)
      lineTo(28f, 75f)
      close()
    }
  drawPath(body, fill)
  drawPath(body, stroke, style = strokeStyle)

  val tips = listOf(Offset(21f, 30f), Offset(36f, 22f), Offset(50f, 18f), Offset(64f, 22f), Offset(79f, 30f))
  for (tip in tips) {
    drawCircle(color = fill, radius = 3.2f, center = tip)
    drawCircle(color = stroke, radius = 3.2f, center = tip, style = Stroke(width = 2.4f))
  }

  drawLine(detail, Offset(34f, 68f), Offset(66f, 68f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(31f, 76f), Offset(69f, 76f), strokeWidth = detailStroke.width)
}

private fun DrawScope.drawKing(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
) {
  drawLine(stroke, Offset(50f, 11f), Offset(50f, 25f), strokeWidth = 4.2f, cap = StrokeCap.Round)
  drawLine(stroke, Offset(44f, 16f), Offset(56f, 16f), strokeWidth = 4.2f, cap = StrokeCap.Round)

  val body =
    Path().apply {
      moveTo(26f, 84f)
      lineTo(74f, 84f)
      lineTo(72f, 75f)
      lineTo(66f, 67f)
      cubicTo(77f, 54f, 79f, 37f, 66f, 31f)
      cubicTo(59f, 28f, 53f, 32f, 50f, 37f)
      cubicTo(47f, 32f, 41f, 28f, 34f, 31f)
      cubicTo(21f, 37f, 23f, 54f, 34f, 67f)
      lineTo(28f, 75f)
      close()
    }
  drawPath(body, fill)
  drawPath(body, stroke, style = strokeStyle)

  drawLine(detail, Offset(50f, 37f), Offset(50f, 66f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(35f, 67f), Offset(65f, 67f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(31f, 76f), Offset(69f, 76f), strokeWidth = detailStroke.width)
}

private fun DrawScope.drawBarricade(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
) {
  // Clean, simple solid barrier block
  drawRoundRect(
    color = fill,
    topLeft = Offset(16f, 24f),
    size = Size(68f, 54f),
    cornerRadius = CornerRadius(8f, 8f),
  )
  drawRoundRect(
    color = stroke,
    topLeft = Offset(16f, 24f),
    size = Size(68f, 54f),
    cornerRadius = CornerRadius(8f, 8f),
    style = strokeStyle,
  )
  drawLine(detail, Offset(24f, 51f), Offset(76f, 51f), strokeWidth = detailStroke.width + 1.4f, cap = StrokeCap.Round)
}

private fun DrawScope.drawCarriage(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
  alpha: Float,
  grayscale: Boolean,
) {
  val trim = if (grayscale) detail else AmberGold.copy(alpha = alpha)
  // Covered wagon cabin
  val roof =
    Path().apply {
      moveTo(18f, 58f)
      lineTo(18f, 34f)
      cubicTo(22f, 20f, 78f, 20f, 82f, 34f)
      lineTo(82f, 58f)
      close()
    }
  drawPath(roof, fill)
  drawPath(roof, stroke, style = strokeStyle)
  // Cabin side slat & window
  drawRoundRect(
    color = trim.copy(alpha = alpha * 0.45f),
    topLeft = Offset(30f, 35f),
    size = Size(40f, 12f),
    cornerRadius = CornerRadius(4f, 4f),
  )
  drawLine(detail, Offset(19f, 52f), Offset(81f, 52f), strokeWidth = detailStroke.width)
  // Hitch shaft
  drawLine(stroke, Offset(82f, 62f), Offset(92f, 62f), strokeWidth = 3.2f, cap = StrokeCap.Round)
  // Twin spoked wheels
  val wheelCenters = listOf(Offset(32f, 70f), Offset(68f, 70f))
  for (wc in wheelCenters) {
    drawCircle(color = fill, radius = 12f, center = wc)
    drawCircle(color = stroke, radius = 12f, center = wc, style = strokeStyle)
    drawCircle(color = trim, radius = 4f, center = wc)
    drawLine(detail, Offset(wc.x - 9f, wc.y), Offset(wc.x + 9f, wc.y), strokeWidth = 1.8f)
    drawLine(detail, Offset(wc.x, wc.y - 9f), Offset(wc.x, wc.y + 9f), strokeWidth = 1.8f)
  }
}

private fun DrawScope.drawWall(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
) {
  // Castle stone battlement wall filling the tile cleanly
  val wall =
    Path().apply {
      moveTo(10f, 86f)
      lineTo(90f, 86f)
      lineTo(90f, 20f)
      lineTo(74f, 20f)
      lineTo(74f, 30f)
      lineTo(60f, 30f)
      lineTo(60f, 20f)
      lineTo(40f, 20f)
      lineTo(40f, 30f)
      lineTo(26f, 30f)
      lineTo(26f, 20f)
      lineTo(10f, 20f)
      close()
    }
  drawPath(wall, fill)
  drawPath(wall, stroke, style = strokeStyle)
  // Staggered stone masonry lines
  drawLine(detail, Offset(12f, 46f), Offset(88f, 46f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(12f, 66f), Offset(88f, 66f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(36f, 46f), Offset(36f, 66f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(66f, 46f), Offset(66f, 66f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(50f, 66f), Offset(50f, 84f), strokeWidth = detailStroke.width)
}

private fun DrawScope.drawGate(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
  alpha: Float,
  grayscale: Boolean,
) {
  val iron = if (grayscale) detail else AmberGold.copy(alpha = alpha)
  // Stone gatehouse frame
  drawRoundRect(
    color = fill,
    topLeft = Offset(12f, 18f),
    size = Size(76f, 68f),
    cornerRadius = CornerRadius(6f, 6f),
  )
  drawRoundRect(
    color = stroke,
    topLeft = Offset(12f, 18f),
    size = Size(76f, 68f),
    cornerRadius = CornerRadius(6f, 6f),
    style = strokeStyle,
  )
  // Archway opening + portcullis iron bars
  val arch =
    Path().apply {
      moveTo(26f, 84f)
      lineTo(26f, 46f)
      cubicTo(26f, 26f, 74f, 26f, 74f, 46f)
      lineTo(74f, 84f)
      close()
    }
  drawPath(arch, Color(0xFF1F2937).copy(alpha = alpha * 0.85f))
  drawPath(arch, iron, style = detailStroke)
  for (bx in listOf(38f, 50f, 62f)) {
    drawLine(iron, Offset(bx, 34f), Offset(bx, 83f), strokeWidth = 2.6f, cap = StrokeCap.Round)
  }
  drawLine(iron, Offset(27f, 56f), Offset(73f, 56f), strokeWidth = 2.6f)
}

private fun DrawScope.drawMedic(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
  alpha: Float,
  grayscale: Boolean,
) {
  val crossColor = if (grayscale) detail else Color(0xFF10B981).copy(alpha = alpha)

  // Staunton stepped pedestal, concave chess stem, collar flange, and cleric dome
  val body =
    Path().apply {
      moveTo(26f, 84f)
      lineTo(74f, 84f)
      lineTo(72f, 75f)
      lineTo(65f, 68f)
      cubicTo(61f, 59f, 58f, 49f, 58f, 41f)
      lineTo(63f, 38f)
      cubicTo(64f, 31f, 60f, 22f, 50f, 21f)
      cubicTo(40f, 22f, 36f, 31f, 37f, 38f)
      lineTo(42f, 41f)
      cubicTo(42f, 49f, 39f, 59f, 35f, 68f)
      lineTo(28f, 75f)
      close()
    }
  drawPath(body, fill)
  drawPath(body, stroke, style = strokeStyle)

  // Staunton chalice finial cross crest on top
  drawLine(stroke, Offset(50f, 10f), Offset(50f, 21f), strokeWidth = 4.0f, cap = StrokeCap.Round)
  drawLine(stroke, Offset(44.5f, 14.5f), Offset(55.5f, 14.5f), strokeWidth = 3.8f, cap = StrokeCap.Round)

  // Staunton collar & pedestal trim lines
  drawLine(detail, Offset(38f, 39.5f), Offset(62f, 39.5f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(35f, 68f), Offset(65f, 68f), strokeWidth = detailStroke.width)
  drawLine(detail, Offset(31f, 76f), Offset(69f, 76f), strokeWidth = detailStroke.width)

  // Crisp inlaid medical cross emblem on the chess stem
  drawLine(crossColor, Offset(50f, 46.5f), Offset(50f, 61.5f), strokeWidth = 4.2f, cap = StrokeCap.Round)
  drawLine(crossColor, Offset(42.5f, 54f), Offset(57.5f, 54f), strokeWidth = 4.2f, cap = StrokeCap.Round)
}

private fun DrawScope.drawArcher(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
) {
  // Staunton-style pedestal + slender archer silhouette with curved bow & nocked arrow
  val body =
    Path().apply {
      moveTo(28f, 84f)
      lineTo(68f, 84f)
      lineTo(66f, 75f)
      lineTo(58f, 67f)
      cubicTo(55f, 55f, 54f, 44f, 54f, 36f)
      lineTo(42f, 36f)
      cubicTo(42f, 44f, 40f, 55f, 36f, 67f)
      lineTo(30f, 75f)
      close()
    }
  drawPath(body, fill)
  drawPath(body, stroke, style = strokeStyle)
  drawLine(detail, Offset(32f, 76f), Offset(64f, 76f), strokeWidth = detailStroke.width)

  // Hooded crest head
  val hood =
    Path().apply {
      moveTo(39f, 36f)
      cubicTo(37f, 25f, 42f, 16f, 48f, 15f)
      cubicTo(55f, 16f, 58f, 25f, 56f, 36f)
      close()
    }
  drawPath(hood, fill)
  drawPath(hood, stroke, style = strokeStyle)

  // Curved war bow on right flank + taut string + arrow pointing diagonally up-right
  val bow =
    Path().apply {
      moveTo(64f, 22f)
      cubicTo(78f, 36f, 78f, 56f, 64f, 70f)
    }
  drawPath(bow, stroke, style = Stroke(width = 3.8f, cap = StrokeCap.Round))
  drawLine(detail, Offset(64f, 22f), Offset(64f, 70f), strokeWidth = 1.8f, cap = StrokeCap.Round)
  drawLine(stroke, Offset(52f, 46f), Offset(82f, 34f), strokeWidth = 2.8f, cap = StrokeCap.Round)
  drawLine(stroke, Offset(74f, 33f), Offset(82f, 34f), strokeWidth = 2.6f, cap = StrokeCap.Round)
  drawLine(stroke, Offset(77f, 41f), Offset(82f, 34f), strokeWidth = 2.6f, cap = StrokeCap.Round)
}

private fun DrawScope.drawCheckerMan(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
) {
  val center = Offset(50f, 50f)
  drawCircle(color = fill, radius = 33f, center = center)
  drawCircle(color = stroke, radius = 33f, center = center, style = strokeStyle)
  drawCircle(color = detail, radius = 21f, center = center, style = Stroke(width = 2.0f))
}

private fun DrawScope.drawCheckerKing(
  fill: Color,
  stroke: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
  alpha: Float,
) {
  val center = Offset(50f, 50f)
  drawCircle(color = fill, radius = 33f, center = center)
  drawCircle(color = stroke, radius = 33f, center = center, style = strokeStyle)
  val crownColor = AmberGold.copy(alpha = alpha)
  val crown =
    Path().apply {
      moveTo(35f, 59f)
      lineTo(65f, 59f)
      lineTo(68f, 41f)
      lineTo(57f, 49f)
      lineTo(50f, 37f)
      lineTo(43f, 49f)
      lineTo(32f, 41f)
      close()
    }
  drawPath(crown, crownColor)
  drawPath(crown, stroke, style = detailStroke)
}

private fun DrawScope.drawCustomFallback(
  fill: Color,
  stroke: Color,
  detail: Color,
  strokeStyle: Stroke,
  detailStroke: Stroke,
  alpha: Float,
) {
  val crest =
    Path().apply {
      moveTo(50f, 16f)
      lineTo(74f, 40f)
      lineTo(66f, 82f)
      lineTo(34f, 82f)
      lineTo(26f, 40f)
      close()
    }
  drawPath(crest, fill)
  drawPath(crest, stroke, style = strokeStyle)
  drawCircle(color = AmberGold.copy(alpha = alpha * 0.9f), radius = 9f, center = Offset(50f, 48f))
  drawCircle(color = detail, radius = 9f, center = Offset(50f, 48f), style = detailStroke)
}

/**
 * Simplified chess-themed heraldic shield marker representing Two Lives (Fortitude).
 */
fun DrawScope.drawSecondLifeMarker(
  center: Offset,
  radius: Float,
  alpha: Float = 1f,
) {
  val r = radius.coerceAtLeast(4f)
  val shield =
    Path().apply {
      moveTo(center.x, center.y - r * 0.92f)
      lineTo(center.x + r * 0.85f, center.y - r * 0.62f)
      lineTo(center.x + r * 0.72f, center.y + r * 0.25f)
      cubicTo(
        center.x + r * 0.45f,
        center.y + r * 0.72f,
        center.x + r * 0.16f,
        center.y + r * 0.92f,
        center.x,
        center.y + r * 1.0f,
      )
      cubicTo(
        center.x - r * 0.16f,
        center.y + r * 0.92f,
        center.x - r * 0.45f,
        center.y + r * 0.72f,
        center.x - r * 0.72f,
        center.y + r * 0.25f,
      )
      lineTo(center.x - r * 0.85f, center.y - r * 0.62f)
      close()
    }
  drawPath(shield, Color(0xEE064E3B).copy(alpha = alpha))
  drawPath(
    shield,
    Color(0xFF34D399).copy(alpha = alpha),
    style = Stroke(width = (r * 0.22f).coerceAtLeast(1.2f), cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
  // Twin chess crown pips inside shield indicating 2 lives
  val pipR = (r * 0.18f).coerceAtLeast(1.1f)
  val pipColor = Color(0xFFFDE68A).copy(alpha = alpha)
  drawCircle(color = pipColor, radius = pipR, center = Offset(center.x - r * 0.26f, center.y - r * 0.08f))
  drawCircle(color = pipColor, radius = pipR, center = Offset(center.x + r * 0.26f, center.y - r * 0.08f))
  // Mini chevron base
  val chevron =
    Path().apply {
      moveTo(center.x - r * 0.36f, center.y + r * 0.22f)
      lineTo(center.x, center.y + r * 0.50f)
      lineTo(center.x + r * 0.36f, center.y + r * 0.22f)
    }
  drawPath(
    chevron,
    Color(0xFF6EE7B7).copy(alpha = alpha),
    style = Stroke(width = (r * 0.18f).coerceAtLeast(1f), cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
}

/**
 * Simplified chess-themed temporal pawn-loop marker representing Rewritten (King Rewrite).
 */
fun DrawScope.drawRewrittenMarker(
  center: Offset,
  radius: Float,
  alpha: Float = 1f,
) {
  val r = radius.coerceAtLeast(4f)
  drawCircle(color = Color(0xEE2E1065).copy(alpha = alpha), radius = r, center = center)
  drawCircle(
    color = Color(0xFFA78BFA).copy(alpha = alpha),
    radius = r,
    center = center,
    style = Stroke(width = (r * 0.20f).coerceAtLeast(1.1f)),
  )

  // Rewind circular arc around mini chess pawn core
  val arcR = r * 0.62f
  drawArc(
    color = Color(0xFFDDD6FE).copy(alpha = alpha),
    startAngle = -35f,
    sweepAngle = 250f,
    useCenter = false,
    topLeft = Offset(center.x - arcR, center.y - arcR),
    size = Size(arcR * 2f, arcR * 2f),
    style = Stroke(width = (r * 0.18f).coerceAtLeast(1f), cap = StrokeCap.Round),
  )
  // Arrowhead at top-left of arc
  val tip = Offset(center.x - r * 0.48f, center.y - r * 0.36f)
  val arrow =
    Path().apply {
      moveTo(tip.x, tip.y)
      lineTo(tip.x + r * 0.32f, tip.y - r * 0.08f)
      lineTo(tip.x + r * 0.10f, tip.y + r * 0.24f)
      close()
    }
  drawPath(arrow, Color(0xFFDDD6FE).copy(alpha = alpha))

  // Miniature simplified chess pawn silhouette at center
  val pawnColor = Color(0xFFFDE68A).copy(alpha = alpha)
  drawCircle(color = pawnColor, radius = r * 0.19f, center = Offset(center.x, center.y - r * 0.08f))
  val pawnBase =
    Path().apply {
      moveTo(center.x - r * 0.24f, center.y + r * 0.34f)
      lineTo(center.x + r * 0.24f, center.y + r * 0.34f)
      lineTo(center.x + r * 0.12f, center.y + r * 0.08f)
      lineTo(center.x - r * 0.12f, center.y + r * 0.08f)
      close()
    }
  drawPath(pawnBase, pawnColor)
}

/**
 * Chess-designed 4x4 Resource Outpost monument:
 * - Marble & obsidian beveled chess plinth framing the 4x4 courtyard
 * - 4 corner Staunton Rook turret battlements
 * - Central stepped Chess King Crown monument pedestal
 * - 5-slot Resource Box rack directly visualizing stacked boxes (0..5) and the next forming box filling 0%->50%->100%
 */
fun DrawScope.drawResourceOutpostModel(
  boxes: Int,
  progressPercent: Int,
) {
  val w = size.width
  val h = size.height
  val pad = w * 0.028f
  val innerW = w - pad * 2f
  val innerH = h - pad * 2f
  val cx = w * 0.5f
  val cy = h * 0.44f

  val obsidian = Color(0xFF1C1917)
  val slateDark = Color(0xFF292524)
  val slateMid = Color(0xFF57534E)
  val ivoryStone = Color(0xFFE7E5E4)
  val ivoryTrim = Color(0xFFD6D3D1)
  val goldRim = Color(0xFFF59E0B)
  val goldBright = Color(0xFFFDE68A)
  val boxAmber = Color(0xFFD97706)

  // Outer beveled chess plinth foundation across the 4x4 footprint
  drawRoundRect(
    color = Color(0x401C1917),
    topLeft = Offset(pad, pad),
    size = Size(innerW, innerH),
    cornerRadius = CornerRadius(w * 0.045f, w * 0.045f),
  )

  // Subtle inlaid chess diagonal sightlines (Bishop cross-axes) & orthogonal Rook axes
  val axisStroke = (w * 0.012f).coerceAtLeast(1f)
  drawLine(
    color = ivoryTrim.copy(alpha = 0.28f),
    start = Offset(pad + w * 0.08f, pad + h * 0.08f),
    end = Offset(w - pad - w * 0.08f, h - pad - h * 0.08f),
    strokeWidth = axisStroke,
  )
  drawLine(
    color = ivoryTrim.copy(alpha = 0.28f),
    start = Offset(w - pad - w * 0.08f, pad + h * 0.08f),
    end = Offset(pad + w * 0.08f, h - pad - h * 0.08f),
    strokeWidth = axisStroke,
  )
  drawLine(
    color = goldRim.copy(alpha = 0.26f),
    start = Offset(cx, pad),
    end = Offset(cx, h - pad),
    strokeWidth = axisStroke,
  )
  drawLine(
    color = goldRim.copy(alpha = 0.26f),
    start = Offset(pad, cy),
    end = Offset(w - pad, cy),
    strokeWidth = axisStroke,
  )

  // Double-beveled obsidian & gold chess plinth border
  drawRoundRect(
    color = obsidian.copy(alpha = 0.88f),
    topLeft = Offset(pad, pad),
    size = Size(innerW, innerH),
    cornerRadius = CornerRadius(w * 0.045f, w * 0.045f),
    style = Stroke(width = (w * 0.026f).coerceAtLeast(2f)),
  )
  drawRoundRect(
    color = goldRim.copy(alpha = 0.78f),
    topLeft = Offset(pad + w * 0.014f, pad + h * 0.014f),
    size = Size(innerW - w * 0.028f, innerH - h * 0.028f),
    cornerRadius = CornerRadius(w * 0.038f, w * 0.038f),
    style = Stroke(width = (w * 0.01f).coerceAtLeast(1f)),
  )

  // 4 Corner Staunton Rook Crenellated Turrets
  val turretR = w * 0.088f
  val cornerOffset = pad + turretR * 0.92f
  val turretCenters =
    listOf(
      Offset(cornerOffset, cornerOffset),
      Offset(w - cornerOffset, cornerOffset),
      Offset(cornerOffset, h - cornerOffset),
      Offset(w - cornerOffset, h - cornerOffset),
    )
  turretCenters.forEach { tc ->
    drawCircle(color = obsidian, radius = turretR, center = tc)
    drawCircle(
      color = ivoryTrim.copy(alpha = 0.9f),
      radius = turretR,
      center = tc,
      style = Stroke(width = (w * 0.013f).coerceAtLeast(1.1f)),
    )
    // Rook crenellation merlons around turret ring
    val merlonS = turretR * 0.42f
    val merlonDist = turretR * 0.72f
    listOf(
      Offset(tc.x - merlonDist, tc.y - merlonS * 0.5f),
      Offset(tc.x + merlonDist - merlonS, tc.y - merlonS * 0.5f),
      Offset(tc.x - merlonS * 0.5f, tc.y - merlonDist),
      Offset(tc.x - merlonS * 0.5f, tc.y + merlonDist - merlonS),
    ).forEach { mTopLeft ->
      drawRect(color = ivoryStone, topLeft = mTopLeft, size = Size(merlonS, merlonS))
    }
    drawCircle(color = slateMid, radius = turretR * 0.48f, center = tc)
    drawCircle(color = goldRim, radius = turretR * 0.22f, center = tc)
  }

  // Central Stepped Chess King Crown Monument Hub
  val hubR = w * 0.145f
  drawCircle(color = obsidian.copy(alpha = 0.94f), radius = hubR, center = Offset(cx, cy))
  drawCircle(
    color = ivoryTrim,
    radius = hubR,
    center = Offset(cx, cy),
    style = Stroke(width = (w * 0.015f).coerceAtLeast(1.3f)),
  )
  drawCircle(color = slateDark, radius = hubR * 0.76f, center = Offset(cx, cy))
  drawCircle(
    color = goldRim.copy(alpha = 0.85f),
    radius = hubR * 0.76f,
    center = Offset(cx, cy),
    style = Stroke(width = (w * 0.011f).coerceAtLeast(1f)),
  )

  // Carved Chess Crown / King finial emblem in the hub center
  val crR = hubR * 0.48f
  val crownPath =
    Path().apply {
      moveTo(cx - crR * 0.78f, cy + crR * 0.55f)
      lineTo(cx + crR * 0.78f, cy + crR * 0.55f)
      lineTo(cx + crR * 0.92f, cy - crR * 0.25f)
      lineTo(cx + crR * 0.42f, cy + crR * 0.08f)
      lineTo(cx, cy - crR * 0.65f)
      lineTo(cx - crR * 0.42f, cy + crR * 0.08f)
      lineTo(cx - crR * 0.92f, cy - crR * 0.25f)
      close()
    }
  drawPath(crownPath, if (boxes >= 5) Color(0xFF34D399) else goldBright)
  drawPath(crownPath, obsidian, style = Stroke(width = (w * 0.01f).coerceAtLeast(0.9f)))

  // Resource Box Rack (5 chess-trimmed box slots along the front apron) — THIS IS THE LIVE VISUALIZER
  val clampedBoxes = boxes.coerceIn(0, 5)
  val pct = progressPercent.coerceIn(0, 100) / 100f
  val boxSize = w * 0.102f
  val boxGap = w * 0.026f
  val rackTotalW = boxSize * 5f + boxGap * 4f
  val rackLeft = cx - rackTotalW * 0.5f
  val rackTop = h * 0.665f

  // Recessed marble plinth tray holding the 5 Resource Boxes
  drawRoundRect(
    color = obsidian.copy(alpha = 0.92f),
    topLeft = Offset(rackLeft - w * 0.025f, rackTop - w * 0.02f),
    size = Size(rackTotalW + w * 0.05f, boxSize + w * 0.04f),
    cornerRadius = CornerRadius(w * 0.025f, w * 0.025f),
  )
  drawRoundRect(
    color = goldRim.copy(alpha = 0.72f),
    topLeft = Offset(rackLeft - w * 0.025f, rackTop - w * 0.02f),
    size = Size(rackTotalW + w * 0.05f, boxSize + w * 0.04f),
    cornerRadius = CornerRadius(w * 0.025f, w * 0.025f),
    style = Stroke(width = (w * 0.01f).coerceAtLeast(1f)),
  )

  for (slot in 0 until 5) {
    val bx = rackLeft + slot * (boxSize + boxGap)
    val by = rackTop
    val cornerR = CornerRadius(boxSize * 0.16f, boxSize * 0.16f)

    when {
      slot < clampedBoxes -> {
        // Completed Resource Box (ivory-gold chess coffer with pawn-crest seal)
        drawRoundRect(
          color = boxAmber,
          topLeft = Offset(bx, by),
          size = Size(boxSize, boxSize),
          cornerRadius = cornerR,
        )
        drawRect(
          color = goldBright,
          topLeft = Offset(bx + boxSize * 0.12f, by + boxSize * 0.12f),
          size = Size(boxSize * 0.76f, boxSize * 0.28f),
        )
        // Chess pawn seal dot + base inside box
        drawCircle(
          color = obsidian,
          radius = boxSize * 0.14f,
          center = Offset(bx + boxSize * 0.5f, by + boxSize * 0.58f),
        )
        drawRoundRect(
          color = if (clampedBoxes >= 5) Color(0xFF34D399) else goldBright,
          topLeft = Offset(bx, by),
          size = Size(boxSize, boxSize),
          cornerRadius = cornerR,
          style = Stroke(width = (w * 0.011f).coerceAtLeast(1f)),
        )
      }

      slot == clampedBoxes && clampedBoxes < 5 -> {
        // Active Forming Box Slot: empty dark slot filling upward by progressPercent (0% -> 50% -> 100%)
        drawRoundRect(
          color = slateDark,
          topLeft = Offset(bx, by),
          size = Size(boxSize, boxSize),
          cornerRadius = cornerR,
        )
        if (pct > 0f) {
          val fillH = (boxSize * pct).coerceAtLeast(boxSize * 0.08f)
          val fillTop = by + boxSize - fillH
          drawRoundRect(
            color = boxAmber.copy(alpha = 0.92f),
            topLeft = Offset(bx + boxSize * 0.05f, fillTop),
            size = Size(boxSize * 0.90f, fillH),
            cornerRadius = CornerRadius(boxSize * 0.10f, boxSize * 0.10f),
          )
          // Bright golden waterline showing exact fill height (e.g. 50% halfway line at 15s)
          drawLine(
            color = goldBright,
            start = Offset(bx + boxSize * 0.06f, fillTop),
            end = Offset(bx + boxSize * 0.94f, fillTop),
            strokeWidth = (w * 0.013f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round,
          )
        }
        drawRoundRect(
          color = goldBright.copy(alpha = 0.85f),
          topLeft = Offset(bx, by),
          size = Size(boxSize, boxSize),
          cornerRadius = cornerR,
          style = Stroke(width = (w * 0.011f).coerceAtLeast(1f)),
        )
      }

      else -> {
        // Waiting empty Resource Box pedestal frame
        drawRoundRect(
          color = obsidian.copy(alpha = 0.65f),
          topLeft = Offset(bx, by),
          size = Size(boxSize, boxSize),
          cornerRadius = cornerR,
        )
        drawRoundRect(
          color = slateMid.copy(alpha = 0.75f),
          topLeft = Offset(bx, by),
          size = Size(boxSize, boxSize),
          cornerRadius = cornerR,
          style = Stroke(width = (w * 0.009f).coerceAtLeast(0.9f)),
        )
      }
    }
  }
}

/**
 * Interior Kingdom Resource Depot floor pad marker.
 */
fun DrawScope.drawResourceDepotPad() {
  val w = size.width
  val h = size.height
  val pad = w * 0.14f
  val inner = w - pad * 2f
  drawRoundRect(
    color = Color(0x66065F46),
    topLeft = Offset(pad, pad),
    size = Size(inner, inner),
    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
  )
  drawRoundRect(
    color = Color(0xCC34D399),
    topLeft = Offset(pad, pad),
    size = Size(inner, inner),
    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
    style = Stroke(width = (w * 0.07f).coerceAtLeast(1.2f)),
  )
  // Small amber crate silhouette in center of depot pad
  val cSize = w * 0.32f
  val cLeft = (w - cSize) * 0.5f
  drawRoundRect(
    color = Color(0xFFD97706),
    topLeft = Offset(cLeft, cLeft),
    size = Size(cSize, cSize),
    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
  )
  drawRoundRect(
    color = Color(0xFFFDE68A),
    topLeft = Offset(cLeft, cLeft),
    size = Size(cSize, cSize),
    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
    style = Stroke(width = (w * 0.04f).coerceAtLeast(0.9f)),
  )
}

