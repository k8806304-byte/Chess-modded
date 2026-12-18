package com.example.chess

import com.example.studio.AbilityCondition
import com.example.studio.AbilityTargetingRules
import com.example.studio.CustomAbility
import com.example.studio.CustomMovementProfile
import com.example.studio.CustomPieceModel
import com.example.studio.TimelineCategory
import com.example.studio.TimelineSkillKind
import kotlin.math.hypot
import kotlin.random.Random

enum class MedievalMoveKind {
  STANDARD,
  BOARD_CARRIAGE,
  UNLOAD_CARRIAGE,
  REVIVE_ALLY,
}

data class MultiMove(
  val from: BoardCell,
  val to: BoardCell,
  val piece: Piece,
  val capturedPiece: Piece? = null,
  val promotion: PieceType? = null,
  val chessMove2P: ChessMove? = null,
  val moveKind: MedievalMoveKind = MedievalMoveKind.STANDARD,
  val reviveTargetCell: BoardCell? = null,
  val cargoIndex: Int? = null,
)

data class DeadPawnRecord(
  val deathCell: BoardCell,
  val prevCell: BoardCell? = null,
)

data class PendingBombardment(
  val id: Long,
  val owner: PieceColor,
  val targetCells: Set<BoardCell>,
  val turnsRemaining: Int,
)

data class SplitBoardHazard(
  val rows: Set<Int>,
  val turnsRemaining: Int,
)

data class SplitVfxEvent(
  val id: Long,
  val rows: Set<Int>,
)

data class FireballVfxEvent(
  val id: Long,
  val fromCell: BoardCell?,
  val targetCells: List<BoardCell>,
)

data class ClearanceVfxEvent(
  val id: Long,
  val path: List<BoardCell>,
)

data class TrampleVfxEvent(
  val id: Long,
  val path: List<BoardCell>,
  val killedCells: List<BoardCell>,
)

data class SnipeVfxEvent(
  val id: Long,
  val fromCell: BoardCell,
  val targetCells: List<BoardCell>,
)

data class RailgunVfxEvent(
  val id: Long,
  val fromCell: BoardCell,
  val rayCells: List<BoardCell>,
)

data class CustomSkillVfxEvent(
  val id: Long,
  val fromCell: BoardCell,
  val hitCells: List<BoardCell>,
  val ability: CustomAbility,
  val endCell: BoardCell = fromCell,
)

data class ArcherArrowVfxEvent(
  val id: Long,
  val fromCell: BoardCell,
  val toCell: BoardCell,
)

data class RogueAnnihilateVfxEvent(
  val id: Long,
  val fromCell: BoardCell,
  val toCell: BoardCell,
  val wakeCells: List<BoardCell>,
)

data class RogueTakeoverVfxEvent(
  val id: Long,
  val droppedCells: List<BoardCell>,
)

data class RogueHurlVfxEvent(
  val id: Long,
  val spawnEdgeCell: BoardCell,
  val targetCell: BoardCell,
  val hurledPiece: Piece,
)

data class MultiSnapshot(
  val gameMode: GameMode,
  val arcaneMode: Boolean = false,
  val gridSizeRows: Int,
  val gridCols: Int = gridSizeRows,
  val board: List<List<Piece?>>,
  val initialBoard: List<List<Piece?>> = board,
  val cellMeta: Map<BoardCell, PieceMeta>,
  val turn: PieceColor,
  val turnCount: Int = 0,
  val activePlayers: List<PieceColor>,
  val eliminatedPlayers: Set<PieceColor>,
  val inCheckColors: Set<PieceColor>,
  val lastMoveFrom: BoardCell?,
  val lastMoveTo: BoardCell?,
  val winner: PieceColor?,
  val isDraw: Boolean,
  val snapshot2P: ChessSnapshot?,
  val killsByColor: Map<PieceColor, Int>,
  val abilitiesUsedThisTurn: Int = 0,
  val bonusAbilitiesThisTurn: Int = 0,
  val summonedThisTurn: Boolean = false,
  val pendingBombardments: List<PendingBombardment> = emptyList(),
  val splitHazard: SplitBoardHazard? = null,
  val deadPawnRecords: Map<PieceColor, List<DeadPawnRecord>> = emptyMap(),
  val halfBarrierCols: Set<Int> = emptySet(),
  val medievalMovesRemaining: Int = 0,
  val fallenPieces: Map<BoardCell, Piece> = emptyMap(),
  val resourceOutposts: List<ResourceOutpost> = emptyList(),
  val resourceDropoffs: Map<PieceColor, Set<BoardCell>> = emptyMap(),
  val medievalResourcesTenths: Map<PieceColor, Int> = emptyMap(),
  val forcedJumpCell: BoardCell? = null,
  val rogueColors: Set<PieceColor> = emptySet(),
  val vanishedAlliesByColor: Map<PieceColor, List<PieceType>> = emptyMap(),
  val lastSplitVfx: SplitVfxEvent? = null,
  val lastFireballVfx: FireballVfxEvent? = null,
  val lastClearanceVfx: ClearanceVfxEvent? = null,
  val lastTrampleVfx: TrampleVfxEvent? = null,
  val lastSnipeVfx: SnipeVfxEvent? = null,
  val lastRailgunVfx: RailgunVfxEvent? = null,
  val lastCustomSkillVfx: CustomSkillVfxEvent? = null,
  val lastArcherArrowVfx: ArcherArrowVfxEvent? = null,
  val lastRogueAnnihilateVfx: RogueAnnihilateVfxEvent? = null,
  val lastRogueTakeoverVfx: RogueTakeoverVfxEvent? = null,
  val lastRogueHurlVfx: RogueHurlVfxEvent? = null,
  val vfxSeq: Long = 0L,
) {
  val maxAbilitiesPerTurn: Int
    get() = if (arcaneMode && gameMode != GameMode.MEDIEVAL && gameMode != GameMode.CHECKERS) 2 + bonusAbilitiesThisTurn else 0

  val abilityUsedThisTurn: Boolean
    get() = abilitiesUsedThisTurn >= maxAbilitiesPerTurn

  val isTerminal: Boolean
    get() = winner != null || isDraw || (snapshot2P?.result?.isTerminal == true)

  fun cooldownsAt(cell: BoardCell): AbilityCooldownState =
    cellMeta[cell]?.cooldowns ?: AbilityCooldownState()
}

object MultiplayerChessEngine {

  private const val HEX_ROWS = 12
  private const val FOUR_P_SIZE = 12

  /** Detects the horizontal center line between rows 0..3 (Black) and rows 4..7 (White). */
  fun autoColorForCustomRow(row: Int): PieceColor =
    if (row < 4) PieceColor.BLACK else PieceColor.WHITE

  fun initialSnapshot(gameMode: GameMode, arcaneMode: Boolean = false): MultiSnapshot {
    return when (gameMode) {
      GameMode.DUEL_2P,
      GameMode.CUSTOM -> {
        val s2 = ChessEngine.initialSnapshot()
        MultiSnapshot(
          gameMode = gameMode,
          arcaneMode = arcaneMode,
          gridSizeRows = 8,
          board = s2.board,
          initialBoard = s2.board,
          cellMeta = emptyMap(),
          turn = PieceColor.WHITE,
          turnCount = 0,
          activePlayers = listOf(PieceColor.WHITE, PieceColor.BLACK),
          eliminatedPlayers = emptySet(),
          inCheckColors = emptySet(),
          lastMoveFrom = null,
          lastMoveTo = null,
          winner = null,
          isDraw = false,
          snapshot2P = s2,
          killsByColor = mapOf(PieceColor.WHITE to 0, PieceColor.BLACK to 0),
        )
      }

      GameMode.DUEL_3P -> initial3PHexSnapshot(arcaneMode)
      GameMode.DUEL_4P -> initial4PSquareSnapshot(arcaneMode)
      GameMode.MEDIEVAL -> MedievalCheckersEngine.initialMedievalSnapshot()
      GameMode.CHECKERS -> MedievalCheckersEngine.initialCheckersSnapshot()
    }
  }

  private fun initial3PHexSnapshot(arcaneMode: Boolean): MultiSnapshot {
    val grid = List(HEX_ROWS) { row -> MutableList<Piece?>(hexRowSize(row)) { null } }
    val backRank = listOf(
      PieceType.ROOK,
      PieceType.KNIGHT,
      PieceType.BISHOP,
      PieceType.QUEEN,
      PieceType.KING,
      PieceType.BISHOP,
      PieceType.KNIGHT,
      PieceType.ROOK,
    )

    val blueCells = mutableListOf<Pair<BoardCell, PieceType>>()
    // Bottom edge r = +5 (row = 11): 8 hexes (q = -6..1)
    backRank.forEachIndexed { idx, type ->
      axialToCell(-6 + idx, 5)?.let { blueCells.add(it to type) }
    }
    // Second rank r = +4 (row = 10): 9 hexes (q = -6..2)
    for (q in -6..2) {
      axialToCell(q, 4)?.let { blueCells.add(it to PieceType.PAWN) }
    }

    for ((blueCell, type) in blueCells) {
      grid[blueCell.row][blueCell.col] = Piece(PieceColor.BLUE, type)
      val greenCell = rotateHexClockwise(blueCell)
      grid[greenCell.row][greenCell.col] = Piece(PieceColor.GREEN, type)
      val redCell = rotateHexClockwise(greenCell)
      grid[redCell.row][redCell.col] = Piece(PieceColor.RED, type)
    }

    val players = listOf(PieceColor.BLUE, PieceColor.GREEN, PieceColor.RED)
    val board = grid.map { it.toList() }
    return MultiSnapshot(
      gameMode = GameMode.DUEL_3P,
      arcaneMode = arcaneMode,
      gridSizeRows = HEX_ROWS,
      board = board,
      initialBoard = board,
      cellMeta = emptyMap(),
      turn = PieceColor.BLUE,
      turnCount = 0,
      activePlayers = players,
      eliminatedPlayers = emptySet(),
      inCheckColors = emptySet(),
      lastMoveFrom = null,
      lastMoveTo = null,
      winner = null,
      isDraw = false,
      snapshot2P = null,
      killsByColor = players.associateWith { 0 },
    )
  }

  private fun initial4PSquareSnapshot(arcaneMode: Boolean): MultiSnapshot {
    val grid = List(FOUR_P_SIZE) { MutableList<Piece?>(FOUR_P_SIZE) { null } }
    val backRank = listOf(
      PieceType.ROOK,
      PieceType.KNIGHT,
      PieceType.BISHOP,
      PieceType.QUEEN,
      PieceType.KING,
      PieceType.BISHOP,
      PieceType.KNIGHT,
      PieceType.ROOK,
    )

    for (i in 0..7) {
      val type = backRank[i]
      grid[11][2 + i] = Piece(PieceColor.BLUE, type)
      grid[10][2 + i] = Piece(PieceColor.BLUE, PieceType.PAWN)

      grid[2 + i][0] = Piece(PieceColor.GREEN, type)
      grid[2 + i][1] = Piece(PieceColor.GREEN, PieceType.PAWN)

      grid[0][9 - i] = Piece(PieceColor.RED, type)
      grid[1][9 - i] = Piece(PieceColor.RED, PieceType.PAWN)

      grid[9 - i][11] = Piece(PieceColor.SKY_BLUE, type)
      grid[9 - i][10] = Piece(PieceColor.SKY_BLUE, PieceType.PAWN)
    }

    val players = listOf(PieceColor.BLUE, PieceColor.GREEN, PieceColor.RED, PieceColor.SKY_BLUE)
    val board = grid.map { it.toList() }
    return MultiSnapshot(
      gameMode = GameMode.DUEL_4P,
      arcaneMode = arcaneMode,
      gridSizeRows = FOUR_P_SIZE,
      board = board,
      initialBoard = board,
      cellMeta = emptyMap(),
      turn = PieceColor.BLUE,
      turnCount = 0,
      activePlayers = players,
      eliminatedPlayers = emptySet(),
      inCheckColors = emptySet(),
      lastMoveFrom = null,
      lastMoveTo = null,
      winner = null,
      isDraw = false,
      snapshot2P = null,
      killsByColor = players.associateWith { 0 },
    )
  }

  fun legalMovesFrom(
    state: MultiSnapshot,
    cell: BoardCell,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): List<MultiMove> {
    if (state.isTerminal) return emptyList()
    if ((state.cellMeta[cell]?.frozenTurns ?: 0) > 0) return emptyList()
    if (state.gameMode == GameMode.MEDIEVAL) {
      return MedievalCheckersEngine.legalMovesMedieval(state, cell, universalMovements)
    }
    if (state.gameMode == GameMode.CHECKERS) {
      return MedievalCheckersEngine.legalMovesCheckers(state, cell)
    }
    val pieceAtCell = state.board.getOrNull(cell.row)?.getOrNull(cell.col)
    val isRogueArmoredKing =
      pieceAtCell?.type == PieceType.KING &&
        pieceAtCell.color in state.rogueColors &&
        (state.cellMeta[cell]?.hp ?: 1) > 1
    if (state.gameMode.isEightByEight) {
      val s2 = state.snapshot2P ?: return emptyList()
      val sq = Square(cell.row, cell.col)
      return ChessEngine.legalMovesFrom(
        state = s2,
        square = sq,
        blockedHalfCols = state.halfBarrierCols,
        customModels = customModels,
        ignoreKingCheckSafety = isRogueArmoredKing,
        universalMovements = universalMovements,
      ).map { m ->
        MultiMove(
          from = BoardCell(m.from.row, m.from.col),
          to = BoardCell(m.to.row, m.to.col),
          piece = m.piece,
          capturedPiece = m.capturedPiece,
          promotion = m.promotion,
          chessMove2P = m,
        )
      }
    }

    val piece = pieceAtCell ?: return emptyList()
    if (piece.color != state.turn || piece.type == PieceType.BARRICADE) return emptyList()

    val pseudo =
      if (state.gameMode == GameMode.DUEL_3P) pseudoMoves3P(state.board, cell, piece, state.halfBarrierCols, universalMovements)
      else pseudoMoves4P(state.board, cell, piece, state.halfBarrierCols, universalMovements)

    if (isRogueArmoredKing) return pseudo

    return pseudo.filter { move ->
      val nextBoard = applyBoardMoveSimple(state.board, move)
      !isKingInCheckMulti(
        state.gameMode,
        nextBoard,
        piece.color,
        state.activePlayers,
        state.eliminatedPlayers,
        state.halfBarrierCols,
      )
    }
  }

