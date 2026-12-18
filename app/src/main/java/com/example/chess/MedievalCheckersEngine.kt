package com.example.chess

import com.example.studio.CustomMovementProfile
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.random.Random

/**
 * Rule engine for Checkers (8x8) and Expanded Medieval Type (28x20 RTS Kingdom Siege).
 *
 * Expanded Medieval mechanics:
 * - 28 rows x 20 cols with two 8x8 enclosed Kingdoms:
 *   - Black Keep interior: rows 1..8, cols 6..13 (7-HP Walls cols 5..14, 5-HP Gates at (9,9)-(9,10))
 *   - White Keep interior: rows 19..26, cols 6..13 (7-HP Walls cols 5..14, 5-HP Gates at (18,9)-(18,10))
 *   - Opposite side-wall Resource Depots inside both left & right Keep walls (cols 6 & 13).
 *   - 2–3 4x4 Resource Post Outposts far from Kingdoms (15s per +50% of 0.5 box, 100% -> 1 box, max 5).
 * - Pawns can move straight OR criss-cross diagonally forward onto empty squares.
 * - 4 movements per turn; no castables (Carriage ride/unload & Medic revive via movement range).
 */
object MedievalCheckersEngine {

  const val MEDIEVAL_ROWS = 28
  const val MEDIEVAL_COLS = 20
  const val KEEP_LEFT_WALL_COL = 5
  const val KEEP_RIGHT_WALL_COL = 14
  const val KEEP_COL_START = 6
  const val KEEP_COL_END = 13
  const val BLACK_TOP_WALL_ROW = 0
  const val BLACK_FRONT_WALL_ROW = 9
  const val WHITE_FRONT_WALL_ROW = 18
  const val WHITE_BOTTOM_WALL_ROW = 27
  const val GATE_LEFT_COL = 9
  const val GATE_RIGHT_COL = 10

  const val MEDIEVAL_MOVES_PER_TURN = 4
  const val WALL_HP = 7
  const val GATE_HP = 5
  const val CARRIAGE_CAPACITY = 3
  const val CARRIAGE_RANGE = 8
  const val MEDIC_RANGE = 3
  const val MEDIC_COOLDOWN = 3
  const val ARCHER_RANGE = 5

  const val OUTPOST_STEP_MS = 15_000L
  const val MAX_OUTPOST_BOXES = 5
  const val RESOURCE_TENTHS_PER_BOX = 100 // 1 box = 10 resource units

  fun carryCapacity(type: PieceType): Int =
    when (type) {
      PieceType.PAWN -> 1
      PieceType.ROOK,
      PieceType.ENHANCED_ROOK -> 2
      PieceType.KNIGHT,
      PieceType.HORSE -> 3
      PieceType.BISHOP,
      PieceType.ENHANCED_BISHOP -> 3
      PieceType.QUEEN -> 2
      PieceType.CARRIAGE -> 5
      PieceType.MEDIC -> 1
      PieceType.ARCHER -> 2
      else -> 0
    }

  // =========================================================================
  // Checkers (8x8)
  // =========================================================================

  fun initialCheckersSnapshot(): MultiSnapshot {
    val grid = List(8) { r ->
      List(8) { c ->
        val isDark = (r + c) % 2 == 1
        when {
          isDark && r in 0..2 -> Piece(PieceColor.BLACK, PieceType.CHECKER_MAN)
          isDark && r in 5..7 -> Piece(PieceColor.WHITE, PieceType.CHECKER_MAN)
          else -> null
        }
      }
    }
    return MultiSnapshot(
      gameMode = GameMode.CHECKERS,
      arcaneMode = false,
      gridSizeRows = 8,
      gridCols = 8,
      board = grid,
      initialBoard = grid,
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
      snapshot2P = null,
      killsByColor = mapOf(PieceColor.WHITE to 0, PieceColor.BLACK to 0),
    )
  }

  private fun checkerJumpMovesForCell(
    board: List<List<Piece?>>,
    cell: BoardCell,
    piece: Piece,
  ): List<MultiMove> {
    val dirs =
      if (piece.type == PieceType.CHECKER_KING) {
        listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
      } else if (piece.color == PieceColor.WHITE) {
        listOf(-1 to -1, -1 to 1)
      } else {
        listOf(1 to -1, 1 to 1)
      }
    val res = mutableListOf<MultiMove>()
    for ((dr, dc) in dirs) {
      val midR = cell.row + dr
      val midC = cell.col + dc
      val landR = cell.row + dr * 2
      val landC = cell.col + dc * 2
      if (landR !in 0..7 || landC !in 0..7) continue
      val jumped = board[midR][midC] ?: continue
      if (jumped.color == piece.color) continue
      if (board[landR][landC] != null) continue
      val crown =
        piece.type == PieceType.CHECKER_MAN &&
          ((piece.color == PieceColor.WHITE && landR == 0) ||
            (piece.color == PieceColor.BLACK && landR == 7))
      res.add(
        MultiMove(
          from = cell,
          to = BoardCell(landR, landC),
          piece = piece,
          capturedPiece = jumped,
          promotion = if (crown) PieceType.CHECKER_KING else null,
        )
      )
    }
    return res
  }

  private fun checkerSimpleMovesForCell(
    board: List<List<Piece?>>,
    cell: BoardCell,
    piece: Piece,
  ): List<MultiMove> {
    val dirs =
      if (piece.type == PieceType.CHECKER_KING) {
        listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
      } else if (piece.color == PieceColor.WHITE) {
        listOf(-1 to -1, -1 to 1)
      } else {
        listOf(1 to -1, 1 to 1)
      }
    val res = mutableListOf<MultiMove>()
    for ((dr, dc) in dirs) {
      val nr = cell.row + dr
      val nc = cell.col + dc
      if (nr !in 0..7 || nc !in 0..7) continue
      if (board[nr][nc] != null) continue
      val crown =
        piece.type == PieceType.CHECKER_MAN &&
          ((piece.color == PieceColor.WHITE && nr == 0) ||
            (piece.color == PieceColor.BLACK && nr == 7))
      res.add(
        MultiMove(
          from = cell,
          to = BoardCell(nr, nc),
          piece = piece,
          promotion = if (crown) PieceType.CHECKER_KING else null,
        )
      )
    }
    return res
  }

