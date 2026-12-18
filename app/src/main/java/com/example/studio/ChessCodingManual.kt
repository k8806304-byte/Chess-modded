package com.example.studio

import com.example.chess.PieceType
import java.util.UUID

enum class AdaptationTargetType(val label: String, val pieceType: PieceType?) {
  ALL("All Pieces", null),
  PAWN("Pawns", PieceType.PAWN),
  KNIGHT("Knights", PieceType.KNIGHT),
  BISHOP("Bishops", PieceType.BISHOP),
  ROOK("Rooks", PieceType.ROOK),
  QUEEN("Queens", PieceType.QUEEN),
  KING("Kings", PieceType.KING),
  CUSTOM("Custom Models", PieceType.CUSTOM),
  ;

  fun matches(type: PieceType): Boolean =
    when (this) {
      ALL ->
        type != PieceType.BARRICADE && type != PieceType.WALL && type != PieceType.GATE
      else -> this.pieceType == type
    }
}

data class UniversalCodeAdaptation(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Coded Script",
  val code: String = ChessCodeManual.defaultSkillStarterCode,
  val targetType: AdaptationTargetType = AdaptationTargetType.ALL,
  val enabled: Boolean = true,
  val focusMode: CodingFocusMode = CodingFocusMode.SKILL,
) {
  fun compiled(): CompiledChessCode = ChessCodeCompiler.compile(code, existingId = id)
}

data class CodeDiagnostic(
  val lineNumber: Int,
  val message: String,
)

data class CompiledChessCode(
  val name: String,
  val hasMovementOverride: Boolean,
  val movement: CustomMovementProfile,
  val ability: CustomAbility,
  val diagnostics: List<CodeDiagnostic>,
  val commandCount: Int,
  val targetTypeHint: AdaptationTargetType? = null,
  val focusModeHint: CodingFocusMode? = null,
) {
  val isValid: Boolean
    get() =
      diagnostics.isEmpty() &&
        (hasMovementOverride || ability.timelineClips.isNotEmpty())
}

data class CodeManualEntry(
  val command: String,
  val category: String,
  val syntax: String,
  val description: String,
  val snippet: String,
)

data class CodeExampleScript(
  val title: String,
  val summary: String,
  val focusMode: CodingFocusMode,
  val code: String,
)

object ChessCodeManual {
  val defaultSkillStarterCode: String =
    """
      # Skill Making Studio (0-999ms / 0-9999s)
      craft skill
      name Thunder Tempest
      adapt all
      cooldown 2
      mode target
      at 0ms
      frame slash crimson
      vfx lightning cyan 3
      @180ms skill blink_kill 4
      wait 240ms
      vfx nova gold 3
      skill shockwave 1
    """.trimIndent()

  val defaultMovementStarterCode: String =
    """
      # Movement Making Studio (Custom Piece Mobility)
      craft movement
      name Vanguard Stride
      adapt pawn
      move ortho 3
      move hopper
      move camel
      move mirror -1 2
      move phase
    """.trimIndent()

  val defaultStarterCode: String = defaultSkillStarterCode