  fun applyMove(
    state: MultiSnapshot,
    move: MultiMove,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): MultiSnapshot {
    if (state.isTerminal) return state
    if (state.gameMode == GameMode.MEDIEVAL) {
      return MedievalCheckersEngine.applyMedievalMove(state, move)
    }
    if (state.gameMode == GameMode.CHECKERS) {
      return MedievalCheckersEngine.applyCheckersMove(state, move)
    }

    val targetPiece = state.board.getOrNull(move.to.row)?.getOrNull(move.to.col)
    val targetMeta = state.cellMeta[move.to] ?: PieceMeta()

    // 1. Check Durable / Fortitude Second Life Target
    if (targetPiece != null && targetMeta.secondLife) {
      val nextMeta = state.cellMeta.toMutableMap()
      nextMeta[move.to] = targetMeta.copy(secondLife = false)
      return advanceTurnAfterNonFatalStrike(state, nextMeta)
    }
    if (targetPiece != null && targetMeta.hp > 1) {
      val nextMeta = state.cellMeta.toMutableMap()
      nextMeta[move.to] = targetMeta.copy(hp = targetMeta.hp - 1)
      return advanceTurnAfterNonFatalStrike(state, nextMeta)
    }

    // 2. Check Horse Rider Passive on Death
    if (targetPiece != null && targetPiece.type == PieceType.HORSE && targetMeta.hasRider) {
      val grid = state.board.map { it.toMutableList() }.toMutableList()
      // Horse dies and drops a friendly Pawn in its place of death; attacker remains at origin
      grid[move.to.row][move.to.col] = Piece(targetPiece.color, PieceType.PAWN)
      val nextMeta = state.cellMeta.toMutableMap()
      nextMeta.remove(move.to)
      val nextKills = state.killsByColor.toMutableMap().apply {
        put(state.turn, (get(state.turn) ?: 0) + 1)
      }
      return advanceTurnAfterBoardOverride(
        state = state,
        updatedBoard = grid.map { it.toList() },
        updatedMeta = nextMeta,
        updatedKills = nextKills,
      )
    }

    // 3. Standard Capture / Move
    val nextDeadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    val epCapturedCell =
      if (move.chessMove2P?.isEnPassant == true) BoardCell(move.from.row, move.to.col) else null
    val capturedPawnColor: PieceColor? =
      when {
        epCapturedCell != null -> state.board[epCapturedCell.row][epCapturedCell.col]?.takeIf { it.type == PieceType.PAWN }?.color
        targetPiece?.type == PieceType.PAWN -> targetPiece.color
        else -> null
      }
    val capturedCell = epCapturedCell ?: move.to
    if (capturedPawnColor != null) {
      val prevSpot = state.cellMeta[capturedCell]?.prevSpot
      val list = nextDeadPawns.getOrPut(capturedPawnColor) { mutableListOf() }
      list.add(DeadPawnRecord(deathCell = capturedCell, prevCell = prevSpot))
    }

    val isRealKill = (targetPiece != null && targetPiece.type != PieceType.BARRICADE) || epCapturedCell != null
    val nextKills =
      if (isRealKill) {
        state.killsByColor.toMutableMap().apply {
          put(state.turn, (get(state.turn) ?: 0) + 1)
        }
      } else {
        state.killsByColor
      }

    // Transfer mover's PieceMeta from origin to destination & track Pawn's last spot
    val moverMeta = state.cellMeta[move.from]
    val transferredMeta = state.cellMeta.toMutableMap().apply {
      remove(move.from)
      remove(move.to)
      if (epCapturedCell != null) remove(epCapturedCell)
      if (move.piece.type == PieceType.PAWN && move.promotion == null) {
        val base = moverMeta ?: PieceMeta()
        put(move.to, base.copy(isRewritten = false, prevSpot = move.from))
      } else if (move.promotion != null && moverMeta != null) {
        put(
          move.to,
          moverMeta.copy(
            isRewritten = false,
            prevSpot = null,
            cooldowns = AbilityCooldownState(),
            castCooldownKeysThisTurn = emptySet(),
          ),
        )
      } else if (moverMeta != null) {
        put(move.to, moverMeta.copy(isRewritten = false))
      }
      // Also transfer castling Rook's PieceMeta so its cooldowns and buffs stay attached
      if (move.chessMove2P?.isCastleKingSide == true) {
        val rookFrom = BoardCell(move.from.row, 7)
        val rookTo = BoardCell(move.from.row, 5)
        remove(rookFrom)?.let { put(rookTo, it) }
      } else if (move.chessMove2P?.isCastleQueenSide == true) {
        val rookFrom = BoardCell(move.from.row, 0)
        val rookTo = BoardCell(move.from.row, 3)
        remove(rookFrom)?.let { put(rookTo, it) }
      }
    }

    if (state.gameMode.isEightByEight) {
      val s2 = state.snapshot2P ?: return state
      val chessMove = move.chessMove2P ?: return state
      val nextS2 = ChessEngine.applyMove(s2, chessMove, state.halfBarrierCols, customModels, universalMovements)
      val horseTicked = tickHorseRegenForMover(transferredMeta, nextS2.board, state.turn)
      val cooledMeta = tickCooldownsForMover(horseTicked, nextS2.board, state.turn)
      val raw =
        state.copy(
          board = nextS2.board,
          cellMeta = cooledMeta,
          turn = nextS2.turn,
          inCheckColors = nextS2.inCheckColor?.let { setOf(it) } ?: emptySet(),
          lastMoveFrom = move.from,
          lastMoveTo = move.to,
          snapshot2P = nextS2,
          killsByColor = nextKills,
          deadPawnRecords = nextDeadPawns.mapValues { it.value.toList() },
          abilitiesUsedThisTurn = 0,
          bonusAbilitiesThisTurn = 0,
          summonedThisTurn = false,
        )
      val resolved = applyArcaneTurnResolution(raw, state, move.piece, move.to, customModels = customModels)
      val defender = resolved.turn
      val defenderKingCell = findKing(resolved.board, defender)
      val defenderRogueProtected =
        defender in resolved.rogueColors &&
          defenderKingCell != null &&
          (resolved.cellMeta[defenderKingCell]?.hp ?: 1) > 1
      val effectiveSnapshot2P =
        if (defenderRogueProtected && resolved.snapshot2P?.result?.isTerminal == true) {
          resolved.snapshot2P.copy(result = GameResult.Ongoing)
        } else {
          resolved.snapshot2P
        }
      val winner =
        if (defenderRogueProtected) {
          null
        } else {
          when (val res = effectiveSnapshot2P?.result) {
            is GameResult.Checkmate -> res.winner
            is GameResult.Timeout -> res.winner
            is GameResult.Resignation -> res.winner
            else -> resolved.winner
          }
        }
      val isDraw = !defenderRogueProtected && effectiveSnapshot2P?.result?.isTerminal == true && winner == null
      return resolved.copy(snapshot2P = effectiveSnapshot2P, winner = winner, isDraw = isDraw)
    }

    var nextBoard = applyBoardMoveSimple(state.board, move)
    val nextEliminated = state.eliminatedPlayers.toMutableSet()

    for (p in state.activePlayers) {
      if (p == state.turn || p in nextEliminated) continue
      if (findKing(nextBoard, p) == null) {
        nextEliminated.add(p)
        nextBoard = clearColorPieces(nextBoard, p)
      }
    }

    for (p in state.activePlayers) {
      if (p == state.turn || p in nextEliminated) continue
      val pKingCell = findKing(nextBoard, p)
      val pRogueProtected =
        p in state.rogueColors && pKingCell != null && (transferredMeta[pKingCell]?.hp ?: 1) > 1
      if (pRogueProtected) continue
      if (!hasAnyLegalMove(state.gameMode, nextBoard, p, state.activePlayers, nextEliminated, state.halfBarrierCols)) {
        val inChk = isKingInCheckMulti(state.gameMode, nextBoard, p, state.activePlayers, nextEliminated, state.halfBarrierCols)
        if (inChk) {
          nextEliminated.add(p)
          nextBoard = clearColorPieces(nextBoard, p)
        }
      }
    }

    val survivors = state.activePlayers.filter { it !in nextEliminated }
    val winner = if (survivors.size == 1) survivors.first() else null
    val nextTurn =
      if (winner != null) state.turn
      else findNextActivePlayer(state.activePlayers, nextEliminated, state.turn)

    val inCheckSet =
      survivors.filter {
        isKingInCheckMulti(state.gameMode, nextBoard, it, state.activePlayers, nextEliminated, state.halfBarrierCols)
      }.toSet()

    val horseTicked = tickHorseRegenForMover(transferredMeta, nextBoard, state.turn)
    val cooledMeta = tickCooldownsForMover(horseTicked, nextBoard, state.turn)

    val raw =
      state.copy(
        board = nextBoard,
        cellMeta = cooledMeta,
        turn = nextTurn,
        eliminatedPlayers = nextEliminated,
        inCheckColors = inCheckSet,
        lastMoveFrom = move.from,
        lastMoveTo = move.to,
        winner = winner,
        killsByColor = nextKills,
        deadPawnRecords = nextDeadPawns.mapValues { it.value.toList() },
        abilitiesUsedThisTurn = 0,
        bonusAbilitiesThisTurn = 0,
        summonedThisTurn = false,
      )
    return applyArcaneTurnResolution(raw, state, move.piece, move.to)
  }

  private fun advanceTurnAfterNonFatalStrike(
    state: MultiSnapshot,
    nextMeta: Map<BoardCell, PieceMeta>,
  ): MultiSnapshot {
    return advanceTurnAfterBoardOverride(
      state = state,
      updatedBoard = state.board,
      updatedMeta = nextMeta,
      updatedKills = state.killsByColor,
    )
  }

  private fun advanceTurnAfterBoardOverride(
    state: MultiSnapshot,
    updatedBoard: List<List<Piece?>>,
    updatedMeta: Map<BoardCell, PieceMeta>,
    updatedKills: Map<PieceColor, Int>,
  ): MultiSnapshot {
    val horseTicked = tickHorseRegenForMover(updatedMeta, updatedBoard, state.turn)
    val cooledMeta = tickCooldownsForMover(horseTicked, updatedBoard, state.turn)

    if (state.gameMode.isEightByEight) {
      val s2 = state.snapshot2P ?: return state
      val nextTurn = state.turn.opposite
      val inChk = ChessEngine.isKingInCheck(updatedBoard, nextTurn, state.halfBarrierCols)
      val nextS2 =
        s2.copy(
          board = updatedBoard,
          turn = nextTurn,
          enPassantTarget = null,
          inCheckColor = if (inChk) nextTurn else null,
        )
      val raw =
        state.copy(
          board = updatedBoard,
          cellMeta = cooledMeta,
          turn = nextTurn,
          inCheckColors = if (inChk) setOf(nextTurn) else emptySet(),
          snapshot2P = nextS2,
          killsByColor = updatedKills,
          abilitiesUsedThisTurn = 0,
          bonusAbilitiesThisTurn = 0,
          summonedThisTurn = false,
        )
      return applyArcaneTurnResolution(raw, state, movedPiece = null, moveTo = null)
    }

    val nextTurn = findNextActivePlayer(state.activePlayers, state.eliminatedPlayers, state.turn)
    val inCheckSet =
      state.activePlayers
        .filter { it !in state.eliminatedPlayers }
        .filter { isKingInCheckMulti(state.gameMode, updatedBoard, it, state.activePlayers, state.eliminatedPlayers, state.halfBarrierCols) }
        .toSet()

    val raw =
      state.copy(
        board = updatedBoard,
        cellMeta = cooledMeta,
        turn = nextTurn,
        inCheckColors = inCheckSet,
        killsByColor = updatedKills,
        abilitiesUsedThisTurn = 0,
        bonusAbilitiesThisTurn = 0,
        summonedThisTurn = false,
      )
    return applyArcaneTurnResolution(raw, state, movedPiece = null, moveTo = null)
  }

  private fun applyArcaneTurnResolution(
    resolved: MultiSnapshot,
    prevState: MultiSnapshot,
    movedPiece: Piece?,
    moveTo: BoardCell?,
    random: Random = Random.Default,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
  ): MultiSnapshot {
    if (!resolved.arcaneMode) {
      return resolved.copy(turnCount = prevState.turnCount + 1)
    }

    val grid = resolved.board.map { it.toMutableList() }.toMutableList()
    val meta = resolved.cellMeta.toMutableMap()
    val kills = resolved.killsByColor.toMutableMap()
    val deadPawns = resolved.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    var vfxSeq = resolved.vfxSeq
    var fireballVfx = resolved.lastFireballVfx

    // 1. Units entering active Split Chess rows die immediately (except Kings; Fortitude absorbs)
    val activeSplit = prevState.splitHazard
    if (activeSplit != null && moveTo != null && moveTo.row in activeSplit.rows && movedPiece?.type != PieceType.KING) {
      applyLethalHitOnCell(
        cell = moveTo,
        grid = grid,
        meta = meta,
        kills = kills,
        attackerColor = movedPiece?.color?.opposite ?: resolved.turn,
        deadPawns = deadPawns,
        countFriendlyKillAsZero = true,
      )
    }

    // 2. Tick Split Board Hazard -> heals/regens cleanly after duration
    val nextSplitHazard =
      activeSplit?.let { hazard ->
        val rem = hazard.turnsRemaining - 1
        if (rem <= 0) null else hazard.copy(turnsRemaining = rem)
      }

    // 3. Tick Pending Bombardments -> detonate fireballs on second turn
    val remainingBombs = mutableListOf<PendingBombardment>()
    for (bomb in resolved.pendingBombardments) {
      val rem = bomb.turnsRemaining - 1
      if (rem <= 0) {
        val kingCell = findKing(grid.map { it.toList() }, bomb.owner)
        vfxSeq += 1L
        fireballVfx = FireballVfxEvent(vfxSeq, kingCell, bomb.targetCells.toList())
        for (c in bomb.targetCells) {
          val occ = grid.getOrNull(c.row)?.getOrNull(c.col)
          if (occ != null && occ.color != bomb.owner && occ.type != PieceType.KING) {
            applyLethalHitOnCell(c, grid, meta, kills, bomb.owner, deadPawns)
          }
        }
      } else {
        remainingBombs.add(bomb.copy(turnsRemaining = rem))
      }
    }

    // 4. Every 5th turn, 2-3 dead original pieces regen back at their original spots until their own king dies.
    // Never spawn duplicates while existing pieces of that type are still alive on the board.
    val nextTurnCount = prevState.turnCount + 1
    if (nextTurnCount % 5 == 0 && resolved.initialBoard.isNotEmpty()) {
      for (color in resolved.activePlayers) {
        if (color in resolved.eliminatedPlayers) continue
        if (findKing(grid.map { it.toList() }, color) == null) continue

        val initialCounts = mutableMapOf<PieceType, Int>()
        val currentCounts = mutableMapOf<PieceType, Int>()
        for (r in resolved.initialBoard.indices) {
          for (c in resolved.initialBoard[r].indices) {
            val orig = resolved.initialBoard[r][c]
            if (orig != null && orig.color == color && orig.type != PieceType.KING) {
              initialCounts[orig.type] = (initialCounts[orig.type] ?: 0) + 1
            }
            val cur = grid.getOrNull(r)?.getOrNull(c)
            if (cur != null && cur.color == color && cur.type != PieceType.KING) {
              currentCounts[cur.type] = (currentCounts[cur.type] ?: 0) + 1
            }
          }
        }

        val respawnSpots = mutableListOf<Pair<BoardCell, Piece>>()
        for (r in resolved.initialBoard.indices) {
          for (c in resolved.initialBoard[r].indices) {
            val orig = resolved.initialBoard[r][c]
            if (orig != null && orig.color == color && orig.type != PieceType.KING && grid[r][c] == null) {
              if ((currentCounts[orig.type] ?: 0) < (initialCounts[orig.type] ?: 0)) {
                respawnSpots.add(BoardCell(r, c) to orig)
              }
            }
          }
        }
        if (respawnSpots.isNotEmpty()) {
          val maxToSpawn = random.nextInt(2, 4).coerceAtMost(respawnSpots.size)
          var spawned = 0
          for ((cell, piece) in respawnSpots.shuffled(random)) {
            if (spawned >= maxToSpawn) break
            val curTypeCount = currentCounts[piece.type] ?: 0
            val initTypeCount = initialCounts[piece.type] ?: 0
            if (curTypeCount < initTypeCount && grid[cell.row][cell.col] == null) {
              grid[cell.row][cell.col] = piece
              meta.remove(cell)
              currentCounts[piece.type] = curTypeCount + 1
              spawned++
            }
          }
        }
      }
    }

    val finalBoard = grid.map { it.toList() }
    val finalDeadPawns = deadPawns.mapValues { it.value.toList() }
    if (resolved.gameMode.isEightByEight) {
      val s2 = resolved.snapshot2P
      val inChk = ChessEngine.isKingInCheck(finalBoard, resolved.turn, resolved.halfBarrierCols, customModels)
      val nextS2 = s2?.copy(board = finalBoard, inCheckColor = if (inChk) resolved.turn else null)
      return resolved.copy(
        board = finalBoard,
        cellMeta = meta,
        turnCount = nextTurnCount,
        inCheckColors = if (inChk) setOf(resolved.turn) else emptySet(),
        snapshot2P = nextS2,
        killsByColor = kills,
        deadPawnRecords = finalDeadPawns,
        pendingBombardments = remainingBombs,
        splitHazard = nextSplitHazard,
        lastFireballVfx = fireballVfx,
        vfxSeq = vfxSeq,
      )
    }

    val inCheckSet =
      resolved.activePlayers
        .filter { it !in resolved.eliminatedPlayers }
        .filter {
          isKingInCheckMulti(
            resolved.gameMode,
            finalBoard,
            it,
            resolved.activePlayers,
            resolved.eliminatedPlayers,
            resolved.halfBarrierCols,
          )
        }
        .toSet()

    return resolved.copy(
      board = finalBoard,
      cellMeta = meta,
      turnCount = nextTurnCount,
      inCheckColors = inCheckSet,
      killsByColor = kills,
      deadPawnRecords = finalDeadPawns,
      pendingBombardments = remainingBombs,
      splitHazard = nextSplitHazard,
      lastFireballVfx = fireballVfx,
      vfxSeq = vfxSeq,
    )
  }

  private fun applyLethalHitOnCell(
    cell: BoardCell,
    grid: MutableList<MutableList<Piece?>>,
    meta: MutableMap<BoardCell, PieceMeta>,
    kills: MutableMap<PieceColor, Int>,
    attackerColor: PieceColor,
    deadPawns: MutableMap<PieceColor, MutableList<DeadPawnRecord>>,
    countFriendlyKillAsZero: Boolean = false,
  ): Boolean {
    val occ = grid.getOrNull(cell.row)?.getOrNull(cell.col) ?: return false
    if (occ.type == PieceType.KING) return false
    val curMeta = meta[cell]
    if (curMeta?.secondLife == true) {
      meta[cell] = curMeta.copy(secondLife = false)
      return false
    }
    if (occ.type == PieceType.PAWN) {
      val list = deadPawns.getOrPut(occ.color) { mutableListOf() }
      list.add(DeadPawnRecord(deathCell = cell, prevCell = curMeta?.prevSpot))
    }
    if (!countFriendlyKillAsZero && occ.color != attackerColor && occ.type != PieceType.BARRICADE) {
      kills[attackerColor] = (kills[attackerColor] ?: 0) + 1
    }
    grid[cell.row][cell.col] = null
    meta.remove(cell)
    return true
  }

  // =========================================================================
  // Default Mode Abilities (Disabled — Pure Chess in Default Mode)
  // =========================================================================

  fun canUseQueenSacrifice(state: MultiSnapshot, option: QueenSacrificeOption): Boolean = false

  fun executeQueenSacrifice(
    state: MultiSnapshot,
    queenCell: BoardCell,
    option: QueenSacrificeOption,
    selectedPawns: List<BoardCell>,
  ): MultiSnapshot? {
    if (!canUseQueenSacrifice(state, option)) return null
    if (selectedPawns.distinct().size != option.pawnCost) return null
    val color = state.turn
    if (selectedPawns.any { state.board.getOrNull(it.row)?.getOrNull(it.col) != Piece(color, PieceType.PAWN) }) {
      return null
    }

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    for (p in selectedPawns) {
      grid[p.row][p.col] = null
      meta.remove(p)
    }

    val emptyNear = emptyCellsNear(state.gameMode, grid.map { it.toList() }, queenCell)
    val spawnCell = if (emptyNear.isNotEmpty()) emptyNear.first() else selectedPawns.first()
    grid[spawnCell.row][spawnCell.col] = Piece(color, option.targetType)

    withPieceCooldown(meta, queenCell, "sacrifice") { it.copy(sacrificeCooldown = 2) }
    return finalizeAbilityState(state, grid.map { it.toList() }, meta, state.killsByColor)
  }

  fun canUseQueenRecruit(state: MultiSnapshot, queenCell: BoardCell): Boolean = false

  fun executeQueenRecruit(
    state: MultiSnapshot,
    queenCell: BoardCell,
    random: Random = Random.Default,
  ): MultiSnapshot? {
    if (!canUseQueenRecruit(state, queenCell)) return null
    val emptyNear = emptyCellsNear(state.gameMode, state.board, queenCell)
    if (emptyNear.isEmpty()) return null
    val target = emptyNear[random.nextInt(emptyNear.size)]
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    grid[target.row][target.col] = Piece(state.turn, PieceType.PAWN)

    val meta = state.cellMeta.toMutableMap()
    withPieceCooldown(meta, queenCell, "recruit") { it.copy(recruitCooldown = 3) }
    return finalizeAbilityState(state, grid.map { it.toList() }, meta, state.killsByColor)
  }

  fun upgradeTargetsNearQueen(state: MultiSnapshot, queenCell: BoardCell): List<BoardCell> {
    val color = state.turn
    return adjacentCells(state.gameMode, state.board, queenCell).filter { cell ->
      val p = state.board[cell.row][cell.col]
      p != null && p.color == color &&
        (p.type == PieceType.PAWN || p.type == PieceType.ROOK || p.type == PieceType.KNIGHT || p.type == PieceType.BISHOP)
    }
  }

  fun canUseQueenUpgrade(state: MultiSnapshot, queenCell: BoardCell): Boolean = false

  fun executeQueenUpgrade(
    state: MultiSnapshot,
    queenCell: BoardCell,
    targetCell: BoardCell,
  ): MultiSnapshot? {
    if (!canUseQueenUpgrade(state, queenCell)) return null
    if (targetCell !in upgradeTargetsNearQueen(state, queenCell)) return null
    val targetPiece = state.board[targetCell.row][targetCell.col] ?: return null
    val upgradedType =
      when (targetPiece.type) {
        PieceType.PAWN -> PieceType.ROOK
        PieceType.ROOK -> PieceType.ENHANCED_ROOK
        PieceType.KNIGHT -> PieceType.HORSE
        PieceType.BISHOP -> PieceType.ENHANCED_BISHOP
        else -> return null
      }

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    grid[targetCell.row][targetCell.col] = Piece(state.turn, upgradedType)

    val meta = state.cellMeta.toMutableMap()
    if (upgradedType == PieceType.HORSE) {
      meta[targetCell] = PieceMeta(hp = 1, hasRider = true, riderRegenTurns = 0)
    } else if (upgradedType == PieceType.ROOK) {
      meta.remove(targetCell)
    }

    val nextKills = state.killsByColor.toMutableMap().apply {
      put(state.turn, ((get(state.turn) ?: 0) - 3).coerceAtLeast(0))
    }
    withPieceCooldown(meta, queenCell, "upgrade") { it.copy(upgradeCooldown = 2) }
    return finalizeAbilityState(state, grid.map { it.toList() }, meta, nextKills)
  }

