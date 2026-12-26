package com.example.chess

enum class GameMode(val label: String, val playerCount: Int) {
  DUEL_2P("2P Duel", 2),
  DUEL_4P("4P Square", 4),
  CUSTOM("Custom", 2),
  JUGGERNAUT("Juggernaut", 2),
  CHECKERS("Checkers", 2),
  ;

  val isEightByEight: Boolean
    get() = this == DUEL_2P || this == CUSTOM

  val showsRankFileLabels: Boolean
    get() = this == DUEL_2P || this == CUSTOM || this == JUGGERNAUT || this == CHECKERS
}

enum class PieceColor(val displayName: String) {
  WHITE("White"),
  BLACK("Black"),
  BLUE("Blue"),
  GREEN("Green"),
  RED("Red"),
  SKY_BLUE("Blue 2");

  val opposite: PieceColor
    get() =
      when (this) {
        WHITE -> BLACK
        BLACK -> WHITE
        BLUE -> RED
        RED -> BLUE
        GREEN -> SKY_BLUE
        SKY_BLUE -> GREEN
      }
}

enum class PieceType(val materialValue: Int, val sanLetter: String) {
  PAWN(1, ""),
  KNIGHT(3, "N"),
  BISHOP(3, "B"),
  ROOK(5, "R"),
  QUEEN(9, "Q"),
  KING(0, "K"),
  ENHANCED_ROOK(6, "R+"),
  HORSE(4, "H"),
  ENHANCED_BISHOP(5, "B+"),
  BARRICADE(0, "X"),
  CARRIAGE(5, "Cg"),
  WALL(0, "W"),
  GATE(0, "G"),
  MEDIC(4, "M"),
  ARCHER(4, "Ar"),
  CHECKER_MAN(1, "Cm"),
  CHECKER_KING(3, "Ck"),
  JUGGERNAUT(0, "J"),
  CUSTOM(5, "C"),
}

data class BoardCell(val row: Int, val col: Int)

data class Piece(
  val color: PieceColor,
  val type: PieceType,
  val customModelId: String? = null,
)

data class PieceMeta(
  val hp: Int = 1,
  val hpFloat: Float = 1f,
  val hasRider: Boolean = true,
  val riderRegenTurns: Int = 0,
  val secondLife: Boolean = false,
  val isRewritten: Boolean = false,
  val prevSpot: BoardCell? = null,
  val homeCell: BoardCell? = null,
  val carriagePassengers: Int = 0,
  val carriageCargo: List<PieceType> = emptyList(),
  val carriedBoxes: Int = 0,
  val reviveCooldown: Int = 0,
  val frozenTurns: Int = 0,
  val stunTurns: Int = 0,
  val isIllusion: Boolean = false,
  val cooldowns: AbilityCooldownState = AbilityCooldownState(),
  val customCooldowns: Map<String, Int> = emptyMap(),
  val castCooldownKeysThisTurn: Set<String> = emptySet(),
)

data class ResourceOutpost(
  val id: Int,
  val topLeft: BoardCell,
  val size: Int = 4,
  val boxes: Int = 0,
  val progressPercent: Int = 0,
  val accumulatedMs: Long = 0L,
) {
  fun contains(cell: BoardCell): Boolean =
    cell.row in topLeft.row until (topLeft.row + size) &&
      cell.col in topLeft.col until (topLeft.col + size)
}

enum class MedievalRecruitOption(
  val pieceType: PieceType,
  val costTenths: Int,
  val label: String,
) {
  PAWN(PieceType.PAWN, 25, "Pawn"),
  KNIGHT(PieceType.KNIGHT, 25, "Knight"),
  ROOK(PieceType.ROOK, 50, "Rook"),
  BISHOP(PieceType.BISHOP, 50, "Bishop"),
  CARRIAGE(PieceType.CARRIAGE, 50, "Carriage"),
  ARCHER(PieceType.ARCHER, 50, "Archer"),
  MEDIC(PieceType.MEDIC, 75, "Medic"),
  QUEEN(PieceType.QUEEN, 150, "Queen"),
  ;

  val costDisplay: String
    get() = formatResourceTenths(costTenths)
}

fun formatResourceTenths(tenths: Int): String {
  val safe = tenths.coerceAtLeast(0)
  val whole = safe / 10
  val frac = safe % 10
  return if (frac == 0) "$whole" else "$whole.$frac"
}

data class Square(val row: Int, val col: Int) {
  val isValid: Boolean
    get() = row in 0..7 && col in 0..7

  val isLightSquare: Boolean
    get() = (row + col) % 2 == 0

  fun toAlgebraic(): String {
    val file = ('a' + col)
    val rank = 8 - row
    return "$file$rank"
  }