  /** 77 documented commands across Flow, Adapt, Time, Movement Making (23), Skill Making (26), VFX (12), and Frame (4). */
  val entries: List<CodeManualEntry> =
    listOf(
      // Flow & Adapt (7)
      CodeManualEntry("craft", "Flow", "craft <skill|movement>", "Switches the script focus between Skill Making and Movement Making.", "craft skill"),
      CodeManualEntry("name", "Flow", "name <title>", "Names the compiled skill or movement script.", "name Nova Strike"),
      CodeManualEntry("cooldown", "Flow", "cooldown <0..8>", "Sets turn cooldown after casting a skill.", "cooldown 2"),
      CodeManualEntry("mode", "Flow", "mode <target|random> [count]", "Sets manual target picking or random strikes.", "mode target"),
      CodeManualEntry("adapt", "Adapt", "adapt <all|pawn|knight|bishop|rook|queen|king|custom>", "Binds the coded skill or movement to a piece class.", "adapt all"),
      CodeManualEntry("target", "Adapt", "target <enemy|ally|empty|any>", "Sets targeting alignment for following skill commands.", "target enemy"),
      CodeManualEntry("range", "Adapt", "range <1..7>", "Sets spatial reach radius for following skill commands.", "range 4"),

      // In-Code Timing & Loops (0-999ms / 0-9999s) (5)
      CodeManualEntry("wait", "Time", "wait <0-999ms | 0-9999s>", "Advances execution clock forward in ms or seconds.", "wait 250ms"),
      CodeManualEntry("at", "Time", "at <0-999ms | 0-9999s>", "Jumps the code clock to an exact timestamp.", "at 1s"),
      CodeManualEntry("@time", "Time", "@<time> <command>", "Inline timestamp prefix (e.g. @500ms or @2s).", "@500ms vfx pop gold"),
      CodeManualEntry("dur", "Time", "dur <0-999ms | 0-9999s>", "Sets duration for the next clip in ms or seconds.", "dur 600ms"),
      CodeManualEntry("loop", "Time", "loop <2..4> <command>", "Repeats a skill or VFX command sequentially with spacing.", "loop 3 vfx slash crimson 2"),

      // Movement Making (23 commands: 10 classic + 13 new)
      CodeManualEntry("move ortho", "Move", "move ortho [1..7]", "Adds orthogonal rook-like slides up to range.", "move ortho 4"),
      CodeManualEntry("move diag", "Move", "move diag [1..7]", "Adds diagonal bishop-like slides up to range.", "move diag 4"),
      CodeManualEntry("move omni", "Move", "move omni [1..7]", "Combines orthogonal and diagonal slides up to range.", "move omni 3"),
      CodeManualEntry("move knight", "Move", "move knight", "Grants L-shaped (2,1) knight leaps.", "move knight"),
      CodeManualEntry("move king", "Move", "move king", "Grants 1-square 8-directional royal steps.", "move king"),
      CodeManualEntry("move cross", "Move", "move cross", "Grants 8-way step + extended diagonal bursts.", "move cross"),
      CodeManualEntry("move pawn", "Move", "move pawn", "Adds pawn forward march and diagonal captures.", "move pawn"),
      CodeManualEntry("move step", "Move", "move step <dr> <dc>", "Adds a custom relative step offset (-6..6).", "move step -1 0"),
      CodeManualEntry("move jump", "Move", "move jump <dr> <dc>", "Adds a custom long-range jump vector (-6..6).", "move jump -3 0"),
      CodeManualEntry("move ray", "Move", "move ray <dr> <dc> [1..7]", "Synthesizes a directional sliding ray along any vector.", "move ray -1 2 3"),
      CodeManualEntry("move range", "Move", "move range <1..7>", "Sets max sliding distance across orthogonal/diagonal rays.", "move range 5"),
      CodeManualEntry("move camel", "Move", "move camel", "Grants extended (3,1) & (1,3) Camel leaps over pieces.", "move camel"),
      CodeManualEntry("move zebra", "Move", "move zebra", "Grants wide (3,2) & (2,3) Zebra leaps over pieces.", "move zebra"),
      CodeManualEntry("move giraffe", "Move", "move giraffe", "Grants long (4,1) & (1,4) Giraffe leaps over pieces.", "move giraffe"),
      CodeManualEntry("move elephant", "Move", "move elephant", "Grants Alfil diagonal 2-square leaps (±2, ±2).", "move elephant"),
      CodeManualEntry("move dabbaba", "Move", "move dabbaba", "Grants Dabbaba orthogonal 2-square leaps (±2, 0).", "move dabbaba"),
      CodeManualEntry("move hopper", "Move", "move hopper", "Cannon rule: slides orthogonally & hops over 1 piece to capture.", "move hopper"),
      CodeManualEntry("move charge", "Move", "move charge [1..7]", "Forward straight rush ray up to N squares.", "move charge 5"),
      CodeManualEntry("move retreat", "Move", "move retreat [1..7]", "Backward tactical retreat ray up to N squares.", "move retreat 3"),
      CodeManualEntry("move flank", "Move", "move flank [1..7]", "Horizontal left and right strafe rays up to N squares.", "move flank 4"),
      CodeManualEntry("move mirror", "Move", "move mirror <dr> <dc>", "Adds symmetric left/right step pair (dr, dc) & (dr, -dc).", "move mirror -1 2"),
      CodeManualEntry("move quad", "Move", "move quad <dr> <dc>", "Adds all 4 quadrant symmetric steps (±dr, ±dc).", "move quad 2 1"),
      CodeManualEntry("move phase", "Move", "move phase", "Allows sliding rays to phase through 1 blocking piece.", "move phase"),

      // Skill Making (26 commands: 17 classic + 9 new)
      CodeManualEntry("skill elim", "Skill", "skill elim [1..6]", "Eliminates picked or random enemy pieces.", "skill elim 2"),
      CodeManualEntry("skill swap", "Skill", "skill swap [ally|enemy]", "Swaps positions with an ally or enemy.", "skill swap enemy"),
      CodeManualEntry("skill teleport", "Skill", "skill teleport", "Warps to an empty square within range 2.", "skill teleport"),
      CodeManualEntry("skill dash", "Skill", "skill dash [1..7]", "Dashes along a ray, slicing non-royals.", "skill dash 4"),
      CodeManualEntry("skill shield", "Skill", "skill shield [1..3]", "Grants 2nd-Life Ward protection to allies.", "skill shield 2"),
      CodeManualEntry("skill pull", "Skill", "skill pull [ally|enemy] [1..3] [throw]", "Pulls or throws a piece toward or away.", "skill pull enemy 2"),
      CodeManualEntry("skill push", "Skill", "skill push [1..3]", "Knocks a target piece backward 1..3 cells.", "skill push 2"),
      CodeManualEntry("skill freeze", "Skill", "skill freeze [ally|enemy] [targets] [turns]", "Freezes pieces so they cannot move or act.", "skill freeze enemy 1 2"),
      CodeManualEntry("skill spawn", "Skill", "skill spawn <piece> [count]", "Creates new piece(s) onto empty squares.", "skill spawn pawn 1"),
      CodeManualEntry("skill morph", "Skill", "skill morph <piece> [ally|enemy]", "Transforms a target piece into another piece type.", "skill morph pawn"),
      CodeManualEntry("skill clone", "Skill", "skill clone [1..3]", "Duplicates the caster onto nearby empty square(s).", "skill clone 1"),
      CodeManualEntry("skill smite", "Skill", "skill smite [radius 1..2]", "Area blast eliminating non-royal enemies in radius.", "skill smite 1"),
      CodeManualEntry("skill barrier", "Skill", "skill barrier [1..4]", "Builds solid stone barricade tiles on empty squares.", "skill barrier 2"),
      CodeManualEntry("skill convert", "Skill", "skill convert", "Turns a non-royal enemy piece to your side.", "skill convert"),
      CodeManualEntry("skill revive", "Skill", "skill revive [fallback piece]", "Revives a fallen ally onto an empty square.", "skill revive pawn"),
      CodeManualEntry("skill cleanse", "Skill", "skill cleanse [1..3]", "Thaws frozen allies and grants protective ward.", "skill cleanse 2"),
      CodeManualEntry("skill chain", "Skill", "skill chain [hops 1..4]", "Chain lightning bounce eliminating nearby enemies.", "skill chain 3"),
      CodeManualEntry("skill snipe", "Skill", "skill snipe [range 1..7]", "Long-range precision elimination within range without moving.", "skill snipe 6"),
      CodeManualEntry("skill meteor", "Skill", "skill meteor [radius 1..2]", "Heavy area strike smashing enemies & barricades/walls.", "skill meteor 1"),
      CodeManualEntry("skill blink_kill", "Skill", "skill blink_kill [range 1..4]", "Teleports onto a target enemy, eliminating and replacing it.", "skill blink_kill 3"),
      CodeManualEntry("skill rally", "Skill", "skill rally [count 1..4]", "Resets skill cooldowns and clears freeze on allies.", "skill rally 3"),
      CodeManualEntry("skill shatter", "Skill", "skill shatter [count 1..4]", "Breaks enemy wards/shields and destroys barricades/walls.", "skill shatter 2"),
      CodeManualEntry("skill vortex", "Skill", "skill vortex [radius 1..2]", "Gravity well pulling nearby enemies inward toward target.", "skill vortex 2"),
      CodeManualEntry("skill shockwave", "Skill", "skill shockwave [radius 1..2]", "Pushes all enemies around target/caster 1 square away.", "skill shockwave 1"),
      CodeManualEntry("skill execute", "Skill", "skill execute [count 1..3]", "Lethal ward-piercing strike bypassing 2nd-Life shields.", "skill execute 1"),
      CodeManualEntry("skill recall", "Skill", "skill recall", "Warps a distant ally directly next to the caster.", "skill recall"),

      // VFX & Frame Codes (16 total: 10 classic + 6 new)
      CodeManualEntry("vfx beam", "VFX", "vfx beam <color> [speed] [instant] [multi=N] [srctgt]", "Fires an energy beam across the board.", "vfx beam cyan 80"),
      CodeManualEntry("vfx pop", "VFX", "vfx pop <color> [multi]", "Triggers explosive burst rings on targets.", "vfx pop gold 2"),
      CodeManualEntry("vfx grab", "VFX", "vfx grab <color> [throw|pull|hold] [time]", "Plays tether/grab claws toward targets.", "vfx grab violet pull 500ms"),
      CodeManualEntry("vfx expand", "VFX", "vfx expand <color> [time] [frozen]", "Radiates an expanding shockwave circle.", "vfx expand cyan 600ms frozen"),
      CodeManualEntry("vfx encircle", "VFX", "vfx encircle <color> <size> [self|target] [speed]", "Shrinks a glowing ring into the center.", "vfx encircle gold 3 target 80"),
      CodeManualEntry("vfx aura", "VFX", "vfx aura <color> [size] [self|target] [time]", "Emits a radiating energy aura around pieces.", "vfx aura emerald 3 self 700ms"),
      CodeManualEntry("vfx ray", "VFX", "vfx ray <color> [multi] [time]", "Unleashes angled starburst spears onto targets.", "vfx ray gold 4 500ms"),
      CodeManualEntry("vfx slash", "VFX", "vfx slash <color> [multi 1..6] [time]", "Cuts crisp curved katana slash arcs across targets.", "vfx slash crimson 3 420ms"),
      CodeManualEntry("vfx lightning", "VFX", "vfx lightning <color> [multi 1..6] [time]", "Strikes jagged high-voltage bolts to targets.", "vfx lightning cyan 3 460ms"),
      CodeManualEntry("vfx vortex", "VFX", "vfx vortex <color> [size 1..6] [self|target] [time]", "Spins a pulling spiral maelstrom over cells.", "vfx vortex violet 4 target 600ms"),
      CodeManualEntry("vfx meteor", "VFX", "vfx meteor <color> [size 1..6] [time]", "Drops a blazing comet streak into a crater shockwave.", "vfx meteor orange 3 650ms"),
      CodeManualEntry("vfx nova", "VFX", "vfx nova <color> [size 1..6] [time]", "Detonates an 8-point radiant supernova flash.", "vfx nova gold 4 550ms"),
      CodeManualEntry("frame impact", "Frame", "frame impact [color]", "Flashes a crisp comic impact frame.", "frame impact black"),
      CodeManualEntry("frame invert", "Frame", "frame invert", "Triggers a high-contrast negative flash.", "frame invert"),
      CodeManualEntry("frame slash", "Frame", "frame slash [color]", "Slices the screen with an anime diagonal cut frame.", "frame slash crimson"),
      CodeManualEntry("shake", "Frame", "shake [on|off]", "Toggles heavy screen impact shake on cast.", "shake on"),
    )

