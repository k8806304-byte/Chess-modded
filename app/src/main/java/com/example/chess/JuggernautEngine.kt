package com.example.chess

import com.example.studio.CustomMovementProfile
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.random.Random

enum class JuggernautSkill(
  val label: String,
  val shortLabel: String,
  val cooldown: Int,
  val desc: String,
) {
  UNSTABLE_ORB(
    label = "Unstable Orb",
    shortLabel = "Orb",
    cooldown = 2,
    desc = "Persistent orb zaps enemies (random 2–6 stun) until all snap",
  ),
  EATER(
    label = "Eater",
    shortLabel = "Eater",
    cooldown = 2,
    desc = "Red orb expands range 2, devours enemies & withers cells for 3s",
  ),
  ILLUSIONARY_BEAM(
    label = "Illusionary Beam",
    shortLabel = "Illusion",
    cooldown = 3,
    desc = "Rainbow 3×3 beam kills 3–5 & illusions 1–2 hit enemies",
  ),
}

enum class ApotheosisSkill(
  val label: String,
  val shortLabel: String,
  val cooldown: Int,
  val desc: String,
) {
  DAMNED(
    label = "Damned",
    shortLabel = "Damned",
    cooldown = 1,
    desc = "Halves half the chessboard & fires 3–6 Demon Snipes (except Q/K/R)",
  ),
  EFFORT(
    label = "Effort",
    shortLabel = "Effort",
    cooldown = 1,
    desc = "Hold & drag a 2s rainbow laser (0.25 dmg per 0.5s)",
  ),
  LOCKED(
    label = "No third skill yet",
    shortLabel = "Locked",
    cooldown = 0,
    desc = "No third skill yet",
  ),
}

data class UnstableOrbVfxEvent(
  val id: Long,
  val orbCell: BoardCell,
  val zappedCells: List<BoardCell>,
  val fromCell: BoardCell = orbCell,
  val stunTurnsByCell: Map<BoardCell, Int> = emptyMap(),
)

data class OrbDisconnectVfxEvent(
  val id: Long,
  val orbCell: BoardCell,
  val fromCell: BoardCell,
  val toCell: BoardCell,
)

data class EaterVfxEvent(
  val id: Long,
  val fromCell: BoardCell,
  val orbCell: BoardCell,
  val devouredCells: List<BoardCell>,
  val witheredCells: List<BoardCell>,
)

data class ScourgeRecoilVfxEvent(
  val id: Long,
  val fireCell: BoardCell,
  val bouncedToCell: BoardCell,
)

data class IllusionaryBeamVfxEvent(
  val id: Long,
  val fromCell: BoardCell,
  val targetCell: BoardCell,
  val beamCells: List<BoardCell>,
  val illusionCell: BoardCell?,
  val illusionCells: List<BoardCell> = listOfNotNull(illusionCell),
  val killedCells: List<BoardCell> = emptyList(),
)

data class JuggernautHitVfxEvent(
  val id: Long,
  val cell: BoardCell,
  val remainingHp: Int,
)

data class IllusionTriggeredVfxEvent(
  val id: Long,
  val cell: BoardCell,
)

data class DamnedSnipeStrike(
  val targetCell: BoardCell,
  val delayFraction: Float,
)

data class DamnedVfxEvent(
  val id: Long,
  val bossCell: BoardCell,
  val splitRows: Set<Int> = emptySet(),
  val halvedCols: Set<Int> = emptySet(),
  val strikes: List<DamnedSnipeStrike>,
)

data class EffortTickVfxEvent(
  val id: Long,
  val bossCell: BoardCell,
  val beamEndXNorm: Float,
  val beamEndYNorm: Float,
  val hitCells: List<BoardCell>,
)

object JuggernautEngine {
  const val BOARD_SIZE = 8
  const val BOSS_MAX_HP = 5
  const val APOTHEOSIS_MAX_HP = 3
  val BOSS_START_CELL = BoardCell(0, 4)
  val APOTHEOSIS_HOME_CELL = BoardCell(3, 4)
  const val ORB_ZAP_RANGE = 2
  const val ORB_STUN_MIN_TURNS = 2
  const val ORB_STUN_MAX_TURNS = 6
  const val EATER_RANGE = 2
  const val WITHERED_DURATION_MS = 3000L
  const val EFFORT_DURATION_MS = 2000L
  const val EFFORT_TICK_INTERVAL_MS = 500L
  const val EFFORT_DAMAGE_PER_TICK = 0.25f
  const val STUN_DURATION_TURNS = 2

  fun initialSnapshot(arcaneMode: Boolean = true): MultiSnapshot {
    val grid = List(BOARD_SIZE) { MutableList<Piece?>(BOARD_SIZE) { null } }

    // White challenger army (standard back rank + pawns) with Arcane powers unlocked
    val backRank =
      listOf(
        PieceType.ROOK,
        PieceType.KNIGHT,
        PieceType.BISHOP,
        PieceType.QUEEN,
        PieceType.KING,
        PieceType.BISHOP,
        PieceType.KNIGHT,
        PieceType.ROOK,
      )
    val meta = mutableMapOf<BoardCell, PieceMeta>()
    backRank.forEachIndexed { col, type ->
      grid[7][col] = Piece(PieceColor.WHITE, type)
      grid[6][col] = Piece(PieceColor.WHITE, PieceType.PAWN)
      meta[BoardCell(7, col)] = PieceMeta(homeCell = BoardCell(7, col))
      meta[BoardCell(6, col)] = PieceMeta(homeCell = BoardCell(6, col))
    }

    // Black Juggernaut Boss (Black King visual, Rook movement, 5 HP, cannot attack)
    val bossStart = BOSS_START_CELL
    grid[bossStart.row][bossStart.col] = Piece(PieceColor.BLACK, PieceType.JUGGERNAUT)
    meta[bossStart] = PieceMeta(hp = BOSS_MAX_HP)

    val board = grid.map { it.toList() }

    return MultiSnapshot(
      gameMode = GameMode.JUGGERNAUT,
      arcaneMode = true,
      gridSizeRows = BOARD_SIZE,
      gridCols = BOARD_SIZE,
      board = board,
      initialBoard = board,
      cellMeta = meta,
      turn = PieceColor.WHITE,
      turnCount = 0,
      activePlayers = listOf(PieceColor.WHITE, PieceColor.BLACK),
      eliminatedPlayers = emptySet(),
      inCheckColors = emptySet(),
      lastMoveFrom = null,
      lastMoveTo = null,
      winner = null,
      isDraw = false,
      snapshot2P = null,
      killsByColor = mapOf(PieceColor.WHITE to 0, PieceColor.BLACK to 0),
      juggernautPhase = 1,
      juggernautTurnsSurvived = 0,
      scourgeFireTurns = emptyMap(),
      witheredUntilMs = emptyMap(),
      juggernautSkillCooldowns = emptyMap(),
      apotheosisSkillCooldowns = emptyMap(),
    )
  }

  fun findBossCell(board: List<List<Piece?>>): BoardCell? {
    for (r in board.indices) {
      for (c in board[r].indices) {
        if (board[r][c]?.type == PieceType.JUGGERNAUT) return BoardCell(r, c)
      }
    }
    return null
  }

  fun inBounds(r: Int, c: Int): Boolean = r in 0 until BOARD_SIZE && c in 0 until BOARD_SIZE

  fun maxHpForPhase(phase: Int): Int = if (phase >= 2) APOTHEOSIS_MAX_HP else BOSS_MAX_HP

  fun isWithered(state: MultiSnapshot, cell: BoardCell, nowMs: Long = System.currentTimeMillis()): Boolean =
    (state.witheredUntilMs[cell] ?: 0L) > nowMs

