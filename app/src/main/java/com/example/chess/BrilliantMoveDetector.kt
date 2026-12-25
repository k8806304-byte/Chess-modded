package com.example.chess

import kotlin.math.abs

data class BrilliantMoveEvent(
  val id: Long,
  val cell: BoardCell,
  val piece: Piece,
  val color: PieceColor,
  val notation: String,
  val reason: String,
)

data class BrilliantMomentRecord(
  val moveNumber: Int,
  val color: PieceColor,
  val pieceType: PieceType,
  val notation: String,
  val reason: String,
)

data class MatchStats(
  val totalMoves: Int = 0,
  val movesByColor: Map<PieceColor, Int> = emptyMap(),
  val capturesByColor: Map<PieceColor, Int> = emptyMap(),
  val checksByColor: Map<PieceColor, Int> = emptyMap(),
  val brilliantCountByColor: Map<PieceColor, Int> = emptyMap(),
  val abilitiesCastByColor: Map<PieceColor, Int> = emptyMap(),
  val brilliantMoments: List<BrilliantMomentRecord> = emptyList(),
  val matchStartTimeMs: Long = 0L,
  val matchEndTimeMs: Long = 0L,
) {
  fun elapsedMillis(nowMs: Long = System.currentTimeMillis()): Long {
    if (matchStartTimeMs <= 0L) return 0L
    val end = if (matchEndTimeMs > 0L) matchEndTimeMs else nowMs
    return (end - matchStartTimeMs).coerceAtLeast(0L)
  }

  fun totalCaptures(): Int = capturesByColor.values.sum()

  fun totalChecks(): Int = checksByColor.values.sum()

  fun totalBrilliants(): Int = brilliantCountByColor.values.sum()
}

object BrilliantMoveDetector {

  fun pieceValue(type: PieceType): Int =
    when (type) {
      PieceType.PAWN,
      PieceType.CHECKER_MAN -> 1
      PieceType.KNIGHT,
      PieceType.HORSE,
      PieceType.BISHOP,
      PieceType.ARCHER,
      PieceType.MEDIC,
      PieceType.CHECKER_KING -> 3
      PieceType.ROOK,
      PieceType.ENHANCED_BISHOP,
      PieceType.ENHANCED_ROOK,
      PieceType.CARRIAGE,
      PieceType.CUSTOM -> 5
      PieceType.QUEEN -> 9
      PieceType.KING -> 100
      PieceType.BARRICADE,
      PieceType.WALL,
      PieceType.GATE,
      PieceType.JUGGERNAUT -> 0
    }

  fun pieceDisplayName(type: PieceType): String =
    when (type) {
      PieceType.PAWN -> "Pawn"
      PieceType.KNIGHT -> "Knight"
      PieceType.HORSE -> "Horse"
      PieceType.BISHOP -> "Bishop"
      PieceType.ENHANCED_BISHOP -> "Grand Bishop"
      PieceType.ROOK -> "Rook"
      PieceType.ENHANCED_ROOK -> "Grand Rook"
      PieceType.QUEEN -> "Queen"
      PieceType.KING -> "King"
      PieceType.CARRIAGE -> "Carriage"
      PieceType.MEDIC -> "Medic"
      PieceType.ARCHER -> "Archer"
      PieceType.CHECKER_MAN -> "Checker"
      PieceType.CHECKER_KING -> "King Checker"
      PieceType.CUSTOM -> "Custom"
      PieceType.BARRICADE -> "Barricade"
      PieceType.WALL -> "Wall"
      PieceType.GATE -> "Gate"
      PieceType.JUGGERNAUT -> "Juggernaut"
    }

  private fun pieceLetter(type: PieceType): String =
    when (type) {
      PieceType.KING -> "K"
      PieceType.QUEEN -> "Q"
      PieceType.ROOK,
      PieceType.ENHANCED_ROOK -> "R"
      PieceType.BISHOP,
      PieceType.ENHANCED_BISHOP -> "B"
      PieceType.KNIGHT,
      PieceType.HORSE -> "N"
      PieceType.CARRIAGE -> "C"
      PieceType.MEDIC -> "M"
      PieceType.ARCHER -> "A"
      PieceType.JUGGERNAUT -> "J"
      PieceType.CUSTOM -> "★"
      else -> ""
    }