  val skillQuickSnippets: List<Pair<String, String>> =
    listOf(
      "at 500ms" to "at 500ms",
      "@1s" to "@1s vfx nova gold 3",
      "wait 250ms" to "wait 250ms",
      "dur 650ms" to "dur 650ms",
      "loop 2" to "loop 2 vfx slash crimson 2",
      "skill snipe" to "skill snipe 6",
      "skill blink_kill" to "skill blink_kill 3",
      "skill meteor" to "skill meteor 1",
      "skill execute" to "skill execute 1",
      "skill vortex" to "skill vortex 2",
      "skill shockwave" to "skill shockwave 1",
      "skill rally" to "skill rally 3",
      "skill shatter" to "skill shatter 2",
      "skill recall" to "skill recall",
      "skill chain" to "skill chain 3",
      "skill spawn" to "skill spawn knight 1",
      "vfx slash" to "vfx slash crimson 3",
      "vfx lightning" to "vfx lightning cyan 3",
      "vfx vortex" to "vfx vortex violet 4 target",
      "vfx meteor" to "vfx meteor orange 3",
      "vfx nova" to "vfx nova gold 4",
      "frame slash" to "frame slash crimson",
      "frame impact" to "frame impact black",
      "shake on" to "shake on",
    )

  val movementQuickSnippets: List<Pair<String, String>> =
    listOf(
      "adapt pawn" to "adapt pawn",
      "move camel" to "move camel",
      "move zebra" to "move zebra",
      "move giraffe" to "move giraffe",
      "move elephant" to "move elephant",
      "move dabbaba" to "move dabbaba",
      "move hopper" to "move hopper",
      "move phase" to "move phase",
      "move charge" to "move charge 5",
      "move retreat" to "move retreat 3",
      "move flank" to "move flank 4",
      "move mirror" to "move mirror -1 2",
      "move quad" to "move quad 2 1",
      "move ortho" to "move ortho 4",
      "move diag" to "move diag 4",
      "move omni" to "move omni 3",
      "move knight" to "move knight",
      "move king" to "move king",
      "move cross" to "move cross",
      "move ray" to "move ray -1 2 4",
      "move jump" to "move jump -3 0",
      "move range" to "move range 6",
    )

