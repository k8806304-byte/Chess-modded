package com.example

import com.example.chess.ArcaneSummonOption
import com.example.chess.BoardCell
import com.example.chess.ChessEngine
import com.example.chess.ChessSnapshot
import com.example.chess.GameMode
import com.example.chess.GameResult
import com.example.chess.MultiplayerChessEngine
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.QueenSacrificeOption
import com.example.chess.Square
import com.example.studio.AbilityAccentHue
import com.example.studio.AbilityCondition
import com.example.studio.AbilityTargetingRules
import com.example.studio.BuilderTool
import com.example.studio.CustomAbility
import com.example.studio.CustomMovementProfile
import com.example.studio.CustomPiecePart
import com.example.studio.FrameEffectKind
import com.example.studio.NormalizedPoint
import com.example.studio.PieceBodyLayer
import com.example.studio.StudioTab
import com.example.studio.TimelineCategory
import com.example.studio.TimelineClip
import com.example.studio.TimelineEffectKind
import com.example.studio.TimelineSkillKind
import com.example.viewmodel.ChessViewModel
import com.example.viewmodel.PendingTargeting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessEngineTest {

  private fun playAlgebraic(
    state: ChessSnapshot,
    from: String,
    to: String,
    promo: PieceType? = null,
  ): ChessSnapshot {
    val fromSq = Square.fromAlgebraic(from)!!
    val toSq = Square.fromAlgebraic(to)!!
    val legal = ChessEngine.legalMovesFrom(state, fromSq)
    val move =
      legal.firstOrNull { it.to == toSq && it.promotion == promo }
        ?: error("Illegal move $from->$to (promo=$promo)")
    return ChessEngine.applyMove(state, move)
  }

  @Test
  fun foolsMate_detectsCheckmateAndSan() {
    var s = ChessEngine.initialSnapshot()
    s = playAlgebraic(s, "f2", "f3")
    s = playAlgebraic(s, "e7", "e5")
    s = playAlgebraic(s, "g2", "g4")
    s = playAlgebraic(s, "d8", "h4")

    assertEquals(GameResult.Checkmate(PieceColor.BLACK), s.result)
    assertEquals(PieceColor.WHITE, s.inCheckColor)
    assertEquals(listOf("f3", "e5", "g4", "Qh4#"), s.moveHistory.map { it.san })
  }

  @Test
  fun enPassant_capturesOpponentPawn() {
    var s = ChessEngine.initialSnapshot()
    s = playAlgebraic(s, "e2", "e4")
    s = playAlgebraic(s, "a7", "a6")
    s = playAlgebraic(s, "e4", "e5")
    s = playAlgebraic(s, "d7", "d5")
    s = playAlgebraic(s, "e5", "d6")

    val d5Sq = Square.fromAlgebraic("d5")!!
    val d6Sq = Square.fromAlgebraic("d6")!!
    assertNull(s.board[d5Sq.row][d5Sq.col])
    assertEquals(PieceType.PAWN, s.board[d6Sq.row][d6Sq.col]?.type)
    assertEquals(PieceColor.WHITE, s.board[d6Sq.row][d6Sq.col]?.color)
    assertEquals("exd6", s.moveHistory.last().san)
  }

  @Test
  fun castling_kingsideMovesKingAndRook() {
    var s = ChessEngine.initialSnapshot()
    s = playAlgebraic(s, "e2", "e4")
    s = playAlgebraic(s, "e7", "e5")
    s = playAlgebraic(s, "g1", "f3")
    s = playAlgebraic(s, "b8", "c6")
    s = playAlgebraic(s, "f1", "c4")
    s = playAlgebraic(s, "g8", "f6")
    s = playAlgebraic(s, "e1", "g1")

    val g1 = Square.fromAlgebraic("g1")!!
    val f1 = Square.fromAlgebraic("f1")!!
    assertEquals(PieceType.KING, s.board[g1.row][g1.col]?.type)
    assertEquals(PieceType.ROOK, s.board[f1.row][f1.col]?.type)
    assertEquals("O-O", s.moveHistory.last().san)
  }

  @Test
  fun defaultMode_disablesAllAbilitiesAndHoldMenu() {
    val vm = ChessViewModel()
    val snap = vm.uiState.value.multiSnapshot
    assertFalse(snap.arcaneMode)
    assertEquals(0, snap.maxAbilitiesPerTurn)

    // Holding Queen or King in default mode must NOT open ability menu
    vm.onPieceLongHold(BoardCell(7, 3))
    assertNull(vm.uiState.value.abilityMenuCell)
    vm.onPieceLongHold(BoardCell(7, 4))
    assertNull(vm.uiState.value.abilityMenuCell)

    assertFalse(MultiplayerChessEngine.canUseQueenSacrifice(snap, QueenSacrificeOption.KNIGHT))
    assertFalse(MultiplayerChessEngine.canUseQueenRecruit(snap, BoardCell(7, 3)))
    assertFalse(MultiplayerChessEngine.canUseQueenUpgrade(snap, BoardCell(7, 3)))
    assertFalse(MultiplayerChessEngine.canUseRookBarricade(snap, BoardCell(7, 0)))
    assertFalse(MultiplayerChessEngine.canUseSplitChess(snap))
    assertFalse(MultiplayerChessEngine.canUseBombardment(snap))
    assertFalse(MultiplayerChessEngine.canUseQueenClearance(snap, BoardCell(7, 3)))
    assertFalse(MultiplayerChessEngine.canUseQueenSummon(snap, BoardCell(7, 3), ArcaneSummonOption.PAWN))
    assertFalse(MultiplayerChessEngine.canUseQueenReplenish(snap, BoardCell(7, 3)))
  }

  @Test
  fun threePlayerHex_symmetricBoardAndLegalMoves() {
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_3P)
    assertEquals(listOf(PieceColor.BLUE, PieceColor.GREEN, PieceColor.RED), snap.activePlayers)
    assertEquals(PieceColor.BLUE, snap.turn)
    assertEquals(106, snap.board.sumOf { it.size })

    // Each player starts with 1 King, 1 Queen, 2 Rooks, 2 Bishops, 2 Knights, 9 Pawns = 17 pieces
    for (color in snap.activePlayers) {
      val count = snap.board.flatten().count { it?.color == color }
      assertEquals(17, count)
      assertNotNull(MultiplayerChessEngine.findKing(snap.board, color))
      assertNotNull(MultiplayerChessEngine.findQueen(snap.board, color))
    }

    // Blue pawn at (r=4, q=-2) -> row=10, col=4 can advance 1 or 2 steps forward into center
    val bluePawnCell = MultiplayerChessEngine.axialToCell(-2, 4)!!
    val pawnMoves = MultiplayerChessEngine.legalMovesFrom(snap, bluePawnCell)
    assertTrue(pawnMoves.size >= 2)
    val forwardMove = pawnMoves.first()
    snap = MultiplayerChessEngine.applyMove(snap, forwardMove)
    assertEquals(PieceColor.GREEN, snap.turn)

    // Green has legal moves on its turn
    val greenPawnCell =
      snap.board.indices.firstNotNullOf { r ->
        snap.board[r].indices.firstNotNullOfOrNull { c ->
          if (snap.board[r][c] == Piece(PieceColor.GREEN, PieceType.PAWN)) BoardCell(r, c) else null
        }
      }
    assertTrue(MultiplayerChessEngine.legalMovesFrom(snap, greenPawnCell).isNotEmpty())
  }

  @Test
  fun arcaneMode_limitsTo2CastsPerTurn_andReplenishGrantsPlus2Bonus() {
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    assertEquals(2, snap.maxAbilitiesPerTurn)
    assertFalse(MultiplayerChessEngine.canUseQueenSacrifice(snap, QueenSacrificeOption.KNIGHT))
    assertFalse(MultiplayerChessEngine.canUseQueenRecruit(snap, BoardCell(7, 3)))
    assertTrue(MultiplayerChessEngine.canUseSplitChess(snap))
    assertTrue(MultiplayerChessEngine.canUseBombardment(snap))
    val whiteQueen = BoardCell(7, 3)
    val whiteKnight = BoardCell(7, 1)
    assertTrue(MultiplayerChessEngine.canUseQueenClearance(snap, whiteQueen))
    assertTrue(MultiplayerChessEngine.canUseQueenSummon(snap, whiteQueen, ArcaneSummonOption.PAWN))
    assertTrue(MultiplayerChessEngine.canUseQueenReplenish(snap, whiteQueen))

    // 1st cast: Split Chess
    snap = MultiplayerChessEngine.executeSplitChess(snap)!!
    assertEquals(1, snap.abilitiesUsedThisTurn)
    assertFalse(snap.abilityUsedThisTurn)

    // 2nd cast: Replenish targeting White Knight resets Knight cooldowns and grants +2 ability uses
    val replenishTargets = MultiplayerChessEngine.replenishTargets(snap)
    assertTrue(whiteKnight in replenishTargets)
    snap = MultiplayerChessEngine.executeQueenReplenish(snap, whiteQueen, whiteKnight)!!
    assertEquals(2, snap.abilitiesUsedThisTurn)
    assertEquals(2, snap.bonusAbilitiesThisTurn)
    assertEquals(4, snap.maxAbilitiesPerTurn)
    assertFalse(snap.abilityUsedThisTurn)

    // 3rd cast: Bombardment
    snap = MultiplayerChessEngine.executeBombardment(snap, kotlin.random.Random(7))!!
    assertEquals(3, snap.abilitiesUsedThisTurn)
    assertFalse(snap.abilityUsedThisTurn)

    // 4th cast reaches expanded cap (Clearance)
    snap = MultiplayerChessEngine.executeQueenClearance(snap, whiteQueen, kotlin.random.Random(7))!!
    assertEquals(4, snap.abilitiesUsedThisTurn)
    assertTrue(snap.abilityUsedThisTurn)
    assertFalse(MultiplayerChessEngine.canUseQueenSummon(snap, whiteQueen, ArcaneSummonOption.PAWN))
  }

  @Test
  fun arcaneSplitChess_cutsMiddleRowsAndKillsMoversUntilBoardHeals() {
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[5][2] = Piece(PieceColor.WHITE, PieceType.KNIGHT)
    grid[4][4] = Piece(PieceColor.BLACK, PieceType.PAWN)
    grid[2][0] = Piece(PieceColor.BLACK, PieceType.ROOK)

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    var snap =
      base.copy(
        board = grid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = grid.map { it.toList() }),
      )

    snap = MultiplayerChessEngine.executeSplitChess(snap)!!
    assertNull(snap.board[4][4])
    assertEquals(setOf(3, 4), snap.splitHazard?.rows)
    assertEquals(2, snap.splitHazard?.turnsRemaining)
    assertEquals(3, snap.cooldownsAt(BoardCell(7, 4)).splitChessCooldown)

    // White Knight moves into row 3 -> dies to active split hazard
    val knightMove =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(5, 2)).first { it.to == BoardCell(3, 3) }
    snap = MultiplayerChessEngine.applyMove(snap, knightMove)
    assertNull(snap.board[3][3])
    assertEquals(1, snap.splitHazard?.turnsRemaining)

    // Black Rook moves into row 4 -> dies to active split hazard, then hazard clears after 2 turns
    val rookMove =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(2, 0)).first { it.to == BoardCell(4, 0) }
    snap = MultiplayerChessEngine.applyMove(snap, rookMove)
    assertNull(snap.board[4][0])
    assertNull(snap.splitHazard)
  }

  @Test
  fun arcaneBombardment_allowsDodgeAndDetonatesAfterSecondTurn() {
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[6][0] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[1][0] = Piece(PieceColor.BLACK, PieceType.ROOK)
    grid[1][7] = Piece(PieceColor.BLACK, PieceType.KNIGHT)

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    var snap =
      base.copy(
        board = grid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = grid.map { it.toList() }),
      )

    snap = MultiplayerChessEngine.executeBombardment(snap, kotlin.random.Random(3))!!
    assertEquals(1, snap.pendingBombardments.size)
    assertEquals(setOf(BoardCell(1, 0), BoardCell(1, 7)), snap.pendingBombardments.first().targetCells)
    assertEquals(2, snap.pendingBombardments.first().turnsRemaining)

    val whiteMove =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(6, 0)).first { it.to == BoardCell(5, 0) }
    snap = MultiplayerChessEngine.applyMove(snap, whiteMove)
    assertEquals(1, snap.pendingBombardments.firstOrNull()?.turnsRemaining)
    assertNotNull(snap.board[1][0])
    assertNotNull(snap.board[1][7])

    val rookDodge =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(1, 0)).first { it.to == BoardCell(2, 0) }
    snap = MultiplayerChessEngine.applyMove(snap, rookDodge)

    assertTrue(snap.pendingBombardments.isEmpty())
    assertNotNull(snap.lastFireballVfx)
    assertEquals(PieceType.ROOK, snap.board[2][0]?.type)
    assertNull(snap.board[1][7])
  }

  @Test
  fun arcaneQueenClearance_skipsImmunePiecesAndReturnsQueenToOrigin() {
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[7][3] = Piece(PieceColor.WHITE, PieceType.QUEEN)
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[0][3] = Piece(PieceColor.BLACK, PieceType.QUEEN)
    grid[0][2] = Piece(PieceColor.BLACK, PieceType.BISHOP)
    grid[0][5] = Piece(PieceColor.BLACK, PieceType.ENHANCED_BISHOP)
    grid[1][0] = Piece(PieceColor.BLACK, PieceType.PAWN)
    grid[1][1] = Piece(PieceColor.BLACK, PieceType.ROOK)
    grid[1][2] = Piece(PieceColor.BLACK, PieceType.KNIGHT)

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    val snap =
      base.copy(
        board = grid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = grid.map { it.toList() }),
      )

    val targets = MultiplayerChessEngine.clearanceTargets(snap)
    assertEquals(
      setOf(BoardCell(1, 0), BoardCell(1, 1), BoardCell(1, 2)),
      targets.toSet(),
    )

    val queenOrigin = BoardCell(7, 3)
    val after = MultiplayerChessEngine.executeQueenClearance(snap, queenOrigin, kotlin.random.Random(10))!!
    // Queen returns back to her original spot after dash!
    assertEquals(Piece(PieceColor.WHITE, PieceType.QUEEN), after.board[7][3])
    val vfx = after.lastClearanceVfx
    assertNotNull(vfx)
    assertEquals(queenOrigin, vfx!!.path.first())
    assertEquals(queenOrigin, vfx.path.last())
    assertTrue(vfx.path.size in 3..5) // Origin + 1..3 victims + Origin
    // Victims were cleared cleanly
    val killedSpots = vfx.path.subList(1, vfx.path.size - 1)
    killedSpots.forEach { spot -> assertNull(after.board[spot.row][spot.col]) }
    // Immune Black pieces untouched
    assertEquals(PieceType.QUEEN, after.board[0][3]?.type)
    assertEquals(PieceType.BISHOP, after.board[0][2]?.type)
    assertEquals(PieceType.ENHANCED_BISHOP, after.board[0][5]?.type)
    assertEquals(3, after.cooldownsAt(BoardCell(7, 3)).clearanceCooldown)
  }

  @Test
  fun arcaneQueenSummon_andReplenish_workViaViewModel() {
    val vm = ChessViewModel()
    vm.startNewGame(gameMode = GameMode.DUEL_2P, arcaneMode = true)
    val queenCell = BoardCell(7, 3)

    // 1s hold opens Queen Arcane menu -> open Summon sub-menu -> pick Pawn (3 places, CD: 3)
    vm.onPieceLongHold(queenCell)
    assertEquals(queenCell, vm.uiState.value.abilityMenuCell)
    vm.openSummonSubMenu()
    vm.selectSummonOption(ArcaneSummonOption.PAWN)
    assertTrue(vm.uiState.value.pendingTargeting is PendingTargeting.ArcaneSummonCells)

    vm.onCellTap(BoardCell(5, 0))
    vm.onCellTap(BoardCell(5, 1))
    vm.onCellTap(BoardCell(5, 2))

    var snap = vm.uiState.value.multiSnapshot
    assertNull(vm.uiState.value.pendingTargeting)
    assertEquals(Piece(PieceColor.WHITE, PieceType.PAWN), snap.board[5][0])
    assertEquals(Piece(PieceColor.WHITE, PieceType.PAWN), snap.board[5][1])
    assertEquals(Piece(PieceColor.WHITE, PieceType.PAWN), snap.board[5][2])
    assertEquals(3, snap.cooldownsAt(queenCell).summonPawnCooldown)

    // Cast King Split Chess (sets splitChessCooldown = 3 on King at (7,4)) - 2nd cast of turn 1
    vm.onPieceLongHold(BoardCell(7, 4))
    vm.castSplitChess()
    assertEquals(3, vm.uiState.value.multiSnapshot.cooldownsAt(BoardCell(7, 4)).splitChessCooldown)
    assertTrue(vm.uiState.value.multiSnapshot.abilityUsedThisTurn)

    // Advance 1 full round avoiding Split Chess hazard rows (3 & 4): White h2->h3, Black h7->h6
    vm.onCellTap(BoardCell(6, 7))
    vm.onCellTap(BoardCell(5, 7))
    vm.onCellTap(BoardCell(1, 7))
    vm.onCellTap(BoardCell(2, 7))
    // Cast-turn skip preserves Split CD = 3 until the next White move
    assertEquals(3, vm.uiState.value.multiSnapshot.cooldownsAt(BoardCell(7, 4)).splitChessCooldown)

    // Use Queen Replenish targeting King -> resets King's Split Chess CD to 0, sets replenishCooldown = 6 on Queen, adds +2 uses
    vm.onPieceLongHold(queenCell)
    vm.startQueenReplenish()
    assertTrue(vm.uiState.value.pendingTargeting is PendingTargeting.ArcaneReplenishTarget)
    vm.onCellTap(BoardCell(7, 4))

    snap = vm.uiState.value.multiSnapshot
    assertEquals(0, snap.cooldownsAt(BoardCell(7, 4)).splitChessCooldown)
    assertEquals(6, snap.cooldownsAt(queenCell).replenishCooldown)
    assertEquals(4, snap.maxAbilitiesPerTurn)
  }

  @Test
  fun arcaneTurn5Regen_neverDuplicatesAlivePieces_andStopsIfKingDead() {
    // 1. Move alive Knights and Pawns away from starting squares WITHOUT killing any pieces ->
    // Turn 5 must NOT spawn duplicate pieces on those empty starting squares!
    var noKillSnap = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    val openingMoves = listOf(
      BoardCell(6, 4) to BoardCell(4, 4),
      BoardCell(1, 4) to BoardCell(3, 4),
      BoardCell(7, 6) to BoardCell(5, 5),
      BoardCell(0, 6) to BoardCell(2, 5),
      BoardCell(6, 3) to BoardCell(4, 3),
    )
    for ((from, to) in openingMoves) {
      val m = MultiplayerChessEngine.legalMovesFrom(noKillSnap, from).first { it.to == to }
      noKillSnap = MultiplayerChessEngine.applyMove(noKillSnap, m)
    }
    assertEquals(5, noKillSnap.turnCount)
    // White still had 2 Knights & 8 Pawns alive -> ZERO duplicates should have spawned on starting spots!
    assertNull(noKillSnap.board[7][6])
    assertNull(noKillSnap.board[6][4])
    assertNull(noKillSnap.board[6][3])
    assertEquals(2, noKillSnap.board.flatten().count { it == Piece(PieceColor.WHITE, PieceType.KNIGHT) })
    assertEquals(8, noKillSnap.board.flatten().count { it == Piece(PieceColor.WHITE, PieceType.PAWN) })

    // 2. When 4 White Pawns are actually killed/removed, Turn 5 regenerates 2-3 dead pawns on original spots
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    val mod = snap.board.map { it.toMutableList() }.toMutableList()
    for (c in 0..3) mod[6][c] = null
    snap =
      snap.copy(
        board = mod.map { it.toList() },
        snapshot2P = snap.snapshot2P?.copy(board = mod.map { it.toList() }),
      )

    val moves = listOf(
      BoardCell(6, 4) to BoardCell(4, 4),
      BoardCell(1, 4) to BoardCell(3, 4),
      BoardCell(6, 5) to BoardCell(4, 5),
      BoardCell(1, 5) to BoardCell(3, 5),
      BoardCell(6, 6) to BoardCell(4, 6),
    )
    for ((from, to) in moves) {
      val m = MultiplayerChessEngine.legalMovesFrom(snap, from).first { it.to == to }
      snap = MultiplayerChessEngine.applyMove(snap, m)
    }
    assertEquals(5, snap.turnCount)
    // 4 White pawns were killed (4 alive before turn 5); 2-3 dead pawns regenerate on empty original spots
    val totalWhitePawnsAfter = snap.board.flatten().count { it == Piece(PieceColor.WHITE, PieceType.PAWN) }
    val spawnedPawns = totalWhitePawnsAfter - 4
    assertTrue("Expected 2 or 3 dead pawns regenerated, got $spawnedPawns", spawnedPawns in 2..3)
    assertTrue(totalWhitePawnsAfter <= 8)

    // 3. Verify if a player's King is dead in 3P Hex, turn-5 regen skips that player
    var hex = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_3P, arcaneMode = true)
    val hexGrid = hex.board.map { it.toMutableList() }.toMutableList()
    val redKing = MultiplayerChessEngine.findKing(hex.board, PieceColor.RED)!!
    hexGrid[redKing.row][redKing.col] = null
    val redPawn =
      hex.board.indices.firstNotNullOf { r ->
        hex.board[r].indices.firstNotNullOfOrNull { c ->
          val p = hex.board[r][c]
          if (p == Piece(PieceColor.RED, PieceType.PAWN)) BoardCell(r, c) else null
        }
      }
    hexGrid[redPawn.row][redPawn.col] = null
    hex = hex.copy(board = hexGrid.map { it.toList() }, turnCount = 4)

    val bluePawn = MultiplayerChessEngine.axialToCell(-2, 4)!!
    val blueMove = MultiplayerChessEngine.legalMovesFrom(hex, bluePawn).first()
    val afterTurn5 = MultiplayerChessEngine.applyMove(hex, blueMove)
    assertEquals(5, afterTurn5.turnCount)
    assertNull(afterTurn5.board[redPawn.row][redPawn.col])
  }

  @Test
  fun arcaneKingRewrite_revivesDeadPawnsAndRewindsMovedPawns_withCd2() {
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    // Play 1. e4 d5 2. exd5 e6 -> Black captures nothing yet, White captures Black d5 pawn
    val e2e4 = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(6, 4)).first { it.to == BoardCell(4, 4) }
    snap = MultiplayerChessEngine.applyMove(snap, e2e4)
    val d7d5 = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(1, 3)).first { it.to == BoardCell(3, 3) }
    snap = MultiplayerChessEngine.applyMove(snap, d7d5)
    val exd5 = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(4, 4)).first { it.to == BoardCell(3, 3) }
    snap = MultiplayerChessEngine.applyMove(snap, exd5)

    // Now it's Black's turn and Black's d5 pawn is dead (recorded at (3,3))
    assertTrue(MultiplayerChessEngine.canUseKingRewrite(snap))
    snap = MultiplayerChessEngine.executeKingRewrite(snap)!!
    // Black's captured pawn revives on its last spot (or prevCell / adjacent if occupied); here (3,3) is occupied by White, so revives at prevCell (1,3)
    val revivedCell = BoardCell(1, 3)
    assertEquals(Piece(PieceColor.BLACK, PieceType.PAWN), snap.board[revivedCell.row][revivedCell.col])
    assertTrue(snap.cellMeta[revivedCell]?.isRewritten == true)
    assertEquals(2, snap.cooldownsAt(BoardCell(0, 4)).kingRewriteCooldown)

    // Manual move clears isRewritten flag on that pawn
    val manualMove = MultiplayerChessEngine.legalMovesFrom(snap, revivedCell).first()
    snap = MultiplayerChessEngine.applyMove(snap, manualMove)
    assertFalse(snap.cellMeta[manualMove.to]?.isRewritten == true)

    // On White's turn with no dead White pawns, Rewrite rewinds White's moved pawn (3,3) back to prevSpot (4,4)
    assertTrue(MultiplayerChessEngine.canUseKingRewrite(snap))
    snap = MultiplayerChessEngine.executeKingRewrite(snap)!!
    assertNull(snap.board[3][3])
    assertEquals(Piece(PieceColor.WHITE, PieceType.PAWN), snap.board[4][4])
    assertTrue(snap.cellMeta[BoardCell(4, 4)]?.isRewritten == true)
    assertEquals(2, snap.cooldownsAt(BoardCell(7, 4)).kingRewriteCooldown)
  }

  @Test
  fun arcaneBishopAbilities_snipeSwitchAndStraightRailgun() {
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[7][3] = Piece(PieceColor.WHITE, PieceType.QUEEN)
    grid[7][2] = Piece(PieceColor.WHITE, PieceType.BISHOP)
    grid[5][2] = Piece(PieceColor.WHITE, PieceType.PAWN) // Friendly in front of Bishop at (7,2)!
    grid[2][2] = Piece(PieceColor.BLACK, PieceType.ROOK) // Enemy in front of Bishop at (7,2)
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[0][3] = Piece(PieceColor.BLACK, PieceType.QUEEN)
    grid[1][6] = Piece(PieceColor.BLACK, PieceType.KNIGHT)
    grid[1][7] = Piece(PieceColor.BLACK, PieceType.PAWN)

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    var snap =
      base.copy(
        board = grid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = grid.map { it.toList() }),
      )

    // 1. Snipe excludes King and Queen, picks 2 enemies, insta-kills with VFX, CD: 3
    val snipeTargets = MultiplayerChessEngine.snipeCandidateTargets(snap)
    assertFalse(BoardCell(0, 4) in snipeTargets)
    assertFalse(BoardCell(0, 3) in snipeTargets)
    assertTrue(BoardCell(1, 6) in snipeTargets)
    assertTrue(BoardCell(1, 7) in snipeTargets)

    snap =
      MultiplayerChessEngine.executeBishopSnipe(
        snap,
        BoardCell(7, 2),
        listOf(BoardCell(1, 6), BoardCell(1, 7)),
      )!!
    assertNull(snap.board[1][6])
    assertNull(snap.board[1][7])
    assertNotNull(snap.lastSnipeVfx)
    assertEquals(3, snap.cooldownsAt(BoardCell(7, 2)).bishopSnipeCooldown)

    // 2. Straight railgun fires forward from (7,2) and destroys both friendly pawn (5,2) and enemy rook (2,2), CD: 4
    assertTrue(MultiplayerChessEngine.canUseBishopStraight(snap, BoardCell(7, 2)))
    snap = MultiplayerChessEngine.executeBishopStraight(snap, BoardCell(7, 2))!!
    assertNull(snap.board[5][2])
    assertNull(snap.board[2][2])
    assertNotNull(snap.lastRailgunVfx)
    assertEquals(4, snap.cooldownsAt(BoardCell(7, 2)).bishopStraightCooldown)

    // Advance 1 round so White refreshes 2-ability limit before Switch + Replenish
    val wPass = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(7, 4)).first { it.to == BoardCell(7, 5) }
    snap = MultiplayerChessEngine.applyMove(snap, wPass)
    val bPass = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(0, 4)).first { it.to == BoardCell(0, 5) }
    snap = MultiplayerChessEngine.applyMove(snap, bPass)

    // 3. Switch moves Bishop 1 orthogonal step to change square color, CD: 3
    val switchTargets = MultiplayerChessEngine.bishopSwitchTargets(snap, BoardCell(7, 2))
    assertTrue(BoardCell(6, 2) in switchTargets)
    snap = MultiplayerChessEngine.executeBishopSwitch(snap, BoardCell(7, 2), BoardCell(6, 2))!!
    assertEquals(Piece(PieceColor.WHITE, PieceType.BISHOP), snap.board[6][2])
    assertNull(snap.board[7][2])
    assertEquals(3, snap.cooldownsAt(BoardCell(6, 2)).bishopSwitchCooldown)

    // Queen Replenish targeting Bishop at (6,2) resets all 3 Bishop cooldowns to 0
    snap = MultiplayerChessEngine.executeQueenReplenish(snap, BoardCell(7, 3), BoardCell(6, 2))!!
    val cd = snap.cooldownsAt(BoardCell(6, 2))
    assertEquals(0, cd.bishopSnipeCooldown)
    assertEquals(0, cd.bishopSwitchCooldown)
    assertEquals(0, cd.bishopStraightCooldown)
    assertEquals(6, snap.cooldownsAt(BoardCell(7, 3)).replenishCooldown)
  }

  @Test
  fun arcaneRookAbilities_fortitudeHalfLineAndTeleport() {
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[7][0] = Piece(PieceColor.WHITE, PieceType.ROOK)
    grid[5][4] = Piece(PieceColor.WHITE, PieceType.QUEEN)
    grid[6][1] = Piece(PieceColor.WHITE, PieceType.KNIGHT)
    grid[6][5] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[1][2] = Piece(PieceColor.BLACK, PieceType.ROOK)
    grid[2][3] = Piece(PieceColor.BLACK, PieceType.BISHOP)

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    var snap =
      base.copy(
        board = grid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = grid.map { it.toList() }),
      )

    // 1. Fortitude protects 2 friendly pieces with second life, CD: 5
    snap =
      MultiplayerChessEngine.executeRookFortitude(
        snap,
        BoardCell(7, 0),
        listOf(BoardCell(5, 4), BoardCell(6, 5)),
      )!!
    assertTrue(snap.cellMeta[BoardCell(5, 4)]?.secondLife == true)
    assertTrue(snap.cellMeta[BoardCell(6, 5)]?.secondLife == true)
    assertEquals(5, snap.cooldownsAt(BoardCell(7, 0)).fortitudeCooldown)

    // Split Chess hits row 3 & 4 (not 5), while Snipe/Capture against secondLife consumes shield without killing
    // Check Teleport moves Rook from (7,0) to (5,2) and preserves existing Fortitude CD on the moved Rook
    snap = MultiplayerChessEngine.executeRookTeleport(snap, BoardCell(7, 0), BoardCell(5, 2))!!
    assertEquals(Piece(PieceColor.WHITE, PieceType.ROOK), snap.board[5][2])
    assertNull(snap.board[7][0])
    assertEquals(4, snap.cooldownsAt(BoardCell(5, 2)).rookTeleportCooldown)
    assertEquals(5, snap.cooldownsAt(BoardCell(5, 2)).fortitudeCooldown)

    // Advance 1 round before Half so Rook can use a 3rd ability (Fortitude CD ticks 5 -> 4)
    val wKingMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(7, 4)).first { it.to == BoardCell(7, 3) }
    snap = MultiplayerChessEngine.applyMove(snap, wKingMove)
    val bKingMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(0, 4)).first { it.to == BoardCell(0, 3) }
    snap = MultiplayerChessEngine.applyMove(snap, bKingMove)

    // Half places thin line between rank 5 & 4 (rows 3 and 4) on max 2 columns (col 2 & col 3)
    snap =
      MultiplayerChessEngine.executeRookHalf(
        snap,
        BoardCell(5, 2),
        listOf(BoardCell(3, 2), BoardCell(4, 3)),
      )!!
    assertEquals(setOf(2, 3), snap.halfBarrierCols)
    assertEquals(3, snap.cooldownsAt(BoardCell(5, 2)).halfLineCooldown)

    // White Rook at (5,2) cannot cross row 4 -> row 3 along col 2, so legal moves in col 2 stop at row 4
    val rookMoves = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(5, 2))
    assertTrue(rookMoves.any { it.to == BoardCell(4, 2) })
    assertFalse(rookMoves.any { it.to == BoardCell(3, 2) })
    assertFalse(rookMoves.any { it.to == BoardCell(1, 2) })

    // Move White Queen from (5,4) to (5,5) to pass turn to Black, then Black Snipe on White Pawn with secondLife survives!
    val passMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(5, 4)).first { it.to == BoardCell(5, 5) }
    snap = MultiplayerChessEngine.applyMove(snap, passMove)
    assertEquals(PieceColor.BLACK, snap.turn)

    snap =
      MultiplayerChessEngine.executeBishopSnipe(
        snap,
        BoardCell(2, 3),
        listOf(BoardCell(6, 5), BoardCell(6, 1)),
      )!!
    // White Pawn at (6,5) had secondLife -> survives Snipe, shield consumed! White Knight at (6,1) had no shield -> killed!
    assertEquals(Piece(PieceColor.WHITE, PieceType.PAWN), snap.board[6][5])
    assertFalse(snap.cellMeta[BoardCell(6, 5)]?.secondLife == true)
    assertNull(snap.board[6][1])
  }

  @Test
  fun perPieceCooldowns_areIndependentAcrossSamePieceTypes_andMoveWithPieces() {
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[7][0] = Piece(PieceColor.WHITE, PieceType.ROOK)
    grid[7][7] = Piece(PieceColor.WHITE, PieceType.ROOK)
    grid[7][2] = Piece(PieceColor.WHITE, PieceType.BISHOP)
    grid[7][5] = Piece(PieceColor.WHITE, PieceType.BISHOP)
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[2][0] = Piece(PieceColor.BLACK, PieceType.PAWN)
    grid[2][1] = Piece(PieceColor.BLACK, PieceType.PAWN)
    grid[2][6] = Piece(PieceColor.BLACK, PieceType.KNIGHT)
    grid[2][7] = Piece(PieceColor.BLACK, PieceType.ROOK)

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    var snap =
      base.copy(
        board = grid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = grid.map { it.toList() }),
      )

    // 1. Rook A (7,0) teleports to (5,0); Rook B (7,7) remains ready and can teleport to (5,7)
    snap = MultiplayerChessEngine.executeRookTeleport(snap, BoardCell(7, 0), BoardCell(5, 0))!!
    assertEquals(4, snap.cooldownsAt(BoardCell(5, 0)).rookTeleportCooldown)
    assertEquals(0, snap.cooldownsAt(BoardCell(7, 7)).rookTeleportCooldown)
    assertFalse(MultiplayerChessEngine.canUseRookTeleport(snap, BoardCell(5, 0)))
    assertTrue(MultiplayerChessEngine.canUseRookTeleport(snap, BoardCell(7, 7)))

    snap = MultiplayerChessEngine.executeRookTeleport(snap, BoardCell(7, 7), BoardCell(5, 7))!!
    assertEquals(4, snap.cooldownsAt(BoardCell(5, 7)).rookTeleportCooldown)

    // Reset turn ability counter in this fixture to test independent Bishop cooldowns before any move ticks
    snap = snap.copy(abilitiesUsedThisTurn = 0)

    // 2. Bishop A (7,2) casts Snipe; Bishop B (7,5) remains at 0 CD and can also cast Snipe
    snap =
      MultiplayerChessEngine.executeBishopSnipe(
        snap,
        BoardCell(7, 2),
        listOf(BoardCell(2, 0), BoardCell(2, 1)),
      )!!
    assertEquals(3, snap.cooldownsAt(BoardCell(7, 2)).bishopSnipeCooldown)
    assertFalse(MultiplayerChessEngine.canUseBishopSnipe(snap, BoardCell(7, 2)))
    assertEquals(0, snap.cooldownsAt(BoardCell(7, 5)).bishopSnipeCooldown)
    assertTrue(MultiplayerChessEngine.canUseBishopSnipe(snap, BoardCell(7, 5)))

    snap =
      MultiplayerChessEngine.executeBishopSnipe(
        snap,
        BoardCell(7, 5),
        listOf(BoardCell(2, 6), BoardCell(2, 7)),
      )!!
    assertEquals(3, snap.cooldownsAt(BoardCell(7, 5)).bishopSnipeCooldown)

    // 3. Moving Rook A normally carries its cooldown to destination and does NOT tick on the turn it was cast
    val rookAMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(5, 0)).first { it.to == BoardCell(4, 0) }
    snap = MultiplayerChessEngine.applyMove(snap, rookAMove)
    assertEquals(4, snap.cooldownsAt(BoardCell(4, 0)).rookTeleportCooldown)
    assertEquals(0, snap.cooldownsAt(BoardCell(5, 0)).rookTeleportCooldown)
    // Rook B and both Bishops still didn't tick yet because they cast this turn
    assertEquals(4, snap.cooldownsAt(BoardCell(5, 7)).rookTeleportCooldown)
    assertEquals(3, snap.cooldownsAt(BoardCell(7, 2)).bishopSnipeCooldown)
    assertEquals(3, snap.cooldownsAt(BoardCell(7, 5)).bishopSnipeCooldown)

    // 4. Black moves -> White's cooldowns stay unchanged; then White moves -> all White piece cooldowns tick by 1
    val blackKingMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(0, 4)).first { it.to == BoardCell(0, 3) }
    snap = MultiplayerChessEngine.applyMove(snap, blackKingMove)
    assertEquals(4, snap.cooldownsAt(BoardCell(4, 0)).rookTeleportCooldown)

    val whiteKingMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(7, 4)).first { it.to == BoardCell(6, 4) }
    snap = MultiplayerChessEngine.applyMove(snap, whiteKingMove)
    assertEquals(3, snap.cooldownsAt(BoardCell(4, 0)).rookTeleportCooldown)
    assertEquals(3, snap.cooldownsAt(BoardCell(5, 7)).rookTeleportCooldown)
    assertEquals(2, snap.cooldownsAt(BoardCell(7, 2)).bishopSnipeCooldown)
    assertEquals(2, snap.cooldownsAt(BoardCell(7, 5)).bishopSnipeCooldown)

    // 5. Verify 2P castling transfers Rook cooldown from h1 (7,7) to f1 (7,5)
    val castleGrid = List(8) { MutableList<Piece?>(8) { null } }
    castleGrid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    castleGrid[7][7] = Piece(PieceColor.WHITE, PieceType.ROOK)
    castleGrid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    var castleSnap =
      base.copy(
        board = castleGrid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = castleGrid.map { it.toList() }),
      )
    castleSnap =
      MultiplayerChessEngine.executeRookFortitude(
        castleSnap,
        BoardCell(7, 7),
        listOf(BoardCell(7, 4), BoardCell(7, 7)),
      )!!
    assertEquals(5, castleSnap.cooldownsAt(BoardCell(7, 7)).fortitudeCooldown)
    assertTrue(castleSnap.cellMeta[BoardCell(7, 4)]?.secondLife == true)
    assertTrue(castleSnap.cellMeta[BoardCell(7, 7)]?.secondLife == true)
    val castleMove = MultiplayerChessEngine.legalMovesFrom(castleSnap, BoardCell(7, 4)).first { it.to == BoardCell(7, 6) }
    castleSnap = MultiplayerChessEngine.applyMove(castleSnap, castleMove)
    assertEquals(PieceType.ROOK, castleSnap.board[7][5]?.type)
    // Cast on same turn so fortitudeCooldown remains 5 on Rook moved to f1 (7,5)
    assertEquals(5, castleSnap.cooldownsAt(BoardCell(7, 5)).fortitudeCooldown)
    assertTrue(castleSnap.cellMeta[BoardCell(7, 5)]?.secondLife == true)
    assertEquals(0, castleSnap.cooldownsAt(BoardCell(7, 7)).fortitudeCooldown)
  }

  @Test
  fun summonLimitsAndFortitudeKing_enforceBalanceChanges() {
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    val whiteQueen = BoardCell(7, 3)

    // 1. Summon targets must be in player's bottom 3 ranks (rows 5..7) AND within 3 cells of Queen (7,3)
    val targets = MultiplayerChessEngine.summonEmptyTargets(snap, whiteQueen)
    assertTrue(targets.isNotEmpty())
    assertTrue(targets.all { it.row in 5..7 })
    assertTrue(targets.all { maxOf(kotlin.math.abs(it.row - 7), kotlin.math.abs(it.col - 3)) <= 3 })
    assertFalse(BoardCell(4, 3) in targets) // above rank 3
    assertFalse(BoardCell(5, 7) in targets) // 4 cols away from Queen at col 3

    // Reject summoning out of range
    assertNull(
      MultiplayerChessEngine.executeQueenSummon(
        snap,
        whiteQueen,
        ArcaneSummonOption.ROOK,
        listOf(BoardCell(4, 0), BoardCell(4, 1)),
      )
    )

    // 2. Summon is limited to ONCE per turn even though Arcane allows 4 casts per turn
    snap =
      MultiplayerChessEngine.executeQueenSummon(
        snap,
        whiteQueen,
        ArcaneSummonOption.ROOK,
        listOf(BoardCell(5, 0), BoardCell(5, 1)),
      )!!
    assertTrue(snap.summonedThisTurn)
    assertFalse(MultiplayerChessEngine.canUseQueenSummon(snap, whiteQueen, ArcaneSummonOption.PAWN))
    assertFalse(MultiplayerChessEngine.canUseQueenSummon(snap, whiteQueen, ArcaneSummonOption.BISHOP))

    // Advancing turns resets summonedThisTurn
    val whiteMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(6, 4)).first { it.to == BoardCell(4, 4) }
    snap = MultiplayerChessEngine.applyMove(snap, whiteMove)
    assertFalse(snap.summonedThisTurn)
    val blackMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(1, 4)).first { it.to == BoardCell(3, 4) }
    snap = MultiplayerChessEngine.applyMove(snap, blackMove)
    assertFalse(snap.summonedThisTurn)
    assertTrue(MultiplayerChessEngine.canUseQueenSummon(snap, whiteQueen, ArcaneSummonOption.PAWN))

    // 3. Fortitude can now protect the King!
    val kingCell = BoardCell(7, 4)
    val fortTargets = MultiplayerChessEngine.fortitudeCandidateTargets(snap)
    assertTrue(kingCell in fortTargets)
    snap =
      MultiplayerChessEngine.executeRookFortitude(
        snap,
        BoardCell(7, 0),
        listOf(kingCell, BoardCell(5, 0)),
      )!!
    assertTrue(snap.cellMeta[kingCell]?.secondLife == true)
    assertTrue(snap.cellMeta[BoardCell(5, 0)]?.secondLife == true)
  }

  @Test
  fun earlyAccessAndOwnThingsStudio_workEndToEndInViewModel() {
    val vm = ChessViewModel()
    // Hidden behind Early Access by default
    assertFalse(vm.uiState.value.earlyAccessEnabled)
    vm.openOwnThingsStudio()
    assertFalse(vm.uiState.value.showOwnThingsStudio)

    // Unlock Early Access in Settings
    vm.setEarlyAccessEnabled(true)
    assertTrue(vm.uiState.value.earlyAccessEnabled)
    vm.openOwnThingsStudio()
    assertTrue(vm.uiState.value.showOwnThingsStudio)

    // Build Piece with separate parts & export
    val parts =
      listOf(
        CustomPiecePart(
          name = "Base",
          tool = BuilderTool.STRAIGHT,
          points = listOf(NormalizedPoint(30f, 80f), NormalizedPoint(50f, 80f), NormalizedPoint(40f, 40f)),
        ),
        CustomPiecePart(
          name = "Crown",
          tool = BuilderTool.CIRCLE,
          points = listOf(NormalizedPoint(50f, 25f), NormalizedPoint(60f, 25f)),
        ),
      )
    vm.updateDraftParts(parts)
    vm.exportCustomModel("Paladin")
    assertEquals(StudioTab.MY_MODELS, vm.uiState.value.studioTab)
    assertEquals(1, vm.uiState.value.customModels.size)
    val model = vm.uiState.value.customModels.first()
    assertEquals("Paladin", model.name)
    assertEquals(2, model.parts.size)

    // Redesign loads back into Build Piece draft and updates cleanly
    vm.redesignCustomModel(model)
    assertEquals(StudioTab.BUILD_PIECE, vm.uiState.value.studioTab)
    assertEquals(model.id, vm.uiState.value.editingModelId)
    vm.exportCustomModel("Royal Paladin")
    assertEquals(1, vm.uiState.value.customModels.size)
    assertEquals("Royal Paladin", vm.uiState.value.customModels.first().name)

    // Save 4 abilities -> assign to model enforces max 3 skills
    repeat(4) { idx ->
      vm.saveCustomAbility(
        CustomAbility(
          id = "ab_$idx",
          name = "Skill $idx",
          isSelect = idx % 2 == 0,
          targetQueenOrKing = idx == 0,
          isRandom = idx % 2 == 1,
          iFrames = true,
          impactFrames = true,
        )
      )
    }
    assertEquals(4, vm.uiState.value.ownedAbilities.size)

    vm.updateModelFunctionality(
      modelId = model.id,
      movement = CustomMovementProfile(slideDiagonal = true, knightLeaps = true, maxSlideSteps = 4),
      assignedAbilityIds = listOf("ab_0", "ab_1", "ab_2", "ab_3"),
    )
    val updatedModel = vm.uiState.value.customModels.first()
    assertEquals(3, updatedModel.assignedAbilityIds.size)
    assertTrue(updatedModel.movement.slideDiagonal)
    assertTrue(updatedModel.movement.knightLeaps)

    // Delete model removes it cleanly
    vm.deleteCustomModel(model.id)
    assertTrue(vm.uiState.value.customModels.isEmpty())
  }

  @Test
  fun pieceBuilderOpenDefaults_andNewSkillEffectFrameRules_enforcedProperly() {
    // 1. CustomPiecePart starts open (closed = false, filled = false) and supports custom 9-color ARGB
    val part = CustomPiecePart(name = "Crown", customColorArgb = AbilityAccentHue.CRIMSON.argb, filled = true)
    assertFalse(part.closed)
    assertTrue(part.filled)
    assertEquals(AbilityAccentHue.CRIMSON.argb, part.customColorArgb)
    assertEquals(9, AbilityAccentHue.entries.size)

    // 2. Demo grid with 16 stationary Black pieces + 1 White Pawn at (4,4) + 1 White Rook ally at (6,4)
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    val back = listOf(PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.QUEEN, PieceType.KING, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK)
    for (c in 0..7) {
      grid[0][c] = Piece(PieceColor.BLACK, back[c])
      grid[1][c] = Piece(PieceColor.BLACK, PieceType.PAWN)
    }
    val caster = BoardCell(4, 4)
    grid[caster.row][caster.col] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[6][4] = Piece(PieceColor.WHITE, PieceType.ROOK)
    val board = grid.map { it.toList() }

    // 3. Random condition disables manual selection and excludes Q & K
    val randomAb =
      CustomAbility(
        name = "Arcane Burst",
        condition = AbilityCondition.RANDOM,
        isRandom = true,
        isSelect = false,
        timelineClips =
          listOf(
            TimelineClip(category = TimelineCategory.FRAME_EFFECT, frameKind = FrameEffectKind.IMPACT_FRAME, startMs = 0, durationMs = 200),
            TimelineClip(
              category = TimelineCategory.EFFECT,
              effectKind = TimelineEffectKind.POP,
              startMs = 150,
              durationMs = 350,
              multiple = 3,
              accentHue = AbilityAccentHue.GOLD,
            ),
            TimelineClip(category = TimelineCategory.SKILL, skillKind = TimelineSkillKind.ELIMINATION, startMs = 250, durationMs = 300, targetCount = 2),
          ),
      )
    assertTrue(AbilityTargetingRules.manualTargetPool(randomAb, board, caster).isEmpty())
    val randTargets = AbilityTargetingRules.randomCandidateTargets(randomAb, board)
    assertFalse(BoardCell(0, 3) in randTargets) // Black Queen excluded
    assertFalse(BoardCell(0, 4) in randTargets) // Black King excluded
    assertEquals(14, randTargets.size) // Remaining 14 Black dummies

    // 4. Elimination: configurable targetCount and excludes Q & K
    val elimAb = randomAb.copy(condition = AbilityCondition.TARGET, isRandom = false, isSelect = true)
    val elimTargets = AbilityTargetingRules.manualTargetPool(elimAb, board, caster)
    assertFalse(BoardCell(0, 3) in elimTargets)
    assertFalse(BoardCell(0, 4) in elimTargets)
    assertEquals(14, elimTargets.size)
    assertEquals(2, AbilityTargetingRules.requiredTargetCount(elimAb, elimTargets.size))

    // 5. Swap: Target/Ally true -> only allies; Target/Ally false -> only enemies (excluding King)
    val swapAllyAb =
      CustomAbility(
        name = "Ally Swap",
        condition = AbilityCondition.TARGET,
        isRandom = false,
        isSelect = true,
        timelineClips =
          listOf(
            TimelineClip(category = TimelineCategory.SKILL, skillKind = TimelineSkillKind.SWAP, startMs = 0, durationMs = 300, targetAlly = true),
          ),
      )
    val allySwapTargets = AbilityTargetingRules.manualTargetPool(swapAllyAb, board, caster)
    assertEquals(setOf(BoardCell(6, 4)), allySwapTargets)

    val swapEnemyAb =
      CustomAbility(
        name = "Enemy Swap",
        condition = AbilityCondition.TARGET,
        isRandom = false,
        isSelect = true,
        timelineClips =
          listOf(
            TimelineClip(category = TimelineCategory.SKILL, skillKind = TimelineSkillKind.SWAP, startMs = 0, durationMs = 300, targetAlly = false),
          ),
      )
    val enemySwapTargets = AbilityTargetingRules.manualTargetPool(swapEnemyAb, board, caster)
    assertFalse(BoardCell(6, 4) in enemySwapTargets)
    assertFalse(BoardCell(0, 4) in enemySwapTargets) // King excluded
    assertTrue(BoardCell(1, 0) in enemySwapTargets)

    // 6. Teleport: debuffed range <= 2 Chebyshev on empty squares
    val tpAb =
      CustomAbility(
        name = "Short Warp",
        condition = AbilityCondition.TARGET,
        isRandom = false,
        isSelect = true,
        timelineClips =
          listOf(
            TimelineClip(category = TimelineCategory.SKILL, skillKind = TimelineSkillKind.TELEPORT, startMs = 0, durationMs = 300),
          ),
      )
    val tpTargets = AbilityTargetingRules.manualTargetPool(tpAb, board, caster)
    assertTrue(BoardCell(2, 4) in tpTargets) // distance 2 allowed
    assertFalse(BoardCell(7, 7) in tpTargets) // distance 3 excluded by Teleport debuff
    assertFalse(BoardCell(4, 0) in tpTargets) // distance 4 excluded
  }

  @Test
  fun arcaneHalfBarrier_blocksBishopStraightRailgun_andSequentialTimelineComboWorks() {
    // 1. Half barrier in col 2 (between row 4 and row 3) blocks White Bishop at (7,2) Straight railgun
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[7][2] = Piece(PieceColor.WHITE, PieceType.BISHOP)
    grid[5][2] = Piece(PieceColor.WHITE, PieceType.PAWN) // Before seam -> still hit
    grid[2][2] = Piece(PieceColor.BLACK, PieceType.ROOK) // Past seam (row 3..4) -> protected by Half!
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    var snap =
      base.copy(
        board = grid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = grid.map { it.toList() }),
        halfBarrierCols = setOf(2),
      )

    val ray = MultiplayerChessEngine.bishopStraightRay(snap, BoardCell(7, 2))
    assertEquals(listOf(BoardCell(6, 2), BoardCell(5, 2), BoardCell(4, 2)), ray)
    snap = MultiplayerChessEngine.executeBishopStraight(snap, BoardCell(7, 2))!!
    assertNull(snap.board[5][2])
    assertEquals(Piece(PieceColor.BLACK, PieceType.ROOK), snap.board[2][2])

    // 2. Verify Beam speed/multiple, Pop multiple, Impact Frame default BLACK, Invert, and sequential multi-skill execution!
    val beamClip =
      TimelineClip(
        category = TimelineCategory.EFFECT,
        laneIndex = 1,
        effectKind = TimelineEffectKind.BEAM,
        speed = 80,
        multiple = 3,
      )
    assertEquals(80, beamClip.speed)
    assertEquals(3, beamClip.multiple)

    val impactClip = TimelineClip(category = TimelineCategory.FRAME_EFFECT, frameKind = FrameEffectKind.IMPACT_FRAME)
    assertEquals(AbilityAccentHue.BLACK, impactClip.accentHue)
    val invertClip = TimelineClip(category = TimelineCategory.FRAME_EFFECT, frameKind = FrameEffectKind.INVERT)
    assertEquals("Invert", invertClip.title)

    // Sequential multi-skill timeline: Elimination (at 0ms) followed by Teleport (at 250ms)
    val comboAbility =
      CustomAbility(
        id = "combo_ab",
        name = "ExecWarp",
        cooldown = 2,
        timelineClips =
          listOf(
            impactClip,
            beamClip,
            invertClip,
            TimelineClip(category = TimelineCategory.SKILL, skillKind = TimelineSkillKind.ELIMINATION, startMs = 0, durationMs = 200, targetCount = 1),
            TimelineClip(category = TimelineCategory.SKILL, skillKind = TimelineSkillKind.TELEPORT, startMs = 250, durationMs = 200),
          ),
      )
    val comboGrid = List(8) { MutableList<Piece?>(8) { null } }
    comboGrid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    comboGrid[5][4] = Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = "m1")
    comboGrid[3][4] = Piece(PieceColor.BLACK, PieceType.ROOK) // Distance 2 from caster!
    comboGrid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    val comboSnap =
      base.copy(
        board = comboGrid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = comboGrid.map { it.toList() }),
      )
    val afterCombo =
      MultiplayerChessEngine.executeCustomPieceAbility(
        state = comboSnap,
        pieceCell = BoardCell(5, 4),
        ability = comboAbility,
        pickedTargets = listOf(BoardCell(3, 4)),
      )!!
    // Selection eliminated (3,4), AND following Teleport skill initiated to (3,4) since it's now empty & within range <= 3!
    assertNull(afterCombo.board[5][4])
    assertEquals(Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = "m1"), afterCombo.board[3][4])
  }

  @Test
  fun customGameMode_allowsSlotRemoveMirrorXDragRecolor_andCustomMovementAndAbilities() {
    val vm = ChessViewModel()
    vm.setEarlyAccessEnabled(true)

    // Create a custom model with Diagonal/Knight movement + 1 custom Elimination skill
    val ab =
      CustomAbility(
        id = "ab_snipe",
        name = "CustomStrike",
        cooldown = 2,
        condition = AbilityCondition.TARGET,
        isRandom = false,
        isSelect = true,
        timelineClips =
          listOf(
            TimelineClip(
              category = TimelineCategory.SKILL,
              skillKind = TimelineSkillKind.ELIMINATION,
              startMs = 0,
              durationMs = 300,
            )
          ),
      )
    vm.saveCustomAbility(ab)

    vm.updateDraftParts(
      listOf(
        CustomPiecePart(
          name = "Body",
          tool = BuilderTool.CIRCLE,
          points = listOf(NormalizedPoint(50f, 50f), NormalizedPoint(68f, 50f)),
        )
      )
    )
    vm.exportCustomModel("Valkyrie")
    val modelId = vm.uiState.value.customModels.first().id
    vm.updateModelFunctionality(
      modelId = modelId,
      movement = CustomMovementProfile(slideDiagonal = true, knightLeaps = true, maxSlideSteps = 4),
      assignedAbilityIds = listOf("ab_snipe"),
    )
    val valkyrieModel = vm.uiState.value.customModels.first()

    // 1. Starting GameMode.CUSTOM starts with default 8x8 standard chess pieces & enters setup
    vm.startNewGame(gameMode = GameMode.CUSTOM, arcaneMode = true)
    var st = vm.uiState.value
    assertEquals(GameMode.CUSTOM, st.multiSnapshot.gameMode)
    assertTrue(st.isCustomizingBoard)
    assertEquals(Piece(PieceColor.WHITE, PieceType.KNIGHT), st.multiSnapshot.board[7][1])
    assertEquals(Piece(PieceColor.BLACK, PieceType.ROOK), st.multiSnapshot.board[0][0])

    // 2. Clicking a piece slot opens mini hotbar; removing clears that slot cleanly
    vm.onCellTap(BoardCell(7, 1))
    assertEquals(BoardCell(7, 1), vm.uiState.value.customSelectedSlot)
    vm.removeCustomSlotPiece(BoardCell(7, 1))
    assertNull(vm.uiState.value.customSelectedSlot)
    assertNull(vm.uiState.value.multiSnapshot.board[7][1])

    // 3. Auto-recoloring across 5/6 (row < 4 -> BLACK, row >= 4 -> WHITE) + Mirror X
    vm.toggleCustomMirrorX()
    assertTrue(vm.uiState.value.customMirrorX)

    // Place on row 1 col 2 -> auto Black, and Mirror X places row 1 col 5 too!
    vm.placeCustomPiece(valkyrieModel, BoardCell(1, 2))
    st = vm.uiState.value
    assertEquals(Piece(PieceColor.BLACK, PieceType.CUSTOM, customModelId = modelId), st.multiSnapshot.board[1][2])
    assertEquals(Piece(PieceColor.BLACK, PieceType.CUSTOM, customModelId = modelId), st.multiSnapshot.board[1][5])

    // Remove pawns in front at (5,1) & (5,6) and place on row 6 col 1 -> auto White + mirrored col 6!
    vm.placeCustomPiece(valkyrieModel, BoardCell(6, 1))
    st = vm.uiState.value
    assertEquals(Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = modelId), st.multiSnapshot.board[6][1])
    assertEquals(Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = modelId), st.multiSnapshot.board[6][6])

    // 4. Finish setup & verify custom piece legal movement and Arcane custom skill casting
    vm.finishCustomBoardSetup()
    st = vm.uiState.value
    assertFalse(st.isCustomizingBoard)

    val modelsMap = st.customModels.associateBy { it.id }
    // Custom White piece at (6,1) can knight-leap to (4,0) and (4,2) over row-6 pawns
    val legal = MultiplayerChessEngine.legalMovesFrom(st.multiSnapshot, BoardCell(6, 1), modelsMap)
    assertTrue(legal.any { it.to == BoardCell(4, 2) })
    assertTrue(legal.any { it.to == BoardCell(4, 0) })

    // Long-hold custom piece at (6,1) in Arcane mode opens ability menu and casts ab_snipe
    vm.onPieceLongHold(BoardCell(6, 1))
    assertEquals(BoardCell(6, 1), vm.uiState.value.abilityMenuCell)
    vm.startOrCastCustomSkill(ab)
    assertTrue(vm.uiState.value.pendingTargeting is PendingTargeting.CustomSkillTarget)
    // Target Black Valkyrie at (1,2) -> eliminates it, sets per-piece cooldown = 2, and emits VFX
    vm.onCellTap(BoardCell(1, 2))
    val afterSkill = vm.uiState.value.multiSnapshot
    assertNull(afterSkill.board[1][2])
    assertEquals(2, afterSkill.cellMeta[BoardCell(6, 1)]?.customCooldowns?.get("ab_snipe"))
    assertNotNull(afterSkill.lastCustomSkillVfx)
  }

  @Test
  fun customSkills_dashShieldAndPull_executeAndComboCorrectly() {
    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)

    // 1. DASH: dashes up to rangeSteps=4 along straight ray, eliminates non-royal enemy along path, stops before Black Queen
    val dashGrid = List(8) { MutableList<Piece?>(8) { null } }
    dashGrid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    dashGrid[6][2] = Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = "m_dash")
    dashGrid[4][2] = Piece(PieceColor.BLACK, PieceType.KNIGHT)
    dashGrid[2][2] = Piece(PieceColor.BLACK, PieceType.QUEEN) // Blocks dashing past row 3!
    dashGrid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    val dashAbility =
      CustomAbility(
        id = "ab_dash",
        name = "Blade Dash",
        cooldown = 1,
        timelineClips =
          listOf(
            TimelineClip(
              category = TimelineCategory.SKILL,
              skillKind = TimelineSkillKind.DASH,
              startMs = 0,
              durationMs = 240,
              rangeSteps = 4,
            )
          ),
      )
    val dashSnap =
      base.copy(
        board = dashGrid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = dashGrid.map { it.toList() }),
      )
    val dashTargets = MultiplayerChessEngine.customSkillTargetPool(dashSnap, BoardCell(6, 2), dashAbility)
    assertTrue(BoardCell(3, 2) in dashTargets)
    assertFalse(BoardCell(2, 2) in dashTargets) // Royal Queen excluded & blocks farther squares
    assertFalse(BoardCell(1, 2) in dashTargets)

    val afterDash =
      MultiplayerChessEngine.executeCustomPieceAbility(
        state = dashSnap,
        pieceCell = BoardCell(6, 2),
        ability = dashAbility,
        pickedTargets = listOf(BoardCell(3, 2)),
      )!!
    assertNull(afterDash.board[6][2])
    assertNull(afterDash.board[4][2]) // Knight along dash path eliminated!
    assertEquals(Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = "m_dash"), afterDash.board[3][2])

    // 2. SHIELD: grants secondLife = true to chosen allies, surviving lethal hit once
    val shieldAbility =
      CustomAbility(
        id = "ab_shield",
        name = "Aegis Ward",
        cooldown = 2,
        timelineClips =
          listOf(
            TimelineClip(
              category = TimelineCategory.SKILL,
              skillKind = TimelineSkillKind.SHIELD,
              startMs = 0,
              durationMs = 260,
              targetCount = 2,
            )
          ),
      )
    val shieldGrid = List(8) { MutableList<Piece?>(8) { null } }
    shieldGrid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    shieldGrid[6][4] = Piece(PieceColor.WHITE, PieceType.PAWN)
    shieldGrid[5][3] = Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = "m_shield")
    shieldGrid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    val shieldSnap =
      base.copy(
        board = shieldGrid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = shieldGrid.map { it.toList() }),
      )
    val afterShield =
      MultiplayerChessEngine.executeCustomPieceAbility(
        state = shieldSnap,
        pieceCell = BoardCell(5, 3),
        ability = shieldAbility,
        pickedTargets = listOf(BoardCell(6, 4), BoardCell(7, 4)),
      )!!
    assertEquals(true, afterShield.cellMeta[BoardCell(6, 4)]?.secondLife)
    assertEquals(true, afterShield.cellMeta[BoardCell(7, 4)]?.secondLife)

    // 3. PULL: yanks enemy/ally up to rangeSteps closer, and combos into Elimination!
    val pullComboAbility =
      CustomAbility(
        id = "ab_pull_exec",
        name = "Hook & Strike",
        cooldown = 2,
        timelineClips =
          listOf(
            TimelineClip(
              category = TimelineCategory.SKILL,
              skillKind = TimelineSkillKind.PULL,
              startMs = 0,
              durationMs = 220,
              targetAlly = false,
              rangeSteps = 2,
            ),
            TimelineClip(
              category = TimelineCategory.SKILL,
              skillKind = TimelineSkillKind.ELIMINATION,
              startMs = 250,
              durationMs = 220,
              targetCount = 1,
            ),
          ),
      )
    val pullGrid = List(8) { MutableList<Piece?>(8) { null } }
    pullGrid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    pullGrid[6][4] = Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = "m_pull")
    pullGrid[2][4] = Piece(PieceColor.BLACK, PieceType.ROOK)
    pullGrid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    val pullSnap =
      base.copy(
        board = pullGrid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = pullGrid.map { it.toList() }),
      )
    val afterPullCombo =
      MultiplayerChessEngine.executeCustomPieceAbility(
        state = pullSnap,
        pieceCell = BoardCell(6, 4),
        ability = pullComboAbility,
        pickedTargets = listOf(BoardCell(2, 4)),
      )!!
    // Rook pulled from (2,4) -> (4,4) then eliminated by sequential Elimination clip!
    assertNull(afterPullCombo.board[2][4])
    assertNull(afterPullCombo.board[4][4])
    assertEquals(1, afterPullCombo.killsByColor[PieceColor.WHITE])
  }

  @Test
  fun knightTrample_leapsWithFriendlyFire_sparesRoyals_andEndsOnSameSquare() {
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    val knightCell = BoardCell(4, 4)
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[4][4] = Piece(PieceColor.WHITE, PieceType.KNIGHT)
    // Surround knight L-squares with ally pawn, enemy pawn, and enemy queen so Trample hits both ally & non-royal while sparing Queen
    val lOffsets = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
    lOffsets.forEachIndexed { idx, (dr, dc) ->
      val r = knightCell.row + dr
      val c = knightCell.col + dc
      grid[r][c] =
        when (idx) {
          0 -> Piece(PieceColor.BLACK, PieceType.QUEEN) // Must survive
          1 -> Piece(PieceColor.WHITE, PieceType.PAWN) // Friendly fire casualty candidate
          else -> Piece(PieceColor.BLACK, PieceType.PAWN) // Enemy non-royal casualty
        }
    }

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    val snap =
      base.copy(
        board = grid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = grid.map { it.toList() }),
      )

    assertTrue(MultiplayerChessEngine.canUseKnightTrample(snap, knightCell))
    val afterTrample = MultiplayerChessEngine.executeKnightTrample(snap, knightCell, kotlin.random.Random(3))!!

    // Knight always returns to the exact starting square
    assertEquals(Piece(PieceColor.WHITE, PieceType.KNIGHT), afterTrample.board[4][4])
    assertEquals(4, afterTrample.cooldownsAt(knightCell).trampleCooldown)
    val trampleVfx = afterTrample.lastTrampleVfx
    assertNotNull(trampleVfx)
    assertTrue(trampleVfx!!.path.size >= 3)
    // Black Queen at (2,3) and both Kings must remain unharmed
    assertEquals(Piece(PieceColor.BLACK, PieceType.QUEEN), afterTrample.board[2][3])
    assertEquals(Piece(PieceColor.WHITE, PieceType.KING), afterTrample.board[7][4])
    assertEquals(Piece(PieceColor.BLACK, PieceType.KING), afterTrample.board[0][4])
    // At least one non-royal piece along the Trample path was killed
    assertTrue(trampleVfx.killedCells.isNotEmpty())
    trampleVfx.killedCells.forEach { deadCell ->
      assertNull(afterTrample.board[deadCell.row][deadCell.col])
    }
  }

  @Test
  fun customPull_throwBack_pushesTargetAwayFromCaster() {
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[5][4] = Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = "m_throw")
    grid[3][4] = Piece(PieceColor.BLACK, PieceType.ROOK)
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    val snap =
      base.copy(
        board = grid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = grid.map { it.toList() }),
      )

    val throwAbility =
      CustomAbility(
        id = "ab_throw",
        name = "Force Throw",
        cooldown = 2,
        timelineClips =
          listOf(
            TimelineClip(
              category = TimelineCategory.SKILL,
              skillKind = TimelineSkillKind.PULL,
              startMs = 0,
              durationMs = 240,
              targetAlly = false,
              rangeSteps = 2,
              throwBack = true,
            ),
            TimelineClip(
              category = TimelineCategory.EFFECT,
              effectKind = TimelineEffectKind.GRAB,
              startMs = 0,
              durationMs = 500,
              grabMode = 1,
            ),
            TimelineClip(
              category = TimelineCategory.EFFECT,
              effectKind = TimelineEffectKind.BEAM,
              startMs = 100,
              durationMs = 300,
              sourceToTargetPos = true,
              instant = true,
            ),
          ),
      )

    val targets = MultiplayerChessEngine.customSkillTargetPool(snap, BoardCell(5, 4), throwAbility)
    assertTrue(BoardCell(3, 4) in targets)

    val afterThrow =
      MultiplayerChessEngine.executeCustomPieceAbility(
        state = snap,
        pieceCell = BoardCell(5, 4),
        ability = throwAbility,
        pickedTargets = listOf(BoardCell(3, 4)),
      )!!

    // Rook pushed 2 cells away from (5,4): from (3,4) -> (1,4)!
    assertNull(afterThrow.board[3][4])
    assertEquals(Piece(PieceColor.BLACK, PieceType.ROOK), afterThrow.board[1][4])
    assertNotNull(afterThrow.lastCustomSkillVfx)
  }

  @Test
  fun checkers_enforcesJumps_multiJumpChaining_andKinging() {
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.CHECKERS)
    assertEquals(8, snap.gridSizeRows)
    assertEquals(8, snap.gridCols)
    assertEquals(12, snap.board.flatten().count { it?.type == PieceType.CHECKER_MAN && it.color == PieceColor.WHITE })
    assertEquals(12, snap.board.flatten().count { it?.type == PieceType.CHECKER_MAN && it.color == PieceColor.BLACK })

    // Custom midgame board to test mandatory double-jump & kinging
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[5][2] = Piece(PieceColor.WHITE, PieceType.CHECKER_MAN)
    grid[4][3] = Piece(PieceColor.BLACK, PieceType.CHECKER_MAN)
    grid[2][5] = Piece(PieceColor.BLACK, PieceType.CHECKER_MAN)
    grid[7][0] = Piece(PieceColor.WHITE, PieceType.CHECKER_MAN) // Has simple moves that must be blocked by jump priority

    snap = snap.copy(board = grid.map { it.toList() })

    // Mandatory jump: (7,0) cannot make simple move while (5,2) has a capture
    assertTrue(MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(7, 0)).isEmpty())
    val firstJump =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(5, 2)).single { it.to == BoardCell(3, 4) }
    snap = MultiplayerChessEngine.applyMove(snap, firstJump)

    // Still White's turn with forcedJumpCell at (3,4) for double jump!
    assertEquals(PieceColor.WHITE, snap.turn)
    assertEquals(BoardCell(3, 4), snap.forcedJumpCell)
    assertNull(snap.board[4][3])

    val secondJump =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(3, 4)).single { it.to == BoardCell(1, 6) }
    snap = MultiplayerChessEngine.applyMove(snap, secondJump)

    // No more Black pieces left -> White wins!
    assertEquals(PieceColor.WHITE, snap.winner)
    assertNull(snap.forcedJumpCell)
    assertNull(snap.board[2][5])
    assertEquals(Piece(PieceColor.WHITE, PieceType.CHECKER_MAN), snap.board[1][6])
  }

  @Test
  fun medievalType_28x20_walled8x8Kingdoms_wall7Hp_gate5HpSameColorPassOnly() {
    val snap = MultiplayerChessEngine.initialSnapshot(GameMode.MEDIEVAL)
    assertEquals(28, snap.gridSizeRows)
    assertEquals(20, snap.gridCols)
    assertEquals(4, snap.medievalMovesRemaining)

    // Walls have 7 HP; 2 lined-up Gates per keep have 5 HP
    assertEquals(PieceType.WALL, snap.board[18][5]?.type)
    assertEquals(7, (snap.cellMeta[BoardCell(18, 5)] ?: com.example.chess.PieceMeta()).hp)
    assertEquals(PieceType.GATE, snap.board[18][9]?.type)
    assertEquals(PieceType.GATE, snap.board[18][10]?.type)
    assertEquals(5, (snap.cellMeta[BoardCell(18, 9)] ?: com.example.chess.PieceMeta()).hp)
    assertEquals(5, (snap.cellMeta[BoardCell(18, 10)] ?: com.example.chess.PieceMeta()).hp)

    // Each kingdom has 30 combat pieces inside its 8x8 interior: 8 Pawns vs 22 noble/siege/support pieces
    val whiteCombatList =
      snap.board.flatten().filterNotNull().filter {
        it.color == PieceColor.WHITE && it.type != PieceType.WALL && it.type != PieceType.GATE
      }
    val blackCombatList =
      snap.board.flatten().filterNotNull().filter {
        it.color == PieceColor.BLACK && it.type != PieceType.WALL && it.type != PieceType.GATE
      }
    assertEquals(30, whiteCombatList.size)
    assertEquals(30, blackCombatList.size)
    assertEquals(8, whiteCombatList.count { it.type == PieceType.PAWN })
    assertEquals(22, whiteCombatList.count { it.type != PieceType.PAWN })
    assertEquals(8, blackCombatList.count { it.type == PieceType.PAWN })
    assertEquals(22, blackCombatList.count { it.type != PieceType.PAWN })

    // Same-color Carriage (range 8 orthogonal/diagonal) can pass through allied White Gate at (18,9),
    // while enemy Black Gate at (12,9) blocks White sliding movement (instead allows siege attack on the Gate)
    val customGrid = List(28) { MutableList<Piece?>(20) { null } }
    val customMeta = mutableMapOf<BoardCell, com.example.chess.PieceMeta>()
    customGrid[26][10] = Piece(PieceColor.WHITE, PieceType.KING)
    customGrid[1][10] = Piece(PieceColor.BLACK, PieceType.KING)
    customGrid[20][9] = Piece(PieceColor.WHITE, PieceType.CARRIAGE)
    customGrid[18][9] = Piece(PieceColor.WHITE, PieceType.GATE)
    customMeta[BoardCell(18, 9)] = com.example.chess.PieceMeta(hp = 5)
    customGrid[18][8] = Piece(PieceColor.WHITE, PieceType.WALL)
    customMeta[BoardCell(18, 8)] = com.example.chess.PieceMeta(hp = 7)
    customGrid[13][9] = Piece(PieceColor.BLACK, PieceType.GATE)
    customMeta[BoardCell(13, 9)] = com.example.chess.PieceMeta(hp = 5)

    val testSnap = snap.copy(board = customGrid.map { it.toList() }, cellMeta = customMeta)
    val carriageTargets =
      MultiplayerChessEngine.legalMovesFrom(testSnap, BoardCell(20, 9)).map { it.to }.toSet()

    // Passed through allied White Gate at (18,9) onto (17,9)..(14,9)
    assertTrue(BoardCell(17, 9) in carriageTargets)
    assertTrue(BoardCell(14, 9) in carriageTargets)
    // Can attack enemy Gate at (13,9), cannot pass behind it to (12,9)
    assertTrue(BoardCell(13, 9) in carriageTargets)
    assertFalse(BoardCell(12, 9) in carriageTargets)
    // Cannot pass through allied Wall at (18,8)
    assertFalse(BoardCell(18, 8) in carriageTargets)

    // Attacking enemy Gate damages it from 5 HP -> 4 HP without stepping onto (13,9)
    val hitGateMove =
      MultiplayerChessEngine.legalMovesFrom(testSnap, BoardCell(20, 9)).first { it.to == BoardCell(13, 9) }
    val afterHit = MultiplayerChessEngine.applyMove(testSnap, hitGateMove)
    assertEquals(4, (afterHit.cellMeta[BoardCell(13, 9)] ?: com.example.chess.PieceMeta()).hp)
    assertEquals(PieceType.GATE, afterHit.board[13][9]?.type)
    assertEquals(PieceType.CARRIAGE, afterHit.board[20][9]?.type)
  }

  @Test
  fun medievalType_4MovesPerTurn_carriageRideAndUnload_andMedicReviveGrayedFallenPiece() {
    val grid = List(28) { MutableList<Piece?>(20) { null } }
    grid[26][10] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[1][10] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[19][7] = Piece(PieceColor.WHITE, PieceType.CARRIAGE)
    grid[20][7] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[20][8] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[18][10] = Piece(PieceColor.WHITE, PieceType.MEDIC)
    grid[17][11] = Piece(PieceColor.WHITE, PieceType.KNIGHT) // Will be taken by Black Rook
    grid[15][11] = Piece(PieceColor.BLACK, PieceType.ROOK)

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.MEDIEVAL)
    var snap = base.copy(board = grid.map { it.toList() }, cellMeta = emptyMap())

    // Move 1/4: White Pawn (20,7) boards adjacent White Carriage at (19,7) via movement range
    val boardMove =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(20, 7)).first {
        it.to == BoardCell(19, 7) &&
          it.moveKind == com.example.chess.MedievalMoveKind.BOARD_CARRIAGE
      }
    snap = MultiplayerChessEngine.applyMove(snap, boardMove)
    assertNull(snap.board[20][7])
    assertEquals(1, (snap.cellMeta[BoardCell(19, 7)] ?: com.example.chess.PieceMeta()).carriagePassengers)
    assertEquals(3, snap.medievalMovesRemaining)
    assertEquals(PieceColor.WHITE, snap.turn)

    // Move 2/4: Carriage moves range 8 (e.g. up to row 13, col 7)
    val carriageMove =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(19, 7)).first { it.to == BoardCell(13, 7) }
    snap = MultiplayerChessEngine.applyMove(snap, carriageMove)
    assertEquals(1, (snap.cellMeta[BoardCell(13, 7)] ?: com.example.chess.PieceMeta()).carriagePassengers)
    assertEquals(2, snap.medievalMovesRemaining)

    // Move 3/4: Unload carried Pawn from (13,7) to adjacent (12,7)
    val unloadMove =
      MultiplayerChessEngine.medievalUnloadMovesForCarriage(snap, BoardCell(13, 7)).first {
        it.to == BoardCell(12, 7)
      }
    snap = MultiplayerChessEngine.applyMove(snap, unloadMove)
    assertEquals(0, (snap.cellMeta[BoardCell(13, 7)] ?: com.example.chess.PieceMeta()).carriagePassengers)
    assertEquals(Piece(PieceColor.WHITE, PieceType.PAWN), snap.board[12][7])
    assertEquals(1, snap.medievalMovesRemaining)

    // Move 4/4: Other White Pawn advances -> turn ends automatically and switches to Black with 4 moves
    val fourthMove =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(20, 8)).first { it.to == BoardCell(19, 8) }
    snap = MultiplayerChessEngine.applyMove(snap, fourthMove)
    assertEquals(PieceColor.BLACK, snap.turn)
    assertEquals(4, snap.medievalMovesRemaining)

    // Black Rook captures White Knight at (17,11) -> stored grayed out in fallenPieces!
    val rookCapture =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(15, 11)).first { it.to == BoardCell(17, 11) }
    snap = MultiplayerChessEngine.applyMove(snap, rookCapture)
    assertEquals(Piece(PieceColor.WHITE, PieceType.KNIGHT), snap.fallenPieces[BoardCell(17, 11)])

    // Black passes turn via finishMedievalTurn so White Medic can revive Knight after Rook moves away
    val rookRetreat =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(17, 11)).first { it.to == BoardCell(15, 11) }
    snap = MultiplayerChessEngine.applyMove(snap, rookRetreat)
    snap = MultiplayerChessEngine.finishMedievalTurn(snap)
    assertEquals(PieceColor.WHITE, snap.turn)

    // White Medic at (18,10) has fallen ally at (17,11) directly in movement range as REVIVE_ALLY!
    val reviveMove =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(18, 10)).first {
        it.to == BoardCell(17, 11) &&
          it.moveKind == com.example.chess.MedievalMoveKind.REVIVE_ALLY
      }
    snap = MultiplayerChessEngine.applyMove(snap, reviveMove)
    assertNull(snap.fallenPieces[BoardCell(17, 11)])
    assertEquals(Piece(PieceColor.WHITE, PieceType.KNIGHT), snap.board[17][11])
    assertEquals(Piece(PieceColor.WHITE, PieceType.MEDIC), snap.board[18][10])
    assertEquals(3, (snap.cellMeta[BoardCell(18, 10)] ?: com.example.chess.PieceMeta()).reviveCooldown)
  }

  @Test
  fun settingsMenuAnimation_switchesBetweenDefaultAndSideways() {
    val vm = ChessViewModel()
    assertEquals(
      com.example.viewmodel.SettingsMenuAnimation.DEFAULT,
      vm.uiState.value.settingsMenuAnimation,
    )
    vm.setSettingsMenuAnimation(com.example.viewmodel.SettingsMenuAnimation.SIDEWAYS)
    assertEquals(
      com.example.viewmodel.SettingsMenuAnimation.SIDEWAYS,
      vm.uiState.value.settingsMenuAnimation,
    )
  }

  @Test
  fun boardThemes_includeCrimsonAmethystAndGlacier_total7() {
    val themes = com.example.ui.theme.BoardThemeOption.entries
    assertEquals(7, themes.size)
    assertTrue(com.example.ui.theme.BoardThemeOption.CRIMSON in themes)
    assertTrue(com.example.ui.theme.BoardThemeOption.AMETHYST in themes)
    assertTrue(com.example.ui.theme.BoardThemeOption.GLACIER in themes)
  }

  @Test
  fun medievalCarriage_carriesNonPawnPiecesAndUnloadsExactType() {
    val grid = List(28) { MutableList<Piece?>(20) { null } }
    grid[26][10] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[1][10] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[19][7] = Piece(PieceColor.WHITE, PieceType.CARRIAGE)
    grid[20][7] = Piece(PieceColor.WHITE, PieceType.KNIGHT)
    grid[19][8] = Piece(PieceColor.WHITE, PieceType.ARCHER)

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.MEDIEVAL)
    var snap = base.copy(board = grid.map { it.toList() }, cellMeta = emptyMap())

    val knightBoardMove =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(20, 7)).first {
        it.to == BoardCell(19, 7) &&
          it.moveKind == com.example.chess.MedievalMoveKind.BOARD_CARRIAGE
      }
    snap = MultiplayerChessEngine.applyMove(snap, knightBoardMove)

    val archerBoardMove =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(19, 8)).first {
        it.to == BoardCell(19, 7) &&
          it.moveKind == com.example.chess.MedievalMoveKind.BOARD_CARRIAGE
      }
    snap = MultiplayerChessEngine.applyMove(snap, archerBoardMove)

    val metaAfterBoard = snap.cellMeta[BoardCell(19, 7)]!!
    assertEquals(listOf(PieceType.KNIGHT, PieceType.ARCHER), metaAfterBoard.carriageCargo)
    assertEquals(2, metaAfterBoard.carriagePassengers)

    val unload1 =
      MultiplayerChessEngine.medievalUnloadMovesForCarriage(snap, BoardCell(19, 7)).first {
        it.to == BoardCell(18, 7)
      }
    snap = MultiplayerChessEngine.applyMove(snap, unload1)
    assertEquals(Piece(PieceColor.WHITE, PieceType.ARCHER), snap.board[18][7])

    val unload2 =
      MultiplayerChessEngine.medievalUnloadMovesForCarriage(snap, BoardCell(19, 7)).first {
        it.to == BoardCell(18, 8)
      }
    snap = MultiplayerChessEngine.applyMove(snap, unload2)
    assertEquals(Piece(PieceColor.WHITE, PieceType.KNIGHT), snap.board[18][8])
    assertEquals(0, snap.cellMeta[BoardCell(19, 7)]?.carriagePassengers ?: 0)
  }

  @Test
  fun medievalArcher_horizontalDiagonalRangeAndOverwatchShot() {
    val snapInitial = MultiplayerChessEngine.initialSnapshot(GameMode.MEDIEVAL)
    assertTrue(snapInitial.board.flatten().any { it?.type == PieceType.ARCHER && it.color == PieceColor.WHITE })
    assertTrue(snapInitial.board.flatten().any { it?.type == PieceType.ARCHER && it.color == PieceColor.BLACK })

    val grid = List(28) { MutableList<Piece?>(20) { null } }
    grid[26][10] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[1][10] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[15][7] = Piece(PieceColor.WHITE, PieceType.ARCHER)
    grid[15][11] = Piece(PieceColor.BLACK, PieceType.PAWN)
    grid[11][10] = Piece(PieceColor.BLACK, PieceType.ARCHER)
    grid[13][7] = Piece(PieceColor.WHITE, PieceType.ROOK)

    var snap = snapInitial.copy(board = grid.map { it.toList() }, cellMeta = emptyMap())
    val archerMoves = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(15, 7)).map { it.to }.toSet()
    assertTrue(BoardCell(15, 11) in archerMoves) // Horizontal shot
    assertTrue(BoardCell(12, 4) in archerMoves) // Diagonal move dist 3
    assertFalse(BoardCell(14, 7) in archerMoves) // Vertical move forbidden for Archer

    // 1. White Archer shoots Black Pawn at (15,11) in place & triggers fast arrow VFX
    val shotMove =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(15, 7)).first { it.to == BoardCell(15, 11) }
    snap = MultiplayerChessEngine.applyMove(snap, shotMove)
    assertEquals(Piece(PieceColor.WHITE, PieceType.ARCHER), snap.board[15][7])
    assertNull(snap.board[15][11])
    assertEquals(Piece(PieceColor.BLACK, PieceType.PAWN), snap.fallenPieces[BoardCell(15, 11)])
    assertNotNull(snap.lastArcherArrowVfx)

    // 2. White Rook moves to (11,7) -> enters Black Archer's horizontal overwatch range (11,10 -> 11,7, dist 3) and gets shot!
    val rookStep =
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(13, 7)).first { it.to == BoardCell(11, 7) }
    snap = MultiplayerChessEngine.applyMove(snap, rookStep)
    assertNull(snap.board[11][7])
    assertEquals(Piece(PieceColor.WHITE, PieceType.ROOK), snap.fallenPieces[BoardCell(11, 7)])
    assertEquals(BoardCell(11, 10), snap.lastArcherArrowVfx?.fromCell)
    assertEquals(BoardCell(11, 7), snap.lastArcherArrowVfx?.toCell)
  }

  @Test
  fun skillBuilder_teleportMaxRange3_freezeBlocksAction_andExpandingCircleConfig() {
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[6][4] = Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = "m_caster")
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[1][4] = Piece(PieceColor.BLACK, PieceType.ROOK)
    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = true)
    var snap =
      base.copy(
        board = grid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = grid.map { it.toList() }),
      )

    // 1. Teleport debuff max range <= 2
    val teleAb =
      CustomAbility(
        id = "ab_tele",
        name = "Short Warp",
        cooldown = 1,
        timelineClips = listOf(TimelineClip(category = TimelineCategory.SKILL, skillKind = TimelineSkillKind.TELEPORT)),
      )
    val teleTargets = MultiplayerChessEngine.customSkillTargetPool(snap, BoardCell(6, 4), teleAb)
    assertTrue(BoardCell(4, 4) in teleTargets) // distance 2 allowed
    assertFalse(BoardCell(3, 4) in teleTargets) // distance 3 blocked by Teleport debuff

    // 2. Freeze skill + Expanding Circle Frozen pulse + Encircle shrinking circle effect
    val freezeAb =
      CustomAbility(
        id = "ab_freeze",
        name = "Cryo Lock",
        cooldown = 2,
        timelineClips =
          listOf(
            TimelineClip(
              category = TimelineCategory.SKILL,
              skillKind = TimelineSkillKind.FREEZE,
              targetAlly = false,
              targetCount = 1,
              rangeSteps = 2,
            ),
            TimelineClip(
              category = TimelineCategory.EFFECT,
              effectKind = TimelineEffectKind.EXPANDING_CIRCLE,
              durationMs = 450,
              freezePulse = true,
              accentHue = AbilityAccentHue.CYAN,
            ),
            TimelineClip(
              category = TimelineCategory.EFFECT,
              effectKind = TimelineEffectKind.ENCIRCLE,
              circleSize = 5,
              speed = 80,
              toSelf = true,
              accentHue = AbilityAccentHue.GOLD,
            ),
          ),
      )
    val expClip = freezeAb.timelineClips[1]
    assertEquals(TimelineEffectKind.EXPANDING_CIRCLE, expClip.effectKind)
    assertTrue(expClip.freezePulse)
    assertEquals(450, expClip.durationMs)
    val encircleClip = freezeAb.timelineClips[2]
    assertEquals(TimelineEffectKind.ENCIRCLE, encircleClip.effectKind)
    assertEquals(5, encircleClip.circleSize)
    assertEquals(80, encircleClip.speed)
    assertTrue(encircleClip.toSelf)
    assertEquals(AbilityAccentHue.GOLD, encircleClip.accentHue)

    val freezeTargets = MultiplayerChessEngine.customSkillTargetPool(snap, BoardCell(6, 4), freezeAb)
    assertTrue(BoardCell(1, 4) in freezeTargets)
    snap =
      MultiplayerChessEngine.executeCustomPieceAbility(
        state = snap,
        pieceCell = BoardCell(6, 4),
        ability = freezeAb,
        pickedTargets = listOf(BoardCell(1, 4)),
      )!!
    assertEquals(2, snap.cellMeta[BoardCell(1, 4)]?.frozenTurns)

    // Pass turn to Black -> frozen Rook at (1,4) has NO legal moves and cannot cast abilities
    val wKingMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(7, 4)).first { it.to == BoardCell(7, 3) }
    snap = MultiplayerChessEngine.applyMove(snap, wKingMove)
    assertEquals(PieceColor.BLACK, snap.turn)
    assertTrue(MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(1, 4)).isEmpty())
    assertFalse(MultiplayerChessEngine.canUseCustomPieceAbility(snap, BoardCell(1, 4), freezeAb))

    // Black moves King -> frozenRook ticks down from 2 -> 1
    val bKingMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(0, 4)).first { it.to == BoardCell(0, 3) }
    snap = MultiplayerChessEngine.applyMove(snap, bKingMove)
    assertEquals(1, snap.cellMeta[BoardCell(1, 4)]?.frozenTurns)
  }

  @Test
  fun kingRogueMode_silentSpamActivation_10SecretHp_andAllThreeAbilitiesWork() {
    // 1. Spamming own King 6 times in Arcane Mode via ViewModel silently triggers Rogue Mode
    val vm = ChessViewModel()
    vm.startNewGame(gameMode = GameMode.DUEL_2P, arcaneMode = true)
    repeat(6) { vm.onCellTap(BoardCell(7, 4)) }
    val vmSnap = vm.uiState.value.multiSnapshot
    assertTrue(PieceColor.WHITE in vmSnap.rogueColors)
    assertEquals(10, vmSnap.cellMeta[BoardCell(7, 4)]?.hp)
    assertEquals(1, vmSnap.board.flatten().count { it?.color == PieceColor.WHITE })
    assertEquals(15, vmSnap.vanishedAlliesByColor[PieceColor.WHITE]?.size)

    // 2. Rogue King survives enemy capture (-1 secret HP) and casts Annihilate, Takeover, Hurl
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[5][4] = Piece(PieceColor.BLACK, PieceType.ROOK)
    grid[4][4] = Piece(PieceColor.BLACK, PieceType.KNIGHT)
    grid[4][3] = Piece(PieceColor.BLACK, PieceType.PAWN)
    grid[4][5] = Piece(PieceColor.BLACK, PieceType.BISHOP)
    grid[7][0] = Piece(PieceColor.BLACK, PieceType.PAWN) // horizontal to white king later
    grid[2][1] = Piece(PieceColor.BLACK, PieceType.PAWN)
    grid[1][2] = Piece(PieceColor.BLACK, PieceType.KNIGHT)
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)

    var snap =
      vmSnap.copy(
        board = grid.map { it.toList() },
        snapshot2P = vmSnap.snapshot2P?.copy(board = grid.map { it.toList() }),
        cellMeta = mapOf(BoardCell(7, 4) to com.example.chess.PieceMeta(hp = 10)),
        abilitiesUsedThisTurn = 0,
      )

    // Cast Annihilate targeting (4,4): King teleports to (4,4) and clears 3-wide wake up the board, Black King survives, NO frame effect
    snap = MultiplayerChessEngine.executeRogueAnnihilateBeam(snap, BoardCell(7, 4), BoardCell(4, 4))!!
    assertEquals(Piece(PieceColor.WHITE, PieceType.KING), snap.board[4][4])
    assertNull(snap.board[5][4])
    assertNull(snap.board[4][3])
    assertNull(snap.board[4][5])
    assertEquals(Piece(PieceColor.BLACK, PieceType.KING), snap.board[0][4])
    assertNotNull(snap.lastRogueAnnihilateVfx)
    assertEquals(10, snap.cellMeta[BoardCell(4, 4)]?.hp)

    // Move White King to (4,3) -> Black Rook would attack if present; test Takeover drops pieces cleanly
    snap = snap.copy(abilitiesUsedThisTurn = 0)
    val beforeTakeoverCount = snap.board.flatten().count { it != null && it.type != PieceType.KING }
    assertTrue(beforeTakeoverCount >= 3)
    snap = MultiplayerChessEngine.executeRogueTakeover(snap, BoardCell(4, 4), kotlin.random.Random(2))!!
    assertNotNull(snap.lastRogueTakeoverVfx)
    assertTrue(snap.lastRogueTakeoverVfx!!.droppedCells.isNotEmpty())

    // Verify Hurl eliminates a horizontal/diagonal non-King enemy
    val hurlGrid = List(8) { MutableList<Piece?>(8) { null } }
    hurlGrid[4][4] = Piece(PieceColor.WHITE, PieceType.KING)
    hurlGrid[4][1] = Piece(PieceColor.BLACK, PieceType.ROOK) // Horizontal enemy
    hurlGrid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    var hurlSnap =
      snap.copy(
        board = hurlGrid.map { it.toList() },
        snapshot2P = snap.snapshot2P?.copy(board = hurlGrid.map { it.toList() }),
        cellMeta = mapOf(BoardCell(4, 4) to com.example.chess.PieceMeta(hp = 10)),
        abilitiesUsedThisTurn = 0,
      )
    val hurlTargets = MultiplayerChessEngine.rogueHurlTargets(hurlSnap, BoardCell(4, 4))
    assertEquals(setOf(BoardCell(4, 1)), hurlTargets)
    hurlSnap = MultiplayerChessEngine.executeRogueHurl(hurlSnap, BoardCell(4, 4), BoardCell(4, 1), kotlin.random.Random(1))!!
    assertNull(hurlSnap.board[4][1])
    assertNotNull(hurlSnap.lastRogueHurlVfx)

    // Secret 10 HP absorbs capture attempt by enemy Queen without killing Rogue King
    val defenseGrid = List(8) { MutableList<Piece?>(8) { null } }
    defenseGrid[4][4] = Piece(PieceColor.WHITE, PieceType.KING)
    defenseGrid[1][4] = Piece(PieceColor.BLACK, PieceType.QUEEN)
    defenseGrid[0][0] = Piece(PieceColor.BLACK, PieceType.KING)
    var defSnap =
      hurlSnap.copy(
        turn = PieceColor.BLACK,
        board = defenseGrid.map { it.toList() },
        snapshot2P = hurlSnap.snapshot2P?.copy(turn = PieceColor.BLACK, board = defenseGrid.map { it.toList() }),
        cellMeta = mapOf(BoardCell(4, 4) to com.example.chess.PieceMeta(hp = 10)),
      )
    val queenStrike =
      MultiplayerChessEngine.legalMovesFrom(defSnap, BoardCell(1, 4)).first { it.to == BoardCell(4, 4) }
    defSnap = MultiplayerChessEngine.applyMove(defSnap, queenStrike)
    assertFalse(defSnap.isTerminal)
    assertEquals(Piece(PieceColor.WHITE, PieceType.KING), defSnap.board[4][4])
    assertEquals(9, defSnap.cellMeta[BoardCell(4, 4)]?.hp)
  }

  @Test
  fun medievalMedic_revivesFallenAllyViaViewModelTap_andCarriagePassesThroughAlliesExceptWall() {
    // 1. Carriage at (24, 7) behind White Pawn (23, 7) passes straight through allied units up to range 8,
    // while Wall at (18, 7) blocks Carriage.
    val initSnap = MultiplayerChessEngine.initialSnapshot(GameMode.MEDIEVAL)
    val carriageMoves =
      MultiplayerChessEngine.legalMovesFrom(initSnap, BoardCell(24, 7)).map { it.to }.toSet()
    assertTrue(BoardCell(22, 7) in carriageMoves)
    assertTrue(BoardCell(19, 7) in carriageMoves)
    assertFalse(BoardCell(18, 7) in carriageMoves) // Blocked by allied WALL
    assertFalse(BoardCell(17, 7) in carriageMoves) // Cannot pass through allied WALL
    assertFalse(BoardCell(23, 7) in carriageMoves) // Cannot land directly on allied Pawn

    // 2. Medic revive via ChessViewModel.onCellTap works end-to-end
    val vm = ChessViewModel()
    vm.startNewGame(gameMode = GameMode.MEDIEVAL)

    // Advance White Pawn out through Gate (18,9) to (14,9), stage Medic to (23,9)
    vm.onCellTap(BoardCell(23, 9)); vm.onCellTap(BoardCell(21, 9)) // W 1/4
    vm.onCellTap(BoardCell(24, 8)); vm.onCellTap(BoardCell(23, 9)) // W 2/4 Medic behind Gate lane
    vm.onCellTap(BoardCell(21, 9)); vm.onCellTap(BoardCell(20, 9)) // W 3/4
    vm.onCellTap(BoardCell(20, 9)); vm.onCellTap(BoardCell(19, 9)) // W 4/4 -> Black
    assertEquals(PieceColor.BLACK, vm.uiState.value.multiSnapshot.turn)

    // Black Pawn passes through Black Gate (9,10) to (10,10)
    vm.onCellTap(BoardCell(4, 10)); vm.onCellTap(BoardCell(6, 10))  // B 1/4
    vm.onCellTap(BoardCell(6, 10)); vm.onCellTap(BoardCell(7, 10))  // B 2/4
    vm.onCellTap(BoardCell(7, 10)); vm.onCellTap(BoardCell(8, 10))  // B 3/4
    vm.onCellTap(BoardCell(8, 10)); vm.onCellTap(BoardCell(10, 10)) // B 4/4 (through Gate 9,10) -> White
    assertEquals(PieceColor.WHITE, vm.uiState.value.multiSnapshot.turn)

    // White Pawn steps out through Gate (18,9) to (14,9)
    vm.onCellTap(BoardCell(19, 9)); vm.onCellTap(BoardCell(17, 9)) // W 1/4 (through Gate 18,9)
    vm.onCellTap(BoardCell(17, 9)); vm.onCellTap(BoardCell(16, 9)) // W 2/4
    vm.onCellTap(BoardCell(16, 9)); vm.onCellTap(BoardCell(15, 9)) // W 3/4
    vm.onCellTap(BoardCell(15, 9)); vm.onCellTap(BoardCell(14, 9)) // W 4/4 -> Black
    assertEquals(PieceColor.BLACK, vm.uiState.value.multiSnapshot.turn)

    // Black Pawn advances (10,10) -> (13,10) -> captures White Pawn at (14,9)
    vm.onCellTap(BoardCell(10, 10)); vm.onCellTap(BoardCell(11, 10)) // B 1/4
    vm.onCellTap(BoardCell(11, 10)); vm.onCellTap(BoardCell(12, 10)) // B 2/4
    vm.onCellTap(BoardCell(12, 10)); vm.onCellTap(BoardCell(13, 10)) // B 3/4
    vm.onCellTap(BoardCell(13, 10)); vm.onCellTap(BoardCell(14, 9))  // B 4/4 (captures White Pawn) -> White
    assertEquals(Piece(PieceColor.WHITE, PieceType.PAWN), vm.uiState.value.multiSnapshot.fallenPieces[BoardCell(14, 9)])
    assertEquals(PieceColor.WHITE, vm.uiState.value.multiSnapshot.turn)

    // White Medic advances through Gate (18,9) to (17,9)
    vm.onCellTap(BoardCell(23, 9)); vm.onCellTap(BoardCell(20, 9)) // W 1/4
    vm.onCellTap(BoardCell(20, 9)); vm.onCellTap(BoardCell(19, 9)) // W 2/4
    vm.onCellTap(BoardCell(19, 9)); vm.onCellTap(BoardCell(17, 9)) // W 3/4 (through Gate 18,9)
    vm.endMedievalTurn()
    assertEquals(PieceColor.BLACK, vm.uiState.value.multiSnapshot.turn)

    // Black Pawn steps diagonally clear (14,9) -> (15,10) and ends turn
    vm.onCellTap(BoardCell(14, 9)); vm.onCellTap(BoardCell(15, 10)) // B 1/4
    vm.endMedievalTurn()
    assertEquals(PieceColor.WHITE, vm.uiState.value.multiSnapshot.turn)

    // White Medic at (17,9) selects and taps fallen White Pawn straight ahead at (14,9) to revive!
    vm.onCellTap(BoardCell(17, 9))
    assertTrue(
      vm.uiState.value.legalMovesForSelection.any {
        it.to == BoardCell(14, 9) && it.moveKind == com.example.chess.MedievalMoveKind.REVIVE_ALLY
      }
    )
    vm.onCellTap(BoardCell(14, 9))

    val revivedSnap = vm.uiState.value.multiSnapshot
    assertNull(revivedSnap.fallenPieces[BoardCell(14, 9)])
    assertEquals(Piece(PieceColor.WHITE, PieceType.PAWN), revivedSnap.board[14][9])
    assertEquals(Piece(PieceColor.WHITE, PieceType.MEDIC), revivedSnap.board[15][9])
    assertEquals(3, revivedSnap.cellMeta[BoardCell(15, 9)]?.reviveCooldown)
  }

  @Test
  fun medievalPawn_crissCrossDiagonalEmptyMoves_workInEngine() {
    val grid = List(28) { MutableList<Piece?>(20) { null } }
    grid[26][10] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[1][10] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[15][8] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[14][8] = Piece(PieceColor.WHITE, PieceType.WALL) // Blocks straight forward, diagonals still open!

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.MEDIEVAL)
    val snap = base.copy(board = grid.map { it.toList() }, cellMeta = emptyMap())
    val pawnTargets = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(15, 8)).map { it.to }.toSet()

    assertFalse(BoardCell(14, 8) in pawnTargets)
    assertTrue(BoardCell(14, 7) in pawnTargets) // Forward-left
    assertTrue(BoardCell(14, 9) in pawnTargets) // Forward-right
    assertTrue(BoardCell(15, 7) in pawnTargets) // Sideways left
    assertTrue(BoardCell(15, 9) in pawnTargets) // Sideways right
    assertTrue(BoardCell(16, 8) in pawnTargets) // Backward
    assertTrue(BoardCell(16, 7) in pawnTargets) // Backward-left
    assertTrue(BoardCell(16, 9) in pawnTargets) // Backward-right
  }

  @Test
  fun medievalCarriage_multiTapCyclesCargoIndex_andNonMoveTapCancels() {
    val grid = List(28) { MutableList<Piece?>(20) { null } }
    grid[26][10] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[1][10] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[20][9] = Piece(PieceColor.WHITE, PieceType.CARRIAGE)
    val meta =
      mapOf(
        BoardCell(20, 9) to
          com.example.chess.PieceMeta(
            carriagePassengers = 2,
            carriageCargo = listOf(PieceType.KNIGHT, PieceType.ARCHER),
          )
      )

    val vm = ChessViewModel()
    vm.startNewGame(gameMode = GameMode.MEDIEVAL)
    // Inject occupied carriage via boarding two units on the actual initial board?
    // Even simpler: use White Knight (24,9) -> wait, use White Pawn (23,7) -> Board Carriage at (24,7)
    // and White Medic (24,8) -> Board Carriage at (24,7)!
    vm.onCellTap(BoardCell(23, 7)); vm.onCellTap(BoardCell(24, 7)) // W 1/4: Pawn boards Carriage
    vm.onCellTap(BoardCell(24, 8)); vm.onCellTap(BoardCell(24, 7)) // W 2/4: Medic boards Carriage
    val boardedCargo = vm.uiState.value.multiSnapshot.cellMeta[BoardCell(24, 7)]?.carriageCargo
    assertEquals(listOf(PieceType.PAWN, PieceType.MEDIC), boardedCargo)

    // Tap 1 selects Carriage (normal movement range)
    vm.onCellTap(BoardCell(24, 7))
    assertFalse(vm.uiState.value.isCarriageUnloadRange)

    // Tap 2 enters drop-off mode at index 0 (PAWN)
    vm.onCellTap(BoardCell(24, 7))
    assertTrue(vm.uiState.value.isCarriageUnloadRange)
    assertEquals(0, vm.uiState.value.carriageUnloadIndex)

    // Tap 3 cycles to index 1 (MEDIC)
    vm.onCellTap(BoardCell(24, 7))
    assertTrue(vm.uiState.value.isCarriageUnloadRange)
    assertEquals(1, vm.uiState.value.carriageUnloadIndex)

    // Tapping an unrelated non-dropoff cell cancels unload mode & selection
    vm.onCellTap(BoardCell(15, 0))
    assertFalse(vm.uiState.value.isCarriageUnloadRange)
    assertNull(vm.uiState.value.selectedCell)
    assertTrue(vm.uiState.value.legalMovesForSelection.isEmpty())

    // Re-enter dropoff mode, cycle to index 1 (MEDIC), and unload onto (23,7) -> deploys MEDIC!
    vm.onCellTap(BoardCell(24, 7)) // select
    vm.onCellTap(BoardCell(24, 7)) // dropoff idx 0
    vm.onCellTap(BoardCell(24, 7)) // dropoff idx 1 (MEDIC)
    vm.onCellTap(BoardCell(23, 7)) // unload onto empty (23,7)
    assertEquals(Piece(PieceColor.WHITE, PieceType.MEDIC), vm.uiState.value.multiSnapshot.board[23][7])
  }

  @Test
  fun expandedMedieval_outposts4x4_15sTicksAndCarryDropoffAndRecruitInsideKeepOnly() {
    // 1. Outpost spawn count (2 or 3), 4x4 size, far from Kingdoms, opposite side-wall dropoffs
    val snap2 = com.example.chess.MedievalCheckersEngine.initialMedievalSnapshot(outpostCount = 2)
    assertEquals(2, snap2.resourceOutposts.size)
    val snap3 = com.example.chess.MedievalCheckersEngine.initialMedievalSnapshot(outpostCount = 3)
    assertEquals(3, snap3.resourceOutposts.size)
    assertTrue(snap3.resourceOutposts.all { it.size == 4 && it.topLeft.row == 12 })

    // Opposite side-wall Resource Depots are strictly INSIDE Keep walls (cols 6 & 13)
    assertTrue(BoardCell(21, 6) in snap3.resourceDropoffs[PieceColor.WHITE]!!)
    assertTrue(BoardCell(22, 6) in snap3.resourceDropoffs[PieceColor.WHITE]!!)
    assertTrue(BoardCell(21, 13) in snap3.resourceDropoffs[PieceColor.WHITE]!!)
    assertTrue(BoardCell(22, 13) in snap3.resourceDropoffs[PieceColor.WHITE]!!)
    assertFalse(BoardCell(22, 4) in snap3.resourceDropoffs[PieceColor.WHITE]!!)
    assertTrue(BoardCell(5, 6) in snap3.resourceDropoffs[PieceColor.BLACK]!!)
    assertTrue(BoardCell(6, 6) in snap3.resourceDropoffs[PieceColor.BLACK]!!)
    assertTrue(BoardCell(5, 13) in snap3.resourceDropoffs[PieceColor.BLACK]!!)
    assertTrue(BoardCell(6, 13) in snap3.resourceDropoffs[PieceColor.BLACK]!!)
    assertFalse(BoardCell(4, 4) in snap3.resourceDropoffs[PieceColor.BLACK]!!)

    // 2. Outpost production: 15s -> 50%, 30s -> 100% -> 1 box, capped at 5 boxes
    var ticked = com.example.chess.MedievalCheckersEngine.tickResourceOutposts(snap3, 15_000L)
    assertEquals(0, ticked.resourceOutposts[0].boxes)
    assertEquals(50, ticked.resourceOutposts[0].progressPercent)

    ticked = com.example.chess.MedievalCheckersEngine.tickResourceOutposts(ticked, 15_000L)
    assertEquals(1, ticked.resourceOutposts[0].boxes)
    assertEquals(0, ticked.resourceOutposts[0].progressPercent)

    ticked = com.example.chess.MedievalCheckersEngine.tickResourceOutposts(ticked, 200_000L)
    assertEquals(5, ticked.resourceOutposts[0].boxes)
    assertEquals(0, ticked.resourceOutposts[0].progressPercent)

    // 3. Per-piece carry limits
    assertEquals(1, com.example.chess.MedievalCheckersEngine.carryCapacity(PieceType.PAWN))
    assertEquals(2, com.example.chess.MedievalCheckersEngine.carryCapacity(PieceType.ROOK))
    assertEquals(3, com.example.chess.MedievalCheckersEngine.carryCapacity(PieceType.KNIGHT))
    assertEquals(3, com.example.chess.MedievalCheckersEngine.carryCapacity(PieceType.BISHOP))
    assertEquals(2, com.example.chess.MedievalCheckersEngine.carryCapacity(PieceType.QUEEN))
    assertEquals(5, com.example.chess.MedievalCheckersEngine.carryCapacity(PieceType.CARRIAGE))
    assertEquals(1, com.example.chess.MedievalCheckersEngine.carryCapacity(PieceType.MEDIC))
    assertEquals(2, com.example.chess.MedievalCheckersEngine.carryCapacity(PieceType.ARCHER))

    // 4. Carriage steps into Outpost 1 (12..15, 0..3) holding 5 boxes, picks up all 5,
    // and delivers to White's inside left depot (22,6) -> +50 resource units (500 tenths)
    val grid = List(28) { MutableList<Piece?>(20) { null } }
    grid[26][10] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[1][10] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[16][2] = Piece(PieceColor.WHITE, PieceType.CARRIAGE)
    var harvestSnap = ticked.copy(board = grid.map { it.toList() }, cellMeta = emptyMap())

    val enterOutpost =
      MultiplayerChessEngine.legalMovesFrom(harvestSnap, BoardCell(16, 2)).first { it.to == BoardCell(14, 2) }
    harvestSnap = MultiplayerChessEngine.applyMove(harvestSnap, enterOutpost)
    assertEquals(5, harvestSnap.cellMeta[BoardCell(14, 2)]?.carriedBoxes)
    assertEquals(0, harvestSnap.resourceOutposts[0].boxes)

    val moveDiag =
      MultiplayerChessEngine.legalMovesFrom(harvestSnap, BoardCell(14, 2)).first { it.to == BoardCell(18, 6) }
    harvestSnap = MultiplayerChessEngine.applyMove(harvestSnap, moveDiag)
    val moveToDropoff =
      MultiplayerChessEngine.legalMovesFrom(harvestSnap, BoardCell(18, 6)).first { it.to == BoardCell(22, 6) }
    harvestSnap = MultiplayerChessEngine.applyMove(harvestSnap, moveToDropoff)
    assertEquals(0, harvestSnap.cellMeta[BoardCell(22, 6)]?.carriedBoxes ?: 0)
    assertEquals(500, harvestSnap.medievalResourcesTenths[PieceColor.WHITE]) // 5 boxes * 10 = 50.0 units

    // 5. Recruit costs & inside-Keep-only placement
    assertEquals(25, com.example.chess.MedievalRecruitOption.PAWN.costTenths)
    assertEquals(25, com.example.chess.MedievalRecruitOption.KNIGHT.costTenths)
    assertEquals(50, com.example.chess.MedievalRecruitOption.ROOK.costTenths)
    assertEquals(50, com.example.chess.MedievalRecruitOption.BISHOP.costTenths)
    assertEquals(50, com.example.chess.MedievalRecruitOption.CARRIAGE.costTenths)
    assertEquals(50, com.example.chess.MedievalRecruitOption.ARCHER.costTenths)
    assertEquals(75, com.example.chess.MedievalRecruitOption.MEDIC.costTenths)
    assertEquals(150, com.example.chess.MedievalRecruitOption.QUEEN.costTenths)

    // Cannot place outside Kingdom walls (e.g., (16, 9) or inside Black Keep (5, 8))
    assertNull(
      MultiplayerChessEngine.executeMedievalRecruit(
        harvestSnap,
        com.example.chess.MedievalRecruitOption.QUEEN,
        BoardCell(16, 9),
      )
    )
    assertNull(
      MultiplayerChessEngine.executeMedievalRecruit(
        harvestSnap,
        com.example.chess.MedievalRecruitOption.QUEEN,
        BoardCell(5, 8),
      )
    )

    // Can place inside White Keep walls at (22, 9) for 15 resource units (50.0 - 15.0 = 35.0)
    val recruited =
      MultiplayerChessEngine.executeMedievalRecruit(
        harvestSnap,
        com.example.chess.MedievalRecruitOption.QUEEN,
        BoardCell(22, 9),
      )!!
    assertEquals(Piece(PieceColor.WHITE, PieceType.QUEEN), recruited.board[22][9])
    assertEquals(350, recruited.medievalResourcesTenths[PieceColor.WHITE])
  }

  @Test
  fun codingStudio_manualHasOver10CommandsAndAutoBuildsMultiLaneTimeline() {
    assertTrue(com.example.studio.ChessCodeManual.entries.size > 10)
    assertTrue(com.example.studio.ChessCodeManual.examples.size >= 4)

    val script =
      """
        name Eclipse Pulse
        cooldown 3
        mode target 2
        move ortho 4
        move knight
        frame impact crimson
        vfx encircle gold 3 target 90
        wait 180
        skill dash 5
        vfx expand cyan 600 frozen
        skill freeze enemy 1 2
      """.trimIndent()
    val compiled = com.example.studio.ChessCodeCompiler.compile(script)
    assertTrue(compiled.isValid)
    assertTrue(compiled.diagnostics.isEmpty())
    assertEquals("Eclipse Pulse", compiled.name)
    assertTrue(compiled.hasMovementOverride)
    assertTrue(compiled.movement.slideOrthogonal)
    assertTrue(compiled.movement.knightLeaps)
    assertEquals(4, compiled.movement.maxSlideSteps)

    val clips = compiled.ability.timelineClips
    assertEquals(5, clips.size)
    assertTrue(clips.any { it.category == TimelineCategory.FRAME_EFFECT && it.laneIndex == 0 })
    assertTrue(clips.any { it.category == TimelineCategory.EFFECT && it.laneIndex == 1 })
    assertTrue(clips.any { it.category == TimelineCategory.SKILL && it.laneIndex == 2 })

    // wait 180 shifts subsequent skill clip startMs past 180ms
    val dashClip = clips.first { it.skillKind == TimelineSkillKind.DASH }
    assertTrue(dashClip.startMs >= 180)
  }

  @Test
  fun codingStudio_universalAdaptation_grantsMovementAndSkillsOutsideArcaneMode() {
    val vm = ChessViewModel()
    vm.setEarlyAccessEnabled(true)
    vm.updateCodingDraft(
      """
        name Knight Wing
        cooldown 1
        mode target
        move knight
        frame invert
        vfx pop emerald
        skill elim 1
      """.trimIndent()
    )
    vm.saveUniversalAdaptation(
      code = vm.uiState.value.codingDraftCode,
      target = com.example.studio.AdaptationTargetType.PAWN,
    )

    // Universal movement adaptation applies to standard Pawns even without Arcane Mode!
    assertFalse(vm.uiState.value.arcaneMode)
    // Tap White's e2 Pawn (6, 4) -> can leap like a Knight to f4 (4, 5) & d4 (4, 3) & c3 (5, 2)
    vm.onCellTap(BoardCell(6, 4))
    val legalTargets = vm.uiState.value.legalMovesForSelection.map { it.to }.toSet()
    assertTrue(BoardCell(4, 5) in legalTargets)
    assertTrue(BoardCell(4, 3) in legalTargets)
    assertTrue(BoardCell(5, 2) in legalTargets)

    // Long-holding Pawn opens radial menu with universal coded ability even outside Arcane Mode
    vm.onPieceLongHold(BoardCell(6, 4))
    assertEquals(BoardCell(6, 4), vm.uiState.value.abilityMenuCell)
    val ab = vm.uiState.value.universalAbilitiesFor(PieceType.PAWN).single()
    vm.startOrCastCustomSkill(ab)
    val targeting = vm.uiState.value.pendingTargeting as PendingTargeting.CustomSkillTarget
    // Target Black's e7 Pawn (1, 4) and eliminate it universally
    assertTrue(BoardCell(1, 4) in targeting.validCells)
    vm.onCellTap(BoardCell(1, 4))
    assertNull(vm.uiState.value.multiSnapshot.board[1][4])
    assertNotNull(vm.uiState.value.multiSnapshot.lastCustomSkillVfx)
  }

  @Test
  fun codingStudio_toggleDeleteAndApplyToCustomModel_updatesStateAndCustomPiece() {
    val vm = ChessViewModel()
    vm.setEarlyAccessEnabled(true)
    vm.exportCustomModel("Cyber Rook")
    val modelId = vm.uiState.value.customModels.single().id

    val code =
      """
        name Cyber Dash
        cooldown 2
        mode target
        move ortho 5
        vfx beam gold 90
        skill dash 5
      """.trimIndent()
    vm.saveUniversalAdaptation(code, com.example.studio.AdaptationTargetType.KING)
    val saved = vm.uiState.value.universalAdaptations.single()
    assertEquals("Cyber Dash", saved.name)
    assertEquals(com.example.studio.AdaptationTargetType.KING, saved.targetType)
    assertTrue(saved.enabled)
    assertEquals(1, vm.uiState.value.universalAbilitiesFor(PieceType.KING).size)

    // Toggle off -> King loses universal adaptation
    vm.toggleUniversalAdaptation(saved.id)
    assertFalse(vm.uiState.value.universalAdaptations.single().enabled)
    assertTrue(vm.uiState.value.universalAbilitiesFor(PieceType.KING).isEmpty())

    // Apply coded script directly to a CustomPieceModel
    vm.applyCodingToCustomModel(modelId, code)
    val updatedModel = vm.uiState.value.customModels.single()
    assertTrue(updatedModel.movement.slideOrthogonal)
    assertEquals(5, updatedModel.movement.maxSlideSteps)
    assertEquals(1, updatedModel.assignedAbilityIds.size)

    // Delete adaptation
    vm.deleteUniversalAdaptation(saved.id)
    assertTrue(vm.uiState.value.universalAdaptations.isEmpty())
  }

  @Test
  fun codingStudio_inCodeTiming0To999MsAnd0To9999Sec_and77CommandsWithoutModeling() {
    // 77 documented commands (over 20+ new skill, movement, loop, VFX, and frame commands)
    assertTrue(com.example.studio.ChessCodeManual.entries.size >= 70)
    assertTrue(com.example.studio.ChessCodeManual.entries.none { it.category == "Form" })

    val script =
      """
        craft skill
        name Chrono Tempest
        adapt knight
        cooldown 2
        mode target
        move omni 3
        move ray -1 2 3
        at 500ms
        frame slash crimson
        dur 750ms
        vfx lightning cyan 3
        loop 2 vfx slash gold 2
        @2.5s vfx meteor orange 4
        @10s skill chain 3
        at 9999s
        vfx nova white 2
      """.trimIndent()
    val compiled = com.example.studio.ChessCodeCompiler.compile(script)
    assertTrue(compiled.diagnostics.toString(), compiled.isValid)
    assertEquals(com.example.studio.CodingFocusMode.SKILL, compiled.focusModeHint)
    assertEquals(com.example.studio.AdaptationTargetType.KNIGHT, compiled.targetTypeHint)
    assertTrue(compiled.movement.slideOrthogonal)
    assertTrue(compiled.movement.slideDiagonal)
    assertEquals(1, compiled.movement.customRays.size)

    val lightning = compiled.ability.timelineClips.first { it.effectKind == com.example.studio.TimelineEffectKind.LIGHTNING }
    assertEquals(500, lightning.startMs)
    assertEquals(750, lightning.durationMs)
    assertEquals(2, compiled.ability.timelineClips.count { it.effectKind == com.example.studio.TimelineEffectKind.SLASH })

    val chain = compiled.ability.timelineClips.first { it.skillKind == TimelineSkillKind.CHAIN }
    assertEquals(10_000, chain.startMs)

    val lateNova = compiled.ability.timelineClips.first { it.effectKind == com.example.studio.TimelineEffectKind.NOVA }
    assertEquals(9_999_000, lateNova.startMs)
    assertTrue(compiled.ability.totalTimelineMs >= 9_999_000)

    // Modeling (`form` / `part`) is removed from Coding and emits a diagnostic
    val legacyForm = com.example.studio.ChessCodeCompiler.compile("form crown gold\npart diamond 50 30 14 gold")
    assertFalse(legacyForm.diagnostics.isEmpty())

    // Invalid >999ms literal triggers diagnostic
    val bad = com.example.studio.ChessCodeCompiler.compile("at 1500ms\nskill elim 1")
    assertFalse(bad.diagnostics.isEmpty())
  }

  @Test
  fun codingStudio_skillAndMovementModes_newMovementAndSkillCodesExecuteCleanly() {
    val vm = ChessViewModel()
    vm.setEarlyAccessEnabled(true)
    assertTrue(vm.uiState.value.customModels.isEmpty())

    // 1. Focus mode switching preserves separate Skill Making & Movement Making drafts
    vm.selectCodingFocusMode(com.example.studio.CodingFocusMode.SKILL)
    vm.updateCodingDraft("craft skill\nname Custom Skill\nskill snipe 5")
    vm.selectCodingFocusMode(com.example.studio.CodingFocusMode.MOVEMENT)
    assertEquals(com.example.studio.CodingFocusMode.MOVEMENT, vm.uiState.value.codingFocusMode)
    val moveCode =
      """
        craft movement
        name Hopper Vanguard
        adapt pawn
        move ortho 4
        move hopper
        move camel
        move zebra
        move phase
        move mirror -1 2
      """.trimIndent()
    vm.updateCodingDraft(moveCode)
    vm.selectCodingFocusMode(com.example.studio.CodingFocusMode.SKILL)
    assertTrue(vm.uiState.value.codingDraftCode.contains("skill snipe 5"))
    vm.selectCodingFocusMode(com.example.studio.CodingFocusMode.MOVEMENT)
    assertTrue(vm.uiState.value.codingDraftCode.contains("move hopper"))

    // 2. Saving a Movement adaptation does NOT create CustomPieceModels and applies leaps/hopper/mirror to Pawns
    vm.saveUniversalAdaptation(moveCode, com.example.studio.AdaptationTargetType.ALL)
    val ad = vm.uiState.value.universalAdaptations.single()
    assertEquals(com.example.studio.CodingFocusMode.MOVEMENT, ad.focusMode)
    assertEquals(com.example.studio.AdaptationTargetType.PAWN, ad.targetType)
    assertTrue(vm.uiState.value.customModels.isEmpty())

    // White c2 pawn at (6,2) gains Camel (3,1) -> (3,3), Zebra (3,2) -> (3,4), Mirror (-1,2) -> (5,4) & (5,0)
    vm.onCellTap(BoardCell(6, 2))
    val legal = vm.uiState.value.legalMovesForSelection.map { it.to }.toSet()
    assertTrue(BoardCell(3, 3) in legal)
    assertTrue(BoardCell(3, 4) in legal)
    assertTrue(BoardCell(5, 4) in legal)
    assertTrue(BoardCell(5, 0) in legal)

    // 3. Test Cannon Hopper + Phase-Through preview rules on board
    val hopperGrid = List(8) { MutableList<Piece?>(8) { null } }
    hopperGrid[4][4] = Piece(PieceColor.WHITE, PieceType.ROOK)
    hopperGrid[4][2] = Piece(PieceColor.WHITE, PieceType.PAWN) // screen
    hopperGrid[4][0] = Piece(PieceColor.BLACK, PieceType.KNIGHT) // behind screen
    val hopperCompiled = com.example.studio.ChessCodeCompiler.compile("craft movement\nmove hopper\nmove phase\nmove range 6")
    val previewSquares =
      com.example.studio.OwnThingsRepository.computeMovementPreview(
        profile = hopperCompiled.movement,
        origin = BoardCell(4, 4),
        board = hopperGrid.map { it.toList() },
        moverColor = PieceColor.WHITE,
      )
    assertTrue(BoardCell(4, 0) in previewSquares)

    // 4. Test new Skill Making abilities in MultiplayerChessEngine: SNIPE, METEOR, BLINK_KILL, SHATTER, EXECUTE, SHOCKWAVE, VORTEX, RALLY, RECALL
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[6][4] = Piece(PieceColor.WHITE, PieceType.QUEEN)
    grid[7][0] = Piece(PieceColor.WHITE, PieceType.ROOK)
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)
    grid[2][4] = Piece(PieceColor.BLACK, PieceType.PAWN)
    grid[2][5] = Piece(PieceColor.BLACK, PieceType.BARRICADE)
    grid[3][3] = Piece(PieceColor.BLACK, PieceType.BISHOP)
    grid[4][4] = Piece(PieceColor.BLACK, PieceType.KNIGHT)

    val base = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P, arcaneMode = false)
    val snap =
      base.copy(
        board = grid.map { it.toList() },
        snapshot2P = base.snapshot2P?.copy(board = grid.map { it.toList() }),
      )

    val executeCompiled =
      com.example.studio.ChessCodeCompiler.compile(
        """
          craft skill
          name Precision Shatter
          cooldown 1
          mode target
          skill shatter 1
          skill execute 1
          skill recall
        """.trimIndent(),
      )
    val afterExec =
      MultiplayerChessEngine.executeCustomPieceAbility(
        state = snap,
        pieceCell = BoardCell(6, 4),
        ability = executeCompiled.ability,
        pickedTargets = listOf(BoardCell(2, 5), BoardCell(3, 3), BoardCell(7, 0)),
        allowUniversal = true,
      )!!
    assertNull(afterExec.board[2][5]) // barricade shattered
    assertNull(afterExec.board[3][3]) // bishop executed
    assertNull(afterExec.board[7][0]) // rook recalled next to queen

    val blinkCompiled =
      com.example.studio.ChessCodeCompiler.compile(
        """
          craft skill
          name Blink Assault
          cooldown 0
          mode target
          skill blink_kill 4
        """.trimIndent(),
      )
    val afterBlink =
      MultiplayerChessEngine.executeCustomPieceAbility(
        state = afterExec,
        pieceCell = BoardCell(6, 4),
        ability = blinkCompiled.ability,
        pickedTargets = listOf(BoardCell(4, 4)),
        allowUniversal = true,
      )!!
    assertNull(afterBlink.board[6][4])
    assertEquals(Piece(PieceColor.WHITE, PieceType.QUEEN), afterBlink.board[4][4])
  }

  @Test
  fun codingStudio_autoGuide_predictsByLettersAcrossCommandsArgsAndFocusModes() {
    // 1. Typing "cr" -> "craft skill", and "mo" -> "move ortho 4" when in MOVEMENT focus
    val cr = com.example.studio.ChessCodeAutoGuide.predict("cr", 2)!!
    assertEquals("aft skill", cr.ghostSuffix)
    assertEquals("craft skill", cr.fullLineCompletion)
    val movFocus = com.example.studio.ChessCodeAutoGuide.predict("mo", 2, focusMode = com.example.studio.CodingFocusMode.MOVEMENT)!!
    assertTrue(movFocus.fullLineCompletion.startsWith("move"))

    // 2. Typing new movement & skill keywords
    val cam = com.example.studio.ChessCodeAutoGuide.predict("move ca", 7, focusMode = com.example.studio.CodingFocusMode.MOVEMENT)!!
    assertEquals("mel", cam.ghostSuffix)
    assertEquals("move camel", cam.fullLineCompletion)

    val sn = com.example.studio.ChessCodeAutoGuide.predict("skill sn", 8, focusMode = com.example.studio.CodingFocusMode.SKILL)!!
    assertTrue(sn.ghostSuffix.startsWith("ipe"))
    assertTrue(sn.fullLineCompletion.startsWith("skill snipe"))

    // 3. Typing contextual color argument "vfx slash cr" -> predicts "imson" -> "vfx slash crimson"
    val sl = com.example.studio.ChessCodeAutoGuide.predict("vfx slash cr", 12)!!
    assertEquals("imson", sl.ghostSuffix)
    assertEquals("vfx slash crimson", sl.fullLineCompletion)

    // 4. Inline timestamp prefix "@500ms sk" -> predicts "ill..." after timestamp!
    val ts = com.example.studio.ChessCodeAutoGuide.predict("@500ms sk", 9)!!
    assertTrue(ts.ghostSuffix.startsWith("ill"))
    assertTrue(ts.fullLineCompletion.startsWith("@500ms skill"))

    // 5. Blank or comment line returns null cleanly, and mid-line cursor skips inline injection
    assertNull(com.example.studio.ChessCodeAutoGuide.predict("# move", 6))
    assertNull(com.example.studio.ChessCodeAutoGuide.predict("move ortho 4", 4))
  }

  @Test
  fun brilliantMoveDetector_detectsCheckSacrifice_andSkipsOrdinaryMove() {
    // Ordinary opening pawn move e2 -> e4 is NOT brilliant
    val start = MultiplayerChessEngine.initialSnapshot(GameMode.DUEL_2P)
    val e4 = MultiplayerChessEngine.legalMovesFrom(start, BoardCell(6, 4)).first { it.to == BoardCell(4, 4) }
    val afterE4 = MultiplayerChessEngine.applyMove(start, e4)
    assertNull(com.example.chess.BrilliantMoveDetector.evaluateMove(start, afterE4, e4, 1L))

    // Construct a classic Bxf7+ sacrifice where Bishop captures f7 giving check while attacked by Black King
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[4][2] = Piece(PieceColor.WHITE, PieceType.BISHOP) // c4
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.KING)   // e8
    grid[1][5] = Piece(PieceColor.BLACK, PieceType.PAWN)   // f7
    val setup =
      start.copy(
        board = grid.map { it.toList() },
        snapshot2P = start.snapshot2P?.copy(board = grid.map { it.toList() }),
      )
    val bxf7 = MultiplayerChessEngine.legalMovesFrom(setup, BoardCell(4, 2)).first { it.to == BoardCell(1, 5) }
    val afterBxf7 = MultiplayerChessEngine.applyMove(setup, bxf7)
    val ev = com.example.chess.BrilliantMoveDetector.evaluateMove(setup, afterBxf7, bxf7, 7L)
    assertNotNull("Expected Bxf7+ check sacrifice to be detected as Brilliant (!!)", ev)
    assertEquals(BoardCell(1, 5), ev!!.cell)
    assertEquals(PieceColor.WHITE, ev.color)
    assertEquals(PieceType.BISHOP, ev.piece.type)
    assertTrue(ev.reason.contains("Sacrifice", ignoreCase = true))
  }

  @Test
  fun matchOverviewAndStats_trackFoolsMateAndReopenAndUndoCleanly() {
    val vm = ChessViewModel()
    // Play Fool's Mate: 1. f3 e5 2. g4 Qh4#
    vm.onCellTap(BoardCell(6, 5)); vm.onCellTap(BoardCell(5, 5))
    vm.onCellTap(BoardCell(1, 4)); vm.onCellTap(BoardCell(3, 4))
    vm.onCellTap(BoardCell(6, 6)); vm.onCellTap(BoardCell(4, 6))
    vm.onCellTap(BoardCell(0, 3)); vm.onCellTap(BoardCell(4, 7))

    val st = vm.uiState.value
    assertTrue(st.multiSnapshot.isTerminal)
    assertTrue("Overview should auto-open after Checkmate", st.showMatchOverview)
    assertEquals(4, st.matchStats.totalMoves)
    assertEquals(2, st.matchStats.movesByColor[PieceColor.WHITE])
    assertEquals(2, st.matchStats.movesByColor[PieceColor.BLACK])
    assertEquals(1, st.matchStats.totalChecks())
    assertTrue(st.matchStats.matchEndTimeMs >= st.matchStats.matchStartTimeMs)

    // Dismiss and reopen Overview
    vm.dismissMatchOverview()
    assertFalse(vm.uiState.value.showMatchOverview)
    vm.openMatchOverview()
    assertTrue(vm.uiState.value.showMatchOverview)

    // Undo restores non-terminal state, closes Overview, and reverts move count
    vm.undoMove()
    val afterUndo = vm.uiState.value
    assertFalse(afterUndo.multiSnapshot.isTerminal)
    assertFalse(afterUndo.showMatchOverview)
    assertEquals(3, afterUndo.matchStats.totalMoves)
  }
}