  fun formatMoveNotation(
    move: MultiMove,
    rows: Int,
    givesCheck: Boolean,
    isCheckmate: Boolean,
    isBrilliant: Boolean,
  ): String {
    val fileChar = ('a' + move.to.col.coerceIn(0, 25))
    val rankNum = (rows - move.to.row).coerceAtLeast(1)
    val prefix = pieceLetter(move.piece.type)
    val captureMark = if (move.capturedPiece != null) "x" else ""
    val checkMark =
      when {
        isCheckmate -> "#"
        givesCheck -> "+"
        else -> ""
      }
    val brilliantMark = if (isBrilliant) "!!" else ""
    return "$prefix$captureMark$fileChar$rankNum$checkMark$brilliantMark"
  }

  /**
   * Evaluates whether [move] transitioning [prevSnap] -> [nextSnap] qualifies as a Brilliant (!!) move.
   * Looks for genuine tactical piece sacrifices (checks, checkmates, forks, and exchange sacrifices).
   */
  fun evaluateMove(
    prevSnap: MultiSnapshot,
    nextSnap: MultiSnapshot,
    move: MultiMove,
    eventId: Long,
  ): BrilliantMoveEvent? {
    // Checkers and Juggernaut boss mode aren't classic chess brilliancies
    if (prevSnap.gameMode == GameMode.CHECKERS || prevSnap.gameMode == GameMode.JUGGERNAUT) return null
    val movedType = move.piece.type
    val pVal = pieceValue(movedType)
    if (movedType == PieceType.KING || pVal < 3) return null

    val moverColor = move.piece.color
    val afterBoard = nextSnap.board
    val beforeBoard = prevSnap.board
    val to = move.to
    val from = move.from
    val landPiece = afterBoard.getOrNull(to.row)?.getOrNull(to.col) ?: return null
    if (landPiece.color != moverColor) return null

    val givesCheck =
      nextSnap.inCheckColors.any { it != moverColor } ||
        (nextSnap.snapshot2P?.inCheckColor != null && nextSnap.snapshot2P.inCheckColor != moverColor)
    val isCheckmate =
      nextSnap.winner == moverColor &&
        nextSnap.snapshot2P?.result is GameResult.Checkmate

    val enemyAttackersAfter = findAttackers(afterBoard, to, attackerIsOpponentOf = moverColor)
    val friendlyDefendersAfter = findDefenders(afterBoard, to, defenderColor = moverColor)
    val isDefended = friendlyDefendersAfter.isNotEmpty()
    val minEnemyAttackerVal = enemyAttackersAfter.minOfOrNull { pieceValue(it.type) }

    val enemyAttackersBefore = findAttackers(beforeBoard, from, attackerIsOpponentOf = moverColor)
    val friendlyDefendersBefore = findDefenders(beforeBoard, from, defenderColor = moverColor)
    val minEnemyAttackerBeforeVal = enemyAttackersBefore.minOfOrNull { pieceValue(it.type) }
    val wasAlreadyHanging =
      minEnemyAttackerBeforeVal != null &&
        (minEnemyAttackerBeforeVal < pVal || friendlyDefendersBefore.isEmpty())

    val isCheaperAttacker = minEnemyAttackerVal != null && minEnemyAttackerVal < pVal
    val isUndefendedHang = minEnemyAttackerVal != null && !isDefended
    val isSacrifice = isCheaperAttacker || isUndefendedHang
    val capturedVal = move.capturedPiece?.let { pieceValue(it.type) } ?: 0

    // Count high-value enemy targets attacked from the new square (forks / discovered threats)
    val highValueTargetsAttacked = countHighValueTargetsAttacked(afterBoard, to, moverColor)

    val pName = pieceDisplayName(movedType)
    val reason =
      when {
        isCheckmate && (enemyAttackersAfter.isNotEmpty() || capturedVal >= 3) ->
          "$pName Mate Sacrifice!"
        isCheckmate ->
          "$pName Checkmate!"
        isSacrifice && givesCheck ->
          "$pName Check Sacrifice!"
        isSacrifice && !wasAlreadyHanging && highValueTargetsAttacked >= 2 ->
          "$pName Fork Sacrifice!"
        isSacrifice && !wasAlreadyHanging && isCheaperAttacker && capturedVal >= 3 && pVal >= 5 ->
          "Exchange Sacrifice!"
        isSacrifice && !wasAlreadyHanging && isCheaperAttacker && pVal >= 5 && capturedVal >= 1 ->
          "$pName Sacrifice!"
        isSacrifice && !wasAlreadyHanging && isUndefendedHang && pVal >= 5 && highValueTargetsAttacked >= 1 ->
          "$pName Gambit!"
        else -> null
      } ?: return null

    val notation =
      formatMoveNotation(
        move = move,
        rows = afterBoard.size,
        givesCheck = givesCheck,
        isCheckmate = isCheckmate,
        isBrilliant = true,
      )

    return BrilliantMoveEvent(
      id = eventId,
      cell = to,
      piece = landPiece,
      color = moverColor,
      notation = notation,
      reason = reason,
    )
  }

