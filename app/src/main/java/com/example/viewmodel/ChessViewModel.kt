package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.ApotheosisSkill
import com.example.chess.ArcaneSummonOption
import com.example.chess.BoardCell
import com.example.chess.BrilliantMomentRecord
import com.example.chess.BrilliantMoveDetector
import com.example.chess.BrilliantMoveEvent
import com.example.chess.ChessEngine
import com.example.chess.GameMode
import com.example.chess.GameResult
import com.example.chess.JuggernautEngine
import com.example.chess.JuggernautSkill
import com.example.chess.MatchStats
import com.example.chess.MaterialSummary
import com.example.chess.MultiMove
import com.example.chess.MultiSnapshot
import com.example.chess.MultiplayerChessEngine
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.QueenSacrificeOption
import com.example.studio.AbilityCondition
import com.example.studio.AbilityTargetingRules
import com.example.studio.AdaptationTargetType
import com.example.studio.ChessCodeCompiler
import com.example.studio.ChessCodeManual
import com.example.studio.CodingFocusMode
import com.example.studio.CustomAbility
import com.example.studio.CustomMovementProfile
import com.example.studio.CustomPieceModel
import com.example.studio.CustomPiecePart
import com.example.studio.OwnThingsRepository
import com.example.studio.StudioBundle
import com.example.studio.StudioTab
import com.example.studio.TimelineCategory
import com.example.studio.UniversalCodeAdaptation
import com.example.ui.components.AbilityMenuPage
import com.example.ui.theme.BoardThemeOption
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BoardViewMode {
  DUAL_MIRROR,
  TABLETOP,
  AUTO_FLIP,
}

enum class SettingsMenuAnimation(val label: String) {
  DEFAULT("Default"),
  SIDEWAYS("Sideways"),
}

enum class TimeControlOption(
  val label: String,
  val initialMillis: Long,
  val incrementMillis: Long,
) {
  CASUAL("Casual", 0L, 0L),
  BULLET_3_2("3+2", 3 * 60_000L, 2_000L),
  BLITZ_5_0("5+0", 5 * 60_000L, 0L),
  RAPID_10_0("10+0", 10 * 60_000L, 0L),
}

data class PendingPromotion(
  val from: BoardCell,
  val to: BoardCell,
  val color: PieceColor,
  val options: List<MultiMove>,
)

sealed interface PendingTargeting {
  val candidateCells: Set<BoardCell>
  val chosenCells: Set<BoardCell>

  data class SacrificePawns(
    val queenCell: BoardCell,
    val option: QueenSacrificeOption,
    val selectedPawns: List<BoardCell>,
    val validPawns: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validPawns
    override val chosenCells: Set<BoardCell>
      get() = selectedPawns.toSet()
  }

  data class UpgradePiece(
    val queenCell: BoardCell,
    val validTargets: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validTargets
    override val chosenCells: Set<BoardCell>
      get() = emptySet()
  }

  data class EnforgePawn(
    val rookCell: BoardCell,
    val validTargets: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validTargets
    override val chosenCells: Set<BoardCell>
      get() = emptySet()
  }

  data class BishopSwitch(
    val bishopCell: BoardCell,
    val validTargets: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validTargets
    override val chosenCells: Set<BoardCell>
      get() = emptySet()
  }

  data class ArcaneSummonCells(
    val queenCell: BoardCell,
    val option: ArcaneSummonOption,
    val selectedCells: List<BoardCell>,
    val validCells: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validCells
    override val chosenCells: Set<BoardCell>
      get() = selectedCells.toSet()
  }

  data class ArcaneReplenishTarget(
    val queenCell: BoardCell,
    val validTargets: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validTargets
    override val chosenCells: Set<BoardCell>
      get() = emptySet()
  }

  data class ArcaneBishopSnipe(
    val bishopCell: BoardCell,
    val requiredCount: Int,
    val selectedTargets: List<BoardCell>,
    val validTargets: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validTargets
    override val chosenCells: Set<BoardCell>
      get() = selectedTargets.toSet()
  }

  data class ArcaneRookFortitude(
    val rookCell: BoardCell,
    val requiredCount: Int,
    val selectedTargets: List<BoardCell>,
    val validTargets: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validTargets
    override val chosenCells: Set<BoardCell>
      get() = selectedTargets.toSet()
  }

  data class ArcaneRookHalf(
    val rookCell: BoardCell,
    val selectedCells: List<BoardCell>,
    val validCells: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validCells
    override val chosenCells: Set<BoardCell>
      get() {
        val cols = selectedCells.map { it.col }.toSet()
        return validCells.filter { it.col in cols }.toSet()
      }
  }

  data class ArcaneRookRevive(
    val rookCell: BoardCell,
    val requiredCount: Int,
    val selectedTargets: List<BoardCell>,
    val validTargets: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validTargets
    override val chosenCells: Set<BoardCell>
      get() = selectedTargets.toSet()
  }

  data class CustomSkillTarget(
    val pieceCell: BoardCell,
    val ability: CustomAbility,
    val requiredCount: Int,
    val selectedCells: List<BoardCell>,
    val validCells: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validCells
    override val chosenCells: Set<BoardCell>
      get() = selectedCells.toSet()
  }

  data class RogueAnnihilateTarget(
    val kingCell: BoardCell,
    val validTargets: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validTargets
    override val chosenCells: Set<BoardCell>
      get() = emptySet()
  }

  data class RogueHurlTarget(
    val kingCell: BoardCell,
    val validTargets: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validTargets
    override val chosenCells: Set<BoardCell>
      get() = emptySet()
  }

  data class JuggernautSkillTarget(
    val skill: JuggernautSkill,
    val validCells: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validCells
    override val chosenCells: Set<BoardCell>
      get() = emptySet()
  }

  data object ApotheosisEffortBeam : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = emptySet()
    override val chosenCells: Set<BoardCell>
      get() = emptySet()
  }

  data class JuggernautPierceTarget(
    val validCells: Set<BoardCell>,
  ) : PendingTargeting {
    override val candidateCells: Set<BoardCell>
      get() = validCells
    override val chosenCells: Set<BoardCell>
      get() = emptySet()
  }
}

fun PieceType.hasAbility(arcaneMode: Boolean = false): Boolean =
  if (arcaneMode) {
    when (this) {
      PieceType.KING,
      PieceType.QUEEN,
      PieceType.KNIGHT,
      PieceType.HORSE,
      PieceType.BISHOP,
      PieceType.ENHANCED_BISHOP,
      PieceType.ROOK,
      PieceType.ENHANCED_ROOK -> true
      else -> false
    }
  } else {
    false
  }

fun com.example.chess.Piece.hasAbility(
  arcaneMode: Boolean = false,
  customModelsById: Map<String, CustomPieceModel> = emptyMap(),
  universalCodedAbilities: List<CustomAbility> = emptyList(),
): Boolean {
  if (type == PieceType.BARRICADE || type == PieceType.WALL || type == PieceType.GATE) return false
  if (universalCodedAbilities.isNotEmpty()) return true
  return if (type == PieceType.CUSTOM) {
    arcaneMode && (customModelId?.let { customModelsById[it]?.assignedAbilityIds?.isNotEmpty() } == true)
  } else {
    type.hasAbility(arcaneMode)
  }
}

