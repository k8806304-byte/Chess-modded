package com.example.chess

import com.example.studio.CustomMovementProfile
import com.example.studio.CustomPieceModel
import kotlin.math.abs

object ChessEngine {

  fun initialSnapshot(): ChessSnapshot {
    val grid = MutableList(8) { MutableList<Piece?>(8) { null } }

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

    for (col in 0..7) {
      grid[0][col] = Piece(PieceColor.BLACK, backRank[col])
      grid[1][col] = Piece(PieceColor.BLACK, PieceType.PAWN)
      grid[6][col] = Piece(PieceColor.WHITE, PieceType.PAWN)
      grid[7][col] = Piece(PieceColor.WHITE, backRank[col])
    }

    val board = grid.map { it.toList() }
    val castling = CastlingRights()
    val key = positionKey(board, PieceColor.WHITE, castling, null)

    return ChessSnapshot(
      board = board,
      turn = PieceColor.WHITE,
      castlingRights = castling,
      enPassantTarget = null,
      halfMoveClock = 0,
      fullMoveNumber = 1,
      moveHistory = emptyList(),
      positionCounts = mapOf(key to 1),
      inCheckColor = null,
      result = GameResult.Ongoing,
    )
  }

  fun snapshotFromCustomBoard(
    board: List<List<Piece?>>,
    turn: PieceColor = PieceColor.WHITE,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): ChessSnapshot {
    val wKingOk = board.getOrNull(7)?.getOrNull(4)?.let { it.color == PieceColor.WHITE && it.type == PieceType.KING } == true
    val bKingOk = board.getOrNull(0)?.getOrNull(4)?.let { it.color == PieceColor.BLACK && it.type == PieceType.KING } == true
    val castling =
      CastlingRights(
        whiteKingSide = wKingOk && board.getOrNull(7)?.getOrNull(7)?.let { it.color == PieceColor.WHITE && it.type == PieceType.ROOK } == true,
        whiteQueenSide = wKingOk && board.getOrNull(7)?.getOrNull(0)?.let { it.color == PieceColor.WHITE && it.type == PieceType.ROOK } == true,
        blackKingSide = bKingOk && board.getOrNull(0)?.getOrNull(7)?.let { it.color == PieceColor.BLACK && it.type == PieceType.ROOK } == true,
        blackQueenSide = bKingOk && board.getOrNull(0)?.getOrNull(0)?.let { it.color == PieceColor.BLACK && it.type == PieceType.ROOK } == true,
      )
    val inChk = isKingInCheck(board, turn, customModels = customModels, universalMovements = universalMovements)
    val key = positionKey(board, turn, castling, null)
    return ChessSnapshot(
      board = board,
      turn = turn,
      castlingRights = castling,
      enPassantTarget = null,
      halfMoveClock = 0,
      fullMoveNumber = 1,
      moveHistory = emptyList(),
      positionCounts = mapOf(key to 1),
      inCheckColor = if (inChk) turn else null,
      result = GameResult.Ongoing,
    )
  }

  fun legalMovesFrom(
    state: ChessSnapshot,
    square: Square,
    blockedHalfCols: Set<Int> = emptySet(),
    customModels: Map<String, CustomPieceModel> = emptyMap(),
    ignoreKingCheckSafety: Boolean = false,
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): List<ChessMove> {
    if (state.result.isTerminal) return emptyList()
    val piece = state.board.getOrNull(square.row)?.getOrNull(square.col) ?: return emptyList()
    if (piece.color != state.turn) return emptyList()

    val pseudoMoves = pseudoLegalMovesForPiece(state, square, piece, blockedHalfCols, customModels, universalMovements)
    if (ignoreKingCheckSafety && piece.type == PieceType.KING) {
      return pseudoMoves
    }
    return pseudoMoves.filter { move ->
      val nextBoard = simulateBoardMove(state.board, move)
      !isKingInCheck(nextBoard, piece.color, blockedHalfCols, customModels, universalMovements)
    }
  }

  fun allLegalMoves(
    state: ChessSnapshot,
    blockedHalfCols: Set<Int> = emptySet(),
    customModels: Map<String, CustomPieceModel> = emptyMap(),
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): List<ChessMove> {
    if (state.result.isTerminal) return emptyList()
    val moves = mutableListOf<ChessMove>()
    for (r in 0..7) {
      for (c in 0..7) {
        val piece = state.board[r][c]
        if (piece != null && piece.color == state.turn) {
          moves.addAll(legalMovesFrom(state, Square(r, c), blockedHalfCols, customModels, universalMovements = universalMovements))
        }
      }
    }
    return moves
  }