  private fun findDefenders(
    board: List<List<Piece?>>,
    target: BoardCell,
    defenderColor: PieceColor,
  ): List<Piece> = collectAttackingPieces(board, target) { p, r, c ->
    p.color == defenderColor && !(r == target.row && c == target.col)
  }

  private fun findAttackers(
    board: List<List<Piece?>>,
    target: BoardCell,
    attackerIsOpponentOf: PieceColor,
  ): List<Piece> = collectAttackingPieces(board, target) { p, r, c ->
    p.color != attackerIsOpponentOf &&
      p.type != PieceType.BARRICADE &&
      p.type != PieceType.WALL &&
      p.type != PieceType.GATE &&
      !(r == target.row && c == target.col)
  }

  private fun collectAttackingPieces(
    board: List<List<Piece?>>,
    target: BoardCell,
    match: (Piece, Int, Int) -> Boolean,
  ): List<Piece> {
    val rows = board.size
    if (rows == 0) return emptyList()
    val cols = board[0].size
    val found = mutableListOf<Piece>()

    fun inBounds(r: Int, c: Int): Boolean = r in 0 until rows && c in 0 until cols

    // 1. Pawn attacks (White attacks upward -> dr=-1 from pawn, so pawn is at target.row + 1)
    for (dc in listOf(-1, 1)) {
      val wr = target.row + 1
      val wc = target.col + dc
      if (inBounds(wr, wc)) {
        val p = board[wr][wc]
        if (p != null && p.type == PieceType.PAWN && p.color == PieceColor.WHITE && match(p, wr, wc)) {
          found.add(p)
        }
      }
      val br = target.row - 1
      val bc = target.col + dc
      if (inBounds(br, bc)) {
        val p = board[br][bc]
        if (p != null && p.type == PieceType.PAWN && p.color == PieceColor.BLACK && match(p, br, bc)) {
          found.add(p)
        }
      }
    }

    // 2. Knight / Horse leaps
    val knightDeltas =
      listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
    for ((dr, dc) in knightDeltas) {
      val r = target.row + dr
      val c = target.col + dc
      if (inBounds(r, c)) {
        val p = board[r][c]
        if (p != null && (p.type == PieceType.KNIGHT || p.type == PieceType.HORSE) && match(p, r, c)) {
          found.add(p)
        }
      }
    }

    // 3. Adjacent King / Archer / Medic / Carriage checks
    for (dr in -1..1) {
      for (dc in -1..1) {
        if (dr == 0 && dc == 0) continue
        val r = target.row + dr
        val c = target.col + dc
        if (inBounds(r, c)) {
          val p = board[r][c]
          if (p != null && p.type == PieceType.KING && match(p, r, c)) {
            found.add(p)
          }
        }
      }
    }

    // 4. Orthogonal sliders (Rook, Enhanced Rook, Queen, Carriage)
    val orthoDirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
    for ((dr, dc) in orthoDirs) {
      var r = target.row + dr
      var c = target.col + dc
      while (inBounds(r, c)) {
        val p = board[r][c]
        if (p != null) {
          if (
            (p.type == PieceType.ROOK ||
              p.type == PieceType.ENHANCED_ROOK ||
              p.type == PieceType.QUEEN ||
              p.type == PieceType.CARRIAGE) &&
              match(p, r, c)
          ) {
            found.add(p)
          }
          break
        }
        r += dr
        c += dc
      }
    }

    // 5. Diagonal sliders (Bishop, Enhanced Bishop, Queen)
    val diagDirs = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
    for ((dr, dc) in diagDirs) {
      var r = target.row + dr
      var c = target.col + dc
      while (inBounds(r, c)) {
        val p = board[r][c]
        if (p != null) {
          if (
            (p.type == PieceType.BISHOP ||
              p.type == PieceType.ENHANCED_BISHOP ||
              p.type == PieceType.QUEEN) &&
              match(p, r, c)
          ) {
            found.add(p)
          }
          break
        }
        r += dr
        c += dc
      }
    }

    // 6. Archer ranged attack (Manhattan/Chebyshev 2..3 orthogonal/diagonal clear or lob)
    for (dr in -3..3) {
      for (dc in -3..3) {
        if (dr == 0 && dc == 0) continue
        if (abs(dr) == 0 || abs(dc) == 0 || abs(dr) == abs(dc)) {
          val dist = maxOf(abs(dr), abs(dc))
          if (dist in 2..3) {
            val r = target.row + dr
            val c = target.col + dc
            if (inBounds(r, c)) {
              val p = board[r][c]
              if (p != null && p.type == PieceType.ARCHER && match(p, r, c)) {
                found.add(p)
              }
            }
          }
        }
      }
    }

    return found
  }