  val quickSnippets: List<Pair<String, String>> = skillQuickSnippets + movementQuickSnippets

  val examples: List<CodeExampleScript> =
    listOf(
      CodeExampleScript(
        title = "Thunder Tempest",
        summary = "Skill Making · Blink Strike + Lightning + Shockwave",
        focusMode = CodingFocusMode.SKILL,
        code = defaultSkillStarterCode,
      ),
      CodeExampleScript(
        title = "Vanguard Stride",
        summary = "Movement Making · Cannon Hopper + Camel + Phase",
        focusMode = CodingFocusMode.MOVEMENT,
        code = defaultMovementStarterCode,
      ),
      CodeExampleScript(
        title = "Meteor Singularity",
        summary = "Skill Making · Gravity Vortex -> Meteor Crater -> Execute",
        focusMode = CodingFocusMode.SKILL,
        code =
          """
            craft skill
            name Meteor Singularity
            adapt queen
            cooldown 3
            mode target
            at 0ms
            frame impact black
            vfx vortex violet 4 target 550ms
            skill vortex 2
            @520ms vfx meteor orange 4 650ms
            @780ms skill meteor 1
            at 1.1s
            vfx nova gold 4 500ms
            skill execute 1
          """.trimIndent(),
      ),
      CodeExampleScript(
        title = "Celestial Cavalier",
        summary = "Movement Making · Elephant + Zebra + Flank + Mirror Wings",
        focusMode = CodingFocusMode.MOVEMENT,
        code =
          """
            craft movement
            name Celestial Cavalier
            adapt knight
            move knight
            move zebra
            move elephant
            move flank 3
            move mirror -1 0
          """.trimIndent(),
      ),
      CodeExampleScript(
        title = "Phantom Cannon",
        summary = "Movement Making · Orthogonal Phase Walk + Hopper + Dabbaba",
        focusMode = CodingFocusMode.MOVEMENT,
        code =
          """
            craft movement
            name Phantom Cannon
            adapt rook
            move ortho 5
            move hopper
            move dabbaba
            move phase
            move charge 6
          """.trimIndent(),
      ),
    )