  fun frontCellForBarricade(state: MultiSnapshot, rookCell: BoardCell): BoardCell? {
    val color = state.turn
    val candidate =
      when (state.gameMode) {
        GameMode.DUEL_2P,
        GameMode.CUSTOM -> {
          val dr = if (color == PieceColor.WHITE) -1 else 1
          BoardCell(rookCell.row + dr, rookCell.col)
        }
        GameMode.DUEL_4P -> {
          when (color) {
            PieceColor.BLUE -> BoardCell(rookCell.row - 1, rookCell.col)
            PieceColor.RED -> BoardCell(rookCell.row + 1, rookCell.col)
            PieceColor.GREEN -> BoardCell(rookCell.row, rookCell.col + 1)
            PieceColor.SKY_BLUE -> BoardCell(rookCell.row, rookCell.col - 1)
            else -> BoardCell(rookCell.row - 1, rookCell.col)
          }
        }
        GameMode.DUEL_3P -> {
          // 1 cell toward center of hex board from the player's side
          val center = hexCellCenter(BoardCell(6, 5))
          val curC = hexCellCenter(rookCell)
          val adj = adjacentCells(GameMode.DUEL_3P, state.board, rookCell)
          adj.minByOrNull { c ->
            val (tx, ty) = hexCellCenter(c)
            val dCenter = hypot(tx - center.first, ty - center.second)
            val curDist = hypot(curC.first - center.first, curC.second - center.second)
            if (dCenter < curDist) dCenter else Float.MAX_VALUE
          } ?: return null
        }
        GameMode.MEDIEVAL,
        GameMode.CHECKERS -> return null
      }

    val isValid =
      if (state.gameMode == GameMode.DUEL_3P) isValidHexCell(candidate.row, candidate.col)
      else candidate.row in 0 until state.gridSizeRows && candidate.col in 0 until state.gridCols

    if (!isValid) return null
    return if (state.board[candidate.row][candidate.col] == null) candidate else null
  }

  fun canUseRookBarricade(state: MultiSnapshot, rookCell: BoardCell): Boolean = false

  fun executeRookBarricade(state: MultiSnapshot, rookCell: BoardCell): MultiSnapshot? {
    if (!canUseRookBarricade(state, rookCell)) return null
    val target = frontCellForBarricade(state, rookCell) ?: return null
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    grid[target.row][target.col] = Piece(state.turn, PieceType.BARRICADE)

    val meta = state.cellMeta.toMutableMap().apply {
      put(target, PieceMeta(hp = 3))
    }
    withPieceCooldown(meta, rookCell, "barricade") { it.copy(barricadeCooldown = 4) }
    return finalizeAbilityState(state, grid.map { it.toList() }, meta, state.killsByColor)
  }

  fun enforgeTargetsNearRook(state: MultiSnapshot, rookCell: BoardCell): List<BoardCell> {
    val color = state.turn
    return adjacentCells(state.gameMode, state.board, rookCell).filter { cell ->
      val p = state.board[cell.row][cell.col]
      val hp = state.cellMeta[cell]?.hp ?: 1
      p != null && p.color == color && p.type == PieceType.PAWN && hp < 2
    }
  }

  fun canUseEnforge(state: MultiSnapshot, rookCell: BoardCell): Boolean = false

  fun executeEnforge(
    state: MultiSnapshot,
    rookCell: BoardCell,
    pawnCell: BoardCell,
  ): MultiSnapshot? {
    if (!canUseEnforge(state, rookCell)) return null
    if (pawnCell !in enforgeTargetsNearRook(state, rookCell)) return null
    val meta = state.cellMeta.toMutableMap()
    val existing = meta[pawnCell] ?: PieceMeta()
    meta[pawnCell] = existing.copy(hp = 2)

    withPieceCooldown(meta, rookCell, "enforge") { it.copy(enforgeCooldown = 5) }
    return finalizeAbilityState(state, state.board, meta, state.killsByColor)
  }

  fun horseDropoffTargets(state: MultiSnapshot, horseCell: BoardCell): List<BoardCell> {
    val candidates = listOf(
      BoardCell(horseCell.row, horseCell.col - 1),
      BoardCell(horseCell.row, horseCell.col + 1),
    )
    return candidates.filter { c ->
      val valid =
        if (state.gameMode == GameMode.DUEL_3P) isValidHexCell(c.row, c.col)
        else c.row in 0 until state.gridSizeRows && c.col in 0 until state.gridCols
      valid && state.board[c.row][c.col] == null
    }
  }

  fun canUseHorseDropoff(state: MultiSnapshot, horseCell: BoardCell): Boolean = false

  fun executeHorseDropoff(state: MultiSnapshot, horseCell: BoardCell): MultiSnapshot? {
    if (!canUseHorseDropoff(state, horseCell)) return null
    val targets = horseDropoffTargets(state, horseCell)
    if (targets.isEmpty()) return null
    val spawnCell = targets.first()

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    grid[spawnCell.row][spawnCell.col] = Piece(state.turn, PieceType.PAWN)

    val meta = state.cellMeta.toMutableMap()
    val curHorseMeta = meta[horseCell] ?: PieceMeta(hasRider = true)
    meta[horseCell] = curHorseMeta.copy(hasRider = false, riderRegenTurns = 5)
    withPieceCooldown(meta, horseCell, "dropoff") { it.copy(dropoffCooldown = 5) }
    return finalizeAbilityState(state, grid.map { it.toList() }, meta, state.killsByColor)
  }

  fun bishopSwitchTargets(state: MultiSnapshot, bishopCell: BoardCell): List<BoardCell> {
    val color = state.turn
    val candidates =
      if (state.gameMode == GameMode.DUEL_3P) {
        val (q, r) = cellToAxial(bishopCell)
        HEX_ORTHO_DIRS.mapNotNull { (dq, dr) -> axialToCell(q + dq, r + dr) }
      } else {
        listOf(
          BoardCell(bishopCell.row - 1, bishopCell.col),
          BoardCell(bishopCell.row + 1, bishopCell.col),
          BoardCell(bishopCell.row, bishopCell.col - 1),
          BoardCell(bishopCell.row, bishopCell.col + 1),
        )
      }

    return candidates.filter { c ->
      val valid =
        if (state.gameMode == GameMode.DUEL_3P) isValidHexCell(c.row, c.col)
        else c.row in 0 until state.gridSizeRows && c.col in 0 until state.gridCols
      if (!valid) return@filter false
      val occ = state.board[c.row][c.col]
      if (occ != null && (occ.color != color || occ.type == PieceType.BARRICADE)) return@filter false
      // Check King safety after switching/swapping
      val testGrid = state.board.map { it.toMutableList() }.toMutableList()
      val bp = testGrid[bishopCell.row][bishopCell.col] ?: return@filter false
      testGrid[c.row][c.col] = bp
      testGrid[bishopCell.row][bishopCell.col] = occ
      val testBoard = testGrid.map { it.toList() }
      if (state.gameMode.isEightByEight) {
        !ChessEngine.isKingInCheck(testBoard, color, state.halfBarrierCols)
      } else {
        !isKingInCheckMulti(
          state.gameMode,
          testBoard,
          color,
          state.activePlayers,
          state.eliminatedPlayers,
          state.halfBarrierCols,
        )
      }
    }
  }