  fun applyMove(
    state: ChessSnapshot,
    move: ChessMove,
    blockedHalfCols: Set<Int> = emptySet(),
    customModels: Map<String, CustomPieceModel> = emptyMap(),
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): ChessSnapshot {
    if (state.result.isTerminal) return state

    val nextBoard = simulateBoardMove(state.board, move)
    val nextTurn = state.turn.opposite
    val nextCastling = updateCastlingRights(state.castlingRights, move)
    val nextEnPassant =
      if (move.piece.type == PieceType.PAWN && abs(move.to.row - move.from.row) == 2) {
        Square((move.from.row + move.to.row) / 2, move.from.col)
      } else {
        null
      }

    val nextHalfMove =
      if (move.piece.type == PieceType.PAWN || move.capturedPiece != null) 0
      else state.halfMoveClock + 1
    val nextFullMove =
      if (state.turn == PieceColor.BLACK) state.fullMoveNumber + 1 else state.fullMoveNumber

    val opponentInCheck = isKingInCheck(nextBoard, nextTurn, blockedHalfCols, customModels, universalMovements)
    val opponentHasAnyPiece =
      nextBoard.any { row -> row.any { p -> p != null && p.color == nextTurn && p.type != PieceType.BARRICADE } }

    val tempNextState =
      ChessSnapshot(
        board = nextBoard,
        turn = nextTurn,
        castlingRights = nextCastling,
        enPassantTarget = nextEnPassant,
        halfMoveClock = nextHalfMove,
        fullMoveNumber = nextFullMove,
        moveHistory = state.moveHistory,
        positionCounts = state.positionCounts,
        inCheckColor = if (opponentInCheck) nextTurn else null,
        result = GameResult.Ongoing,
      )

    val opponentLegalMoves = allLegalMoves(tempNextState, blockedHalfCols, customModels, universalMovements)
    val isCheckmate = (opponentInCheck && opponentLegalMoves.isEmpty()) || !opponentHasAnyPiece
    val isStalemate = !opponentInCheck && opponentHasAnyPiece && opponentLegalMoves.isEmpty()

    val san = buildSan(state, move, isCheck = opponentInCheck, isCheckmate = isCheckmate, customModels = customModels, universalMovements = universalMovements)
    val recordedMove = move.copy(san = san)

    val key = positionKey(nextBoard, nextTurn, nextCastling, nextEnPassant)
    val updatedCounts = state.positionCounts.toMutableMap()
    val count = (updatedCounts[key] ?: 0) + 1
    updatedCounts[key] = count

    val result =
      when {
        isCheckmate -> GameResult.Checkmate(state.turn)
        isStalemate -> GameResult.Stalemate
        hasInsufficientMaterial(nextBoard) -> GameResult.InsufficientMaterial
        count >= 3 -> GameResult.ThreefoldRepetition
        nextHalfMove >= 100 -> GameResult.FiftyMoveRule
        else -> GameResult.Ongoing
      }

    return tempNextState.copy(
      moveHistory = state.moveHistory + recordedMove,
      positionCounts = updatedCounts,
      result = result,
    )
  }

  private fun crossesHalfBarrier(from: Square, to: Square, blockedHalfCols: Set<Int>): Boolean {
    if (blockedHalfCols.isEmpty()) return false
    val crossesRows = (from.row <= 3 && to.row >= 4) || (from.row >= 4 && to.row <= 3)
    if (!crossesRows) return false
    if (from.col == to.col) return from.col in blockedHalfCols
    val dc = if (to.col > from.col) 1 else if (to.col < from.col) -1 else 0
    if (dc == 0) return from.col in blockedHalfCols
    return if (from.row <= 3) {
      val c3 = from.col + dc * abs(3 - from.row)
      val c4 = c3 + dc
      (c3 in blockedHalfCols) || (c4 in blockedHalfCols)
    } else {
      val c4 = from.col + dc * abs(4 - from.row)
      val c3 = c4 + dc
      (c4 in blockedHalfCols) || (c3 in blockedHalfCols)
    }
  }

  fun isKingInCheck(
    board: List<List<Piece?>>,
    color: PieceColor,
    blockedHalfCols: Set<Int> = emptySet(),
    customModels: Map<String, CustomPieceModel> = emptyMap(),
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): Boolean {
    val kingSq = findKingSquare(board, color) ?: return false
    return isSquareAttacked(board, kingSq, color.opposite, blockedHalfCols, customModels, universalMovements)
  }

  fun findKingSquare(board: List<List<Piece?>>, color: PieceColor): Square? {
    for (r in 0..7) {
      for (c in 0..7) {
        val p = board[r][c]
        if (p != null && p.color == color && p.type == PieceType.KING) {
          return Square(r, c)
        }
      }
    }
    return null
  }

