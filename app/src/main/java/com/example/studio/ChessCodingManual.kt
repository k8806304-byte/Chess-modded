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
  val code: String = ChessCodeManual.defaultStarterCode,
  val targetType: AdaptationTargetType = AdaptationTargetType.ALL,
  val enabled: Boolean = true,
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
  val generatedParts: List<CustomPiecePart> = emptyList(),
) {
  val isValid: Boolean
    get() =
      diagnostics.isEmpty() &&
        (hasMovementOverride || generatedParts.isNotEmpty() || ability.timelineClips.isNotEmpty())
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
  val code: String,
)

object ChessCodeManual {
  val defaultStarterCode: String =
    """
      # Code-First Universal Adaptation (no preloaded assets needed)
      name Solar Vanguard
      adapt all
      cooldown 2
      mode target
      form crown cyan
      move ortho 3
      move ray -1 1 4
      at 0ms
      frame impact crimson
      vfx beam cyan 70
      @220ms skill dash 4
      wait 260ms
      dur 650ms
      vfx aura gold 3
      skill elim 1
    """.trimIndent()

  /** 51 documented commands across Time (0-999ms / 0-9999s), Form, Move, Skill, VFX, Frame, Adapt, and Flow. */
  val entries: List<CodeManualEntry> =
    listOf(
      // Flow & Adapt (7)
      CodeManualEntry("name", "Flow", "name <title>", "Names the compiled skill, piece form, & adaptation.", "name Nova Strike"),
      CodeManualEntry("cooldown", "Flow", "cooldown <0..8>", "Sets turn cooldown after casting.", "cooldown 2"),
      CodeManualEntry("mode", "Flow", "mode <target|random> [count]", "Sets target picking or random strikes.", "mode target"),
      CodeManualEntry("adapt", "Adapt", "adapt <all|pawn|knight|bishop|rook|queen|king|custom>", "Binds the coded script to a piece class directly from code.", "adapt all"),
      CodeManualEntry("target", "Adapt", "target <enemy|ally|empty|any>", "Sets targeting alignment for subsequent skill commands.", "target enemy"),
      CodeManualEntry("range", "Adapt", "range <1..7>", "Sets spatial reach radius for following skill commands.", "range 4"),
      CodeManualEntry("shake", "Frame", "shake [on|off]", "Toggles heavy screen impact shake on cast.", "shake on"),

      // In-Code Timing (0-999ms / 0-9999s) (4)
      CodeManualEntry("wait", "Time", "wait <0-999ms | 0-9999s>", "Shifts code execution time forward in ms or seconds.", "wait 250ms"),
      CodeManualEntry("at", "Time", "at <0-999ms | 0-9999s>", "Jumps the code clock to an exact timestamp.", "at 1s"),
      CodeManualEntry("@time", "Time", "@<time> <command>", "Inline timestamp prefix (e.g. @500ms or @2s).", "@500ms vfx pop gold"),
      CodeManualEntry("dur", "Time", "dur <0-999ms | 0-9999s>", "Sets duration for the next or previous clip in ms or s.", "dur 600ms"),

      // Procedural Piece Form Synthesis (Zero preloaded models required) (4)
      CodeManualEntry("form", "Form", "form <blade|crown|tower|orb|titan|prism> [color]", "Builds a full procedural piece visual directly out of code.", "form crown cyan"),
      CodeManualEntry("part diamond", "Form", "part diamond <x> <y> <size> [color]", "Adds a diamond vector layer (0..100 coordinates).", "part diamond 50 30 16 gold"),
      CodeManualEntry("part circle", "Form", "part circle <x> <y> <size> [color]", "Adds a circular core or orb layer in code.", "part circle 50 48 14 cyan"),
      CodeManualEntry("part block", "Form", "part block <x> <y> <w> <h> [color]", "Adds a rectangular pillar or blade bar in code.", "part block 50 78 46 12 gold"),

      // Movement Synthesis (10)
      CodeManualEntry("move ortho", "Move", "move ortho [1..7]", "Adds orthogonal rook-like slides up to range.", "move ortho 4"),
      CodeManualEntry("move diag", "Move", "move diag [1..7]", "Adds diagonal bishop-like slides up to range.", "move diag 4"),
      CodeManualEntry("move omni", "Move", "move omni [1..7]", "Combines orthogonal and diagonal slides up to range.", "move omni 3"),
      CodeManualEntry("move knight", "Move", "move knight", "Grants L-shaped knight leaps.", "move knight"),
      CodeManualEntry("move king", "Move", "move king", "Grants 1-square 8-directional royal steps.", "move king"),
      CodeManualEntry("move cross", "Move", "move cross", "Grants 8-way step + extended diagonal bursts.", "move cross"),
      CodeManualEntry("move pawn", "Move", "move pawn", "Adds pawn forward march and diagonal captures.", "move pawn"),
      CodeManualEntry("move step", "Move", "move step <dr> <dc>", "Adds a custom relative step offset (-4..4).", "move step -1 0"),
      CodeManualEntry("move jump", "Move", "move jump <dr> <dc>", "Adds a custom long-range jump vector (-6..6).", "move jump -3 0"),
      CodeManualEntry("move ray", "Move", "move ray <dr> <dc> [1..7]", "Synthesizes a directional sliding ray along any vector.", "move ray -1 2 3"),

      // Adaptation Skills (17)
      CodeManualEntry("skill elim", "Skill", "skill elim [1..6]", "Eliminates picked or random enemy pieces.", "skill elim 2"),
      CodeManualEntry("skill swap", "Skill", "skill swap [ally|enemy]", "Swaps positions with an ally or enemy.", "skill swap enemy"),
      CodeManualEntry("skill teleport", "Skill", "skill teleport", "Warps to an empty square within range 2.", "skill teleport"),
      CodeManualEntry("skill dash", "Skill", "skill dash [1..7]", "Dashes along a ray, slicing non-royals.", "skill dash 4"),
      CodeManualEntry("skill shield", "Skill", "skill shield [1..3]", "Grants 2nd-Life Ward protection to allies.", "skill shield 2"),
      CodeManualEntry("skill pull", "Skill", "skill pull [ally|enemy] [1..3] [throw]", "Pulls or throws a piece toward or away.", "skill pull enemy 2"),
      CodeManualEntry("skill push", "Skill", "skill push [1..3]", "Knocks a target piece backward 1..3 cells.", "skill push 2"),
      CodeManualEntry("skill freeze", "Skill", "skill freeze [ally|enemy] [targets] [turns]", "Freezes pieces so they cannot move or act.", "skill freeze enemy 1 2"),
      CodeManualEntry("skill spawn", "Skill", "skill spawn <piece> [count]", "Creates new piece(s) from code onto empty squares.", "skill spawn pawn 1"),
      CodeManualEntry("skill morph", "Skill", "skill morph <piece> [ally|enemy]", "Transforms a target piece into another piece type.", "skill morph pawn"),
      CodeManualEntry("skill clone", "Skill", "skill clone [1..3]", "Duplicates the caster onto nearby empty square(s).", "skill clone 1"),
      CodeManualEntry("skill smite", "Skill", "skill smite [radius 1..2]", "Area blast eliminating all non-royal enemies in radius.", "skill smite 1"),
      CodeManualEntry("skill barrier", "Skill", "skill barrier [1..4]", "Builds solid stone barricade tiles out of code.", "skill barrier 2"),
      CodeManualEntry("skill convert", "Skill", "skill convert", "Turns a non-royal enemy piece to your side.", "skill convert"),
      CodeManualEntry("skill revive", "Skill", "skill revive [fallback piece]", "Revives a fallen ally onto an empty square.", "skill revive pawn"),
      CodeManualEntry("skill cleanse", "Skill", "skill cleanse [1..3]", "Thaws frozen allies and grants protective ward.", "skill cleanse 2"),
      CodeManualEntry("skill chain", "Skill", "skill chain [hops 1..4]", "Chain lightning bounce eliminating nearby enemies.", "skill chain 3"),

      // VFX & Frame Codes (9)
      CodeManualEntry("vfx beam", "VFX", "vfx beam <color> [speed] [instant] [multi=N] [srctgt]", "Fires an energy beam across the board.", "vfx beam cyan 80"),
      CodeManualEntry("vfx pop", "VFX", "vfx pop <color> [multi]", "Triggers explosive burst rings on targets.", "vfx pop gold 2"),
      CodeManualEntry("vfx grab", "VFX", "vfx grab <color> [throw|pull|hold] [time]", "Plays tether/grab claws toward targets.", "vfx grab violet pull 500ms"),
      CodeManualEntry("vfx expand", "VFX", "vfx expand <color> [time] [frozen]", "Radiates an expanding shockwave circle.", "vfx expand cyan 600ms frozen"),
      CodeManualEntry("vfx encircle", "VFX", "vfx encircle <color> <size> [self|target] [speed]", "Shrinks a glowing ring into the center.", "vfx encircle gold 3 target 80"),
      CodeManualEntry("vfx aura", "VFX", "vfx aura <color> [size] [self|target] [time]", "Emits a radiating energy aura around pieces.", "vfx aura emerald 3 self 700ms"),
      CodeManualEntry("vfx ray", "VFX", "vfx ray <color> [multi] [time]", "Unleashes angled starburst spears onto targets.", "vfx ray gold 4 500ms"),
      CodeManualEntry("frame impact", "Frame", "frame impact [color]", "Flashes a crisp comic impact frame.", "frame impact black"),
      CodeManualEntry("frame invert", "Frame", "frame invert", "Triggers a high-contrast negative flash.", "frame invert"),
    )