  fun canUseBishopSwitch(state: MultiSnapshot, bishopCell: BoardCell): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val p = state.board.getOrNull(bishopCell.row)?.getOrNull(bishopCell.col) ?: return false
    if (p.color != state.turn || (p.type != PieceType.BISHOP && p.type != PieceType.ENHANCED_BISHOP)) {
      return false
    }
    val cd = state.cooldownsAt(bishopCell)
    return cd.bishopSwitchCooldown == 0 && bishopSwitchTargets(state, bishopCell).isNotEmpty()
  }

  fun executeBishopSwitch(
    state: MultiSnapshot,
    bishopCell: BoardCell,
    targetCell: BoardCell,
  ): MultiSnapshot? {
    if (!canUseBishopSwitch(state, bishopCell)) return null
    if (targetCell !in bishopSwitchTargets(state, bishopCell)) return null

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val bishopPiece = grid[bishopCell.row][bishopCell.col] ?: return null
    val swapPiece = grid[targetCell.row][targetCell.col]

    grid[targetCell.row][targetCell.col] = bishopPiece
    grid[bishopCell.row][bishopCell.col] = swapPiece

    val meta = state.cellMeta.toMutableMap()
    val bMeta = meta.remove(bishopCell)
    val tMeta = meta.remove(targetCell)
    if (bMeta != null) meta[targetCell] = bMeta
    if (tMeta != null) meta[bishopCell] = tMeta
    withPieceCooldown(meta, targetCell, "bishop_switch") { it.copy(bishopSwitchCooldown = 3) }

    return finalizeAbilityState(
      state = state,
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = state.killsByColor,
    )
  }

  // =========================================================================
  // Arcane Mode Abilities (4 abilities/turn, Turn-5 Regen)
  // =========================================================================

  fun splitRowsForMode(gameMode: GameMode): Set<Int> =
    if (gameMode.isEightByEight) setOf(3, 4) else setOf(5, 6)

  private fun resolveKingCell(state: MultiSnapshot, kingCell: BoardCell?): BoardCell? {
    if (kingCell != null) {
      val p = state.board.getOrNull(kingCell.row)?.getOrNull(kingCell.col)
      if (p != null && p.color == state.turn && p.type == PieceType.KING) return kingCell
    }
    return findKing(state.board, state.turn)
  }

  fun canUseSplitChess(state: MultiSnapshot, kingCell: BoardCell? = null): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val kCell = resolveKingCell(state, kingCell) ?: return false
    return state.cooldownsAt(kCell).splitChessCooldown == 0
  }

  fun executeSplitChess(state: MultiSnapshot, kingCell: BoardCell? = null): MultiSnapshot? {
    val kCell = resolveKingCell(state, kingCell) ?: return null
    if (!canUseSplitChess(state, kCell)) return null
    val splitRows = splitRowsForMode(state.gameMode)
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val kills = state.killsByColor.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()

    for (r in splitRows) {
      if (r !in grid.indices) continue
      for (c in grid[r].indices) {
        applyLethalHitOnCell(BoardCell(r, c), grid, meta, kills, state.turn, deadPawns)
      }
    }

    withPieceCooldown(meta, kCell, "split") { it.copy(splitChessCooldown = 3) }
    val nextSeq = state.vfxSeq + 1L
    return finalizeAbilityState(
      state = state.copy(
        splitHazard = SplitBoardHazard(rows = splitRows, turnsRemaining = 2),
        deadPawnRecords = deadPawns.mapValues { it.value.toList() },
        lastSplitVfx = SplitVfxEvent(id = nextSeq, rows = splitRows),
        vfxSeq = nextSeq,
      ),
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = kills,
    )
  }

  fun bombardmentCandidateTargets(state: MultiSnapshot): List<BoardCell> {
    val units = mutableListOf<BoardCell>()
    for (r in state.board.indices) {
      for (c in state.board[r].indices) {
        val p = state.board[r][c] ?: continue
        if (p.color != state.turn && p.color !in state.eliminatedPlayers &&
          p.type != PieceType.KING && p.type != PieceType.BARRICADE
        ) {
          units.add(BoardCell(r, c))
        }
      }
    }
    return units
  }

  fun canUseBombardment(state: MultiSnapshot, kingCell: BoardCell? = null): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val kCell = resolveKingCell(state, kingCell) ?: return false
    return state.cooldownsAt(kCell).bombardmentCooldown == 0 &&
      bombardmentCandidateTargets(state).isNotEmpty()
  }

  fun executeBombardment(
    state: MultiSnapshot,
    random: Random = Random.Default,
    kingCell: BoardCell? = null,
  ): MultiSnapshot? {
    val kCell = resolveKingCell(state, kingCell) ?: return null
    if (!canUseBombardment(state, kCell)) return null
    val targets = bombardmentCandidateTargets(state)
    if (targets.isEmpty()) return null
    val chosen = targets.shuffled(random).take(minOf(4, targets.size)).toSet()

    val meta = state.cellMeta.toMutableMap()
    withPieceCooldown(meta, kCell, "bombard") { it.copy(bombardmentCooldown = 4) }
    val nextSeq = state.vfxSeq + 1L
    val newBomb = PendingBombardment(
      id = nextSeq,
      owner = state.turn,
      targetCells = chosen,
      turnsRemaining = 2,
    )
    return finalizeAbilityState(
      state = state.copy(
        pendingBombardments = state.pendingBombardments + newBomb,
        vfxSeq = nextSeq,
      ),
      updatedBoard = state.board,
      updatedMeta = meta,
      nextKills = state.killsByColor,
    )
  }

  fun clearanceTargets(state: MultiSnapshot): List<BoardCell> {
    val res = mutableListOf<BoardCell>()
    for (r in state.board.indices) {
      for (c in state.board[r].indices) {
        val p = state.board[r][c] ?: continue
        if (p.color != state.turn && p.color !in state.eliminatedPlayers &&
          p.type !in setOf(
            PieceType.KING,
            PieceType.QUEEN,
            PieceType.BISHOP,
            PieceType.ENHANCED_BISHOP,
            PieceType.BARRICADE,
          )
        ) {
          res.add(BoardCell(r, c))
        }
      }
    }
    return res
  }

  fun canUseQueenClearance(state: MultiSnapshot, queenCell: BoardCell): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val q = state.board.getOrNull(queenCell.row)?.getOrNull(queenCell.col) ?: return false
    if (q.color != state.turn || q.type != PieceType.QUEEN) return false
    return state.cooldownsAt(queenCell).clearanceCooldown == 0 &&
      clearanceTargets(state).isNotEmpty()
  }

  fun executeQueenClearance(
    state: MultiSnapshot,
    queenCell: BoardCell,
    random: Random = Random.Default,
  ): MultiSnapshot? {
    if (!canUseQueenClearance(state, queenCell)) return null
    val targets = clearanceTargets(state)
    if (targets.isEmpty()) return null
    val killCount = random.nextInt(1, 4).coerceAtMost(targets.size)
    val victims = targets.shuffled(random).take(killCount)

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val kills = state.killsByColor.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    // Ensure Queen exists on queenCell, eliminate victims, and return Queen to her original spot
    grid[queenCell.row][queenCell.col] ?: return null

    for (v in victims) {
      applyLethalHitOnCell(v, grid, meta, kills, state.turn, deadPawns)
    }

    withPieceCooldown(meta, queenCell, "clearance") { it.copy(clearanceCooldown = 3) }
    val nextSeq = state.vfxSeq + 1L
    return finalizeAbilityState(
      state = state.copy(
        deadPawnRecords = deadPawns.mapValues { it.value.toList() },
        lastClearanceVfx =
          ClearanceVfxEvent(id = nextSeq, path = listOf(queenCell) + victims + listOf(queenCell)),
        vfxSeq = nextSeq,
      ),
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = kills,
    )
  }

  // --- Knight / Horse: Trample (Random knight leaps killing non-Queen/non-King pieces including allies, ending back at origin) ---

  private fun knightLeapCellsForBoard(
    gameMode: GameMode,
    board: List<List<Piece?>>,
    from: BoardCell,
  ): List<BoardCell> {
    return when (gameMode) {
      GameMode.DUEL_3P -> {
        val (q, r) = cellToAxial(from)
        HEX_KNIGHT_DIRS.mapNotNull { (dq, dr) -> axialToCell(q + dq, r + dr) }
      }
      GameMode.DUEL_2P,
      GameMode.CUSTOM,
      GameMode.MEDIEVAL,
      GameMode.CHECKERS,
      GameMode.DUEL_4P -> {
        val offsets =
          listOf(
            -2 to -1, -2 to 1, -1 to -2, -1 to 2,
            1 to -2, 1 to 2, 2 to -1, 2 to 1,
          )
        offsets.mapNotNull { (dr, dc) ->
          val nr = from.row + dr
          val nc = from.col + dc
          if (nr in board.indices && nc in board[nr].indices) BoardCell(nr, nc) else null
        }
      }
    }
  }

  fun canUseKnightTrample(state: MultiSnapshot, knightCell: BoardCell): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val p = state.board.getOrNull(knightCell.row)?.getOrNull(knightCell.col) ?: return false
    if (p.color != state.turn || (p.type != PieceType.KNIGHT && p.type != PieceType.HORSE)) return false
    if (state.cooldownsAt(knightCell).trampleCooldown > 0) return false
    return knightLeapCellsForBoard(state.gameMode, state.board, knightCell).any { c ->
      val occ = state.board[c.row][c.col]
      occ == null || (occ.type != PieceType.KING && occ.type != PieceType.QUEEN && occ.type != PieceType.BARRICADE)
    }
  }

  fun executeKnightTrample(
    state: MultiSnapshot,
    knightCell: BoardCell,
    random: Random = Random.Default,
  ): MultiSnapshot? {
    if (!canUseKnightTrample(state, knightCell)) return null
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val kills = state.killsByColor.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()

    val hopCount = random.nextInt(2, 5)
    var cur = knightCell
    val hops = mutableListOf<BoardCell>()
    val killedCells = mutableListOf<BoardCell>()

    for (step in 0 until hopCount) {
      val candidates =
        knightLeapCellsForBoard(state.gameMode, grid, cur).filter { c ->
          if (c == knightCell) return@filter false
          val occ = grid[c.row][c.col]
          occ == null || (occ.type != PieceType.KING && occ.type != PieceType.QUEEN && occ.type != PieceType.BARRICADE)
        }
      if (candidates.isEmpty()) break
      // Prefer unvisited squares when available so the horse tramples across the board naturally
      val fresh = candidates.filter { it !in hops }
      val next = (if (fresh.isNotEmpty()) fresh else candidates).random(random)
      hops.add(next)
      if (grid[next.row][next.col] != null) {
        val destroyed = applyLethalHitOnCell(next, grid, meta, kills, state.turn, deadPawns)
        if (destroyed) killedCells.add(next)
      }
      cur = next
    }

    if (hops.isEmpty()) return null
    withPieceCooldown(meta, knightCell, "trample") { it.copy(trampleCooldown = 4) }
    val nextSeq = state.vfxSeq + 1L
    return finalizeAbilityState(
      state =
        state.copy(
          deadPawnRecords = deadPawns.mapValues { it.value.toList() },
          lastTrampleVfx =
            TrampleVfxEvent(
              id = nextSeq,
              path = listOf(knightCell) + hops + listOf(knightCell),
              killedCells = killedCells,
            ),
          vfxSeq = nextSeq,
        ),
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = kills,
    )
  }

  private fun isInSummonHomeZone(state: MultiSnapshot, cell: BoardCell): Boolean {
    return when (state.gameMode) {
      GameMode.DUEL_2P,
      GameMode.CUSTOM ->
        when (state.turn) {
          PieceColor.WHITE -> cell.row in 5..7
          PieceColor.BLACK -> cell.row in 0..2
          else -> false
        }
      GameMode.DUEL_4P ->
        when (state.turn) {
          PieceColor.BLUE -> cell.row in 9..11
          PieceColor.RED -> cell.row in 0..2
          PieceColor.GREEN -> cell.col in 0..2
          PieceColor.SKY_BLUE -> cell.col in 9..11
          else -> false
        }
      GameMode.DUEL_3P -> {
        val (q, r) = cellToAxial(cell)
        val s = -q - r
        when (state.turn) {
          PieceColor.BLUE -> r in 3..5
          PieceColor.GREEN -> s in 3..5
          PieceColor.RED -> q in 3..5
          else -> false
        }
      }
      GameMode.MEDIEVAL,
      GameMode.CHECKERS -> false
    }
  }

  private fun isWithinSummonRange(
    state: MultiSnapshot,
    queenCell: BoardCell?,
    target: BoardCell,
  ): Boolean {
    if (!isInSummonHomeZone(state, target)) return false
    val qCell = queenCell ?: return false
    return if (state.gameMode == GameMode.DUEL_3P) {
      val (qq, qr) = cellToAxial(qCell)
      val (tq, tr) = cellToAxial(target)
      val dq = tq - qq
      val dr = tr - qr
      val ds = -dq - dr
      maxOf(kotlin.math.abs(dq), kotlin.math.abs(dr), kotlin.math.abs(ds)) <= 3
    } else {
      maxOf(kotlin.math.abs(target.row - qCell.row), kotlin.math.abs(target.col - qCell.col)) <= 3
    }
  }

  fun summonEmptyTargets(
    state: MultiSnapshot,
    queenCell: BoardCell? = findQueen(state.board, state.turn),
  ): List<BoardCell> {
    val qCell = queenCell ?: return emptyList()
    val cells = mutableListOf<BoardCell>()
    for (r in state.board.indices) {
      for (c in state.board[r].indices) {
        if (state.board[r][c] == null) {
          val cell = BoardCell(r, c)
          if (isWithinSummonRange(state, qCell, cell)) {
            cells.add(cell)
          }
        }
      }
    }
    return cells
  }

  fun summonCooldownFor(cd: AbilityCooldownState, option: ArcaneSummonOption): Int =
    when (option) {
      ArcaneSummonOption.PAWN -> cd.summonPawnCooldown
      ArcaneSummonOption.ROOK -> cd.summonRookCooldown
      ArcaneSummonOption.BISHOP -> cd.summonBishopCooldown
      ArcaneSummonOption.KNIGHT -> cd.summonKnightCooldown
    }

  fun canUseQueenSummon(
    state: MultiSnapshot,
    queenCell: BoardCell,
    option: ArcaneSummonOption,
  ): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn || state.summonedThisTurn) {
      return false
    }
    val q = state.board.getOrNull(queenCell.row)?.getOrNull(queenCell.col) ?: return false
    if (q.color != state.turn || q.type != PieceType.QUEEN) return false
    val cd = state.cooldownsAt(queenCell)
    return summonCooldownFor(cd, option) == 0 &&
      summonEmptyTargets(state, queenCell).size >= option.spawnCount
  }

  fun executeQueenSummon(
    state: MultiSnapshot,
    queenCell: BoardCell,
    option: ArcaneSummonOption,
    selectedCells: List<BoardCell>,
  ): MultiSnapshot? {
    if (!canUseQueenSummon(state, queenCell, option)) return null
    val distinct = selectedCells.distinct()
    if (distinct.size != option.spawnCount) return null
    val validPool = summonEmptyTargets(state, queenCell).toSet()
    if (distinct.any { it !in validPool }) return null

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    for (cell in distinct) {
      grid[cell.row][cell.col] = Piece(state.turn, option.pieceType)
    }

    val meta = state.cellMeta.toMutableMap()
    val castKey = "summon_${option.name.lowercase()}"
    withPieceCooldown(meta, queenCell, castKey) { curCd ->
      when (option) {
        ArcaneSummonOption.PAWN -> curCd.copy(summonPawnCooldown = option.cooldown)
        ArcaneSummonOption.ROOK -> curCd.copy(summonRookCooldown = option.cooldown)
        ArcaneSummonOption.BISHOP -> curCd.copy(summonBishopCooldown = option.cooldown)
        ArcaneSummonOption.KNIGHT -> curCd.copy(summonKnightCooldown = option.cooldown)
      }
    }
    return finalizeAbilityState(
      state = state.copy(summonedThisTurn = true),
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = state.killsByColor,
    )
  }

  private fun isPieceWithAbility(
    piece: Piece,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
  ): Boolean =
    when (piece.type) {
      PieceType.KING,
      PieceType.QUEEN,
      PieceType.KNIGHT,
      PieceType.HORSE,
      PieceType.BISHOP,
      PieceType.ENHANCED_BISHOP,
      PieceType.ROOK,
      PieceType.ENHANCED_ROOK -> true
      PieceType.CUSTOM ->
        piece.customModelId?.let { customModels[it]?.assignedAbilityIds?.isNotEmpty() } == true
      else -> false
    }

  fun replenishTargets(
    state: MultiSnapshot,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
  ): List<BoardCell> {
    val res = mutableListOf<BoardCell>()
    for (r in state.board.indices) {
      for (c in state.board[r].indices) {
        val p = state.board[r][c] ?: continue
        if (p.color == state.turn && isPieceWithAbility(p, customModels)) {
          res.add(BoardCell(r, c))
        }
      }
    }
    return res
  }

  fun canUseQueenReplenish(
    state: MultiSnapshot,
    queenCell: BoardCell,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
  ): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val q = state.board.getOrNull(queenCell.row)?.getOrNull(queenCell.col) ?: return false
    if (q.color != state.turn || q.type != PieceType.QUEEN) return false
    return state.cooldownsAt(queenCell).replenishCooldown == 0 && replenishTargets(state, customModels).isNotEmpty()
  }

  fun executeQueenReplenish(
    state: MultiSnapshot,
    queenCell: BoardCell,
    targetCell: BoardCell,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
  ): MultiSnapshot? {
    if (!canUseQueenReplenish(state, queenCell, customModels)) return null
    val targetPiece = state.board.getOrNull(targetCell.row)?.getOrNull(targetCell.col) ?: return null
    if (targetPiece.color != state.turn || !isPieceWithAbility(targetPiece, customModels)) {
      return null
    }

    val meta = state.cellMeta.toMutableMap()
    val targetMeta = meta[targetCell]
    if (targetMeta != null) {
      meta[targetCell] = targetMeta.copy(
        cooldowns = AbilityCooldownState(),
        customCooldowns = emptyMap(),
        castCooldownKeysThisTurn = emptySet(),
      )
    }
    withPieceCooldown(meta, queenCell, "replenish") { it.copy(replenishCooldown = 6) }
    return finalizeAbilityState(
      state = state.copy(bonusAbilitiesThisTurn = state.bonusAbilitiesThisTurn + 2),
      updatedBoard = state.board,
      updatedMeta = meta,
      nextKills = state.killsByColor,
      customModels = customModels,
    )
  }

  // --- King: Rewrite (revive dead pawns in their last spot / rewind moved pawns until moved manually) (CD: 2) ---

  private fun allEmptyCells(state: MultiSnapshot, board: List<List<Piece?>>): List<BoardCell> {
    val out = mutableListOf<BoardCell>()
    for (r in board.indices) {
      for (c in board[r].indices) {
        if (board[r][c] == null) out.add(BoardCell(r, c))
      }
    }
    return out
  }

  fun canUseKingRewrite(state: MultiSnapshot, kingCell: BoardCell? = null): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val kCell = resolveKingCell(state, kingCell) ?: return false
    if (state.cooldownsAt(kCell).kingRewriteCooldown > 0) return false
    val deadList = state.deadPawnRecords[state.turn].orEmpty()
    val hasRevivableDead =
      deadList.isNotEmpty() && allEmptyCells(state, state.board).isNotEmpty()
    val hasRewindableAlive =
      state.cellMeta.any { (cell, meta) ->
        val p = state.board.getOrNull(cell.row)?.getOrNull(cell.col)
        p != null &&
          p.color == state.turn &&
          p.type == PieceType.PAWN &&
          !meta.isRewritten &&
          meta.prevSpot != null &&
          state.board.getOrNull(meta.prevSpot.row)?.getOrNull(meta.prevSpot.col) == null
      }
    return hasRevivableDead || hasRewindableAlive
  }

  fun executeKingRewrite(state: MultiSnapshot, kingCell: BoardCell? = null): MultiSnapshot? {
    val kCell = resolveKingCell(state, kingCell) ?: return null
    if (!canUseKingRewrite(state, kCell)) return null
    val color = state.turn
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val deadMap = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    val deadList = deadMap.getOrPut(color) { mutableListOf() }

    var revivedCount = 0
    val remainingDead = mutableListOf<DeadPawnRecord>()
    for (rec in deadList) {
      val spot =
        when {
          grid.getOrNull(rec.deathCell.row)?.getOrNull(rec.deathCell.col) == null -> rec.deathCell
          rec.prevCell != null &&
            grid.getOrNull(rec.prevCell.row)?.getOrNull(rec.prevCell.col) == null -> rec.prevCell
          else -> emptyCellsNear(state.gameMode, grid.map { it.toList() }, rec.deathCell).firstOrNull()
        }
      if (spot != null) {
        grid[spot.row][spot.col] = Piece(color, PieceType.PAWN)
        meta[spot] = PieceMeta(isRewritten = true, prevSpot = rec.prevCell ?: rec.deathCell)
        revivedCount++
      } else {
        remainingDead.add(rec)
      }
    }
    deadMap[color] = remainingDead

    // If no dead pawns were revived, rewind living displaced pawns back to their last spot until moved manually
    var rewoundCount = 0
    if (revivedCount == 0) {
      val snapshotMoves = mutableListOf<Pair<BoardCell, BoardCell>>()
      for (r in grid.indices) {
        for (c in grid[r].indices) {
          val cell = BoardCell(r, c)
          val p = grid[r][c]
          val m = meta[cell]
          if (p != null && p.color == color && p.type == PieceType.PAWN && m != null && !m.isRewritten) {
            val prev = m.prevSpot
            if (prev != null && grid.getOrNull(prev.row)?.getOrNull(prev.col) == null) {
              snapshotMoves.add(cell to prev)
            }
          }
        }
      }
      for ((from, to) in snapshotMoves) {
        if (grid[to.row][to.col] == null && grid[from.row][from.col]?.type == PieceType.PAWN) {
          val curMeta = meta.remove(from) ?: PieceMeta()
          grid[to.row][to.col] = grid[from.row][from.col]
          grid[from.row][from.col] = null
          meta[to] = curMeta.copy(isRewritten = true, prevSpot = from)
          rewoundCount++
        }
      }
    }

    if (revivedCount == 0 && rewoundCount == 0) return null

    withPieceCooldown(meta, kCell, "rewrite") { it.copy(kingRewriteCooldown = 2) }
    return finalizeAbilityState(
      state = state.copy(deadPawnRecords = deadMap.mapValues { it.value.toList() }),
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = state.killsByColor,
    )
  }

  // --- Bishop: Snipe (2 selected enemies, insta-kill except Queen and King) (CD: 3) ---

  fun snipeCandidateTargets(state: MultiSnapshot): List<BoardCell> {
    val res = mutableListOf<BoardCell>()
    for (r in state.board.indices) {
      for (c in state.board[r].indices) {
        val p = state.board[r][c] ?: continue
        if (p.color != state.turn && p.color !in state.eliminatedPlayers &&
          p.type !in setOf(PieceType.KING, PieceType.QUEEN, PieceType.BARRICADE)
        ) {
          res.add(BoardCell(r, c))
        }
      }
    }
    return res
  }

  fun snipeRequiredCount(state: MultiSnapshot): Int = minOf(2, snipeCandidateTargets(state).size)

  fun canUseBishopSnipe(state: MultiSnapshot, bishopCell: BoardCell): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val p = state.board.getOrNull(bishopCell.row)?.getOrNull(bishopCell.col) ?: return false
    if (p.color != state.turn || (p.type != PieceType.BISHOP && p.type != PieceType.ENHANCED_BISHOP)) {
      return false
    }
    return state.cooldownsAt(bishopCell).bishopSnipeCooldown == 0 &&
      snipeCandidateTargets(state).isNotEmpty()
  }

  fun executeBishopSnipe(
    state: MultiSnapshot,
    bishopCell: BoardCell,
    targetCells: List<BoardCell>,
  ): MultiSnapshot? {
    if (!canUseBishopSnipe(state, bishopCell)) return null
    val candidates = snipeCandidateTargets(state).toSet()
    val distinct = targetCells.distinct()
    val reqCount = minOf(2, candidates.size)
    if (distinct.size != reqCount || distinct.any { it !in candidates }) return null

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val kills = state.killsByColor.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()

    for (t in distinct) {
      applyLethalHitOnCell(t, grid, meta, kills, state.turn, deadPawns)
    }

    withPieceCooldown(meta, bishopCell, "bishop_snipe") { it.copy(bishopSnipeCooldown = 3) }
    val nextSeq = state.vfxSeq + 1L
    return finalizeAbilityState(
      state = state.copy(
        deadPawnRecords = deadPawns.mapValues { it.value.toList() },
        lastSnipeVfx = SnipeVfxEvent(id = nextSeq, fromCell = bishopCell, targetCells = distinct),
        vfxSeq = nextSeq,
      ),
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = kills,
    )
  }

  // --- Bishop: Straight (Railgun straight in front with I-frames, impact frames & friendly kill) (CD: 4) ---

  fun bishopStraightRay(state: MultiSnapshot, bishopCell: BoardCell): List<BoardCell> {
    val ray = mutableListOf<BoardCell>()
    when (state.gameMode) {
      GameMode.DUEL_2P,
      GameMode.CUSTOM -> {
        val dr = if (state.turn == PieceColor.WHITE) -1 else 1
        var prev = bishopCell
        var r = bishopCell.row + dr
        while (r in 0..7) {
          val nextCell = BoardCell(r, bishopCell.col)
          if (crossesHalfSeam(state.gameMode, prev, nextCell, state.halfBarrierCols)) break
          ray.add(nextCell)
          prev = nextCell
          r += dr
        }
      }
      GameMode.DUEL_4P -> {
        val (dr, dc) =
          when (state.turn) {
            PieceColor.BLUE -> -1 to 0
            PieceColor.RED -> 1 to 0
            PieceColor.GREEN -> 0 to 1
            PieceColor.SKY_BLUE -> 0 to -1
            else -> -1 to 0
          }
        var prev = bishopCell
        var r = bishopCell.row + dr
        var c = bishopCell.col + dc
        while (isValid4PCell(r, c)) {
          val nextCell = BoardCell(r, c)
          if (crossesHalfSeam(state.gameMode, prev, nextCell, state.halfBarrierCols)) break
          ray.add(nextCell)
          prev = nextCell
          r += dr
          c += dc
        }
      }
      GameMode.DUEL_3P -> {
        val (sq, sr) = cellToAxial(bishopCell)
        val (dq, dr) = rotateDirForColor(1, -2, state.turn)
        var prev = bishopCell
        var curQ = sq + dq
        var curR = sr + dr
        while (true) {
          val cell = axialToCell(curQ, curR) ?: break
          if (crossesHalfSeam(state.gameMode, prev, cell, state.halfBarrierCols)) break
          ray.add(cell)
          prev = cell
          curQ += dq
          curR += dr
        }
      }
      GameMode.MEDIEVAL,
      GameMode.CHECKERS -> Unit
    }
    return ray
  }

  fun canUseBishopStraight(state: MultiSnapshot, bishopCell: BoardCell): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val p = state.board.getOrNull(bishopCell.row)?.getOrNull(bishopCell.col) ?: return false
    if (p.color != state.turn || (p.type != PieceType.BISHOP && p.type != PieceType.ENHANCED_BISHOP)) {
      return false
    }
    return state.cooldownsAt(bishopCell).bishopStraightCooldown == 0 &&
      bishopStraightRay(state, bishopCell).isNotEmpty()
  }

  fun executeBishopStraight(state: MultiSnapshot, bishopCell: BoardCell): MultiSnapshot? {
    if (!canUseBishopStraight(state, bishopCell)) return null
    val ray = bishopStraightRay(state, bishopCell)
    if (ray.isEmpty()) return null

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val kills = state.killsByColor.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()

    for (cell in ray) {
      applyLethalHitOnCell(cell, grid, meta, kills, state.turn, deadPawns)
    }

    withPieceCooldown(meta, bishopCell, "bishop_straight") { it.copy(bishopStraightCooldown = 4) }
    val nextSeq = state.vfxSeq + 1L
    return finalizeAbilityState(
      state = state.copy(
        deadPawnRecords = deadPawns.mapValues { it.value.toList() },
        lastRailgunVfx = RailgunVfxEvent(id = nextSeq, fromCell = bishopCell, rayCells = ray),
        vfxSeq = nextSeq,
      ),
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = kills,
    )
  }

  // --- Rook: Fortitude (Protects 2 selected friendly pieces with a second life) (CD: 5) ---

  fun fortitudeCandidateTargets(state: MultiSnapshot): List<BoardCell> {
    val res = mutableListOf<BoardCell>()
    for (r in state.board.indices) {
      for (c in state.board[r].indices) {
        val cell = BoardCell(r, c)
        val p = state.board[r][c] ?: continue
        val m = state.cellMeta[cell]
        if (p.color == state.turn && p.type != PieceType.BARRICADE &&
          m?.secondLife != true
        ) {
          res.add(cell)
        }
      }
    }
    return res
  }

  fun fortitudeRequiredCount(state: MultiSnapshot): Int = minOf(2, fortitudeCandidateTargets(state).size)

  fun canUseRookFortitude(state: MultiSnapshot, rookCell: BoardCell): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val p = state.board.getOrNull(rookCell.row)?.getOrNull(rookCell.col) ?: return false
    if (p.color != state.turn || (p.type != PieceType.ROOK && p.type != PieceType.ENHANCED_ROOK)) {
      return false
    }
    return state.cooldownsAt(rookCell).fortitudeCooldown == 0 &&
      fortitudeCandidateTargets(state).isNotEmpty()
  }

  fun executeRookFortitude(
    state: MultiSnapshot,
    rookCell: BoardCell,
    targetCells: List<BoardCell>,
  ): MultiSnapshot? {
    if (!canUseRookFortitude(state, rookCell)) return null
    val candidates = fortitudeCandidateTargets(state).toSet()
    val distinct = targetCells.distinct()
    val req = minOf(2, candidates.size)
    if (distinct.size != req || distinct.any { it !in candidates }) return null

    val meta = state.cellMeta.toMutableMap()
    for (c in distinct) {
      val cur = meta[c] ?: PieceMeta()
      meta[c] = cur.copy(secondLife = true)
    }

    withPieceCooldown(meta, rookCell, "fortitude") { it.copy(fortitudeCooldown = 5) }
    return finalizeAbilityState(
      state = state,
      updatedBoard = state.board,
      updatedMeta = meta,
      nextKills = state.killsByColor,
    )
  }

  // --- Rook: Half (Blocks between rank 5 and 4 with a thin white/black line, limit of 2 cells) (CD: 3) ---

  fun halfLineCandidateCells(state: MultiSnapshot): List<BoardCell> {
    val topRow = if (state.gameMode.isEightByEight) 3 else 5
    val bottomRow = topRow + 1
    val res = mutableListOf<BoardCell>()
    for (r in listOf(topRow, bottomRow)) {
      if (r !in state.board.indices) continue
      for (c in state.board[r].indices) {
        res.add(BoardCell(r, c))
      }
    }
    return res
  }

  fun canUseRookHalf(state: MultiSnapshot, rookCell: BoardCell): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val p = state.board.getOrNull(rookCell.row)?.getOrNull(rookCell.col) ?: return false
    if (p.color != state.turn || (p.type != PieceType.ROOK && p.type != PieceType.ENHANCED_ROOK)) {
      return false
    }
    return state.cooldownsAt(rookCell).halfLineCooldown == 0
  }

  fun executeRookHalf(
    state: MultiSnapshot,
    rookCell: BoardCell,
    selectedCells: List<BoardCell>,
  ): MultiSnapshot? {
    if (!canUseRookHalf(state, rookCell)) return null
    val valid = halfLineCandidateCells(state).toSet()
    if (selectedCells.any { it !in valid }) return null
    val cols = selectedCells.map { it.col }.distinct()
    if (cols.isEmpty() || cols.size > 2) return null

    val meta = state.cellMeta.toMutableMap()
    withPieceCooldown(meta, rookCell, "half_line") { it.copy(halfLineCooldown = 3) }
    return finalizeAbilityState(
      state = state.copy(halfBarrierCols = cols.toSet()),
      updatedBoard = state.board,
      updatedMeta = meta,
      nextKills = state.killsByColor,
    )
  }

  // --- Rook: Teleport (Teleports the Rook to a selected empty cell) (CD: 4) ---

  fun rookTeleportTargets(state: MultiSnapshot, rookCell: BoardCell): List<BoardCell> {
    val color = state.turn
    val rook = state.board.getOrNull(rookCell.row)?.getOrNull(rookCell.col) ?: return emptyList()
    val out = mutableListOf<BoardCell>()
    for (r in state.board.indices) {
      for (c in state.board[r].indices) {
        if (state.board[r][c] != null) continue
        val target = BoardCell(r, c)
        val nextBoard = applyBoardMoveSimple(state.board, MultiMove(rookCell, target, rook))
        val safe =
          if (state.gameMode.isEightByEight) {
            !ChessEngine.isKingInCheck(nextBoard, color, state.halfBarrierCols)
          } else {
            !isKingInCheckMulti(
              state.gameMode,
              nextBoard,
              color,
              state.activePlayers,
              state.eliminatedPlayers,
              state.halfBarrierCols,
            )
          }
        if (safe) out.add(target)
      }
    }
    return out
  }

  fun canUseRookTeleport(state: MultiSnapshot, rookCell: BoardCell): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val p = state.board.getOrNull(rookCell.row)?.getOrNull(rookCell.col) ?: return false
    if (p.color != state.turn || (p.type != PieceType.ROOK && p.type != PieceType.ENHANCED_ROOK)) {
      return false
    }
    return state.cooldownsAt(rookCell).rookTeleportCooldown == 0 &&
      rookTeleportTargets(state, rookCell).isNotEmpty()
  }

  fun executeRookTeleport(
    state: MultiSnapshot,
    rookCell: BoardCell,
    targetCell: BoardCell,
  ): MultiSnapshot? {
    if (!canUseRookTeleport(state, rookCell)) return null
    if (targetCell !in rookTeleportTargets(state, rookCell)) return null

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val rook = grid[rookCell.row][rookCell.col] ?: return null
    grid[rookCell.row][rookCell.col] = null
    grid[targetCell.row][targetCell.col] = rook

    val meta = state.cellMeta.toMutableMap()
    val rMeta = meta.remove(rookCell)
    if (rMeta != null) meta[targetCell] = rMeta
    withPieceCooldown(meta, targetCell, "rook_teleport") { it.copy(rookTeleportCooldown = 4) }

    return finalizeAbilityState(
      state = state.copy(lastMoveFrom = rookCell, lastMoveTo = targetCell),
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = state.killsByColor,
    )
  }

  // --- Custom Piece: Execute Assigned Timeline Ability (Max 3 in Arcane Mode) ---

  fun canUseCustomPieceAbility(
    state: MultiSnapshot,
    pieceCell: BoardCell,
    ability: CustomAbility,
    allowUniversal: Boolean = false,
  ): Boolean {
    if ((!state.arcaneMode && !allowUniversal) || state.isTerminal) return false
    val effectiveCap =
      if (allowUniversal) maxOf(state.maxAbilitiesPerTurn, 2 + state.bonusAbilitiesThisTurn)
      else state.maxAbilitiesPerTurn
    if (state.abilitiesUsedThisTurn >= effectiveCap) return false
    if ((state.cellMeta[pieceCell]?.frozenTurns ?: 0) > 0) return false
    val p = state.board.getOrNull(pieceCell.row)?.getOrNull(pieceCell.col) ?: return false
    if (p.color != state.turn) return false
    if (!allowUniversal && p.type != PieceType.CUSTOM) return false
    if (p.type == PieceType.BARRICADE || p.type == PieceType.WALL || p.type == PieceType.GATE) return false
    val cd = state.cellMeta[pieceCell]?.customCooldowns?.get(ability.id) ?: 0
    return cd == 0
  }

  fun customSkillTargetPool(
    state: MultiSnapshot,
    pieceCell: BoardCell,
    ability: CustomAbility,
  ): Set<BoardCell> =
    AbilityTargetingRules.manualTargetPool(ability, state.board, pieceCell, casterColor = state.turn)

  fun executeCustomPieceAbility(
    state: MultiSnapshot,
    pieceCell: BoardCell,
    ability: CustomAbility,
    pickedTargets: List<BoardCell>,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
    random: Random = Random.Default,
    allowUniversal: Boolean = false,
  ): MultiSnapshot? {
    if (!canUseCustomPieceAbility(state, pieceCell, ability, allowUniversal = allowUniversal)) return null
    val caster = state.board.getOrNull(pieceCell.row)?.getOrNull(pieceCell.col) ?: return null
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val kills = state.killsByColor.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    var nextHalfCols = state.halfBarrierCols
    var curCasterCell = pieceCell

    val isRand = ability.condition == AbilityCondition.RANDOM || ability.isRandom
    val skillClips = ability.timelineClips.filter { it.category == TimelineCategory.SKILL }.sortedBy { it.startMs }
    val resolvedHits =
      if (isRand) {
        val pool = AbilityTargetingRules.randomCandidateTargets(ability, state.board, state.turn).toList().shuffled(random)
        pool.take(ability.randomCount.coerceIn(1, 4))
      } else {
        pickedTargets
      }

    val vfxOrigin = pieceCell
    val actualVfxHits = mutableListOf<BoardCell>()

    // NEW Timeline Rules: After selection is made, all skills on the timeline initiate sequentially!
    for (clip in skillClips) {
      val sk = clip.skillKind ?: continue
      when (sk) {
        TimelineSkillKind.ELIMINATION -> {
          val count = clip.targetCount.coerceIn(1, 6)
          val directValid =
            if (isRand) {
              resolvedHits.take(count)
            } else {
              resolvedHits.filter { cell ->
                val p = grid.getOrNull(cell.row)?.getOrNull(cell.col) ?: return@filter false
                val isRoyal = p.type == PieceType.QUEEN || p.type == PieceType.KING
                !isRoyal && p.type != PieceType.BARRICADE && p.color != state.turn
              }.take(count)
            }
          val targets =
            if (directValid.isNotEmpty() || isRand) {
              directValid
            } else {
              // Following skill after Swap/Teleport: find valid enemy non-royal near selected anchor/caster
              val anchor = resolvedHits.lastOrNull() ?: curCasterCell
              AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
                .sortedBy { kotlin.math.abs(it.row - anchor.row) + kotlin.math.abs(it.col - anchor.col) }
                .take(count)
            }
          targets.forEach { t ->
            applyLethalHitOnCell(t, grid, meta, kills, state.turn, deadPawns)
            actualVfxHits.add(t)
          }
        }

        TimelineSkillKind.SWAP -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val target =
            if (isRand) {
              pool.randomOrNull(random)
            } else {
              resolvedHits.firstOrNull { it in pool }
                ?: resolvedHits.lastOrNull()?.let { anchor ->
                  pool.minByOrNull { kotlin.math.abs(it.row - anchor.row) + kotlin.math.abs(it.col - anchor.col) }
                }
            }
          if (target != null) {
            val a = grid[curCasterCell.row][curCasterCell.col]
            val b = grid[target.row][target.col]
            grid[curCasterCell.row][curCasterCell.col] = b
            grid[target.row][target.col] = a
            val mA = meta.remove(curCasterCell)
            val mB = meta.remove(target)
            if (mA != null) meta[target] = mA
            if (mB != null) meta[curCasterCell] = mB
            curCasterCell = target
            actualVfxHits.add(target)
          }
        }

        TimelineSkillKind.TELEPORT -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val dst =
            if (isRand) {
              pool.randomOrNull(random)
            } else {
              val direct = resolvedHits.lastOrNull { it in pool }
              if (direct != null) {
                direct
              } else {
                // Following skill (e.g. after Elimination cleared a square, or clamped within debuffed range <= 3)
                val toward = resolvedHits.lastOrNull()
                if (toward != null) {
                  pool.minByOrNull { kotlin.math.abs(it.row - toward.row) + kotlin.math.abs(it.col - toward.col) }
                } else {
                  null
                }
              }
            }
          if (dst != null) {
            val moving = grid[curCasterCell.row][curCasterCell.col]
            if (moving != null) {
              grid[curCasterCell.row][curCasterCell.col] = null
              grid[dst.row][dst.col] = moving
              meta.remove(curCasterCell)?.let { meta[dst] = it }
              curCasterCell = dst
              actualVfxHits.add(dst)
            }
          }
        }

        TimelineSkillKind.DASH -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val dst =
            if (isRand) {
              pool.randomOrNull(random)
            } else {
              resolvedHits.firstOrNull { it in pool }
                ?: resolvedHits.lastOrNull()?.let { anchor ->
                  pool.minByOrNull { kotlin.math.abs(it.row - anchor.row) + kotlin.math.abs(it.col - anchor.col) }
                }
            }
          if (dst != null) {
            val dr = Integer.signum(dst.row - curCasterCell.row)
            val dc = Integer.signum(dst.col - curCasterCell.col)
            val steps = maxOf(kotlin.math.abs(dst.row - curCasterCell.row), kotlin.math.abs(dst.col - curCasterCell.col))
            var landCell = curCasterCell
            for (step in 1..steps) {
              val prevR = curCasterCell.row + dr * (step - 1)
              val nr = curCasterCell.row + dr * step
              val nc = curCasterCell.col + dc * step
              if (nr !in grid.indices || nc !in grid[nr].indices) break
              if (state.gameMode.isEightByEight &&
                ((prevR == 3 && nr == 4) || (prevR == 4 && nr == 3)) &&
                nc in nextHalfCols
              ) {
                break
              }
              val stepCell = BoardCell(nr, nc)
              val occ = grid[nr][nc]
              if (occ == null) {
                landCell = stepCell
                actualVfxHits.add(stepCell)
              } else {
                val isRoyal = occ.type == PieceType.QUEEN || occ.type == PieceType.KING
                if (occ.color != state.turn && occ.type != PieceType.BARRICADE && !isRoyal) {
                  val destroyed = applyLethalHitOnCell(stepCell, grid, meta, kills, state.turn, deadPawns)
                  actualVfxHits.add(stepCell)
                  if (destroyed) {
                    landCell = stepCell
                  } else {
                    break
                  }
                } else {
                  break
                }
              }
            }
            if (landCell != curCasterCell) {
              val moving = grid[curCasterCell.row][curCasterCell.col]
              if (moving != null) {
                grid[curCasterCell.row][curCasterCell.col] = null
                grid[landCell.row][landCell.col] = moving
                meta.remove(curCasterCell)?.let { meta[landCell] = it }
                curCasterCell = landCell
              }
            }
          }
        }

        TimelineSkillKind.SHIELD -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val count = clip.targetCount.coerceIn(1, 3)
          val targets =
            if (isRand) {
              pool.shuffled(random).take(count)
            } else {
              val direct = resolvedHits.filter { it in pool }.take(count)
              if (direct.isNotEmpty()) {
                direct
              } else {
                val anchor = resolvedHits.lastOrNull() ?: curCasterCell
                pool.sortedBy { kotlin.math.abs(it.row - anchor.row) + kotlin.math.abs(it.col - anchor.col) }.take(count)
              }
            }
          targets.forEach { t ->
            val cur = meta[t] ?: PieceMeta()
            meta[t] = cur.copy(secondLife = true)
            actualVfxHits.add(t)
          }
        }

        TimelineSkillKind.PULL -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val target =
            if (isRand) {
              pool.randomOrNull(random)
            } else {
              resolvedHits.firstOrNull { it in pool }
                ?: resolvedHits.lastOrNull()?.let { anchor ->
                  pool.minByOrNull { kotlin.math.abs(it.row - anchor.row) + kotlin.math.abs(it.col - anchor.col) }
                }
            }
          if (target != null) {
            val steps = clip.rangeSteps.coerceIn(1, 3)
            var curT: BoardCell = target
            actualVfxHits.add(target)
            for (step in 1..steps) {
              val dr =
                if (clip.throwBack) Integer.signum(curT.row - curCasterCell.row)
                else Integer.signum(curCasterCell.row - curT.row)
              val dc =
                if (clip.throwBack) Integer.signum(curT.col - curCasterCell.col)
                else Integer.signum(curCasterCell.col - curT.col)
              val nr = curT.row + dr
              val nc = curT.col + dc
              if (nr !in grid.indices || nc !in grid[nr].indices) break
              if (state.gameMode.isEightByEight &&
                ((curT.row == 3 && nr == 4) || (curT.row == 4 && nr == 3)) &&
                (nc in nextHalfCols || curT.col in nextHalfCols)
              ) {
                break
              }
              val nextCell = BoardCell(nr, nc)
              if (nextCell == curCasterCell || grid[nr][nc] != null) break
              curT = nextCell
            }
            if (curT != target) {
              val pulled = grid[target.row][target.col]
              grid[target.row][target.col] = null
              grid[curT.row][curT.col] = pulled
              meta.remove(target)?.let { meta[curT] = it }
              actualVfxHits.add(curT)
            }
          }
        }

        TimelineSkillKind.FREEZE -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val count = clip.targetCount.coerceIn(1, 3)
          val targets =
            if (isRand) {
              pool.shuffled(random).take(count)
            } else {
              val direct = resolvedHits.filter { it in pool }.take(count)
              if (direct.isNotEmpty()) {
                direct
              } else {
                val anchor = resolvedHits.lastOrNull() ?: curCasterCell
                pool.sortedBy { kotlin.math.abs(it.row - anchor.row) + kotlin.math.abs(it.col - anchor.col) }.take(count)
              }
            }
          val turns = clip.rangeSteps.coerceIn(1, 4)
          targets.forEach { t ->
            val cur = meta[t] ?: PieceMeta()
            meta[t] = cur.copy(frozenTurns = maxOf(cur.frozenTurns, turns))
            actualVfxHits.add(t)
          }
        }

        TimelineSkillKind.SPAWN -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val count = clip.targetCount.coerceIn(1, 4)
          val targets =
            if (isRand) pool.shuffled(random).take(count)
            else resolvedHits.filter { it in pool }.ifEmpty { pool.sortedBy { kotlin.math.abs(it.row - curCasterCell.row) + kotlin.math.abs(it.col - curCasterCell.col) } }.take(count)
          targets.forEach { t ->
            if (grid[t.row][t.col] == null) {
              grid[t.row][t.col] = Piece(state.turn, clip.spawnPieceType, customModelId = clip.customModelId)
              meta[t] = PieceMeta()
              actualVfxHits.add(t)
            }
          }
        }

        TimelineSkillKind.MORPH -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val target = if (isRand) pool.randomOrNull(random) else resolvedHits.firstOrNull { it in pool } ?: pool.firstOrNull()
          if (target != null) {
            val old = grid[target.row][target.col]
            if (old != null) {
              grid[target.row][target.col] = Piece(old.color, clip.spawnPieceType, customModelId = clip.customModelId)
              actualVfxHits.add(target)
            }
          }
        }

        TimelineSkillKind.CLONE -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val count = clip.targetCount.coerceIn(1, 3)
          val casterNow = grid[curCasterCell.row][curCasterCell.col]
          if (casterNow != null) {
            val targets =
              if (isRand) pool.shuffled(random).take(count)
              else resolvedHits.filter { it in pool }.ifEmpty { pool.sortedBy { kotlin.math.abs(it.row - curCasterCell.row) + kotlin.math.abs(it.col - curCasterCell.col) } }.take(count)
            targets.forEach { t ->
              if (grid[t.row][t.col] == null) {
                grid[t.row][t.col] = casterNow.copy()
                meta[t] = PieceMeta()
                actualVfxHits.add(t)
              }
            }
          }
        }

        TimelineSkillKind.SMITE -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val center = if (isRand) pool.randomOrNull(random) else resolvedHits.firstOrNull() ?: pool.firstOrNull()
          if (center != null) {
            val radius = clip.rangeSteps.coerceIn(1, 2)
            for (r in (center.row - radius)..(center.row + radius)) {
              for (c in (center.col - radius)..(center.col + radius)) {
                val p = grid.getOrNull(r)?.getOrNull(c) ?: continue
                val isRoyal = p.type == PieceType.QUEEN || p.type == PieceType.KING
                if (p.color != state.turn && p.type != PieceType.BARRICADE && p.type != PieceType.WALL && p.type != PieceType.GATE && !isRoyal) {
                  val cellHit = BoardCell(r, c)
                  applyLethalHitOnCell(cellHit, grid, meta, kills, state.turn, deadPawns)
                  actualVfxHits.add(cellHit)
                }
              }
            }
          }
        }

        TimelineSkillKind.BARRIER -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val count = clip.targetCount.coerceIn(1, 4)
          val targets =
            if (isRand) pool.shuffled(random).take(count)
            else resolvedHits.filter { it in pool }.ifEmpty { pool.sortedBy { kotlin.math.abs(it.row - curCasterCell.row) + kotlin.math.abs(it.col - curCasterCell.col) } }.take(count)
          targets.forEach { t ->
            if (grid[t.row][t.col] == null) {
              grid[t.row][t.col] = Piece(state.turn, PieceType.BARRICADE)
              meta[t] = PieceMeta()
              actualVfxHits.add(t)
            }
          }
        }

        TimelineSkillKind.CONVERT -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val target = if (isRand) pool.randomOrNull(random) else resolvedHits.firstOrNull { it in pool } ?: pool.firstOrNull()
          if (target != null) {
            val old = grid[target.row][target.col]
            if (old != null) {
              grid[target.row][target.col] = old.copy(color = state.turn)
              actualVfxHits.add(target)
            }
          }
        }

        TimelineSkillKind.REVIVE -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val dst = if (isRand) pool.randomOrNull(random) else resolvedHits.firstOrNull { it in pool } ?: pool.firstOrNull()
          if (dst != null && grid[dst.row][dst.col] == null) {
            val deadList = deadPawns.getOrPut(state.turn) { mutableListOf() }
            val revivedType = if (deadList.isNotEmpty()) {
              deadList.removeAt(deadList.lastIndex)
              PieceType.PAWN
            } else {
              clip.spawnPieceType
            }
            grid[dst.row][dst.col] = Piece(state.turn, revivedType, customModelId = clip.customModelId)
            meta[dst] = PieceMeta(isRewritten = true)
            actualVfxHits.add(dst)
          }
        }

        TimelineSkillKind.CLEANSE -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val count = clip.targetCount.coerceIn(1, 3)
          val targets =
            if (isRand) pool.shuffled(random).take(count)
            else resolvedHits.filter { it in pool }.ifEmpty { listOf(curCasterCell) }.take(count)
          targets.forEach { t ->
            val cur = meta[t] ?: PieceMeta()
            meta[t] = cur.copy(frozenTurns = 0, secondLife = true)
            actualVfxHits.add(t)
          }
        }

        TimelineSkillKind.CHAIN -> {
          val hops = clip.rangeSteps.coerceIn(1, 4)
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn).toMutableSet()
          var curNode =
            if (isRand) pool.randomOrNull(random)
            else resolvedHits.firstOrNull { it in pool } ?: pool.firstOrNull()
          var step = 0
          while (curNode != null && step < hops) {
            val targetNode = curNode
            pool.remove(targetNode)
            applyLethalHitOnCell(targetNode, grid, meta, kills, state.turn, deadPawns)
            actualVfxHits.add(targetNode)
            step++
            curNode =
              pool
                .filter { maxOf(kotlin.math.abs(it.row - targetNode.row), kotlin.math.abs(it.col - targetNode.col)) <= 3 }
                .minByOrNull { kotlin.math.abs(it.row - targetNode.row) + kotlin.math.abs(it.col - targetNode.col) }
          }
        }

        TimelineSkillKind.SNIPE -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val count = clip.targetCount.coerceIn(1, 4)
          val targets =
            if (isRand) pool.shuffled(random).take(count)
            else resolvedHits.filter { it in pool }.ifEmpty { pool.take(count) }.take(count)
          targets.forEach { t ->
            applyLethalHitOnCell(t, grid, meta, kills, state.turn, deadPawns)
            actualVfxHits.add(t)
          }
        }

        TimelineSkillKind.METEOR -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val center = if (isRand) pool.randomOrNull(random) else resolvedHits.firstOrNull() ?: pool.firstOrNull()
          if (center != null) {
            val radius = clip.rangeSteps.coerceIn(1, 2)
            for (r in (center.row - radius)..(center.row + radius)) {
              for (c in (center.col - radius)..(center.col + radius)) {
                val p = grid.getOrNull(r)?.getOrNull(c) ?: continue
                val isRoyal = p.type == PieceType.QUEEN || p.type == PieceType.KING
                if (p.color != state.turn && !isRoyal) {
                  val cellHit = BoardCell(r, c)
                  if (p.type == PieceType.BARRICADE || p.type == PieceType.WALL || p.type == PieceType.GATE) {
                    grid[r][c] = null
                    meta.remove(cellHit)
                  } else {
                    applyLethalHitOnCell(cellHit, grid, meta, kills, state.turn, deadPawns)
                  }
                  actualVfxHits.add(cellHit)
                }
              }
            }
          }
        }

        TimelineSkillKind.BLINK_KILL -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val target = if (isRand) pool.randomOrNull(random) else resolvedHits.firstOrNull { it in pool } ?: pool.firstOrNull()
          if (target != null) {
            val eliminated = applyLethalHitOnCell(target, grid, meta, kills, state.turn, deadPawns)
            actualVfxHits.add(target)
            if (eliminated && grid[target.row][target.col] == null) {
              val moving = grid[curCasterCell.row][curCasterCell.col]
              if (moving != null) {
                grid[curCasterCell.row][curCasterCell.col] = null
                grid[target.row][target.col] = moving
                meta.remove(curCasterCell)?.let { meta[target] = it }
                curCasterCell = target
              }
            }
          }
        }

        TimelineSkillKind.RALLY -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val count = clip.targetCount.coerceIn(1, 4)
          val targets =
            if (isRand) pool.shuffled(random).take(count)
            else resolvedHits.filter { it in pool }.ifEmpty { pool.take(count) }.take(count)
          (targets + curCasterCell).distinct().forEach { t ->
            val cur = meta[t] ?: PieceMeta()
            meta[t] = cur.copy(frozenTurns = 0, customCooldowns = emptyMap())
            actualVfxHits.add(t)
          }
        }

        TimelineSkillKind.SHATTER -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val count = clip.targetCount.coerceIn(1, 4)
          val targets =
            if (isRand) pool.shuffled(random).take(count)
            else resolvedHits.filter { it in pool }.ifEmpty { pool.take(count) }.take(count)
          targets.forEach { t ->
            val p = grid.getOrNull(t.row)?.getOrNull(t.col)
            if (p != null && p.type != PieceType.KING) {
              if (p.type == PieceType.BARRICADE || p.type == PieceType.WALL || p.type == PieceType.GATE) {
                grid[t.row][t.col] = null
                meta.remove(t)
              } else {
                val cur = meta[t]
                if (cur?.secondLife == true) {
                  meta[t] = cur.copy(secondLife = false)
                } else {
                  meta[t] = (cur ?: PieceMeta()).copy(frozenTurns = maxOf(cur?.frozenTurns ?: 0, 1))
                }
              }
              actualVfxHits.add(t)
            }
          }
        }

        TimelineSkillKind.VORTEX -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val center =
            (if (isRand) pool.randomOrNull(random) else resolvedHits.firstOrNull() ?: pool.firstOrNull())
              ?: curCasterCell
          val radius = clip.rangeSteps.coerceIn(1, 2)
          val candidates = mutableListOf<Pair<BoardCell, Int>>()
          for (r in (center.row - radius)..(center.row + radius)) {
            for (c in (center.col - radius)..(center.col + radius)) {
              if (r !in grid.indices || c !in grid[r].indices) continue
              val cell = BoardCell(r, c)
              if (cell == center || cell == curCasterCell) continue
              val p = grid[r][c] ?: continue
              if (p.color != state.turn && p.type != PieceType.KING && p.type != PieceType.BARRICADE && p.type != PieceType.WALL && p.type != PieceType.GATE) {
                val dist = kotlin.math.abs(r - center.row) + kotlin.math.abs(c - center.col)
                candidates.add(cell to dist)
              }
            }
          }
          candidates.sortedBy { it.second }.forEach { (cell, _) ->
            val nr = cell.row + Integer.signum(center.row - cell.row)
            val nc = cell.col + Integer.signum(center.col - cell.col)
            if (nr in grid.indices && nc in grid[nr].indices && grid[nr][nc] == null) {
              grid[nr][nc] = grid[cell.row][cell.col]
              grid[cell.row][cell.col] = null
              meta.remove(cell)?.let { meta[BoardCell(nr, nc)] = it }
              actualVfxHits.add(BoardCell(nr, nc))
            }
          }
        }

        TimelineSkillKind.SHOCKWAVE -> {
          val origin = curCasterCell
          val radius = clip.rangeSteps.coerceIn(1, 2)
          val candidates = mutableListOf<Pair<BoardCell, Int>>()
          for (r in (origin.row - radius)..(origin.row + radius)) {
            for (c in (origin.col - radius)..(origin.col + radius)) {
              if (r !in grid.indices || c !in grid[r].indices) continue
              val cell = BoardCell(r, c)
              if (cell == origin) continue
              val p = grid[r][c] ?: continue
              if (p.color != state.turn && p.type != PieceType.KING && p.type != PieceType.BARRICADE && p.type != PieceType.WALL && p.type != PieceType.GATE) {
                val dist = kotlin.math.abs(r - origin.row) + kotlin.math.abs(c - origin.col)
                candidates.add(cell to dist)
              }
            }
          }
          candidates.sortedByDescending { it.second }.forEach { (cell, _) ->
            val nr = cell.row + Integer.signum(cell.row - origin.row)
            val nc = cell.col + Integer.signum(cell.col - origin.col)
            if (nr in grid.indices && nc in grid[nr].indices && grid[nr][nc] == null) {
              grid[nr][nc] = grid[cell.row][cell.col]
              grid[cell.row][cell.col] = null
              meta.remove(cell)?.let { meta[BoardCell(nr, nc)] = it }
              actualVfxHits.add(BoardCell(nr, nc))
            }
          }
        }

        TimelineSkillKind.EXECUTE -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val count = clip.targetCount.coerceIn(1, 3)
          val targets =
            if (isRand) pool.shuffled(random).take(count)
            else resolvedHits.filter { it in pool }.ifEmpty { pool.take(count) }.take(count)
          targets.forEach { t ->
            // Execute bypasses 2nd-Life shield!
            meta[t]?.let { meta[t] = it.copy(secondLife = false) }
            applyLethalHitOnCell(t, grid, meta, kills, state.turn, deadPawns)
            actualVfxHits.add(t)
          }
        }

        TimelineSkillKind.RECALL -> {
          val pool = AbilityTargetingRules.targetPoolForSkill(clip, grid.map { it.toList() }, curCasterCell, state.turn)
          val ally = if (isRand) pool.randomOrNull(random) else resolvedHits.firstOrNull { it in pool } ?: pool.firstOrNull()
          val adjEmpty =
            (-1..1).flatMap { dr ->
              (-1..1).mapNotNull { dc ->
                if (dr == 0 && dc == 0) null
                else {
                  val nr = curCasterCell.row + dr
                  val nc = curCasterCell.col + dc
                  if (nr in grid.indices && nc in grid[nr].indices && grid[nr][nc] == null) BoardCell(nr, nc) else null
                }
              }
            }.firstOrNull()
          if (ally != null && adjEmpty != null) {
            val moving = grid[ally.row][ally.col]
            if (moving != null) {
              grid[ally.row][ally.col] = null
              grid[adjEmpty.row][adjEmpty.col] = moving
              meta.remove(ally)?.let { meta[adjEmpty] = it }
              actualVfxHits.add(adjEmpty)
            }
          }
        }
      }
    }

    // Apply per-piece custom cooldown for this ability ID
    val cdTurns = ability.cooldown.coerceAtLeast(0)
    if (cdTurns > 0) {
      val cur = meta[curCasterCell] ?: PieceMeta()
      val nextCustomCds = cur.customCooldowns.toMutableMap().apply { put(ability.id, cdTurns) }
      meta[curCasterCell] = cur.copy(
        customCooldowns = nextCustomCds,
        castCooldownKeysThisTurn = cur.castCooldownKeysThisTurn + "custom:${ability.id}",
      )
    }

    val nextSeq = state.vfxSeq + 1L
    val nextState =
      state.copy(
        halfBarrierCols = nextHalfCols,
        deadPawnRecords = deadPawns.mapValues { it.value.toList() },
        lastCustomSkillVfx =
          CustomSkillVfxEvent(
            id = nextSeq,
            fromCell = vfxOrigin,
            hitCells = actualVfxHits.ifEmpty { resolvedHits }.ifEmpty { listOf(curCasterCell) },
            ability = ability,
            endCell = curCasterCell,
          ),
        vfxSeq = nextSeq,
      )
    return finalizeAbilityState(
      state = nextState,
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = kills,
      customModels = customModels,
    )
  }

  // --- Hidden Dev-Accessible King Rogue Mode (10 Secret HP, 3 Rogue Abilities) ---

  fun activateKingRogueMode(
    state: MultiSnapshot,
    kingCell: BoardCell,
  ): MultiSnapshot? {
    if (!state.arcaneMode || state.isTerminal) return null
    if (state.gameMode == GameMode.MEDIEVAL || state.gameMode == GameMode.CHECKERS) return null
    val king = state.board.getOrNull(kingCell.row)?.getOrNull(kingCell.col) ?: return null
    if (king.color != state.turn || king.type != PieceType.KING) return null
    if (king.color in state.rogueColors) return null

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val vanished = mutableListOf<PieceType>()
    for (r in grid.indices) {
      for (c in grid[r].indices) {
        val p = grid[r][c] ?: continue
        if (p.color == king.color && p.type != PieceType.KING) {
          vanished.add(p.type)
          grid[r][c] = null
          meta.remove(BoardCell(r, c))
        }
      }
    }
    meta[kingCell] = (meta[kingCell] ?: PieceMeta()).copy(hp = 10)
    val updatedBoard = grid.map { it.toList() }
    val nextS2 =
      state.snapshot2P?.let { s2 ->
        val oppChk = ChessEngine.isKingInCheck(updatedBoard, s2.turn, state.halfBarrierCols)
        s2.copy(
          board = updatedBoard,
          inCheckColor = if (oppChk) s2.turn else null,
        )
      }
    val nextInCheck =
      state.activePlayers
        .filter { it !in state.eliminatedPlayers && it != king.color }
        .filter {
          if (state.gameMode.isEightByEight) ChessEngine.isKingInCheck(updatedBoard, it, state.halfBarrierCols)
          else isKingInCheckMulti(state.gameMode, updatedBoard, it, state.activePlayers, state.eliminatedPlayers, state.halfBarrierCols)
        }
        .toSet()

    return state.copy(
      board = updatedBoard,
      cellMeta = meta,
      snapshot2P = nextS2,
      inCheckColors = nextInCheck,
      rogueColors = state.rogueColors + king.color,
      vanishedAlliesByColor = state.vanishedAlliesByColor + (king.color to vanished),
    )
  }

  fun rogueAnnihilateTargets(state: MultiSnapshot, kingCell: BoardCell): Set<BoardCell> {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return emptySet()
    val king = state.board.getOrNull(kingCell.row)?.getOrNull(kingCell.col) ?: return emptySet()
    if (king.color != state.turn || king.type != PieceType.KING || king.color !in state.rogueColors) {
      return emptySet()
    }
    val res = mutableSetOf<BoardCell>()
    for (r in state.board.indices) {
      for (c in state.board[r].indices) {
        val cell = BoardCell(r, c)
        if (cell == kingCell) continue
        val occ = state.board[r][c]
        if (occ?.type == PieceType.KING) continue
        res.add(cell)
      }
    }
    return res
  }

  fun executeRogueAnnihilateBeam(
    state: MultiSnapshot,
    kingCell: BoardCell,
    targetCell: BoardCell,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
  ): MultiSnapshot? {
    if (targetCell !in rogueAnnihilateTargets(state, kingCell)) return null
    val king = state.board[kingCell.row][kingCell.col] ?: return null
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val kills = state.killsByColor.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()

    val dr = (targetCell.row - kingCell.row).toFloat()
    val dc = (targetCell.col - kingCell.col).toFloat()
    val len = hypot(dr, dc).coerceAtLeast(1f)
    val ur = dr / len
    val uc = dc / len

    val wakeCells = mutableListOf<BoardCell>()
    for (r in grid.indices) {
      for (c in grid[r].indices) {
        val vr = (r - kingCell.row).toFloat()
        val vc = (c - kingCell.col).toFloat()
        val proj = vr * ur + vc * uc
        val perp = kotlin.math.abs(vr * (-uc) + vc * ur)
        if (proj >= 0.4f && perp <= 1.55f) {
          val cell = BoardCell(r, c)
          wakeCells.add(cell)
          val occ = grid[r][c]
          if (occ != null && occ.type != PieceType.KING) {
            if (occ.type == PieceType.PAWN) {
              deadPawns.getOrPut(occ.color) { mutableListOf() }.add(
                DeadPawnRecord(deathCell = cell, prevCell = meta[cell]?.prevSpot)
              )
            }
            if (occ.color != king.color && occ.type != PieceType.BARRICADE) {
              kills[king.color] = (kills[king.color] ?: 0) + 1
            }
            grid[r][c] = null
            meta.remove(cell)
          }
        }
      }
    }

    // Teleport King onto the selected target square
    val kingMeta = meta.remove(kingCell)
    grid[kingCell.row][kingCell.col] = null
    grid[targetCell.row][targetCell.col] = king
    if (kingMeta != null) meta[targetCell] = kingMeta

    val nextSeq = state.vfxSeq + 1L
    return finalizeAbilityState(
      state =
        state.copy(
          lastMoveFrom = kingCell,
          lastMoveTo = targetCell,
          deadPawnRecords = deadPawns.mapValues { it.value.toList() },
          lastRogueAnnihilateVfx =
            RogueAnnihilateVfxEvent(
              id = nextSeq,
              fromCell = kingCell,
              toCell = targetCell,
              wakeCells = wakeCells,
            ),
          vfxSeq = nextSeq,
        ),
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = kills,
      customModels = customModels,
    )
  }

  fun canUseRogueTakeover(state: MultiSnapshot, kingCell: BoardCell): Boolean {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return false
    val king = state.board.getOrNull(kingCell.row)?.getOrNull(kingCell.col) ?: return false
    if (king.color != state.turn || king.type != PieceType.KING || king.color !in state.rogueColors) {
      return false
    }
    return state.board.indices.any { r ->
      state.board[r].indices.any { c ->
        val p = state.board[r][c]
        p != null && p.type != PieceType.KING && p.type != PieceType.BARRICADE
      }
    }
  }

  fun executeRogueTakeover(
    state: MultiSnapshot,
    kingCell: BoardCell,
    random: Random = Random.Default,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
  ): MultiSnapshot? {
    if (!canUseRogueTakeover(state, kingCell)) return null
    val king = state.board[kingCell.row][kingCell.col] ?: return null
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val kills = state.killsByColor.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()

    val candidates = mutableListOf<BoardCell>()
    for (r in grid.indices) {
      for (c in grid[r].indices) {
        val p = grid[r][c] ?: continue
        if (p.type != PieceType.KING && p.type != PieceType.BARRICADE) {
          candidates.add(BoardCell(r, c))
        }
      }
    }
    val dropped = candidates.shuffled(random).take(4)
    for (cell in dropped) {
      val occ = grid[cell.row][cell.col] ?: continue
      if (occ.type == PieceType.PAWN) {
        deadPawns.getOrPut(occ.color) { mutableListOf() }.add(
          DeadPawnRecord(deathCell = cell, prevCell = meta[cell]?.prevSpot)
        )
      }
      if (occ.color != king.color) {
        kills[king.color] = (kills[king.color] ?: 0) + 1
      }
      grid[cell.row][cell.col] = null
      meta.remove(cell)
    }

    val nextSeq = state.vfxSeq + 1L
    return finalizeAbilityState(
      state =
        state.copy(
          deadPawnRecords = deadPawns.mapValues { it.value.toList() },
          lastRogueTakeoverVfx = RogueTakeoverVfxEvent(id = nextSeq, droppedCells = dropped),
          vfxSeq = nextSeq,
        ),
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = kills,
      customModels = customModels,
    )
  }

  fun rogueHurlTargets(state: MultiSnapshot, kingCell: BoardCell): Set<BoardCell> {
    if (!state.arcaneMode || state.isTerminal || state.abilityUsedThisTurn) return emptySet()
    val king = state.board.getOrNull(kingCell.row)?.getOrNull(kingCell.col) ?: return emptySet()
    if (king.color != state.turn || king.type != PieceType.KING || king.color !in state.rogueColors) {
      return emptySet()
    }
    val res = mutableSetOf<BoardCell>()
    for (r in state.board.indices) {
      for (c in state.board[r].indices) {
        val cell = BoardCell(r, c)
        if (cell == kingCell) continue
        val dr = kotlin.math.abs(r - kingCell.row)
        val dc = kotlin.math.abs(c - kingCell.col)
        val isHorizontal = r == kingCell.row
        val isDiagonal = dr == dc && dr > 0
        if (!isHorizontal && !isDiagonal) continue
        val occ = state.board[r][c] ?: continue
        if (occ.color != king.color && occ.type != PieceType.KING && occ.type != PieceType.BARRICADE) {
          res.add(cell)
        }
      }
    }
    return res
  }

  fun executeRogueHurl(
    state: MultiSnapshot,
    kingCell: BoardCell,
    targetCell: BoardCell,
    random: Random = Random.Default,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
  ): MultiSnapshot? {
    if (targetCell !in rogueHurlTargets(state, kingCell)) return null
    val king = state.board[kingCell.row][kingCell.col] ?: return null
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val kills = state.killsByColor.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()

    val occ = grid[targetCell.row][targetCell.col] ?: return null
    if (occ.type == PieceType.KING) return null
    if (occ.type == PieceType.PAWN) {
      deadPawns.getOrPut(occ.color) { mutableListOf() }.add(
        DeadPawnRecord(deathCell = targetCell, prevCell = meta[targetCell]?.prevSpot)
      )
    }
    if (occ.color != king.color) {
      kills[king.color] = (kills[king.color] ?: 0) + 1
    }
    grid[targetCell.row][targetCell.col] = null
    meta.remove(targetCell)

    val fallbackPool =
      listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.PAWN)
    val pool = state.vanishedAlliesByColor[king.color]?.takeIf { it.isNotEmpty() } ?: fallbackPool
    val hurledPiece = Piece(king.color, pool[random.nextInt(pool.size)])
    val spawnEdgeCell =
      if (targetCell.col >= kingCell.col) BoardCell(targetCell.row, state.gridCols + 1)
      else BoardCell(targetCell.row, -2)

    val nextSeq = state.vfxSeq + 1L
    return finalizeAbilityState(
      state =
        state.copy(
          deadPawnRecords = deadPawns.mapValues { it.value.toList() },
          lastRogueHurlVfx =
            RogueHurlVfxEvent(
              id = nextSeq,
              spawnEdgeCell = spawnEdgeCell,
              targetCell = targetCell,
              hurledPiece = hurledPiece,
            ),
          vfxSeq = nextSeq,
        ),
      updatedBoard = grid.map { it.toList() },
      updatedMeta = meta,
      nextKills = kills,
      customModels = customModels,
    )
  }

  private inline fun withPieceCooldown(
    meta: MutableMap<BoardCell, PieceMeta>,
    pieceCell: BoardCell,
    castKey: String,
    update: (AbilityCooldownState) -> AbilityCooldownState,
  ) {
    val cur = meta[pieceCell] ?: PieceMeta()
    meta[pieceCell] = cur.copy(
      cooldowns = update(cur.cooldowns),
      castCooldownKeysThisTurn = cur.castCooldownKeysThisTurn + castKey,
    )
  }

  private fun finalizeAbilityState(
    state: MultiSnapshot,
    updatedBoard: List<List<Piece?>>,
    updatedMeta: Map<BoardCell, PieceMeta>,
    nextKills: Map<PieceColor, Int>,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
  ): MultiSnapshot {
    val nextUsedCount = state.abilitiesUsedThisTurn + 1
    if (state.gameMode.isEightByEight) {
      val s2 = state.snapshot2P ?: return state
      val oppColor = state.turn.opposite
      val oppInCheck = ChessEngine.isKingInCheck(updatedBoard, oppColor, state.halfBarrierCols, customModels)
      val nextS2 =
        s2.copy(
          board = updatedBoard,
          inCheckColor = if (oppInCheck) oppColor else null,
        )
      return state.copy(
        board = updatedBoard,
        cellMeta = updatedMeta,
        inCheckColors = if (oppInCheck) setOf(oppColor) else emptySet(),
        snapshot2P = nextS2,
        killsByColor = nextKills,
        abilitiesUsedThisTurn = nextUsedCount,
      )
    }

    if (state.gameMode == GameMode.MEDIEVAL || state.gameMode == GameMode.CHECKERS) {
      return state.copy(
        board = updatedBoard,
        cellMeta = updatedMeta,
        killsByColor = nextKills,
        abilitiesUsedThisTurn = nextUsedCount,
      )
    }

    val inCheckSet =
      state.activePlayers
        .filter { it !in state.eliminatedPlayers }
        .filter {
          isKingInCheckMulti(
            state.gameMode,
            updatedBoard,
            it,
            state.activePlayers,
            state.eliminatedPlayers,
            state.halfBarrierCols,
          )
        }
        .toSet()

    return state.copy(
      board = updatedBoard,
      cellMeta = updatedMeta,
      inCheckColors = inCheckSet,
      killsByColor = nextKills,
      abilitiesUsedThisTurn = nextUsedCount,
    )
  }

  private fun tickCooldownsForMover(
    meta: Map<BoardCell, PieceMeta>,
    board: List<List<Piece?>>,
    mover: PieceColor,
  ): Map<BoardCell, PieceMeta> {
    if (meta.isEmpty()) return meta
    val next = meta.toMutableMap()
    for ((cell, curMeta) in meta) {
      val p = board.getOrNull(cell.row)?.getOrNull(cell.col) ?: continue
      if (p.color != mover) continue
      val cur = curMeta.cooldowns
      val castKeys = curMeta.castCooldownKeysThisTurn
      fun dec(key: String, v: Int): Int = if (key in castKeys) v else (v - 1).coerceAtLeast(0)
      val ticked =
        AbilityCooldownState(
          sacrificeCooldown = dec("sacrifice", cur.sacrificeCooldown),
          recruitCooldown = dec("recruit", cur.recruitCooldown),
          upgradeCooldown = dec("upgrade", cur.upgradeCooldown),
          barricadeCooldown = dec("barricade", cur.barricadeCooldown),
          enforgeCooldown = dec("enforge", cur.enforgeCooldown),
          dropoffCooldown = dec("dropoff", cur.dropoffCooldown),
          switchCooldown = dec("switch", cur.switchCooldown),
          splitChessCooldown = dec("split", cur.splitChessCooldown),
          bombardmentCooldown = dec("bombard", cur.bombardmentCooldown),
          kingRewriteCooldown = dec("rewrite", cur.kingRewriteCooldown),
          clearanceCooldown = dec("clearance", cur.clearanceCooldown),
          summonPawnCooldown = dec("summon_pawn", cur.summonPawnCooldown),
          summonRookCooldown = dec("summon_rook", cur.summonRookCooldown),
          summonBishopCooldown = dec("summon_bishop", cur.summonBishopCooldown),
          summonKnightCooldown = dec("summon_knight", cur.summonKnightCooldown),
          replenishCooldown = dec("replenish", cur.replenishCooldown),
          bishopSnipeCooldown = dec("bishop_snipe", cur.bishopSnipeCooldown),
          bishopSwitchCooldown = dec("bishop_switch", cur.bishopSwitchCooldown),
          bishopStraightCooldown = dec("bishop_straight", cur.bishopStraightCooldown),
          fortitudeCooldown = dec("fortitude", cur.fortitudeCooldown),
          halfLineCooldown = dec("half_line", cur.halfLineCooldown),
          rookTeleportCooldown = dec("rook_teleport", cur.rookTeleportCooldown),
          trampleCooldown = dec("trample", cur.trampleCooldown),
        )
      val nextCustomCds =
        curMeta.customCooldowns.mapValues { (abId, v) ->
          dec("custom:$abId", v)
        }.filterValues { it > 0 }
      val nextFrozen = (curMeta.frozenTurns - 1).coerceAtLeast(0)
      if (ticked != cur || nextCustomCds != curMeta.customCooldowns || castKeys.isNotEmpty() || curMeta.frozenTurns > 0) {
        next[cell] =
          curMeta.copy(
            cooldowns = ticked,
            customCooldowns = nextCustomCds,
            castCooldownKeysThisTurn = emptySet(),
            frozenTurns = nextFrozen,
          )
      }
    }
    return next
  }

  private fun tickHorseRegenForMover(
    meta: Map<BoardCell, PieceMeta>,
    board: List<List<Piece?>>,
    mover: PieceColor,
  ): Map<BoardCell, PieceMeta> {
    if (meta.isEmpty()) return meta
    val next = meta.toMutableMap()
    for ((cell, m) in meta) {
      val p = board.getOrNull(cell.row)?.getOrNull(cell.col) ?: continue
      if (p.color == mover && p.type == PieceType.HORSE && !m.hasRider && m.riderRegenTurns > 0) {
        val rem = m.riderRegenTurns - 1
        next[cell] = m.copy(hasRider = rem == 0, riderRegenTurns = rem)
      }
    }
    return next
  }

  // =========================================================================
  // 3-Player Hexagonal Geometry & Moves (106-Hex 3-Way Symmetric Board)
  // =========================================================================

  private val HEX_ORTHO_DIRS = listOf(
    1 to 0, -1 to 0, 0 to -1, 1 to -1, 0 to 1, -1 to 1,
  )

  private val HEX_DIAG_DIRS = listOf(
    1 to -2, -1 to 2, 2 to -1, -2 to 1, -1 to -1, 1 to 1,
  )

  private val HEX_KNIGHT_DIRS = listOf(
    2 to 1, 1 to 2, -1 to 3, -2 to 3, -3 to 2, -3 to 1,
    -2 to -1, -1 to -2, 1 to -3, 2 to -3, 3 to -2, 3 to -1,
  )

  fun hexQMin(row: Int): Int {
    val r = row - 6
    return maxOf(-6, -5 - r)
  }

  fun hexQMax(row: Int): Int {
    val r = row - 6
    return minOf(5, 6 - r)
  }

  fun hexRowSize(row: Int): Int =
    if (row in 0 until HEX_ROWS) hexQMax(row) - hexQMin(row) + 1 else 0

  fun isValidHexCell(row: Int, col: Int): Boolean =
    row in 0 until HEX_ROWS && col in 0 until hexRowSize(row)

  fun cellToAxial(cell: BoardCell): Pair<Int, Int> {
    val r = cell.row - 6
    val q = hexQMin(cell.row) + cell.col
    return q to r
  }

  fun axialToCell(q: Int, r: Int): BoardCell? {
    val s = -q - r
    if (q !in -6..5 || r !in -6..5 || s !in -6..5) return null
    val row = r + 6
    val col = q - hexQMin(row)
    return if (isValidHexCell(row, col)) BoardCell(row, col) else null
  }

  private fun rotateHexClockwise(cell: BoardCell): BoardCell {
    val (q, r) = cellToAxial(cell)
    val s = -q - r
    // +120 deg clockwise in screen space: (q', r', s') = (s, q, r)
    return axialToCell(s, q) ?: cell
  }

  private fun rotateDirForColor(dq: Int, dr: Int, color: PieceColor): Pair<Int, Int> =
    when (color) {
      PieceColor.GREEN -> (-dq - dr) to dq
      PieceColor.RED -> dr to (-dq - dr)
      else -> dq to dr
    }

  fun hexCellCenter(cell: BoardCell): Pair<Float, Float> {
    val (q, r) = cellToAxial(cell)
    val x = 1.7320508f * (q + r * 0.5f)
    val y = 1.5f * r
    return x to y
  }

  private fun crossesHalfSeam(
    gameMode: GameMode,
    from: BoardCell,
    to: BoardCell,
    blockedCols: Set<Int>,
  ): Boolean {
    if (blockedCols.isEmpty()) return false
    val topRow = if (gameMode.isEightByEight) 3 else 5
    val bottomRow = topRow + 1
    val crosses = (from.row <= topRow && to.row >= bottomRow) || (from.row >= bottomRow && to.row <= topRow)
    if (!crosses) return false
    if (gameMode == GameMode.DUEL_3P) {
      return (from.row in topRow..bottomRow && from.col in blockedCols) ||
        (to.row in topRow..bottomRow && to.col in blockedCols) ||
        (from.col in blockedCols || to.col in blockedCols)
    }
    if (from.col == to.col) return from.col in blockedCols
    val dc = if (to.col > from.col) 1 else if (to.col < from.col) -1 else 0
    if (dc == 0) return from.col in blockedCols
    return if (from.row <= topRow) {
      val cTop = from.col + dc * kotlin.math.abs(topRow - from.row)
      val cBot = cTop + dc
      (cTop in blockedCols) || (cBot in blockedCols)
    } else {
      val cBot = from.col + dc * kotlin.math.abs(bottomRow - from.row)
      val cTop = cBot + dc
      (cBot in blockedCols) || (cTop in blockedCols)
    }
  }

  private fun pseudoMoves3P(
    board: List<List<Piece?>>,
    cell: BoardCell,
    piece: Piece,
    blockedHalfCols: Set<Int> = emptySet(),
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): List<MultiMove> {
    val moves = mutableListOf<MultiMove>()
    val (q, r) = cellToAxial(cell)
    val s = -q - r

    when (piece.type) {
      PieceType.PAWN -> {
        val isStart =
          when (piece.color) {
            PieceColor.BLUE -> r == 4
            PieceColor.GREEN -> s == 4
            PieceColor.RED -> q == 4
            else -> false
          }
        fun isPromoAxial(tq: Int, tr: Int): Boolean {
          val ts = -tq - tr
          return when (piece.color) {
            PieceColor.BLUE -> tr == -6 || tq == 5 || ts == 5
            PieceColor.GREEN -> ts == -6 || tr == 5 || tq == 5
            PieceColor.RED -> tq == -6 || tr == 5 || ts == 5
            else -> false
          }
        }

        // 2 forward-orthogonal step directions
        val baseSteps = listOf(0 to -1, 1 to -1)
        for ((bdq, bdr) in baseSteps) {
          val (dq, dr) = rotateDirForColor(bdq, bdr, piece.color)
          val one = axialToCell(q + dq, r + dr) ?: continue
          if (board[one.row][one.col] == null && !crossesHalfSeam(GameMode.DUEL_3P, cell, one, blockedHalfCols)) {
            val promo = if (isPromoAxial(q + dq, r + dr)) PieceType.QUEEN else null
            moves.add(MultiMove(cell, one, piece, promotion = promo))
            if (isStart) {
              val two = axialToCell(q + 2 * dq, r + 2 * dr)
              if (two != null && board[two.row][two.col] == null &&
                !crossesHalfSeam(GameMode.DUEL_3P, one, two, blockedHalfCols)
              ) {
                moves.add(MultiMove(cell, two, piece))
              }
            }
          }
        }

        // 3 forward-diagonal capture directions
        val baseCaps = listOf(-1 to -1, 1 to -2, 2 to -1)
        for ((bdq, bdr) in baseCaps) {
          val (dq, dr) = rotateDirForColor(bdq, bdr, piece.color)
          val cap = axialToCell(q + dq, r + dr) ?: continue
          if (crossesHalfSeam(GameMode.DUEL_3P, cell, cap, blockedHalfCols)) continue
          val occupant = board[cap.row][cap.col]
          if (occupant != null && occupant.color != piece.color) {
            val promo = if (isPromoAxial(q + dq, r + dr)) PieceType.QUEEN else null
            moves.add(MultiMove(cell, cap, piece, capturedPiece = occupant, promotion = promo))
          }
        }
      }

      PieceType.ROOK,
      PieceType.ENHANCED_ROOK -> addHexSlidingRays(board, cell, piece, HEX_ORTHO_DIRS, moves, blockedHalfCols)

      PieceType.BISHOP,
      PieceType.ENHANCED_BISHOP -> addHexSlidingRays(board, cell, piece, HEX_DIAG_DIRS, moves, blockedHalfCols)

      PieceType.QUEEN -> {
        addHexSlidingRays(board, cell, piece, HEX_ORTHO_DIRS, moves, blockedHalfCols)
        addHexSlidingRays(board, cell, piece, HEX_DIAG_DIRS, moves, blockedHalfCols)
      }

      PieceType.KNIGHT,
      PieceType.HORSE -> {
        for ((dq, dr) in HEX_KNIGHT_DIRS) {
          val target = axialToCell(q + dq, r + dr) ?: continue
          val occupant = board[target.row][target.col]
          if (occupant == null || occupant.color != piece.color) {
            moves.add(MultiMove(cell, target, piece, capturedPiece = occupant))
          }
        }
      }

      PieceType.KING -> {
        for ((dq, dr) in HEX_ORTHO_DIRS) {
          val target = axialToCell(q + dq, r + dr) ?: continue
          if (crossesHalfSeam(GameMode.DUEL_3P, cell, target, blockedHalfCols)) continue
          val occupant = board[target.row][target.col]
          if (occupant == null || occupant.color != piece.color) {
            moves.add(MultiMove(cell, target, piece, capturedPiece = occupant))
          }
        }
      }

      PieceType.BARRICADE,
      PieceType.CARRIAGE,
      PieceType.WALL,
      PieceType.GATE,
      PieceType.MEDIC,
      PieceType.ARCHER,
      PieceType.CHECKER_MAN,
      PieceType.CHECKER_KING,
      PieceType.CUSTOM -> {}
    }

    val uProfile = universalMovements[piece.type]
    if (uProfile != null) {
      val seen = moves.map { it.to }.toMutableSet()
      val uMoves = mutableListOf<MultiMove>()
      if (uProfile.slideOrthogonal) addHexSlidingRays(board, cell, piece, HEX_ORTHO_DIRS, uMoves, blockedHalfCols)
      if (uProfile.slideDiagonal) addHexSlidingRays(board, cell, piece, HEX_DIAG_DIRS, uMoves, blockedHalfCols)
      if (uProfile.knightLeaps) {
        for ((dq, dr) in HEX_KNIGHT_DIRS) {
          val target = axialToCell(q + dq, r + dr) ?: continue
          val occ = board[target.row][target.col]
          if (occ == null || occ.color != piece.color) uMoves.add(MultiMove(cell, target, piece, capturedPiece = occ))
        }
      }
      uMoves.forEach { if (seen.add(it.to)) moves.add(it) }
    }

    return moves
  }

  private fun addHexSlidingRays(
    board: List<List<Piece?>>,
    start: BoardCell,
    piece: Piece,
    dirs: List<Pair<Int, Int>>,
    out: MutableList<MultiMove>,
    blockedHalfCols: Set<Int> = emptySet(),
  ) {
    val (sq, sr) = cellToAxial(start)
    for ((dq, dr) in dirs) {
      var prevCell = start
      var curQ = sq + dq
      var curR = sr + dr
      while (true) {
        val nextCell = axialToCell(curQ, curR) ?: break
        if (crossesHalfSeam(GameMode.DUEL_3P, prevCell, nextCell, blockedHalfCols)) break
        val occupant = board[nextCell.row][nextCell.col]
        if (occupant == null) {
          out.add(MultiMove(start, nextCell, piece))
        } else {
          if (occupant.color != piece.color) {
            out.add(MultiMove(start, nextCell, piece, capturedPiece = occupant))
          }
          break
        }
        prevCell = nextCell
        curQ += dq
        curR += dr
      }
    }
  }

  // =========================================================================
  // 4-Player 12x12 Square Board Moves
  // =========================================================================

  private fun isValid4PCell(row: Int, col: Int): Boolean =
    row in 0 until FOUR_P_SIZE && col in 0 until FOUR_P_SIZE

  private fun pseudoMoves4P(
    board: List<List<Piece?>>,
    cell: BoardCell,
    piece: Piece,
    blockedHalfCols: Set<Int> = emptySet(),
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): List<MultiMove> {
    val moves = mutableListOf<MultiMove>()

    when (piece.type) {
      PieceType.PAWN -> {
        val (dr, dc, isStart, isPromo) =
          when (piece.color) {
            PieceColor.BLUE -> Quad(-1, 0, cell.row == 10, { r: Int, _: Int -> r == 0 })
            PieceColor.GREEN -> Quad(0, 1, cell.col == 1, { _: Int, c: Int -> c == 11 })
            PieceColor.RED -> Quad(1, 0, cell.row == 1, { r: Int, _: Int -> r == 11 })
            PieceColor.SKY_BLUE -> Quad(0, -1, cell.col == 10, { _: Int, c: Int -> c == 0 })
            else -> Quad(-1, 0, false, { r: Int, _: Int -> r == 0 })
          }

        val one = BoardCell(cell.row + dr, cell.col + dc)
        if (isValid4PCell(one.row, one.col) && board[one.row][one.col] == null &&
          !crossesHalfSeam(GameMode.DUEL_4P, cell, one, blockedHalfCols)
        ) {
          val promo = if (isPromo(one.row, one.col)) PieceType.QUEEN else null
          moves.add(MultiMove(cell, one, piece, promotion = promo))
          if (isStart) {
            val two = BoardCell(cell.row + 2 * dr, cell.col + 2 * dc)
            if (isValid4PCell(two.row, two.col) && board[two.row][two.col] == null &&
              !crossesHalfSeam(GameMode.DUEL_4P, one, two, blockedHalfCols)
            ) {
              moves.add(MultiMove(cell, two, piece))
            }
          }
        }

        val perpOffsets =
          if (dr != 0) listOf(dr to -1, dr to 1) else listOf(-1 to dc, 1 to dc)
        for ((pr, pc) in perpOffsets) {
          val cap = BoardCell(cell.row + pr, cell.col + pc)
          if (!isValid4PCell(cap.row, cap.col)) continue
          if (crossesHalfSeam(GameMode.DUEL_4P, cell, cap, blockedHalfCols)) continue
          val target = board[cap.row][cap.col]
          if (target != null && target.color != piece.color) {
            val promo = if (isPromo(cap.row, cap.col)) PieceType.QUEEN else null
            moves.add(MultiMove(cell, cap, piece, capturedPiece = target, promotion = promo))
          }
        }
      }

      PieceType.KNIGHT,
      PieceType.HORSE -> {
        val offsets = listOf(
          -2 to -1, -2 to 1, -1 to -2, -1 to 2,
          1 to -2, 1 to 2, 2 to -1, 2 to 1,
        )
        for ((dr, dc) in offsets) {
          val to = BoardCell(cell.row + dr, cell.col + dc)
          if (!isValid4PCell(to.row, to.col)) continue
          val target = board[to.row][to.col]
          if (target == null || target.color != piece.color) {
            moves.add(MultiMove(cell, to, piece, capturedPiece = target))
          }
        }
      }

      PieceType.BISHOP,
      PieceType.ENHANCED_BISHOP -> {
        addSquareSliding(board, cell, piece, listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1), moves, blockedHalfCols)
      }

      PieceType.ROOK,
      PieceType.ENHANCED_ROOK -> {
        addSquareSliding(board, cell, piece, listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1), moves, blockedHalfCols)
      }

      PieceType.QUEEN -> {
        addSquareSliding(
          board,
          cell,
          piece,
          listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1),
          moves,
          blockedHalfCols,
        )
      }

      PieceType.KING -> {
        for (dr in -1..1) {
          for (dc in -1..1) {
            if (dr == 0 && dc == 0) continue
            val to = BoardCell(cell.row + dr, cell.col + dc)
            if (!isValid4PCell(to.row, to.col)) continue
            if (crossesHalfSeam(GameMode.DUEL_4P, cell, to, blockedHalfCols)) continue
            val target = board[to.row][to.col]
            if (target == null || target.color != piece.color) {
              moves.add(MultiMove(cell, to, piece, capturedPiece = target))
            }
          }
        }
      }

      PieceType.BARRICADE,
      PieceType.CARRIAGE,
      PieceType.WALL,
      PieceType.GATE,
      PieceType.MEDIC,
      PieceType.ARCHER,
      PieceType.CHECKER_MAN,
      PieceType.CHECKER_KING,
      PieceType.CUSTOM -> {}
    }

    val uProfile = universalMovements[piece.type]
    if (uProfile != null) {
      val seen = moves.map { it.to }.toMutableSet()
      val uMoves = mutableListOf<MultiMove>()
      for (off in uProfile.stepOffsets) {
        val nr = cell.row + off.dr
        val nc = cell.col + off.dc
        if (isValid4PCell(nr, nc)) {
          val occ = board[nr][nc]
          if (occ == null || occ.color != piece.color) uMoves.add(MultiMove(cell, BoardCell(nr, nc), piece, capturedPiece = occ))
        }
      }
      fun add4PLeaps(deltas: List<Pair<Int, Int>>) {
        deltas.forEach { (dr, dc) ->
          val nr = cell.row + dr
          val nc = cell.col + dc
          if (isValid4PCell(nr, nc)) {
            val occ = board[nr][nc]
            if (occ == null || occ.color != piece.color) uMoves.add(MultiMove(cell, BoardCell(nr, nc), piece, capturedPiece = occ))
          }
        }
      }
      if (uProfile.knightLeaps) add4PLeaps(listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1))
      if (uProfile.camelLeaps) add4PLeaps(listOf(-3 to -1, -3 to 1, -1 to -3, -1 to 3, 1 to -3, 1 to 3, 3 to -1, 3 to 1))
      if (uProfile.zebraLeaps) add4PLeaps(listOf(-3 to -2, -3 to 2, -2 to -3, -2 to 3, 2 to -3, 2 to 3, 3 to -2, 3 to 2))
      if (uProfile.giraffeLeaps) add4PLeaps(listOf(-4 to -1, -4 to 1, -1 to -4, -1 to 4, 1 to -4, 1 to 4, 4 to -1, 4 to 1))
      if (uProfile.elephantLeaps) add4PLeaps(listOf(-2 to -2, -2 to 2, 2 to -2, 2 to 2))
      if (uProfile.dabbabaLeaps) add4PLeaps(listOf(-2 to 0, 2 to 0, 0 to -2, 0 to 2))
      if (uProfile.cannonHopper) {
        listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1).forEach { (dr, dc) ->
          var jumped = false
          var prev = cell
          for (step in 1..uProfile.maxSlideSteps.coerceIn(1, 7)) {
            val nr = cell.row + dr * step
            val nc = cell.col + dc * step
            if (!isValid4PCell(nr, nc)) break
            val cur = BoardCell(nr, nc)
            if (crossesHalfSeam(GameMode.DUEL_4P, prev, cur, blockedHalfCols)) break
            val occ = board[nr][nc]
            if (!jumped) {
              if (occ == null) uMoves.add(MultiMove(cell, cur, piece)) else jumped = true
            } else if (occ != null) {
              if (occ.color != piece.color) uMoves.add(MultiMove(cell, cur, piece, capturedPiece = occ))
              break
            }
            prev = cur
          }
        }
      }
      val dirs = mutableListOf<Pair<Int, Int>>()
      if (uProfile.slideOrthogonal) dirs.addAll(listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
      if (uProfile.slideDiagonal) dirs.addAll(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
      if (dirs.isNotEmpty()) addSquareSliding(board, cell, piece, dirs, uMoves, blockedHalfCols)
      uProfile.customRays.forEach { ray ->
        if (ray.dr != 0 || ray.dc != 0) {
          var prev = cell
          for (step in 1..ray.maxSteps.coerceIn(1, 7)) {
            val nr = cell.row + ray.dr * step
            val nc = cell.col + ray.dc * step
            if (!isValid4PCell(nr, nc)) break
            val cur = BoardCell(nr, nc)
            if (crossesHalfSeam(GameMode.DUEL_4P, prev, cur, blockedHalfCols)) break
            val occ = board[nr][nc]
            if (occ == null) {
              uMoves.add(MultiMove(cell, cur, piece))
            } else {
              if (occ.color != piece.color) uMoves.add(MultiMove(cell, cur, piece, capturedPiece = occ))
              break
            }
            prev = cur
          }
        }
      }
      uMoves.forEach { if (seen.add(it.to)) moves.add(it) }
    }

    return moves
  }

  private fun addSquareSliding(
    board: List<List<Piece?>>,
    start: BoardCell,
    piece: Piece,
    dirs: List<Pair<Int, Int>>,
    out: MutableList<MultiMove>,
    blockedHalfCols: Set<Int> = emptySet(),
  ) {
    for ((dr, dc) in dirs) {
      var prev = start
      var r = start.row + dr
      var c = start.col + dc
      while (isValid4PCell(r, c)) {
        val cur = BoardCell(r, c)
        if (crossesHalfSeam(GameMode.DUEL_4P, prev, cur, blockedHalfCols)) break
        val target = board[r][c]
        if (target == null) {
          out.add(MultiMove(start, cur, piece))
        } else {
          if (target.color != piece.color) {
            out.add(MultiMove(start, cur, piece, capturedPiece = target))
          }
          break
        }
        prev = cur
        r += dr
        c += dc
      }
    }
  }

  // =========================================================================
  // Shared Helpers
  // =========================================================================

  private fun applyBoardMoveSimple(
    board: List<List<Piece?>>,
    move: MultiMove,
  ): List<List<Piece?>> {
    val grid = board.map { it.toMutableList() }.toMutableList()
    grid[move.from.row][move.from.col] = null
    val placed =
      if (move.promotion != null) Piece(move.piece.color, move.promotion) else move.piece
    grid[move.to.row][move.to.col] = placed
    return grid.map { it.toList() }
  }

  private fun clearColorPieces(
    board: List<List<Piece?>>,
    color: PieceColor,
  ): List<List<Piece?>> {
    return board.map { row ->
      row.map { piece -> if (piece?.color == color) null else piece }
    }
  }

  fun findKing(board: List<List<Piece?>>, color: PieceColor): BoardCell? {
    for (r in board.indices) {
      for (c in board[r].indices) {
        val p = board[r][c]
        if (p != null && p.color == color && p.type == PieceType.KING) {
          return BoardCell(r, c)
        }
      }
    }
    return null
  }

  fun findQueen(board: List<List<Piece?>>, color: PieceColor): BoardCell? {
    for (r in board.indices) {
      for (c in board[r].indices) {
        val p = board[r][c]
        if (p != null && p.color == color && p.type == PieceType.QUEEN) {
          return BoardCell(r, c)
        }
      }
    }
    return null
  }

  fun findPlayerPawns(board: List<List<Piece?>>, color: PieceColor): List<BoardCell> {
    val res = mutableListOf<BoardCell>()
    for (r in board.indices) {
      for (c in board[r].indices) {
        val p = board[r][c]
        if (p != null && p.color == color && p.type == PieceType.PAWN) {
          res.add(BoardCell(r, c))
        }
      }
    }
    return res
  }

  private fun adjacentCells(
    gameMode: GameMode,
    board: List<List<Piece?>>,
    center: BoardCell,
  ): List<BoardCell> {
    val res = mutableListOf<BoardCell>()
    when (gameMode) {
      GameMode.DUEL_2P,
      GameMode.CUSTOM,
      GameMode.CHECKERS,
      GameMode.MEDIEVAL,
      GameMode.DUEL_4P -> {
        val maxRow = board.lastIndex
        val maxCol = board.firstOrNull()?.lastIndex ?: 0
        for (dr in -1..1) {
          for (dc in -1..1) {
            if (dr == 0 && dc == 0) continue
            val r = center.row + dr
            val c = center.col + dc
            if (r in 0..maxRow && c in 0..maxCol) {
              res.add(BoardCell(r, c))
            }
          }
        }
      }
      GameMode.DUEL_3P -> {
        val (q, r) = cellToAxial(center)
        HEX_ORTHO_DIRS.mapNotNull { (dq, dr) -> axialToCell(q + dq, r + dr) }.forEach { res.add(it) }
      }
    }
    return res
  }

  fun medievalUnloadMovesForCarriage(
    state: MultiSnapshot,
    cell: BoardCell,
    cargoIndex: Int? = null,
  ): List<MultiMove> = MedievalCheckersEngine.unloadMovesForCarriage(state, cell, cargoIndex)

  fun finishMedievalTurn(state: MultiSnapshot): MultiSnapshot =
    MedievalCheckersEngine.finishMedievalTurn(state)

  fun tickMedievalResourcePosts(state: MultiSnapshot, elapsedMs: Long): MultiSnapshot =
    MedievalCheckersEngine.tickResourceOutposts(state, elapsedMs)

  fun medievalRecruitCandidateCells(state: MultiSnapshot, color: PieceColor): Set<BoardCell> =
    MedievalCheckersEngine.recruitCandidateCells(state, color)

  fun executeMedievalRecruit(
    state: MultiSnapshot,
    option: MedievalRecruitOption,
    targetCell: BoardCell,
  ): MultiSnapshot? = MedievalCheckersEngine.executeMedievalRecruit(state, option, targetCell)

  private fun emptyCellsNear(
    gameMode: GameMode,
    board: List<List<Piece?>>,
    center: BoardCell,
  ): List<BoardCell> {
    return adjacentCells(gameMode, board, center).filter { board[it.row][it.col] == null }
  }

  private fun isKingInCheckMulti(
    gameMode: GameMode,
    board: List<List<Piece?>>,
    kingColor: PieceColor,
    activePlayers: List<PieceColor>,
    eliminated: Set<PieceColor>,
    blockedHalfCols: Set<Int> = emptySet(),
  ): Boolean {
    val kingCell = findKing(board, kingColor) ?: return false
    for (r in board.indices) {
      for (c in board[r].indices) {
        val attacker = board[r][c] ?: continue
        if (attacker.color == kingColor || attacker.color !in activePlayers || attacker.color in eliminated) {
          continue
        }
        val moves =
          if (gameMode == GameMode.DUEL_3P) pseudoMoves3P(board, BoardCell(r, c), attacker, blockedHalfCols)
          else pseudoMoves4P(board, BoardCell(r, c), attacker, blockedHalfCols)
        if (moves.any { it.to == kingCell }) return true
      }
    }
    return false
  }

  private fun hasAnyLegalMove(
    gameMode: GameMode,
    board: List<List<Piece?>>,
    color: PieceColor,
    activePlayers: List<PieceColor>,
    eliminated: Set<PieceColor>,
    blockedHalfCols: Set<Int> = emptySet(),
  ): Boolean {
    for (r in board.indices) {
      for (c in board[r].indices) {
        val piece = board[r][c] ?: continue
        if (piece.color != color) continue
        val pseudo =
          if (gameMode == GameMode.DUEL_3P) pseudoMoves3P(board, BoardCell(r, c), piece, blockedHalfCols)
          else pseudoMoves4P(board, BoardCell(r, c), piece, blockedHalfCols)
        for (m in pseudo) {
          val nextBoard = applyBoardMoveSimple(board, m)
          if (!isKingInCheckMulti(gameMode, nextBoard, color, activePlayers, eliminated, blockedHalfCols)) {
            return true
          }
        }
      }
    }
    return false
  }

  private fun findNextActivePlayer(
    players: List<PieceColor>,
    eliminated: Set<PieceColor>,
    current: PieceColor,
  ): PieceColor {
    val idx = players.indexOf(current)
    for (step in 1..players.size) {
      val candidate = players[(idx + step) % players.size]
      if (candidate !in eliminated) return candidate
    }
    return current
  }

  private data class Quad(
    val dr: Int,
    val dc: Int,
    val isStart: Boolean,
    val isPromo: (Int, Int) -> Boolean,
  )
}
