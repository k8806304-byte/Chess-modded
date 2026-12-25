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
  HELL_PATH(
    label = "Hell Path",
    shortLabel = "Hell Path",
    cooldown = 2,
    desc = "Charge up to 5 cells, crush final blocker & leave violent fire",
  ),
  ILLUSIONARY_BEAM(
    label = "Illusionary Beam",
    shortLabel = "Illusion",
    cooldown = 3,
    desc = "Rainbow 3×3 beam kills 3–5 & illusions 1–2 hit enemies",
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

data class HellPathVfxEvent(
  val id: Long,
  val path: List<BoardCell>,
  val crushedCell: BoardCell? = null,
  val shovedCells: List<Pair<BoardCell, BoardCell>> = emptyList(),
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

object JuggernautEngine {
  const val BOARD_SIZE = 8
  const val BOSS_MAX_HP = 5
  const val ORB_ZAP_RANGE = 2
  const val ORB_STUN_MIN_TURNS = 2
  const val ORB_STUN_MAX_TURNS = 6
  const val HELL_PATH_MAX_STEPS = 5
  const val SCOURGE_FIRE_DURATION = 4
  const val STUN_DURATION_TURNS = 2
  const val SURVIVAL_TARGET_TURNS = 15

  fun initialSnapshot(arcaneMode: Boolean = false): MultiSnapshot {
    val grid = List(BOARD_SIZE) { MutableList<Piece?>(BOARD_SIZE) { null } }

    // White challenger army (standard back rank + pawns)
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
    backRank.forEachIndexed { col, type ->
      grid[7][col] = Piece(PieceColor.WHITE, type)
      grid[6][col] = Piece(PieceColor.WHITE, PieceType.PAWN)
    }

    // Black Juggernaut Boss (Phase 1 Balanced: Rook movement, 5 HP, cannot attack)
    val bossStart = BoardCell(0, 4)
    grid[bossStart.row][bossStart.col] = Piece(PieceColor.BLACK, PieceType.JUGGERNAUT)

    val board = grid.map { it.toList() }
    val meta = mapOf(bossStart to PieceMeta(hp = BOSS_MAX_HP))

    return MultiSnapshot(
      gameMode = GameMode.JUGGERNAUT,
      arcaneMode = arcaneMode,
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
      juggernautTurnsSurvived = 0,
      scourgeFireTurns = emptyMap(),
      juggernautSkillCooldowns = emptyMap(),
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

  fun canUseSkill(state: MultiSnapshot, skill: JuggernautSkill): Boolean {
    if (state.gameMode != GameMode.JUGGERNAUT || state.isTerminal) return false
    if (state.turn != PieceColor.BLACK) return false
    if (findBossCell(state.board) == null) return false
    return (state.juggernautSkillCooldowns[skill] ?: 0) == 0
  }

  fun legalMovesForCell(
    state: MultiSnapshot,
    cell: BoardCell,
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): List<MultiMove> {
    if (state.isTerminal) return emptyList()
    val piece = state.board.getOrNull(cell.row)?.getOrNull(cell.col) ?: return emptyList()
    if (piece.color != state.turn) return emptyList()
    val meta = state.cellMeta[cell]
    if ((meta?.frozenTurns ?: 0) > 0 || (meta?.stunTurns ?: 0) > 0) return emptyList()

    val moves = mutableListOf<MultiMove>()

    // Juggernaut Boss: Rook template ONLY, CANNOT attack
    if (piece.type == PieceType.JUGGERNAUT) {
      val dirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
      for ((dr, dc) in dirs) {
        var r = cell.row + dr
        var c = cell.col + dc
        while (inBounds(r, c)) {
          if (state.board[r][c] != null) break // cannot attack or jump
          moves.add(MultiMove(from = cell, to = BoardCell(r, c), piece = piece))
          r += dr
          c += dc
        }
      }
      return moves
    }

    // White challenger pieces
    fun addMove(nr: Int, nc: Int, promo: PieceType? = null) {
      if (!inBounds(nr, nc)) return
      val occ = state.board[nr][nc]
      if (occ != null && occ.color == piece.color) return
      moves.add(
        MultiMove(
          from = cell,
          to = BoardCell(nr, nc),
          piece = piece,
          capturedPiece = occ,
          promotion = promo,
        )
      )
    }

    fun slide(dirs: List<Pair<Int, Int>>) {
      for ((dr, dc) in dirs) {
        var r = cell.row + dr
        var c = cell.col + dc
        while (inBounds(r, c)) {
          val occ = state.board[r][c]
          if (occ == null) {
            moves.add(MultiMove(cell, BoardCell(r, c), piece))
          } else {
            if (occ.color != piece.color) {
              moves.add(MultiMove(cell, BoardCell(r, c), piece, capturedPiece = occ))
            }
            break
          }
          r += dr
          c += dc
        }
      }
    }

    when (piece.type) {
      PieceType.PAWN -> {
        val dir = -1
        val oneR = cell.row + dir
        if (inBounds(oneR, cell.col) && state.board[oneR][cell.col] == null) {
          if (oneR == 0) addMove(oneR, cell.col, PieceType.QUEEN) else addMove(oneR, cell.col)
          val twoR = cell.row + 2 * dir
          if (cell.row == 6 && inBounds(twoR, cell.col) && state.board[twoR][cell.col] == null) {
            addMove(twoR, cell.col)
          }
        }
        for (dc in listOf(-1, 1)) {
          val nc = cell.col + dc
          if (inBounds(oneR, nc)) {
            val occ = state.board[oneR][nc]
            if (occ != null && occ.color != piece.color) {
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

  fun applyMove(state: MultiSnapshot, move: MultiMove): MultiSnapshot {
    if (state.isTerminal) return state
    val mover = move.piece
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val fromMeta = meta[move.from] ?: PieceMeta()
    var nextVfxSeq = state.vfxSeq
    var lastHit = state.lastJuggernautHitVfx
    var lastIllusionTrigger = state.lastIllusionTriggeredVfx
    var lastOrbDisconnect = state.lastOrbDisconnectVfx
    val activeOrb = state.activeOrbCell
    val nextTethers = state.orbTetheredCells.toMutableSet()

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
      )
    }

    val targetPiece = grid[move.to.row][move.to.col]

    // 2. White attacking the Juggernaut deals 1 HP damage (attacker stays put until HP hits 0)
    if (targetPiece?.type == PieceType.JUGGERNAUT && mover.color == PieceColor.WHITE) {
      val bossMeta = meta[move.to] ?: PieceMeta(hp = BOSS_MAX_HP)
      val nextHp = (bossMeta.hp - 1).coerceAtLeast(0)
      nextVfxSeq += 1L
      lastHit = JuggernautHitVfxEvent(nextVfxSeq, move.to, nextHp)

      return if (nextHp <= 0) {
        grid[move.to.row][move.to.col] = move.promotion?.let { Piece(mover.color, it) } ?: mover
        grid[move.from.row][move.from.col] = null
        meta.remove(move.to)
        meta.remove(move.from)
        meta[move.to] = fromMeta
        if (nextTethers.remove(move.from) && activeOrb != null) {
          val dist = maxOf(abs(move.to.row - activeOrb.row), abs(move.to.col - activeOrb.col))
          if (dist > ORB_ZAP_RANGE) {
            nextVfxSeq += 1L
            lastOrbDisconnect = OrbDisconnectVfxEvent(nextVfxSeq, activeOrb, move.from, move.to)
          } else {
            nextTethers.add(move.to)
          }
        }
        finishTurn(
          state = state.copy(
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
        )
      } else {
        meta[move.to] = bossMeta.copy(hp = nextHp)
        finishTurn(
          state = state.copy(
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
          winnerOverride = null,
        )
      }
    }

    // 3. Normal move — check if destination has Scourge Flaming Fire -> recoil 1 cell away!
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

    val placedPiece = move.promotion?.let { Piece(mover.color, it) } ?: mover
    grid[move.from.row][move.from.col] = null
    meta.remove(move.from)
    grid[landingCell.row][landingCell.col] = placedPiece
    meta[landingCell] = fromMeta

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

    return finishTurn(
      state = state.copy(
        orbTetheredCells = nextTethers,
        lastOrbDisconnectVfx = lastOrbDisconnect,
        lastScourgeRecoilVfx = lastScourgeRecoil,
      ),
      board = grid.map { it.toList() },
      meta = meta,
      lastFrom = move.from,
      lastTo = landingCell,
      vfxSeq = nextVfxSeq,
      lastHit = lastHit,
      lastIllusionTrigger = lastIllusionTrigger,
      winnerOverride = null,
    )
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
   * Calculates the straight or diagonal charge path (max 5 cells) from Juggernaut toward [targetCell].
   * Buffed: may include a single blocking enemy piece strictly at the intended last position (earlier steps empty).
   */
  fun hellPathCells(
    state: MultiSnapshot,
    bossCell: BoardCell,
    targetCell: BoardCell,
  ): List<BoardCell> {
    if (targetCell == bossCell) return emptyList()
    val drRaw = targetCell.row - bossCell.row
    val dcRaw = targetCell.col - bossCell.col
    val absR = abs(drRaw)
    val absC = abs(dcRaw)

    val (dr, dc) =
      when {
        absR == 0 && absC > 0 -> 0 to dcRaw.sign
        absC == 0 && absR > 0 -> drRaw.sign to 0
        absR == absC && absR > 0 -> drRaw.sign to dcRaw.sign
        // Snap non-exact tap to nearest of the 8 straight/diagonal directions
        absR > absC * 2 -> drRaw.sign to 0
        absC > absR * 2 -> 0 to dcRaw.sign
        else -> drRaw.sign to dcRaw.sign
      }

    val isExactRay = (absR == 0 || absC == 0 || absR == absC)
    val intendedSteps =
      if (isExactRay) maxOf(absR, absC).coerceIn(1, HELL_PATH_MAX_STEPS)
      else HELL_PATH_MAX_STEPS

    val path = mutableListOf<BoardCell>()
    var r = bossCell.row + dr
    var c = bossCell.col + dc
    for (step in 1..intendedSteps) {
      if (!inBounds(r, c)) return path
      val occ = state.board[r][c]
      if (occ != null) {
        // Can crush a blocking enemy strictly at the intended last position only!
        if (step == intendedSteps && occ.color != PieceColor.BLACK) {
          path.add(BoardCell(r, c))
        }
        return path
      }
      path.add(BoardCell(r, c))
      r += dr
      c += dc
    }
    return path
  }

  /** Returns all selectable destination cells for Hell Path (open ray cells + final blocking enemy along each ray). */
  fun hellPathSelectableCells(state: MultiSnapshot, bossCell: BoardCell): Set<BoardCell> {
    val valid = mutableSetOf<BoardCell>()
    val dirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, -1 to 1, 1 to -1, 1 to 1)
    for ((dr, dc) in dirs) {
      for (step in 1..HELL_PATH_MAX_STEPS) {
        val r = bossCell.row + dr * step
        val c = bossCell.col + dc * step
        if (!inBounds(r, c)) break
        val occ = state.board[r][c]
        if (occ == null) {
          valid.add(BoardCell(r, c))
        } else {
          if (occ.color != PieceColor.BLACK) {
            valid.add(BoardCell(r, c))
          }
          break
        }
      }
    }
    return valid
  }

  /**
   * Skill 2: Hell Path — charges in a straight/diagonal direction (max 5 cells), crushing a blocker at final cell,
   * unleashing a seismic impact shove on orthogonally adjacent enemies, and leaving 4-turn violent fire.
   */
  fun executeHellPath(state: MultiSnapshot, targetCell: BoardCell): MultiSnapshot? {
    if (!canUseSkill(state, JuggernautSkill.HELL_PATH)) return null
    val bossCell = findBossCell(state.board) ?: return null
    val steps = hellPathCells(state, bossCell, targetCell)
    if (steps.isEmpty()) return null

    val dest = steps.last()
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val bossPiece = grid[bossCell.row][bossCell.col] ?: return null
    val bossMeta = meta[bossCell] ?: PieceMeta(hp = BOSS_MAX_HP)
    val crushedEnemy = grid[dest.row][dest.col]?.takeIf { it.color != PieceColor.BLACK }
    val crushedCell = if (crushedEnemy != null) dest else null
    val nextTethers = state.orbTetheredCells.toMutableSet()
    var lastOrbDisconnect = state.lastOrbDisconnectVfx
    var nextSeq = state.vfxSeq

    if (crushedCell != null) {
      meta.remove(dest)
      if (nextTethers.remove(dest) && state.activeOrbCell != null) {
        nextSeq += 1L
        lastOrbDisconnect = OrbDisconnectVfxEvent(nextSeq, state.activeOrbCell, dest, dest)
      }
    }

    grid[bossCell.row][bossCell.col] = null
    meta.remove(bossCell)
    grid[dest.row][dest.col] = bossPiece
    meta[dest] = bossMeta

    // Seismic shockwave: shove orthogonally adjacent non-Boss enemies 1 cell outward if space is empty
    val shovedList = mutableListOf<Pair<BoardCell, BoardCell>>()
    val orthoDirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
    for ((dr, dc) in orthoDirs) {
      val adjR = dest.row + dr
      val adjC = dest.col + dc
      if (!inBounds(adjR, adjC)) continue
      val adjCell = BoardCell(adjR, adjC)
      val adjPiece = grid[adjR][adjC] ?: continue
      if (adjPiece.color == PieceColor.BLACK) continue
      val pushR = adjR + dr
      val pushC = adjC + dc
      if (!inBounds(pushR, pushC) || grid[pushR][pushC] != null) continue
      val pushCell = BoardCell(pushR, pushC)
      grid[pushR][pushC] = adjPiece
      grid[adjR][adjC] = null
      val adjMeta = meta.remove(adjCell)
      if (adjMeta != null) meta[pushCell] = adjMeta
      shovedList.add(adjCell to pushCell)
      if (state.activeOrbCell != null && adjCell in nextTethers) {
        nextTethers.remove(adjCell)
        val dist = maxOf(abs(pushCell.row - state.activeOrbCell.row), abs(pushCell.col - state.activeOrbCell.col))
        if (dist > ORB_ZAP_RANGE) {
          nextSeq += 1L
          lastOrbDisconnect = OrbDisconnectVfxEvent(nextSeq, state.activeOrbCell, adjCell, pushCell)
        } else {
          nextTethers.add(pushCell)
        }
      }
    }

    // Leave behind violent Scourge flaming-hot fire on start + all intermediate squares traversed (4 turns)
    val nextFire = state.scourgeFireTurns.toMutableMap()
    nextFire[bossCell] = SCOURGE_FIRE_DURATION
    steps.dropLast(1).forEach { nextFire[it] = SCOURGE_FIRE_DURATION }

    val fullTrail = listOf(bossCell) + steps
    nextSeq += 1L
    val nextCds = state.juggernautSkillCooldowns.toMutableMap()
    nextCds[JuggernautSkill.HELL_PATH] = JuggernautSkill.HELL_PATH.cooldown

    return finishTurn(
      state = state.copy(
        scourgeFireTurns = nextFire,
        juggernautSkillCooldowns = nextCds,
        orbTetheredCells = nextTethers,
        lastOrbDisconnectVfx = lastOrbDisconnect,
        lastHellPathVfx = HellPathVfxEvent(nextSeq, fullTrail, crushedCell = crushedCell, shovedCells = shovedList),
      ),
      board = grid.map { it.toList() },
      meta = meta,
      lastFrom = bossCell,
      lastTo = dest,
      vfxSeq = nextSeq,
      lastHit = state.lastJuggernautHitVfx,
      lastIllusionTrigger = state.lastIllusionTriggeredVfx,
      winnerOverride = null,
      skipCooldownTickFor = JuggernautSkill.HELL_PATH,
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
   * Skill 3: Illusionary Beam — fires a fast, violent Rainbow 3×3 beam at any angle:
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

    // Pick 1–2 hit enemies to become illusions, maximizing separation when choosing 2!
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

    // Kill 3–5 remaining hit non-King enemies
    val killPool = nonKingHits.filter { it !in illusionCells }
    val killTargetCount = rng.nextInt(3, 6) // 3, 4, or 5
    val killedCells = killPool.shuffled(rng).take(killTargetCount)

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val nextTethers = state.orbTetheredCells.toMutableSet()
    var lastOrbDisconnect = state.lastOrbDisconnectVfx
    var nextSeq = state.vfxSeq

    for (illCell in illusionCells) {
      val prev = meta[illCell] ?: PieceMeta()
      meta[illCell] = prev.copy(isIllusion = true)
    }

    for (kc in killedCells) {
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
  ): MultiSnapshot {
    val justMoved = state.turn
    val nextTurn = justMoved.opposite
    val nextTurnCount = state.turnCount + 1
    var nextSurvived = state.juggernautTurnsSurvived
    var winner = winnerOverride

    // Tick down Scourge fire tiles & Stun on end of Black's turn
    val nextFire = state.scourgeFireTurns.toMutableMap()
    val nextCds = state.juggernautSkillCooldowns.toMutableMap()
    var nextActiveOrb = state.activeOrbCell
    val nextTethers = state.orbTetheredCells.toMutableSet()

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

      if (winner == null && nextSurvived >= SURVIVAL_TARGET_TURNS) {
        winner = PieceColor.BLACK
      }
    } else {
      // Tick down White piece stun after White finishes a turn
      val keys = meta.keys.toList()
      for (cell in keys) {
        val m = meta[cell] ?: continue
        val occ = board.getOrNull(cell.row)?.getOrNull(cell.col)
        if (occ?.color == PieceColor.WHITE && m.stunTurns > 0) {
          meta[cell] = m.copy(stunTurns = m.stunTurns - 1)
        }
      }
    }

    // Prune any tethered cells that no longer hold a stunned enemy piece and snap each completed tendril.
    // The Orb remains at activeOrbCell until ALL tendrils are done!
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

    // Also check if White has no pieces capable of hurting the Juggernaut left
    if (winner == null) {
      val whitePieces = board.flatten().count { it?.color == PieceColor.WHITE }
      if (whitePieces == 0) {
        winner = PieceColor.BLACK
      }
    }

    return state.copy(
      board = board,
      cellMeta = meta.toMap(),
      turn = if (winner != null) justMoved else nextTurn,
      turnCount = nextTurnCount,
      winner = winner,
      lastMoveFrom = lastFrom,
      lastMoveTo = lastTo,
      juggernautTurnsSurvived = nextSurvived,
      scourgeFireTurns = nextFire,
      juggernautSkillCooldowns = nextCds,
      activeOrbCell = nextActiveOrb,
      orbTetheredCells = nextTethers,
      lastOrbDisconnectVfx = nextOrbDisconnect,
      lastJuggernautHitVfx = lastHit,
      lastIllusionTriggeredVfx = lastIllusionTrigger,
      vfxSeq = nextVfxSeq,
    )
  }
}
