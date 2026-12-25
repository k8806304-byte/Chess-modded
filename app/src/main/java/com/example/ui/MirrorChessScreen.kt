package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.chess.BoardCell
import com.example.chess.GameMode
import com.example.chess.JuggernautEngine
import com.example.chess.JuggernautSkill
import com.example.chess.MultiplayerChessEngine
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.studio.CustomPieceModel
import com.example.studio.StudioTab
import com.example.ui.components.ChessBoard
import com.example.ui.components.BrilliantTutorialDialog
import com.example.ui.components.GameResultBanner
import com.example.ui.components.MatchOverviewDialog
import com.example.ui.components.MultiplayerTurnStrip
import com.example.ui.components.NewGameBottomSheet
import com.example.ui.components.PlayerHudBar
import com.example.ui.components.PromotionDialog
import com.example.ui.components.SidewaysSettingsDrawer
import com.example.ui.components.drawChessPiece
import com.example.ui.components.pieceColorsFor
import com.example.ui.studio.CustomPieceGraphic
import com.example.ui.studio.OwnThingsScreen
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CheckCrimson
import com.example.viewmodel.ChessUiState
import com.example.viewmodel.ChessViewModel
import com.example.viewmodel.PendingTargeting
import com.example.viewmodel.SettingsMenuAnimation
import com.example.viewmodel.TimeControlOption
import kotlin.math.roundToInt