  fun isSquareAttacked(
    board: List<List<Piece?>>,
    target: Square,
    byColor: PieceColor,
    blockedHalfCols: Set<Int> = emptySet(),
    customModels: Map<String, CustomPieceModel> = emptyMap(),
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): Boolean {
    // 1. Pawn attacks
    val pawnRow = if (byColor == PieceColor.WHITE) target.row + 1 else target.row - 1
    for (dc in listOf(-1, 1)) {
      val c = target.col + dc
      if (pawnRow in 0..7 && c in 0..7) {
        val p = board[pawnRow][c]
        if (p != null && p.color == byColor && p.type == PieceType.PAWN &&
          !crossesHalfBarrier(Square(pawnRow, c), target, blockedHalfCols)
        ) {
          return true
        }
      }
    }

    // 2. Knight / Horse attacks (jump over barrier)
    val knightOffsets = listOf(
      -2 to -1, -2 to 1, -1 to -2, -1 to 2,
      1 to -2, 1 to 2, 2 to -1, 2 to 1,
    )
    for ((dr, dc) in knightOffsets) {
      val r = target.row + dr
      val c = target.col + dc
      if (r in 0..7 && c in 0..7) {
        val p = board[r][c]
        if (p != null && p.color == byColor && (p.type == PieceType.KNIGHT || p.type == PieceType.HORSE)) {
          return true
        }
      }
    }

    // 3. King attacks
    for (dr in -1..1) {
      for (dc in -1..1) {
        if (dr == 0 && dc == 0) continue
        val r = target.row + dr
        val c = target.col + dc
        if (r in 0..7 && c in 0..7) {
          val p = board[r][c]
          if (p != null && p.color == byColor && p.type == PieceType.KING &&
            !crossesHalfBarrier(Square(r, c), target, blockedHalfCols)
          ) {
            return true
          }
        }
      }
    }

    // 4. Orthogonal sliding (Rook / Enhanced Rook / Queen)
    val orthoDirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
    for ((dr, dc) in orthoDirs) {
      var prev = target
      var r = target.row + dr
      var c = target.col + dc
      while (r in 0..7 && c in 0..7) {
        val cur = Square(r, c)
        if (crossesHalfBarrier(prev, cur, blockedHalfCols)) break
        val p = board[r][c]
        if (p != null) {
          if (
            p.color == byColor &&
              (p.type == PieceType.ROOK || p.type == PieceType.ENHANCED_ROOK || p.type == PieceType.QUEEN)
          ) {
            return true
          }
          break
        }
        prev = cur
        r += dr
        c += dc
      }
    }

    // 5. Diagonal sliding (Bishop / Enhanced Bishop / Queen)
    val diagDirs = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
    for ((dr, dc) in diagDirs) {
      var prev = target
      var r = target.row + dr
      var c = target.col + dc
      while (r in 0..7 && c in 0..7) {
        val cur = Square(r, c)
        if (crossesHalfBarrier(prev, cur, blockedHalfCols)) break
        val p = board[r][c]
        if (p != null) {
          if (
            p.color == byColor &&
              (p.type == PieceType.BISHOP || p.type == PieceType.ENHANCED_BISHOP || p.type == PieceType.QUEEN)
          ) {
            return true
          }
          break
        }
        prev = cur
        r += dr
        c += dc
      }
    }

    // 6. Custom Piece attacks
    val attackDummy = ChessSnapshot(
      board = board,
      turn = byColor,
      castlingRights = CastlingRights(false, false, false, false),
      enPassantTarget = null,
      halfMoveClock = 0,
      fullMoveNumber = 1,
      moveHistory = emptyList(),
      positionCounts = emptyMap(),
      inCheckColor = null,
      result = GameResult.Ongoing,
    )
    for (r in 0..7) {
      for (c in 0..7) {
        val p = board[r][c] ?: continue
        if (p.color == byColor && p.type == PieceType.CUSTOM) {
          val customMoves = mutableListOf<ChessMove>()
          val profile = universalMovements[PieceType.CUSTOM] ?: customModels[p.customModelId]?.movement ?: CustomMovementProfile()
          addProfileMoves(attackDummy.board, Square(r, c), p, profile, blockedHalfCols, customMoves)
          if (customMoves.any { it.to == target }) return true
        } else if (p.color == byColor) {
          val uProfile = universalMovements[p.type]
          if (uProfile != null) {
            val uMoves = mutableListOf<ChessMove>()
            addProfileMoves(attackDummy.board, Square(r, c), p, uProfile, blockedHalfCols, uMoves)
            if (uMoves.any { it.to == target }) return true
          }
        }
      }
    }

    return false
  }

