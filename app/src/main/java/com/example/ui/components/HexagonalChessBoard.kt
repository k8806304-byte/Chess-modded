package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.AbilityCooldownState
import com.example.chess.ArcaneSummonOption
import com.example.chess.BoardCell
import com.example.chess.MultiMove
import com.example.chess.MultiSnapshot
import com.example.chess.MultiplayerChessEngine
import com.example.chess.PieceColor
import com.example.chess.PieceMeta
import com.example.chess.PieceType
import com.example.chess.QueenSacrificeOption
import com.example.studio.CustomAbility
import com.example.studio.CustomPieceModel
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BluePieceFill
import com.example.ui.theme.BoardThemeOption
import com.example.ui.theme.CheckCrimson
import com.example.ui.theme.GreenPieceFill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.RedPieceFill
import com.example.viewmodel.BoardViewMode
import com.example.viewmodel.PendingTargeting
import com.example.viewmodel.hasAbility
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HexagonalChessBoard(
  snapshot: MultiSnapshot,
  selectedCell: BoardCell?,
  legalMovesForSelection: List<MultiMove>,
  boardTheme: BoardThemeOption,
  viewMode: BoardViewMode,
  abilityMenuCell: BoardCell?,
  abilityMenuPage: AbilityMenuPage,
  pendingTargeting: PendingTargeting?,
  onCellTap: (BoardCell) -> Unit,
  onPieceLongHold: (BoardCell) -> Unit,
  onDragMoveCommit: (BoardCell, BoardCell) -> Unit,
  onOpenSacrificeMenu: () -> Unit,
  onOpenSummonMenu: () -> Unit,
  onBackToMainMenu: () -> Unit,
  onSelectSacrificeOption: (QueenSacrificeOption) -> Unit,
  onSelectSummonOption: (ArcaneSummonOption) -> Unit,
  onCastRecruit: () -> Unit,
  onStartUpgrade: () -> Unit,
  onCastBarricade: () -> Unit,
  onStartEnforge: () -> Unit,
  onCastDropoff: () -> Unit,
  onStartBishopSwitch: () -> Unit,
  onStartBishopSnipe: () -> Unit,
  onCastBishopStraight: () -> Unit,
  onStartRookFortitude: () -> Unit,
  onStartRookHalf: () -> Unit,
  onStartRookRevive: () -> Unit,
  onCastSplitChess: () -> Unit,
  onCastBombardment: () -> Unit,
  onCastKingRewrite: () -> Unit,
  onCastClearance: () -> Unit,
  onStartReplenish: () -> Unit,
  onCastTrample: () -> Unit = {},
  onStartRogueAnnihilate: () -> Unit = {},
  onCastRogueTakeover: () -> Unit = {},
  onStartRogueHurl: () -> Unit = {},
  customModelsById: Map<String, CustomPieceModel> = emptyMap(),
  universalAbilitiesFor: (PieceType) -> List<CustomAbility> = { emptyList() },
  onCastCustomAbility: (CustomAbility) -> Unit = {},
  onDismissAbilityMenu: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val hexRows = snapshot.board.size
  val legalMap = legalMovesForSelection.associateBy { it.to }
  val checkedKings =
    snapshot.inCheckColors.mapNotNull { MultiplayerChessEngine.findKing(snapshot.board, it) }.toSet()

  val turnAngleDeg =
    when (snapshot.turn) {
      PieceColor.BLUE -> 0f
      PieceColor.GREEN -> 120f
      PieceColor.RED -> 240f
      else -> 0f
    }

  val animatedAllAngle by
    animateFloatAsState(
      targetValue = turnAngleDeg,
      animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
      label = "hexPiecesAngle",
    )

  val latestSnapshot by rememberUpdatedState(snapshot)
  val latestPendingTargeting by rememberUpdatedState(pendingTargeting)
  val latestAbilityMenuCell by rememberUpdatedState(abilityMenuCell)
  val latestOnCellTap by rememberUpdatedState(onCellTap)
  val latestOnPieceLongHold by rememberUpdatedState(onPieceLongHold)
  val latestOnDragCommit by rememberUpdatedState(onDragMoveCommit)
  val latestCustomModelsById by rememberUpdatedState(customModelsById)
  val latestUniversalAbilitiesFor by rememberUpdatedState(universalAbilitiesFor)
  val holdScope = rememberCoroutineScope()
  val textMeasurer = rememberTextMeasurer()

  var dragStartCell by remember { mutableStateOf<BoardCell?>(null) }
  var dragPos by remember { mutableStateOf<Offset?>(null) }
  val takeoverSpinAnim = remember { Animatable(0f) }

  LaunchedEffect(snapshot.lastRogueTakeoverVfx?.id) {
    if (snapshot.lastRogueTakeoverVfx != null) {
      takeoverSpinAnim.snapTo(0f)
      takeoverSpinAnim.animateTo(360f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
    }
  }

  BoxWithConstraints(
    modifier = modifier.testTag("chess_board_hex"),
    contentAlignment = Alignment.Center,
  ) {
    val maxW = maxWidth
    val maxH = maxHeight
    val aspect = 20.8f / 18.6f
    val boardWidthDp = minOf(maxW, maxH * aspect)
    val boardHeightDp = boardWidthDp / aspect

    val density = LocalDensity.current
    val widthPx = with(density) { boardWidthDp.toPx() }
    val heightPx = with(density) { boardHeightDp.toPx() }
    val framePadPx = with(density) { 20.dp.toPx() }
    val innerW = (widthPx - framePadPx * 2f).coerceAtLeast(80f)
    val innerH = (heightPx - framePadPx * 2f).coerceAtLeast(80f)

    val sqrt3 = 1.7320508f
    val hexRadius = minOf(innerW / (12f * sqrt3), innerH / 18.5f)
    val originX = widthPx * 0.5f
    val originY = heightPx * 0.5f + 0.75f * hexRadius

    fun cellCenter(cell: BoardCell): Offset {
      val (ux, uy) = MultiplayerChessEngine.hexCellCenter(cell)
      return Offset(originX + ux * hexRadius, originY + uy * hexRadius)
    }

    fun hexPath(center: Offset, radius: Float): Path =
      Path().apply {
        for (i in 0 until 6) {
          val angle = (PI / 180.0) * (60.0 * i - 30.0)
          val px = center.x + radius * cos(angle).toFloat()
          val py = center.y + radius * sin(angle).toFloat()
          if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
      }

    fun hitTest(pos: Offset): BoardCell? {
      var bestCell: BoardCell? = null
      var bestDist = hexRadius * 0.96f
      for (r in 0 until hexRows) {
        val rowSize = latestSnapshot.board[r].size
        for (c in 0 until rowSize) {
          val cell = BoardCell(r, c)
          val center = cellCenter(cell)
          val d = hypot(pos.x - center.x, pos.y - center.y)
          if (d < bestDist) {
            bestDist = d
            bestCell = cell
          }
        }
      }
      return bestCell
    }

    val midShadeColor = lerp(boardTheme.lightSquare, boardTheme.darkSquare, 0.45f)

    Box(
      modifier =
        Modifier.size(boardWidthDp, boardHeightDp).graphicsLayer {
          val spin = takeoverSpinAnim.value
          if (spin > 0f && spin < 360f) {
            rotationZ = spin
          }
        }
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .pointerInput(widthPx, heightPx) {
              val touchSlop = viewConfiguration.touchSlop
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startPos = down.position
                val startCell = hitTest(startPos) ?: return@awaitEachGesture
                val startPiece =
                  latestSnapshot.board.getOrNull(startCell.row)?.getOrNull(startCell.col)
                val startFrozen = (latestSnapshot.cellMeta[startCell]?.frozenTurns ?: 0) > 0
                val targetingActive = latestPendingTargeting != null
                val menuOpen = latestAbilityMenuCell != null
                val canDrag =
                  !targetingActive &&
                    !menuOpen &&
                    !latestSnapshot.isTerminal &&
                    !startFrozen &&
                    startPiece != null &&
                    startPiece.color == latestSnapshot.turn &&
                    startPiece.type != PieceType.BARRICADE
                val canHoldForAbility =
                  !targetingActive &&
                    !menuOpen &&
                    !latestSnapshot.isTerminal &&
                    !startFrozen &&
                    startPiece != null &&
                    startPiece.color == latestSnapshot.turn &&
                    startPiece.hasAbility(
                      latestSnapshot.arcaneMode,
                      latestCustomModelsById,
                      latestUniversalAbilitiesFor(startPiece.type),
                    )

                var dragging = false
                var longHoldTriggered = false

                val holdJob =
                  if (canHoldForAbility) {
                    holdScope.launch {
                      delay(1000L)
                      if (!dragging) {
                        longHoldTriggered = true
                        dragStartCell = null
                        dragPos = null
                        latestOnPieceLongHold(startCell)
                      }
                    }
                  } else null

                try {
                  while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                      holdJob?.cancel()
                      if (longHoldTriggered) {
                        change.consume()
                      } else if (dragging) {
                        val dropCell = hitTest(change.position)
                        dragStartCell = null
                        dragPos = null
                        if (dropCell != null && dropCell != startCell) {
                          latestOnDragCommit(startCell, dropCell)
                        }
                      } else if (!change.isConsumed) {
                        latestOnCellTap(startCell)
                      }
                      break
                    }

                    val dist = hypot(change.position.x - startPos.x, change.position.y - startPos.y)
                    if (!longHoldTriggered && dist > touchSlop) {
                      holdJob?.cancel()
                      if (!dragging && canDrag) {
                        dragging = true
                        dragStartCell = startCell
                        dragPos = change.position
                        latestOnCellTap(startCell)
                      }
                    }
                    if (dragging && !longHoldTriggered) {
                      change.consume()
                      dragPos = change.position
                    }
                  }
                } finally {
                  holdJob?.cancel()
                }
              }
            }
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          // Compute outer beveled 6-sided board frame from extreme axial vertices
          fun axialPx(q: Int, r: Int): Offset {
            val ux = sqrt3 * (q + r * 0.5f)
            val uy = 1.5f * r
            return Offset(originX + ux * hexRadius, originY + uy * hexRadius)
          }

          val keyCorners = listOf(
            axialPx(1, -6), // Top-Left apex start
            axialPx(5, -6), // Top-Right apex end
            axialPx(5, 1),  // Mid-Right
            axialPx(1, 5),  // Bottom-Right
            axialPx(-6, 5), // Bottom-Left
            axialPx(-6, 1), // Mid-Left
          )
          val frameCenter = Offset(widthPx * 0.5f, heightPx * 0.5f)
          fun expandOut(p: Offset, extraPx: Float): Offset {
            val dx = p.x - frameCenter.x
            val dy = p.y - frameCenter.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            return Offset(p.x + (dx / len) * extraPx, p.y + (dy / len) * extraPx)
          }

          val outerPts = keyCorners.map { expandOut(it, hexRadius * 1.18f + 12.dp.toPx()) }
          val outerPath =
            Path().apply {
              moveTo(outerPts[0].x, outerPts[0].y)
              for (i in 1 until outerPts.size) lineTo(outerPts[i].x, outerPts[i].y)
              close()
            }

          // Drop shadow + beveled wood/slate outer hex frame
          translate(left = 0f, top = 5.dp.toPx()) {
            drawPath(outerPath, Color.Black.copy(alpha = 0.34f))
          }
          drawPath(
            path = outerPath,
            brush =
              Brush.linearGradient(
                colors =
                  listOf(
                    boardTheme.borderColor.copy(alpha = 0.96f),
                    Color(0xFF171411),
                    boardTheme.borderColor,
                  ),
                start = outerPts[0],
                end = outerPts[3],
              ),
          )
          drawPath(
            path = outerPath,
            color = AmberGold.copy(alpha = 0.40f),
            style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round),
          )

          // Player home edge indicator rails (Blue bottom, Green top-left, Red top-right)
          val railPts = keyCorners.map { expandOut(it, hexRadius * 0.92f) }
          val blueRailW = if (snapshot.turn == PieceColor.BLUE) 5.5.dp.toPx() else 3.dp.toPx()
          val greenRailW = if (snapshot.turn == PieceColor.GREEN) 5.5.dp.toPx() else 3.dp.toPx()
          val redRailW = if (snapshot.turn == PieceColor.RED) 5.5.dp.toPx() else 3.dp.toPx()

          // Blue bottom edge: corners 3 <-> 4
          drawLine(
            color = BluePieceFill.copy(alpha = if (PieceColor.BLUE in snapshot.eliminatedPlayers) 0.25f else 1f),
            start = railPts[3],
            end = railPts[4],
            strokeWidth = blueRailW,
            cap = StrokeCap.Round,
          )
          // Green top-left edge: corners 5 <-> 0
          drawLine(
            color = GreenPieceFill.copy(alpha = if (PieceColor.GREEN in snapshot.eliminatedPlayers) 0.25f else 1f),
            start = railPts[5],
            end = railPts[0],
            strokeWidth = greenRailW,
            cap = StrokeCap.Round,
          )
          // Red top-right edge: corners 1 <-> 2
          drawLine(
            color = RedPieceFill.copy(alpha = if (PieceColor.RED in snapshot.eliminatedPlayers) 0.25f else 1f),
            start = railPts[1],
            end = railPts[2],
            strokeWidth = redRailW,
            cap = StrokeCap.Round,
          )

          // Edge Labels
          val labelStyle =
            TextStyle(
              fontFamily = OutfitFontFamily,
              fontSize = 8.5.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.9.sp,
            )
          fun drawRailLabel(text: String, color: Color, a: Offset, b: Offset, angleDeg: Float) {
            val mid = Offset((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f)
            val measured = textMeasurer.measure(text, style = labelStyle.copy(color = color))
            rotate(degrees = angleDeg, pivot = mid) {
              drawText(
                textLayoutResult = measured,
                topLeft = Offset(mid.x - measured.size.width / 2f, mid.y - measured.size.height / 2f),
              )
            }
          }
          val labelPts = keyCorners.map { expandOut(it, hexRadius * 1.15f + 5.dp.toPx()) }
          drawRailLabel("BLUE", BluePieceFill, labelPts[3], labelPts[4], 0f)
          drawRailLabel("GREEN", GreenPieceFill, labelPts[5], labelPts[0], -60f)
          drawRailLabel("RED", RedPieceFill, labelPts[1], labelPts[2], 60f)

          val pieceBox = hexRadius * 1.42f

          // Draw 106 Hex Cells & Pieces
          for (r in 0 until hexRows) {
            val rowSize = snapshot.board[r].size
            for (c in 0 until rowSize) {
              val cell = BoardCell(r, c)
              val center = cellCenter(cell)
              val (aq, ar) = MultiplayerChessEngine.cellToAxial(cell)
              val shadeIdx = Math.floorMod(aq - ar, 3)
              val baseColor =
                when (shadeIdx) {
                  0 -> boardTheme.lightSquare
                  1 -> midShadeColor
                  else -> boardTheme.darkSquare
                }

              val path = hexPath(center, hexRadius * 0.985f)
              drawPath(path, baseColor)

              if (snapshot.lastMoveFrom == cell || snapshot.lastMoveTo == cell) {
                drawPath(path, boardTheme.lastMoveTint)
              }
              if (selectedCell == cell) {
                drawPath(path, boardTheme.selectedTint)
              }

              val isTargetCand = pendingTargeting?.candidateCells?.contains(cell) == true
              val isTargetChosen = pendingTargeting?.chosenCells?.contains(cell) == true
              if (isTargetCand) {
                drawPath(
                  path = path,
                  color = AmberGold.copy(alpha = if (isTargetChosen) 0.46f else 0.22f),
                )
                drawPath(
                  path = path,
                  color = if (isTargetChosen) Color(0xFF34D399) else AmberGold,
                  style = Stroke(width = if (isTargetChosen) 2.5f else 1.4f),
                )
              }

              if (cell in checkedKings) {
                drawCircle(
                  brush = Brush.radialGradient(
                    colors = listOf(CheckCrimson.copy(alpha = 0.86f), Color.Transparent),
                    center = center,
                    radius = hexRadius * 0.9f,
                  ),
                  radius = hexRadius * 0.9f,
                  center = center,
                )
              }

              drawPath(
                path = path,
                color = boardTheme.borderColor.copy(alpha = 0.42f),
                style = Stroke(width = 1.0f),
              )

              val piece = snapshot.board[r][c]
              val meta = snapshot.cellMeta[cell]
              if ((meta?.frozenTurns ?: 0) > 0) {
                drawPath(path, Color(0xFF06B6D4).copy(alpha = 0.25f))
                drawPath(path, Color(0xFF67E8F9), style = Stroke(width = 2.0f))
              }
              if (piece != null && dragStartCell != cell) {
                val rot =
                  if (viewMode == BoardViewMode.TABLETOP) {
                    when (piece.color) {
                      PieceColor.BLUE -> 0f
                      PieceColor.GREEN -> 120f
                      PieceColor.RED -> 240f
                      else -> 0f
                    }
                  } else {
                    animatedAllAngle
                  }

                drawCircle(
                  color = Color.Black.copy(alpha = 0.16f),
                  radius = pieceBox * 0.34f,
                  center = Offset(center.x, center.y + pieceBox * 0.08f),
                )

                rotate(degrees = rot, pivot = center) {
                  translate(left = center.x - pieceBox / 2f, top = center.y - pieceBox / 2f) {
                    drawChessPiece(piece = piece, boxSize = pieceBox, alpha = 1f)
                  }
                }

                if (meta?.secondLife == true) {
                  val badgePos = Offset(center.x + pieceBox * 0.28f, center.y - pieceBox * 0.26f)
                  drawSecondLifeMarker(
                    center = badgePos,
                    radius = (pieceBox * 0.17f).coerceAtLeast(4.5f),
                  )
                }

                if (meta?.isRewritten == true) {
                  val badgePos = Offset(center.x - pieceBox * 0.28f, center.y + pieceBox * 0.22f)
                  drawRewrittenMarker(
                    center = badgePos,
                    radius = (pieceBox * 0.17f).coerceAtLeast(4.5f),
                  )
                }
              }

              val legal = legalMap[cell]
              if (legal != null) {
                if (legal.capturedPiece != null) {
                  drawCircle(
                    color = Color(0x991C1917),
                    radius = hexRadius * 0.62f,
                    center = center,
                    style = Stroke(width = 2.6f),
                  )
                } else {
                  drawCircle(
                    color = Color(0x701C1917),
                    radius = hexRadius * 0.26f,
                    center = center,
                  )
                }
              }
            }
          }

          // Floating dragged piece
          val draggingFrom = dragStartCell
          val curDragPos = dragPos
          if (draggingFrom != null && curDragPos != null) {
            val piece = snapshot.board.getOrNull(draggingFrom.row)?.getOrNull(draggingFrom.col)
            if (piece != null) {
              val dragBox = pieceBox * 1.24f
              val rot =
                if (viewMode == BoardViewMode.TABLETOP) {
                  when (piece.color) {
                    PieceColor.BLUE -> 0f
                    PieceColor.GREEN -> 120f
                    PieceColor.RED -> 240f
                    else -> 0f
                  }
                } else {
                  animatedAllAngle
                }
              rotate(degrees = rot, pivot = curDragPos) {
                translate(left = curDragPos.x - dragBox / 2f, top = curDragPos.y - dragBox / 2f) {
                  drawChessPiece(piece = piece, boxSize = dragBox, alpha = 0.95f)
                }
              }
            }
          }
        }

        // Non-blocking Arcane VFX & Hazard Overlay
        ArcaneVfxOverlay(
          arcaneMode = snapshot.arcaneMode,
          splitHazard = snapshot.splitHazard,
          halfBarrierCols = snapshot.halfBarrierCols,
          pendingBombardments = snapshot.pendingBombardments,
          lastSplitVfx = snapshot.lastSplitVfx,
          lastFireballVfx = snapshot.lastFireballVfx,
          lastClearanceVfx = snapshot.lastClearanceVfx,
          lastSnipeVfx = snapshot.lastSnipeVfx,
          lastRailgunVfx = snapshot.lastRailgunVfx,
          lastTrampleVfx = snapshot.lastTrampleVfx,
          lastCustomSkillVfx = snapshot.lastCustomSkillVfx,
          lastRogueAnnihilateVfx = snapshot.lastRogueAnnihilateVfx,
          lastRogueHurlVfx = snapshot.lastRogueHurlVfx,
          lastRookReviveVfx = snapshot.lastRookReviveVfx,
          activeTurnColor = snapshot.turn,
          rowBoundsY = { row ->
            val r = row - 6
            val cy = originY + 1.5f * r * hexRadius
            (cy - hexRadius * 0.85f) to (cy + hexRadius * 0.85f)
          },
          halfSeamSegmentForCol = { col ->
            val c5 = cellCenter(BoardCell(5, col.coerceIn(0, snapshot.board[5].lastIndex)))
            val c6 = cellCenter(BoardCell(6, col.coerceIn(0, snapshot.board[6].lastIndex)))
            val seamY = (c5.y + c6.y) * 0.5f
            val midX = (c5.x + c6.x) * 0.5f
            val halfSpan = hexRadius * 0.866f
            Offset(midX - halfSpan, seamY) to Offset(midX + halfSpan, seamY)
          },
          centerForCell = { cell -> cellCenter(cell) },
          cellRadiusPx = hexRadius * 0.84f,
        )
      }

      // Sibling Overlay Box outside board pointerInput so radial menu taps never collide with board taps
      if (abilityMenuCell != null) {
        val menuPiece = snapshot.board.getOrNull(abilityMenuCell.row)?.getOrNull(abilityMenuCell.col)
        val resolvedUniversalAbilities =
          if (menuPiece != null) universalAbilitiesFor(menuPiece.type) else emptyList()
        if (menuPiece != null && menuPiece.hasAbility(snapshot.arcaneMode, customModelsById, resolvedUniversalAbilities)) {
          val center = cellCenter(abilityMenuCell)
          val pieceMeta = snapshot.cellMeta[abilityMenuCell] ?: PieceMeta()
          val cd = pieceMeta.cooldowns
          val kills = snapshot.killsByColor[snapshot.turn] ?: 0
          val universalCap = maxOf(snapshot.maxAbilitiesPerTurn, 2 + snapshot.bonusAbilitiesThisTurn)
          val universalUsedThisTurn = snapshot.abilitiesUsedThisTurn >= universalCap

          Box(modifier = Modifier.fillMaxSize()) {
            PieceAbilityRadialMenuOverlay(
              arcaneMode = snapshot.arcaneMode,
              pieceType = menuPiece.type,
              pieceMeta = pieceMeta,
              anchorPxX = center.x,
              anchorPxY = center.y,
              boardWidthPx = widthPx,
              boardHeightPx = heightPx,
              page = abilityMenuPage,
              cooldowns = cd,
              playerKills = kills,
              canSacrificeKnight = false,
              canSacrificeRook = false,
              canSacrificeBishop = false,
              canRecruit = false,
              canUpgrade = false,
              canBarricade = false,
              canEnforge = false,
              canDropoff = false,
              canBishopSwitch = MultiplayerChessEngine.canUseBishopSwitch(snapshot, abilityMenuCell),
              canBishopSnipe = MultiplayerChessEngine.canUseBishopSnipe(snapshot, abilityMenuCell),
              canBishopStraight = MultiplayerChessEngine.canUseBishopStraight(snapshot, abilityMenuCell),
              canRookFortitude = MultiplayerChessEngine.canUseRookFortitude(snapshot, abilityMenuCell),
              canRookHalf = MultiplayerChessEngine.canUseRookHalf(snapshot, abilityMenuCell),
              canRookRevive = MultiplayerChessEngine.canUseRookRevive(snapshot, abilityMenuCell),
              canSplitChess = MultiplayerChessEngine.canUseSplitChess(snapshot, abilityMenuCell),
              canBombardment = MultiplayerChessEngine.canUseBombardment(snapshot, abilityMenuCell),
              canKingRewrite = MultiplayerChessEngine.canUseKingRewrite(snapshot, abilityMenuCell),
              canClearance = MultiplayerChessEngine.canUseQueenClearance(snapshot, abilityMenuCell),
              canSummonPawn =
                MultiplayerChessEngine.canUseQueenSummon(
                  snapshot,
                  abilityMenuCell,
                  ArcaneSummonOption.PAWN,
                ),
              canSummonRook =
                MultiplayerChessEngine.canUseQueenSummon(
                  snapshot,
                  abilityMenuCell,
                  ArcaneSummonOption.ROOK,
                ),
              canSummonBishop =
                MultiplayerChessEngine.canUseQueenSummon(
                  snapshot,
                  abilityMenuCell,
                  ArcaneSummonOption.BISHOP,
                ),
              canSummonKnight =
                MultiplayerChessEngine.canUseQueenSummon(
                  snapshot,
                  abilityMenuCell,
                  ArcaneSummonOption.KNIGHT,
                ),
              canReplenish = MultiplayerChessEngine.canUseQueenReplenish(snapshot, abilityMenuCell),
              canTrample = MultiplayerChessEngine.canUseKnightTrample(snapshot, abilityMenuCell),
              isRogueKing = snapshot.turn in snapshot.rogueColors,
              canRogueAnnihilate =
                MultiplayerChessEngine.rogueAnnihilateTargets(snapshot, abilityMenuCell).isNotEmpty(),
              canRogueTakeover =
                MultiplayerChessEngine.canUseRogueTakeover(snapshot, abilityMenuCell),
              canRogueHurl =
                MultiplayerChessEngine.rogueHurlTargets(snapshot, abilityMenuCell).isNotEmpty(),
              abilityUsedThisTurn = snapshot.abilityUsedThisTurn,
              summonedThisTurn = snapshot.summonedThisTurn,
              rotationDeg = turnAngleDeg,
              onOpenSacrificeMenu = onOpenSacrificeMenu,
              onOpenSummonMenu = onOpenSummonMenu,
              onBackToMain = onBackToMainMenu,
              onSelectSacrificeOption = onSelectSacrificeOption,
              onSelectSummonOption = onSelectSummonOption,
              onCastRecruit = onCastRecruit,
              onStartUpgrade = onStartUpgrade,
              onCastBarricade = onCastBarricade,
              onStartEnforge = onStartEnforge,
              onCastDropoff = onCastDropoff,
              onStartBishopSwitch = onStartBishopSwitch,
              onStartBishopSnipe = onStartBishopSnipe,
              onCastBishopStraight = onCastBishopStraight,
              onStartRookFortitude = onStartRookFortitude,
              onStartRookHalf = onStartRookHalf,
              onStartRookRevive = onStartRookRevive,
              onCastSplitChess = onCastSplitChess,
              onCastBombardment = onCastBombardment,
              onCastKingRewrite = onCastKingRewrite,
              onCastClearance = onCastClearance,
              onStartReplenish = onStartReplenish,
              onCastTrample = onCastTrample,
              onStartRogueAnnihilate = onStartRogueAnnihilate,
              onCastRogueTakeover = onCastRogueTakeover,
              onStartRogueHurl = onStartRogueHurl,
              universalCodedAbilities = resolvedUniversalAbilities,
              universalAbilityUsedThisTurn = universalUsedThisTurn,
              onCastCustomAbility = onCastCustomAbility,
              onDismiss = onDismissAbilityMenu,
            )
          }
        }
      }
    }
  }
}