  companion object {
    fun fromAlgebraic(notation: String): Square? {
      if (notation.length != 2) return null
      val col = notation[0] - 'a'
      val rank = notation[1] - '0'
      val row = 8 - rank
      val sq = Square(row, col)
      return if (sq.isValid) sq else null
    }
  }
}

data class CastlingRights(
  val whiteKingSide: Boolean = true,
  val whiteQueenSide: Boolean = true,
  val blackKingSide: Boolean = true,
  val blackQueenSide: Boolean = true,
)

data class ChessMove(
  val from: Square,
  val to: Square,
  val piece: Piece,
  val capturedPiece: Piece? = null,
  val promotion: PieceType? = null,
  val isEnPassant: Boolean = false,
  val isCastleKingSide: Boolean = false,
  val isCastleQueenSide: Boolean = false,
  val san: String = "",
)

sealed interface GameResult {
  data object Ongoing : GameResult

  data class Checkmate(val winner: PieceColor) : GameResult

  data object Stalemate : GameResult

  data object InsufficientMaterial : GameResult

  data object FiftyMoveRule : GameResult

  data object ThreefoldRepetition : GameResult

  data object DrawAgreed : GameResult

  data class Timeout(val winner: PieceColor) : GameResult

  data class Resignation(val winner: PieceColor) : GameResult

  val isTerminal: Boolean
    get() = this !is Ongoing
}

data class ChessSnapshot(
  val board: List<List<Piece?>>,
  val turn: PieceColor,
  val castlingRights: CastlingRights,
  val enPassantTarget: Square?,
  val halfMoveClock: Int,
  val fullMoveNumber: Int,
  val moveHistory: List<ChessMove>,
  val positionCounts: Map<String, Int>,
  val inCheckColor: PieceColor?,
  val result: GameResult,
)

data class MaterialSummary(
  val whiteCaptured: List<PieceType>,
  val blackCaptured: List<PieceType>,
  val netAdvantageWhite: Int,
)

enum class QueenSacrificeOption(val targetType: PieceType, val pawnCost: Int, val label: String) {
  KNIGHT(PieceType.KNIGHT, 2, "Knight"),
  ROOK(PieceType.ROOK, 2, "Rook"),
  BISHOP(PieceType.BISHOP, 3, "Bishop"),
}

enum class ArcaneSummonOption(
  val pieceType: PieceType,
  val spawnCount: Int,
  val cooldown: Int,
  val label: String,
) {
  PAWN(PieceType.PAWN, 3, 3, "Pawn"),
  ROOK(PieceType.ROOK, 2, 4, "Rook"),
  BISHOP(PieceType.BISHOP, 2, 3, "Bishop"),
  KNIGHT(PieceType.KNIGHT, 2, 4, "Knight"),
}

data class AbilityCooldownState(
  val sacrificeCooldown: Int = 0, // Legacy
  val recruitCooldown: Int = 0, // Legacy
  val upgradeCooldown: Int = 0, // Legacy
  val barricadeCooldown: Int = 0, // Legacy
  val enforgeCooldown: Int = 0, // Legacy
  val dropoffCooldown: Int = 0, // Legacy
  val switchCooldown: Int = 0, // Legacy
  val splitChessCooldown: Int = 0, // Arcane King CD: 3
  val bombardmentCooldown: Int = 0, // Arcane King CD: 4
  val kingRewriteCooldown: Int = 0, // Arcane King Rewrite CD: 2
  val clearanceCooldown: Int = 0, // Arcane Queen CD: 3
  val summonPawnCooldown: Int = 0, // Arcane Queen Summon Pawn CD: 3
  val summonRookCooldown: Int = 0, // Arcane Queen Summon Rook CD: 4
  val summonBishopCooldown: Int = 0, // Arcane Queen Summon Bishop CD: 3
  val summonKnightCooldown: Int = 0, // Arcane Queen Summon Knight CD: 4
  val replenishCooldown: Int = 0, // Arcane Queen Replenish CD: 6
  val bishopSnipeCooldown: Int = 0, // Arcane Bishop Snipe CD: 3
  val bishopSwitchCooldown: Int = 0, // Arcane Bishop Switch CD: 3
  val bishopStraightCooldown: Int = 0, // Arcane Bishop Straight CD: 4
  val fortitudeCooldown: Int = 0, // Arcane Rook Fortitude CD: 5
  val halfLineCooldown: Int = 0, // Arcane Rook Half Line CD: 3
  val rookReviveCooldown: Int = 0, // Arcane Rook Revive CD: 4
  val trampleCooldown: Int = 0, // Arcane Knight Trample CD: 4
)