  fun materialSummary(board: List<List<Piece?>>): MaterialSummary {
    val startCounts = mapOf(
      PieceType.PAWN to 8,
      PieceType.KNIGHT to 2,
      PieceType.BISHOP to 2,
      PieceType.ROOK to 2,
      PieceType.QUEEN to 1,
    )

    val whiteCurrent = mutableMapOf<PieceType, Int>()
    val blackCurrent = mutableMapOf<PieceType, Int>()
    var whiteScore = 0
    var blackScore = 0

    for (r in 0..7) {
      for (c in 0..7) {
        val p = board[r][c] ?: continue
        if (p.color == PieceColor.WHITE) {
          whiteCurrent[p.type] = (whiteCurrent[p.type] ?: 0) + 1
          whiteScore += p.type.materialValue
        } else {
          blackCurrent[p.type] = (blackCurrent[p.type] ?: 0) + 1
          blackScore += p.type.materialValue
        }
      }
    }

    val order = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN)
    val capturedByWhite = mutableListOf<PieceType>()
    val capturedByBlack = mutableListOf<PieceType>()

    for (type in order) {
      val missingBlack = (startCounts[type] ?: 0) - (blackCurrent[type] ?: 0)
      repeat(missingBlack.coerceAtLeast(0)) { capturedByWhite.add(type) }
      val missingWhite = (startCounts[type] ?: 0) - (whiteCurrent[type] ?: 0)
      repeat(missingWhite.coerceAtLeast(0)) { capturedByBlack.add(type) }
    }

