package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.AbilityCooldownState
import com.example.chess.ApotheosisSkill
import com.example.chess.ArcaneSummonOption
import com.example.chess.BoardCell
import com.example.chess.BrilliantMoveEvent
import com.example.chess.GameMode
import com.example.chess.ImperfectFallenSkill
import com.example.chess.JuggernautEngine
import com.example.chess.JuggernautSkill
import com.example.chess.MedievalMoveKind
import com.example.chess.MultiMove
import com.example.chess.MultiSnapshot
import com.example.chess.MultiplayerChessEngine
import com.example.chess.Piece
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
import com.example.ui.theme.RedPieceFill
import com.example.ui.theme.SkyBluePieceFill
import com.example.viewmodel.BoardViewMode
import com.example.viewmodel.PendingTargeting
import com.example.viewmodel.hasAbility
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun ChessBoard(
  snapshot: MultiSnapshot,
  selectedCell: BoardCell?,
  legalMovesForSelection: List<MultiMove>,
  boardTheme: BoardThemeOption,
  viewMode: BoardViewMode,
  isFaceToFaceRotated: Boolean,
  abilityMenuCell: BoardCell?,
  abilityMenuPage: AbilityMenuPage,
  pendingTargeting: PendingTargeting?,
  boardTag: String,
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
  onSelectJuggernautSkill: (JuggernautSkill) -> Unit = {},
  onSelectApotheosisSkill: (ApotheosisSkill) -> Unit = {},
  onTriggerImperfectFallenPierce: () -> Unit = {},
  onEffortBeamTick: (List<BoardCell>, Float, Float) -> Unit = { _, _, _ -> },
  onEffortBeamFinish: () -> Unit = {},
  onDismissAbilityMenu: () -> Unit,
  customModelsById: Map<String, CustomPieceModel> = emptyMap(),
  ownedAbilitiesById: Map<String, CustomAbility> = emptyMap(),
  universalAbilitiesFor: (PieceType) -> List<CustomAbility> = { emptyList() },
  onCastCustomAbility: (CustomAbility) -> Unit = {},
  isCustomizingBoard: Boolean = false,
  customSelectedSlot: BoardCell? = null,
  customDragHoverCell: BoardCell? = null,
  customMirrorX: Boolean = false,
  onBoardGridBoundsChanged: ((Rect) -> Unit)? = null,
  onRemoveCustomSlot: (BoardCell) -> Unit = {},
  onDismissCustomHotbar: () -> Unit = {},
  isCarriageUnloadRange: Boolean = false,
  carriageUnloadIndex: Int = 0,
  onEndMedievalTurn: () -> Unit = {},
  brilliantMoveEvent: BrilliantMoveEvent? = null,
  showBrilliantVideo: Boolean = false,
  isGamePaused: Boolean = false,
  onDismissBrilliantVideo: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val gridSize = snapshot.gridSizeRows
  val legalMap = legalMovesForSelection.associateBy { it.to }
  val checkedKings =
    snapshot.inCheckColors.mapNotNull { MultiplayerChessEngine.findKing(snapshot.board, it) }.toSet()

  val turnTargetAngle =
    if (isCustomizingBoard) {
      0f
    } else {
      when (snapshot.gameMode) {
        GameMode.DUEL_2P,
        GameMode.CUSTOM,
        GameMode.CHECKERS -> if (snapshot.turn == PieceColor.BLACK) 180f else 0f
        GameMode.DUEL_4P ->
          when (snapshot.turn) {
            PieceColor.BLUE -> 0f
            PieceColor.GREEN -> 90f
            PieceColor.RED -> 180f
            PieceColor.SKY_BLUE -> 270f
            else -> 0f
          }
        GameMode.JUGGERNAUT -> 0f
      }
    }

  val animatedTurnAngle by
    animateFloatAsState(
      targetValue = turnTargetAngle,
      animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
      label = "squareTurnPieceRotation",
    )

  fun rotationForPieceColor(color: PieceColor): Float {
    if (isCustomizingBoard) return 0f
    return if (viewMode == BoardViewMode.TABLETOP) {
      if (!isFaceToFaceRotated) 0f
      else {
        when (color) {
          PieceColor.WHITE,
          PieceColor.BLUE -> 0f
          PieceColor.BLACK,
          PieceColor.RED -> 180f
          PieceColor.GREEN -> 90f
          PieceColor.SKY_BLUE -> 270f
        }
      }
    } else {
      animatedTurnAngle
    }
  }

  val borderColor by
    animateColorAsState(
      targetValue = if (!snapshot.isTerminal) AmberGold else boardTheme.borderColor,
      animationSpec = tween(220),
      label = "boardBorder",
    )

  val latestSnapshot by rememberUpdatedState(snapshot)
  val latestPendingTargeting by rememberUpdatedState(pendingTargeting)
  val latestAbilityMenuCell by rememberUpdatedState(abilityMenuCell)
  val latestIsCustomizing by rememberUpdatedState(isCustomizingBoard)
  val latestCustomModelsById by rememberUpdatedState(customModelsById)
  val latestUniversalAbilitiesFor by rememberUpdatedState(universalAbilitiesFor)
  val latestOnCellTap by rememberUpdatedState(onCellTap)
  val latestOnPieceLongHold by rememberUpdatedState(onPieceLongHold)
  val latestOnDragCommit by rememberUpdatedState(onDragMoveCommit)
  val latestOnSelectJuggernautSkill by rememberUpdatedState(onSelectJuggernautSkill)
  val latestOnSelectApotheosisSkill by rememberUpdatedState(onSelectApotheosisSkill)
  val latestOnTriggerImperfectFallenPierce by rememberUpdatedState(onTriggerImperfectFallenPierce)
  val latestOnEffortBeamTick by rememberUpdatedState(onEffortBeamTick)
  val latestOnEffortBeamFinish by rememberUpdatedState(onEffortBeamFinish)
  val holdScope = rememberCoroutineScope()

  var dragStartCell by remember { mutableStateOf<BoardCell?>(null) }
  var dragPointerPx by remember { mutableStateOf<Offset?>(null) }
  var juggernautSwipeActive by remember { mutableStateOf(false) }
  var juggernautSwipeOrigin by remember { mutableStateOf(Offset.Zero) }
  var juggernautSwipePos by remember { mutableStateOf(Offset.Zero) }
  var juggernautSelectedWedge by remember { mutableStateOf<Int?>(null) }
  var activeEffortTipNorm by remember { mutableStateOf<Offset?>(null) }
  val takeoverSpinAnim = remember { Animatable(0f) }
  val juggernautShakeAnim = remember { Animatable(0f) }

  LaunchedEffect(snapshot.lastRogueTakeoverVfx?.id) {
    if (snapshot.lastRogueTakeoverVfx != null) {
      takeoverSpinAnim.snapTo(0f)
      takeoverSpinAnim.animateTo(360f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
    }
  }

  LaunchedEffect(
    snapshot.lastEaterVfx?.id,
    snapshot.lastIllusionaryBeamVfx?.id,
    snapshot.lastJuggernautHitVfx?.id,
    snapshot.lastDamnedVfx?.id,
    snapshot.lastEffortTickVfx?.id,
    snapshot.lastDominionVfx?.id,
    snapshot.lastJuggernautDodgeVfx?.id,
    snapshot.lastPierceVfx?.id,
  ) {
    if (
      snapshot.gameMode == GameMode.JUGGERNAUT &&
        (snapshot.lastEaterVfx != null ||
          snapshot.lastIllusionaryBeamVfx != null ||
          snapshot.lastJuggernautHitVfx != null ||
          snapshot.lastDamnedVfx != null ||
          snapshot.lastEffortTickVfx != null ||
          snapshot.lastDominionVfx != null ||
          snapshot.lastJuggernautDodgeVfx != null ||
          snapshot.lastPierceVfx != null)
    ) {
      juggernautShakeAnim.snapTo(1f)
      juggernautShakeAnim.animateTo(0f, tween(durationMillis = 340, easing = LinearEasing))
    }
  }

  BoxWithConstraints(
    modifier = modifier.testTag(boardTag),
    contentAlignment = Alignment.Center,
  ) {
    val boardSideDp = minOf(maxWidth, maxHeight)
    val innerSideDp = (boardSideDp - 8.dp).coerceAtLeast(80.dp)
    val squareSideDp = innerSideDp / gridSize.toFloat()
    val density = LocalDensity.current
    val innerSidePx = with(density) { innerSideDp.toPx() }
    val squareSidePx = innerSidePx / gridSize.toFloat()

    Box(
      modifier =
        Modifier.size(boardSideDp)
          .graphicsLayer {
            val spin = takeoverSpinAnim.value
            if (spin > 0f && spin < 360f) {
              rotationZ = spin
            }
            val shake = juggernautShakeAnim.value
            if (shake > 0.01f) {
              val amp = 7.dp.toPx() * shake
              translationX = kotlin.math.sin(shake * 42f) * amp
              translationY = kotlin.math.cos(shake * 33f) * amp * 0.65f
            }
          }
          .shadow(elevation = 8.dp, shape = RoundedCornerShape(10.dp))
          .clip(RoundedCornerShape(10.dp))
          .background(boardTheme.borderColor)
          .then(
            if (snapshot.gameMode == GameMode.DUEL_4P) {
              Modifier.drawBehind {
                val stroke = 4.dp.toPx()
                drawLine(RedPieceFill, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
                drawLine(
                  BluePieceFill,
                  Offset(0f, size.height - stroke / 2),
                  Offset(size.width, size.height - stroke / 2),
                  stroke,
                )
                drawLine(GreenPieceFill, Offset(stroke / 2, 0f), Offset(stroke / 2, size.height), stroke)
                drawLine(
                  SkyBluePieceFill,
                  Offset(size.width - stroke / 2, 0f),
                  Offset(size.width - stroke / 2, size.height),
                  stroke,
                )
              }
            } else {
              Modifier.border(width = 2.dp, color = borderColor, shape = RoundedCornerShape(10.dp))
            }
          )
          .padding(4.dp),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier =
          Modifier.size(innerSideDp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .clip(RoundedCornerShape(6.dp))
            .onGloballyPositioned { onBoardGridBoundsChanged?.invoke(it.boundsInRoot()) }
            .pointerInput(innerSidePx, gridSize) {
              val touchSlop = viewConfiguration.touchSlop
              val swipeThresholdPx = with(density) { 20.dp.toPx() }
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startPos = down.position

                // Effort live 4.0s strict drag beam handler (Apotheosis Skill 2)
                if (latestPendingTargeting is PendingTargeting.ApotheosisEffortBeam) {
                  val beamStartMs = System.currentTimeMillis()
                  val totalMs = JuggernautEngine.EFFORT_DURATION_MS
                  val tickIntervalMs = JuggernautEngine.EFFORT_TICK_INTERVAL_MS
                  val maxTicks = (totalMs / tickIntervalMs).toInt()
                  var curTip = Offset(
                    (startPos.x / innerSidePx).coerceIn(0f, 1f),
                    (startPos.y / innerSidePx).coerceIn(0f, 1f),
                  )
                  activeEffortTipNorm = curTip
                  var finished = false

                  fun computeBeamHitCells(tipNorm: Offset): List<BoardCell> {
                    val bossCell = JuggernautEngine.findBossCell(latestSnapshot.board) ?: return emptyList()
                    val bx = (bossCell.col + 0.5f) * squareSidePx
                    val by = (bossCell.row + 0.5f) * squareSidePx
                    val tx = tipNorm.x * innerSidePx
                    val ty = tipNorm.y * innerSidePx
                    val dx = tx - bx
                    val dy = ty - by
                    val segLen = hypot(dx, dy).coerceAtLeast(1f)
                    val ux = dx / segLen
                    val uy = dy / segLen
                    val hits = mutableListOf<BoardCell>()
                    for (rr in 0 until gridSize) {
                      for (cc in 0 until gridSize) {
                        val cx = (cc + 0.5f) * squareSidePx
                        val cy = (rr + 0.5f) * squareSidePx
                        val px = cx - bx
                        val py = cy - by
                        val proj = px * ux + py * uy
                        if (proj < -squareSidePx * 0.25f || proj > segLen + squareSidePx * 0.45f) continue
                        val perp = kotlin.math.abs(px * uy - py * ux)
                        if (perp <= squareSidePx * 0.68f) {
                          hits.add(BoardCell(rr, cc))
                        }
                      }
                    }
                    return hits
                  }

                  fun finishBeamOnce() {
                    if (!finished) {
                      finished = true
                      activeEffortTipNorm = null
                      latestOnEffortBeamFinish()
                    }
                  }

                  val effortJob = holdScope.launch {
                    for (tick in 1..maxTicks) {
                      val deadline = beamStartMs + tick * tickIntervalMs
                      val sleepMs = (deadline - System.currentTimeMillis()).coerceAtLeast(0L)
                      if (sleepMs > 0L) delay(sleepMs)
                      if (finished || System.currentTimeMillis() - beamStartMs > totalMs + 30L) break
                      val tipSnap = activeEffortTipNorm ?: curTip
                      val hits = computeBeamHitCells(tipSnap)
                      latestOnEffortBeamTick(hits, tipSnap.x, tipSnap.y)
                      if (latestSnapshot.isTerminal) break
                    }
                    finishBeamOnce()
                  }

                  try {
                    while (!finished) {
                      val remMs = (totalMs - (System.currentTimeMillis() - beamStartMs)).coerceAtLeast(0L)
                      if (remMs == 0L) {
                        effortJob.cancel()
                        finishBeamOnce()
                        break
                      }
                      val event = withTimeoutOrNull(remMs) { awaitPointerEvent() }
                      if (event == null || finished || System.currentTimeMillis() - beamStartMs >= totalMs) {
                        effortJob.cancel()
                        finishBeamOnce()
                        break
                      }
                      val change = event.changes.firstOrNull { it.id == down.id } ?: break
                      if (!change.pressed) {
                        effortJob.cancel()
                        finishBeamOnce()
                        change.consume()
                        break
                      }
                      change.consume()
                      if (!finished) {
                        curTip = Offset(
                          (change.position.x / innerSidePx).coerceIn(0f, 1f),
                          (change.position.y / innerSidePx).coerceIn(0f, 1f),
                        )
                        activeEffortTipNorm = curTip
                      }
                    }
                  } finally {
                    effortJob.cancel()
                    finishBeamOnce()
                  }
                  return@awaitEachGesture
                }

                fun posToCell(pos: Offset): BoardCell? {
                  val c = (pos.x / squareSidePx).toInt()
                  val r = (pos.y / squareSidePx).toInt()
                  return if (r in 0 until gridSize && c in 0 until gridSize) BoardCell(r, c) else null
                }

                val startCell = posToCell(startPos) ?: return@awaitEachGesture
                val startPiece =
                  latestSnapshot.board.getOrNull(startCell.row)?.getOrNull(startCell.col)
                val startFrozen = (latestSnapshot.cellMeta[startCell]?.frozenTurns ?: 0) > 0
                val targetingActive = latestPendingTargeting != null
                val menuOpen = latestAbilityMenuCell != null
                val customizing = latestIsCustomizing
                val isJuggernautBlackTurn =
                  !customizing &&
                    !targetingActive &&
                    !menuOpen &&
                    !latestSnapshot.isTerminal &&
                    latestSnapshot.gameMode == GameMode.JUGGERNAUT &&
                    latestSnapshot.turn == PieceColor.BLACK

                val canDrag =
                  !customizing &&
                    !targetingActive &&
                    !menuOpen &&
                    !latestSnapshot.isTerminal &&
                    !startFrozen &&
                    startPiece != null &&
                    startPiece.color == latestSnapshot.turn &&
                    startPiece.type != PieceType.BARRICADE &&
                    startPiece.type != PieceType.WALL &&
                    startPiece.type != PieceType.GATE
                val canHoldForAbility =
                  !customizing &&
                    !targetingActive &&
                    !menuOpen &&
                    !latestSnapshot.isTerminal &&
                    !startFrozen &&
                    !isJuggernautBlackTurn &&
                    startPiece != null &&
                    startPiece.color == latestSnapshot.turn &&
                    startPiece.hasAbility(
                      latestSnapshot.arcaneMode,
                      latestCustomModelsById,
                      latestUniversalAbilitiesFor(startPiece.type),
                    )

                var dragging = false
                var longHoldTriggered = false
                var swipeWheelTriggered = false

                fun resolveWedgeIndex(origin: Offset, cur: Offset): Int? {
                  val dx = cur.x - origin.x
                  val dy = cur.y - origin.y
                  if (hypot(dx, dy) < swipeThresholdPx) return null
                  val deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                  // 3 triangular wedges split at -30°, 90°, -150°:
                  // 0 = Top (-150°..-30°) | 2 = Bottom-Right (-30°..90°) | 1 = Bottom-Left (else)
                  return when {
                    deg >= -150f && deg < -30f -> 0
                    deg >= -30f && deg < 90f -> 2
                    else -> 1
                  }
                }

                val holdJob =
                  when {
                    isJuggernautBlackTurn -> {
                      holdScope.launch {
                        delay(240L)
                        if (!dragging) {
                          swipeWheelTriggered = true
                          dragStartCell = null
                          dragPointerPx = null
                          juggernautSwipeOrigin = startPos
                          juggernautSwipePos = startPos
                          juggernautSelectedWedge = null
                          juggernautSwipeActive = true
                        }
                      }
                    }
                    canHoldForAbility -> {
                      holdScope.launch {
                        delay(1000L)
                        if (!dragging) {
                          longHoldTriggered = true
                          dragStartCell = null
                          dragPointerPx = null
                          latestOnPieceLongHold(startCell)
                        }
                      }
                    }
                    else -> null
                  }

                try {
                  while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break

                    if (!change.pressed) {
                      holdJob?.cancel()
                      if (swipeWheelTriggered) {
                        val pickedWedge = resolveWedgeIndex(startPos, change.position)
                        juggernautSwipeActive = false
                        juggernautSelectedWedge = null
                        change.consume()
                        if (pickedWedge != null) {
                          if (latestSnapshot.juggernautPhase >= 3) {
                            if (JuggernautEngine.canUseImperfectFallenSkill(latestSnapshot)) {
                              latestOnTriggerImperfectFallenPierce()
                            }
                          } else if (latestSnapshot.juggernautPhase == 2) {
                            val skill = when (pickedWedge) {
                              0 -> ApotheosisSkill.DAMNED
                              1 -> ApotheosisSkill.EFFORT
                              else -> ApotheosisSkill.DOMINION
                            }
                            if (JuggernautEngine.canUseApotheosisSkill(latestSnapshot, skill)) {
                              latestOnSelectApotheosisSkill(skill)
                            }
                          } else {
                            val skill = when (pickedWedge) {
                              0 -> JuggernautSkill.UNSTABLE_ORB
                              1 -> JuggernautSkill.EATER
                              else -> JuggernautSkill.ILLUSIONARY_BEAM
                            }
                            if (JuggernautEngine.canUseSkill(latestSnapshot, skill)) {
                              latestOnSelectJuggernautSkill(skill)
                            }
                          }
                        }
                      } else if (longHoldTriggered) {
                        change.consume()
                      } else if (dragging) {
                        val dropCell = posToCell(change.position)
                        dragStartCell = null
                        dragPointerPx = null
                        if (dropCell != null && dropCell != startCell) {
                          latestOnDragCommit(startCell, dropCell)
                        }
                      } else if (!change.isConsumed) {
                        latestOnCellTap(startCell)
                      }
                      break
                    }

                    if (swipeWheelTriggered) {
                      change.consume()
                      juggernautSwipePos = change.position
                      juggernautSelectedWedge = resolveWedgeIndex(startPos, change.position)
                    } else {
                      val dist = hypot(change.position.x - startPos.x, change.position.y - startPos.y)
                      if (!longHoldTriggered && dist > touchSlop) {
                        holdJob?.cancel()
                        if (!dragging && canDrag) {
                          dragging = true
                          dragStartCell = startCell
                          dragPointerPx = change.position
                          latestOnCellTap(startCell)
                        }
                      }

                      if (dragging && !longHoldTriggered) {
                        change.consume()
                        dragPointerPx = change.position
                      }
                    }
                  }
                } finally {
                  holdJob?.cancel()
                  juggernautSwipeActive = false
                  juggernautSelectedWedge = null
                }
              }
            }
      ) {
        Column(modifier = Modifier.fillMaxSize()) {
          for (r in 0 until gridSize) {
            Row(modifier = Modifier.weight(1f)) {
              for (c in 0 until gridSize) {
                val cell = BoardCell(r, c)
                val piece: Piece? = snapshot.board[r][c]
                val meta = snapshot.cellMeta[cell]
                val isLight = (r + c) % 2 == 0
                val baseColor = if (isLight) boardTheme.lightSquare else boardTheme.darkSquare
                val labelColor = if (isLight) boardTheme.darkSquare else boardTheme.lightSquare

                val isSelected = selectedCell == cell
                val isCustomSlotSelected = isCustomizingBoard && customSelectedSlot == cell
                val mirroredHoverCell =
                  if (isCustomizingBoard && customDragHoverCell != null && customMirrorX) {
                    BoardCell(customDragHoverCell.row, 7 - customDragHoverCell.col)
                  } else null
                val isDragHoverTarget =
                  isCustomizingBoard && (customDragHoverCell == cell || mirroredHoverCell == cell)
                val isLastMove = snapshot.lastMoveFrom == cell || snapshot.lastMoveTo == cell
                val legalMove = legalMap[cell]
                val isCheckedKing = cell in checkedKings
                val isFrozenCell = (meta?.frozenTurns ?: 0) > 0
                val stunTurns = meta?.stunTurns ?: 0
                val isStunnedCell = stunTurns > 0
                val scourgeFireTurns =
                  if (snapshot.gameMode == GameMode.JUGGERNAUT) snapshot.scourgeFireTurns[cell] ?: 0 else 0
                val isScourgeFire = scourgeFireTurns > 0
                val isDragOrigin = dragStartCell == cell
                val isTargetCandidate = pendingTargeting?.candidateCells?.contains(cell) == true
                val isTargetChosen = pendingTargeting?.chosenCells?.contains(cell) == true
                val juggernautTargetSkill = (pendingTargeting as? PendingTargeting.JuggernautSkillTarget)?.skill
                val isPierceTarget = pendingTargeting is PendingTargeting.JuggernautPierceTarget

                Box(
                  modifier =
                    Modifier.weight(1f)
                      .fillMaxSize()
                      .background(baseColor)
                      .then(
                        if (isLastMove) Modifier.background(boardTheme.lastMoveTint)
                        else Modifier
                      )
                      .then(
                        if (isSelected) Modifier.background(boardTheme.selectedTint)
                        else Modifier
                      )
                      .then(
                        if (isFrozenCell) {
                          Modifier.background(Color(0xFF06B6D4).copy(alpha = 0.24f))
                            .border(width = 1.6.dp, color = Color(0xFF67E8F9))
                        } else Modifier
                      )
                      .then(
                        if (isScourgeFire) {
                          Modifier.background(
                            Brush.radialGradient(
                              colors =
                                listOf(
                                  Color(0xFFEA580C).copy(alpha = 0.72f),
                                  Color(0xFF991B1B).copy(alpha = 0.80f),
                                  Color(0xFF450A0A).copy(alpha = 0.88f),
                                )
                            )
                          ).border(width = 1.8.dp, color = Color(0xFFFACC15))
                        } else Modifier
                      )
                      .then(
                        if (isStunnedCell) {
                          Modifier.background(Color(0xFFFACC15).copy(alpha = 0.22f))
                            .border(width = 1.8.dp, color = Color(0xFF38BDF8))
                        } else Modifier
                      )
                      .then(
                        if (isCustomSlotSelected) {
                          Modifier.background(AmberGold.copy(alpha = 0.36f))
                            .border(width = 2.dp, color = AmberGold)
                        } else if (isDragHoverTarget) {
                          val previewColor = MultiplayerChessEngine.autoColorForCustomRow(r)
                          val tint =
                            if (previewColor == PieceColor.BLACK) Color(0xFF38BDF8) else AmberGold
                          Modifier.background(tint.copy(alpha = 0.34f))
                            .border(width = 2.dp, color = tint)
                        } else Modifier
                      )
                      .then(
                        if (isTargetCandidate) {
                          val targetColor =
                            when {
                              isPierceTarget -> Color(0xFF94A3B8)
                              juggernautTargetSkill == JuggernautSkill.UNSTABLE_ORB -> Color(0xFF22D3EE)
                              juggernautTargetSkill == JuggernautSkill.EATER -> Color(0xFFEF4444)
                              juggernautTargetSkill == JuggernautSkill.ILLUSIONARY_BEAM -> Color(0xFFC084FC)
                              else -> AmberGold
                            }
                          Modifier.background(
                            targetColor.copy(
                              alpha =
                                when {
                                  isTargetChosen -> 0.44f
                                  isPierceTarget -> 0.12f
                                  juggernautTargetSkill == JuggernautSkill.EATER -> 0.16f
                                  juggernautTargetSkill != null -> 0.14f
                                  else -> 0.20f
                                }
                            )
                          ).border(
                            width = if (isTargetChosen) 1.8.dp else 1.dp,
                            color =
                              if (isTargetChosen) Color(0xFF34D399)
                              else if (isPierceTarget) Color(0xFFCBD5E1).copy(alpha = 0.42f)
                              else targetColor.copy(alpha = 0.78f),
                          )
                        } else Modifier
                      )
                      .then(
                        if (isCheckedKing) {
                          Modifier.background(
                            Brush.radialGradient(
                              colors = listOf(CheckCrimson.copy(alpha = 0.85f), Color.Transparent)
                            )
                          )
                        } else {
                          Modifier
                        }
                      ),
                  contentAlignment = Alignment.Center,
                ) {
                  if (snapshot.gameMode.showsRankFileLabels) {
                    if (c == 0) {
                      Text(
                        text = "${8 - r}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = (squareSideDp.value * 0.21f).coerceIn(7f, 11f).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = labelColor.copy(alpha = 0.85f),
                        modifier = Modifier.align(Alignment.TopStart).padding(2.dp),
                      )
                    }
                    if (r == 7) {
                      Text(
                        text = "${'a' + c}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = (squareSideDp.value * 0.21f).coerceIn(7f, 11f).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = labelColor.copy(alpha = 0.85f),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp),
                      )
                    }
                  }

                  if (brilliantMoveEvent?.cell == cell) {
                    BrilliantPieceGlow(squareSideDp = squareSideDp)
                  }

                  if (piece != null) {
                    ChessPieceGraphic(
                      piece = piece,
                      alpha = if (isDragOrigin) 0.22f else 1f,
                      customModelsById = customModelsById,
                      modifier =
                        Modifier.fillMaxSize(0.86f).graphicsLayer {
                          rotationZ = rotationForPieceColor(piece.color)
                        },
                    )
                  }

                  if (brilliantMoveEvent?.cell == cell) {
                    BrilliantSquareBadge(
                      squareSideDp = squareSideDp,
                      modifier =
                        Modifier.align(
                          if (meta?.secondLife == true) Alignment.TopStart else Alignment.TopEnd
                        ),
                    )
                  }

                  if (piece != null && meta?.secondLife == true) {
                    val badgeSize = (squareSideDp * 0.28f).coerceIn(10.dp, 16.dp)
                    Canvas(
                      modifier =
                        Modifier.align(Alignment.TopEnd)
                          .padding(1.5.dp)
                          .size(badgeSize)
                    ) {
                      drawSecondLifeMarker(
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = size.minDimension * 0.46f,
                      )
                    }
                  }

                  if (piece != null && meta?.isRewritten == true) {
                    val badgeSize = (squareSideDp * 0.28f).coerceIn(10.dp, 16.dp)
                    Canvas(
                      modifier =
                        Modifier.align(Alignment.BottomStart)
                          .padding(1.5.dp)
                          .size(badgeSize)
                    ) {
                      drawRewrittenMarker(
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = size.minDimension * 0.46f,
                      )
                    }
                  }

                  if (isScourgeFire) {
                    Box(
                      modifier =
                        Modifier.align(Alignment.BottomEnd)
                          .padding(1.dp)
                          .background(Color(0xCC7C2D12), RoundedCornerShape(4.dp))
                          .padding(horizontal = 3.dp, vertical = 0.5.dp)
                    ) {
                      Text(
                        text = "$scourgeFireTurns",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = (squareSideDp.value * 0.19f).coerceIn(7f, 10f).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFEF08A),
                      )
                    }
                  }

                  if (piece?.type == PieceType.JUGGERNAUT) {
                    if (snapshot.juggernautPhase >= 3) {
                      val totalDodges = JuggernautEngine.IMPERFECT_FALLEN_DODGES
                      val dodgesLeft = snapshot.juggernautDodgesRemaining.coerceIn(0, totalDodges)
                      val bossHp = (meta?.hp ?: JuggernautEngine.IMPERFECT_FALLEN_MAX_HP).coerceIn(0, 1)
                      Canvas(modifier = Modifier.fillMaxSize(0.96f)) {
                        val strokeW = (size.minDimension * 0.088f).coerceIn(2.8f, 5.4f)
                        val pad = strokeW * 0.65f
                        val arcSize = androidx.compose.ui.geometry.Size(size.width - pad * 2f, size.height - pad * 2f)
                        val topLeft = Offset(pad, pad)
                        val gapDeg = 14f
                        val sweepDeg = (360f / totalDodges) - gapDeg
                        drawCircle(
                          brush = Brush.radialGradient(
                            colors = listOf(
                              if (dodgesLeft == 0) Color(0x66FF1744) else Color(0x4494A3B8),
                              Color.Transparent,
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            radius = size.minDimension * 0.52f,
                          ),
                          radius = size.minDimension * 0.52f,
                          center = Offset(size.width * 0.5f, size.height * 0.5f),
                        )
                        // 5 non-regenerating ash-silver dodge segments around the Imperfect Fallen
                        for (i in 0 until totalDodges) {
                          val startDeg = -90f + i * (360f / totalDodges) + gapDeg * 0.5f
                          val isDodgeActive = i < dodgesLeft
                          drawArc(
                            color = Color(0xCC090D16),
                            startAngle = startDeg,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW + 2.4f, cap = StrokeCap.Round),
                          )
                          drawArc(
                            color =
                              if (isDodgeActive) Color(0xFFE2E8F0)
                              else Color(0xFF334155).copy(alpha = 0.45f),
                            startAngle = startDeg,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round),
                          )
                          if (isDodgeActive) {
                            drawArc(
                              color = Color.White.copy(alpha = 0.85f),
                              startAngle = startDeg + 4f,
                              sweepAngle = (sweepDeg - 8f).coerceAtLeast(4f),
                              useCenter = false,
                              topLeft = topLeft,
                              size = arcSize,
                              style = Stroke(width = strokeW * 0.32f, cap = StrokeCap.Round),
                            )
                          }
                        }
                        // Inner 1 HP ring
                        val innerPad = pad + strokeW * 1.15f
                        val innerSize = androidx.compose.ui.geometry.Size(
                          (size.width - innerPad * 2f).coerceAtLeast(4f),
                          (size.height - innerPad * 2f).coerceAtLeast(4f),
                        )
                        drawArc(
                          color = if (bossHp > 0) Color(0xFFFF1744) else Color(0xFF475569),
                          startAngle = 0f,
                          sweepAngle = 360f,
                          useCenter = false,
                          topLeft = Offset(innerPad, innerPad),
                          size = innerSize,
                          style = Stroke(width = (strokeW * 0.46f).coerceAtLeast(1.4f)),
                        )
                      }
                      Box(
                        modifier =
                          Modifier.align(Alignment.BottomCenter)
                            .padding(bottom = 1.dp)
                            .background(Color(0xE60F172A), RoundedCornerShape(4.dp))
                            .border(0.8.dp, Color(0xFF94A3B8), RoundedCornerShape(4.dp))
                            .padding(horizontal = 3.dp, vertical = 0.5.dp)
                      ) {
                        Text(
                          text = "1HP·${dodgesLeft}D",
                          fontFamily = JetBrainsMonoFontFamily,
                          fontSize = (squareSideDp.value * 0.16f).coerceIn(6.5f, 9.5f).sp,
                          fontWeight = FontWeight.Black,
                          color = if (dodgesLeft > 0) Color(0xFFE2E8F0) else Color(0xFFFF5252),
                        )
                      }
                    } else {
                      val totalSegments = JuggernautEngine.maxHpForPhase(snapshot.juggernautPhase)
                      val bossHp = (meta?.hp ?: totalSegments).coerceIn(0, totalSegments)
                      val isLowHp = bossHp <= 1 || (totalSegments >= 5 && bossHp <= 2)
                      Canvas(modifier = Modifier.fillMaxSize(0.96f)) {
                        val strokeW = (size.minDimension * 0.088f).coerceIn(2.8f, 5.4f)
                        val pad = strokeW * 0.65f
                        val arcSize = androidx.compose.ui.geometry.Size(size.width - pad * 2f, size.height - pad * 2f)
                        val topLeft = Offset(pad, pad)
                        val gapDeg = 14f
                        val sweepDeg = (360f / totalSegments) - gapDeg
                        if (isLowHp) {
                          drawCircle(
                            brush = Brush.radialGradient(
                              colors = listOf(Color(0x55FF1744), Color.Transparent),
                              center = Offset(size.width * 0.5f, size.height * 0.5f),
                              radius = size.minDimension * 0.52f,
                            ),
                            radius = size.minDimension * 0.52f,
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                          )
                        }
                        for (i in 0 until totalSegments) {
                          val startDeg = -90f + i * (360f / totalSegments) + gapDeg * 0.5f
                          val isActive = i < bossHp
                          drawArc(
                            color = Color(0xBB0F172A),
                            startAngle = startDeg,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW + 2.4f, cap = StrokeCap.Round),
                          )
                          drawArc(
                            color =
                              if (isActive) {
                                if (isLowHp) Color(0xFFFF1744) else Color(0xFFEF4444)
                              } else {
                                Color(0xFF475569).copy(alpha = 0.52f)
                              },
                            startAngle = startDeg,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round),
                          )
                          if (isActive) {
                            drawArc(
                              color = (if (isLowHp) Color(0xFFFDE047) else Color(0xFFFECACA)).copy(alpha = 0.78f),
                              startAngle = startDeg + 4f,
                              sweepAngle = (sweepDeg - 8f).coerceAtLeast(4f),
                              useCenter = false,
                              topLeft = topLeft,
                              size = arcSize,
                              style = Stroke(width = strokeW * 0.34f, cap = StrokeCap.Round),
                            )
                          }
                        }
                      }
                    }
                  }

                  // Fractional White HP bar when damaged by Apotheosis Effort beam (0.25 per 0.5s)
                  val hpFrac = meta?.hpFloat ?: 1f
                  if (piece != null && piece.color == PieceColor.WHITE && hpFrac < 0.99f) {
                    Box(
                      modifier =
                        Modifier.align(Alignment.BottomCenter)
                          .fillMaxWidth(0.76f)
                          .padding(bottom = 2.dp)
                          .height(3.5.dp)
                          .clip(RoundedCornerShape(2.dp))
                          .background(Color(0xCC0F172A))
                    ) {
                      Box(
                        modifier =
                          Modifier.fillMaxWidth(hpFrac.coerceIn(0.05f, 1f))
                            .fillMaxHeight()
                            .background(Color(0xFFEF4444))
                      )
                    }
                  }

                  if (isTargetCandidate && juggernautTargetSkill != null) {
                    Canvas(modifier = Modifier.fillMaxSize(0.90f)) {
                      when (juggernautTargetSkill) {
                        JuggernautSkill.EATER -> {
                          val corner = size.minDimension * 0.20f
                          val s = size.minDimension
                          val c = Color(0xFFEF4444).copy(alpha = 0.85f)
                          drawLine(c, Offset(0f, 0f), Offset(corner, 0f), strokeWidth = 2.2f)
                          drawLine(c, Offset(0f, 0f), Offset(0f, corner), strokeWidth = 2.2f)
                          drawLine(c, Offset(s, s), Offset(s - corner, s), strokeWidth = 2.2f)
                          drawLine(c, Offset(s, s), Offset(s, s - corner), strokeWidth = 2.2f)
                        }
                        JuggernautSkill.UNSTABLE_ORB -> {
                          val corner = size.minDimension * 0.18f
                          val s = size.minDimension
                          val c = Color(0xFF22D3EE).copy(alpha = 0.72f)
                          drawLine(c, Offset(0f, 0f), Offset(corner, 0f), strokeWidth = 2f)
                          drawLine(c, Offset(0f, 0f), Offset(0f, corner), strokeWidth = 2f)
                          drawLine(c, Offset(s, s), Offset(s - corner, s), strokeWidth = 2f)
                          drawLine(c, Offset(s, s), Offset(s, s - corner), strokeWidth = 2f)
                        }
                        JuggernautSkill.ILLUSIONARY_BEAM -> {
                          if (piece != null && piece.color != PieceColor.BLACK) {
                            drawCircle(
                              color = Color(0xFFE879F9).copy(alpha = 0.85f),
                              radius = size.minDimension * 0.42f,
                              style = Stroke(width = 2.2f),
                            )
                          }
                        }
                      }
                    }
                  }

                  if (isStunnedCell && piece != null) {
                    val isOvercharged = stunTurns >= 4
                    Box(
                      modifier =
                        Modifier.align(Alignment.TopStart)
                          .padding(1.dp)
                          .background(
                            if (isOvercharged) Color(0xEE6B21A8) else Color(0xDD0369A1),
                            RoundedCornerShape(4.dp),
                          )
                          .border(
                            width = 0.8.dp,
                            color = if (isOvercharged) Color(0xFFE879F9) else Color(0xFF7DD3FC),
                            shape = RoundedCornerShape(4.dp),
                          )
                          .padding(horizontal = 2.5.dp, vertical = 0.5.dp)
                    ) {
                      Text(
                        text = "⚡$stunTurns",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = (squareSideDp.value * 0.17f).coerceIn(6.5f, 9f).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isOvercharged) Color(0xFFFEF08A) else Color(0xFFFDE047),
                      )
                    }
                  }

                  if (legalMove != null) {
                    val isOrbCaptureTarget =
                      snapshot.gameMode == GameMode.JUGGERNAUT && cell == snapshot.activeOrbCell
                    if (legalMove.capturedPiece != null || isOrbCaptureTarget) {
                      Box(
                        modifier =
                          Modifier.fillMaxSize(0.88f)
                            .border(
                              width = (squareSideDp * 0.09f).coerceAtLeast(2.dp),
                              color = if (isOrbCaptureTarget) Color(0xCC22D3EE) else Color(0x661C1917),
                              shape = CircleShape,
                            )
                      )
                    } else {
                      Box(
                        modifier =
                          Modifier.size(squareSideDp * 0.30f)
                            .clip(CircleShape)
                            .background(Color(0x551C1917))
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Floating Drag Piece
        val draggingFrom = dragStartCell
        val curPtr = dragPointerPx
        if (draggingFrom != null && curPtr != null) {
          val piece = snapshot.board.getOrNull(draggingFrom.row)?.getOrNull(draggingFrom.col)
          if (piece != null) {
            val floatingPx = squareSidePx * 1.16f
            val ox = (curPtr.x - floatingPx / 2f).roundToInt()
            val oy = (curPtr.y - floatingPx / 2f).roundToInt()
            Box(
              modifier =
                Modifier.offset { IntOffset(ox, oy) }
                  .size(squareSideDp * 1.16f)
                  .graphicsLayer { rotationZ = rotationForPieceColor(piece.color) },
              contentAlignment = Alignment.Center,
            ) {
              ChessPieceGraphic(piece = piece, alpha = 0.96f, customModelsById = customModelsById)
            }
          }
        }

        // Custom Setup Center Auto-Recolor Seam (between rows 3 & 4 / ranks 5 & 4)
        if (isCustomizingBoard) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val seamY = 4f * squareSidePx
            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            drawLine(
              color = Color.Black.copy(alpha = 0.65f),
              start = Offset(0f, seamY),
              end = Offset(size.width, seamY),
              strokeWidth = 3.6f,
            )
            drawLine(
              color = AmberGold.copy(alpha = 0.92f),
              start = Offset(0f, seamY),
              end = Offset(size.width, seamY),
              strokeWidth = 1.8f,
              pathEffect = dash,
            )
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
          rowBoundsY = { row -> (row * squareSidePx) to ((row + 1) * squareSidePx) },
          halfSeamSegmentForCol = { col ->
            val seamRow = if (snapshot.gameMode.isEightByEight) 4 else 6
            val seamY = seamRow * squareSidePx
            Offset(col * squareSidePx, seamY) to Offset((col + 1) * squareSidePx, seamY)
          },
          centerForCell = { cell ->
            Offset((cell.col + 0.5f) * squareSidePx, (cell.row + 0.5f) * squareSidePx)
          },
          cellRadiusPx = squareSidePx * 0.45f,
        )

        if (snapshot.gameMode == GameMode.JUGGERNAUT) {
          ApotheosisWingsUnderlay(
            snapshot = snapshot,
            boardFlipped = false,
          )
          JuggernautVfxOverlay(
            snapshot = snapshot,
            boardFlipped = false,
            activeEffortTipNorm = activeEffortTipNorm,
          )
        }

        // Juggernaut Hold-and-Swipe Triangular 3-Skill Selector (Black-dimmed scrim + 3 triangular lines)
        if (juggernautSwipeActive) {
          JuggernautTriangularSwipeOverlay(
            snapshot = snapshot,
            selectedWedge = juggernautSelectedWedge,
            swipeOrigin = juggernautSwipeOrigin,
            swipePos = juggernautSwipePos,
          )
        }

        // Live Effort Rainbow Laser prompt pill before dragging
        if (pendingTargeting is PendingTargeting.ApotheosisEffortBeam && activeEffortTipNorm == null) {
          Box(
            modifier = Modifier.fillMaxSize().padding(top = 12.dp),
            contentAlignment = Alignment.TopCenter,
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = Color(0xEE120718),
              modifier =
                Modifier.border(
                  1.5.dp,
                  Brush.horizontalGradient(
                    listOf(
                      Color(0xFFFF1744),
                      Color(0xFFFFEA00),
                      Color(0xFF00E676),
                      Color(0xFF00E5FF),
                      Color(0xFFD946EF),
                    )
                  ),
                  RoundedCornerShape(10.dp),
                ),
            ) {
              Text(
                text = "Hold & drag rainbow laser (4.0s)",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }
          }
        } else if (pendingTargeting is PendingTargeting.JuggernautPierceTarget) {
          Box(
            modifier = Modifier.fillMaxSize().padding(top = 12.dp),
            contentAlignment = Alignment.TopCenter,
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = Color(0xEE0F172A),
              modifier = Modifier.border(1.5.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp)),
            ) {
              Text(
                text = "Pierce: tap any cell to hurl gray diamond",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE2E8F0),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }
          }
        }
      }

      // Sibling Overlay Box for Custom Slot Mini Hotbar ("Remove")
      if (isCustomizingBoard && customSelectedSlot != null) {
        val slotPiece = snapshot.board.getOrNull(customSelectedSlot.row)?.getOrNull(customSelectedSlot.col)
        if (slotPiece != null) {
          Box(modifier = Modifier.size(innerSideDp)) {
            CustomSlotMiniHotbarOverlay(
              slot = customSelectedSlot,
              piece = slotPiece,
              customModelsById = customModelsById,
              squareSidePx = squareSidePx,
              boardWidthPx = innerSidePx,
              boardHeightPx = innerSidePx,
              onRemove = { onRemoveCustomSlot(customSelectedSlot) },
              onDismiss = onDismissCustomHotbar,
            )
          }
        }
      }

      // Sibling Overlay Box outside board pointerInput so radial menu taps never collide with board taps
      if (abilityMenuCell != null) {
        val menuPiece = snapshot.board.getOrNull(abilityMenuCell.row)?.getOrNull(abilityMenuCell.col)
        val resolvedUniversalAbilities =
          if (menuPiece != null) universalAbilitiesFor(menuPiece.type) else emptyList()
        if (menuPiece != null && menuPiece.hasAbility(snapshot.arcaneMode, customModelsById, resolvedUniversalAbilities)) {
          val anchorX = (abilityMenuCell.col + 0.5f) * squareSidePx
          val anchorY = (abilityMenuCell.row + 0.5f) * squareSidePx
          val pieceMeta = snapshot.cellMeta[abilityMenuCell] ?: PieceMeta()
          val cd = pieceMeta.cooldowns
          val kills = snapshot.killsByColor[snapshot.turn] ?: 0
          val universalCap = maxOf(snapshot.maxAbilitiesPerTurn, 2 + snapshot.bonusAbilitiesThisTurn)
          val universalUsedThisTurn = snapshot.abilitiesUsedThisTurn >= universalCap
          val resolvedCustomAbilities =
            if (menuPiece.type == PieceType.CUSTOM) {
              val model = menuPiece.customModelId?.let { customModelsById[it] }
              model?.assignedAbilityIds?.mapNotNull { ownedAbilitiesById[it] }?.take(3).orEmpty()
            } else {
              emptyList()
            }

          Box(modifier = Modifier.size(innerSideDp)) {
            PieceAbilityRadialMenuOverlay(
              arcaneMode = snapshot.arcaneMode,
              pieceType = menuPiece.type,
              pieceMeta = pieceMeta,
              anchorPxX = anchorX,
              anchorPxY = anchorY,
              boardWidthPx = innerSidePx,
              boardHeightPx = innerSidePx,
              page = abilityMenuPage,
              cooldowns = cd,
              playerKills = kills,
              canSacrificeKnight =
                MultiplayerChessEngine.canUseQueenSacrifice(snapshot, QueenSacrificeOption.KNIGHT),
              canSacrificeRook =
                MultiplayerChessEngine.canUseQueenSacrifice(snapshot, QueenSacrificeOption.ROOK),
              canSacrificeBishop =
                MultiplayerChessEngine.canUseQueenSacrifice(snapshot, QueenSacrificeOption.BISHOP),
              canRecruit = MultiplayerChessEngine.canUseQueenRecruit(snapshot, abilityMenuCell),
              canUpgrade = MultiplayerChessEngine.canUseQueenUpgrade(snapshot, abilityMenuCell),
              canBarricade = MultiplayerChessEngine.canUseRookBarricade(snapshot, abilityMenuCell),
              canEnforge = MultiplayerChessEngine.canUseEnforge(snapshot, abilityMenuCell),
              canDropoff = MultiplayerChessEngine.canUseHorseDropoff(snapshot, abilityMenuCell),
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
              canReplenish =
                MultiplayerChessEngine.canUseQueenReplenish(
                  snapshot,
                  abilityMenuCell,
                  customModelsById,
                ),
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
              rotationDeg = turnTargetAngle,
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
              customPieceAbilities = resolvedCustomAbilities,
              universalCodedAbilities = resolvedUniversalAbilities,
              universalAbilityUsedThisTurn = universalUsedThisTurn,
              onCastCustomAbility = onCastCustomAbility,
              onDismiss = onDismissAbilityMenu,
            )
          }
        }
      }

      // Sibling Overlay Box for Brilliant (!!) Floating Video Player with Sound
      if (brilliantMoveEvent != null && abilityMenuCell == null && !isCustomizingBoard) {
        val bCell = brilliantMoveEvent.cell
        if (bCell.row in 0 until gridSize && bCell.col in 0 until gridSize) {
          Box(modifier = Modifier.size(innerSideDp)) {
            BrilliantVideoFloatingBox(
              event = brilliantMoveEvent,
              visible = showBrilliantVideo,
              anchorCenterXPx = (bCell.col + 0.5f) * squareSidePx,
              anchorCenterYPx = (bCell.row + 0.5f) * squareSidePx,
              cellSizePx = squareSidePx,
              containerWidthPx = innerSidePx,
              containerHeightPx = innerSidePx,
              isGamePaused = isGamePaused,
              onDismiss = onDismissBrilliantVideo,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CustomSlotMiniHotbarOverlay(
  slot: BoardCell,
  piece: Piece,
  customModelsById: Map<String, CustomPieceModel>,
  squareSidePx: Float,
  boardWidthPx: Float,
  boardHeightPx: Float,
  onRemove: () -> Unit,
  onDismiss: () -> Unit,
) {
  val density = LocalDensity.current
  val pillWidthDp = 112.dp
  val pillHeightDp = 40.dp
  val pillWidthPx = with(density) { pillWidthDp.toPx() }
  val pillHeightPx = with(density) { pillHeightDp.toPx() }
  val slotCenterX = (slot.col + 0.5f) * squareSidePx
  val aboveY = slot.row * squareSidePx - pillHeightPx - with(density) { 6.dp.toPx() }
  val belowY = (slot.row + 1) * squareSidePx + with(density) { 6.dp.toPx() }
  val rawY = if (aboveY >= 4f) aboveY else belowY
  val clampedX = (slotCenterX - pillWidthPx / 2f).coerceIn(4f, (boardWidthPx - pillWidthPx - 4f).coerceAtLeast(4f))
  val clampedY = rawY.coerceIn(4f, (boardHeightPx - pillHeightPx - 4f).coerceAtLeast(4f))
  val pieceLabel =
    if (piece.type == PieceType.CUSTOM) {
      piece.customModelId?.let { customModelsById[it]?.name } ?: "Custom"
    } else {
      piece.type.name.lowercase().replaceFirstChar { it.uppercase() }
    }

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
          .testTag("custom_hotbar_scrim")
    )

    Surface(
      shape = RoundedCornerShape(12.dp),
      color = Color(0xEE181412),
      shadowElevation = 8.dp,
      modifier =
        Modifier.offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
          .size(width = pillWidthDp, height = pillHeightDp)
          .border(1.dp, AmberGold.copy(alpha = 0.78f), RoundedCornerShape(12.dp))
          .clickable(onClick = onRemove)
          .testTag("custom_hotbar_remove"),
    ) {
      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Delete,
          contentDescription = "Remove $pieceLabel",
          tint = CheckCrimson,
          modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
          text = "Remove",
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun MedievalRtsBoard(
  snapshot: MultiSnapshot,
  selectedCell: BoardCell?,
  legalMovesForSelection: List<MultiMove>,
  abilityMenuCell: BoardCell?,
  abilityMenuPage: AbilityMenuPage,
  pendingTargeting: PendingTargeting?,
  boardTheme: BoardThemeOption,
  boardTag: String,
  isCarriageUnloadRange: Boolean,
  carriageUnloadIndex: Int,
  customModelsById: Map<String, CustomPieceModel>,
  universalAbilitiesFor: (PieceType) -> List<CustomAbility>,
  onCellTap: (BoardCell) -> Unit,
  onPieceLongHold: (BoardCell) -> Unit,
  onCastCustomAbility: (CustomAbility) -> Unit,
  onDismissAbilityMenu: () -> Unit,
  onEndMedievalTurn: () -> Unit,
  brilliantMoveEvent: BrilliantMoveEvent? = null,
  showBrilliantVideo: Boolean = false,
  isGamePaused: Boolean = false,
  onDismissBrilliantVideo: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val rows = snapshot.gridSizeRows
  val cols = snapshot.gridCols
  val legalMap = legalMovesForSelection.associateBy { it.to }
  val allDropoffCells = remember(snapshot.resourceDropoffs) {
    snapshot.resourceDropoffs.values.flatten().toSet()
  }

  var zoom by remember { mutableFloatStateOf(1.9f) }
  var pan by remember { mutableStateOf(Offset(0f, -260f)) }
  var camMaxPanY by remember { mutableFloatStateOf(320f) }
  var lastAutoCamTurn by remember { mutableStateOf<PieceColor?>(null) }

  val latestZoom by rememberUpdatedState(zoom)
  val latestPan by rememberUpdatedState(pan)
  val latestSnapshot by rememberUpdatedState(snapshot)
  val latestPendingTargeting by rememberUpdatedState(pendingTargeting)
  val latestAbilityMenuCell by rememberUpdatedState(abilityMenuCell)
  val latestCustomModelsById by rememberUpdatedState(customModelsById)
  val latestUniversalAbilitiesFor by rememberUpdatedState(universalAbilitiesFor)
  val latestOnCellTap by rememberUpdatedState(onCellTap)
  val latestOnPieceLongHold by rememberUpdatedState(onPieceLongHold)
  val holdScope = rememberCoroutineScope()

  Column(
    modifier = modifier.fillMaxSize().testTag(boardTag),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Compact RTS Tactical Camera & Turn Movement Bar (4 moves per turn)
    Surface(
      shape = RoundedCornerShape(10.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
      modifier =
        Modifier.fillMaxWidth()
          .border(1.dp, AmberGold.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Moves ${snapshot.medievalMovesRemaining}/4",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = AmberGold,
            modifier = Modifier.testTag("medieval_moves_counter"),
          )
          if (isCarriageUnloadRange) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = Color(0xFF065F46),
            ) {
              Text(
                text = "Drop Unit",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFA7F3D0),
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
              )
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RtsCamPill("Top") {
            zoom = 1.9f
            pan = Offset(0f, camMaxPanY)
          }
          RtsCamPill("Mid") {
            zoom = 1.85f
            pan = Offset.Zero
          }
          RtsCamPill("Bot") {
            zoom = 1.9f
            pan = Offset(0f, -camMaxPanY)
          }
          RtsCamPill("Full") {
            zoom = 1.0f
            pan = Offset.Zero
          }
          Surface(
            shape = RoundedCornerShape(7.dp),
            color = AmberGold,
            modifier =
              Modifier.clip(RoundedCornerShape(7.dp))
                .clickable(enabled = !snapshot.isTerminal, onClick = onEndMedievalTurn)
                .testTag("medieval_end_turn_button"),
          ) {
            Text(
              text = "End",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF1E1608),
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }
    }

    // RTS Pan & Pinch-Zoom Battlefield Viewport
    BoxWithConstraints(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFF0E0C0A))
          .border(1.5.dp, AmberGold.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
      contentAlignment = Alignment.Center,
    ) {
      val fitSquareDp: Dp = minOf((maxWidth - 6.dp) / cols, (maxHeight - 6.dp) / rows)
      val boardWidthDp = fitSquareDp * cols
      val boardHeightDp = fitSquareDp * rows
      val density = LocalDensity.current
      val viewportW = with(density) { maxWidth.toPx() }
      val viewportH = with(density) { maxHeight.toPx() }
      val boardWidthPx = with(density) { boardWidthDp.toPx() }
      val boardHeightPx = with(density) { boardHeightDp.toPx() }
      val squarePx = with(density) { fitSquareDp.toPx() }

      fun clampPan(rawPan: Offset, z: Float): Offset {
        val maxPanX = ((boardWidthPx * z - viewportW) * 0.5f + 40f).coerceAtLeast(40f)
        val maxPanY = ((boardHeightPx * z - viewportH) * 0.5f + 40f).coerceAtLeast(40f)
        return Offset(
          x = rawPan.x.coerceIn(-maxPanX, maxPanX),
          y = rawPan.y.coerceIn(-maxPanY, maxPanY),
        )
      }

      val maxPanAt19 = ((boardHeightPx * 1.9f - viewportH) * 0.5f + 40f).coerceAtLeast(40f)
      SideEffect { camMaxPanY = maxPanAt19 }

      // Automatically teleport camera to the active player's Kingdom when moves finish & turn switches
      LaunchedEffect(snapshot.turn, boardHeightPx, viewportH) {
        if (boardHeightPx > 0f && viewportH > 0f && lastAutoCamTurn != snapshot.turn) {
          lastAutoCamTurn = snapshot.turn
          val targetZoom = 1.9f
          val targetY = if (snapshot.turn == PieceColor.BLACK) maxPanAt19 else -maxPanAt19
          zoom = targetZoom
          pan = clampPan(Offset(0f, targetY), targetZoom)
        }
      }

      Box(
        modifier =
          Modifier.fillMaxSize()
            .pointerInput(boardWidthPx, boardHeightPx, viewportW, viewportH) {
              val touchSlop = viewConfiguration.touchSlop
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startPos = down.position
                var didTransform = false
                var totalMoved = 0f
                var longHoldTriggered = false

                fun vpToCell(pos: Offset): BoardCell? {
                  val localX = (pos.x - viewportW * 0.5f - latestPan.x) / latestZoom + boardWidthPx * 0.5f
                  val localY = (pos.y - viewportH * 0.5f - latestPan.y) / latestZoom + boardHeightPx * 0.5f
                  val col = (localX / squarePx).toInt()
                  val row = (localY / squarePx).toInt()
                  return if (row in 0 until rows && col in 0 until cols) BoardCell(row, col) else null
                }

                val startCell = vpToCell(startPos)
                val startPiece =
                  startCell?.let { latestSnapshot.board.getOrNull(it.row)?.getOrNull(it.col) }
                val startFrozen =
                  startCell != null && (latestSnapshot.cellMeta[startCell]?.frozenTurns ?: 0) > 0
                val canHoldForAbility =
                  startCell != null &&
                    latestPendingTargeting == null &&
                    latestAbilityMenuCell == null &&
                    !latestSnapshot.isTerminal &&
                    !startFrozen &&
                    startPiece != null &&
                    startPiece.color == latestSnapshot.turn &&
                    startPiece.hasAbility(
                      latestSnapshot.arcaneMode,
                      latestCustomModelsById,
                      latestUniversalAbilitiesFor(startPiece.type),
                    )
                val holdJob =
                  if (canHoldForAbility) {
                    holdScope.launch {
                      delay(900L)
                      if (!didTransform) {
                        longHoldTriggered = true
                        latestOnPieceLongHold(startCell)
                      }
                    }
                  } else null

                try {
                  while (true) {
                    val event = awaitPointerEvent()
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount >= 2) {
                      holdJob?.cancel()
                      val zChange = event.calculateZoom()
                      val panDelta = event.calculatePan()
                      val nextZoom = (latestZoom * zChange).coerceIn(1.0f, 3.2f)
                      zoom = nextZoom
                      pan = clampPan(latestPan + panDelta, nextZoom)
                      didTransform = true
                      event.changes.forEach { it.consume() }
                    } else if (pressedCount == 1) {
                      val active = event.changes.firstOrNull { it.pressed } ?: break
                      val delta = active.position - active.previousPosition
                      totalMoved += hypot(delta.x, delta.y)
                      if (!longHoldTriggered && (didTransform || totalMoved > touchSlop)) {
                        holdJob?.cancel()
                        didTransform = true
                        pan = clampPan(latestPan + delta, latestZoom)
                        active.consume()
                      }
                    } else {
                      holdJob?.cancel()
                      if (longHoldTriggered) {
                        event.changes.forEach { it.consume() }
                      } else if (!didTransform) {
                        val tapped = vpToCell(startPos)
                        if (tapped != null) {
                          latestOnCellTap(tapped)
                        }
                      }
                      break
                    }
                  }
                } finally {
                  holdJob?.cancel()
                }
              }
            },
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.size(width = boardWidthDp, height = boardHeightDp)
              .graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = pan.x
                translationY = pan.y
              }
              .border(1.5.dp, boardTheme.borderColor, RoundedCornerShape(4.dp))
        ) {
          // Layer 1: Board squares, interior Resource Depots, last-move & selection tints
          Column(modifier = Modifier.fillMaxSize()) {
            for (r in 0 until rows) {
              Row(modifier = Modifier.weight(1f)) {
                for (c in 0 until cols) {
                  val cell = BoardCell(r, c)
                  val isLight = (r + c) % 2 == 0
                  val baseColor = if (isLight) boardTheme.lightSquare else boardTheme.darkSquare
                  val isSelected = selectedCell == cell
                  val isLastMove = snapshot.lastMoveFrom == cell || snapshot.lastMoveTo == cell
                  val isDropoff = cell in allDropoffCells
                  val isOutpostCell = snapshot.resourceOutposts.any { it.contains(cell) }

                  Box(
                    modifier =
                      Modifier.weight(1f)
                        .fillMaxSize()
                        .background(baseColor)
                        .then(if (isOutpostCell) Modifier.background(Color(0x26D97706)) else Modifier)
                        .then(
                          if (isDropoff) {
                            Modifier.background(Color(0x3310B981))
                              .border(1.dp, Color(0xCC34D399))
                          } else Modifier
                        )
                        .then(if (isLastMove) Modifier.background(boardTheme.lastMoveTint) else Modifier)
                        .then(if (isSelected) Modifier.background(boardTheme.selectedTint) else Modifier),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (isDropoff) {
                      Canvas(modifier = Modifier.fillMaxSize(0.84f)) {
                        drawResourceDepotPad()
                      }
                    }
                  }
                }
              }
            }
          }

          // Layer 2: 4x4 Resource Post Outpost Models (drawn beneath pieces so units inside stay crisp)
          snapshot.resourceOutposts.forEach { op ->
            val blockSize = fitSquareDp * op.size
            Canvas(
              modifier =
                Modifier.offset(x = fitSquareDp * op.topLeft.col, y = fitSquareDp * op.topLeft.row)
                  .size(blockSize)
                  .testTag("outpost_model_${op.id}"),
            ) {
              drawResourceOutpostModel(
                boxes = op.boxes,
                progressPercent = op.progressPercent,
              )
            }
          }

          // Layer 3: Pieces, Fallen Units, Carried Resource Badges, Recruit & Legal Move Markers
          Column(modifier = Modifier.fillMaxSize()) {
            for (r in 0 until rows) {
              Row(modifier = Modifier.weight(1f)) {
                for (c in 0 until cols) {
                  val cell = BoardCell(r, c)
                  val piece = snapshot.board[r][c]
                  val fallen = snapshot.fallenPieces[cell]
                  val meta = snapshot.cellMeta[cell]
                  val legalMove = legalMap[cell]
                  val isRecruitTarget = false

                  val isTargetCandidate = pendingTargeting?.candidateCells?.contains(cell) == true
                  val isTargetChosen = pendingTargeting?.chosenCells?.contains(cell) == true

                  Box(
                    modifier = Modifier.weight(1f).fillMaxSize(),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (isTargetCandidate) {
                      Box(
                        modifier =
                          Modifier.fillMaxSize(0.92f)
                            .background(AmberGold.copy(alpha = if (isTargetChosen) 0.42f else 0.22f))
                            .border(
                              width = if (isTargetChosen) 1.8.dp else 1.dp,
                              color = if (isTargetChosen) Color(0xFF34D399) else AmberGold,
                            )
                      )
                    }
                    if (brilliantMoveEvent?.cell == cell) {
                      BrilliantPieceGlow(squareSideDp = fitSquareDp)
                    }
                    if (piece == null && fallen != null) {
                      ChessPieceGraphic(
                        piece = fallen,
                        alpha = 0.58f,
                        grayscale = true,
                        modifier = Modifier.fillMaxSize(0.78f),
                      )
                    } else if (piece != null) {
                      ChessPieceGraphic(
                        piece = piece,
                        alpha = 1f,
                        modifier = Modifier.fillMaxSize(0.86f),
                      )
                      if (fallen != null) {
                        Box(
                          modifier =
                            Modifier.align(Alignment.BottomStart)
                              .padding(1.dp)
                              .size((fitSquareDp * 0.24f).coerceAtLeast(4.dp).coerceAtMost(8.dp))
                              .clip(CircleShape)
                              .background(Color(0xFF9CA3AF).copy(alpha = 0.9f))
                        )
                      }
                    }
                    if (brilliantMoveEvent?.cell == cell) {
                      BrilliantSquareBadge(
                        squareSideDp = fitSquareDp,
                        modifier = Modifier.align(Alignment.TopStart),
                      )
                    }

                    // Carried Resource Boxes indicator (never HP)
                    val carriedBoxes = meta?.carriedBoxes ?: 0
                    if (piece != null && carriedBoxes > 0) {
                      Box(
                        modifier =
                          Modifier.align(Alignment.BottomEnd)
                            .padding(0.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xEEB45309))
                            .border(0.5.dp, Color(0xFFFDE68A), RoundedCornerShape(2.dp))
                            .padding(horizontal = 2.dp),
                      ) {
                        Text(
                          text = "x$carriedBoxes",
                          fontFamily = JetBrainsMonoFontFamily,
                          fontSize = (fitSquareDp.value * 0.24f).coerceIn(5f, 8f).sp,
                          fontWeight = FontWeight.Bold,
                          color = Color(0xFFFEF3C7),
                        )
                      }
                    }

                    // Carriage Passenger Count (up to 3 units)
                    val passengers = meta?.carriagePassengers ?: 0
                    if (piece?.type == PieceType.CARRIAGE && passengers > 0) {
                      Box(
                        modifier =
                          Modifier.align(Alignment.TopEnd)
                            .padding(0.5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xDD0E7490))
                            .padding(horizontal = 2.dp),
                      ) {
                        Text(
                          text = "$passengers/3",
                          fontFamily = JetBrainsMonoFontFamily,
                          fontSize = (fitSquareDp.value * 0.24f).coerceIn(5f, 8f).sp,
                          fontWeight = FontWeight.Bold,
                          color = Color.White,
                        )
                      }
                    }

                    // Medic Revive Cooldown Pill (3 turns)
                    val reviveCd = meta?.reviveCooldown ?: 0
                    if (piece?.type == PieceType.MEDIC && reviveCd > 0) {
                      Box(
                        modifier =
                          Modifier.align(Alignment.TopEnd)
                            .padding(0.5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xDD7F1D1D))
                            .padding(horizontal = 2.dp),
                      ) {
                        Text(
                          text = "$reviveCd",
                          fontFamily = JetBrainsMonoFontFamily,
                          fontSize = (fitSquareDp.value * 0.24f).coerceIn(5f, 8f).sp,
                          fontWeight = FontWeight.Bold,
                          color = Color(0xFFFCA5A5),
                        )
                      }
                    }

                    // Recruit placement highlights strictly inside own Kingdom walls
                    if (isRecruitTarget) {
                      Box(
                        modifier =
                          Modifier.fillMaxSize(0.86f)
                            .background(Color(0x4410B981), RoundedCornerShape(3.dp))
                            .border(1.2.dp, Color(0xFF4ADE80), RoundedCornerShape(3.dp))
                      )
                    }

                    // Movement Range Highlight Indicators (standard, ride carriage, unload, revive)
                    if (legalMove != null) {
                      when (legalMove.moveKind) {
                        MedievalMoveKind.REVIVE_ALLY -> {
                          Box(
                            modifier =
                              Modifier.fillMaxSize(0.92f)
                                .background(Color(0x4410B981))
                                .border(1.5.dp, Color(0xFF34D399), CircleShape)
                          )
                        }
                        MedievalMoveKind.BOARD_CARRIAGE -> {
                          Box(
                            modifier =
                              Modifier.fillMaxSize(0.92f)
                                .background(Color(0x4406B6D4))
                                .border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                          )
                        }
                        MedievalMoveKind.UNLOAD_CARRIAGE -> {
                          Box(
                            modifier =
                              Modifier.fillMaxSize(0.84f)
                                .background(Color(0x4410B981), CircleShape)
                                .border(1.5.dp, Color(0xFF34D399), CircleShape)
                          )
                        }
                        MedievalMoveKind.STANDARD -> {
                          if (legalMove.capturedPiece != null) {
                            Box(
                              modifier =
                                Modifier.fillMaxSize(0.88f)
                                  .border(1.5.dp, Color(0x99EF4444), CircleShape)
                            )
                          } else {
                            Box(
                              modifier =
                                Modifier.size((fitSquareDp * 0.34f).coerceAtLeast(4.dp))
                                  .clip(CircleShape)
                                  .background(Color(0x661C1917))
                            )
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }

          // Resource box visualizer is rendered directly at the 5 Resource Box slots inside Layer 2's chess-designed 4x4 Outpost model.

          // Floating Mini Preview Model hovering above Carriage during drop-off selection
          if (isCarriageUnloadRange && selectedCell != null) {
            val carriage = snapshot.board.getOrNull(selectedCell.row)?.getOrNull(selectedCell.col)
            val cMeta = snapshot.cellMeta[selectedCell]
            val cargoList =
              if (cMeta?.carriageCargo?.isNotEmpty() == true) cMeta.carriageCargo
              else List(cMeta?.carriagePassengers ?: 0) { PieceType.PAWN }
            if (carriage?.type == PieceType.CARRIAGE && cargoList.isNotEmpty()) {
              val activeIdx = carriageUnloadIndex.coerceIn(0, cargoList.lastIndex)
              val previewType = cargoList[activeIdx]
              val badgeSize = (fitSquareDp * 1.15f).coerceAtLeast(18.dp)
              val hoverX = fitSquareDp * selectedCell.col + (fitSquareDp - badgeSize) * 0.5f
              val hoverY =
                if (selectedCell.row > 0) fitSquareDp * (selectedCell.row - 1.05f)
                else fitSquareDp * (selectedCell.row + 1.05f)
              Surface(
                shape = CircleShape,
                color = Color(0xEE0F172A),
                shadowElevation = 6.dp,
                modifier =
                  Modifier.offset(x = hoverX, y = hoverY)
                    .size(badgeSize)
                    .border(1.5.dp, Color(0xFF34D399), CircleShape)
                    .testTag("carriage_hover_preview"),
              ) {
                Box(
                  modifier = Modifier.fillMaxSize().padding(2.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  ChessPieceGraphic(
                    piece = Piece(carriage.color, previewType),
                    modifier = Modifier.fillMaxSize(0.84f),
                  )
                  if (cargoList.size > 1) {
                    Text(
                      text = "${activeIdx + 1}/${cargoList.size}",
                      fontFamily = JetBrainsMonoFontFamily,
                      fontSize = (fitSquareDp.value * 0.24f).coerceIn(5f, 8f).sp,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFFA7F3D0),
                      modifier = Modifier.align(Alignment.BottomCenter),
                    )
                  }
                }
              }
            }
          }

          // Fast Archer Arrow Projectile Canvas (attack & Overwatch)
          val arrowEvent = snapshot.lastArcherArrowVfx
          val arrowAnim = remember { Animatable(1f) }
          LaunchedEffect(arrowEvent?.id) {
            if (arrowEvent != null) {
              arrowAnim.snapTo(0f)
              arrowAnim.animateTo(1f, tween(durationMillis = 220, easing = LinearEasing))
            }
          }
          if (arrowEvent != null && arrowAnim.value < 1f) {
            val t = arrowAnim.value
            Canvas(modifier = Modifier.fillMaxSize()) {
              val fromPx =
                Offset(
                  (arrowEvent.fromCell.col + 0.5f) * squarePx,
                  (arrowEvent.fromCell.row + 0.5f) * squarePx,
                )
              val toPx =
                Offset(
                  (arrowEvent.toCell.col + 0.5f) * squarePx,
                  (arrowEvent.toCell.row + 0.5f) * squarePx,
                )
              val head = Offset(fromPx.x + (toPx.x - fromPx.x) * t, fromPx.y + (toPx.y - fromPx.y) * t)
              val angleDeg =
                Math.toDegrees(atan2((toPx.y - fromPx.y).toDouble(), (toPx.x - fromPx.x).toDouble()))
                  .toFloat()
              val arrowLen = (squarePx * 0.72f).coerceAtLeast(8f)
              rotate(degrees = angleDeg, pivot = head) {
                // Shaft
                drawLine(
                  color = Color(0xFFFDE68A),
                  start = Offset(head.x - arrowLen, head.y),
                  end = head,
                  strokeWidth = (squarePx * 0.10f).coerceAtLeast(2f),
                  cap = StrokeCap.Round,
                )
                // Steel arrowhead
                val tip =
                  Path().apply {
                    moveTo(head.x + arrowLen * 0.16f, head.y)
                    lineTo(head.x - arrowLen * 0.18f, head.y - arrowLen * 0.18f)
                    lineTo(head.x - arrowLen * 0.18f, head.y + arrowLen * 0.18f)
                    close()
                  }
                drawPath(tip, Color(0xFFE5E7EB))
                // Fletching tail
                drawLine(
                  color = Color(0xFFEF4444),
                  start = Offset(head.x - arrowLen * 0.85f, head.y),
                  end = Offset(head.x - arrowLen * 1.05f, head.y - arrowLen * 0.14f),
                  strokeWidth = (squarePx * 0.08f).coerceAtLeast(1.6f),
                )
                drawLine(
                  color = Color(0xFFEF4444),
                  start = Offset(head.x - arrowLen * 0.85f, head.y),
                  end = Offset(head.x - arrowLen * 1.05f, head.y + arrowLen * 0.14f),
                  strokeWidth = (squarePx * 0.08f).coerceAtLeast(1.6f),
                )
              }
            }
          }

          // Universal Coded Skill VFX Overlay inside zoomed/panned Medieval battlefield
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
            rowBoundsY = { row -> (row * squarePx) to ((row + 1) * squarePx) },
            halfSeamSegmentForCol = { col -> Offset.Zero to Offset.Zero },
            centerForCell = { cell ->
              Offset((cell.col + 0.5f) * squarePx, (cell.row + 0.5f) * squarePx)
            },
            cellRadiusPx = squarePx * 0.45f,
          )
        }

        // Viewport-space Radial Menu for Universal Coded Abilities in Medieval mode
        if (abilityMenuCell != null) {
          val menuPiece = snapshot.board.getOrNull(abilityMenuCell.row)?.getOrNull(abilityMenuCell.col)
          val resolvedUniversal =
            if (menuPiece != null) universalAbilitiesFor(menuPiece.type) else emptyList()
          if (menuPiece != null && menuPiece.hasAbility(snapshot.arcaneMode, customModelsById, resolvedUniversal)) {
            val localCenterX = (abilityMenuCell.col + 0.5f) * squarePx - boardWidthPx * 0.5f
            val localCenterY = (abilityMenuCell.row + 0.5f) * squarePx - boardHeightPx * 0.5f
            val vpX = viewportW * 0.5f + pan.x + localCenterX * zoom
            val vpY = viewportH * 0.5f + pan.y + localCenterY * zoom
            val pieceMeta = snapshot.cellMeta[abilityMenuCell] ?: PieceMeta()
            val universalCap = maxOf(snapshot.maxAbilitiesPerTurn, 2 + snapshot.bonusAbilitiesThisTurn)
            val universalUsed = snapshot.abilitiesUsedThisTurn >= universalCap
            PieceAbilityRadialMenuOverlay(
              arcaneMode = snapshot.arcaneMode,
              pieceType = menuPiece.type,
              pieceMeta = pieceMeta,
              anchorPxX = vpX,
              anchorPxY = vpY,
              boardWidthPx = viewportW,
              boardHeightPx = viewportH,
              page = abilityMenuPage,
              cooldowns = pieceMeta.cooldowns,
              playerKills = snapshot.killsByColor[snapshot.turn] ?: 0,
              canSacrificeKnight = false,
              canSacrificeRook = false,
              canSacrificeBishop = false,
              canRecruit = false,
              canUpgrade = false,
              canBarricade = false,
              canEnforge = false,
              canDropoff = false,
              canBishopSwitch = false,
              canBishopSnipe = false,
              canBishopStraight = false,
              canRookFortitude = false,
              canRookHalf = false,
              canRookRevive = false,
              canSplitChess = false,
              canBombardment = false,
              canKingRewrite = false,
              canClearance = false,
              canSummonPawn = false,
              canSummonRook = false,
              canSummonBishop = false,
              canSummonKnight = false,
              canReplenish = false,
              abilityUsedThisTurn = snapshot.abilityUsedThisTurn,
              rotationDeg = 0f,
              onOpenSacrificeMenu = {},
              onOpenSummonMenu = {},
              onBackToMain = {},
              onSelectSacrificeOption = {},
              onSelectSummonOption = {},
              onCastRecruit = {},
              onStartUpgrade = {},
              onCastBarricade = {},
              onStartEnforge = {},
              onCastDropoff = {},
              onStartBishopSwitch = {},
              onStartBishopSnipe = {},
              onCastBishopStraight = {},
              onStartRookFortitude = {},
              onStartRookHalf = {},
              onStartRookRevive = {},
              onCastSplitChess = {},
              onCastBombardment = {},
              onCastKingRewrite = {},
              onCastClearance = {},
              onStartReplenish = {},
              universalCodedAbilities = resolvedUniversal,
              universalAbilityUsedThisTurn = universalUsed,
              onCastCustomAbility = onCastCustomAbility,
              onDismiss = onDismissAbilityMenu,
            )
          }
        }

        // Viewport-space Brilliant (!!) Floating Video Player with Sound
        if (brilliantMoveEvent != null && abilityMenuCell == null) {
          val bCell = brilliantMoveEvent.cell
          val localCenterX = (bCell.col + 0.5f) * squarePx - boardWidthPx * 0.5f
          val localCenterY = (bCell.row + 0.5f) * squarePx - boardHeightPx * 0.5f
          val vpX = viewportW * 0.5f + pan.x + localCenterX * zoom
          val vpY = viewportH * 0.5f + pan.y + localCenterY * zoom
          Box(modifier = Modifier.fillMaxSize()) {
            BrilliantVideoFloatingBox(
              event = brilliantMoveEvent,
              visible = showBrilliantVideo,
              anchorCenterXPx = vpX,
              anchorCenterYPx = vpY,
              cellSizePx = squarePx * zoom,
              containerWidthPx = viewportW,
              containerHeightPx = viewportH,
              isGamePaused = isGamePaused,
              onDismiss = onDismissBrilliantVideo,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RtsCamPill(label: String, onClick: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier =
      Modifier.clip(RoundedCornerShape(6.dp))
        .border(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
        .clickable(onClick = onClick),
  ) {
    Text(
      text = label,
      fontSize = 10.sp,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
    )
  }
}

/**
 * Juggernaut-only Hold-and-Swipe Triangular 3-Skill Selector:
 * Dims the board in black, splits space along 3 triangular radiating lines, displays each skill's
 * name inside its own triangular wedge (Phase 1 or Phase 2 Apotheosis), and highlights the aimed direction.
 */
@Composable
private fun JuggernautTriangularSwipeOverlay(
  snapshot: MultiSnapshot,
  selectedWedge: Int?,
  swipeOrigin: Offset,
  swipePos: Offset,
) {
  val textMeasurer = rememberTextMeasurer()

  // Phase 3 (Imperfect Fallen) has ONLY ONE ability ("Pierce" — no 2nd/3rd abilities)
  if (snapshot.juggernautPhase >= 3) {
    val isReady = JuggernautEngine.canUseImperfectFallenSkill(snapshot)
    val aimed = selectedWedge != null
    Canvas(modifier = Modifier.fillMaxSize().testTag("juggernaut_swipe_wheel")) {
      drawRect(color = Color.Black.copy(alpha = 0.84f), size = size)
      val center = Offset(size.width * 0.5f, size.height * 0.5f)
      val radius = size.minDimension * 0.25f

      drawCircle(
        color = if (aimed && isReady) Color(0xFF94A3B8).copy(alpha = 0.28f) else Color(0xFF0F172A).copy(alpha = 0.55f),
        radius = radius,
        center = center,
      )
      drawCircle(
        color = if (aimed) Color(0xFFE2E8F0) else Color(0xFF94A3B8).copy(alpha = 0.6f),
        radius = radius,
        center = center,
        style = Stroke(width = if (aimed) 3.4f else 1.8f),
      )

      // Faceted gray diamond emblem above the label
      val dCenter = Offset(center.x, center.y - radius * 0.34f)
      val dR = radius * 0.34f
      val diamondLeft = Path().apply {
        moveTo(dCenter.x, dCenter.y - dR)
        lineTo(dCenter.x - dR * 0.68f, dCenter.y)
        lineTo(dCenter.x, dCenter.y + dR)
        close()
      }
      val diamondRight = Path().apply {
        moveTo(dCenter.x, dCenter.y - dR)
        lineTo(dCenter.x + dR * 0.68f, dCenter.y)
        lineTo(dCenter.x, dCenter.y + dR)
        close()
      }
      drawPath(diamondLeft, Color(0xFFE2E8F0))
      drawPath(diamondRight, Color(0xFF64748B))
      drawPath(
        Path().apply {
          moveTo(dCenter.x, dCenter.y - dR)
          lineTo(dCenter.x + dR * 0.68f, dCenter.y)
          lineTo(dCenter.x, dCenter.y + dR)
          lineTo(dCenter.x - dR * 0.68f, dCenter.y)
          close()
        },
        color = Color.White.copy(alpha = 0.85f),
        style = Stroke(width = 2f, join = StrokeJoin.Miter),
      )

      val swipeDelta = Offset(swipePos.x - swipeOrigin.x, swipePos.y - swipeOrigin.y)
      if (hypot(swipeDelta.x, swipeDelta.y) > 8f) {
        val clampedEnd = Offset(center.x + swipeDelta.x, center.y + swipeDelta.y)
        drawLine(
          color = Color(0xFFE2E8F0),
          start = center,
          end = clampedEnd,
          strokeWidth = 3.2f,
          cap = StrokeCap.Round,
        )
        drawCircle(color = Color(0xFFE2E8F0), radius = 7f, center = clampedEnd)
      }

      val titleRes = textMeasurer.measure(
        text = ImperfectFallenSkill.PIERCE.label,
        style = TextStyle(
          fontSize = if (aimed) 16.sp else 14.5.sp,
          fontWeight = FontWeight.Black,
          color = Color.White,
          textAlign = TextAlign.Center,
        ),
      )
      val subRes = textMeasurer.measure(
        text = "Sole Ability · Swipe & Tap Any Cell",
        style = TextStyle(
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFFCBD5E1),
          textAlign = TextAlign.Center,
        ),
      )
      drawText(
        titleRes,
        topLeft = Offset(center.x - titleRes.size.width * 0.5f, center.y + radius * 0.14f),
      )
      drawText(
        subRes,
        topLeft = Offset(center.x - subRes.size.width * 0.5f, center.y + radius * 0.14f + titleRes.size.height + 2f),
      )
    }
    return
  }

  val isPhase2 = snapshot.juggernautPhase == 2

  data class WedgeItem(
    val title: String,
    val subtitle: String,
    val ready: Boolean,
    val accent: Color,
  )

  val wedges = if (isPhase2) {
    val dCd = snapshot.apotheosisSkillCooldowns[ApotheosisSkill.DAMNED] ?: 0
    val eCd = snapshot.apotheosisSkillCooldowns[ApotheosisSkill.EFFORT] ?: 0
    val domCd = snapshot.apotheosisSkillCooldowns[ApotheosisSkill.DOMINION] ?: 0
    listOf(
      WedgeItem(
        title = ApotheosisSkill.DAMNED.label,
        subtitle = if (dCd > 0) "CD $dCd" else "6–7 Snipes",
        ready = JuggernautEngine.canUseApotheosisSkill(snapshot, ApotheosisSkill.DAMNED),
        accent = Color(0xFFFF1744),
      ),
      WedgeItem(
        title = ApotheosisSkill.EFFORT.label,
        subtitle = if (eCd > 0) "CD $eCd" else "4s Laser",
        ready = JuggernautEngine.canUseApotheosisSkill(snapshot, ApotheosisSkill.EFFORT),
        accent = Color(0xFFFDE047),
      ),
      WedgeItem(
        title = ApotheosisSkill.DOMINION.label,
        subtitle = if (domCd > 0) "CD $domCd" else "2 Crystals",
        ready = JuggernautEngine.canUseApotheosisSkill(snapshot, ApotheosisSkill.DOMINION),
        accent = Color(0xFF00E5FF),
      ),
    )
  } else {
    val orbCd = snapshot.juggernautSkillCooldowns[JuggernautSkill.UNSTABLE_ORB] ?: 0
    val eaterCd = snapshot.juggernautSkillCooldowns[JuggernautSkill.EATER] ?: 0
    val beamCd = snapshot.juggernautSkillCooldowns[JuggernautSkill.ILLUSIONARY_BEAM] ?: 0
    listOf(
      WedgeItem(
        title = JuggernautSkill.UNSTABLE_ORB.label,
        subtitle = if (orbCd > 0) "CD $orbCd" else "Ready",
        ready = JuggernautEngine.canUseSkill(snapshot, JuggernautSkill.UNSTABLE_ORB),
        accent = Color(0xFF22D3EE),
      ),
      WedgeItem(
        title = JuggernautSkill.EATER.label,
        subtitle = if (eaterCd > 0) "CD $eaterCd" else "Ready",
        ready = JuggernautEngine.canUseSkill(snapshot, JuggernautSkill.EATER),
        accent = Color(0xFFEF4444),
      ),
      WedgeItem(
        title = JuggernautSkill.ILLUSIONARY_BEAM.label,
        subtitle = if (beamCd > 0) "CD $beamCd" else "Ready",
        ready = JuggernautEngine.canUseSkill(snapshot, JuggernautSkill.ILLUSIONARY_BEAM),
        accent = Color(0xFFE879F9),
      ),
    )
  }

  Canvas(modifier = Modifier.fillMaxSize().testTag("juggernaut_swipe_wheel")) {
    // Everything hued out in deep black while holding & swiping
    drawRect(color = Color.Black.copy(alpha = 0.84f), size = size)

    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val radius = size.minDimension * 0.43f

    // Divider rays separating the 3 triangular wedges: -30°, 90°, -150° (210°)
    val sepAngles = floatArrayOf(-150f, -30f, 90f)
    val wedgeRanges = listOf(
      -150f to -30f,  // Top wedge (0)
      90f to 210f,    // Bottom-left wedge (1)
      -30f to 90f,    // Bottom-right wedge (2)
    )
    val labelAngles = floatArrayOf(-90f, 150f, 30f)

    // Draw each triangular wedge fill + triangular outer frame
    for (idx in 0..2) {
      val (a0, a1) = wedgeRanges[idx]
      val r0 = (a0 * PI / 180.0).toFloat()
      val r1 = (a1 * PI / 180.0).toFloat()
      val p0 = Offset(center.x + cos(r0) * radius, center.y + sin(r0) * radius)
      val p1 = Offset(center.x + cos(r1) * radius, center.y + sin(r1) * radius)
      val isAimed = selectedWedge == idx
      val w = wedges[idx]
      val triPath = Path().apply {
        moveTo(center.x, center.y)
        lineTo(p0.x, p0.y)
        lineTo(p1.x, p1.y)
        close()
      }
      drawPath(
        path = triPath,
        color = when {
          isAimed && w.ready -> w.accent.copy(alpha = 0.34f)
          isAimed -> Color(0xFF475569).copy(alpha = 0.28f)
          else -> Color(0xFF0F172A).copy(alpha = 0.45f)
        },
      )
      drawPath(
        path = triPath,
        color = if (isAimed) w.accent else Color.White.copy(alpha = 0.28f),
        style = Stroke(width = if (isAimed) 3.4f else 1.5f, join = StrokeJoin.Miter),
      )
    }

    // Crisp bright triangular dividing lines radiating across the board
    val outerReach = hypot(size.width, size.height) * 0.65f
    sepAngles.forEach { deg ->
      val rad = (deg * PI / 180.0).toFloat()
      drawLine(
        color = Color.White.copy(alpha = 0.72f),
        start = center,
        end = Offset(center.x + cos(rad) * outerReach, center.y + sin(rad) * outerReach),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round,
      )
    }

    // Center hub + live swipe vector pointer
    drawCircle(color = Color.Black, radius = 14f, center = center)
    drawCircle(color = Color.White.copy(alpha = 0.85f), radius = 14f, center = center, style = Stroke(width = 2.2f))
    val swipeDelta = Offset(swipePos.x - swipeOrigin.x, swipePos.y - swipeOrigin.y)
    if (hypot(swipeDelta.x, swipeDelta.y) > 8f) {
      val clampedEnd = Offset(center.x + swipeDelta.x, center.y + swipeDelta.y)
      drawLine(
        color = selectedWedge?.let { wedges[it].accent } ?: Color.White,
        start = center,
        end = clampedEnd,
        strokeWidth = 3.5f,
        cap = StrokeCap.Round,
      )
      drawCircle(
        color = selectedWedge?.let { wedges[it].accent } ?: Color.White,
        radius = 7f,
        center = clampedEnd,
      )
    }

    // Skill name labels centered strictly inside each triangular sector
    for (idx in 0..2) {
      val w = wedges[idx]
      val isAimed = selectedWedge == idx
      val rad = (labelAngles[idx] * PI / 180.0).toFloat()
      val dist = radius * 0.50f
      val anchor = Offset(center.x + cos(rad) * dist, center.y + sin(rad) * dist)

      val titleRes = textMeasurer.measure(
        text = w.title,
        style = TextStyle(
          fontSize = if (isAimed) 14.sp else 12.5.sp,
          fontWeight = FontWeight.Black,
          color = when {
            isAimed && w.ready -> Color.White
            w.ready -> w.accent
            else -> Color(0xFF94A3B8)
          },
          textAlign = TextAlign.Center,
        ),
      )
      val subRes = textMeasurer.measure(
        text = w.subtitle,
        style = TextStyle(
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = if (w.ready) Color(0xFFFDE047) else Color(0xFF64748B),
        ),
      )
      drawText(
        titleRes,
        topLeft = Offset(anchor.x - titleRes.size.width * 0.5f, anchor.y - titleRes.size.height * 0.7f),
      )
      drawText(
        subRes,
        topLeft = Offset(anchor.x - subRes.size.width * 0.5f, anchor.y + titleRes.size.height * 0.35f),
      )
    }
  }
}