  fun anyCheckerHasJump(board: List<List<Piece?>>, color: PieceColor): Boolean {
    for (r in 0..7) {
      for (c in 0..7) {
        val p = board[r][c] ?: continue
        if (p.color == color && checkerJumpMovesForCell(board, BoardCell(r, c), p).isNotEmpty()) {
          return true
        }
      }
    }
    return false
  }

  fun legalMovesCheckers(state: MultiSnapshot, cell: BoardCell): List<MultiMove> {
    if (state.isTerminal) return emptyList()
    val forced = state.forcedJumpCell
    if (forced != null && forced != cell) return emptyList()
    val piece = state.board.getOrNull(cell.row)?.getOrNull(cell.col) ?: return emptyList()
    if (piece.color != state.turn) return emptyList()

    val jumps = checkerJumpMovesForCell(state.board, cell, piece)
    if (forced != null) return jumps
    if (anyCheckerHasJump(state.board, state.turn)) return jumps
    return checkerSimpleMovesForCell(state.board, cell, piece)
  }

  fun applyCheckersMove(state: MultiSnapshot, move: MultiMove): MultiSnapshot {
    if (state.isTerminal) return state
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    grid[move.from.row][move.from.col] = null
    val wasJump = abs(move.to.row - move.from.row) == 2
    if (wasJump) {
      val midR = (move.from.row + move.to.row) / 2
      val midC = (move.from.col + move.to.col) / 2
      grid[midR][midC] = null
    }
    val placedPiece =
      if (move.promotion != null) move.piece.copy(type = move.promotion) else move.piece
    grid[move.to.row][move.to.col] = placedPiece

    val nextKills =
      if (wasJump) {
        state.killsByColor.toMutableMap().apply {
          put(state.turn, (get(state.turn) ?: 0) + 1)
        }
      } else {
        state.killsByColor
      }

    val updatedBoard = grid.map { it.toList() }
    val enemy = state.turn.opposite

    // Chain multi-jump if jump occurred (and didn't just crown into a King)
    val canContinueJump =
      wasJump &&
        move.promotion == null &&
        checkerJumpMovesForCell(updatedBoard, move.to, placedPiece).isNotEmpty()

    if (canContinueJump) {
      return state.copy(
        board = updatedBoard,
        lastMoveFrom = move.from,
        lastMoveTo = move.to,
        killsByColor = nextKills,
        forcedJumpCell = move.to,
      )
    }

    val enemyCount = updatedBoard.sumOf { row -> row.count { it?.color == enemy } }
    val enemyHasMove =
      enemyCount > 0 &&
        (0..7).any { r ->
          (0..7).any { c ->
            val p = updatedBoard[r][c]
            p != null &&
              p.color == enemy &&
              (checkerJumpMovesForCell(updatedBoard, BoardCell(r, c), p).isNotEmpty() ||
                checkerSimpleMovesForCell(updatedBoard, BoardCell(r, c), p).isNotEmpty())
          }
        }
    val winner = if (enemyCount == 0 || !enemyHasMove) state.turn else null

    return state.copy(
      board = updatedBoard,
      turn = if (winner != null) state.turn else enemy,
      turnCount = state.turnCount + 1,
      lastMoveFrom = move.from,
      lastMoveTo = move.to,
      winner = winner,
      killsByColor = nextKills,
      forcedJumpCell = null,
    )
  }

  // =========================================================================
  // Expanded Medieval Type (28x20 RTS Kingdom Siege & Resource Posts)
  // =========================================================================