  val quickSnippets: List<Pair<String, String>> =
    listOf(
      "at 500ms" to "at 500ms",
      "@1s" to "@1s vfx pop gold",
      "wait 300ms" to "wait 300ms",
      "dur 700ms" to "dur 700ms",
      "adapt all" to "adapt all",
      "form crown" to "form crown cyan",
      "part diamond" to "part diamond 50 28 16 gold",
      "move omni 3" to "move omni 3",
      "move ray" to "move ray -1 2 4",
      "move jump" to "move jump -3 0",
      "skill spawn" to "skill spawn knight 1",
      "skill clone" to "skill clone 1",
      "skill smite" to "skill smite 1",
      "skill morph" to "skill morph pawn",
      "skill barrier" to "skill barrier 2",
      "skill convert" to "skill convert",
      "skill chain" to "skill chain 3",
      "skill revive" to "skill revive knight",
      "skill cleanse" to "skill cleanse 2",
      "vfx aura" to "vfx aura emerald 3 self",
      "vfx ray" to "vfx ray gold 4",
      "vfx beam" to "vfx beam cyan 80",
      "vfx encircle" to "vfx encircle gold 3 target 80",
      "frame impact" to "frame impact black",
      "shake on" to "shake on",
    )

  val examples: List<CodeExampleScript> =
    listOf(
      CodeExampleScript(
        title = "Solar Vanguard",
        summary = "Procedural crown piece + Dash Strike + Aura",
        code = defaultStarterCode,
      ),
      CodeExampleScript(
        title = "Storm Architect",
        summary = "Synthesizes a Blade piece, spawns Knights & drops Stone Barriers",
        code =
          """
            name Storm Architect
            adapt custom
            cooldown 2
            mode target
            form blade gold
            part circle 50 45 10 cyan
            move knight
            move step -1 0
            at 0ms
            vfx ray cyan 4 600ms
            @150ms skill barrier 2
            at 1s
            vfx aura gold 4 target 700ms
            skill spawn knight 1
          """.trimIndent(),
      ),
      CodeExampleScript(
        title = "Chain Tempest",
        summary = "Nightrider custom rays + 3-hop Chain Lightning with 0-999ms timing",
        code =
          """
            name Chain Tempest
            adapt all
            cooldown 3
            mode target
            form prism violet
            move ray -1 2 3
            move ray -1 -2 3
            at 0ms
            frame impact black
            vfx beam cyan 95 instant
            @180ms vfx ray violet 5 550ms
            @250ms skill chain 3
            wait 450ms
            vfx pop white 3
          """.trimIndent(),
      ),
      CodeExampleScript(
        title = "Alchemist Dominion",
        summary = "Converts an enemy piece, clones self, & heals with Cleanse",
        code =
          """
            name Alchemist Dominion
            adapt queen
            cooldown 4
            mode target
            form orb emerald
            move omni 4
            at 0ms
            frame invert
            vfx encircle emerald 4 target 80
            @350ms skill convert
            at 1.2s
            vfx aura gold 3 self 800ms
            skill cleanse 2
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

  fun buildPresetFormParts(preset: String, colorArgb: Long?): List<CustomPiecePart> {
    val accent = colorArgb ?: AbilityAccentHue.GOLD.argb
    val base =
      CustomPiecePart(
        id = "form_base",
        name = "Base",
        bodyLayer = PieceBodyLayer.BASE,
        tool = BuilderTool.BLOCK,
        points = listOf(NormalizedPoint(22f, 78f), NormalizedPoint(78f, 90f)),
        fillRole = PartFillRole.PRIMARY_BODY,
        filled = true,
        closed = true,
        mirrored = false,
      )
    return when (preset.lowercase()) {
      "blade", "sword" ->
        listOf(
          base,
          CustomPiecePart(
            id = "form_blade_body",
            name = "Blade",
            bodyLayer = PieceBodyLayer.BODY,
            tool = BuilderTool.STRAIGHT,
            points = listOf(NormalizedPoint(50f, 12f), NormalizedPoint(63f, 58f), NormalizedPoint(50f, 76f), NormalizedPoint(37f, 58f)),
            fillRole = PartFillRole.ACCENT_GOLD,
            customColorArgb = colorArgb,
            filled = true,
            closed = true,
            mirrored = false,
          ),
          CustomPiecePart(
            id = "form_blade_guard",
            name = "Guard",
            bodyLayer = PieceBodyLayer.COLLAR,
            tool = BuilderTool.BLOCK,
            points = listOf(NormalizedPoint(26f, 64f), NormalizedPoint(74f, 73f)),
            fillRole = PartFillRole.ACCENT_GOLD,
            customColorArgb = accent,
            filled = true,
            closed = true,
            mirrored = false,
          ),
        )

      "crown" ->
        listOf(
          base,
          CustomPiecePart(
            id = "form_crown_torso",
            name = "Core",
            bodyLayer = PieceBodyLayer.BODY,
            tool = BuilderTool.STRAIGHT,
            points = listOf(NormalizedPoint(30f, 76f), NormalizedPoint(22f, 34f), NormalizedPoint(38f, 50f), NormalizedPoint(50f, 20f), NormalizedPoint(62f, 50f), NormalizedPoint(78f, 34f), NormalizedPoint(70f, 76f)),
            fillRole = PartFillRole.PRIMARY_BODY,
            customColorArgb = colorArgb,
            filled = true,
            closed = true,
            mirrored = false,
          ),
          CustomPiecePart(
            id = "form_crown_gem",
            name = "Gem",
            bodyLayer = PieceBodyLayer.HEAD,
            tool = BuilderTool.CIRCLE,
            points = listOf(NormalizedPoint(50f, 56f), NormalizedPoint(60f, 56f)),
            fillRole = PartFillRole.ACCENT_GOLD,
            customColorArgb = accent,
            filled = true,
            closed = true,
            mirrored = false,
          ),
        )

      "tower" ->
        listOf(
          base,
          CustomPiecePart(
            id = "form_tower_body",
            name = "Tower",
            bodyLayer = PieceBodyLayer.BODY,
            tool = BuilderTool.BLOCK,
            points = listOf(NormalizedPoint(32f, 28f), NormalizedPoint(68f, 78f)),
            fillRole = PartFillRole.PRIMARY_BODY,
            filled = true,
            closed = true,
            mirrored = false,
          ),
          CustomPiecePart(
            id = "form_tower_top",
            name = "Battlement",
            bodyLayer = PieceBodyLayer.CROWN,
            tool = BuilderTool.BLOCK,
            points = listOf(NormalizedPoint(24f, 16f), NormalizedPoint(76f, 32f)),
            fillRole = PartFillRole.ACCENT_GOLD,
            customColorArgb = accent,
            filled = true,
            closed = true,
            mirrored = false,
          ),
        )

      "orb" ->
        listOf(
          base,
          CustomPiecePart(
            id = "form_orb_outer",
            name = "Halo",
            bodyLayer = PieceBodyLayer.BODY,
            tool = BuilderTool.CIRCLE,
            points = listOf(NormalizedPoint(50f, 44f), NormalizedPoint(76f, 44f)),
            fillRole = PartFillRole.ACCENT_GOLD,
            customColorArgb = accent,
            filled = false,
            closed = true,
            strokeWidth = 4.2f,
            mirrored = false,
          ),
          CustomPiecePart(
            id = "form_orb_core",
            name = "Orb",
            bodyLayer = PieceBodyLayer.HEAD,
            tool = BuilderTool.CIRCLE,
            points = listOf(NormalizedPoint(50f, 44f), NormalizedPoint(68f, 44f)),
            fillRole = PartFillRole.PRIMARY_BODY,
            customColorArgb = colorArgb,
            filled = true,
            closed = true,
            mirrored = false,
          ),
        )

      "prism" ->
        listOf(
          base,
          CustomPiecePart(
            id = "form_prism_outer",
            name = "Prism",
            bodyLayer = PieceBodyLayer.BODY,
            tool = BuilderTool.STRAIGHT,
            points = listOf(NormalizedPoint(50f, 14f), NormalizedPoint(78f, 48f), NormalizedPoint(50f, 78f), NormalizedPoint(22f, 48f)),
            fillRole = PartFillRole.PRIMARY_BODY,
            customColorArgb = colorArgb,
            filled = true,
            closed = true,
            mirrored = false,
          ),
          CustomPiecePart(
            id = "form_prism_inner",
            name = "Facet",
            bodyLayer = PieceBodyLayer.DETAIL,
            tool = BuilderTool.STRAIGHT,
            points = listOf(NormalizedPoint(50f, 28f), NormalizedPoint(64f, 48f), NormalizedPoint(50f, 64f), NormalizedPoint(36f, 48f)),
            fillRole = PartFillRole.ACCENT_GOLD,
            customColorArgb = accent,
            filled = true,
            closed = true,
            mirrored = false,
          ),
        )

      else -> // titan
        listOf(
          base,
          CustomPiecePart(
            id = "form_titan_torso",
            name = "Armor",
            bodyLayer = PieceBodyLayer.BODY,
            tool = BuilderTool.STRAIGHT,
            points = listOf(NormalizedPoint(28f, 76f), NormalizedPoint(20f, 42f), NormalizedPoint(50f, 24f), NormalizedPoint(80f, 42f), NormalizedPoint(72f, 76f)),
            fillRole = PartFillRole.PRIMARY_BODY,
            filled = true,
            closed = true,
            mirrored = false,
          ),
          CustomPiecePart(
            id = "form_titan_crest",
            name = "Crest",
            bodyLayer = PieceBodyLayer.CROWN,
            tool = BuilderTool.CIRCLE,
            points = listOf(NormalizedPoint(50f, 22f), NormalizedPoint(60f, 22f)),
            fillRole = PartFillRole.ACCENT_GOLD,
            customColorArgb = accent,
            filled = true,
            closed = true,
            mirrored = false,
          ),
        )
    }
  }
}