@Composable
fun MirrorChessScreen(
  viewModel: ChessViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val haptic = LocalHapticFeedback.current
  var showIntroSplash by rememberSaveable { mutableStateOf(true) }

  LaunchedEffect(Unit) {
    viewModel.reloadStudioBundle()
  }

  LaunchedEffect(showIntroSplash) {
    if (showIntroSplash) {
      kotlinx.coroutines.delay(2500L)
      showIntroSplash = false
    }
  }

  LaunchedEffect(uiState.movePulseId) {
    if (uiState.movePulseId > 0L) {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  LaunchedEffect(uiState.longHoldPulseId) {
    if (uiState.longHoldPulseId > 0L) {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
  }

  val bgPrimary = MaterialTheme.colorScheme.background
  val bgGlow = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)

  var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }
  var boardGridBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
  var draggingCustomModel by remember { mutableStateOf<CustomPieceModel?>(null) }
  var dragPointerInRoot by remember { mutableStateOf<Offset?>(null) }

  fun resolveDropCell(pointerInRoot: Offset?): BoardCell? {
    val rect = boardGridBoundsInRoot ?: return null
    val pt = pointerInRoot ?: return null
    if (!rect.contains(pt)) return null
    val col = (((pt.x - rect.left) / rect.width) * 8f).toInt().coerceIn(0, 7)
    val row = (((pt.y - rect.top) / rect.height) * 8f).toInt().coerceIn(0, 7)
    return BoardCell(row, col)
  }

  val customDragHoverCell = resolveDropCell(dragPointerInRoot)

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = Color.Transparent,
    modifier =
      Modifier.fillMaxSize().drawBehind {
        drawRect(bgPrimary)
        drawRect(
          brush =
            Brush.radialGradient(
              colors = listOf(bgGlow, Color.Transparent),
              center = Offset(size.width * 0.5f, size.height * 0.5f),
              radius = maxOf(size.width, size.height) * 0.65f,
            )
        )
      },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 12.dp, vertical = 8.dp)
          .onGloballyPositioned { rootOriginInRoot = it.boundsInRoot().topLeft }
          .then(
            if (uiState.showBrilliantVideo) {
              Modifier.pointerInput(Unit) {
                awaitEachGesture {
                  awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                  viewModel.dismissBrilliantVideo()
                }
              }
            } else {
              Modifier
            }
          )
    ) {
      Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MinimalTopBar(
          uiState = uiState,
          onCancelTargeting = { viewModel.cancelTargeting() },
          onTogglePause = { viewModel.togglePause() },
          onEditCustomBoard = { viewModel.reopenCustomBoardSetup() },
          onOpenSettings = { viewModel.setShowNewGameSheet(true) },
        )

        AnimatedVisibility(
          visible = uiState.multiSnapshot.isTerminal,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          GameResultBanner(
            snapshot = uiState.multiSnapshot,
            onPlayAgain = { viewModel.startNewGame() },
            onOpenSettings = { viewModel.setShowNewGameSheet(true) },
            onOpenOverview = { viewModel.openMatchOverview() },
          )
        }

        when (uiState.multiSnapshot.gameMode) {
          GameMode.DUEL_2P,
          GameMode.CUSTOM,
          GameMode.JUGGERNAUT,
          GameMode.CHECKERS -> {
            TwoPlayerBoardArea(
              uiState = uiState,
              viewModel = viewModel,
              customDragHoverCell = customDragHoverCell,
              onBoardGridBoundsChanged = { boardGridBoundsInRoot = it },
              onStartCustomDrag = { model, posInRoot ->
                draggingCustomModel = model
                dragPointerInRoot = posInRoot
              },
              onUpdateCustomDrag = { posInRoot ->
                dragPointerInRoot = posInRoot
              },
              onEndCustomDrag = { posInRoot ->
                val model = draggingCustomModel
                val dropCell = resolveDropCell(posInRoot ?: dragPointerInRoot)
                if (model != null && dropCell != null) {
                  viewModel.placeCustomPiece(model, dropCell)
                }
                draggingCustomModel = null
                dragPointerInRoot = null
              },
              onCancelCustomDrag = {
                draggingCustomModel = null
                dragPointerInRoot = null
              },
              modifier = Modifier.weight(1f),
            )
          }

          GameMode.DUEL_4P -> {
            FourPlayerSquareArea(
              uiState = uiState,
              viewModel = viewModel,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      if (uiState.isPaused) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .clip(RoundedCornerShape(16.dp))
              .background(MaterialTheme.colorScheme.background.copy(alpha = 0.88f))
              .clickable { viewModel.togglePause() }
              .testTag("pause_overlay"),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 8.dp,
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.action_resume),
                tint = AmberGold,
                modifier = Modifier.size(44.dp),
              )
              Text(
                text = "Clock Paused",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "Tap anywhere to resume",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Floating Drag Ghost with Automatic 5/6 Recoloring Preview
      val activeDragModel = draggingCustomModel
      val activeDragPos = dragPointerInRoot
      if (activeDragModel != null && activeDragPos != null) {
        val density = LocalDensity.current
        val ghostDp = 52.dp
        val ghostPx = with(density) { ghostDp.toPx() }
        val previewColor =
          if (customDragHoverCell != null) {
            MultiplayerChessEngine.autoColorForCustomRow(customDragHoverCell.row)
          } else {
            PieceColor.WHITE
          }
        val localOffset = activeDragPos - rootOriginInRoot
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier =
            Modifier.zIndex(50f).offset {
              IntOffset(
                (localOffset.x - ghostPx / 2f).roundToInt(),
                (localOffset.y - ghostPx * 0.85f).roundToInt(),
              )
            },
        ) {
          Box(modifier = Modifier.size(ghostDp)) {
            CustomPieceGraphic(parts = activeDragModel.parts, color = previewColor, alpha = 0.94f)
          }
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (previewColor == PieceColor.BLACK) Color(0xEE0F172A) else Color(0xEEF59E0B),
          ) {
            Text(
              text = if (previewColor == PieceColor.BLACK) "BLACK" else "WHITE",
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = if (previewColor == PieceColor.BLACK) Color(0xFF38BDF8) else Color(0xFF1E1608),
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            )
          }
        }
      }
    }
  }

  val pendingPromo = uiState.pendingPromotion
  if (pendingPromo != null) {
    val rotatePromo =
      pendingPromo.color == PieceColor.BLACK && uiState.isFaceToFaceRotated
    PromotionDialog(
      promotion = pendingPromo,
      rotated180 = rotatePromo,
      onSelect = { viewModel.selectPromotion(it) },
      onDismiss = { viewModel.cancelPromotion() },
    )
  }

  if (uiState.showMatchOverview && uiState.multiSnapshot.isTerminal) {
    MatchOverviewDialog(
      snapshot = uiState.multiSnapshot,
      stats = uiState.matchStats,
      materialSummary = uiState.materialSummary,
      onPlayAgain = { viewModel.startNewGame() },
      onDismiss = { viewModel.dismissMatchOverview() },
    )
  }

  var showBrilliantTutorial by rememberSaveable { mutableStateOf(false) }

  if (uiState.showNewGameSheet && uiState.settingsMenuAnimation == SettingsMenuAnimation.DEFAULT) {
    NewGameBottomSheet(
      currentGameMode = uiState.multiSnapshot.gameMode,
      currentArcaneMode = uiState.arcaneMode,
      earlyAccessEnabled = uiState.earlyAccessEnabled,
      currentMenuAnimation = uiState.settingsMenuAnimation,
      currentMode = uiState.viewMode,
      currentTheme = uiState.boardTheme,
      currentTimeControl = uiState.timeControl,
      canUndo = uiState.canUndo,
      onUndo = { viewModel.undoMove() },
      onRestart = { viewModel.startNewGame() },
      onSelectGameMode = { gm -> viewModel.startNewGame(gameMode = gm) },
      onToggleArcaneMode = { enabled -> viewModel.startNewGame(arcaneMode = enabled) },
      onToggleEarlyAccess = { enabled -> viewModel.setEarlyAccessEnabled(enabled) },
      onSelectMenuAnimation = { viewModel.setSettingsMenuAnimation(it) },
      onOpenOwnThings = { viewModel.openOwnThingsStudio() },
      onOpenCoding = { viewModel.openOwnThingsStudio(StudioTab.CODING) },
      onOpenBrilliantTutorial = {
        viewModel.setShowNewGameSheet(false)
        showBrilliantTutorial = true
      },
      onSelectMode = { viewModel.switchViewMode(it) },
      onSelectTheme = { viewModel.setBoardTheme(it) },
      onStartMatch = { timeControl -> viewModel.startNewGame(timeControl = timeControl) },
      onDismiss = { viewModel.setShowNewGameSheet(false) },
    )
  }

  SidewaysSettingsDrawer(
    visible =
      uiState.showNewGameSheet && uiState.settingsMenuAnimation == SettingsMenuAnimation.SIDEWAYS,
    currentGameMode = uiState.multiSnapshot.gameMode,
    currentArcaneMode = uiState.arcaneMode,
    earlyAccessEnabled = uiState.earlyAccessEnabled,
    currentMenuAnimation = uiState.settingsMenuAnimation,
    currentMode = uiState.viewMode,
    currentTheme = uiState.boardTheme,
    currentTimeControl = uiState.timeControl,
    canUndo = uiState.canUndo,
    onUndo = { viewModel.undoMove() },
    onRestart = { viewModel.startNewGame() },
    onSelectGameMode = { gm -> viewModel.startNewGame(gameMode = gm) },
    onToggleArcaneMode = { enabled -> viewModel.startNewGame(arcaneMode = enabled) },
    onToggleEarlyAccess = { enabled -> viewModel.setEarlyAccessEnabled(enabled) },
    onSelectMenuAnimation = { viewModel.setSettingsMenuAnimation(it) },
    onOpenOwnThings = { viewModel.openOwnThingsStudio() },
    onOpenCoding = { viewModel.openOwnThingsStudio(StudioTab.CODING) },
    onOpenBrilliantTutorial = {
      viewModel.setShowNewGameSheet(false)
      showBrilliantTutorial = true
    },
    onSelectMode = { viewModel.switchViewMode(it) },
    onSelectTheme = { viewModel.setBoardTheme(it) },
    onStartMatch = { timeControl -> viewModel.startNewGame(timeControl = timeControl) },
    onDismiss = { viewModel.setShowNewGameSheet(false) },
  )

  if (showBrilliantTutorial) {
    BrilliantTutorialDialog(
      boardTheme = uiState.boardTheme,
      onDismiss = { showBrilliantTutorial = false },
    )
  }

  if (uiState.earlyAccessEnabled && uiState.showOwnThingsStudio) {
    val editingModel = uiState.customModels.firstOrNull { it.id == uiState.editingModelId }
    OwnThingsScreen(
      activeTab = uiState.studioTab,
      draftParts = uiState.draftParts,
      editingModel = editingModel,
      models = uiState.customModels,
      draftAbility = uiState.draftAbility,
      ownedAbilities = uiState.ownedAbilities,
      codingDraftCode = uiState.codingDraftCode,
      codingFocusMode = uiState.codingFocusMode,
      codingTargetType = uiState.codingTargetType,
      universalAdaptations = uiState.universalAdaptations,
      onSelectTab = { viewModel.selectStudioTab(it) },
      onUpdateDraftParts = { viewModel.updateDraftParts(it) },
      onClearDraft = { viewModel.clearBuilderDraft() },
      onExportModel = { viewModel.exportCustomModel(it) },
      onRedesignModel = { viewModel.redesignCustomModel(it) },
      onUpdateFunctionality = { id, mv, skills -> viewModel.updateModelFunctionality(id, mv, skills) },
      onDeleteModel = { viewModel.deleteCustomModel(it) },
      onUpdateAbilityDraft = { viewModel.updateAbilityDraft(it) },
      onSaveAbility = { viewModel.saveCustomAbility(it) },
      onEditOwnedAbility = { viewModel.editOwnedAbility(it) },
      onDeleteOwnedAbility = { viewModel.deleteOwnedAbility(it) },
      onUpdateCodingDraft = { viewModel.updateCodingDraft(it) },
      onSelectCodingFocusMode = { viewModel.selectCodingFocusMode(it) },
      onSelectCodingTargetType = { viewModel.selectCodingTargetType(it) },
      onSaveUniversalAdaptation = { code, tgt -> viewModel.saveUniversalAdaptation(code, tgt) },
      onToggleUniversalAdaptation = { viewModel.toggleUniversalAdaptation(it) },
      onDeleteUniversalAdaptation = { viewModel.deleteUniversalAdaptation(it) },
      onLoadUniversalAdaptation = { viewModel.loadUniversalAdaptationIntoEditor(it) },
      onApplyCodingToModel = { modelId, code -> viewModel.applyCodingToCustomModel(modelId, code) },
      onClose = { viewModel.closeOwnThingsStudio() },
    )
  }

  AnimatedVisibility(
    visible = showIntroSplash,
    enter = fadeIn(tween(120)),
    exit = fadeOut(tween(550)),
    modifier = Modifier.fillMaxSize().zIndex(100f),
  ) {
    FoRtIntroScreen(onDismiss = { showIntroSplash = false })
  }
}