    return MaterialSummary(
      whiteCaptured = capturedByWhite,
      blackCaptured = capturedByBlack,
      netAdvantageWhite = whiteScore - blackScore,
    )
  }

  private fun pseudoLegalMovesForPiece(
    state: ChessSnapshot,
    square: Square,
    piece: Piece,
    blockedHalfCols: Set<Int> = emptySet(),
    customModels: Map<String, CustomPieceModel> = emptyMap(),
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): List<ChessMove> {
    val board = state.board
    val moves = mutableListOf<ChessMove>()

    when (piece.type) {
      PieceType.PAWN -> {
        val dir = if (piece.color == PieceColor.WHITE) -1 else 1
        val startRow = if (piece.color == PieceColor.WHITE) 6 else 1
        val promoRow = if (piece.color == PieceColor.WHITE) 0 else 7

        val oneAhead = Square(square.row + dir, square.col)
        if (oneAhead.isValid && board[oneAhead.row][oneAhead.col] == null &&
          !crossesHalfBarrier(square, oneAhead, blockedHalfCols)
        ) {
          if (oneAhead.row == promoRow) {
            for (promoType in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
              moves.add(ChessMove(square, oneAhead, piece, promotion = promoType))
            }
          } else {
            moves.add(ChessMove(square, oneAhead, piece))
            val twoAhead = Square(square.row + 2 * dir, square.col)
            if (square.row == startRow && board[twoAhead.row][twoAhead.col] == null &&
              !crossesHalfBarrier(square, twoAhead, blockedHalfCols)
            ) {
              moves.add(ChessMove(square, twoAhead, piece))
            }
          }
        }

        // Diagonal captures + En Passant
        for (dc in listOf(-1, 1)) {
          val capSq = Square(square.row + dir, square.col + dc)
          if (!capSq.isValid) continue
          if (crossesHalfBarrier(square, capSq, blockedHalfCols)) continue
          val targetPiece = board[capSq.row][capSq.col]
          if (targetPiece != null && targetPiece.color != piece.color) {
            if (capSq.row == promoRow) {
              for (promoType in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
                moves.add(ChessMove(square, capSq, piece, capturedPiece = targetPiece, promotion = promoType))
              }
            } else {
              moves.add(ChessMove(square, capSq, piece, capturedPiece = targetPiece))
            }
          } else if (state.enPassantTarget == capSq) {
            val epCaptured = board[square.row][capSq.col]
            if (epCaptured != null && epCaptured.color != piece.color && epCaptured.type == PieceType.PAWN) {
              moves.add(
                ChessMove(
                  from = square,
                  to = capSq,
                  piece = piece,
                  capturedPiece = epCaptured,
                  isEnPassant = true,
                )
              )
            }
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
          val to = Square(square.row + dr, square.col + dc)
          if (!to.isValid) continue
          val target = board[to.row][to.col]
          if (target == null || target.color != piece.color) {
            moves.add(ChessMove(square, to, piece, capturedPiece = target))
          }
        }
      }

      PieceType.BISHOP,
      PieceType.ENHANCED_BISHOP -> {
        addSlidingMoves(board, square, piece, listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1), moves, blockedHalfCols)
      }

      PieceType.ROOK,
      PieceType.ENHANCED_ROOK -> {
        addSlidingMoves(board, square, piece, listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1), moves, blockedHalfCols)
      }

      PieceType.BARRICADE,
      PieceType.WALL,
      PieceType.GATE,
      PieceType.CARRIAGE,
      PieceType.MEDIC,
      PieceType.ARCHER,
      PieceType.CHECKER_MAN,
      PieceType.CHECKER_KING,
      PieceType.JUGGERNAUT -> {
        // Non-standard 2P chess types are handled in dedicated mode engines
      }

      PieceType.QUEEN -> {
        addSlidingMoves(
          board,
          square,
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
            val to = Square(square.row + dr, square.col + dc)
            if (!to.isValid) continue
            if (crossesHalfBarrier(square, to, blockedHalfCols)) continue
            val target = board[to.row][to.col]
            if (target == null || target.color != piece.color) {
              moves.add(ChessMove(square, to, piece, capturedPiece = target))
            }
          }
        }

        // Castling
        val homeRow = if (piece.color == PieceColor.WHITE) 7 else 0
        if (square.row == homeRow && square.col == 4 && !isKingInCheck(board, piece.color, blockedHalfCols, customModels)) {
          val canKingSide =
            if (piece.color == PieceColor.WHITE) state.castlingRights.whiteKingSide
            else state.castlingRights.blackKingSide
          val canQueenSide =
            if (piece.color == PieceColor.WHITE) state.castlingRights.whiteQueenSide
            else state.castlingRights.blackQueenSide

          if (canKingSide) {
            val rook = board[homeRow][7]
            if (
              rook != null &&
                rook.color == piece.color &&
                rook.type == PieceType.ROOK &&
                board[homeRow][5] == null &&
                board[homeRow][6] == null &&
                !isSquareAttacked(board, Square(homeRow, 5), piece.color.opposite, blockedHalfCols, customModels) &&
                !isSquareAttacked(board, Square(homeRow, 6), piece.color.opposite, blockedHalfCols, customModels)
            ) {
              moves.add(
                ChessMove(
                  from = square,
                  to = Square(homeRow, 6),
                  piece = piece,
                  isCastleKingSide = true,
                )
              )
            }
          }

          if (canQueenSide) {
            val rook = board[homeRow][0]
            if (
              rook != null &&
                rook.color == piece.color &&
                rook.type == PieceType.ROOK &&
                board[homeRow][1] == null &&
                board[homeRow][2] == null &&
                board[homeRow][3] == null &&
                !isSquareAttacked(board, Square(homeRow, 3), piece.color.opposite, blockedHalfCols, customModels) &&
                !isSquareAttacked(board, Square(homeRow, 2), piece.color.opposite, blockedHalfCols, customModels)
            ) {
              moves.add(
                ChessMove(
                  from = square,
                  to = Square(homeRow, 2),
                  piece = piece,
                  isCastleQueenSide = true,
                )
              )
            }
          }
        }
      }

      PieceType.CUSTOM -> {
        val profile = universalMovements[PieceType.CUSTOM] ?: customModels[piece.customModelId]?.movement ?: CustomMovementProfile()
        addProfileMoves(board, square, piece, profile, blockedHalfCols, moves)
      }
    }

    val universalProfile = if (piece.type != PieceType.CUSTOM) universalMovements[piece.type] else null
    if (universalProfile != null) {
      val extraMoves = mutableListOf<ChessMove>()
      addProfileMoves(board, square, piece, universalProfile, blockedHalfCols, extraMoves)
      val existingDest = moves.map { it.to }.toSet()
      extraMoves.forEach { if (it.to !in existingDest) moves.add(it) }
    }

    return moves
  }

  private fun addProfileMoves(
    board: List<List<Piece?>>,
    square: Square,
    piece: Piece,
    profile: CustomMovementProfile,
    blockedHalfCols: Set<Int>,
    out: MutableList<ChessMove>,
  ) {
    val seen = mutableSetOf<Square>()
    fun pushMove(to: Square) {
      if (!seen.add(to)) return
      val target = board[to.row][to.col]
      if (target == null || target.color != piece.color) {
        out.add(ChessMove(square, to, piece, capturedPiece = target))
      }
    }

    // 1. Custom 5x5 step offsets (orient vertical axis away from home side for symmetry)
    val drSign = if (piece.color == PieceColor.BLACK) -1 else 1
    for (off in profile.stepOffsets) {
      val dr = off.dr * drSign
      val r = square.row + dr
      val c = square.col + off.dc
      if (r !in 0..7 || c !in 0..7 || (r == square.row && c == square.col)) continue
      val to = Square(r, c)
      if (abs(dr) <= 1 && abs(off.dc) <= 1 && crossesHalfBarrier(square, to, blockedHalfCols)) continue
      pushMove(to)
    }

    // 2. Exotic & Knight leaps (Knight, Camel, Zebra, Giraffe, Elephant, Dabbaba)
    fun addLeaps(deltas: List<Pair<Int, Int>>) {
      for ((dr, dc) in deltas) {
        val r = square.row + dr
        val c = square.col + dc
        if (r in 0..7 && c in 0..7) pushMove(Square(r, c))
      }
    }
    if (profile.knightLeaps) addLeaps(listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1))
    if (profile.camelLeaps) addLeaps(listOf(-3 to -1, -3 to 1, -1 to -3, -1 to 3, 1 to -3, 1 to 3, 3 to -1, 3 to 1))
    if (profile.zebraLeaps) addLeaps(listOf(-3 to -2, -3 to 2, -2 to -3, -2 to 3, 2 to -3, 2 to 3, 3 to -2, 3 to 2))
    if (profile.giraffeLeaps) addLeaps(listOf(-4 to -1, -4 to 1, -1 to -4, -1 to 4, 1 to -4, 1 to 4, 4 to -1, 4 to 1))
    if (profile.elephantLeaps) addLeaps(listOf(-2 to -2, -2 to 2, 2 to -2, 2 to 2))
    if (profile.dabbabaLeaps) addLeaps(listOf(-2 to 0, 2 to 0, 0 to -2, 0 to 2))

    // 3. Pawn forward step + diagonal captures
    if (profile.pawnForward) {
      val dir = if (piece.color == PieceColor.WHITE) -1 else 1
      val startRow = if (piece.color == PieceColor.WHITE) 6 else 1
      val one = Square(square.row + dir, square.col)
      if (one.isValid && board[one.row][one.col] == null && !crossesHalfBarrier(square, one, blockedHalfCols)) {
        pushMove(one)
        val two = Square(square.row + 2 * dir, square.col)
        if (square.row == startRow && two.isValid && board[two.row][two.col] == null && !crossesHalfBarrier(square, two, blockedHalfCols)) {
          pushMove(two)
        }
      }
      for (dc in listOf(-1, 1)) {
        val cap = Square(square.row + dir, square.col + dc)
        if (cap.isValid && !crossesHalfBarrier(square, cap, blockedHalfCols)) {
          val occ = board[cap.row][cap.col]
          if (occ != null && occ.color != piece.color) pushMove(cap)
        }
      }
    }

    // 4. Orthogonal & Diagonal sliding rays bounded by maxSlideSteps (with optional phaseThrough)
    fun castRay(dr: Int, dc: Int, stepsLimit: Int, checkAdjacentBarrier: Boolean) {
      var prev = square
      var blockersSeen = 0
      val maxBlockers = if (profile.phaseThrough) 1 else 0
      for (step in 1..stepsLimit.coerceIn(1, 7)) {
        val cur = Square(square.row + dr * step, square.col + dc * step)
        if (!cur.isValid || (checkAdjacentBarrier && crossesHalfBarrier(prev, cur, blockedHalfCols))) break
        val target = board[cur.row][cur.col]
        if (target == null) {
          pushMove(cur)
        } else {
          if (target.color != piece.color) pushMove(cur)
          if (blockersSeen < maxBlockers) {
            blockersSeen++
          } else {
            break
          }
        }
        prev = cur
      }
    }

    val dirs = mutableListOf<Pair<Int, Int>>()
    if (profile.slideOrthogonal) dirs.addAll(listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
    if (profile.slideDiagonal) dirs.addAll(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
    val maxSteps = profile.maxSlideSteps.coerceIn(1, 7)
    for ((dr, dc) in dirs) {
      castRay(dr, dc, maxSteps, checkAdjacentBarrier = true)
    }

    // 5. Custom directional rays synthesized from code (move ray dr dc len)
    for (ray in profile.customRays) {
      if (ray.dr == 0 && ray.dc == 0) continue
      val dr = ray.dr * drSign
      val dc = ray.dc
      castRay(dr, dc, ray.maxSteps, checkAdjacentBarrier = abs(dr) <= 1 && abs(dc) <= 1)
    }

    // 6. Cannon / Hopper orthogonal slide + 1-screen jump capture
    if (profile.cannonHopper) {
      for ((dr, dc) in listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)) {
        var prev = square
        var jumpedScreen = false
        for (step in 1..maxSteps) {
          val cur = Square(square.row + dr * step, square.col + dc * step)
          if (!cur.isValid || crossesHalfBarrier(prev, cur, blockedHalfCols)) break
          val target = board[cur.row][cur.col]
          if (!jumpedScreen) {
            if (target == null) pushMove(cur)
            else jumpedScreen = true
          } else if (target != null) {
            if (target.color != piece.color) pushMove(cur)
            break
          }
          prev = cur
        }
      }
    }
  }

  private fun addSlidingMoves(
    board: List<List<Piece?>>,
    square: Square,
    piece: Piece,
    directions: List<Pair<Int, Int>>,
    out: MutableList<ChessMove>,
    blockedHalfCols: Set<Int> = emptySet(),
  ) {
    for ((dr, dc) in directions) {
      var prev = square
      var r = square.row + dr
      var c = square.col + dc
      while (r in 0..7 && c in 0..7) {
        val cur = Square(r, c)
        if (crossesHalfBarrier(prev, cur, blockedHalfCols)) break
        val target = board[r][c]
        if (target == null) {
          out.add(ChessMove(square, cur, piece))
        } else {
          if (target.color != piece.color) {
            out.add(ChessMove(square, cur, piece, capturedPiece = target))
          }
          break
        }
        prev = cur
        r += dr
        c += dc
      }
    }
  }

  private fun simulateBoardMove(
    board: List<List<Piece?>>,
    move: ChessMove,
  ): List<List<Piece?>> {
    val grid = board.map { it.toMutableList() }.toMutableList()
    grid[move.from.row][move.from.col] = null

    if (move.isEnPassant) {
      grid[move.from.row][move.to.col] = null
    }

    if (move.isCastleKingSide) {
      val rook = grid[move.from.row][7]
      grid[move.from.row][7] = null
      grid[move.from.row][5] = rook
    } else if (move.isCastleQueenSide) {
      val rook = grid[move.from.row][0]
      grid[move.from.row][0] = null
      grid[move.from.row][3] = rook
    }

    val placedPiece =
      if (move.promotion != null) Piece(move.piece.color, move.promotion) else move.piece
    grid[move.to.row][move.to.col] = placedPiece

    return grid.map { it.toList() }
  }

  private fun updateCastlingRights(rights: CastlingRights, move: ChessMove): CastlingRights {
    var wk = rights.whiteKingSide
    var wq = rights.whiteQueenSide
    var bk = rights.blackKingSide
    var bq = rights.blackQueenSide

    if (move.piece.type == PieceType.KING) {
      if (move.piece.color == PieceColor.WHITE) {
        wk = false
        wq = false
      } else {
        bk = false
        bq = false
      }
    }

    if (move.from == Square(7, 7) || move.to == Square(7, 7)) wk = false
    if (move.from == Square(7, 0) || move.to == Square(7, 0)) wq = false
    if (move.from == Square(0, 7) || move.to == Square(0, 7)) bk = false
    if (move.from == Square(0, 0) || move.to == Square(0, 0)) bq = false

    return CastlingRights(wk, wq, bk, bq)
  }

  private fun hasInsufficientMaterial(board: List<List<Piece?>>): Boolean {
    val whiteMinors = mutableListOf<Pair<PieceType, Square>>()
    val blackMinors = mutableListOf<Pair<PieceType, Square>>()

    for (r in 0..7) {
      for (c in 0..7) {
        val p = board[r][c] ?: continue
        when (p.type) {
          PieceType.PAWN,
          PieceType.ROOK,
          PieceType.ENHANCED_ROOK,
          PieceType.QUEEN,
          PieceType.BARRICADE,
          PieceType.CARRIAGE,
          PieceType.WALL,
          PieceType.GATE,
          PieceType.MEDIC,
          PieceType.ARCHER,
          PieceType.CHECKER_MAN,
          PieceType.CHECKER_KING,
          PieceType.JUGGERNAUT,
          PieceType.CUSTOM -> return false
          PieceType.BISHOP,
          PieceType.ENHANCED_BISHOP,
          PieceType.KNIGHT,
          PieceType.HORSE -> {
            val sq = Square(r, c)
            if (p.color == PieceColor.WHITE) whiteMinors.add(p.type to sq)
            else blackMinors.add(p.type to sq)
          }
          PieceType.KING -> {}
        }
      }
    }

    val totalMinors = whiteMinors.size + blackMinors.size
    if (totalMinors <= 1) return true
    if (whiteMinors.size == 1 && blackMinors.size == 1) {
      val (wt, wSq) = whiteMinors.first()
      val (bt, bSq) = blackMinors.first()
      if (wt == PieceType.BISHOP && bt == PieceType.BISHOP && wSq.isLightSquare == bSq.isLightSquare) {
        return true
      }
    }
    return false
  }

  private fun positionKey(
    board: List<List<Piece?>>,
    turn: PieceColor,
    castling: CastlingRights,
    enPassant: Square?,
  ): String {
    val sb = StringBuilder(80)
    for (r in 0..7) {
      var empty = 0
      for (c in 0..7) {
        val p = board[r][c]
        if (p == null) {
          empty++
        } else {
          if (empty > 0) {
            sb.append(empty)
            empty = 0
          }
          val ch =
            when (p.type) {
              PieceType.PAWN -> 'p'
              PieceType.KNIGHT -> 'n'
              PieceType.BISHOP -> 'b'
              PieceType.ROOK -> 'r'
              PieceType.QUEEN -> 'q'
              PieceType.KING -> 'k'
              PieceType.ENHANCED_ROOK -> 'e'
              PieceType.HORSE -> 'h'
              PieceType.ENHANCED_BISHOP -> 'v'
              PieceType.BARRICADE -> 'x'
              PieceType.CARRIAGE -> 'a'
              PieceType.WALL -> 'w'
              PieceType.GATE -> 'g'
              PieceType.MEDIC -> 'm'
              PieceType.ARCHER -> 'y'
              PieceType.CHECKER_MAN -> 'o'
              PieceType.CHECKER_KING -> 'd'
              PieceType.JUGGERNAUT -> 'j'
              PieceType.CUSTOM -> 'c'
            }
          sb.append(if (p.color == PieceColor.WHITE) ch.uppercaseChar() else ch)
        }
      }
      if (empty > 0) sb.append(empty)
      if (r < 7) sb.append('/')
    }
    sb.append(' ').append(if (turn == PieceColor.WHITE) 'w' else 'b').append(' ')
    if (castling.whiteKingSide) sb.append('K')
    if (castling.whiteQueenSide) sb.append('Q')
    if (castling.blackKingSide) sb.append('k')
    if (castling.blackQueenSide) sb.append('q')
    if (!castling.whiteKingSide && !castling.whiteQueenSide && !castling.blackKingSide && !castling.blackQueenSide) {
      sb.append('-')
    }
    sb.append(' ').append(enPassant?.toAlgebraic() ?: "-")
    return sb.toString()
  }

  private fun buildSan(
    prevState: ChessSnapshot,
    move: ChessMove,
    isCheck: Boolean,
    isCheckmate: Boolean,
    customModels: Map<String, CustomPieceModel> = emptyMap(),
    universalMovements: Map<PieceType, CustomMovementProfile> = emptyMap(),
  ): String {
    val suffix =
      when {
        isCheckmate -> "#"
        isCheck -> "+"
        else -> ""
      }

    if (move.isCastleKingSide) return "O-O$suffix"
    if (move.isCastleQueenSide) return "O-O-O$suffix"

    val sb = StringBuilder()
    val isCapture = move.capturedPiece != null || move.isEnPassant

    if (move.piece.type == PieceType.PAWN) {
      if (isCapture) {
        sb.append('a' + move.from.col).append('x')
      }
      sb.append(move.to.toAlgebraic())
      if (move.promotion != null) {
        sb.append('=').append(move.promotion.sanLetter)
      }
    } else {
      sb.append(move.piece.type.sanLetter)

      // Check for disambiguation among other legal moves of same piece type & destination
      val ambiguous = mutableListOf<Square>()
      for (r in 0..7) {
        for (c in 0..7) {
          val sq = Square(r, c)
          if (sq == move.from) continue
          val p = prevState.board[r][c]
          if (p != null && p.color == move.piece.color && p.type == move.piece.type) {
            if (legalMovesFrom(prevState, sq, customModels = customModels, universalMovements = universalMovements).any { it.to == move.to }) {
              ambiguous.add(sq)
            }
          }
        }
      }
      if (ambiguous.isNotEmpty()) {
        val sameFile = ambiguous.any { it.col == move.from.col }
        val sameRank = ambiguous.any { it.row == move.from.row }
        if (!sameFile) {
          sb.append('a' + move.from.col)
        } else if (!sameRank) {
          sb.append(8 - move.from.row)
        } else {
          sb.append(move.from.toAlgebraic())
        }
      }

      if (isCapture) sb.append('x')
      sb.append(move.to.toAlgebraic())
    }

    sb.append(suffix)
    return sb.toString()
  }
}