  fun initialMedievalSnapshot(
    outpostCount: Int = Random.nextInt(2, 4),
  ): MultiSnapshot {
    val grid = List(MEDIEVAL_ROWS) { MutableList<Piece?>(MEDIEVAL_COLS) { null } }
    val meta = mutableMapOf<BoardCell, PieceMeta>()

    fun putPiece(row: Int, col: Int, color: PieceColor, type: PieceType, hp: Int = 1) {
      grid[row][col] = Piece(color, type)
      if (hp > 1) {
        meta[BoardCell(row, col)] = PieceMeta(hp = hp)
      }
    }

    fun buildKingdom(
      color: PieceColor,
      topWallRow: Int,
      bottomWallRow: Int,
      frontWallRow: Int,
      backRankRow: Int,
      mainRankRow: Int,
      guardRow: Int,
      vanguardPawnRow: Int,
    ) {
      // Top & bottom enclosing walls (cols 5..14)
      for (c in KEEP_LEFT_WALL_COL..KEEP_RIGHT_WALL_COL) {
        val topType =
          if (topWallRow == frontWallRow && (c == GATE_LEFT_COL || c == GATE_RIGHT_COL)) {
            PieceType.GATE
          } else {
            PieceType.WALL
          }
        val topHp = if (topType == PieceType.GATE) GATE_HP else WALL_HP
        putPiece(topWallRow, c, color, topType, topHp)

        val botType =
          if (bottomWallRow == frontWallRow && (c == GATE_LEFT_COL || c == GATE_RIGHT_COL)) {
            PieceType.GATE
          } else {
            PieceType.WALL
          }
        val botHp = if (botType == PieceType.GATE) GATE_HP else WALL_HP
        putPiece(bottomWallRow, c, color, botType, botHp)
      }

      // Left & right side walls
      for (r in (topWallRow + 1) until bottomWallRow) {
        putPiece(r, KEEP_LEFT_WALL_COL, color, PieceType.WALL, WALL_HP)
        putPiece(r, KEEP_RIGHT_WALL_COL, color, PieceType.WALL, WALL_HP)
      }

      // Inside 8x8 keep (cols 6..13): 30 pieces total (8 Pawns + 22 noble/siege/support)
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
      val royalRank =
        listOf(
          PieceType.ARCHER,
          PieceType.KNIGHT,
          PieceType.ROOK,
          PieceType.QUEEN,
          PieceType.CARRIAGE,
          PieceType.ROOK,
          PieceType.KNIGHT,
          PieceType.ARCHER,
        )
      for (i in 0..7) {
        putPiece(backRankRow, KEEP_COL_START + i, color, backRank[i])
        putPiece(mainRankRow, KEEP_COL_START + i, color, royalRank[i])
      }

      val supportRank =
        listOf(
          PieceType.CARRIAGE,
          PieceType.MEDIC,
          PieceType.BISHOP,
          PieceType.KNIGHT,
          PieceType.MEDIC,
          PieceType.CARRIAGE,
        )
      for (i in supportRank.indices) {
        putPiece(guardRow, KEEP_COL_START + 1 + i, color, supportRank[i])
      }

      for (c in KEEP_COL_START..KEEP_COL_END) {
        putPiece(vanguardPawnRow, c, color, PieceType.PAWN)
      }
    }

    // Black Kingdom (top keep: walls rows 0..9 cols 5..14, interior rows 1..8 cols 6..13, Gate at (9,9..10))
    buildKingdom(
      color = PieceColor.BLACK,
      topWallRow = BLACK_TOP_WALL_ROW,
      bottomWallRow = BLACK_FRONT_WALL_ROW,
      frontWallRow = BLACK_FRONT_WALL_ROW,
      backRankRow = 1,
      mainRankRow = 2,
      guardRow = 3,
      vanguardPawnRow = 4,
    )

    // White Kingdom (bottom keep: walls rows 18..27 cols 5..14, interior rows 19..26 cols 6..13, Gate at (18,9..10))
    buildKingdom(
      color = PieceColor.WHITE,
      topWallRow = WHITE_FRONT_WALL_ROW,
      bottomWallRow = WHITE_BOTTOM_WALL_ROW,
      frontWallRow = WHITE_FRONT_WALL_ROW,
      backRankRow = 26,
      mainRankRow = 25,
      guardRow = 24,
      vanguardPawnRow = 23,
    )

    // Opposite side-wall Resource Depots strictly INSIDE both left & right Keep walls (cols 6 & 13)
    val dropoffs =
      mapOf(
        PieceColor.BLACK to
          setOf(
            BoardCell(5, KEEP_COL_START),
            BoardCell(6, KEEP_COL_START),
            BoardCell(5, KEEP_COL_END),
            BoardCell(6, KEEP_COL_END),
          ),
        PieceColor.WHITE to
          setOf(
            BoardCell(21, KEEP_COL_START),
            BoardCell(22, KEEP_COL_START),
            BoardCell(21, KEEP_COL_END),
            BoardCell(22, KEEP_COL_END),
          ),
      )

    // 2–3 4x4 Resource Post Outposts spawned far from Kingdoms on the open battlefield (rows 12..15)
    val clampedOutposts = outpostCount.coerceIn(2, 3)
    val outposts = buildList {
      add(ResourceOutpost(id = 1, topLeft = BoardCell(12, 0), size = 4))
      add(ResourceOutpost(id = 2, topLeft = BoardCell(12, 16), size = 4))
      if (clampedOutposts >= 3) {
        add(ResourceOutpost(id = 3, topLeft = BoardCell(12, 8), size = 4))
      }
    }

    val board = grid.map { it.toList() }
    return MultiSnapshot(
      gameMode = GameMode.MEDIEVAL,
      arcaneMode = false,
      gridSizeRows = MEDIEVAL_ROWS,
      gridCols = MEDIEVAL_COLS,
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
      medievalMovesRemaining = MEDIEVAL_MOVES_PER_TURN,
      fallenPieces = emptyMap(),
      resourceOutposts = outposts,
      resourceDropoffs = dropoffs,
      medievalResourcesTenths = mapOf(PieceColor.WHITE to 0, PieceColor.BLACK to 0),
    )
  }

  private fun inMedievalBounds(board: List<List<Piece?>>, r: Int, c: Int): Boolean =
    r in board.indices && c in board[r].indices

  private fun knightPathBlockedByWall(
    board: List<List<Piece?>>,
    from: BoardCell,
    dr: Int,
    dc: Int,
  ): Boolean {
    val mid1 =
      if (abs(dr) == 2) BoardCell(from.row + dr.sign, from.col)
      else BoardCell(from.row, from.col + dc.sign)
    val mid2 =
      if (abs(dr) == 2) BoardCell(from.row + dr.sign, from.col + dc)
      else BoardCell(from.row + dr, from.col + dc.sign)
    return board[mid1.row][mid1.col]?.type == PieceType.WALL ||
      board[mid2.row][mid2.col]?.type == PieceType.WALL
  }

  private fun addMedievalSlidingMoves(
    board: List<List<Piece?>>,
    cell: BoardCell,
    piece: Piece,
    dirs: List<Pair<Int, Int>>,
    maxRange: Int,
    out: MutableList<MultiMove>,
  ) {
    for ((dr, dc) in dirs) {
      for (step in 1..maxRange) {
        val nr = cell.row + dr * step
        val nc = cell.col + dc * step
        if (!inMedievalBounds(board, nr, nc)) break
        val occ = board[nr][nc]
        if (occ == null) {
          out.add(MultiMove(cell, BoardCell(nr, nc), piece))
        } else {
          if (occ.type == PieceType.GATE && occ.color == piece.color) {
            continue
          }
          if (occ.color != piece.color) {
            out.add(MultiMove(cell, BoardCell(nr, nc), piece, capturedPiece = occ))
          }
          break
        }
      }
    }
  }