@Composable
private fun FoRtIntroScreen(onDismiss: () -> Unit) {
  val fadeInAnim = remember { Animatable(0f) }

  LaunchedEffect(Unit) {
    fadeInAnim.animateTo(1f, tween(durationMillis = 1500, easing = FastOutSlowInEasing))
  }

  val pulseTransition = rememberInfiniteTransition(label = "fort_glow")
  val glowPulse by pulseTransition.animateFloat(
    initialValue = 0.45f,
    targetValue = 1.0f,
    animationSpec =
      infiniteRepeatable(
        animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
    label = "glow_alpha",
  )

  val t = fadeInAnim.value
  val combinedGlow = (t * glowPulse).coerceIn(0f, 1f)
  val titleAlpha = (0.15f + 0.85f * t).coerceIn(0f, 1f)

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color.Black)
        .clickable { onDismiss() }
        .testTag("fort_intro_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Fo/rt",
        style =
          TextStyle(
            fontSize = 48.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 5.sp,
            color = Color.White.copy(alpha = titleAlpha),
            shadow =
              Shadow(
                color = Color.White.copy(alpha = (0.85f * combinedGlow).coerceAtMost(titleAlpha)),
                offset = Offset.Zero,
                blurRadius = 24f + 36f * combinedGlow,
              ),
          ),
      )
      Text(
        text = "Chess in imagination",
        style =
          TextStyle(
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 2.4.sp,
            color = Color(0xFFCBD5E1).copy(alpha = (t * 0.88f).coerceIn(0f, 1f)),
          ),
      )
    }
  }
}

