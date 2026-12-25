package com.example.chess

import kotlin.math.abs

/**
 * Rule engine for Checkers (8x8).
 * Medieval RTS mode has been removed; this object preserves full Checkers gameplay.
 */
object MedievalCheckersEngine {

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
}