  fun parseHue(token: String?, fallback: AbilityAccentHue): AbilityAccentHue =
    when (token?.lowercase()) {
      "white", "pure" -> AbilityAccentHue.WHITE
      "black", "dark" -> AbilityAccentHue.BLACK
      "crimson", "red" -> AbilityAccentHue.CRIMSON
      "orange" -> AbilityAccentHue.ORANGE
      "gold", "amber", "yellow" -> AbilityAccentHue.GOLD
      "emerald", "green" -> AbilityAccentHue.EMERALD
      "cyan", "aqua", "ice" -> AbilityAccentHue.CYAN
      "blue" -> AbilityAccentHue.BLUE
      "violet", "purple" -> AbilityAccentHue.VIOLET
      else -> fallback
    }

  fun parsePieceType(token: String?): PieceType? =
    when (token?.lowercase()) {
      "pawn", "pawns" -> PieceType.PAWN
      "knight", "knights", "horse" -> PieceType.KNIGHT
      "bishop", "bishops" -> PieceType.BISHOP
      "rook", "rooks", "tower" -> PieceType.ROOK
      "queen", "queens" -> PieceType.QUEEN
      "archer", "archers" -> PieceType.ARCHER
      "medic", "medics" -> PieceType.MEDIC
      "carriage", "carriages" -> PieceType.CARRIAGE
      "checker", "checkers" -> PieceType.CHECKER_MAN
      "custom", "self" -> PieceType.CUSTOM
      else -> null
    }

  fun parseAdaptTarget(token: String?): AdaptationTargetType? =
    when (token?.lowercase()) {
      "all", "universal", "any" -> AdaptationTargetType.ALL
      "pawn", "pawns" -> AdaptationTargetType.PAWN
      "knight", "knights" -> AdaptationTargetType.KNIGHT
      "bishop", "bishops" -> AdaptationTargetType.BISHOP
      "rook", "rooks" -> AdaptationTargetType.ROOK
      "queen", "queens" -> AdaptationTargetType.QUEEN
      "king", "kings" -> AdaptationTargetType.KING
      "custom", "code", "self" -> AdaptationTargetType.CUSTOM
      else -> null
    }

  fun parseFocusMode(token: String?): CodingFocusMode? =
    when (token?.lowercase()) {
      "skill", "skills", "ability", "vfx" -> CodingFocusMode.SKILL
      "movement", "move", "mobility" -> CodingFocusMode.MOVEMENT
      else -> null
    }
}