data class ChessUiState(
  val multiSnapshot: MultiSnapshot = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P),
  val materialSummary: MaterialSummary =
    ChessEngine.materialSummary(MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P).board),
  val arcaneMode: Boolean = false,
  val isCustomizingBoard: Boolean = false,
  val customMirrorX: Boolean = false,
  val customSelectedSlot: BoardCell? = null,
  val selectedPlacementModelId: String? = null,
  val selectedCell: BoardCell? = null,
  val legalMovesForSelection: List<MultiMove> = emptyList(),
  val pendingPromotion: PendingPromotion? = null,
  val abilityMenuCell: BoardCell? = null,
  val abilityMenuPage: AbilityMenuPage = AbilityMenuPage.MAIN,
  val pendingTargeting: PendingTargeting? = null,
  val viewMode: BoardViewMode = BoardViewMode.AUTO_FLIP,
  val isFaceToFaceRotated: Boolean = true,
  val boardTheme: BoardThemeOption = BoardThemeOption.WALNUT,
  val settingsMenuAnimation: SettingsMenuAnimation = SettingsMenuAnimation.DEFAULT,
  val isCarriageUnloadRange: Boolean = false,
  val carriageUnloadIndex: Int = 0,
  val medievalRecruitMenuColor: PieceColor? = null,
  val timeControl: TimeControlOption = TimeControlOption.CASUAL,
  val timeRemainingMillis: Map<PieceColor, Long> = emptyMap(),
  val hasAnyMovePlayed: Boolean = false,
  val isPaused: Boolean = false,
  val canUndo: Boolean = false,
  val showNewGameSheet: Boolean = false,
  val earlyAccessEnabled: Boolean = false,
  val showOwnThingsStudio: Boolean = false,
  val studioTab: StudioTab = StudioTab.BUILD_PIECE,
  val draftParts: List<CustomPiecePart> = listOf(CustomPiecePart(name = "Body")),
  val editingModelId: String? = null,
  val customModels: List<CustomPieceModel> = emptyList(),
  val draftAbility: CustomAbility = CustomAbility(),
  val ownedAbilities: List<CustomAbility> = emptyList(),
  val codingFocusMode: CodingFocusMode = CodingFocusMode.SKILL,
  val codingSkillDraftCode: String = ChessCodeManual.defaultSkillStarterCode,
  val codingMovementDraftCode: String = ChessCodeManual.defaultMovementStarterCode,
  val codingDraftCode: String = ChessCodeManual.defaultSkillStarterCode,
  val codingTargetType: AdaptationTargetType = AdaptationTargetType.ALL,
  val universalAdaptations: List<UniversalCodeAdaptation> = emptyList(),
  val movePulseId: Long = 0L,
  val longHoldPulseId: Long = 0L,
  val brilliantMoveEvent: BrilliantMoveEvent? = null,
  val showBrilliantVideo: Boolean = false,
  val matchStats: MatchStats = MatchStats(),
  val showMatchOverview: Boolean = false,
) {
  fun universalMovementsByPieceType(): Map<PieceType, CustomMovementProfile> {
    val active =
      universalAdaptations
        .filter { it.enabled }
        .map { it to it.compiled() }
        .filter { (_, c) -> c.diagnostics.isEmpty() && c.hasMovementOverride }
    if (active.isEmpty()) return emptyMap()
    val result = mutableMapOf<PieceType, CustomMovementProfile>()
    for (pt in PieceType.entries) {
      if (pt == PieceType.BARRICADE || pt == PieceType.WALL || pt == PieceType.GATE) continue
      val matching = active.filter { (ad, _) -> ad.targetType.matches(pt) }.map { (_, c) -> c.movement }
      if (matching.isNotEmpty()) {
        result[pt] =
          CustomMovementProfile(
            slideOrthogonal = matching.any { it.slideOrthogonal },
            slideDiagonal = matching.any { it.slideDiagonal },
            knightLeaps = matching.any { it.knightLeaps },
            pawnForward = matching.any { it.pawnForward },
            maxSlideSteps = matching.maxOf { it.maxSlideSteps },
            stepOffsets = matching.flatMap { it.stepOffsets }.toSet(),
            customRays = matching.flatMap { it.customRays },
            camelLeaps = matching.any { it.camelLeaps },
            zebraLeaps = matching.any { it.zebraLeaps },
            giraffeLeaps = matching.any { it.giraffeLeaps },
            elephantLeaps = matching.any { it.elephantLeaps },
            dabbabaLeaps = matching.any { it.dabbabaLeaps },
            cannonHopper = matching.any { it.cannonHopper },
            phaseThrough = matching.any { it.phaseThrough },
          )
      }
    }
    return result
  }

  fun universalAbilitiesFor(pieceType: PieceType): List<CustomAbility> =
    universalAdaptations
      .asSequence()
      .filter { it.enabled && it.targetType.matches(pieceType) }
      .map { it.compiled() }
      .filter {
        it.diagnostics.isEmpty() &&
          it.ability.timelineClips.any { clip -> clip.category == TimelineCategory.SKILL }
      }
      .map { it.ability }
      .take(3)
      .toList()
}

private data class UndoEntry(
  val snapshot: MultiSnapshot,
  val timeRemainingMillis: Map<PieceColor, Long>,
  val hasAnyMovePlayed: Boolean,
  val matchStats: MatchStats,
)

class ChessViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(ChessUiState())
  val uiState: StateFlow<ChessUiState> = _uiState.asStateFlow()

  private val undoStack = mutableListOf<UndoEntry>()
  private var clockJob: Job? = null
  private var outpostJob: Job? = null
  private var witherTickerJob: Job? = null
  private var kingTapStreakCell: BoardCell? = null
  private var kingTapStreakCount: Int = 0
  private var brilliantEventSeq: Long = 0L
  private var effortStartMs: Long = 0L
  private var effortTicksApplied: Int = 0

  fun onPieceLongHold(cell: BoardCell) {
    val state = _uiState.value
    val snap = state.multiSnapshot
    if (
      state.isCustomizingBoard ||
        snap.isTerminal ||
        state.isPaused ||
        state.pendingPromotion != null ||
        state.pendingTargeting != null
    ) {
      return
    }
    if ((snap.cellMeta[cell]?.frozenTurns ?: 0) > 0) return
    val piece = snap.board.getOrNull(cell.row)?.getOrNull(cell.col) ?: return
    val modelsById = state.customModels.associateBy { it.id }
    val universalAbilities = state.universalAbilitiesFor(piece.type)
    if (piece.color != snap.turn || !piece.hasAbility(snap.arcaneMode, modelsById, universalAbilities)) return

    kingTapStreakCell = null
    kingTapStreakCount = 0
    _uiState.update {
      it.copy(
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        abilityMenuCell = cell,
        abilityMenuPage = AbilityMenuPage.MAIN,
        longHoldPulseId = it.longHoldPulseId + 1L,
      )
    }
  }

  fun onCellTap(cell: BoardCell) {
    val state = _uiState.value
    val snap = state.multiSnapshot
    if (snap.isTerminal || state.isPaused || state.pendingPromotion != null) return

    if (snap.gameMode == GameMode.CUSTOM && state.isCustomizingBoard) {
      kingTapStreakCell = null
      kingTapStreakCount = 0
      val selectedModelId = state.selectedPlacementModelId
      val placementModel = selectedModelId?.let { id -> state.customModels.firstOrNull { it.id == id } }
      if (placementModel != null) {
        placeCustomPiece(placementModel, cell)
        _uiState.update { it.copy(selectedPlacementModelId = null) }
        return
      }
      val slotPiece = snap.board.getOrNull(cell.row)?.getOrNull(cell.col)
      if (slotPiece != null) {
        _uiState.update {
          it.copy(customSelectedSlot = if (it.customSelectedSlot == cell) null else cell)
        }
      } else {
        _uiState.update { it.copy(customSelectedSlot = null) }
      }
      return
    }

    // Close radial menu if tapping outside on the board
    if (state.abilityMenuCell != null) {
      kingTapStreakCell = null
      kingTapStreakCount = 0
      _uiState.update { it.copy(abilityMenuCell = null, abilityMenuPage = AbilityMenuPage.MAIN) }
      return
    }

    // Handle active target selection (Sacrifice pawns / Upgrade / Enforge / Switch / Custom / Rogue)
    val targeting = state.pendingTargeting
    if (targeting != null) {
      kingTapStreakCell = null
      kingTapStreakCount = 0
      handleTargetingTap(state, targeting, cell)
      return
    }

    val tappedPiece = snap.board.getOrNull(cell.row)?.getOrNull(cell.col)
    val selected = state.selectedCell
    if (selected != null) {
      val matchingMoves = state.legalMovesForSelection.filter { it.to == cell }
      if (matchingMoves.isNotEmpty()) {
        kingTapStreakCell = null
        kingTapStreakCount = 0
        executeOrPromptPromotion(selected, cell, matchingMoves)
        return
      }
    }

    if (tappedPiece != null &&
      tappedPiece.color == snap.turn &&
      tappedPiece.type != PieceType.BARRICADE &&
      tappedPiece.type != PieceType.WALL &&
      tappedPiece.type != PieceType.GATE
    ) {
      // Frozen or Stunned pieces cannot be clicked or interacted with until thawed/recovered
      if ((snap.cellMeta[cell]?.frozenTurns ?: 0) > 0 || (snap.cellMeta[cell]?.stunTurns ?: 0) > 0) {
        return
      }

      // Hidden dev Arcane trigger: spamming taps on own King (>= 6x) silently activates Rogue Mode
      if (snap.arcaneMode &&
        tappedPiece.type == PieceType.KING &&
        snap.turn !in snap.rogueColors &&
        snap.gameMode != GameMode.JUGGERNAUT &&
        snap.gameMode != GameMode.CHECKERS
      ) {
        kingTapStreakCount = if (kingTapStreakCell == cell) kingTapStreakCount + 1 else 1
        kingTapStreakCell = cell
        if (kingTapStreakCount >= 6) {
          kingTapStreakCell = null
          kingTapStreakCount = 0
          val rogueSnap = MultiplayerChessEngine.activateKingRogueMode(snap, cell)
          if (rogueSnap != null) {
            val nextMaterial =
              if (rogueSnap.gameMode.isEightByEight) ChessEngine.materialSummary(rogueSnap.board)
              else state.materialSummary
            _uiState.update {
              it.copy(
                multiSnapshot = rogueSnap,
                materialSummary = nextMaterial,
                selectedCell = null,
                legalMovesForSelection = emptyList(),
                isCarriageUnloadRange = false,
              )
            }
            return
          }
        }
      } else {
        kingTapStreakCell = null
        kingTapStreakCount = 0
      }

      if (selected == cell) {
        _uiState.update {
          it.copy(
            selectedCell = null,
            legalMovesForSelection = emptyList(),
            isCarriageUnloadRange = false,
            carriageUnloadIndex = 0,
          )
        }
      } else if (state.isCarriageUnloadRange) {
        // Clicking anywhere except the Carriage or a valid dropoff cancels unload mode & selection
        _uiState.update {
          it.copy(
            selectedCell = null,
            legalMovesForSelection = emptyList(),
            isCarriageUnloadRange = false,
            carriageUnloadIndex = 0,
          )
        }
      } else {
        val modelsById = state.customModels.associateBy { it.id }
        val universalMovements = state.universalMovementsByPieceType()
        val legal = MultiplayerChessEngine.legalMovesFrom(snap, cell, modelsById, universalMovements)
        _uiState.update {
          it.copy(
            selectedCell = cell,
            legalMovesForSelection = legal,
            isCarriageUnloadRange = false,
            carriageUnloadIndex = 0,
          )
        }
      }
    } else {
      kingTapStreakCell = null
      kingTapStreakCount = 0
      _uiState.update {
        it.copy(
          selectedCell = null,
          legalMovesForSelection = emptyList(),
          isCarriageUnloadRange = false,
          carriageUnloadIndex = 0,
        )
      }
    }
  }

  private fun handleTargetingTap(
    state: ChessUiState,
    targeting: PendingTargeting,
    cell: BoardCell,
  ) {
    val snap = state.multiSnapshot
    when (targeting) {
      is PendingTargeting.SacrificePawns -> {
        if (cell in targeting.selectedPawns) {
          _uiState.update {
            it.copy(
              pendingTargeting =
                targeting.copy(selectedPawns = targeting.selectedPawns.filterNot { p -> p == cell })
            )
          }
          return
        }
        if (cell !in targeting.validPawns) return
        val nextSelected = targeting.selectedPawns + cell
        if (nextSelected.size >= targeting.option.pawnCost) {
          val updated =
            MultiplayerChessEngine.executeQueenSacrifice(
              state = snap,
              queenCell = targeting.queenCell,
              option = targeting.option,
              selectedPawns = nextSelected,
            )
          if (updated != null) {
            commitAbilitySnapshot(state, updated)
          }
        } else {
          _uiState.update {
            it.copy(pendingTargeting = targeting.copy(selectedPawns = nextSelected))
          }
        }
      }

      is PendingTargeting.UpgradePiece -> {
        if (cell !in targeting.validTargets) return
        val updated =
          MultiplayerChessEngine.executeQueenUpgrade(
            state = snap,
            queenCell = targeting.queenCell,
            targetCell = cell,
          )
        if (updated != null) {
          commitAbilitySnapshot(state, updated)
        }
      }

      is PendingTargeting.EnforgePawn -> {
        if (cell !in targeting.validTargets) return
        val updated =
          MultiplayerChessEngine.executeEnforge(
            state = snap,
            rookCell = targeting.rookCell,
            pawnCell = cell,
          )
        if (updated != null) {
          commitAbilitySnapshot(state, updated)
        }
      }

      is PendingTargeting.BishopSwitch -> {
        if (cell !in targeting.validTargets) return
        val updated =
          MultiplayerChessEngine.executeBishopSwitch(
            state = snap,
            bishopCell = targeting.bishopCell,
            targetCell = cell,
          )
        if (updated != null) {
          commitAbilitySnapshot(state, updated)
        }
      }

      is PendingTargeting.ArcaneSummonCells -> {
        if (cell in targeting.selectedCells) {
          _uiState.update {
            it.copy(
              pendingTargeting =
                targeting.copy(selectedCells = targeting.selectedCells.filterNot { c -> c == cell })
            )
          }
          return
        }
        if (cell !in targeting.validCells) return
        val nextSelected = targeting.selectedCells + cell
        if (nextSelected.size >= targeting.option.spawnCount) {
          val updated =
            MultiplayerChessEngine.executeQueenSummon(
              state = snap,
              queenCell = targeting.queenCell,
              option = targeting.option,
              selectedCells = nextSelected,
            )
          if (updated != null) {
            commitAbilitySnapshot(state, updated)
          }
        } else {
          _uiState.update {
            it.copy(pendingTargeting = targeting.copy(selectedCells = nextSelected))
          }
        }
      }

      is PendingTargeting.ArcaneReplenishTarget -> {
        if (cell !in targeting.validTargets) return
        val modelsById = state.customModels.associateBy { it.id }
        val updated = MultiplayerChessEngine.executeQueenReplenish(snap, targeting.queenCell, cell, modelsById)
        if (updated != null) {
          commitAbilitySnapshot(state, updated)
        }
      }

      is PendingTargeting.ArcaneBishopSnipe -> {
        if (cell in targeting.selectedTargets) {
          _uiState.update {
            it.copy(
              pendingTargeting =
                targeting.copy(selectedTargets = targeting.selectedTargets.filterNot { c -> c == cell })
            )
          }
          return
        }
        if (cell !in targeting.validTargets) return
        val nextSelected = targeting.selectedTargets + cell
        if (nextSelected.size >= targeting.requiredCount) {
          val updated =
            MultiplayerChessEngine.executeBishopSnipe(snap, targeting.bishopCell, nextSelected)
          if (updated != null) {
            commitAbilitySnapshot(state, updated)
          }
        } else {
          _uiState.update {
            it.copy(pendingTargeting = targeting.copy(selectedTargets = nextSelected))
          }
        }
      }

      is PendingTargeting.ArcaneRookFortitude -> {
        if (cell in targeting.selectedTargets) {
          _uiState.update {
            it.copy(
              pendingTargeting =
                targeting.copy(selectedTargets = targeting.selectedTargets.filterNot { c -> c == cell })
            )
          }
          return
        }
        if (cell !in targeting.validTargets) return
        val nextSelected = targeting.selectedTargets + cell
        if (nextSelected.size >= targeting.requiredCount) {
          val updated =
            MultiplayerChessEngine.executeRookFortitude(snap, targeting.rookCell, nextSelected)
          if (updated != null) {
            commitAbilitySnapshot(state, updated)
          }
        } else {
          _uiState.update {
            it.copy(pendingTargeting = targeting.copy(selectedTargets = nextSelected))
          }
        }
      }

      is PendingTargeting.ArcaneRookHalf -> {
        if (targeting.selectedCells.any { it.col == cell.col }) {
          _uiState.update {
            it.copy(
              pendingTargeting =
                targeting.copy(selectedCells = targeting.selectedCells.filterNot { c -> c.col == cell.col })
            )
          }
          return
        }
        if (cell !in targeting.validCells) return
        val nextSelected = targeting.selectedCells + cell
        val distinctCols = nextSelected.map { it.col }.distinct()
        if (distinctCols.size >= 2) {
          val updated =
            MultiplayerChessEngine.executeRookHalf(snap, targeting.rookCell, nextSelected)
          if (updated != null) {
            commitAbilitySnapshot(state, updated)
          }
        } else {
          _uiState.update {
            it.copy(pendingTargeting = targeting.copy(selectedCells = nextSelected))
          }
        }
      }

      is PendingTargeting.ArcaneRookRevive -> {
        if (cell in targeting.selectedTargets) {
          _uiState.update {
            it.copy(
              pendingTargeting =
                targeting.copy(selectedTargets = targeting.selectedTargets.filterNot { c -> c == cell })
            )
          }
          return
        }
        if (cell !in targeting.validTargets) return
        val nextSelected = targeting.selectedTargets + cell
        if (nextSelected.size >= targeting.requiredCount) {
          val updated =
            MultiplayerChessEngine.executeRookRevive(snap, targeting.rookCell, nextSelected)
          if (updated != null) {
            commitAbilitySnapshot(state, updated)
          }
        } else {
          _uiState.update {
            it.copy(pendingTargeting = targeting.copy(selectedTargets = nextSelected))
          }
        }
      }

      is PendingTargeting.CustomSkillTarget -> {
        if (cell in targeting.selectedCells) {
          _uiState.update {
            it.copy(
              pendingTargeting =
                targeting.copy(selectedCells = targeting.selectedCells.filterNot { c -> c == cell })
            )
          }
          return
        }
        if (cell !in targeting.validCells) return
        val nextSelected = targeting.selectedCells + cell
        if (nextSelected.size >= targeting.requiredCount) {
          val modelsById = state.customModels.associateBy { it.id }
          val casterPiece = snap.board.getOrNull(targeting.pieceCell.row)?.getOrNull(targeting.pieceCell.col)
          val isUniversal =
            casterPiece != null && state.universalAbilitiesFor(casterPiece.type).any { it.id == targeting.ability.id }
          val updated =
            MultiplayerChessEngine.executeCustomPieceAbility(
              state = snap,
              pieceCell = targeting.pieceCell,
              ability = targeting.ability,
              pickedTargets = nextSelected,
              customModels = modelsById,
              allowUniversal = isUniversal,
            )
          if (updated != null) {
            commitAbilitySnapshot(state, updated)
          }
        } else {
          _uiState.update {
            it.copy(pendingTargeting = targeting.copy(selectedCells = nextSelected))
          }
        }
      }

      is PendingTargeting.RogueAnnihilateTarget -> {
        if (cell !in targeting.validTargets) return
        val modelsById = state.customModels.associateBy { it.id }
        val updated =
          MultiplayerChessEngine.executeRogueAnnihilateBeam(
            state = snap,
            kingCell = targeting.kingCell,
            targetCell = cell,
            customModels = modelsById,
          )
        if (updated != null) commitAbilitySnapshot(state, updated)
      }

      is PendingTargeting.RogueHurlTarget -> {
        if (cell !in targeting.validTargets) return
        val modelsById = state.customModels.associateBy { it.id }
        val updated =
          MultiplayerChessEngine.executeRogueHurl(
            state = snap,
            kingCell = targeting.kingCell,
            targetCell = cell,
            customModels = modelsById,
          )
        if (updated != null) commitAbilitySnapshot(state, updated)
      }

      is PendingTargeting.JuggernautSkillTarget -> {
        if (cell !in targeting.validCells) return
        val updated =
          when (targeting.skill) {
            JuggernautSkill.UNSTABLE_ORB -> JuggernautEngine.executeUnstableOrb(snap, cell)
            JuggernautSkill.EATER -> JuggernautEngine.executeEater(snap, cell)
            JuggernautSkill.ILLUSIONARY_BEAM -> JuggernautEngine.executeIllusionaryBeam(snap, cell)
          }
        if (updated != null) commitAbilitySnapshot(state, updated)
      }

      is PendingTargeting.ApotheosisEffortBeam -> Unit

      is PendingTargeting.JuggernautPierceTarget -> {
        if (cell !in targeting.validCells) return
        val updated = JuggernautEngine.executePierce(snap, cell)
        if (updated != null) commitAbilitySnapshot(state, updated)
      }
    }
  }

  fun onDragMoveCommit(from: BoardCell, to: BoardCell) {
    val state = _uiState.value
    val snap = state.multiSnapshot
    if (
      state.isCustomizingBoard ||
        snap.isTerminal ||
        state.isPaused ||
        state.pendingPromotion != null ||
        state.pendingTargeting != null ||
        state.abilityMenuCell != null
    ) {
      return
    }
    if ((snap.cellMeta[from]?.frozenTurns ?: 0) > 0 || (snap.cellMeta[from]?.stunTurns ?: 0) > 0) return
    val modelsById = state.customModels.associateBy { it.id }
    val universalMovements = state.universalMovementsByPieceType()
    val legal = MultiplayerChessEngine.legalMovesFrom(snap, from, modelsById, universalMovements).filter { it.to == to }
    if (legal.isNotEmpty()) {
      executeOrPromptPromotion(from, to, legal)
    }
  }

  fun openSacrificeSubMenu() {
    _uiState.update { it.copy(abilityMenuPage = AbilityMenuPage.SACRIFICE) }
  }

  fun openSummonSubMenu() {
    _uiState.update { it.copy(abilityMenuPage = AbilityMenuPage.SUMMON) }
  }

  fun backToMainAbilityMenu() {
    _uiState.update { it.copy(abilityMenuPage = AbilityMenuPage.MAIN) }
  }

  fun dismissAbilityMenu() {
    _uiState.update { it.copy(abilityMenuCell = null, abilityMenuPage = AbilityMenuPage.MAIN) }
  }

  fun cancelTargeting() {
    effortStartMs = 0L
    effortTicksApplied = 0
    _uiState.update {
      it.copy(
        pendingTargeting = null,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
      )
    }
  }

  fun selectSacrificeOption(option: QueenSacrificeOption) {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val queenCell = state.abilityMenuCell ?: return
    if (!MultiplayerChessEngine.canUseQueenSacrifice(snap, option)) return
    val pawns = MultiplayerChessEngine.findPlayerPawns(snap.board, snap.turn).toSet()
    if (pawns.size < option.pawnCost) return

    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting =
          PendingTargeting.SacrificePawns(
            queenCell = queenCell,
            option = option,
            selectedPawns = emptyList(),
            validPawns = pawns,
          ),
      )
    }
  }

  fun castQueenRecruit() {
    val state = _uiState.value
    val queenCell = state.abilityMenuCell ?: return
    val updated = MultiplayerChessEngine.executeQueenRecruit(state.multiSnapshot, queenCell) ?: return
    commitAbilitySnapshot(state, updated)
  }

  fun startQueenUpgrade() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val queenCell = state.abilityMenuCell ?: return
    if (!MultiplayerChessEngine.canUseQueenUpgrade(snap, queenCell)) return
    val targets = MultiplayerChessEngine.upgradeTargetsNearQueen(snap, queenCell).toSet()
    if (targets.isEmpty()) return

    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting = PendingTargeting.UpgradePiece(queenCell = queenCell, validTargets = targets),
      )
    }
  }

  fun castRookBarricade() {
    val state = _uiState.value
    val rookCell = state.abilityMenuCell ?: return
    val updated = MultiplayerChessEngine.executeRookBarricade(state.multiSnapshot, rookCell) ?: return
    commitAbilitySnapshot(state, updated)
  }

  fun startEnforge() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val rookCell = state.abilityMenuCell ?: return
    if (!MultiplayerChessEngine.canUseEnforge(snap, rookCell)) return
    val targets = MultiplayerChessEngine.enforgeTargetsNearRook(snap, rookCell).toSet()
    if (targets.isEmpty()) return

    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting = PendingTargeting.EnforgePawn(rookCell = rookCell, validTargets = targets),
      )
    }
  }

  fun castHorseDropoff() {
    val state = _uiState.value
    val horseCell = state.abilityMenuCell ?: return
    val updated = MultiplayerChessEngine.executeHorseDropoff(state.multiSnapshot, horseCell) ?: return
    commitAbilitySnapshot(state, updated)
  }

  fun startBishopSwitch() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val bishopCell = state.abilityMenuCell ?: return
    if (!MultiplayerChessEngine.canUseBishopSwitch(snap, bishopCell)) return
    val targets = MultiplayerChessEngine.bishopSwitchTargets(snap, bishopCell).toSet()
    if (targets.isEmpty()) return

    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting =
          PendingTargeting.BishopSwitch(bishopCell = bishopCell, validTargets = targets),
      )
    }
  }

  fun castSplitChess() {
    val state = _uiState.value
    val updated =
      MultiplayerChessEngine.executeSplitChess(state.multiSnapshot, state.abilityMenuCell) ?: return
    commitAbilitySnapshot(state, updated)
  }

  fun castBombardment() {
    val state = _uiState.value
    val updated =
      MultiplayerChessEngine.executeBombardment(
        state = state.multiSnapshot,
        kingCell = state.abilityMenuCell,
      ) ?: return
    commitAbilitySnapshot(state, updated)
  }

  fun castQueenClearance() {
    val state = _uiState.value
    val queenCell = state.abilityMenuCell ?: return
    val updated = MultiplayerChessEngine.executeQueenClearance(state.multiSnapshot, queenCell) ?: return
    commitAbilitySnapshot(state, updated)
  }

  fun castKnightTrample() {
    val state = _uiState.value
    val knightCell = state.abilityMenuCell ?: return
    val updated = MultiplayerChessEngine.executeKnightTrample(state.multiSnapshot, knightCell) ?: return
    commitAbilitySnapshot(state, updated)
  }

  fun selectSummonOption(option: ArcaneSummonOption) {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val queenCell = state.abilityMenuCell ?: return
    if (!MultiplayerChessEngine.canUseQueenSummon(snap, queenCell, option)) return
    val emptyCells = MultiplayerChessEngine.summonEmptyTargets(snap, queenCell).toSet()
    if (emptyCells.size < option.spawnCount) return

    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting =
          PendingTargeting.ArcaneSummonCells(
            queenCell = queenCell,
            option = option,
            selectedCells = emptyList(),
            validCells = emptyCells,
          ),
      )
    }
  }

  fun startQueenReplenish() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val queenCell = state.abilityMenuCell ?: return
    val modelsById = state.customModels.associateBy { it.id }
    if (!MultiplayerChessEngine.canUseQueenReplenish(snap, queenCell, modelsById)) return
    val targets = MultiplayerChessEngine.replenishTargets(snap, modelsById).toSet()
    if (targets.isEmpty()) return

    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting =
          PendingTargeting.ArcaneReplenishTarget(queenCell = queenCell, validTargets = targets),
      )
    }
  }

  fun castKingRewrite() {
    val state = _uiState.value
    val updated =
      MultiplayerChessEngine.executeKingRewrite(state.multiSnapshot, state.abilityMenuCell) ?: return
    commitAbilitySnapshot(state, updated)
  }

  fun startRogueAnnihilate() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val kingCell = state.abilityMenuCell ?: return
    val targets = MultiplayerChessEngine.rogueAnnihilateTargets(snap, kingCell)
    if (targets.isEmpty()) return
    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting =
          PendingTargeting.RogueAnnihilateTarget(
            kingCell = kingCell,
            validTargets = targets,
          ),
      )
    }
  }

  fun castRogueTakeover() {
    val state = _uiState.value
    val kingCell = state.abilityMenuCell ?: return
    val modelsById = state.customModels.associateBy { it.id }
    val updated =
      MultiplayerChessEngine.executeRogueTakeover(
        state = state.multiSnapshot,
        kingCell = kingCell,
        customModels = modelsById,
      ) ?: return
    commitAbilitySnapshot(state, updated)
  }

  fun startRogueHurl() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val kingCell = state.abilityMenuCell ?: return
    val targets = MultiplayerChessEngine.rogueHurlTargets(snap, kingCell)
    if (targets.isEmpty()) return
    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting =
          PendingTargeting.RogueHurlTarget(
            kingCell = kingCell,
            validTargets = targets,
          ),
      )
    }
  }

  fun startBishopSnipe() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val bishopCell = state.abilityMenuCell ?: return
    if (!MultiplayerChessEngine.canUseBishopSnipe(snap, bishopCell)) return
    val targets = MultiplayerChessEngine.snipeCandidateTargets(snap).toSet()
    if (targets.isEmpty()) return

    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting =
          PendingTargeting.ArcaneBishopSnipe(
            bishopCell = bishopCell,
            requiredCount = minOf(2, targets.size),
            selectedTargets = emptyList(),
            validTargets = targets,
          ),
      )
    }
  }

  fun castBishopStraight() {
    val state = _uiState.value
    val bishopCell = state.abilityMenuCell ?: return
    val updated = MultiplayerChessEngine.executeBishopStraight(state.multiSnapshot, bishopCell) ?: return
    commitAbilitySnapshot(state, updated)
  }

  fun startRookFortitude() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val rookCell = state.abilityMenuCell ?: return
    if (!MultiplayerChessEngine.canUseRookFortitude(snap, rookCell)) return
    val targets = MultiplayerChessEngine.fortitudeCandidateTargets(snap).toSet()
    if (targets.isEmpty()) return

    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting =
          PendingTargeting.ArcaneRookFortitude(
            rookCell = rookCell,
            requiredCount = minOf(2, targets.size),
            selectedTargets = emptyList(),
            validTargets = targets,
          ),
      )
    }
  }

  fun startRookHalf() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val rookCell = state.abilityMenuCell ?: return
    if (!MultiplayerChessEngine.canUseRookHalf(snap, rookCell)) return
    val valid = MultiplayerChessEngine.halfLineCandidateCells(snap).toSet()
    if (valid.isEmpty()) return

    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting =
          PendingTargeting.ArcaneRookHalf(
            rookCell = rookCell,
            selectedCells = emptyList(),
            validCells = valid,
          ),
      )
    }
  }

  fun startRookRevive() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val rookCell = state.abilityMenuCell ?: return
    if (!MultiplayerChessEngine.canUseRookRevive(snap, rookCell)) return
    val targets = MultiplayerChessEngine.rookReviveTargets(snap, rookCell).toSet()
    val reqCount = MultiplayerChessEngine.rookReviveRequiredCount(snap, rookCell)
    if (targets.isEmpty() || reqCount <= 0) return

    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting =
          PendingTargeting.ArcaneRookRevive(
            rookCell = rookCell,
            requiredCount = reqCount,
            selectedTargets = emptyList(),
            validTargets = targets,
          ),
      )
    }
  }

  fun startOrCastCustomSkill(ability: CustomAbility) {
    val state = _uiState.value
    val snap = state.multiSnapshot
    val pieceCell = state.abilityMenuCell ?: return
    val casterPiece = snap.board.getOrNull(pieceCell.row)?.getOrNull(pieceCell.col) ?: return
    val isUniversal = state.universalAbilitiesFor(casterPiece.type).any { it.id == ability.id }
    if (!MultiplayerChessEngine.canUseCustomPieceAbility(snap, pieceCell, ability, allowUniversal = isUniversal)) return
    val modelsById = state.customModels.associateBy { it.id }
    val isRand = ability.condition == AbilityCondition.RANDOM || ability.isRandom
    if (isRand) {
      val updated =
        MultiplayerChessEngine.executeCustomPieceAbility(
          state = snap,
          pieceCell = pieceCell,
          ability = ability,
          pickedTargets = emptyList(),
          customModels = modelsById,
          allowUniversal = isUniversal,
        )
      if (updated != null) commitAbilitySnapshot(state, updated)
      return
    }

    val valid = MultiplayerChessEngine.customSkillTargetPool(snap, pieceCell, ability)
    if (valid.isEmpty()) {
      val updated =
        MultiplayerChessEngine.executeCustomPieceAbility(
          state = snap,
          pieceCell = pieceCell,
          ability = ability,
          pickedTargets = emptyList(),
          customModels = modelsById,
          allowUniversal = isUniversal,
        )
      if (updated != null) commitAbilitySnapshot(state, updated)
      return
    }

    val requiredCount = AbilityTargetingRules.requiredTargetCount(ability, valid.size)

    _uiState.update {
      it.copy(
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        pendingTargeting =
          PendingTargeting.CustomSkillTarget(
            pieceCell = pieceCell,
            ability = ability,
            requiredCount = requiredCount,
            selectedCells = emptyList(),
            validCells = valid,
          ),
      )
    }
  }

  private fun commitAbilitySnapshot(prevState: ChessUiState, updated: MultiSnapshot) {
    undoStack.add(
      UndoEntry(
        snapshot = prevState.multiSnapshot,
        timeRemainingMillis = prevState.timeRemainingMillis,
        hasAnyMovePlayed = prevState.hasAnyMovePlayed,
        matchStats = prevState.matchStats,
      )
    )
    val nextMaterial =
      if (updated.gameMode.isEightByEight) ChessEngine.materialSummary(updated.board)
      else prevState.materialSummary
    val now = System.currentTimeMillis()
    val caster = prevState.multiSnapshot.turn
    val prevStats = prevState.matchStats
    val updatedAbilities = prevStats.abilitiesCastByColor.toMutableMap()
    updatedAbilities[caster] = (updatedAbilities[caster] ?: 0) + 1
    val updatedStats =
      prevStats.copy(
        matchStartTimeMs = if (prevStats.matchStartTimeMs == 0L) now else prevStats.matchStartTimeMs,
        matchEndTimeMs = if (updated.isTerminal) now else prevStats.matchEndTimeMs,
        abilitiesCastByColor = updatedAbilities,
      )

    _uiState.update {
      it.copy(
        multiSnapshot = updated,
        materialSummary = nextMaterial,
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        pendingTargeting = null,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        canUndo = undoStack.isNotEmpty(),
        movePulseId = it.movePulseId + 1L,
        matchStats = updatedStats,
        showMatchOverview = if (updated.isTerminal) true else it.showMatchOverview,
      )
    }
    ensureWitherTickerRunning()
  }

  fun selectPromotion(pieceType: PieceType) {
    val state = _uiState.value
    val promo = state.pendingPromotion ?: return
    val move = promo.options.firstOrNull { it.promotion == pieceType } ?: return
    commitMove(move)
  }

  fun cancelPromotion() {
    _uiState.update {
      it.copy(pendingPromotion = null, selectedCell = null, legalMovesForSelection = emptyList())
    }
  }

  private fun executeOrPromptPromotion(
    from: BoardCell,
    to: BoardCell,
    matchingMoves: List<MultiMove>,
  ) {
    if (matchingMoves.size > 1 && matchingMoves.all { it.promotion != null }) {
      val color = _uiState.value.multiSnapshot.turn
      _uiState.update {
        it.copy(
          pendingPromotion =
            PendingPromotion(
              from = from,
              to = to,
              color = color,
              options = matchingMoves,
            )
        )
      }
    } else {
      commitMove(matchingMoves.first())
    }
  }

  private fun commitMove(move: MultiMove) {
    val state = _uiState.value
    val prevSnap = state.multiSnapshot
    undoStack.add(
      UndoEntry(
        snapshot = prevSnap,
        timeRemainingMillis = state.timeRemainingMillis,
        hasAnyMovePlayed = state.hasAnyMovePlayed,
        matchStats = state.matchStats,
      )
    )

    val modelsById = state.customModels.associateBy { it.id }
    val universalMovements = state.universalMovementsByPieceType()
    val nextSnap = MultiplayerChessEngine.applyMove(prevSnap, move, modelsById, universalMovements)
    val nextMaterial =
      if (nextSnap.gameMode.isEightByEight) ChessEngine.materialSummary(nextSnap.board)
      else state.materialSummary

    val updatedTimes = state.timeRemainingMillis.toMutableMap()
    if (state.timeControl != TimeControlOption.CASUAL) {
      val cur = updatedTimes[prevSnap.turn] ?: state.timeControl.initialMillis
      updatedTimes[prevSnap.turn] = cur + state.timeControl.incrementMillis
    }

    val now = System.currentTimeMillis()
    val mover = prevSnap.turn
    val prevStats = state.matchStats
    val nextMoveNumber = prevStats.totalMoves + 1
    val movesByColor = prevStats.movesByColor.toMutableMap()
    movesByColor[mover] = (movesByColor[mover] ?: 0) + 1
    val capturesByColor = prevStats.capturesByColor.toMutableMap()
    if (move.capturedPiece != null) {
      capturesByColor[mover] = (capturesByColor[mover] ?: 0) + 1
    }
    val gaveCheck =
      nextSnap.inCheckColors.any { it != mover } ||
        (nextSnap.snapshot2P?.inCheckColor != null && nextSnap.snapshot2P.inCheckColor != mover)
    val checksByColor = prevStats.checksByColor.toMutableMap()
    if (gaveCheck) {
      checksByColor[mover] = (checksByColor[mover] ?: 0) + 1
    }

    val brilliantEvent =
      BrilliantMoveDetector.evaluateMove(prevSnap, nextSnap, move, brilliantEventSeq + 1L)
    val brilliantByColor = prevStats.brilliantCountByColor.toMutableMap()
    val brilliantMoments =
      if (brilliantEvent != null) {
        brilliantEventSeq += 1L
        brilliantByColor[mover] = (brilliantByColor[mover] ?: 0) + 1
        prevStats.brilliantMoments +
          BrilliantMomentRecord(
            moveNumber = nextMoveNumber,
            color = mover,
            pieceType = brilliantEvent.piece.type,
            notation = brilliantEvent.notation,
            reason = brilliantEvent.reason,
          )
      } else {
        prevStats.brilliantMoments
      }

    val updatedStats =
      prevStats.copy(
        matchStartTimeMs = if (prevStats.matchStartTimeMs == 0L) now else prevStats.matchStartTimeMs,
        matchEndTimeMs = if (nextSnap.isTerminal) now else prevStats.matchEndTimeMs,
        totalMoves = nextMoveNumber,
        movesByColor = movesByColor,
        capturesByColor = capturesByColor,
        checksByColor = checksByColor,
        brilliantCountByColor = brilliantByColor,
        brilliantMoments = brilliantMoments,
      )

    val nextForcedCell = nextSnap.forcedJumpCell
    val nextSelected = nextForcedCell
    val nextLegal =
      if (nextForcedCell != null) {
        MultiplayerChessEngine.legalMovesFrom(nextSnap, nextForcedCell, modelsById, universalMovements)
      } else {
        emptyList()
      }

    _uiState.update {
      it.copy(
        multiSnapshot = nextSnap,
        materialSummary = nextMaterial,
        selectedCell = nextSelected,
        legalMovesForSelection = nextLegal,
        isCarriageUnloadRange = false,
        carriageUnloadIndex = 0,
        medievalRecruitMenuColor = null,
        pendingPromotion = null,
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        pendingTargeting = null,
        timeRemainingMillis = updatedTimes,
        hasAnyMovePlayed = true,
        canUndo = undoStack.isNotEmpty(),
        movePulseId = it.movePulseId + 1L,
        brilliantMoveEvent = brilliantEvent,
        showBrilliantVideo = brilliantEvent != null,
        matchStats = updatedStats,
        showMatchOverview = if (nextSnap.isTerminal) true else false,
      )
    }

    ensureClockRunning()
    ensureWitherTickerRunning()
  }

  fun startJuggernautSkill(skill: JuggernautSkill) {
    val state = _uiState.value
    val snap = state.multiSnapshot
    if (!JuggernautEngine.canUseSkill(snap, skill) || state.isPaused) return
    val currentTarget = state.pendingTargeting
    if (currentTarget is PendingTargeting.JuggernautSkillTarget && currentTarget.skill == skill) {
      cancelTargeting()
      return
    }
    val bossCell = JuggernautEngine.findBossCell(snap.board) ?: return
    val validCells = mutableSetOf<BoardCell>()
    when (skill) {
      JuggernautSkill.UNSTABLE_ORB,
      JuggernautSkill.EATER -> {
        for (r in 0 until JuggernautEngine.BOARD_SIZE) {
          for (c in 0 until JuggernautEngine.BOARD_SIZE) {
            validCells.add(BoardCell(r, c))
          }
        }
      }
      JuggernautSkill.ILLUSIONARY_BEAM -> {
        for (r in 0 until JuggernautEngine.BOARD_SIZE) {
          for (c in 0 until JuggernautEngine.BOARD_SIZE) {
            val cell = BoardCell(r, c)
            if (cell != bossCell) validCells.add(cell)
          }
        }
      }
    }
    _uiState.update {
      it.copy(
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        isCarriageUnloadRange = false,
        carriageUnloadIndex = 0,
        abilityMenuCell = null,
        pendingTargeting = PendingTargeting.JuggernautSkillTarget(skill = skill, validCells = validCells),
      )
    }
  }

  fun triggerApotheosisSkill(skill: ApotheosisSkill) {
    val state = _uiState.value
    val snap = state.multiSnapshot
    if (!JuggernautEngine.canUseApotheosisSkill(snap, skill) || state.isPaused) return
    when (skill) {
      ApotheosisSkill.DAMNED -> {
        val updated = JuggernautEngine.executeDamned(snap) ?: return
        commitAbilitySnapshot(state, updated)
      }
      ApotheosisSkill.EFFORT -> {
        effortStartMs = 0L
        effortTicksApplied = 0
        _uiState.update {
          it.copy(
            selectedCell = null,
            legalMovesForSelection = emptyList(),
            isCarriageUnloadRange = false,
            carriageUnloadIndex = 0,
            abilityMenuCell = null,
            pendingTargeting = PendingTargeting.ApotheosisEffortBeam,
          )
        }
      }
      ApotheosisSkill.DOMINION -> {
        val updated = JuggernautEngine.executeDominion(snap) ?: return
        commitAbilitySnapshot(state, updated)
      }
    }
  }

  fun triggerImperfectFallenPierce() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    if (!JuggernautEngine.canUseImperfectFallenSkill(snap) || state.isPaused) return
    val validCells = JuggernautEngine.pierceTargetCells(snap)
    if (validCells.isEmpty()) return
    _uiState.update {
      it.copy(
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        isCarriageUnloadRange = false,
        carriageUnloadIndex = 0,
        abilityMenuCell = null,
        pendingTargeting = PendingTargeting.JuggernautPierceTarget(validCells = validCells),
      )
    }
  }

  fun onEffortBeamTick(hitCells: List<BoardCell>, beamEndXNorm: Float, beamEndYNorm: Float) {
    val state = _uiState.value
    val snap = state.multiSnapshot
    if (state.isPaused || snap.isTerminal) return
    if (state.pendingTargeting !is PendingTargeting.ApotheosisEffortBeam) return
    val now = System.currentTimeMillis()
    if (effortStartMs == 0L) effortStartMs = now
    val maxTicks = (JuggernautEngine.EFFORT_DURATION_MS / JuggernautEngine.EFFORT_TICK_INTERVAL_MS).toInt().coerceAtLeast(1)
    if (effortTicksApplied >= maxTicks || (now - effortStartMs) > JuggernautEngine.EFFORT_DURATION_MS) {
      onEffortBeamFinish()
      return
    }
    effortTicksApplied += 1
    val updated = JuggernautEngine.applyEffortBeamTick(snap, hitCells, beamEndXNorm, beamEndYNorm)
    val nextMaterial = ChessEngine.materialSummary(updated.board)
    _uiState.update {
      it.copy(
        multiSnapshot = updated,
        materialSummary = nextMaterial,
        movePulseId = it.movePulseId + 1L,
        showMatchOverview = if (updated.isTerminal) true else it.showMatchOverview,
      )
    }
    if (effortTicksApplied >= maxTicks || updated.isTerminal) {
      onEffortBeamFinish()
    }
  }

  fun onEffortBeamFinish() {
    val state = _uiState.value
    val snap = state.multiSnapshot
    if (snap.gameMode != GameMode.JUGGERNAUT) return
    if (state.pendingTargeting !is PendingTargeting.ApotheosisEffortBeam) return
    effortStartMs = 0L
    effortTicksApplied = 0
    val finished = JuggernautEngine.finishEffortBeam(snap)
    commitAbilitySnapshot(state, finished)
  }

  fun toggleMedievalRecruitMenu(color: PieceColor) = Unit

  fun dismissMedievalRecruitMenu() = Unit

  fun endMedievalTurn() = Unit

  fun undoMove() {
    val prev = undoStack.removeLastOrNull() ?: return
    val nextMaterial =
      if (prev.snapshot.gameMode.isEightByEight) ChessEngine.materialSummary(prev.snapshot.board)
      else _uiState.value.materialSummary
    _uiState.update {
      it.copy(
        multiSnapshot = prev.snapshot,
        materialSummary = nextMaterial,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        isCarriageUnloadRange = false,
        carriageUnloadIndex = 0,
        medievalRecruitMenuColor = null,
        pendingPromotion = null,
        abilityMenuCell = null,
        abilityMenuPage = AbilityMenuPage.MAIN,
        pendingTargeting = null,
        timeRemainingMillis = prev.timeRemainingMillis,
        hasAnyMovePlayed = prev.hasAnyMovePlayed,
        canUndo = undoStack.isNotEmpty(),
        matchStats = prev.matchStats,
        brilliantMoveEvent = null,
        showBrilliantVideo = false,
        showMatchOverview = false,
      )
    }
    ensureClockRunning()
    ensureOutpostTickerRunning()
    ensureWitherTickerRunning()
  }

  fun dismissBrilliantVideo() {
    _uiState.update { it.copy(showBrilliantVideo = false) }
  }

  fun openMatchOverview() {
    if (_uiState.value.multiSnapshot.isTerminal) {
      _uiState.update { it.copy(showMatchOverview = true) }
    }
  }

  fun dismissMatchOverview() {
    _uiState.update { it.copy(showMatchOverview = false) }
  }

  fun switchViewMode(mode: BoardViewMode) {
    _uiState.update { it.copy(viewMode = mode) }
  }

  fun toggleFaceToFaceRotation() {
    _uiState.update { it.copy(isFaceToFaceRotated = !it.isFaceToFaceRotated) }
  }

  fun setBoardTheme(theme: BoardThemeOption) {
    _uiState.update { it.copy(boardTheme = theme) }
  }

  fun setSettingsMenuAnimation(anim: SettingsMenuAnimation) {
    _uiState.update { it.copy(settingsMenuAnimation = anim) }
  }

  fun togglePause() {
    val state = _uiState.value
    if (state.timeControl == TimeControlOption.CASUAL || state.multiSnapshot.isTerminal) return
    _uiState.update { it.copy(isPaused = !it.isPaused) }
    ensureClockRunning()
    ensureOutpostTickerRunning()
    ensureWitherTickerRunning()
  }

  fun setShowNewGameSheet(show: Boolean) {
    _uiState.update { it.copy(showNewGameSheet = show) }
  }

  fun startNewGame(
    gameMode: GameMode = _uiState.value.multiSnapshot.gameMode,
    arcaneMode: Boolean = _uiState.value.arcaneMode,
    timeControl: TimeControlOption = _uiState.value.timeControl,
    boardTheme: BoardThemeOption = _uiState.value.boardTheme,
    viewMode: BoardViewMode = _uiState.value.viewMode,
  ) {
    clockJob?.cancel()
    outpostJob?.cancel()
    witherTickerJob?.cancel()
    undoStack.clear()
    val effectiveArcane =
      (gameMode == GameMode.JUGGERNAUT) || (arcaneMode && gameMode != GameMode.CHECKERS)
    val fresh = MultiplayerChessEngine.initialSnapshot(gameMode, arcaneMode = effectiveArcane)
    val initialTimes =
      if (timeControl == TimeControlOption.CASUAL) emptyMap()
      else fresh.activePlayers.associateWith { timeControl.initialMillis }

    val cur = _uiState.value
    _uiState.value =
      ChessUiState(
        multiSnapshot = fresh,
        materialSummary =
          if (gameMode.isEightByEight) ChessEngine.materialSummary(fresh.board)
          else MaterialSummary(emptyList(), emptyList(), 0),
        arcaneMode = arcaneMode,
        isCustomizingBoard = (gameMode == GameMode.CUSTOM),
        customMirrorX = cur.customMirrorX,
        customSelectedSlot = null,
        selectedPlacementModelId = null,
        viewMode = viewMode,
        isFaceToFaceRotated = cur.isFaceToFaceRotated,
        boardTheme = boardTheme,
        settingsMenuAnimation = cur.settingsMenuAnimation,
        timeControl = timeControl,
        timeRemainingMillis = initialTimes,
        hasAnyMovePlayed = false,
        isPaused = false,
        canUndo = false,
        showNewGameSheet = false,
        earlyAccessEnabled = cur.earlyAccessEnabled,
        showOwnThingsStudio = cur.showOwnThingsStudio,
        studioTab = cur.studioTab,
        draftParts = cur.draftParts,
        editingModelId = cur.editingModelId,
        customModels = cur.customModels,
        draftAbility = cur.draftAbility,
        ownedAbilities = cur.ownedAbilities,
        codingFocusMode = cur.codingFocusMode,
        codingSkillDraftCode = cur.codingSkillDraftCode,
        codingMovementDraftCode = cur.codingMovementDraftCode,
        codingDraftCode = cur.codingDraftCode,
        codingTargetType = cur.codingTargetType,
        universalAdaptations = cur.universalAdaptations,
      )
    ensureOutpostTickerRunning()
  }

  // =========================================================================
  // Custom Match Board Editor (Custom GameMode)
  // =========================================================================

  fun toggleCustomMirrorX() {
    _uiState.update { it.copy(customMirrorX = !it.customMirrorX) }
  }

  fun selectPlacementModel(modelId: String?) {
    _uiState.update {
      val next = if (modelId != null && it.selectedPlacementModelId == modelId) null else modelId
      it.copy(selectedPlacementModelId = next, customSelectedSlot = null)
    }
  }

  fun dismissCustomHotbar() {
    _uiState.update { it.copy(customSelectedSlot = null) }
  }

  fun placeCustomPiece(model: CustomPieceModel, targetCell: BoardCell) {
    if (targetCell.row !in 0..7 || targetCell.col !in 0..7) return
    _uiState.update { state ->
      val snap = state.multiSnapshot
      if (snap.gameMode != GameMode.CUSTOM) return@update state
      val grid = snap.board.map { it.toMutableList() }.toMutableList()
      val meta = snap.cellMeta.toMutableMap()
      val color = MultiplayerChessEngine.autoColorForCustomRow(targetCell.row)
      val piece = com.example.chess.Piece(color = color, type = PieceType.CUSTOM, customModelId = model.id)
      grid[targetCell.row][targetCell.col] = piece
      meta.remove(targetCell)

      if (state.customMirrorX) {
        val mirrorCol = 7 - targetCell.col
        if (mirrorCol != targetCell.col) {
          val mCell = BoardCell(targetCell.row, mirrorCol)
          grid[targetCell.row][mirrorCol] = piece
          meta.remove(mCell)
        }
      }
      applyCustomBoardEdit(state, grid.map { it.toList() }, meta)
    }
  }

  fun removeCustomSlotPiece(cell: BoardCell) {
    if (cell.row !in 0..7 || cell.col !in 0..7) return
    _uiState.update { state ->
      val snap = state.multiSnapshot
      if (snap.gameMode != GameMode.CUSTOM) return@update state
      val grid = snap.board.map { it.toMutableList() }.toMutableList()
      val meta = snap.cellMeta.toMutableMap()
      grid[cell.row][cell.col] = null
      meta.remove(cell)
      applyCustomBoardEdit(state, grid.map { it.toList() }, meta).copy(customSelectedSlot = null)
    }
  }

  fun finishCustomBoardSetup() {
    undoStack.clear()
    _uiState.update { state ->
      val snap = state.multiSnapshot
      if (snap.gameMode != GameMode.CUSTOM) return@update state
      val modelsById = state.customModels.associateBy { it.id }
      val universalMovements = state.universalMovementsByPieceType()
      val clean2P = ChessEngine.snapshotFromCustomBoard(snap.board, PieceColor.WHITE, modelsById, universalMovements)
      val nextSnap =
        snap.copy(
          initialBoard = snap.board.map { it.toList() },
          turn = PieceColor.WHITE,
          inCheckColors = clean2P.inCheckColor?.let { setOf(it) } ?: emptySet(),
          snapshot2P = clean2P,
        )
      state.copy(
        multiSnapshot = nextSnap,
        materialSummary = ChessEngine.materialSummary(nextSnap.board),
        isCustomizingBoard = false,
        customSelectedSlot = null,
        selectedPlacementModelId = null,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        canUndo = false,
      )
    }
  }

  fun reopenCustomBoardSetup() {
    _uiState.update { state ->
      if (state.multiSnapshot.gameMode != GameMode.CUSTOM || state.multiSnapshot.isTerminal) {
        return@update state
      }
      state.copy(
        isCustomizingBoard = true,
        customSelectedSlot = null,
        selectedCell = null,
        legalMovesForSelection = emptyList(),
        abilityMenuCell = null,
        pendingTargeting = null,
      )
    }
  }

  private fun applyCustomBoardEdit(
    state: ChessUiState,
    updatedBoard: List<List<com.example.chess.Piece?>>,
    updatedMeta: Map<BoardCell, com.example.chess.PieceMeta>,
  ): ChessUiState {
    val snap = state.multiSnapshot
    val modelsById = state.customModels.associateBy { it.id }
    val universalMovements = state.universalMovementsByPieceType()
    val clean2P = ChessEngine.snapshotFromCustomBoard(updatedBoard, snap.turn, modelsById, universalMovements)
    val nextSnap =
      snap.copy(
        board = updatedBoard,
        initialBoard = updatedBoard.map { it.toList() },
        cellMeta = updatedMeta,
        inCheckColors = clean2P.inCheckColor?.let { setOf(it) } ?: emptySet(),
        snapshot2P = clean2P,
      )
    return state.copy(
      multiSnapshot = nextSnap,
      materialSummary = ChessEngine.materialSummary(updatedBoard),
      customSelectedSlot = null,
      movePulseId = state.movePulseId + 1L,
    )
  }

  // =========================================================================
  // Early Access & Own Things Studio
  // =========================================================================

  fun reloadStudioBundle() {
    val bundle = OwnThingsRepository.load()
    _uiState.update {
      it.copy(
        earlyAccessEnabled = bundle.earlyAccessEnabled,
        customModels = bundle.models,
        ownedAbilities = bundle.abilities,
        universalAdaptations = bundle.universalAdaptations,
      )
    }
  }

  private fun persistStudio(state: ChessUiState) {
    OwnThingsRepository.save(
      StudioBundle(
        earlyAccessEnabled = state.earlyAccessEnabled,
        models = state.customModels,
        abilities = state.ownedAbilities,
        universalAdaptations = state.universalAdaptations,
      )
    )
  }

  fun setEarlyAccessEnabled(enabled: Boolean) {
    _uiState.update {
      val updated =
        it.copy(
          earlyAccessEnabled = enabled,
          showOwnThingsStudio = if (!enabled) false else it.showOwnThingsStudio,
        )
      persistStudio(updated)
      updated
    }
  }

  fun openOwnThingsStudio(tab: StudioTab = _uiState.value.studioTab) {
    if (!_uiState.value.earlyAccessEnabled) return
    _uiState.update {
      it.copy(showNewGameSheet = false, showOwnThingsStudio = true, studioTab = tab)
    }
  }

  fun closeOwnThingsStudio() {
    _uiState.update { it.copy(showOwnThingsStudio = false) }
  }

  fun selectStudioTab(tab: StudioTab) {
    _uiState.update { it.copy(studioTab = tab) }
  }

  fun updateDraftParts(parts: List<CustomPiecePart>) {
    _uiState.update { it.copy(draftParts = parts) }
  }

  fun clearBuilderDraft() {
    _uiState.update {
      it.copy(draftParts = listOf(CustomPiecePart(name = "Body")), editingModelId = null)
    }
  }

  fun exportCustomModel(name: String) {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return
    _uiState.update { state ->
      val existingId = state.editingModelId
      val nextModels =
        if (existingId != null && state.customModels.any { it.id == existingId }) {
          state.customModels.map { m ->
            if (m.id == existingId) m.copy(name = cleanName, parts = state.draftParts) else m
          }
        } else {
          state.customModels + CustomPieceModel(name = cleanName, parts = state.draftParts)
        }
      val updated =
        state.copy(
          customModels = nextModels,
          draftParts = listOf(CustomPiecePart(name = "Body")),
          editingModelId = null,
          studioTab = StudioTab.MY_MODELS,
        )
      persistStudio(updated)
      updated
    }
  }

  fun redesignCustomModel(model: CustomPieceModel) {
    _uiState.update {
      it.copy(
        draftParts = model.parts.ifEmpty { listOf(CustomPiecePart(name = "Body")) },
        editingModelId = model.id,
        studioTab = StudioTab.BUILD_PIECE,
      )
    }
  }

  fun updateModelFunctionality(
    modelId: String,
    movement: CustomMovementProfile,
    assignedAbilityIds: List<String>,
  ) {
    _uiState.update { state ->
      val nextModels =
        state.customModels.map { m ->
          if (m.id == modelId) {
            m.copy(movement = movement, assignedAbilityIds = assignedAbilityIds.distinct().take(3))
          } else {
            m
          }
        }
      val updated = state.copy(customModels = nextModels)
      persistStudio(updated)
      updated
    }
  }

  fun deleteCustomModel(modelId: String) {
    _uiState.update { state ->
      val nextModels = state.customModels.filterNot { it.id == modelId }
      val updated =
        state.copy(
          customModels = nextModels,
          editingModelId = if (state.editingModelId == modelId) null else state.editingModelId,
        )
      persistStudio(updated)
      updated
    }
  }

  fun updateAbilityDraft(ability: CustomAbility) {
    _uiState.update { it.copy(draftAbility = ability) }
  }

  fun saveCustomAbility(ability: CustomAbility) {
    _uiState.update { state ->
      val existing = state.ownedAbilities.any { it.id == ability.id }
      val nextAbilities =
        if (existing) {
          state.ownedAbilities.map { if (it.id == ability.id) ability else it }
        } else {
          state.ownedAbilities + ability
        }
      val updated =
        state.copy(
          ownedAbilities = nextAbilities,
          draftAbility = CustomAbility(id = UUID.randomUUID().toString()),
          studioTab = StudioTab.OWNED_ABILITIES,
        )
      persistStudio(updated)
      updated
    }
  }

  fun editOwnedAbility(ability: CustomAbility) {
    _uiState.update {
      it.copy(draftAbility = ability, studioTab = StudioTab.ABILITY_BUILDER)
    }
  }

  fun deleteOwnedAbility(abilityId: String) {
    _uiState.update { state ->
      val nextAbilities = state.ownedAbilities.filterNot { it.id == abilityId }
      val nextModels =
        state.customModels.map { m ->
          m.copy(assignedAbilityIds = m.assignedAbilityIds.filterNot { it == abilityId })
        }
      val updated = state.copy(ownedAbilities = nextAbilities, customModels = nextModels)
      persistStudio(updated)
      updated
    }
  }

  // =========================================================================
  // Coding Studio & Universal Adaptations
  // =========================================================================

  fun selectCodingFocusMode(mode: CodingFocusMode) {
    _uiState.update { state ->
      val nextDraft =
        if (mode == CodingFocusMode.SKILL) state.codingSkillDraftCode
        else state.codingMovementDraftCode
      state.copy(
        codingFocusMode = mode,
        codingDraftCode = nextDraft,
      )
    }
  }

  fun updateCodingDraft(code: String) {
    _uiState.update { state ->
      state.copy(
        codingDraftCode = code,
        codingSkillDraftCode = if (state.codingFocusMode == CodingFocusMode.SKILL) code else state.codingSkillDraftCode,
        codingMovementDraftCode = if (state.codingFocusMode == CodingFocusMode.MOVEMENT) code else state.codingMovementDraftCode,
      )
    }
  }

  fun selectCodingTargetType(target: AdaptationTargetType) {
    _uiState.update { it.copy(codingTargetType = target) }
  }

  fun saveUniversalAdaptation(code: String, target: AdaptationTargetType) {
    val compiled = ChessCodeCompiler.compile(code)
    if (!compiled.isValid) return
    val effectiveTarget = compiled.targetTypeHint ?: target
    _uiState.update { state ->
      val effectiveFocus = compiled.focusModeHint ?: state.codingFocusMode
      val existingIdx =
        state.universalAdaptations.indexOfFirst {
          it.name.equals(compiled.name, ignoreCase = true) && it.targetType == effectiveTarget
        }
      val nextList =
        if (existingIdx >= 0) {
          state.universalAdaptations.mapIndexed { idx, item ->
            if (idx == existingIdx) {
              item.copy(
                name = compiled.name,
                code = code,
                enabled = true,
                targetType = effectiveTarget,
                focusMode = effectiveFocus,
              )
            } else item
          }
        } else {
          state.universalAdaptations + UniversalCodeAdaptation(
            name = compiled.name,
            code = code,
            targetType = effectiveTarget,
            enabled = true,
            focusMode = effectiveFocus,
          )
        }

      val updated =
        state.copy(
          codingFocusMode = effectiveFocus,
          codingSkillDraftCode = if (effectiveFocus == CodingFocusMode.SKILL) code else state.codingSkillDraftCode,
          codingMovementDraftCode = if (effectiveFocus == CodingFocusMode.MOVEMENT) code else state.codingMovementDraftCode,
          codingDraftCode = code,
          codingTargetType = effectiveTarget,
          universalAdaptations = nextList,
        )
      persistStudio(updated)
      updated
    }
  }

  fun toggleUniversalAdaptation(adaptationId: String) {
    _uiState.update { state ->
      val nextList =
        state.universalAdaptations.map { item ->
          if (item.id == adaptationId) item.copy(enabled = !item.enabled) else item
        }
      val updated = state.copy(universalAdaptations = nextList)
      persistStudio(updated)
      updated
    }
  }

  fun deleteUniversalAdaptation(adaptationId: String) {
    _uiState.update { state ->
      val nextList = state.universalAdaptations.filterNot { it.id == adaptationId }
      val updated = state.copy(universalAdaptations = nextList)
      persistStudio(updated)
      updated
    }
  }

  fun loadUniversalAdaptationIntoEditor(adaptation: UniversalCodeAdaptation) {
    _uiState.update { state ->
      val mode = adaptation.focusMode
      state.copy(
        codingFocusMode = mode,
        codingSkillDraftCode = if (mode == CodingFocusMode.SKILL) adaptation.code else state.codingSkillDraftCode,
        codingMovementDraftCode = if (mode == CodingFocusMode.MOVEMENT) adaptation.code else state.codingMovementDraftCode,
        codingDraftCode = adaptation.code,
        codingTargetType = adaptation.targetType,
        studioTab = StudioTab.ABILITY_BUILDER,
      )
    }
  }

  fun applyCodingToCustomModel(modelId: String, code: String) {
    val compiled = ChessCodeCompiler.compile(code)
    if (!compiled.isValid) return
    _uiState.update { state ->
      val hasSkill = compiled.ability.timelineClips.any { it.category == TimelineCategory.SKILL }
      val nextOwned =
        if (hasSkill) {
          val existing = state.ownedAbilities.any { it.id == compiled.ability.id }
          if (existing) state.ownedAbilities.map { if (it.id == compiled.ability.id) compiled.ability else it }
          else state.ownedAbilities + compiled.ability
        } else {
          state.ownedAbilities
        }
      val nextModels =
        state.customModels.map { m ->
          if (m.id == modelId) {
            val nextMv = if (compiled.hasMovementOverride) compiled.movement else m.movement
            val nextIds =
              if (hasSkill) (listOf(compiled.ability.id) + m.assignedAbilityIds).distinct().take(3)
              else m.assignedAbilityIds
            m.copy(movement = nextMv, assignedAbilityIds = nextIds)
          } else {
            m
          }
        }
      val updated =
        state.copy(
          codingDraftCode = code,
          ownedAbilities = nextOwned,
          customModels = nextModels,
        )
      persistStudio(updated)
      updated
    }
  }

  private fun ensureClockRunning() {
    clockJob?.cancel()
    val state = _uiState.value
    if (
      state.timeControl == TimeControlOption.CASUAL ||
        state.isPaused ||
        state.multiSnapshot.isTerminal ||
        !state.hasAnyMovePlayed
    ) {
      return
    }

    clockJob =
      viewModelScope.launch {
        var lastTick = System.currentTimeMillis()
        while (true) {
          delay(100L)
          val now = System.currentTimeMillis()
          val elapsed = (now - lastTick).coerceAtLeast(0L)
          lastTick = now

          val current = _uiState.value
          val snap = current.multiSnapshot
          if (current.isPaused || snap.isTerminal) break

          val activeColor = snap.turn
          val curTime = current.timeRemainingMillis[activeColor] ?: current.timeControl.initialMillis
          val remaining = (curTime - elapsed).coerceAtLeast(0L)
          val nextTimes = current.timeRemainingMillis.toMutableMap().apply { put(activeColor, remaining) }

          if (remaining == 0L) {
            if (snap.gameMode.isEightByEight) {
              val winner = activeColor.opposite
              _uiState.update {
                it.copy(
                  timeRemainingMillis = nextTimes,
                  multiSnapshot =
                    snap.copy(
                      winner = winner,
                      snapshot2P = snap.snapshot2P?.copy(result = GameResult.Timeout(winner)),
                    ),
                  matchStats = it.matchStats.copy(matchEndTimeMs = System.currentTimeMillis()),
                  showMatchOverview = true,
                )
              }
              break
            } else {
              val nextEliminated = snap.eliminatedPlayers + activeColor
              val survivors = snap.activePlayers.filter { it !in nextEliminated }
              val winner = if (survivors.size == 1) survivors.first() else null
              val nextTurn =
                if (winner != null) activeColor
                else {
                  val idx = snap.activePlayers.indexOf(activeColor)
                  var chosen = activeColor
                  for (step in 1..snap.activePlayers.size) {
                    val cand = snap.activePlayers[(idx + step) % snap.activePlayers.size]
                    if (cand !in nextEliminated) {
                      chosen = cand
                      break
                    }
                  }
                  chosen
                }
              _uiState.update {
                it.copy(
                  timeRemainingMillis = nextTimes,
                  multiSnapshot =
                    snap.copy(
                      eliminatedPlayers = nextEliminated,
                      turn = nextTurn,
                      winner = winner,
                    ),
                  matchStats =
                    if (winner != null) it.matchStats.copy(matchEndTimeMs = System.currentTimeMillis())
                    else it.matchStats,
                  showMatchOverview = if (winner != null) true else it.showMatchOverview,
                )
              }
              if (winner != null) break
            }
          } else {
            _uiState.update { it.copy(timeRemainingMillis = nextTimes) }
          }
        }
      }
  }

  private fun ensureOutpostTickerRunning() {
    outpostJob?.cancel()
  }

  private fun ensureWitherTickerRunning() {
    witherTickerJob?.cancel()
    val snap = _uiState.value.multiSnapshot
    if (snap.witheredUntilMs.isEmpty() || snap.isTerminal) return
    witherTickerJob =
      viewModelScope.launch {
        while (true) {
          val cur = _uiState.value.multiSnapshot
          if (cur.witheredUntilMs.isEmpty() || cur.isTerminal) break
          val now = System.currentTimeMillis()
          val pruned = JuggernautEngine.pruneExpiredWithered(cur, now)
          if (pruned !== cur) {
            _uiState.update { it.copy(multiSnapshot = pruned) }
          }
          if (pruned.witheredUntilMs.isEmpty()) break
          delay(120L)
        }
      }
  }

  override fun onCleared() {
    super.onCleared()
    clockJob?.cancel()
    outpostJob?.cancel()
    witherTickerJob?.cancel()
  }
}