  fun pruneExpiredWithered(state: MultiSnapshot, nowMs: Long = System.currentTimeMillis()): MultiSnapshot {
    if (state.witheredUntilMs.isEmpty()) return state
    val filtered = state.witheredUntilMs.filterValues { it > nowMs }
    return if (filtered.size == state.witheredUntilMs.size) state else state.copy(witheredUntilMs = filtered)
  }

  fun canUseSkill(state: MultiSnapshot, skill: JuggernautSkill): Boolean {
    if (state.gameMode != GameMode.JUGGERNAUT || state.isTerminal) return false
    if (state.juggernautPhase >= 2) return false
    if (state.turn != PieceColor.BLACK) return false
    if (findBossCell(state.board) == null) return false
    return (state.juggernautSkillCooldowns[skill] ?: 0) == 0
  }

  fun canUseApotheosisSkill(state: MultiSnapshot, skill: ApotheosisSkill): Boolean {
    if (state.gameMode != GameMode.JUGGERNAUT || state.isTerminal) return false
    if (state.juggernautPhase < 2) return false
    if (skill == ApotheosisSkill.LOCKED) return false
    if (state.turn != PieceColor.BLACK) return false
    if (findBossCell(state.board) == null) return false
    return (state.apotheosisSkillCooldowns[skill] ?: 0) == 0
  }