  private fun countHighValueTargetsAttacked(
    board: List<List<Piece?>>,
    origin: BoardCell,
    moverColor: PieceColor,
  ): Int {
    val rows = board.size
    if (rows == 0) return 0
    val cols = board[0].size
    val piece = board.getOrNull(origin.row)?.getOrNull(origin.col) ?: return 0
    var count = 0

    fun inspectCell(r: Int, c: Int) {
      val occ = board.getOrNull(r)?.getOrNull(c) ?: return
      if (occ.color != moverColor && pieceValue(occ.type) >= 3) count++
    }

    when (piece.type) {
      PieceType.KNIGHT,
      PieceType.HORSE -> {
        val deltas = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
        deltas.forEach { (dr, dc) -> inspectCell(origin.row + dr, origin.col + dc) }
      }
      PieceType.BISHOP,
      PieceType.ENHANCED_BISHOP,
      PieceType.ROOK,
      PieceType.ENHANCED_ROOK,
      PieceType.QUEEN,
      PieceType.CARRIAGE -> {
        val dirs = mutableListOf<Pair<Int, Int>>()
        if (piece.type != PieceType.BISHOP && piece.type != PieceType.ENHANCED_BISHOP) {
          dirs.addAll(listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
        }
        if (piece.type != PieceType.ROOK && piece.type != PieceType.ENHANCED_ROOK && piece.type != PieceType.CARRIAGE) {
          dirs.addAll(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
        }
        for ((dr, dc) in dirs) {
          var r = origin.row + dr
          var c = origin.col + dc
          while (r in 0 until rows && c in 0 until cols) {
            val occ = board[r][c]
            if (occ != null) {
              inspectCell(r, c)
              break
            }
            r += dr
            c += dc
          }
        }
      }
      else -> Unit
    }
    return count
  }
}