@Composable
private fun MinimalTopBar(
  uiState: ChessUiState,
  onCancelTargeting: () -> Unit,
  onTogglePause: () -> Unit,
  onEditCustomBoard: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val snap = uiState.multiSnapshot
  val (turnFill, turnStroke, _) = pieceColorsFor(snap.turn)

  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier =
          Modifier.size(11.dp)
            .clip(CircleShape)
            .background(if (uiState.isCustomizingBoard) AmberGold else turnFill)
            .border(1.dp, turnStroke, CircleShape)
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text =
          if (snap.gameMode == GameMode.CUSTOM && uiState.isCustomizingBoard) "Custom Setup"
          else "${snap.turn.displayName}\u2019s Turn",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
      )
      if (!uiState.isCustomizingBoard && snap.inCheckColors.isNotEmpty() && !snap.isTerminal) {
        Spacer(Modifier.width(8.dp))
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(6.dp))
              .background(CheckCrimson)
              .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
          Text(
            text = stringResource(R.string.status_in_check),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
          )
        }
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      if (snap.gameMode == GameMode.CUSTOM && !uiState.isCustomizingBoard && !snap.isTerminal) {
        IconButton(
          onClick = onEditCustomBoard,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("custom_edit_board_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = "Edit Custom Board",
            tint = AmberGold,
          )
        }
      }

      if (uiState.timeControl != TimeControlOption.CASUAL && !snap.isTerminal && !uiState.isCustomizingBoard) {
        IconButton(
          onClick = onTogglePause,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("pause_button"),
        ) {
          Icon(
            imageVector = if (uiState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
            contentDescription =
              stringResource(if (uiState.isPaused) R.string.action_resume else R.string.action_pause),
            tint = AmberGold,
          )
        }
      }

      if (uiState.pendingTargeting != null) {
        IconButton(
          onClick = onCancelTargeting,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("cancel_targeting_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cancel),
            tint = CheckCrimson,
          )
        }
      }

      IconButton(
        onClick = onOpenSettings,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Settings,
          contentDescription = stringResource(R.string.action_settings),
          tint = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
private fun TwoPlayerBoardArea(
  uiState: ChessUiState,
  viewModel: ChessViewModel,
  customDragHoverCell: BoardCell?,
  onBoardGridBoundsChanged: (Rect) -> Unit,
  onStartCustomDrag: (CustomPieceModel, Offset) -> Unit,
  onUpdateCustomDrag: (Offset) -> Unit,
  onEndCustomDrag: (Offset?) -> Unit,
  onCancelCustomDrag: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val snap = uiState.multiSnapshot
  val material = uiState.materialSummary
  val showClock = uiState.timeControl != TimeControlOption.CASUAL
  val isBlackTurn = snap.turn == PieceColor.BLACK
  val customModelsById = remember(uiState.customModels) { uiState.customModels.associateBy { it.id } }
  val ownedAbilitiesById = remember(uiState.ownedAbilities) { uiState.ownedAbilities.associateBy { it.id } }
  val isCustomizing = snap.gameMode == GameMode.CUSTOM && uiState.isCustomizingBoard

  Column(
    modifier = modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (isCustomizing) {
      CustomPiecesDragTray(
        models = uiState.customModels,
        selectedModelId = uiState.selectedPlacementModelId,
        mirrorX = uiState.customMirrorX,
        earlyAccessEnabled = uiState.earlyAccessEnabled,
        onToggleMirrorX = { viewModel.toggleCustomMirrorX() },
        onSelectModel = { viewModel.selectPlacementModel(it) },
        onStartMatch = { viewModel.finishCustomBoardSetup() },
        onOpenStudio = { viewModel.openOwnThingsStudio() },
        onStartDrag = onStartCustomDrag,
        onUpdateDrag = onUpdateCustomDrag,
        onEndDrag = onEndCustomDrag,
        onCancelDrag = onCancelCustomDrag,
      )
    } else if (snap.gameMode == GameMode.JUGGERNAUT) {
      JuggernautBossHudBar(
        uiState = uiState,
        onSelectSkill = { viewModel.startJuggernautSkill(it) },
        onCancelTarget = { viewModel.cancelTargeting() },
      )
    } else {
      PlayerHudBar(
        color = PieceColor.BLACK,
        isActiveTurn = !snap.isTerminal && isBlackTurn,
        isInCheck = PieceColor.BLACK in snap.inCheckColors,
        capturedPieceTypes = material.blackCaptured,
        materialLead = (-material.netAdvantageWhite).coerceAtLeast(0),
        timeMillis = if (showClock) uiState.timeRemainingMillis[PieceColor.BLACK] else null,
        rotated180 = uiState.isFaceToFaceRotated,
        showRotateToggle = true,
        onToggleRotate180 = { viewModel.toggleFaceToFaceRotation() },
      )
    }

    ChessBoard(
      snapshot = snap,
      selectedCell = uiState.selectedCell,
      legalMovesForSelection = uiState.legalMovesForSelection,
      boardTheme = uiState.boardTheme,
      viewMode = uiState.viewMode,
      isFaceToFaceRotated = uiState.isFaceToFaceRotated,
      abilityMenuCell = uiState.abilityMenuCell,
      abilityMenuPage = uiState.abilityMenuPage,
      pendingTargeting = uiState.pendingTargeting,
      boardTag = "chess_board_2p",
      onCellTap = { viewModel.onCellTap(it) },
      onPieceLongHold = { viewModel.onPieceLongHold(it) },
      onDragMoveCommit = { from, to -> viewModel.onDragMoveCommit(from, to) },
      onOpenSacrificeMenu = { viewModel.openSacrificeSubMenu() },
      onOpenSummonMenu = { viewModel.openSummonSubMenu() },
      onBackToMainMenu = { viewModel.backToMainAbilityMenu() },
      onSelectSacrificeOption = { viewModel.selectSacrificeOption(it) },
      onSelectSummonOption = { viewModel.selectSummonOption(it) },
      onCastRecruit = { viewModel.castQueenRecruit() },
      onStartUpgrade = { viewModel.startQueenUpgrade() },
      onCastBarricade = { viewModel.castRookBarricade() },
      onStartEnforge = { viewModel.startEnforge() },
      onCastDropoff = { viewModel.castHorseDropoff() },
      onStartBishopSwitch = { viewModel.startBishopSwitch() },
      onStartBishopSnipe = { viewModel.startBishopSnipe() },
      onCastBishopStraight = { viewModel.castBishopStraight() },
      onStartRookFortitude = { viewModel.startRookFortitude() },
      onStartRookHalf = { viewModel.startRookHalf() },
      onStartRookTeleport = { viewModel.startRookTeleport() },
      onCastSplitChess = { viewModel.castSplitChess() },
      onCastBombardment = { viewModel.castBombardment() },
      onCastKingRewrite = { viewModel.castKingRewrite() },
      onCastClearance = { viewModel.castQueenClearance() },
      onStartReplenish = { viewModel.startQueenReplenish() },
      onCastTrample = { viewModel.castKnightTrample() },
      onStartRogueAnnihilate = { viewModel.startRogueAnnihilate() },
      onCastRogueTakeover = { viewModel.castRogueTakeover() },
      onStartRogueHurl = { viewModel.startRogueHurl() },
      onDismissAbilityMenu = { viewModel.dismissAbilityMenu() },
      customModelsById = customModelsById,
      ownedAbilitiesById = ownedAbilitiesById,
      universalAbilitiesFor = { uiState.universalAbilitiesFor(it) },
      onCastCustomAbility = { viewModel.startOrCastCustomSkill(it) },
      isCustomizingBoard = isCustomizing,
      customSelectedSlot = uiState.customSelectedSlot,
      customDragHoverCell = customDragHoverCell,
      customMirrorX = uiState.customMirrorX,
      onBoardGridBoundsChanged = onBoardGridBoundsChanged,
      onRemoveCustomSlot = { viewModel.removeCustomSlotPiece(it) },
      onDismissCustomHotbar = { viewModel.dismissCustomHotbar() },
      isCarriageUnloadRange = uiState.isCarriageUnloadRange,
      carriageUnloadIndex = uiState.carriageUnloadIndex,
      onEndMedievalTurn = { viewModel.endMedievalTurn() },
      brilliantMoveEvent = uiState.brilliantMoveEvent,
      showBrilliantVideo = uiState.showBrilliantVideo,
      isGamePaused = uiState.isPaused,
      onDismissBrilliantVideo = { viewModel.dismissBrilliantVideo() },
      modifier = Modifier.weight(1f).fillMaxWidth(),
    )

    if (isCustomizing) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Drag piece onto board (top 4 Black · bottom 4 White) or tap slot to Remove",
          fontSize = 11.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
      }
    } else {
      PlayerHudBar(
        color = PieceColor.WHITE,
        isActiveTurn = !snap.isTerminal && !isBlackTurn,
        isInCheck = PieceColor.WHITE in snap.inCheckColors,
        capturedPieceTypes = material.whiteCaptured,
        materialLead = material.netAdvantageWhite.coerceAtLeast(0),
        timeMillis = if (showClock) uiState.timeRemainingMillis[PieceColor.WHITE] else null,
        rotated180 = false,
        showRotateToggle = false,
        onToggleRotate180 = {},
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomPiecesDragTray(
  models: List<CustomPieceModel>,
  selectedModelId: String?,
  mirrorX: Boolean,
  earlyAccessEnabled: Boolean,
  onToggleMirrorX: () -> Unit,
  onSelectModel: (String) -> Unit,
  onStartMatch: () -> Unit,
  onOpenStudio: () -> Unit,
  onStartDrag: (CustomPieceModel, Offset) -> Unit,
  onUpdateDrag: (Offset) -> Unit,
  onEndDrag: (Offset?) -> Unit,
  onCancelDrag: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, AmberGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
        .testTag("custom_pieces_tray"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Your Pieces (${models.size})",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(9.dp),
            color = if (mirrorX) AmberGold else MaterialTheme.colorScheme.surface,
            modifier =
              Modifier.clip(RoundedCornerShape(9.dp))
                .border(
                  width = 1.dp,
                  color = if (mirrorX) AmberGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                  shape = RoundedCornerShape(9.dp),
                )
                .clickable(onClick = onToggleMirrorX)
                .testTag("custom_mirror_x_toggle"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Flip,
                contentDescription = "Mirror X",
                tint = if (mirrorX) Color(0xFF1E1608) else AmberGold,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = "Mirror X",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (mirrorX) Color(0xFF1E1608) else MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          Button(
            onClick = onStartMatch,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = AmberGold,
                contentColor = Color(0xFF1E1608),
              ),
            modifier = Modifier.height(32.dp).testTag("custom_start_match_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(3.dp))
            Text("Play", fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      if (models.isEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Build custom pieces in Own Things to drag & drop here.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
          )
          if (earlyAccessEnabled) {
            Spacer(Modifier.width(8.dp))
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = AmberGold.copy(alpha = 0.18f),
              modifier =
                Modifier.clip(RoundedCornerShape(8.dp))
                  .border(1.dp, AmberGold.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                  .clickable(onClick = onOpenStudio)
                  .testTag("custom_open_studio_chip"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AmberGold, modifier = Modifier.size(13.dp))
                Text("Studio", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AmberGold)
              }
            }
          }
        }
      } else {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          models.forEach { model ->
            val isSelected = selectedModelId == model.id
            var chipTopLeftInRoot by remember { mutableStateOf(Offset.Zero) }
            val latestTopLeft by rememberUpdatedState(chipTopLeftInRoot)
            var currentRootPos by remember { mutableStateOf(Offset.Zero) }

            Surface(
              shape = RoundedCornerShape(10.dp),
              color = if (isSelected) AmberGold.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
              modifier =
                Modifier.onGloballyPositioned { chipTopLeftInRoot = it.positionInRoot() }
                  .clip(RoundedCornerShape(10.dp))
                  .border(
                    width = if (isSelected) 1.6.dp else 1.dp,
                    color = if (isSelected) AmberGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(10.dp),
                  )
                  .pointerInput(model.id) {
                    detectDragGestures(
                      onDragStart = { startOffset ->
                        val p = latestTopLeft + startOffset
                        currentRootPos = p
                        onStartDrag(model, p)
                      },
                      onDrag = { change, _ ->
                        change.consume()
                        val p = latestTopLeft + change.position
                        currentRootPos = p
                        onUpdateDrag(p)
                      },
                      onDragEnd = { onEndDrag(currentRootPos) },
                      onDragCancel = { onCancelDrag() },
                    )
                  }
                  .clickable { onSelectModel(model.id) }
                  .testTag("custom_tray_chip_${model.id}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(modifier = Modifier.size(26.dp)) {
                  CustomPieceGraphic(parts = model.parts, color = PieceColor.WHITE)
                }
                Text(
                  text = model.name.take(12),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun JuggernautBossHudBar(
  uiState: ChessUiState,
  onSelectSkill: (JuggernautSkill) -> Unit,
  onCancelTarget: () -> Unit,
) {
  val snap = uiState.multiSnapshot
  val bossCell = JuggernautEngine.findBossCell(snap.board)
  val bossHp = (bossCell?.let { snap.cellMeta[it]?.hp } ?: 0).coerceIn(0, JuggernautEngine.BOSS_MAX_HP)
  val isBossTurn = !snap.isTerminal && snap.turn == PieceColor.BLACK
  val activeSkill = (uiState.pendingTargeting as? PendingTargeting.JuggernautSkillTarget)?.skill
  val tetherCount = if (snap.activeOrbCell != null) snap.orbTetheredCells.size else 0
  val fireCount = snap.scourgeFireTurns.size
  val illusionCount = snap.cellMeta.values.count { it.isIllusion }
  val survivalFraction =
    (snap.juggernautTurnsSurvived.toFloat() / JuggernautEngine.SURVIVAL_TARGET_TURNS.toFloat()).coerceIn(0f, 1f)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color(0xFF130F20),
    tonalElevation = 6.dp,
    modifier =
      Modifier.fillMaxWidth()
        .border(
          width = if (isBossTurn) 1.5.dp else 1.1.dp,
          brush =
            Brush.horizontalGradient(
              if (isBossTurn) listOf(Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFF38BDF8))
              else listOf(Color(0xFF334155), Color(0xFF1E293B))
            ),
          shape = RoundedCornerShape(16.dp),
        )
        .testTag("juggernaut_hud_bar"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            Brush.verticalGradient(
              listOf(Color(0xFF1D1631), Color(0xFF120E1D))
            )
          )
          .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "JUGGERNAUT",
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFFF3E8FF),
            letterSpacing = 0.9.sp,
          )
          // 5 circular HP pips matching the boss piece's 5-arc ring
          Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0 until JuggernautEngine.BOSS_MAX_HP) {
              val active = i < bossHp
              Box(
                modifier =
                  Modifier.size(8.dp)
                    .clip(CircleShape)
                    .background(
                      if (active) {
                        if (bossHp <= 2) Color(0xFFFF1744) else Color(0xFFEF4444)
                      } else {
                        Color(0xFF334155)
                      }
                    )
                    .border(
                      width = 0.8.dp,
                      color = if (active) Color(0xFFFECACA) else Color(0xFF475569),
                      shape = CircleShape,
                    )
              )
            }
          }
          Text(
            text = "$bossHp/${JuggernautEngine.BOSS_MAX_HP}",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFCA5A5),
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          if (tetherCount > 0) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = Color(0xFF0E7490).copy(alpha = 0.45f),
              modifier = Modifier.border(0.8.dp, Color(0xFF38BDF8), RoundedCornerShape(6.dp)),
            ) {
              Text(
                text = "⚡$tetherCount",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFBAE6FD),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
              )
            }
          }
          if (fireCount > 0) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = Color(0xFF9A3412).copy(alpha = 0.55f),
              modifier = Modifier.border(0.8.dp, Color(0xFFFB923C), RoundedCornerShape(6.dp)),
            ) {
              Text(
                text = "🔥$fireCount",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFED7AA),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
              )
            }
          }
          if (illusionCount > 0) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = Color(0xFF6B21A8).copy(alpha = 0.55f),
              modifier = Modifier.border(0.8.dp, Color(0xFFE879F9), RoundedCornerShape(6.dp)),
            ) {
              Text(
                text = "✦$illusionCount",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF5D0FE),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
              )
            }
          }
          Text(
            text = "Turn ${snap.juggernautTurnsSurvived}/${JuggernautEngine.SURVIVAL_TARGET_TURNS}",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isBossTurn) Color(0xFF67E8F9) else Color(0xFF94A3B8),
          )
          if (activeSkill != null) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color(0xFF7F1D1D),
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable(onClick = onCancelTarget)
                  .testTag("juggernaut_cancel_skill"),
            ) {
              Text(
                text = "Cancel",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
      }

      // Boss turn survival progress bar
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(3.5.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xFF1E1B2E))
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth(survivalFraction)
              .height(3.5.dp)
              .background(
                Brush.horizontalGradient(
                  listOf(Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFF38BDF8))
                )
              )
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        JuggernautSkill.entries.forEach { skill ->
          val cd = snap.juggernautSkillCooldowns[skill] ?: 0
          val canCast = JuggernautEngine.canUseSkill(snap, skill)
          val isSelected = activeSkill == skill
          val accentColor =
            when (skill) {
              JuggernautSkill.UNSTABLE_ORB -> Color(0xFF22D3EE)
              JuggernautSkill.HELL_PATH -> Color(0xFFFB923C)
              JuggernautSkill.ILLUSIONARY_BEAM -> Color(0xFFC084FC)
            }
          val skillIcon =
            when (skill) {
              JuggernautSkill.UNSTABLE_ORB -> Icons.Rounded.Bolt
              JuggernautSkill.HELL_PATH -> Icons.Rounded.LocalFireDepartment
              JuggernautSkill.ILLUSIONARY_BEAM -> Icons.Rounded.AutoAwesome
            }
          val specTag =
            when (skill) {
              JuggernautSkill.UNSTABLE_ORB -> "R2 • 2-6 Stun"
              JuggernautSkill.HELL_PATH -> "5-Cell Crush"
              JuggernautSkill.ILLUSIONARY_BEAM -> "3×3 Beam"
            }
          val cdFill =
            if (cd <= 0) 1f else (1f - cd.toFloat() / skill.cooldown.toFloat()).coerceIn(0.1f, 1f)

          Surface(
            shape = RoundedCornerShape(11.dp),
            color =
              when {
                isSelected -> accentColor.copy(alpha = 0.26f)
                canCast -> Color(0xFF231C38)
                else -> Color(0xFF151221)
              },
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(11.dp))
                .border(
                  width = if (isSelected) 1.8.dp else 1.dp,
                  color =
                    when {
                      isSelected -> accentColor
                      canCast -> accentColor.copy(alpha = 0.65f)
                      else -> Color(0xFF334155)
                    },
                  shape = RoundedCornerShape(11.dp),
                )
                .clickable(enabled = canCast) { onSelectSkill(skill) }
                .testTag("juggernaut_skill_${skill.name.lowercase()}"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(
                  imageVector = skillIcon,
                  contentDescription = skill.label,
                  tint = if (canCast || isSelected) accentColor else Color(0xFF64748B),
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = skill.shortLabel,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (canCast) Color.White else Color(0xFF64748B),
                  maxLines = 1,
                )
              }
              Text(
                text = specTag,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (canCast) Color(0xFFCBD5E1) else Color(0xFF475569),
                maxLines = 1,
              )
              Text(
                text =
                  when {
                    isSelected -> "Tap tile"
                    cd > 0 -> "CD $cd"
                    isBossTurn -> "Ready"
                    else -> "CD ${skill.cooldown}"
                  },
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color =
                  when {
                    isSelected -> accentColor
                    cd > 0 -> Color(0xFFFBBF24)
                    canCast -> accentColor.copy(alpha = 0.92f)
                    else -> Color(0xFF475569)
                  },
                maxLines = 1,
              )
              Box(
                modifier =
                  Modifier.fillMaxWidth(0.85f)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(Color(0xFF1E293B))
              ) {
                Box(
                  modifier =
                    Modifier.fillMaxWidth(cdFill)
                      .height(2.dp)
                      .background(
                        if (cd > 0) Color(0xFFFBBF24).copy(alpha = 0.7f)
                        else if (canCast) accentColor
                        else Color(0xFF475569)
                      )
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FourPlayerSquareArea(
  uiState: ChessUiState,
  viewModel: ChessViewModel,
  modifier: Modifier = Modifier,
) {
  val snap = uiState.multiSnapshot
  val customModelsById = remember(uiState.customModels) { uiState.customModels.associateBy { it.id } }

  Column(
    modifier = modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    MultiplayerTurnStrip(
      players = snap.activePlayers,
      currentTurn = snap.turn,
      eliminatedPlayers = snap.eliminatedPlayers,
      inCheckColors = snap.inCheckColors,
      timeRemainingMillis = uiState.timeRemainingMillis,
    )

    ChessBoard(
      snapshot = snap,
      selectedCell = uiState.selectedCell,
      legalMovesForSelection = uiState.legalMovesForSelection,
      boardTheme = uiState.boardTheme,
      viewMode = uiState.viewMode,
      isFaceToFaceRotated = uiState.isFaceToFaceRotated,
      abilityMenuCell = uiState.abilityMenuCell,
      abilityMenuPage = uiState.abilityMenuPage,
      pendingTargeting = uiState.pendingTargeting,
      boardTag = "chess_board_4p",
      onCellTap = { viewModel.onCellTap(it) },
      onPieceLongHold = { viewModel.onPieceLongHold(it) },
      onDragMoveCommit = { from, to -> viewModel.onDragMoveCommit(from, to) },
      onOpenSacrificeMenu = { viewModel.openSacrificeSubMenu() },
      onOpenSummonMenu = { viewModel.openSummonSubMenu() },
      onBackToMainMenu = { viewModel.backToMainAbilityMenu() },
      onSelectSacrificeOption = { viewModel.selectSacrificeOption(it) },
      onSelectSummonOption = { viewModel.selectSummonOption(it) },
      onCastRecruit = { viewModel.castQueenRecruit() },
      onStartUpgrade = { viewModel.startQueenUpgrade() },
      onCastBarricade = { viewModel.castRookBarricade() },
      onStartEnforge = { viewModel.startEnforge() },
      onCastDropoff = { viewModel.castHorseDropoff() },
      onStartBishopSwitch = { viewModel.startBishopSwitch() },
      onStartBishopSnipe = { viewModel.startBishopSnipe() },
      onCastBishopStraight = { viewModel.castBishopStraight() },
      onStartRookFortitude = { viewModel.startRookFortitude() },
      onStartRookHalf = { viewModel.startRookHalf() },
      onStartRookTeleport = { viewModel.startRookTeleport() },
      onCastSplitChess = { viewModel.castSplitChess() },
      onCastBombardment = { viewModel.castBombardment() },
      onCastKingRewrite = { viewModel.castKingRewrite() },
      onCastClearance = { viewModel.castQueenClearance() },
      onStartReplenish = { viewModel.startQueenReplenish() },
      onCastTrample = { viewModel.castKnightTrample() },
      onStartRogueAnnihilate = { viewModel.startRogueAnnihilate() },
      onCastRogueTakeover = { viewModel.castRogueTakeover() },
      onStartRogueHurl = { viewModel.startRogueHurl() },
      customModelsById = customModelsById,
      universalAbilitiesFor = { uiState.universalAbilitiesFor(it) },
      onCastCustomAbility = { viewModel.startOrCastCustomSkill(it) },
      onDismissAbilityMenu = { viewModel.dismissAbilityMenu() },
      brilliantMoveEvent = uiState.brilliantMoveEvent,
      showBrilliantVideo = uiState.showBrilliantVideo,
      isGamePaused = uiState.isPaused,
      onDismissBrilliantVideo = { viewModel.dismissBrilliantVideo() },
      modifier = Modifier.weight(1f).fillMaxWidth(),
    )
  }
}