  fun legalMovesForCell(
    state: MultiSnapshot,
    cell: BoardCell,
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
    nowMs: Long = System.currentTimeMillis(),
  ): List<MultiMove> {
    if (state.isTerminal) return emptyList()
    val piece = state.board.getOrNull(cell.row)?.getOrNull(cell.col) ?: return emptyList()
    if (piece.color != state.turn) return emptyList()
    val meta = state.cellMeta[cell]
    if ((meta?.frozenTurns ?: 0) > 0 || (meta?.stunTurns ?: 0) > 0) return emptyList()
    if (piece.type == PieceType.BARRICADE || piece.type == PieceType.WALL || piece.type == PieceType.GATE) {
      return emptyList()
    }

    val moves = mutableListOf<MultiMove>()

    // Juggernaut Boss: Rook template ONLY in Phase 1, STATIONARY at middle top in Phase 2, CANNOT attack
    if (piece.type == PieceType.JUGGERNAUT) {
      if (state.juggernautPhase >= 2) return emptyList()
      val dirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
      for ((dr, dc) in dirs) {
        var prev = cell
        var r = cell.row + dr
        var c = cell.col + dc
        while (inBounds(r, c)) {
          val dest = BoardCell(r, c)
          if (MultiplayerChessEngine.crossesHalfSeam(GameMode.JUGGERNAUT, prev, dest, state.halfBarrierCols)) break
          if (state.board[r][c] != null) break // cannot attack or jump
          if (!isWithered(state, dest, nowMs)) {
            moves.add(MultiMove(from = cell, to = dest, piece = piece))
          }
          prev = dest
          r += dr
          c += dc
        }
      }
      return moves
    }

    // White challenger pieces
    fun addMove(nr: Int, nc: Int, promo: PieceType? = null) {
      if (!inBounds(nr, nc)) return
      val dest = BoardCell(nr, nc)
      if (isWithered(state, dest, nowMs)) return
      if (MultiplayerChessEngine.crossesHalfSeam(GameMode.JUGGERNAUT, cell, dest, state.halfBarrierCols)) return
      val occ = state.board[nr][nc]
      if (occ != null && occ.color == piece.color) return
      moves.add(
        MultiMove(
          from = cell,
          to = dest,
          piece = piece,
          capturedPiece = occ,
          promotion = promo,
        )
      )
    }

    fun slide(dirs: List<Pair<Int, Int>>) {
      for ((dr, dc) in dirs) {
        var prev = cell
        var r = cell.row + dr
        var c = cell.col + dc
        while (inBounds(r, c)) {
          val dest = BoardCell(r, c)
          if (MultiplayerChessEngine.crossesHalfSeam(GameMode.JUGGERNAUT, prev, dest, state.halfBarrierCols)) break
          val occ = state.board[r][c]
          if (occ == null) {
            if (!isWithered(state, dest, nowMs)) {
              moves.add(MultiMove(cell, dest, piece))
            }
          } else {
            if (occ.color != piece.color && !isWithered(state, dest, nowMs)) {
              moves.add(MultiMove(cell, dest, piece, capturedPiece = occ))
            }
            break
          }
          prev = dest
          r += dr
          c += dc
        }
      }
    }

    when (piece.type) {
      PieceType.PAWN -> {
        val dir = -1
        val oneR = cell.row + dir
        val oneCell = BoardCell(oneR, cell.col)
        if (
          inBounds(oneR, cell.col) &&
            state.board[oneR][cell.col] == null &&
            !isWithered(state, oneCell, nowMs) &&
            !MultiplayerChessEngine.crossesHalfSeam(GameMode.JUGGERNAUT, cell, oneCell, state.halfBarrierCols)
        ) {
          if (oneR == 0) addMove(oneR, cell.col, PieceType.QUEEN) else addMove(oneR, cell.col)
          val twoR = cell.row + 2 * dir
          val twoCell = BoardCell(twoR, cell.col)
          if (
            cell.row == 6 &&
              inBounds(twoR, cell.col) &&
              state.board[twoR][cell.col] == null &&
              !isWithered(state, twoCell, nowMs) &&
              !MultiplayerChessEngine.crossesHalfSeam(GameMode.JUGGERNAUT, oneCell, twoCell, state.halfBarrierCols)
          ) {
            addMove(twoR, cell.col)
          }
        }
        for (dc in listOf(-1, 1)) {
          val nc = cell.col + dc
          if (inBounds(oneR, nc)) {
            val capCell = BoardCell(oneR, nc)
            val occ = state.board[oneR][nc]
            val canTakeOrb = capCell == state.activeOrbCell && (occ == null || occ.color != piece.color)
            if (
              ((occ != null && occ.color != piece.color) || canTakeOrb) &&
                !isWithered(state, capCell, nowMs) &&
                !MultiplayerChessEngine.crossesHalfSeam(GameMode.JUGGERNAUT, cell, capCell, state.halfBarrierCols)
            ) {
              if (oneR == 0) addMove(oneR, nc, PieceType.QUEEN) else addMove(oneR, nc)
            }
          }
        }
      }
      PieceType.KNIGHT,
      PieceType.HORSE -> {
        val leaps = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
        leaps.forEach { (dr, dc) -> addMove(cell.row + dr, cell.col + dc) }
      }
      PieceType.BISHOP,
      PieceType.ENHANCED_BISHOP -> slide(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
      PieceType.ROOK,
      PieceType.ENHANCED_ROOK -> slide(listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
      PieceType.QUEEN ->
        slide(
          listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, -1 to 1, 1 to -1, 1 to 1)
        )
      PieceType.KING -> {
        for (dr in -1..1) {
          for (dc in -1..1) {
            if (dr == 0 && dc == 0) continue
            addMove(cell.row + dr, cell.col + dc)
          }
        }
      }
      else -> Unit
    }

    // Apply universal coded movement overrides if any
    val customProfile = universalMovements[piece.type]
    if (customProfile != null) {
      if (customProfile.slideOrthogonal) {
        slide(listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
      }
      if (customProfile.slideDiagonal) {
        slide(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
      }
      if (customProfile.knightLeaps) {
        listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
          .forEach { (dr, dc) -> addMove(cell.row + dr, cell.col + dc) }
      }
    }

    return moves.distinctBy { it.to to it.promotion }
  }

  /**
   * Resolves a White piece's return home cell when repelled after hitting Phase 2 Apotheosis:
   * prefers its stored `homeCell` (or matching initialBoard home rank slot), then nearest open row 7..6 cell.
   */
  private fun resolveReturnHomeCell(
    state: MultiSnapshot,
    grid: List<List<Piece?>>,
    meta: Map<BoardCell, PieceMeta>,
    piece: Piece,
    fromCell: BoardCell,
    nowMs: Long,
  ): BoardCell {
    fun isAvailable(c: BoardCell): Boolean {
      if (!inBounds(c.row, c.col)) return false
      if (isWithered(state, c, nowMs)) return false
      return c == fromCell || grid[c.row][c.col] == null
    }

    val storedHome = meta[fromCell]?.homeCell
    if (storedHome != null && isAvailable(storedHome)) return storedHome

    // Check matching starting positions from initialBoard
    val preferredCols = mutableListOf<BoardCell>()
    for (r in 7 downTo 6) {
      for (c in 0 until BOARD_SIZE) {
        val initP = state.initialBoard.getOrNull(r)?.getOrNull(c)
        if (initP != null && initP.color == piece.color && initP.type == piece.type) {
          preferredCols.add(BoardCell(r, c))
        }
      }
    }
    preferredCols
      .filter { isAvailable(it) }
      .minByOrNull { abs(it.col - fromCell.col) + abs(it.row - fromCell.row) }
      ?.let { return it }

    // Same column in Pawn/Back rank
    val sameColCandidates = listOf(BoardCell(7, fromCell.col), BoardCell(6, fromCell.col))
    sameColCandidates.firstOrNull { isAvailable(it) }?.let { return it }

    // Any open back-rank / pawn-rank cell closest to stored home or fromCell
    val anchorCol = storedHome?.col ?: fromCell.col
    val homeRankCandidates = mutableListOf<BoardCell>()
    for (r in 7 downTo 6) {
      for (c in 0 until BOARD_SIZE) {
        val cand = BoardCell(r, c)
        if (isAvailable(cand)) homeRankCandidates.add(cand)
      }
    }
    homeRankCandidates
      .minByOrNull { (7 - it.row) * 2 + abs(it.col - anchorCol) }
      ?.let { return it }

    return fromCell
  }

  /** Relocates boss cleanly to APOTHEOSIS_HOME_CELL (3,4) in the center arena upon awakening Phase 2, keeping any occupant White piece safe. */
  private fun placeApotheosisAtMiddleTop(
    state: MultiSnapshot,
    grid: MutableList<MutableList<Piece?>>,
    meta: MutableMap<BoardCell, PieceMeta>,
    bossCell: BoardCell,
    bossMeta: PieceMeta,
    nowMs: Long,
  ) {
    val target = APOTHEOSIS_HOME_CELL
    if (bossCell != target) {
      val existingAtTarget = grid[target.row][target.col]
      if (existingAtTarget != null && existingAtTarget.color == PieceColor.WHITE) {
        val safeCell = resolveReturnHomeCell(state, grid, meta, existingAtTarget, target, nowMs)
        val existingMeta = meta.remove(target) ?: PieceMeta()
        if (safeCell != target) {
          grid[safeCell.row][safeCell.col] = existingAtTarget
          meta[safeCell] = existingMeta
        }
      }
      grid[bossCell.row][bossCell.col] = null
      meta.remove(bossCell)
      grid[target.row][target.col] = Piece(PieceColor.BLACK, PieceType.JUGGERNAUT)
    }
    meta[target] = bossMeta.copy(hp = APOTHEOSIS_MAX_HP)
  }

  /** Clears the active Unstable Orb and releases ALL stun on White pieces across the board. */
  private fun clearOrbAndReleaseAllStun(
    activeOrb: BoardCell,
    takenByCell: BoardCell,
    nextTethers: MutableSet<BoardCell>,
    meta: MutableMap<BoardCell, PieceMeta>,
    nextVfxSeq: Long,
  ): Pair<Long, OrbDisconnectVfxEvent> {
    nextTethers.clear()
    val keys = meta.keys.toList()
    for (k in keys) {
      val m = meta[k] ?: continue
      if (m.stunTurns > 0) meta[k] = m.copy(stunTurns = 0)
    }
    val seq = nextVfxSeq + 1L
    return seq to OrbDisconnectVfxEvent(seq, activeOrb, activeOrb, takenByCell)
  }

  /**
   * Handles Boss defeat or Phase 1 -> Phase 2 (Apotheosis, stationary at middle top (0,4) with 3 HP)
   * transition whenever Boss HP changes (either via direct combat or White Arcane abilities).
   */
  fun checkBossDefeatOrPhaseTransition(state: MultiSnapshot): MultiSnapshot {
    if (state.gameMode != GameMode.JUGGERNAUT || state.isTerminal) return state
    val bossCell = findBossCell(state.board) ?: return state.copy(winner = PieceColor.WHITE)
    val bossMeta = state.cellMeta[bossCell] ?: PieceMeta(hp = maxHpForPhase(state.juggernautPhase))
    if (bossMeta.hp > 0) return state

    val nextSeq = state.vfxSeq + 1L
    return if (state.juggernautPhase < 2) {
      val grid = state.board.map { it.toMutableList() }.toMutableList()
      val nextMeta = state.cellMeta.toMutableMap()
      placeApotheosisAtMiddleTop(state, grid, nextMeta, bossCell, bossMeta, System.currentTimeMillis())
      state.copy(
        board = grid.map { it.toList() },
        cellMeta = nextMeta.toMap(),
        juggernautPhase = 2,
        turn = PieceColor.BLACK,
        abilitiesUsedThisTurn = 0,
        bonusAbilitiesThisTurn = 0,
        summonedThisTurn = false,
        scourgeFireTurns = emptyMap(),
        witheredUntilMs = emptyMap(),
        juggernautSkillCooldowns = emptyMap(),
        apotheosisSkillCooldowns = emptyMap(),
        activeOrbCell = null,
        orbTetheredCells = emptySet(),
        lastJuggernautHitVfx = JuggernautHitVfxEvent(nextSeq, APOTHEOSIS_HOME_CELL, APOTHEOSIS_MAX_HP),
        vfxSeq = nextSeq,
      )
    } else {
      val grid = state.board.map { it.toMutableList() }.toMutableList()
      grid[bossCell.row][bossCell.col] = null
      val nextMeta = state.cellMeta.toMutableMap().apply { remove(bossCell) }
      state.copy(
        board = grid.map { it.toList() },
        cellMeta = nextMeta.toMap(),
        winner = PieceColor.WHITE,
        lastJuggernautHitVfx = JuggernautHitVfxEvent(nextSeq, bossCell, 0),
        vfxSeq = nextSeq,
      )
    }
  }

  private fun recordFallenWhitePiece(
    deadPieces: MutableMap<PieceColor, MutableList<DeadPieceRecord>>,
    deadPawns: MutableMap<PieceColor, MutableList<DeadPawnRecord>>,
    cell: BoardCell,
    piece: Piece,
    meta: PieceMeta?,
  ) {
    if (meta?.isIllusion == true) return
    if (piece.type == PieceType.BARRICADE || piece.type == PieceType.WALL || piece.type == PieceType.GATE) return
    if (piece.type == PieceType.PAWN) {
      deadPawns.getOrPut(piece.color) { mutableListOf() }.add(DeadPawnRecord(cell, meta?.prevSpot))
    }
    deadPieces.getOrPut(piece.color) { mutableListOf() }.add(DeadPieceRecord(cell, piece, meta?.homeCell))
  }

  fun applyMove(
    state: MultiSnapshot,
    move: MultiMove,
    nowMs: Long = System.currentTimeMillis(),
  ): MultiSnapshot {
    if (state.isTerminal) return state
    val mover = move.piece
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val fromMeta = meta[move.from] ?: PieceMeta()
    var nextVfxSeq = state.vfxSeq
    var lastHit = state.lastJuggernautHitVfx
    var lastIllusionTrigger = state.lastIllusionTriggeredVfx
    var lastOrbDisconnect = state.lastOrbDisconnectVfx
    var activeOrb = state.activeOrbCell
    val nextTethers = state.orbTetheredCells.toMutableSet()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    val deadPieces = state.deadPieceRecords.mapValues { it.value.toMutableList() }.toMutableMap()

    // 1. If the opponent moves an ILLUSION piece -> illusion disappears & opponent skips turn!
    if (fromMeta.isIllusion) {
      grid[move.from.row][move.from.col] = null
      meta.remove(move.from)
      if (nextTethers.remove(move.from) && activeOrb != null) {
        nextVfxSeq += 1L
        lastOrbDisconnect = OrbDisconnectVfxEvent(nextVfxSeq, activeOrb, move.from, move.from)
      }
      nextVfxSeq += 1L
      lastIllusionTrigger = IllusionTriggeredVfxEvent(nextVfxSeq, move.from)
      return finishTurn(
        state = state.copy(
          activeOrbCell = activeOrb,
          orbTetheredCells = nextTethers,
          lastOrbDisconnectVfx = lastOrbDisconnect,
        ),
        board = grid.map { it.toList() },
        meta = meta,
        lastFrom = move.from,
        lastTo = move.from,
        vfxSeq = nextVfxSeq,
        lastHit = lastHit,
        lastIllusionTrigger = lastIllusionTrigger,
        winnerOverride = null,
        nowMs = nowMs,
      )
    }

    // Enemy (White) piece taking the active Unstable Orb releases ALL stun immediately!
    if (mover.color == PieceColor.WHITE && activeOrb != null && move.to == activeOrb) {
      val (seqAfterOrb, disconnectEv) =
        clearOrbAndReleaseAllStun(activeOrb, move.to, nextTethers, meta, nextVfxSeq)
      nextVfxSeq = seqAfterOrb
      lastOrbDisconnect = disconnectEv
      activeOrb = null
    }

    val targetPiece = grid[move.to.row][move.to.col]

    // 2. White attacking the Juggernaut deals 1 HP damage
    if (targetPiece?.type == PieceType.JUGGERNAUT && mover.color == PieceColor.WHITE) {
      val bossMax = maxHpForPhase(state.juggernautPhase)
      val bossMeta = meta[move.to] ?: PieceMeta(hp = bossMax)
      val nextHp = (bossMeta.hp - 1).coerceAtLeast(0)
      nextVfxSeq += 1L

      if (nextHp <= 0 && state.juggernautPhase < 2) {
        // Phase 1 defeated -> Boss evolves into Phase 2 (Apotheosis, stationary at middle top (0,4), 3 HP)!
        placeApotheosisAtMiddleTop(state, grid, meta, move.to, bossMeta, nowMs)
        lastHit = JuggernautHitVfxEvent(nextVfxSeq, APOTHEOSIS_HOME_CELL, APOTHEOSIS_MAX_HP)
        val awakenedState =
          state.copy(
            juggernautPhase = 2,
            scourgeFireTurns = emptyMap(),
            witheredUntilMs = emptyMap(),
            juggernautSkillCooldowns = emptyMap(),
            apotheosisSkillCooldowns = emptyMap(),
            activeOrbCell = null,
            orbTetheredCells = emptySet(),
            lastOrbDisconnectVfx = lastOrbDisconnect,
          )
        return finishTurn(
          state = awakenedState,
          board = grid.map { it.toList() },
          meta = meta,
          lastFrom = move.from,
          lastTo = move.to,
          vfxSeq = nextVfxSeq,
          lastHit = lastHit,
          lastIllusionTrigger = lastIllusionTrigger,
          winnerOverride = null,
          nowMs = nowMs,
        )
      } else if (nextHp <= 0) {
        // Phase 2 defeated -> White wins!
        lastHit = JuggernautHitVfxEvent(nextVfxSeq, move.to, 0)
        grid[move.to.row][move.to.col] = move.promotion?.let { Piece(mover.color, it) } ?: mover
        grid[move.from.row][move.from.col] = null
        meta.remove(move.to)
        meta.remove(move.from)
        meta[move.to] = fromMeta.copy(prevSpot = move.from)
        if (nextTethers.remove(move.from) && activeOrb != null) {
          val dist = maxOf(abs(move.to.row - activeOrb.row), abs(move.to.col - activeOrb.col))
          if (dist > ORB_ZAP_RANGE) {
            nextVfxSeq += 1L
            lastOrbDisconnect = OrbDisconnectVfxEvent(nextVfxSeq, activeOrb, move.from, move.to)
          } else {
            nextTethers.add(move.to)
          }
        }
        return finishTurn(
          state = state.copy(
            activeOrbCell = activeOrb,
            orbTetheredCells = nextTethers,
            lastOrbDisconnectVfx = lastOrbDisconnect,
          ),
          board = grid.map { it.toList() },
          meta = meta,
          lastFrom = move.from,
          lastTo = move.to,
          vfxSeq = nextVfxSeq,
          lastHit = lastHit,
          lastIllusionTrigger = lastIllusionTrigger,
          winnerOverride = PieceColor.WHITE,
          nowMs = nowMs,
        )
      } else {
        lastHit = JuggernautHitVfxEvent(nextVfxSeq, move.to, nextHp)
        meta[move.to] = bossMeta.copy(hp = nextHp)

        // In Phase 2, pieces that hit the stationary Apotheosis get returned back to their home cell ("no repeatance")
        var bounceTo = move.from
        if (state.juggernautPhase >= 2) {
          bounceTo = resolveReturnHomeCell(state, grid, meta, mover, move.from, nowMs)
          if (bounceTo != move.from) {
            grid[move.from.row][move.from.col] = null
            meta.remove(move.from)
            grid[bounceTo.row][bounceTo.col] = mover
            meta[bounceTo] = fromMeta.copy(prevSpot = move.from)
          }
        }
        if (activeOrb != null && move.from in nextTethers) {
          nextTethers.remove(move.from)
          val dist = maxOf(abs(bounceTo.row - activeOrb.row), abs(bounceTo.col - activeOrb.col))
          if (dist > ORB_ZAP_RANGE) {
            nextVfxSeq += 1L
            lastOrbDisconnect = OrbDisconnectVfxEvent(nextVfxSeq, activeOrb, move.from, bounceTo)
          } else {
            nextTethers.add(bounceTo)
          }
        }
        val postHitBoard = grid.map { it.toList() }
        val cooledMeta = MultiplayerChessEngine.tickCooldownsForMover(
          MultiplayerChessEngine.tickHorseRegenForMover(meta, postHitBoard, mover.color),
          postHitBoard,
          mover.color,
        )
        return finishTurn(
          state = state.copy(
            activeOrbCell = activeOrb,
            orbTetheredCells = nextTethers,
            lastOrbDisconnectVfx = lastOrbDisconnect,
          ),
          board = postHitBoard,
          meta = cooledMeta.toMutableMap(),
          lastFrom = move.from,
          lastTo = bounceTo,
          vfxSeq = nextVfxSeq,
          lastHit = lastHit,
          lastIllusionTrigger = lastIllusionTrigger,
          winnerOverride = null,
          nowMs = nowMs,
        )
      }
    }

    // 3. Normal move
    var landingCell = move.to
    var lastScourgeRecoil = state.lastScourgeRecoilVfx
    val fireTurns = state.scourgeFireTurns[move.to] ?: 0
    if (fireTurns > 0) {
      val stepDr = (move.to.row - move.from.row).sign
      val stepDc = (move.to.col - move.from.col).sign
      val recoilR = move.to.row - stepDr
      val recoilC = move.to.col - stepDc
      val recoilCell = BoardCell(recoilR, recoilC)
      landingCell =
        if (inBounds(recoilR, recoilC) && (recoilCell == move.from || grid[recoilR][recoilC] == null)) {
          recoilCell
        } else {
          move.from
        }
      nextVfxSeq += 1L
      lastScourgeRecoil = ScourgeRecoilVfxEvent(nextVfxSeq, fireCell = move.to, bouncedToCell = landingCell)
    }

    val displacedTarget = grid[landingCell.row][landingCell.col]
    val displacedMeta = meta[landingCell]
    if (displacedTarget != null && landingCell != move.from && displacedTarget.color == PieceColor.WHITE) {
      recordFallenWhitePiece(deadPieces, deadPawns, landingCell, displacedTarget, displacedMeta)
    }

    val placedPiece = move.promotion?.let { Piece(mover.color, it) } ?: mover
    grid[move.from.row][move.from.col] = null
    meta.remove(move.from)
    grid[landingCell.row][landingCell.col] = placedPiece
    meta[landingCell] = fromMeta.copy(prevSpot = move.from)

    // Update live lightning tendril tether; disconnect if enemy moves beyond ORB_ZAP_RANGE (2)
    if (activeOrb != null && move.from in nextTethers) {
      nextTethers.remove(move.from)
      val dist = maxOf(abs(landingCell.row - activeOrb.row), abs(landingCell.col - activeOrb.col))
      if (dist > ORB_ZAP_RANGE) {
        nextVfxSeq += 1L
        lastOrbDisconnect = OrbDisconnectVfxEvent(nextVfxSeq, activeOrb, move.from, landingCell)
      } else {
        nextTethers.add(landingCell)
      }
    }

    val postMoveBoard = grid.map { it.toList() }
    val horseTicked =
      if (mover.color == PieceColor.WHITE) MultiplayerChessEngine.tickHorseRegenForMover(meta, postMoveBoard, mover.color)
      else meta
    val cooledMeta =
      if (mover.color == PieceColor.WHITE) MultiplayerChessEngine.tickCooldownsForMover(horseTicked, postMoveBoard, mover.color)
      else horseTicked

    val baseBeforeHazards =
      state.copy(
        board = postMoveBoard,
        cellMeta = cooledMeta,
        activeOrbCell = activeOrb,
        orbTetheredCells = nextTethers,
        lastOrbDisconnectVfx = lastOrbDisconnect,
        lastScourgeRecoilVfx = lastScourgeRecoil,
        deadPawnRecords = deadPawns.mapValues { it.value.toList() },
        deadPieceRecords = deadPieces.mapValues { it.value.toList() },
        vfxSeq = nextVfxSeq,
      )

    val hazardResolved =
      MultiplayerChessEngine.resolveArcaneHazardsForJuggernaut(
        state = baseBeforeHazards,
        movedPiece = placedPiece,
        moveTo = landingCell,
      )

    val resultState =
      finishTurn(
        state = hazardResolved,
        board = hazardResolved.board,
        meta = hazardResolved.cellMeta.toMutableMap(),
        lastFrom = move.from,
        lastTo = landingCell,
        vfxSeq = hazardResolved.vfxSeq,
        lastHit = lastHit,
        lastIllusionTrigger = lastIllusionTrigger,
        winnerOverride = null,
        nowMs = nowMs,
      )
    return checkBossDefeatOrPhaseTransition(resultState)
  }

  /** Returns all in-bounds cells within range [ORB_ZAP_RANGE] of [orbCell] (5x5 containment field). */
  fun orbFieldCells(orbCell: BoardCell): List<BoardCell> {
    val cells = mutableListOf<BoardCell>()
    for (r in (orbCell.row - ORB_ZAP_RANGE)..(orbCell.row + ORB_ZAP_RANGE)) {
      for (c in (orbCell.col - ORB_ZAP_RANGE)..(orbCell.col + ORB_ZAP_RANGE)) {
        if (inBounds(r, c)) cells.add(BoardCell(r, c))
      }
    }
    return cells
  }

  /** Returns all in-bounds cells within [EATER_RANGE] of [orbCell] (5x5 crimson devour domain). */
  fun eaterFieldCells(orbCell: BoardCell): List<BoardCell> = orbFieldCells(orbCell)

  /**
   * Skill 1: Unstable Orb — stays at [orbCell], zapping enemies within 2 cells for randomized 2–6 stun turns
   * (point-blank range <= 1 enemies suffer Overcharge: 4–6 stun turns) until all tendrils finish.
   */
  fun executeUnstableOrb(
    state: MultiSnapshot,
    orbCell: BoardCell,
    rng: Random = Random.Default,
  ): MultiSnapshot? {
    if (!canUseSkill(state, JuggernautSkill.UNSTABLE_ORB)) return null
    if (!inBounds(orbCell.row, orbCell.col)) return null

    val bossCell = findBossCell(state.board) ?: orbCell
    val meta = state.cellMeta.toMutableMap()
    var nextSeq = state.vfxSeq
    var lastOrbDisconnect = state.lastOrbDisconnectVfx
    val prevOrb = state.activeOrbCell
    if (prevOrb != null && state.orbTetheredCells.isNotEmpty()) {
      val prevLast = state.orbTetheredCells.last()
      nextSeq += 1L
      lastOrbDisconnect = OrbDisconnectVfxEvent(nextSeq, prevOrb, prevLast, prevLast)
    }

    val zapped = mutableListOf<BoardCell>()
    val stunMap = mutableMapOf<BoardCell, Int>()
    for (r in 0 until BOARD_SIZE) {
      for (c in 0 until BOARD_SIZE) {
        val occ = state.board[r][c] ?: continue
        if (occ.color != PieceColor.BLACK) {
          val dist = maxOf(abs(r - orbCell.row), abs(c - orbCell.col))
          if (dist <= ORB_ZAP_RANGE) {
            val targetCell = BoardCell(r, c)
            val prev = meta[targetCell] ?: PieceMeta()
            val minStun = if (dist <= 1) 4 else ORB_STUN_MIN_TURNS
            val stunLevel = rng.nextInt(minStun, ORB_STUN_MAX_TURNS + 1)
            meta[targetCell] = prev.copy(stunTurns = stunLevel)
            zapped.add(targetCell)
            stunMap[targetCell] = stunLevel
          }
        }
      }
    }

    nextSeq += 1L
    val nextCds = state.juggernautSkillCooldowns.toMutableMap()
    nextCds[JuggernautSkill.UNSTABLE_ORB] = JuggernautSkill.UNSTABLE_ORB.cooldown

    return finishTurn(
      state = state.copy(
        juggernautSkillCooldowns = nextCds,
        activeOrbCell = orbCell,
        orbTetheredCells = zapped.toSet(),
        lastOrbDisconnectVfx = lastOrbDisconnect,
        lastUnstableOrbVfx = UnstableOrbVfxEvent(nextSeq, orbCell, zapped, fromCell = bossCell, stunTurnsByCell = stunMap),
      ),
      board = state.board,
      meta = meta,
      lastFrom = bossCell,
      lastTo = orbCell,
      vfxSeq = nextSeq,
      lastHit = state.lastJuggernautHitVfx,
      lastIllusionTrigger = state.lastIllusionTriggeredVfx,
      winnerOverride = null,
      skipCooldownTickFor = JuggernautSkill.UNSTABLE_ORB,
    )
  }

  /**
   * Skill 2 (Phase 1): Eater — throws a dark crimson orb to [orbCell], expands within range 2,
   * devours everything White touched (blackens & disappears, sparing White King), records fallen pieces,
   * and marks every previously occupied devoured cell Withered for 3 seconds (blocking movement & revive).
   */
  fun executeEater(
    state: MultiSnapshot,
    orbCell: BoardCell,
    nowMs: Long = System.currentTimeMillis(),
  ): MultiSnapshot? {
    if (!canUseSkill(state, JuggernautSkill.EATER)) return null
    if (!inBounds(orbCell.row, orbCell.col)) return null

    val bossCell = findBossCell(state.board) ?: orbCell
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    val deadPieces = state.deadPieceRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    val nextTethers = state.orbTetheredCells.toMutableSet()
    var lastOrbDisconnect = state.lastOrbDisconnectVfx
    var nextSeq = state.vfxSeq
    val nextWithered = state.witheredUntilMs.filterValues { it > nowMs }.toMutableMap()

    val devouredCells = mutableListOf<BoardCell>()
    val witheredCells = mutableListOf<BoardCell>()
    val witherExpiry = nowMs + WITHERED_DURATION_MS

    for (r in (orbCell.row - EATER_RANGE)..(orbCell.row + EATER_RANGE)) {
      for (c in (orbCell.col - EATER_RANGE)..(orbCell.col + EATER_RANGE)) {
        if (!inBounds(r, c)) continue
        val cell = BoardCell(r, c)
        val occ = grid[r][c] ?: continue
        if (occ.color == PieceColor.BLACK || occ.type == PieceType.KING) continue

        val prevMeta = meta[cell]
        if (prevMeta?.secondLife == true) {
          meta[cell] = prevMeta.copy(secondLife = false, hpFloat = 1f)
          devouredCells.add(cell)
          continue
        }

        recordFallenWhitePiece(deadPieces, deadPawns, cell, occ, prevMeta)
        grid[r][c] = null
        meta.remove(cell)
        if (nextTethers.remove(cell) && state.activeOrbCell != null) {
          nextSeq += 1L
          lastOrbDisconnect = OrbDisconnectVfxEvent(nextSeq, state.activeOrbCell, cell, cell)
        }
        devouredCells.add(cell)
        nextWithered[cell] = witherExpiry
        witheredCells.add(cell)
      }
    }

    nextSeq += 1L
    val nextCds = state.juggernautSkillCooldowns.toMutableMap()
    nextCds[JuggernautSkill.EATER] = JuggernautSkill.EATER.cooldown

    return finishTurn(
      state = state.copy(
        juggernautSkillCooldowns = nextCds,
        witheredUntilMs = nextWithered.toMap(),
        deadPawnRecords = deadPawns.mapValues { it.value.toList() },
        deadPieceRecords = deadPieces.mapValues { it.value.toList() },
        orbTetheredCells = nextTethers,
        lastOrbDisconnectVfx = lastOrbDisconnect,
        lastEaterVfx = EaterVfxEvent(
          id = nextSeq,
          fromCell = bossCell,
          orbCell = orbCell,
          devouredCells = devouredCells,
          witheredCells = witheredCells,
        ),
      ),
      board = grid.map { it.toList() },
      meta = meta,
      lastFrom = bossCell,
      lastTo = orbCell,
      vfxSeq = nextSeq,
      lastHit = state.lastJuggernautHitVfx,
      lastIllusionTrigger = state.lastIllusionTriggeredVfx,
      winnerOverride = null,
      skipCooldownTickFor = JuggernautSkill.EATER,
      nowMs = nowMs,
    )
  }

  /** Computes all cells hit by a wide Rainbow 3×3 spectral beam fired along any angle from [from] through [target]. */
  fun beamCellsForIllusionaryBeam(from: BoardCell, target: BoardCell): List<BoardCell> {
    val dx = (target.col - from.col).toFloat()
    val dy = (target.row - from.row).toFloat()
    val len = hypot(dx, dy)
    if (len < 0.01f) return emptyList()
    val ux = dx / len
    val uy = dy / len

    val hit = mutableListOf<BoardCell>()
    for (r in 0 until BOARD_SIZE) {
      for (c in 0 until BOARD_SIZE) {
        if (r == from.row && c == from.col) continue
        val px = (c - from.col).toFloat()
        val py = (r - from.row).toFloat()
        val proj = px * ux + py * uy
        if (proj <= 0f) continue
        val perp = abs(px * uy - py * ux)
        if (perp <= 1.45f) {
          hit.add(BoardCell(r, c))
        }
      }
    }
    return hit
  }

  /**
   * Skill 3 (Phase 1): Illusionary Beam — fires a fast, violent Rainbow 3×3 beam at any angle:
   * - 1–2 hit enemies become illusions (same positions, chosen as far apart from each other as possible when 2).
   * - 3–5 remaining hit non-King enemies are killed outright!
   */
  fun executeIllusionaryBeam(
    state: MultiSnapshot,
    targetCell: BoardCell,
    rng: Random = Random.Default,
  ): MultiSnapshot? {
    if (!canUseSkill(state, JuggernautSkill.ILLUSIONARY_BEAM)) return null
    val bossCell = findBossCell(state.board) ?: return null
    val beamCells = beamCellsForIllusionaryBeam(bossCell, targetCell)
    if (beamCells.isEmpty()) return null

    val enemyHits =
      beamCells.filter { c ->
        val p = state.board[c.row][c.col]
        p != null && p.color != PieceColor.BLACK && !(state.cellMeta[c]?.isIllusion == true)
      }
    val nonKingHits = enemyHits.filter { state.board[it.row][it.col]?.type != PieceType.KING }
    val illusionPool = if (nonKingHits.isNotEmpty()) nonKingHits else enemyHits

    val illusionCells: List<BoardCell> =
      when {
        illusionPool.isEmpty() -> emptyList()
        illusionPool.size == 1 -> listOf(illusionPool[0])
        else -> {
          val desiredCount = if (rng.nextBoolean()) 2 else 1
          if (desiredCount == 1) {
            listOf(illusionPool[rng.nextInt(illusionPool.size)])
          } else {
            val first = illusionPool[rng.nextInt(illusionPool.size)]
            val farthest =
              illusionPool
                .filter { it != first }
                .maxByOrNull { hypot((it.col - first.col).toDouble(), (it.row - first.row).toDouble()) }
            listOfNotNull(first, farthest)
          }
        }
      }

    val killPool = nonKingHits.filter { it !in illusionCells }
    val killTargetCount = rng.nextInt(3, 6)
    val killedCells = killPool.shuffled(rng).take(killTargetCount)

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    val deadPieces = state.deadPieceRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    val nextTethers = state.orbTetheredCells.toMutableSet()
    var lastOrbDisconnect = state.lastOrbDisconnectVfx
    var nextSeq = state.vfxSeq

    for (illCell in illusionCells) {
      val prev = meta[illCell] ?: PieceMeta()
      meta[illCell] = prev.copy(isIllusion = true)
    }

    for (kc in killedCells) {
      val occ = grid[kc.row][kc.col]
      val prevMeta = meta[kc]
      if (prevMeta?.secondLife == true) {
        meta[kc] = prevMeta.copy(secondLife = false, hpFloat = 1f)
        continue
      }
      if (occ != null && occ.color == PieceColor.WHITE) {
        recordFallenWhitePiece(deadPieces, deadPawns, kc, occ, prevMeta)
      }
      grid[kc.row][kc.col] = null
      meta.remove(kc)
      if (nextTethers.remove(kc) && state.activeOrbCell != null) {
        nextSeq += 1L
        lastOrbDisconnect = OrbDisconnectVfxEvent(nextSeq, state.activeOrbCell, kc, kc)
      }
    }

    nextSeq += 1L
    val nextCds = state.juggernautSkillCooldowns.toMutableMap()
    nextCds[JuggernautSkill.ILLUSIONARY_BEAM] = JuggernautSkill.ILLUSIONARY_BEAM.cooldown

    return finishTurn(
      state = state.copy(
        juggernautSkillCooldowns = nextCds,
        deadPawnRecords = deadPawns.mapValues { it.value.toList() },
        deadPieceRecords = deadPieces.mapValues { it.value.toList() },
        orbTetheredCells = nextTethers,
        lastOrbDisconnectVfx = lastOrbDisconnect,
        lastIllusionaryBeamVfx =
          IllusionaryBeamVfxEvent(
            id = nextSeq,
            fromCell = bossCell,
            targetCell = targetCell,
            beamCells = beamCells,
            illusionCell = illusionCells.firstOrNull(),
            illusionCells = illusionCells,
            killedCells = killedCells,
          ),
      ),
      board = grid.map { it.toList() },
      meta = meta,
      lastFrom = bossCell,
      lastTo = targetCell,
      vfxSeq = nextSeq,
      lastHit = state.lastJuggernautHitVfx,
      lastIllusionTrigger = state.lastIllusionTriggeredVfx,
      winnerOverride = null,
      skipCooldownTickFor = JuggernautSkill.ILLUSIONARY_BEAM,
    )
  }

  /**
   * Apotheosis (Phase 2) Skill 1: Damned
   * - Cleaves half the chessboard in two (4×8 Left cols 0..3 or Right cols 4..7), eliminating White pieces inside except Queen or King.
   * - Fires 3–6 randomized Demon Snipes at randomized intervals (black & red impact frame),
   *   excluding Queen, King, and Rook (and Enhanced Rook).
   */
  fun executeDamned(
    state: MultiSnapshot,
    rng: Random = Random.Default,
  ): MultiSnapshot? {
    if (!canUseApotheosisSkill(state, ApotheosisSkill.DAMNED)) return null
    val bossCell = findBossCell(state.board) ?: return null

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    val deadPieces = state.deadPieceRecords.mapValues { it.value.toMutableList() }.toMutableMap()

    // Divide the chessboard into two 4x8 halves along center seam (Left 0..3 or Right 4..7)
    val halvedCols = if (rng.nextBoolean()) setOf(0, 1, 2, 3) else setOf(4, 5, 6, 7)

    // 1. Halve the chosen half of the chessboard (except Queen or King)
    for (r in 0 until BOARD_SIZE) {
      for (c in halvedCols) {
        val cell = BoardCell(r, c)
        val occ = grid[r][c] ?: continue
        if (occ.color != PieceColor.WHITE) continue
        if (occ.type == PieceType.KING || occ.type == PieceType.QUEEN) continue
        val prevMeta = meta[cell]
        if (prevMeta?.secondLife == true) {
          meta[cell] = prevMeta.copy(secondLife = false, hpFloat = 1f)
          continue
        }
        recordFallenWhitePiece(deadPieces, deadPawns, cell, occ, prevMeta)
        grid[r][c] = null
        meta.remove(cell)
      }
    }

    // 2. Demon Snipes (randomized 3..6 at randomized intervals), excluding Queen, King, and Rook!
    val snipePool = mutableListOf<BoardCell>()
    for (r in 0 until BOARD_SIZE) {
      for (c in 0 until BOARD_SIZE) {
        val occ = grid[r][c] ?: continue
        if (occ.color != PieceColor.WHITE) continue
        if (
          occ.type == PieceType.KING ||
            occ.type == PieceType.QUEEN ||
            occ.type == PieceType.ROOK ||
            occ.type == PieceType.ENHANCED_ROOK ||
            occ.type == PieceType.BARRICADE
        ) {
          continue
        }
        snipePool.add(BoardCell(r, c))
      }
    }

    val desiredSnipes = rng.nextInt(3, 7) // 3..6 Demon Snipes
    val chosenSnipes = snipePool.shuffled(rng).take(desiredSnipes)
    val strikes = mutableListOf<DamnedSnipeStrike>()

    val rawDelays =
      List(chosenSnipes.size) { idx ->
        if (chosenSnipes.size == 1) 0.14f
        else (0.06f + idx * (0.64f / chosenSnipes.size) + rng.nextFloat() * 0.08f).coerceIn(0.05f, 0.74f)
      }.sorted()

    chosenSnipes.forEachIndexed { idx, cell ->
      val occ = grid[cell.row][cell.col]
      val prevMeta = meta[cell]
      if (occ != null && prevMeta?.secondLife == true) {
        meta[cell] = prevMeta.copy(secondLife = false, hpFloat = 1f)
      } else if (occ != null) {
        recordFallenWhitePiece(deadPieces, deadPawns, cell, occ, prevMeta)
        grid[cell.row][cell.col] = null
        meta.remove(cell)
      }
      strikes.add(DamnedSnipeStrike(targetCell = cell, delayFraction = rawDelays[idx]))
    }

    val nextSeq = state.vfxSeq + 1L
    val nextCds = state.apotheosisSkillCooldowns.toMutableMap()
    nextCds[ApotheosisSkill.DAMNED] = ApotheosisSkill.DAMNED.cooldown

    return finishTurn(
      state = state.copy(
        apotheosisSkillCooldowns = nextCds,
        deadPawnRecords = deadPawns.mapValues { it.value.toList() },
        deadPieceRecords = deadPieces.mapValues { it.value.toList() },
        lastDamnedVfx = DamnedVfxEvent(
          id = nextSeq,
          bossCell = bossCell,
          splitRows = emptySet(),
          halvedCols = halvedCols,
          strikes = strikes,
        ),
      ),
      board = grid.map { it.toList() },
      meta = meta,
      lastFrom = bossCell,
      lastTo = bossCell,
      vfxSeq = nextSeq,
      lastHit = state.lastJuggernautHitVfx,
      lastIllusionTrigger = state.lastIllusionTriggeredVfx,
      winnerOverride = null,
      skipApotheosisCooldownTickFor = ApotheosisSkill.DAMNED,
    )
  }

  /**
   * Apotheosis (Phase 2) Skill 2: Effort — tick damage during live 2.0s hold-and-drag beam.
   * Deals 0.25 dmg per 0.5s tick to White pieces touched without ending the turn until finishEffortBeam().
   */
  fun applyEffortBeamTick(
    state: MultiSnapshot,
    hitCells: List<BoardCell>,
    beamEndXNorm: Float,
    beamEndYNorm: Float,
  ): MultiSnapshot {
    if (!canUseApotheosisSkill(state, ApotheosisSkill.EFFORT)) return state
    val bossCell = findBossCell(state.board) ?: return state
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val deadPawns = state.deadPawnRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    val deadPieces = state.deadPieceRecords.mapValues { it.value.toMutableList() }.toMutableMap()
    var winner: PieceColor? = state.winner
    val damagedCells = mutableListOf<BoardCell>()

    for (cell in hitCells.distinct()) {
      if (!inBounds(cell.row, cell.col)) continue
      val occ = grid[cell.row][cell.col] ?: continue
      if (occ.color != PieceColor.WHITE) continue
      if (occ.type == PieceType.BARRICADE || occ.type == PieceType.WALL || occ.type == PieceType.GATE) continue

      val curMeta = meta[cell] ?: PieceMeta()
      val nextHpFloat = (curMeta.hpFloat - EFFORT_DAMAGE_PER_TICK).coerceAtLeast(0f)
      damagedCells.add(cell)

      if (nextHpFloat <= 0.001f) {
        if (curMeta.secondLife) {
          meta[cell] = curMeta.copy(secondLife = false, hpFloat = 1f)
        } else {
          recordFallenWhitePiece(deadPieces, deadPawns, cell, occ, curMeta)
          grid[cell.row][cell.col] = null
          meta.remove(cell)
          if (occ.type == PieceType.KING) {
            winner = PieceColor.BLACK
          }
        }
      } else {
        meta[cell] = curMeta.copy(hpFloat = nextHpFloat)
      }
    }

    if (winner == null && grid.flatten().count { it?.color == PieceColor.WHITE } == 0) {
      winner = PieceColor.BLACK
    }

    val nextSeq = state.vfxSeq + 1L
    return state.copy(
      board = grid.map { it.toList() },
      cellMeta = meta.toMap(),
      deadPawnRecords = deadPawns.mapValues { it.value.toList() },
      deadPieceRecords = deadPieces.mapValues { it.value.toList() },
      winner = winner,
      lastEffortTickVfx = EffortTickVfxEvent(
        id = nextSeq,
        bossCell = bossCell,
        beamEndXNorm = beamEndXNorm,
        beamEndYNorm = beamEndYNorm,
        hitCells = damagedCells,
      ),
      vfxSeq = nextSeq,
    )
  }

  /** Completes Effort after the 2s hold-drag ends, applying cooldown and ending Black's turn. */
  fun finishEffortBeam(state: MultiSnapshot): MultiSnapshot {
    if (state.gameMode != GameMode.JUGGERNAUT || state.isTerminal) return state
    val bossCell = findBossCell(state.board)
    val nextCds = state.apotheosisSkillCooldowns.toMutableMap()
    nextCds[ApotheosisSkill.EFFORT] = ApotheosisSkill.EFFORT.cooldown
    return finishTurn(
      state = state.copy(apotheosisSkillCooldowns = nextCds),
      board = state.board,
      meta = state.cellMeta.toMutableMap(),
      lastFrom = bossCell,
      lastTo = bossCell,
      vfxSeq = state.vfxSeq,
      lastHit = state.lastJuggernautHitVfx,
      lastIllusionTrigger = state.lastIllusionTriggeredVfx,
      winnerOverride = state.winner,
      skipApotheosisCooldownTickFor = ApotheosisSkill.EFFORT,
    )
  }

  private fun finishTurn(
    state: MultiSnapshot,
    board: List<List<Piece?>>,
    meta: MutableMap<BoardCell, PieceMeta>,
    lastFrom: BoardCell?,
    lastTo: BoardCell?,
    vfxSeq: Long,
    lastHit: JuggernautHitVfxEvent?,
    lastIllusionTrigger: IllusionTriggeredVfxEvent?,
    winnerOverride: PieceColor?,
    skipCooldownTickFor: JuggernautSkill? = null,
    skipApotheosisCooldownTickFor: ApotheosisSkill? = null,
    nowMs: Long = System.currentTimeMillis(),
  ): MultiSnapshot {
    val justMoved = state.turn
    val nextTurn = justMoved.opposite
    val nextTurnCount = state.turnCount + 1
    var nextSurvived = state.juggernautTurnsSurvived
    var winner = winnerOverride

    val nextFire = state.scourgeFireTurns.toMutableMap()
    val nextCds = state.juggernautSkillCooldowns.toMutableMap()
    val nextApothCds = state.apotheosisSkillCooldowns.toMutableMap()
    var nextActiveOrb = state.activeOrbCell
    val nextTethers = state.orbTetheredCells.toMutableSet()
    val nextWithered = state.witheredUntilMs.filterValues { it > nowMs }

    if (justMoved == PieceColor.BLACK) {
      nextSurvived += 1
      val expiredFires = mutableListOf<BoardCell>()
      nextFire.keys.forEach { cell ->
        val rem = (nextFire[cell] ?: 0) - 1
        if (rem <= 0) expiredFires.add(cell) else nextFire[cell] = rem
      }
      expiredFires.forEach { nextFire.remove(it) }

      JuggernautSkill.entries.forEach { skill ->
        if (skill != skipCooldownTickFor) {
          val cur = nextCds[skill] ?: 0
          if (cur > 0) nextCds[skill] = cur - 1
        }
      }
      ApotheosisSkill.entries.forEach { skill ->
        if (skill != skipApotheosisCooldownTickFor) {
          val cur = nextApothCds[skill] ?: 0
          if (cur > 0) nextApothCds[skill] = cur - 1
        }
      }
    } else {
      val keys = meta.keys.toList()
      for (cell in keys) {
        val m = meta[cell] ?: continue
        val occ = board.getOrNull(cell.row)?.getOrNull(cell.col)
        if (occ?.color == PieceColor.WHITE && m.stunTurns > 0) {
          meta[cell] = m.copy(stunTurns = m.stunTurns - 1)
        }
      }
    }

    var nextVfxSeq = vfxSeq
    var nextOrbDisconnect = state.lastOrbDisconnectVfx
    if (nextActiveOrb != null) {
      val finished =
        nextTethers.filter { cell ->
          val occ = board.getOrNull(cell.row)?.getOrNull(cell.col)
          val m = meta[cell]
          occ == null || occ.color == PieceColor.BLACK || (m?.stunTurns ?: 0) <= 0
        }
      if (finished.isNotEmpty()) {
        nextTethers.removeAll(finished.toSet())
        val lastFinished = finished.last()
        nextVfxSeq += 1L
        nextOrbDisconnect = OrbDisconnectVfxEvent(nextVfxSeq, nextActiveOrb, lastFinished, lastFinished)
      }
      if (nextTethers.isEmpty() && skipCooldownTickFor != JuggernautSkill.UNSTABLE_ORB) {
        nextActiveOrb = null
      }
    }

    // No survival turn cap! Match ends only when White wins (defeating Phase 2 Apotheosis) or White has no pieces / loses King.
    if (winner == null) {
      val whitePieces = board.flatten().filterNotNull().filter { it.color == PieceColor.WHITE }
      if (whitePieces.isEmpty() || whitePieces.none { it.type == PieceType.KING }) {
        winner = PieceColor.BLACK
      }
    }

    return state.copy(
      board = board,
      cellMeta = meta.toMap(),
      turn = if (winner != null) justMoved else nextTurn,
      turnCount = nextTurnCount,
      winner = winner,
      abilitiesUsedThisTurn = if (nextTurn == PieceColor.WHITE) 0 else state.abilitiesUsedThisTurn,
      bonusAbilitiesThisTurn = if (nextTurn == PieceColor.WHITE) 0 else state.bonusAbilitiesThisTurn,
      summonedThisTurn = if (nextTurn == PieceColor.WHITE) false else state.summonedThisTurn,
      lastMoveFrom = lastFrom,
      lastMoveTo = lastTo,
      juggernautTurnsSurvived = nextSurvived,
      scourgeFireTurns = nextFire,
      witheredUntilMs = nextWithered,
      juggernautSkillCooldowns = nextCds,
      apotheosisSkillCooldowns = nextApothCds,
      activeOrbCell = nextActiveOrb,
      orbTetheredCells = nextTethers,
      lastOrbDisconnectVfx = nextOrbDisconnect,
      lastJuggernautHitVfx = lastHit,
      lastIllusionTriggeredVfx = lastIllusionTrigger,
      vfxSeq = nextVfxSeq,
    )
  }
}