  fun legalMovesMedieval(
    state: MultiSnapshot,
    cell: BoardCell,
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): List<MultiMove> {
    if (state.isTerminal) return emptyList()
    val board = state.board
    val piece = board.getOrNull(cell.row)?.getOrNull(cell.col) ?: return emptyList()
    if (piece.color != state.turn) return emptyList()
    if (piece.type == PieceType.WALL || piece.type == PieceType.GATE) return emptyList()

    val rowsCount = board.size
    val out = mutableListOf<MultiMove>()
    val orthoDirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
    val diagDirs = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
    val allDirs = orthoDirs + diagDirs
    val archerDirs = listOf(0 to -1, 0 to 1, -1 to -1, -1 to 1, 1 to -1, 1 to 1)

    when (piece.type) {
      PieceType.PAWN -> {
        val dir = if (piece.color == PieceColor.WHITE) -1 else 1
        fun promoForRow(r: Int): PieceType? =
          if ((piece.color == PieceColor.WHITE && r <= 1) ||
            (piece.color == PieceColor.BLACK && r >= rowsCount - 2)
          ) {
            PieceType.QUEEN
          } else {
            null
          }

        // Free 1-step orthogonal movement (forward, backward, left, right) + own-Gate pass-through
        for ((dr, dc) in orthoDirs) {
          val nr = cell.row + dr
          val nc = cell.col + dc
          if (!inMedievalBounds(board, nr, nc)) continue
          val ahead = board[nr][nc]
          if (ahead == null) {
            out.add(MultiMove(cell, BoardCell(nr, nc), piece, promotion = promoForRow(nr)))
          } else if (ahead.type == PieceType.GATE && ahead.color == piece.color) {
            val r2 = cell.row + dr * 2
            val c2 = cell.col + dc * 2
            if (inMedievalBounds(board, r2, c2) && board[r2][c2] == null) {
              out.add(MultiMove(cell, BoardCell(r2, c2), piece, promotion = promoForRow(r2)))
            }
          }
        }

        // Optional 2-step forward opening push from home Keep vanguard
        val isHomeStart =
          (piece.color == PieceColor.WHITE && cell.row >= rowsCount - 6) ||
            (piece.color == PieceColor.BLACK && cell.row <= 4)
        val fwd1 = cell.row + dir
        val fwd2 = cell.row + dir * 2
        if (isHomeStart &&
          inMedievalBounds(board, fwd2, cell.col) &&
          board[fwd1][cell.col] == null &&
          board[fwd2][cell.col] == null
        ) {
          out.add(MultiMove(cell, BoardCell(fwd2, cell.col), piece))
        }

        // Free 1-step criss-cross diagonal movement (all 4 diagonals) onto empty squares, own-Gate pass-through, or enemy capture
        for ((dr, dc) in diagDirs) {
          val cr = cell.row + dr
          val cc = cell.col + dc
          if (!inMedievalBounds(board, cr, cc)) continue
          val target = board[cr][cc]
          if (target == null) {
            out.add(MultiMove(cell, BoardCell(cr, cc), piece, promotion = promoForRow(cr)))
          } else if (target.type == PieceType.GATE && target.color == piece.color) {
            val r2 = cell.row + dr * 2
            val c2 = cell.col + dc * 2
            if (inMedievalBounds(board, r2, c2) && board[r2][c2] == null) {
              out.add(MultiMove(cell, BoardCell(r2, c2), piece, promotion = promoForRow(r2)))
            }
          } else if (target.color != piece.color) {
            out.add(
              MultiMove(cell, BoardCell(cr, cc), piece, capturedPiece = target, promotion = promoForRow(cr))
            )
          }
        }
      }

      PieceType.ROOK,
      PieceType.ENHANCED_ROOK -> {
        addMedievalSlidingMoves(board, cell, piece, orthoDirs, rowsCount, out)
      }

      PieceType.BISHOP,
      PieceType.ENHANCED_BISHOP -> {
        addMedievalSlidingMoves(board, cell, piece, diagDirs, rowsCount, out)
      }

      PieceType.QUEEN -> {
        addMedievalSlidingMoves(board, cell, piece, allDirs, rowsCount, out)
      }

      PieceType.CARRIAGE -> {
        // Moves orthogonal & diagonal up to range 8; passes through own team pieces except Wall
        for ((dr, dc) in allDirs) {
          for (step in 1..CARRIAGE_RANGE) {
            val nr = cell.row + dr * step
            val nc = cell.col + dc * step
            if (!inMedievalBounds(board, nr, nc)) break
            val occ = board[nr][nc]
            if (occ == null) {
              out.add(MultiMove(cell, BoardCell(nr, nc), piece))
            } else if (occ.color == piece.color) {
              if (occ.type == PieceType.WALL) break else continue
            } else {
              out.add(MultiMove(cell, BoardCell(nr, nc), piece, capturedPiece = occ))
              break
            }
          }
        }
      }

      PieceType.KNIGHT,
      PieceType.HORSE -> {
        val jumps =
          listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
        for ((dr, dc) in jumps) {
          val nr = cell.row + dr
          val nc = cell.col + dc
          if (!inMedievalBounds(board, nr, nc)) continue
          if (knightPathBlockedByWall(board, cell, dr, dc)) continue
          val occ = board[nr][nc]
          if (occ == null) {
            out.add(MultiMove(cell, BoardCell(nr, nc), piece))
          } else if (occ.color != piece.color) {
            out.add(MultiMove(cell, BoardCell(nr, nc), piece, capturedPiece = occ))
          }
        }
      }

      PieceType.KING -> {
        for ((dr, dc) in allDirs) {
          val nr = cell.row + dr
          val nc = cell.col + dc
          if (!inMedievalBounds(board, nr, nc)) continue
          val occ = board[nr][nc]
          if (occ == null) {
            out.add(MultiMove(cell, BoardCell(nr, nc), piece))
          } else if (occ.color != piece.color) {
            out.add(MultiMove(cell, BoardCell(nr, nc), piece, capturedPiece = occ))
          }
        }
      }

      PieceType.ARCHER -> {
        addMedievalSlidingMoves(board, cell, piece, archerDirs, ARCHER_RANGE, out)
      }

      PieceType.MEDIC -> {
        val cd = state.cellMeta[cell]?.reviveCooldown ?: 0
        for ((dr, dc) in allDirs) {
          for (step in 1..MEDIC_RANGE) {
            val nr = cell.row + dr * step
            val nc = cell.col + dc * step
            if (!inMedievalBounds(board, nr, nc)) break
            val occ = board[nr][nc]
            val targetCell = BoardCell(nr, nc)
            if (occ == null) {
              val fallen = state.fallenPieces[targetCell]
              if (cd == 0 && fallen != null && fallen.color == piece.color) {
                out.add(
                  MultiMove(
                    from = cell,
                    to = targetCell,
                    piece = piece,
                    moveKind = MedievalMoveKind.REVIVE_ALLY,
                    reviveTargetCell = targetCell,
                  )
                )
              } else {
                out.add(MultiMove(cell, targetCell, piece))
              }
            } else if (occ.type == PieceType.GATE && occ.color == piece.color) {
              continue
            } else {
              if (occ.color != piece.color) {
                out.add(MultiMove(cell, targetCell, piece, capturedPiece = occ))
              }
              break
            }
          }
        }
      }

      else -> {}
    }

    // Carriage can carry ANY allied mobile unit (capacity 3)
    if (piece.type != PieceType.KING && piece.type != PieceType.CARRIAGE) {
      for ((dr, dc) in allDirs) {
        val nr = cell.row + dr
        val nc = cell.col + dc
        if (!inMedievalBounds(board, nr, nc)) continue
        val allyCarriage = board[nr][nc] ?: continue
        if (allyCarriage.color == piece.color && allyCarriage.type == PieceType.CARRIAGE) {
          val cMeta = state.cellMeta[BoardCell(nr, nc)]
          val capCount = max(cMeta?.carriagePassengers ?: 0, cMeta?.carriageCargo?.size ?: 0)
          if (capCount < CARRIAGE_CAPACITY) {
            out.add(
              MultiMove(
                from = cell,
                to = BoardCell(nr, nc),
                piece = piece,
                moveKind = MedievalMoveKind.BOARD_CARRIAGE,
              )
            )
          }
        }
      }
    }

    val uProfile = universalMovements[piece.type]
    if (uProfile != null) {
      val existingDest = out.map { it.to }.toMutableSet()
      fun pushUniversal(nr: Int, nc: Int) {
        if (!inMedievalBounds(board, nr, nc)) return
        val dest = BoardCell(nr, nc)
        if (dest in existingDest) return
        val occ = board[nr][nc]
        if (occ == null) {
          existingDest.add(dest)
          out.add(MultiMove(cell, dest, piece))
        } else if (occ.color != piece.color) {
          existingDest.add(dest)
          out.add(MultiMove(cell, dest, piece, capturedPiece = occ))
        }
      }
      val drSign = if (piece.color == PieceColor.BLACK) -1 else 1
      uProfile.stepOffsets.forEach { off ->
        pushUniversal(cell.row + off.dr * drSign, cell.col + off.dc)
      }
      fun addMedievalLeaps(deltas: List<Pair<Int, Int>>) {
        deltas.forEach { (dr, dc) ->
          if (!knightPathBlockedByWall(board, cell, dr, dc)) pushUniversal(cell.row + dr, cell.col + dc)
        }
      }
      if (uProfile.knightLeaps) addMedievalLeaps(listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1))
      if (uProfile.camelLeaps) addMedievalLeaps(listOf(-3 to -1, -3 to 1, -1 to -3, -1 to 3, 1 to -3, 1 to 3, 3 to -1, 3 to 1))
      if (uProfile.zebraLeaps) addMedievalLeaps(listOf(-3 to -2, -3 to 2, -2 to -3, -2 to 3, 2 to -3, 2 to 3, 3 to -2, 3 to 2))
      if (uProfile.giraffeLeaps) addMedievalLeaps(listOf(-4 to -1, -4 to 1, -1 to -4, -1 to 4, 1 to -4, 1 to 4, 4 to -1, 4 to 1))
      if (uProfile.elephantLeaps) addMedievalLeaps(listOf(-2 to -2, -2 to 2, 2 to -2, 2 to 2))
      if (uProfile.dabbabaLeaps) addMedievalLeaps(listOf(-2 to 0, 2 to 0, 0 to -2, 0 to 2))
      val uDirs = mutableListOf<Pair<Int, Int>>()
      if (uProfile.slideOrthogonal) uDirs.addAll(orthoDirs)
      if (uProfile.slideDiagonal) uDirs.addAll(diagDirs)
      if (uDirs.isNotEmpty()) {
        val uMoves = mutableListOf<MultiMove>()
        addMedievalSlidingMoves(board, cell, piece, uDirs, uProfile.maxSlideSteps.coerceIn(1, 7), uMoves)
        uMoves.forEach { m -> if (existingDest.add(m.to)) out.add(m) }
      }
      uProfile.customRays.forEach { ray ->
        if (ray.dr != 0 || ray.dc != 0) {
          val uMoves = mutableListOf<MultiMove>()
          addMedievalSlidingMoves(board, cell, piece, listOf(ray.dr * drSign to ray.dc), ray.maxSteps.coerceIn(1, 7), uMoves)
          uMoves.forEach { m -> if (existingDest.add(m.to)) out.add(m) }
        }
      }
      if (uProfile.cannonHopper) {
        orthoDirs.forEach { (dr, dc) ->
          var jumped = false
          for (step in 1..uProfile.maxSlideSteps.coerceIn(1, 7)) {
            val nr = cell.row + dr * step
            val nc = cell.col + dc * step
            if (!inMedievalBounds(board, nr, nc)) break
            val occ = board[nr][nc]
            if (occ?.type == PieceType.WALL) break
            if (!jumped) {
              if (occ == null) pushUniversal(nr, nc) else jumped = true
            } else if (occ != null) {
              if (occ.color != piece.color) pushUniversal(nr, nc)
              break
            }
          }
        }
      }
    }
    return out
  }

  /**
   * Unload movement range for a selected Carriage holding >= 1 unit.
   * When [cargoIndex] is provided (cycling via multiple taps), that specific cargo slot unloads.
   */
  fun unloadMovesForCarriage(
    state: MultiSnapshot,
    cell: BoardCell,
    cargoIndex: Int? = null,
  ): List<MultiMove> {
    if (state.gameMode != GameMode.MEDIEVAL || state.isTerminal) return emptyList()
    val carriage = state.board.getOrNull(cell.row)?.getOrNull(cell.col) ?: return emptyList()
    if (carriage.color != state.turn || carriage.type != PieceType.CARRIAGE) return emptyList()
    val cMeta = state.cellMeta[cell]
    val passengers = max(cMeta?.carriagePassengers ?: 0, cMeta?.carriageCargo?.size ?: 0)
    if (passengers <= 0) return emptyList()

    val allDirs =
      listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, -1 to 1, 1 to -1, 1 to 1)
    val out = mutableListOf<MultiMove>()
    for ((dr, dc) in allDirs) {
      val nr = cell.row + dr
      val nc = cell.col + dc
      if (!inMedievalBounds(state.board, nr, nc)) continue
      if (state.board[nr][nc] == null) {
        out.add(
          MultiMove(
            from = cell,
            to = BoardCell(nr, nc),
            piece = carriage,
            moveKind = MedievalMoveKind.UNLOAD_CARRIAGE,
            cargoIndex = cargoIndex,
          )
        )
      }
    }
    return out
  }

  private fun collectFromOutpostsAndDeposit(
    cell: BoardCell,
    piece: Piece,
    meta: MutableMap<BoardCell, PieceMeta>,
    outposts: MutableList<ResourceOutpost>,
    dropoffs: Map<PieceColor, Set<BoardCell>>,
    resourcesTenths: MutableMap<PieceColor, Int>,
  ) {
    val cap = carryCapacity(piece.type)
    if (cap <= 0) return
    val curMeta = meta[cell] ?: PieceMeta()
    var boxes = curMeta.carriedBoxes

    // Pick up stacked boxes if standing inside any 4x4 Resource Post Outpost
    if (boxes < cap) {
      for (i in outposts.indices) {
        val op = outposts[i]
        if (op.contains(cell) && op.boxes > 0) {
          val take = min(op.boxes, cap - boxes)
          if (take > 0) {
            boxes += take
            outposts[i] = op.copy(boxes = op.boxes - take)
          }
        }
      }
    }

    // Deposit carried boxes if standing on own Kingdom's side-wall dropoff
    val myDropoffs = dropoffs[piece.color].orEmpty()
    if (boxes > 0 && cell in myDropoffs) {
      val gained = boxes * RESOURCE_TENTHS_PER_BOX
      resourcesTenths[piece.color] = (resourcesTenths[piece.color] ?: 0) + gained
      boxes = 0
    }

    if (boxes != curMeta.carriedBoxes) {
      meta[cell] = curMeta.copy(carriedBoxes = boxes)
    }
  }

  /**
   * Advances each 4x4 Resource Post Outpost by [elapsedMs]:
   * - Every 15 seconds: +50% (of 0.5 box)
   * - 100% needed for 1 full box, stacking up to max 5 boxes inside the Outpost.
   * - If a unit with spare carry capacity is occupying the Outpost when boxes become available, it collects them.
   */
  fun tickResourceOutposts(state: MultiSnapshot, elapsedMs: Long): MultiSnapshot {
    if (state.gameMode != GameMode.MEDIEVAL || state.isTerminal || elapsedMs <= 0L) return state
    if (state.resourceOutposts.isEmpty()) return state

    val updatedOutposts = state.resourceOutposts.toMutableList()
    val updatedMeta = state.cellMeta.toMutableMap()
    val updatedResources = state.medievalResourcesTenths.toMutableMap()

    for (i in updatedOutposts.indices) {
      val op = updatedOutposts[i]
      if (op.boxes >= MAX_OUTPOST_BOXES) {
        if (op.progressPercent != 0 || op.accumulatedMs != 0L) {
          updatedOutposts[i] = op.copy(progressPercent = 0, accumulatedMs = 0L)
        }
      } else {
        val totalMs = op.accumulatedMs + elapsedMs
        val steps50 = (totalMs / OUTPOST_STEP_MS).toInt()
        val remMs = totalMs % OUTPOST_STEP_MS
        val rawProgress = op.progressPercent + steps50 * 50
        val produced = rawProgress / 100
        val nextBoxes = min(MAX_OUTPOST_BOXES, op.boxes + produced)
        val capped = nextBoxes >= MAX_OUTPOST_BOXES
        updatedOutposts[i] =
          op.copy(
            boxes = nextBoxes,
            progressPercent = if (capped) 0 else rawProgress % 100,
            accumulatedMs = if (capped) 0L else remMs,
          )
      }
    }

    // Any mobile unit stationed inside an Outpost cell immediately picks up newly stacked boxes
    for (i in updatedOutposts.indices) {
      val op = updatedOutposts[i]
      if (op.boxes <= 0) continue
      for (r in op.topLeft.row until (op.topLeft.row + op.size)) {
        for (c in op.topLeft.col until (op.topLeft.col + op.size)) {
          if (!inMedievalBounds(state.board, r, c)) continue
          val p = state.board[r][c] ?: continue
          val cell = BoardCell(r, c)
          collectFromOutpostsAndDeposit(
            cell = cell,
            piece = p,
            meta = updatedMeta,
            outposts = updatedOutposts,
            dropoffs = state.resourceDropoffs,
            resourcesTenths = updatedResources,
          )
        }
      }
    }

    return state.copy(
      resourceOutposts = updatedOutposts,
      cellMeta = updatedMeta,
      medievalResourcesTenths = updatedResources,
    )
  }

  /** Returns all empty squares strictly inside [color]'s Kingdom walls where recruited pieces can be placed. */
  fun recruitCandidateCells(state: MultiSnapshot, color: PieceColor): Set<BoardCell> {
    if (state.gameMode != GameMode.MEDIEVAL || state.isTerminal) return emptySet()
    val rowRange =
      if (color == PieceColor.BLACK) {
        (BLACK_TOP_WALL_ROW + 1) until BLACK_FRONT_WALL_ROW
      } else {
        (WHITE_FRONT_WALL_ROW + 1) until WHITE_BOTTOM_WALL_ROW
      }
    val res = mutableSetOf<BoardCell>()
    for (r in rowRange) {
      for (c in KEEP_COL_START..KEEP_COL_END) {
        if (inMedievalBounds(state.board, r, c) && state.board[r][c] == null) {
          res.add(BoardCell(r, c))
        }
      }
    }
    return res
  }

  fun executeMedievalRecruit(
    state: MultiSnapshot,
    option: MedievalRecruitOption,
    targetCell: BoardCell,
  ): MultiSnapshot? {
    if (state.gameMode != GameMode.MEDIEVAL || state.isTerminal) return null
    val activeColor = state.turn
    val curRes = state.medievalResourcesTenths[activeColor] ?: 0
    if (curRes < option.costTenths) return null
    val validCells = recruitCandidateCells(state, activeColor)
    if (targetCell !in validCells) return null

    val grid = state.board.map { it.toMutableList() }.toMutableList()
    grid[targetCell.row][targetCell.col] = Piece(activeColor, option.pieceType)

    val nextRes = state.medievalResourcesTenths.toMutableMap().apply {
      put(activeColor, curRes - option.costTenths)
    }
    val nextFallen = state.fallenPieces.toMutableMap().apply { remove(targetCell) }

    return state.copy(
      board = grid.map { it.toList() },
      medievalResourcesTenths = nextRes,
      fallenPieces = nextFallen,
      lastMoveFrom = targetCell,
      lastMoveTo = targetCell,
    )
  }

  fun applyMedievalMove(state: MultiSnapshot, move: MultiMove): MultiSnapshot {
    if (state.isTerminal) return state
    val grid = state.board.map { it.toMutableList() }.toMutableList()
    val meta = state.cellMeta.toMutableMap()
    val fallen = state.fallenPieces.toMutableMap()
    val kills = state.killsByColor.toMutableMap()
    val outposts = state.resourceOutposts.toMutableList()
    val resourcesTenths = state.medievalResourcesTenths.toMutableMap()

    var arrowVfx: ArcherArrowVfxEvent? = state.lastArcherArrowVfx
    var nextVfxSeq = state.vfxSeq

    fun findOverwatchingArcher(
      targetCell: BoardCell,
      shooterColor: PieceColor,
    ): BoardCell? {
      val archerDirs = listOf(0 to -1, 0 to 1, -1 to -1, -1 to 1, 1 to -1, 1 to 1)
      for (r in grid.indices) {
        for (c in grid[r].indices) {
          val p = grid[r][c] ?: continue
          if (p.color != shooterColor || p.type != PieceType.ARCHER) continue
          val dr = targetCell.row - r
          val dc = targetCell.col - c
          val stepR = dr.sign
          val stepC = dc.sign
          if ((stepR to stepC) !in archerDirs) continue
          val dist = max(abs(dr), abs(dc))
          if (dist !in 1..ARCHER_RANGE) continue
          if (dr != 0 && abs(dr) != abs(dc)) continue
          var clear = true
          for (s in 1 until dist) {
            val mid = grid[r + stepR * s][c + stepC * s]
            if (mid != null && !(mid.type == PieceType.GATE && mid.color == shooterColor)) {
              clear = false
              break
            }
          }
          if (clear) return BoardCell(r, c)
        }
      }
      return null
    }

    var checkOverwatchAt: BoardCell? = null
    var survivorResourceCell: BoardCell? = null

    when (move.moveKind) {
      MedievalMoveKind.BOARD_CARRIAGE -> {
        val unitMeta = meta.remove(move.from)
        grid[move.from.row][move.from.col] = null
        val carriageMeta = meta[move.to] ?: PieceMeta()
        val nextCargo = (carriageMeta.carriageCargo + move.piece.type).take(CARRIAGE_CAPACITY)
        val combinedBoxes =
          min(
            carryCapacity(PieceType.CARRIAGE),
            carriageMeta.carriedBoxes + (unitMeta?.carriedBoxes ?: 0),
          )
        meta[move.to] =
          carriageMeta.copy(
            carriageCargo = nextCargo,
            carriagePassengers = nextCargo.size,
            carriedBoxes = combinedBoxes,
          )
        survivorResourceCell = move.to
      }

      MedievalMoveKind.UNLOAD_CARRIAGE -> {
        val carriageMeta = meta[move.from] ?: PieceMeta()
        val currentCargo =
          if (carriageMeta.carriageCargo.isNotEmpty()) carriageMeta.carriageCargo
          else List(carriageMeta.carriagePassengers) { PieceType.PAWN }
        if (currentCargo.isNotEmpty() && grid[move.to.row][move.to.col] == null) {
          val idx = (move.cargoIndex ?: currentCargo.lastIndex).coerceIn(0, currentCargo.lastIndex)
          val deployedType = currentCargo[idx]
          val remainingCargo = currentCargo.toMutableList().apply { removeAt(idx) }.toList()
          grid[move.to.row][move.to.col] = Piece(move.piece.color, deployedType)
          meta[move.from] =
            carriageMeta.copy(
              carriageCargo = remainingCargo,
              carriagePassengers = remainingCargo.size,
            )
          checkOverwatchAt = move.to
          survivorResourceCell = move.to
        }
      }

      MedievalMoveKind.REVIVE_ALLY -> {
        val reviveCell = move.reviveTargetCell ?: move.to
        val revived = fallen.remove(reviveCell)
        if (revived != null && grid[reviveCell.row][reviveCell.col] == null) {
          grid[reviveCell.row][reviveCell.col] = revived
          val dr = (reviveCell.row - move.from.row).sign
          val dc = (reviveCell.col - move.from.col).sign
          val stepBefore = BoardCell(reviveCell.row - dr, reviveCell.col - dc)
          val medicFinalCell =
            if (stepBefore != move.from &&
              inMedievalBounds(grid, stepBefore.row, stepBefore.col) &&
              grid[stepBefore.row][stepBefore.col] == null
            ) {
              val prevMeta = meta.remove(move.from) ?: PieceMeta()
              grid[move.from.row][move.from.col] = null
              grid[stepBefore.row][stepBefore.col] = move.piece
              meta[stepBefore] = prevMeta
              stepBefore
            } else {
              move.from
            }
          val medicMeta = meta[medicFinalCell] ?: PieceMeta()
          meta[medicFinalCell] = medicMeta.copy(reviveCooldown = MEDIC_COOLDOWN)
          survivorResourceCell = medicFinalCell
        }
      }

      MedievalMoveKind.STANDARD -> {
        val target = grid[move.to.row][move.to.col]
        val targetMeta = meta[move.to] ?: PieceMeta()
        if (target != null && move.piece.type == PieceType.ARCHER) {
          nextVfxSeq += 1L
          arrowVfx = ArcherArrowVfxEvent(id = nextVfxSeq, fromCell = move.from, toCell = move.to)
          if (targetMeta.hp > 1) {
            meta[move.to] = targetMeta.copy(hp = targetMeta.hp - 1)
          } else {
            if (target.type != PieceType.WALL &&
              target.type != PieceType.GATE &&
              target.type != PieceType.KING
            ) {
              fallen[move.to] = target
            }
            kills[state.turn] = (kills[state.turn] ?: 0) + 1
            grid[move.to.row][move.to.col] = null
            meta.remove(move.to)
          }
        } else if (target != null && targetMeta.hp > 1) {
          meta[move.to] = targetMeta.copy(hp = targetMeta.hp - 1)
        } else {
          if (target != null) {
            if (target.type != PieceType.WALL &&
              target.type != PieceType.GATE &&
              target.type != PieceType.KING
            ) {
              fallen[move.to] = target
              kills[state.turn] = (kills[state.turn] ?: 0) + 1
            } else if (target.type == PieceType.KING) {
              kills[state.turn] = (kills[state.turn] ?: 0) + 1
            }
            meta.remove(move.to)
          }
          val moverMeta = meta.remove(move.from)
          grid[move.from.row][move.from.col] = null
          val placedPiece =
            if (move.promotion != null) move.piece.copy(type = move.promotion) else move.piece
          grid[move.to.row][move.to.col] = placedPiece
          if (moverMeta != null) {
            meta[move.to] = moverMeta
          }
          checkOverwatchAt = move.to
          survivorResourceCell = move.to
        }
      }
    }

    // Archer Overwatch: if an enemy unit moved into an opposing Archer's unblocked range, shoot & hit
    if (checkOverwatchAt != null) {
      val landed = grid[checkOverwatchAt.row][checkOverwatchAt.col]
      if (landed != null && landed.color == state.turn) {
        val overwatcher = findOverwatchingArcher(checkOverwatchAt, state.turn.opposite)
        if (overwatcher != null) {
          nextVfxSeq += 1L
          arrowVfx = ArcherArrowVfxEvent(id = nextVfxSeq, fromCell = overwatcher, toCell = checkOverwatchAt)
          val intruderMeta = meta[checkOverwatchAt] ?: PieceMeta()
          if (intruderMeta.hp > 1) {
            meta[checkOverwatchAt] = intruderMeta.copy(hp = intruderMeta.hp - 1)
          } else {
            if (landed.type != PieceType.KING &&
              landed.type != PieceType.WALL &&
              landed.type != PieceType.GATE
            ) {
              fallen[checkOverwatchAt] = landed
            }
            kills[state.turn.opposite] = (kills[state.turn.opposite] ?: 0) + 1
            grid[checkOverwatchAt.row][checkOverwatchAt.col] = null
            meta.remove(checkOverwatchAt)
            if (survivorResourceCell == checkOverwatchAt) {
              survivorResourceCell = null
            }
          }
        }
      }
    }

    // Collect stacked Resource Boxes from 4x4 Outposts or deposit at opposite Kingdom wall dropoff
    if (survivorResourceCell != null) {
      val survivingPiece = grid[survivorResourceCell.row][survivorResourceCell.col]
      if (survivingPiece != null) {
        collectFromOutpostsAndDeposit(
          cell = survivorResourceCell,
          piece = survivingPiece,
          meta = meta,
          outposts = outposts,
          dropoffs = state.resourceDropoffs,
          resourcesTenths = resourcesTenths,
        )
      }
    }

    val updatedBoard = grid.map { it.toList() }
    val enemy = state.turn.opposite
    val enemyKingAlive =
      updatedBoard.any { row -> row.any { p -> p != null && p.color == enemy && p.type == PieceType.KING } }
    val moverKingAlive =
      updatedBoard.any { row -> row.any { p -> p != null && p.color == state.turn && p.type == PieceType.KING } }

    if (!enemyKingAlive || !moverKingAlive) {
      val victor = if (!enemyKingAlive) state.turn else enemy
      return state.copy(
        board = updatedBoard,
        cellMeta = meta,
        lastMoveFrom = move.from,
        lastMoveTo = move.to,
        winner = victor,
        killsByColor = kills,
        medievalMovesRemaining = 0,
        fallenPieces = fallen,
        resourceOutposts = outposts,
        medievalResourcesTenths = resourcesTenths,
        lastArcherArrowVfx = arrowVfx,
        vfxSeq = nextVfxSeq,
      )
    }

    val remainingAfterMove = (state.medievalMovesRemaining - 1).coerceAtLeast(0)
    return if (remainingAfterMove > 0) {
      state.copy(
        board = updatedBoard,
        cellMeta = meta,
        lastMoveFrom = move.from,
        lastMoveTo = move.to,
        killsByColor = kills,
        medievalMovesRemaining = remainingAfterMove,
        fallenPieces = fallen,
        resourceOutposts = outposts,
        medievalResourcesTenths = resourcesTenths,
        lastArcherArrowVfx = arrowVfx,
        vfxSeq = nextVfxSeq,
      )
    } else {
      finishMedievalTurn(
        state.copy(
          board = updatedBoard,
          cellMeta = meta,
          lastMoveFrom = move.from,
          lastMoveTo = move.to,
          killsByColor = kills,
          fallenPieces = fallen,
          resourceOutposts = outposts,
          medievalResourcesTenths = resourcesTenths,
          lastArcherArrowVfx = arrowVfx,
          vfxSeq = nextVfxSeq,
        )
      )
    }
  }

  /** Ends current player's Medieval RTS turn, ticking Medic/custom cooldowns, freeze state, and resetting moves to 4. */
  fun finishMedievalTurn(state: MultiSnapshot): MultiSnapshot {
    if (state.gameMode != GameMode.MEDIEVAL || state.isTerminal) return state
    val finishingPlayer = state.turn
    val tickedMeta = state.cellMeta.toMutableMap()
    for (r in state.board.indices) {
      for (c in state.board[r].indices) {
        val p = state.board[r][c] ?: continue
        if (p.color == finishingPlayer) {
          val cell = BoardCell(r, c)
          val m = tickedMeta[cell] ?: continue
          val nextRevive = if (m.reviveCooldown > 0) max(0, m.reviveCooldown - 1) else 0
          val nextCustom =
            m.customCooldowns.mapValues { (abId, v) ->
              if ("custom:$abId" in m.castCooldownKeysThisTurn) v else max(0, v - 1)
            }.filterValues { it > 0 }
          val nextFrozen = max(0, m.frozenTurns - 1)
          if (nextRevive != m.reviveCooldown ||
            nextCustom != m.customCooldowns ||
            m.castCooldownKeysThisTurn.isNotEmpty() ||
            m.frozenTurns > 0
          ) {
            tickedMeta[cell] =
              m.copy(
                reviveCooldown = nextRevive,
                customCooldowns = nextCustom,
                castCooldownKeysThisTurn = emptySet(),
                frozenTurns = nextFrozen,
              )
          }
        }
      }
    }
    return state.copy(
      cellMeta = tickedMeta,
      turn = finishingPlayer.opposite,
      turnCount = state.turnCount + 1,
      medievalMovesRemaining = MEDIEVAL_MOVES_PER_TURN,
      abilitiesUsedThisTurn = 0,
      bonusAbilitiesThisTurn = 0,
    )
  }
}

