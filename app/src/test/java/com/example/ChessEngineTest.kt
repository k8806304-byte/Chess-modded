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
  fun gameModes_removed3PAndMedieval_addedJuggernaut() {
    val names = GameMode.entries.map { it.name }.toSet()
    assertFalse("DUEL_3P" in names)
    assertFalse("MEDIEVAL" in names)
    assertTrue("JUGGERNAUT" in names)
    assertTrue("CHECKERS" in names)
  }

  @Test
  fun juggernautPhase1_rookMovement_5Hp_cannotAttack_whiteDeals1DamagePerHit() {
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.JUGGERNAUT)
    assertEquals(8, snap.gridSizeRows)
    assertEquals(8, snap.gridCols)
    val bossStart = BoardCell(0, 4)
    assertEquals(Piece(PieceColor.BLACK, PieceType.JUGGERNAUT), snap.board[0][4])
    assertEquals(5, snap.cellMeta[bossStart]?.hp)

    // Place a White Queen at (3, 4) attacking the boss on the open e-file (leave (7,3),(6,2),(6,3) open for bounce-back path)
    val grid = snap.board.map { it.toMutableList() }.toMutableList()
    grid[3][4] = Piece(PieceColor.WHITE, PieceType.QUEEN)
    grid[7][3] = null
    grid[6][2] = null
    grid[6][3] = null
    grid[6][4] = null
    snap = snap.copy(board = grid.map { it.toList() })

    // White hits boss -> HP 5 -> 4, boss stays, White Queen stays at (3,4) in Phase 1
    val hit1 = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(3, 4)).first { it.to == bossStart }
    snap = MultiplayerChessEngine.applyMove(snap, hit1)
    assertEquals(PieceColor.BLACK, snap.turn)
    assertEquals(4, snap.cellMeta[bossStart]?.hp)
    assertEquals(PieceType.JUGGERNAUT, snap.board[0][4]?.type)
    assertEquals(PieceType.QUEEN, snap.board[3][4]?.type)

    // Boss uses Rook movement ONLY in Phase 1, CANNOT capture White Queen at (3,4), cannot move diagonally
    val bossMoves = MultiplayerChessEngine.legalMovesFrom(snap, bossStart).map { it.to }.toSet()
    assertTrue(BoardCell(1, 4) in bossMoves)
    assertTrue(BoardCell(2, 4) in bossMoves)
    assertTrue(BoardCell(0, 0) in bossMoves)
    assertFalse(BoardCell(3, 4) in bossMoves) // Cannot attack
    assertFalse(BoardCell(1, 5) in bossMoves) // No diagonal Rook move
    assertFalse(BoardCell(1, 3) in bossMoves)

    // Move Phase 1 Boss to (0, 2) so we can verify Phase 2 awakening teleports it cleanly to middle top (0, 4)
    val slideToC8 = MultiplayerChessEngine.legalMovesFrom(snap, bossStart).first { it.to == BoardCell(0, 2) }
    snap = MultiplayerChessEngine.applyMove(snap, slideToC8)
    assertEquals(PieceType.JUGGERNAUT, snap.board[0][2]?.type)
    // Reposition Queen to (3, 2) for remaining Phase 1 hits
    val queenMoveGrid = snap.board.map { it.toMutableList() }.toMutableList()
    queenMoveGrid[3][4] = null
    queenMoveGrid[3][2] = Piece(PieceColor.WHITE, PieceType.QUEEN)
    snap = snap.copy(board = queenMoveGrid.map { it.toList() })

    assertTrue(snap.arcaneMode)

    // Hit 4 more times -> Phase 1 defeated (4->0) -> awakens Phase 2 (Apotheosis, 3 HP) at center-displaced (3,4) & stationary!
    val apotheosisHome = com.example.chess.JuggernautEngine.APOTHEOSIS_HOME_CELL
    assertEquals(BoardCell(3, 4), apotheosisHome)
    repeat(4) {
      snap = snap.copy(turn = PieceColor.WHITE)
      val hit = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(3, 2)).first { it.to == BoardCell(0, 2) }
      snap = MultiplayerChessEngine.applyMove(snap, hit)
    }
    assertNull(snap.winner)
    assertEquals(2, snap.juggernautPhase)
    assertEquals(PieceType.JUGGERNAUT, snap.board[3][4]?.type)
    assertNull(snap.board[0][2])
    assertEquals(3, snap.cellMeta[apotheosisHome]?.hp)
    // Phase 2 Apotheosis is stationary on Black's turn
    assertTrue(MultiplayerChessEngine.legalMovesFrom(snap.copy(turn = PieceColor.BLACK), apotheosisHome).isEmpty())

    // Queen at (3, 2) lands 1st Phase 2 hit on (3, 4) -> Boss HP 3 -> 2 and Queen bounces back to home cell (7, 3)!
    snap = snap.copy(turn = PieceColor.WHITE)
    val p2Hit1 = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(3, 2)).first { it.to == apotheosisHome }
    snap = MultiplayerChessEngine.applyMove(snap, p2Hit1)
    assertEquals(2, snap.cellMeta[apotheosisHome]?.hp)
    assertNull(snap.board[3][2])
    assertEquals(PieceType.QUEEN, snap.board[7][3]?.type)

    // Walk Queen (7,3)->(3,3)->(3,4) for 2nd hit -> HP 2 -> 1 and bounced back to (7,3) again
    snap = snap.copy(turn = PieceColor.WHITE)
    snap = MultiplayerChessEngine.applyMove(
      snap,
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(7, 3)).first { it.to == BoardCell(3, 3) },
    )
    snap = snap.copy(turn = PieceColor.WHITE)
    snap = MultiplayerChessEngine.applyMove(
      snap,
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(3, 3)).first { it.to == apotheosisHome },
    )
    assertEquals(1, snap.cellMeta[apotheosisHome]?.hp)
    assertEquals(PieceType.QUEEN, snap.board[7][3]?.type)

    // Walk Queen (7,3)->(3,3)->(3,4) for 3rd Phase 2 hit (1->0) -> Awakens Phase 3 (Imperfect Fallen, 1 HP, 5 non-regenerating dodges)!
    snap = snap.copy(turn = PieceColor.WHITE)
    snap = MultiplayerChessEngine.applyMove(
      snap,
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(7, 3)).first { it.to == BoardCell(3, 3) },
    )
    snap = snap.copy(turn = PieceColor.WHITE)
    snap = MultiplayerChessEngine.applyMove(
      snap,
      MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(3, 3)).first { it.to == apotheosisHome },
    )
    assertNull(snap.winner)
    assertEquals(3, snap.juggernautPhase)
    assertEquals(1, snap.cellMeta[apotheosisHome]?.hp)
    assertEquals(5, snap.juggernautDodgesRemaining)
    assertEquals(PieceType.QUEEN, snap.board[7][3]?.type)

    // Verify all 5 Phase 3 dodges side-step Boss, let attacker occupy Boss's old square, and NEVER regenerate; 6th hit wins!
    var bossCell = com.example.chess.JuggernautEngine.findBossCell(snap.board)!!
    var queenCell = BoardCell(7, 3)
    for (dodgeNum in 1..5) {
      // Position White Queen cleanly along rank/file/diag or just move Queen directly onto a clear line to bossCell via clean board move:
      val attackMove = MultiplayerChessEngine.legalMovesFrom(snap.copy(turn = PieceColor.WHITE), queenCell).firstOrNull { it.to == bossCell }
        ?: run {
          // Step Queen to a shared rank/file first if needed, then hit
          val prep = MultiplayerChessEngine.legalMovesFrom(snap.copy(turn = PieceColor.WHITE), queenCell)
            .first { cand ->
              cand.to.row == bossCell.row || cand.to.col == bossCell.col ||
                kotlin.math.abs(cand.to.row - bossCell.row) == kotlin.math.abs(cand.to.col - bossCell.col)
            }
          snap = MultiplayerChessEngine.applyMove(snap.copy(turn = PieceColor.WHITE), prep)
          queenCell = prep.to
          MultiplayerChessEngine.legalMovesFrom(snap.copy(turn = PieceColor.WHITE), queenCell).first { it.to == bossCell }
        }
      snap = MultiplayerChessEngine.applyMove(snap.copy(turn = PieceColor.WHITE), attackMove)
      assertNull(snap.winner)
      assertEquals(5 - dodgeNum, snap.juggernautDodgesRemaining)
      assertEquals(PieceType.QUEEN, snap.board[bossCell.row][bossCell.col]?.type)
      val newBoss = com.example.chess.JuggernautEngine.findBossCell(snap.board)!!
      assertTrue(newBoss != bossCell)
      assertEquals(1, snap.cellMeta[newBoss]?.hp)
      assertNotNull(snap.lastJuggernautDodgeVfx)
      queenCell = bossCell
      bossCell = newBoss
    }
    assertEquals(0, snap.juggernautDodgesRemaining)

    // Wait a turn to confirm dodges NEVER regenerate
    snap = snap.copy(turn = PieceColor.WHITE)
    val finalAttack = MultiplayerChessEngine.legalMovesFrom(snap, queenCell).firstOrNull { it.to == bossCell }
      ?: run {
        val prep = MultiplayerChessEngine.legalMovesFrom(snap, queenCell)
          .first { cand -> cand.to.row == bossCell.row || cand.to.col == bossCell.col }
        snap = MultiplayerChessEngine.applyMove(snap, prep)
        queenCell = prep.to
        MultiplayerChessEngine.legalMovesFrom(snap.copy(turn = PieceColor.WHITE), queenCell).first { it.to == bossCell }
      }
    snap = MultiplayerChessEngine.applyMove(snap.copy(turn = PieceColor.WHITE), finalAttack)
    assertEquals(PieceColor.WHITE, snap.winner)
    assertEquals(PieceType.QUEEN, snap.board[bossCell.row][bossCell.col]?.type)
  }

  @Test
  fun juggernautPhase1_unstableOrb_stunsWithin2Cells_andTetherDisconnectsBeyondRange2() {
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.JUGGERNAUT)
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.JUGGERNAUT)
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[2][3] = Piece(PieceColor.WHITE, PieceType.PAWN) // dist from (3,3) = 1 (inside range 2)
    grid[5][5] = Piece(PieceColor.WHITE, PieceType.ROOK) // dist from (3,3) = 2 (edge of range 2)
    grid[6][6] = Piece(PieceColor.WHITE, PieceType.KNIGHT) // dist from (3,3) = 3 (OUTSIDE debuffed range 2)
    snap =
      snap.copy(
        board = grid.map { it.toList() },
        cellMeta = mapOf(BoardCell(0, 4) to com.example.chess.PieceMeta(hp = 5)),
        turn = PieceColor.BLACK,
      )

    val afterOrb =
      com.example.chess.JuggernautEngine.executeUnstableOrb(snap, BoardCell(3, 3), kotlin.random.Random(7))!!
    assertEquals(BoardCell(3, 3), afterOrb.activeOrbCell)
    assertTrue(BoardCell(2, 3) in afterOrb.orbTetheredCells)
    assertTrue(BoardCell(5, 5) in afterOrb.orbTetheredCells)
    assertFalse(BoardCell(6, 6) in afterOrb.orbTetheredCells)
    val stunA = afterOrb.cellMeta[BoardCell(2, 3)]?.stunTurns ?: 0
    val stunB = afterOrb.cellMeta[BoardCell(5, 5)]?.stunTurns ?: 0
    assertTrue(stunA in 2..6)
    assertTrue(stunB in 2..6)
    assertEquals(0, afterOrb.cellMeta[BoardCell(6, 6)]?.stunTurns ?: 0)
    assertTrue(MultiplayerChessEngine.legalMovesFrom(afterOrb, BoardCell(2, 3)).isEmpty())
    assertTrue(MultiplayerChessEngine.legalMovesFrom(afterOrb, BoardCell(6, 6)).isNotEmpty())

    // Simulate Rook finishing stun while Pawn is STILL tethered -> Orb stays alive at (3,3)!
    val partialMeta = afterOrb.cellMeta.toMutableMap()
    partialMeta[BoardCell(5, 5)] = partialMeta[BoardCell(5, 5)]!!.copy(stunTurns = 0)
    val partialSnap = afterOrb.copy(cellMeta = partialMeta, turn = PieceColor.WHITE)
    val escapeMove =
      MultiplayerChessEngine.legalMovesFrom(partialSnap, BoardCell(5, 5)).first { it.to == BoardCell(5, 7) }
    val afterEscape = MultiplayerChessEngine.applyMove(partialSnap, escapeMove)
    assertFalse(BoardCell(5, 7) in afterEscape.orbTetheredCells)
    assertTrue(BoardCell(2, 3) in afterEscape.orbTetheredCells)
    assertEquals(BoardCell(3, 3), afterEscape.activeOrbCell)
    assertNotNull(afterEscape.lastOrbDisconnectVfx)

    // Once ALL tendrils expire, the Orb disappears!
    val finalMeta = afterEscape.cellMeta.toMutableMap()
    finalMeta[BoardCell(2, 3)] = finalMeta[BoardCell(2, 3)]!!.copy(stunTurns = 1)
    val oneTurnLeft = afterEscape.copy(cellMeta = finalMeta, turn = PieceColor.WHITE)
    val harmlessMove =
      MultiplayerChessEngine.legalMovesFrom(oneTurnLeft, BoardCell(6, 6)).first()
    val afterAllDone = MultiplayerChessEngine.applyMove(oneTurnLeft, harmlessMove)
    assertTrue(afterAllDone.orbTetheredCells.isEmpty())
    assertNull(afterAllDone.activeOrbCell)
  }

  @Test
  fun juggernautPhase1_whiteCapturingOrb_clearsOrbAndReleasesAllStuns() {
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.JUGGERNAUT)
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.JUGGERNAUT)
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[2][3] = Piece(PieceColor.WHITE, PieceType.ROOK)   // stunned by Orb at (3,3)
    grid[5][5] = Piece(PieceColor.WHITE, PieceType.BISHOP) // stunned by Orb at (3,3)
    grid[6][4] = Piece(PieceColor.WHITE, PieceType.PAWN)   // dist 3 from (3,3) -> unstunned
    snap =
      snap.copy(
        board = grid.map { it.toList() },
        cellMeta = mapOf(BoardCell(0, 4) to com.example.chess.PieceMeta(hp = 5)),
        turn = PieceColor.BLACK,
      )

    var afterOrb =
      com.example.chess.JuggernautEngine.executeUnstableOrb(snap, BoardCell(3, 3), kotlin.random.Random(5))!!
    assertEquals(BoardCell(3, 3), afterOrb.activeOrbCell)
    assertTrue((afterOrb.cellMeta[BoardCell(2, 3)]?.stunTurns ?: 0) in 2..6)
    assertTrue((afterOrb.cellMeta[BoardCell(5, 5)]?.stunTurns ?: 0) in 2..6)
    assertEquals(0, afterOrb.cellMeta[BoardCell(6, 4)]?.stunTurns ?: 0)

    // Unstunned White Pawn double-pushes (6,4) -> (4,4), then captures activeOrbCell at (3,3) diagonally!
    val push2 =
      MultiplayerChessEngine.legalMovesFrom(afterOrb, BoardCell(6, 4)).first { it.to == BoardCell(4, 4) }
    afterOrb = MultiplayerChessEngine.applyMove(afterOrb, push2).copy(turn = PieceColor.WHITE)

    val captureOrbMove =
      MultiplayerChessEngine.legalMovesFrom(afterOrb, BoardCell(4, 4)).first { it.to == BoardCell(3, 3) }
    val afterCapture = MultiplayerChessEngine.applyMove(afterOrb, captureOrbMove)

    assertNull(afterCapture.activeOrbCell)
    assertTrue(afterCapture.orbTetheredCells.isEmpty())
    assertNotNull(afterCapture.lastOrbDisconnectVfx)
    assertEquals(PieceType.PAWN, afterCapture.board[3][3]?.type)
    assertEquals(0, afterCapture.cellMeta[BoardCell(2, 3)]?.stunTurns ?: 0)
    assertEquals(0, afterCapture.cellMeta[BoardCell(5, 5)]?.stunTurns ?: 0)
  }

  @Test
  fun juggernautPhase1_eater_devoursRange2_sparesKing_andWithersFor3Seconds() {
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.JUGGERNAUT)
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.JUGGERNAUT)
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.ROOK)
    grid[4][4] = Piece(PieceColor.WHITE, PieceType.PAWN)   // dist 0 from (4,4) -> devoured & Withered
    grid[2][2] = Piece(PieceColor.WHITE, PieceType.KNIGHT) // dist 2 from (4,4) -> devoured & Withered
    grid[3][3] = Piece(PieceColor.WHITE, PieceType.BISHOP) // dist 1 from (4,4), has secondLife -> shield broken, stays alive
    grid[5][5] = Piece(PieceColor.WHITE, PieceType.KING)   // White King inside range 2 -> spared!
    grid[4][1] = Piece(PieceColor.WHITE, PieceType.ROOK)   // dist 3 -> untouched, can test blocked move onto withered (4,4)
    snap =
      snap.copy(
        board = grid.map { it.toList() },
        cellMeta =
          mapOf(
            BoardCell(0, 4) to com.example.chess.PieceMeta(hp = 5),
            BoardCell(3, 3) to com.example.chess.PieceMeta(secondLife = true),
          ),
        turn = PieceColor.BLACK,
      )

    val t0 = 10_000L
    val afterEater = com.example.chess.JuggernautEngine.executeEater(snap, BoardCell(4, 4), nowMs = t0)!!
    assertNull(afterEater.board[4][4])
    assertNull(afterEater.board[2][2])
    assertEquals(PieceType.BISHOP, afterEater.board[3][3]?.type)
    assertFalse(afterEater.cellMeta[BoardCell(3, 3)]?.secondLife == true)
    assertEquals(PieceType.KING, afterEater.board[5][5]?.type)
    assertEquals(BoardCell(4, 4), afterEater.lastEaterVfx?.orbCell)
    assertTrue(com.example.chess.JuggernautEngine.isWithered(afterEater, BoardCell(4, 4), nowMs = t0 + 1500L))
    assertTrue(com.example.chess.JuggernautEngine.isWithered(afterEater, BoardCell(2, 2), nowMs = t0 + 1500L))

    // Withered cells block movement and Rook Revive while active (nowMs = t0 + 1500L)
    val rookMovesWhileWithered =
      MultiplayerChessEngine.legalMovesFrom(afterEater, BoardCell(4, 1), nowMs = t0 + 1500L).map { it.to }
    assertFalse(BoardCell(4, 4) in rookMovesWhileWithered)
    assertFalse(MultiplayerChessEngine.canUseRookRevive(afterEater, BoardCell(4, 1), nowMs = t0 + 1500L))

    // After 3 seconds expire -> Withered clears, Rook can move to (4,4) and Revive 2 pieces in Juggernaut!
    val afterExpire = com.example.chess.JuggernautEngine.pruneExpiredWithered(afterEater, nowMs = t0 + 3001L)
    assertTrue(afterExpire.witheredUntilMs.isEmpty())
    val rookMovesAfterExpire =
      MultiplayerChessEngine.legalMovesFrom(afterExpire, BoardCell(4, 1), nowMs = t0 + 3001L).map { it.to }
    assertTrue(BoardCell(4, 4) in rookMovesAfterExpire)
    assertTrue(MultiplayerChessEngine.canUseRookRevive(afterExpire, BoardCell(4, 1), nowMs = t0 + 3001L))
    assertEquals(2, MultiplayerChessEngine.rookReviveRequiredCount(afterExpire, BoardCell(4, 1), nowMs = t0 + 3001L))

    val afterRevive =
      MultiplayerChessEngine.executeRookRevive(
        afterExpire,
        BoardCell(4, 1),
        listOf(BoardCell(4, 4), BoardCell(2, 2)),
        nowMs = t0 + 3001L,
      )!!
    assertEquals(PieceType.PAWN, afterRevive.board[4][4]?.type)
    assertEquals(PieceType.KNIGHT, afterRevive.board[2][2]?.type)
    assertNotNull(afterRevive.lastRookReviveVfx)
  }

  @Test
  fun juggernautPhase1_illusionaryBeam_kills3to5AndCreates1to2Illusions() {
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.JUGGERNAUT)
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.JUGGERNAUT)
    grid[7][0] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[2][3] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[2][4] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[2][5] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[4][3] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[4][4] = Piece(PieceColor.WHITE, PieceType.ROOK)
    grid[4][5] = Piece(PieceColor.WHITE, PieceType.KNIGHT)
    grid[6][3] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[6][4] = Piece(PieceColor.WHITE, PieceType.BISHOP)
    grid[6][5] = Piece(PieceColor.WHITE, PieceType.PAWN)
    snap =
      snap.copy(
        board = grid.map { it.toList() },
        cellMeta = mapOf(BoardCell(0, 4) to com.example.chess.PieceMeta(hp = 5)),
        turn = PieceColor.BLACK,
      )

    val afterBeam =
      com.example.chess.JuggernautEngine.executeIllusionaryBeam(
        snap,
        BoardCell(7, 4),
        kotlin.random.Random(42),
      )!!
    val event = afterBeam.lastIllusionaryBeamVfx!!
    assertTrue(event.illusionCells.size in 1..2)
    assertTrue(event.killedCells.size in 3..5)
    assertTrue(event.illusionCells.all { afterBeam.cellMeta[it]?.isIllusion == true })
    assertTrue(event.killedCells.all { afterBeam.board[it.row][it.col] == null })
    assertEquals(PieceColor.WHITE, afterBeam.turn)

    val illusionCell = event.illusionCells.first()
    val illMove = MultiplayerChessEngine.legalMovesFrom(afterBeam, illusionCell).first()
    val afterIllMove = MultiplayerChessEngine.applyMove(afterBeam, illMove)
    assertNull(afterIllMove.board[illusionCell.row][illusionCell.col])
    assertNull(afterIllMove.board[illMove.to.row][illMove.to.col])
    assertEquals(PieceColor.BLACK, afterIllMove.turn)
    assertNotNull(afterIllMove.lastIllusionTriggeredVfx)
  }

  @Test
  fun juggernautUpgrades_orbOverchargeReplacement_andNoSurvivalCap() {
    // 1. Point-blank Overcharge (dist <= 1 -> stun 4..6) + Orb 5x5 field + clean replacement disconnect
    var snap = MultiplayerChessEngine.initialSnapshot(GameMode.JUGGERNAUT)
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.JUGGERNAUT)
    grid[7][4] = Piece(PieceColor.WHITE, PieceType.KING)
    grid[3][4] = Piece(PieceColor.WHITE, PieceType.PAWN) // dist 1 from (4,4) -> Overcharge 4..6 stun
    grid[6][6] = Piece(PieceColor.WHITE, PieceType.ROOK) // dist 2 from (4,4) -> 2..6 stun
    snap =
      snap.copy(
        board = grid.map { it.toList() },
        cellMeta = mapOf(BoardCell(0, 4) to com.example.chess.PieceMeta(hp = 5)),
        turn = PieceColor.BLACK,
      )
    assertEquals(25, com.example.chess.JuggernautEngine.orbFieldCells(BoardCell(4, 4)).size)
    val afterOrb1 = com.example.chess.JuggernautEngine.executeUnstableOrb(snap, BoardCell(4, 4), kotlin.random.Random(11))!!
    val pointBlankStun = afterOrb1.cellMeta[BoardCell(3, 4)]?.stunTurns ?: 0
    assertTrue("Expected point-blank stun in 4..6, got $pointBlankStun", pointBlankStun in 4..6)

    // Cast a second Orb cleanly disconnects old tethers via lastOrbDisconnectVfx
    val readyForOrb2 = afterOrb1.copy(juggernautSkillCooldowns = emptyMap(), turn = PieceColor.BLACK)
    val afterOrb2 = com.example.chess.JuggernautEngine.executeUnstableOrb(readyForOrb2, BoardCell(2, 2), kotlin.random.Random(12))!!
    assertEquals(BoardCell(2, 2), afterOrb2.activeOrbCell)
    assertNotNull(afterOrb2.lastOrbDisconnectVfx)

    // 2. Verify there is NO survival turn cap auto-win even after 25+ turns
    val manyTurnsSnap = afterOrb2.copy(turn = PieceColor.BLACK, juggernautTurnsSurvived = 25)
    val bossMove = MultiplayerChessEngine.legalMovesFrom(manyTurnsSnap, BoardCell(0, 4)).first()
    val afterLateMove = MultiplayerChessEngine.applyMove(manyTurnsSnap, bossMove)
    assertNull(afterLateMove.winner)
  }

  @Test
  fun juggernautPhase2_apotheosis_damnedAndEffortBeam_workCorrectly() {
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[0][4] = Piece(PieceColor.BLACK, PieceType.JUGGERNAUT)
    grid[3][2] = Piece(PieceColor.WHITE, PieceType.PAWN)   // left half pawn
    grid[3][5] = Piece(PieceColor.WHITE, PieceType.PAWN)   // right half pawn
    grid[4][3] = Piece(PieceColor.WHITE, PieceType.QUEEN)  // left half Queen -> spared by Damned & Demon Snipes
    grid[4][5] = Piece(PieceColor.WHITE, PieceType.KING)   // right half King -> spared by Damned & Demon Snipes
    grid[7][0] = Piece(PieceColor.WHITE, PieceType.ROOK)   // left half Rook -> eliminated only if left half cleaved; spared by Demon Snipes
    grid[7][7] = Piece(PieceColor.WHITE, PieceType.ROOK)   // right half Rook -> spared by Demon Snipes
    grid[6][0] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[6][1] = Piece(PieceColor.WHITE, PieceType.KNIGHT)
    grid[6][2] = Piece(PieceColor.WHITE, PieceType.BISHOP)
    grid[6][3] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[6][4] = Piece(PieceColor.WHITE, PieceType.KNIGHT)
    grid[6][5] = Piece(PieceColor.WHITE, PieceType.BISHOP)
    grid[6][6] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[6][7] = Piece(PieceColor.WHITE, PieceType.KNIGHT)
    grid[5][0] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[5][1] = Piece(PieceColor.WHITE, PieceType.KNIGHT)
    grid[5][6] = Piece(PieceColor.WHITE, PieceType.BISHOP)
    grid[5][7] = Piece(PieceColor.WHITE, PieceType.PAWN)

    val snap =
      MultiplayerChessEngine.initialSnapshot(GameMode.JUGGERNAUT).copy(
        board = grid.map { it.toList() },
        cellMeta = mapOf(BoardCell(0, 4) to com.example.chess.PieceMeta(hp = 3)),
        juggernautPhase = 2,
        turn = PieceColor.BLACK,
      )

    // 1. Damned NO LONGER halves the chessboard; instead fires 6..7 Crimson Snipes (sparing Q/K/R)
    val afterDamned = com.example.chess.JuggernautEngine.executeDamned(snap, kotlin.random.Random(99))!!
    val damnedVfx = afterDamned.lastDamnedVfx!!
    assertTrue(damnedVfx.splitRows.isEmpty())
    assertTrue(damnedVfx.halvedCols.isEmpty())
    // Queen, King, and Rooks survive unconditionally
    assertEquals(PieceType.QUEEN, afterDamned.board[4][3]?.type)
    assertEquals(PieceType.KING, afterDamned.board[4][5]?.type)
    assertEquals(PieceType.ROOK, afterDamned.board[7][0]?.type)
    assertEquals(PieceType.ROOK, afterDamned.board[7][7]?.type)
    // Crimson Snipes fire 6..7 strikes and never hit Queen, King, or Rooks
    assertTrue(damnedVfx.strikes.size in 6..7)
    val snipeCells = damnedVfx.strikes.map { it.targetCell }.toSet()
    assertFalse(BoardCell(4, 3) in snipeCells)
    assertFalse(BoardCell(4, 5) in snipeCells)
    assertFalse(BoardCell(7, 0) in snipeCells)
    assertFalse(BoardCell(7, 7) in snipeCells)
    assertEquals(PieceColor.WHITE, afterDamned.turn)
    assertEquals(1, com.example.chess.ApotheosisSkill.DAMNED.cooldown)
    assertEquals(1, com.example.chess.ApotheosisSkill.EFFORT.cooldown)
    assertEquals(2, com.example.chess.ApotheosisSkill.DOMINION.cooldown)

    // 2. Effort lasts 4s and deals 0.5 dmg per 0.5s tick -> 2 ticks eliminate a full-HP target cleanly
    var effortSnap = snap.copy(turn = PieceColor.BLACK, apotheosisSkillCooldowns = emptyMap())
    effortSnap =
      com.example.chess.JuggernautEngine.applyEffortBeamTick(
        effortSnap,
        listOf(BoardCell(6, 0)),
        0.1f,
        0.8f,
      )
    assertEquals(0.5f, effortSnap.cellMeta[BoardCell(6, 0)]?.hpFloat ?: 1f, 0.01f)
    assertEquals(PieceType.PAWN, effortSnap.board[6][0]?.type)
    // 2nd tick eliminates the pawn at (6,0)
    effortSnap =
      com.example.chess.JuggernautEngine.applyEffortBeamTick(
        effortSnap,
        listOf(BoardCell(6, 0)),
        0.1f,
        0.8f,
      )
    assertNull(effortSnap.board[6][0])
    val afterFinish = com.example.chess.JuggernautEngine.finishEffortBeam(effortSnap)
    assertEquals(PieceColor.WHITE, afterFinish.turn)
    assertEquals(
      com.example.chess.ApotheosisSkill.EFFORT.cooldown,
      afterFinish.apotheosisSkillCooldowns[com.example.chess.ApotheosisSkill.EFFORT],
    )
    // Verify Dominion fires up to 2 rainbow snipes & sets CD 2
    val domReady = afterFinish.copy(turn = PieceColor.BLACK, apotheosisSkillCooldowns = emptyMap())
    val afterDom = com.example.chess.JuggernautEngine.executeDominion(domReady, kotlin.random.Random(15))!!
    val domVfx = afterDom.lastDominionVfx!!
    assertTrue(domVfx.strikes.size in 1..2)
    assertTrue(domVfx.strikes.all { afterDom.board[it.targetCell.row][it.targetCell.col] == null })
    assertEquals(2, afterDom.apotheosisSkillCooldowns[com.example.chess.ApotheosisSkill.DOMINION])
  }

  @Test
  fun juggernautPhase2_effortViewModel_4sDurationAndPhase3_pierceAbility() {
    assertEquals(4000L, com.example.chess.JuggernautEngine.EFFORT_DURATION_MS)
    assertEquals(0.5f, com.example.chess.JuggernautEngine.EFFORT_DAMAGE_PER_TICK, 0.001f)

    // Phase 3 (Imperfect Fallen): sole ability Pierce hurls gray diamond to ANY cell and eliminates White pieces in path
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    grid[3][4] = Piece(PieceColor.BLACK, PieceType.JUGGERNAUT)
    grid[3][2] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[3][1] = Piece(PieceColor.WHITE, PieceType.ROOK)
    grid[7][7] = Piece(PieceColor.WHITE, PieceType.KING)
    val phase3Snap =
      MultiplayerChessEngine.initialSnapshot(GameMode.JUGGERNAUT).copy(
        board = grid.map { it.toList() },
        cellMeta = mapOf(BoardCell(3, 4) to com.example.chess.PieceMeta(hp = 1)),
        juggernautPhase = 3,
        juggernautDodgesRemaining = 5,
        turn = PieceColor.BLACK,
      )

    assertTrue(com.example.chess.JuggernautEngine.canUseImperfectFallenSkill(phase3Snap))
    assertFalse(com.example.chess.JuggernautEngine.canUseApotheosisSkill(phase3Snap, com.example.chess.ApotheosisSkill.DAMNED))
    assertFalse(com.example.chess.JuggernautEngine.canUseSkill(phase3Snap, com.example.chess.JuggernautSkill.UNSTABLE_ORB))
    assertEquals(63, com.example.chess.JuggernautEngine.pierceTargetCells(phase3Snap).size)

    val afterPierce = com.example.chess.JuggernautEngine.executePierce(phase3Snap, BoardCell(3, 0))!!
    assertNull(afterPierce.board[3][2])
    assertNull(afterPierce.board[3][1])
    assertNotNull(afterPierce.lastPierceVfx)
    assertEquals(BoardCell(3, 0), afterPierce.lastPierceVfx?.targetCell)
    assertEquals(PieceColor.WHITE, afterPierce.turn)
    // Dodges remain 5 and never regenerate
    assertEquals(5, afterPierce.juggernautDodgesRemaining)
  }

  @Test
  fun abilityBuilder_stunAndSwirl_resolveDirectionalRangerAndModes() {
    val grid = List(8) { MutableList<Piece?>(8) { null } }
    val caster = BoardCell(6, 4)
    grid[6][4] = Piece(PieceColor.WHITE, PieceType.PAWN)
    grid[3][4] = Piece(PieceColor.BLACK, PieceType.PAWN) // Front dist 3
    grid[1][4] = Piece(PieceColor.BLACK, PieceType.ROOK) // Front dist 5
    grid[6][2] = Piece(PieceColor.BLACK, PieceType.KNIGHT) // Left dist 2
    val board = grid.map { it.toList() }

    val rangerFrontStun =
      TimelineClip(
        category = TimelineCategory.SKILL,
        skillKind = TimelineSkillKind.STUN,
        targetMode = com.example.studio.AbilityTargetMode.NEAR,
        direction = com.example.studio.SkillDirection.FRONT,
        isRanger = true,
        rangeSteps = 4,
      )
    val rangerPool =
      AbilityTargetingRules.resolveDirectionalEnemyPool(rangerFrontStun, board, caster, PieceColor.WHITE)
    assertEquals(setOf(BoardCell(3, 4)), rangerPool)

    val swirlClip =
      TimelineClip(
        category = TimelineCategory.EFFECT,
        effectKind = TimelineEffectKind.SWIRL,
        targetMode = com.example.studio.AbilityTargetMode.RANDOM,
        targetCount = 10,
        accentHue = AbilityAccentHue.CYAN,
        secondaryAccentHue = AbilityAccentHue.CRIMSON,
      )
    val ability = CustomAbility(name = "Dual Swirl", timelineClips = listOf(rangerFrontStun, swirlClip))
    assertEquals(AbilityAccentHue.CYAN, ability.timelineClips[1].accentHue)
    assertEquals(AbilityAccentHue.CRIMSON, ability.timelineClips[1].secondaryAccentHue)
    assertEquals(10, ability.timelineClips[1].targetCount)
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
  fun arcaneRookAbilities_fortitudeHalfLineAndRevive() {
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

    // 2. Rook moves to (5,0) and casts Half-Line on rows 3..4 (col 2 & col 3)
    val rookStep = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(7, 0)).first { it.to == BoardCell(5, 0) }
    snap = MultiplayerChessEngine.applyMove(snap, rookStep)
    val bKingStep = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(0, 4)).first { it.to == BoardCell(0, 3) }
    snap = MultiplayerChessEngine.applyMove(snap, bKingStep)

    snap =
      MultiplayerChessEngine.executeRookHalf(
        snap,
        BoardCell(5, 0),
        listOf(BoardCell(3, 2), BoardCell(4, 3)),
      )!!
    assertEquals(setOf(2, 3), snap.halfBarrierCols)
    assertEquals(3, snap.cooldownsAt(BoardCell(5, 0)).halfLineCooldown)

    // Rook sliding along rank 5 to (5,2) cannot cross row 4 -> row 3 along col 2
    val rookSlide = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(5, 0)).first { it.to == BoardCell(5, 2) }
    snap = MultiplayerChessEngine.applyMove(snap, rookSlide)
    val bKingSlide = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(0, 3)).first { it.to == BoardCell(0, 2) }
    snap = MultiplayerChessEngine.applyMove(snap, bKingSlide)
    val rookMoves = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(5, 2))
    assertTrue(rookMoves.any { it.to == BoardCell(4, 2) })
    assertFalse(rookMoves.any { it.to == BoardCell(3, 2) })
    assertFalse(rookMoves.any { it.to == BoardCell(1, 2) })

    // Move White Queen from (5,4) to (5,5) to pass turn to Black, then Black Snipes White Pawn (secondLife) & White Knight (dies)
    val passMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(5, 4)).first { it.to == BoardCell(5, 5) }
    snap = MultiplayerChessEngine.applyMove(snap, passMove)
    assertEquals(PieceColor.BLACK, snap.turn)

    snap =
      MultiplayerChessEngine.executeBishopSnipe(
        snap,
        BoardCell(2, 3),
        listOf(BoardCell(6, 5), BoardCell(6, 1)),
      )!!
    // White Pawn at (6,5) had secondLife -> survives Snipe, shield consumed! White Knight at (6,1) killed!
    assertEquals(Piece(PieceColor.WHITE, PieceType.PAWN), snap.board[6][5])
    assertFalse(snap.cellMeta[BoardCell(6, 5)]?.secondLife == true)
    assertNull(snap.board[6][1])

    // 3. White Rook Revive revives fallen Knight back into (6,1) with glowing yellow VFX (1 piece max in Arcane mode)
    val bMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(0, 2)).first { it.to == BoardCell(0, 3) }
    snap = MultiplayerChessEngine.applyMove(snap, bMove)
    assertEquals(PieceColor.WHITE, snap.turn)
    assertTrue(MultiplayerChessEngine.canUseRookRevive(snap, BoardCell(5, 2)))
    assertEquals(1, MultiplayerChessEngine.rookReviveRequiredCount(snap, BoardCell(5, 2)))
    assertEquals(listOf(BoardCell(6, 1)), MultiplayerChessEngine.rookReviveTargets(snap, BoardCell(5, 2)))

    snap = MultiplayerChessEngine.executeRookRevive(snap, BoardCell(5, 2), listOf(BoardCell(6, 1)))!!
    assertEquals(Piece(PieceColor.WHITE, PieceType.KNIGHT), snap.board[6][1])
    assertEquals(4, snap.cooldownsAt(BoardCell(5, 2)).rookReviveCooldown)
    assertEquals(listOf(BoardCell(6, 1)), snap.lastRookReviveVfx?.revivedCells)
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
        deadPieceRecords = mapOf(
          PieceColor.WHITE to listOf(
            com.example.chess.DeadPieceRecord(BoardCell(6, 1), Piece(PieceColor.WHITE, PieceType.PAWN)),
            com.example.chess.DeadPieceRecord(BoardCell(6, 6), Piece(PieceColor.WHITE, PieceType.PAWN)),
          ),
        ),
      )

    // 1. Rook A (7,0) casts Revive at (6,1); Rook B (7,7) remains ready and can cast Revive at (6,6)
    snap = MultiplayerChessEngine.executeRookRevive(snap, BoardCell(7, 0), listOf(BoardCell(6, 1)))!!
    assertEquals(4, snap.cooldownsAt(BoardCell(7, 0)).rookReviveCooldown)
    assertEquals(0, snap.cooldownsAt(BoardCell(7, 7)).rookReviveCooldown)
    assertFalse(MultiplayerChessEngine.canUseRookRevive(snap, BoardCell(7, 0)))
    assertTrue(MultiplayerChessEngine.canUseRookRevive(snap, BoardCell(7, 7)))

    snap = MultiplayerChessEngine.executeRookRevive(snap, BoardCell(7, 7), listOf(BoardCell(6, 6)))!!
    assertEquals(4, snap.cooldownsAt(BoardCell(7, 7)).rookReviveCooldown)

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

    // 3. Moving Rook A normally to (5,0) carries its cooldown to destination and does NOT tick on the turn it was cast
    val rookAMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(7, 0)).first { it.to == BoardCell(5, 0) }
    snap = MultiplayerChessEngine.applyMove(snap, rookAMove)
    assertEquals(4, snap.cooldownsAt(BoardCell(5, 0)).rookReviveCooldown)
    assertEquals(0, snap.cooldownsAt(BoardCell(7, 0)).rookReviveCooldown)
    // Rook B and both Bishops still didn't tick yet because they cast this turn
    assertEquals(4, snap.cooldownsAt(BoardCell(7, 7)).rookReviveCooldown)
    assertEquals(3, snap.cooldownsAt(BoardCell(7, 2)).bishopSnipeCooldown)
    assertEquals(3, snap.cooldownsAt(BoardCell(7, 5)).bishopSnipeCooldown)

    // 4. Black moves -> White's cooldowns stay unchanged; then White moves -> all White piece cooldowns tick by 1
    val blackKingMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(0, 4)).first { it.to == BoardCell(0, 3) }
    snap = MultiplayerChessEngine.applyMove(snap, blackKingMove)
    assertEquals(4, snap.cooldownsAt(BoardCell(5, 0)).rookReviveCooldown)

    val whiteKingMove = MultiplayerChessEngine.legalMovesFrom(snap, BoardCell(7, 4)).first { it.to == BoardCell(6, 4) }
    snap = MultiplayerChessEngine.applyMove(snap, whiteKingMove)
    assertEquals(3, snap.cooldownsAt(BoardCell(5, 0)).rookReviveCooldown)
    assertEquals(3, snap.cooldownsAt(BoardCell(7, 7)).rookReviveCooldown)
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
