package com.example.studio

import android.content.Context
import com.example.chess.BoardCell
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import java.io.File
import java.util.UUID
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

data class NormalizedPoint(val x: Float, val y: Float)

enum class BuilderTool(val label: String) {
  CURVE("Curve"),
  STRAIGHT("Straight"),
  CIRCLE("Circle"),
  BLOCK("Block"),
}

enum class PartFillRole(val label: String) {
  PRIMARY_BODY("Body"),
  ACCENT_GOLD("Gold"),
  OUTLINE_DETAIL("Detail"),
}

enum class PieceBodyLayer(val label: String) {
  BASE("Base"),
  BODY("Torso"),
  COLLAR("Collar"),
  HEAD("Head"),
  CROWN("Crown"),
  DETAIL("Detail"),
}

data class CustomPiecePart(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val bodyLayer: PieceBodyLayer = PieceBodyLayer.BODY,
  val tool: BuilderTool = BuilderTool.CURVE,
  val points: List<NormalizedPoint> = emptyList(),
  val fillRole: PartFillRole = PartFillRole.PRIMARY_BODY,
  val customColorArgb: Long? = null,
  val filled: Boolean = false,
  val closed: Boolean = false,
  val strokeWidth: Float = 3.2f,
  val mirrored: Boolean = true,
  val visible: Boolean = true,
)

data class GridOffset(val dr: Int, val dc: Int)

data class CustomRay(val dr: Int, val dc: Int, val maxSteps: Int = 7)

enum class CodingFocusMode(val label: String) {
  SKILL("Skill Making"),
  MOVEMENT("Movement Making"),
}

data class CustomMovementProfile(
  val stepOffsets: Set<GridOffset> =
    setOf(GridOffset(-1, 0), GridOffset(1, 0), GridOffset(0, -1), GridOffset(0, 1)),
  val slideOrthogonal: Boolean = false,
  val slideDiagonal: Boolean = false,
  val knightLeaps: Boolean = false,
  val pawnForward: Boolean = false,
  val maxSlideSteps: Int = 7,
  val customRays: List<CustomRay> = emptyList(),
  val camelLeaps: Boolean = false,
  val zebraLeaps: Boolean = false,
  val giraffeLeaps: Boolean = false,
  val elephantLeaps: Boolean = false,
  val dabbabaLeaps: Boolean = false,
  val cannonHopper: Boolean = false,
  val phaseThrough: Boolean = false,
) {
  fun summaryText(): String {
    val tags = mutableListOf<String>()
    if (slideOrthogonal) tags.add("Ortho($maxSlideSteps)")
    if (slideDiagonal) tags.add("Diag($maxSlideSteps)")
    if (knightLeaps) tags.add("Knight")
    if (pawnForward) tags.add("Pawn")
    if (camelLeaps) tags.add("Camel")
    if (zebraLeaps) tags.add("Zebra")
    if (giraffeLeaps) tags.add("Giraffe")
    if (elephantLeaps) tags.add("Elephant")
    if (dabbabaLeaps) tags.add("Dabbaba")
    if (cannonHopper) tags.add("Hopper")
    if (phaseThrough) tags.add("Phase")
    if (stepOffsets.isNotEmpty()) tags.add("${stepOffsets.size} Steps")
    if (customRays.isNotEmpty()) tags.add("${customRays.size} Rays")
    return if (tags.isEmpty()) "Stationary" else tags.joinToString(" · ")
  }
}

data class CustomPieceModel(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val parts: List<CustomPiecePart>,
  val movement: CustomMovementProfile = CustomMovementProfile(),
  val assignedAbilityIds: List<String> = emptyList(), // Max 3 in Arcane variant
  val createdAt: Long = System.currentTimeMillis(),
)

enum class AbilityPatternType(val label: String) {
  TARGETED("Targeted"),
  STRAIGHT_RAY("Straight Ray"),
  RADIUS_BURST("Radius Burst"),
  ROW_CLEAVE("Row Cleave"),
  DASH_RETURN("Dash & Return"),
  TELEPORT("Teleport"),
}

enum class AbilityEffectType(val label: String) {
  ELIMINATE("Eliminate"),
  SECOND_LIFE_WARD("2nd Life Ward"),
  SUMMON_PAWN("Summon Pawn"),
  PUSH_BACK("Knockback"),
}

enum class AbilityTrailStyle(val label: String) {
  NONE("None"),
  WHITE_GHOST("White Trail"),
  RAIL_BEAM("Rail Beam"),
  FIRE_VOLLEY("Fire Volley"),
  SHOCKWAVE("Shockwave"),
  CROSS_SLASH("Cross Slash"),
}

/** 9-color palette shared across Modeler Color tool, Effects (Beam/Pop), and Impact Frame. */
enum class AbilityAccentHue(val label: String, val argb: Long) {
  WHITE("White", 0xFFF8FAFCL),
  BLACK("Black", 0xFF0A0A0EL),
  CRIMSON("Crimson", 0xFFEF4444L),
  ORANGE("Orange", 0xFFF97316L),
  GOLD("Gold", 0xFFF59E0BL),
  EMERALD("Green", 0xFF22C55EL),
  CYAN("Cyan", 0xFF22D3EEL),
  BLUE("Blue", 0xFF3B82F6L),
  VIOLET("Violet", 0xFFA855F7L),
}

enum class AbilityCondition(val label: String) {
  TARGET("Target"),
  RANDOM("Random"),
}

enum class TopToolType(val label: String) {
  SKILL("Skill"),
  EFFECT("Effect"),
  FRAME_EFFECT("Frame Effects"),
}

enum class TimelineCategory {
  SKILL,
  EFFECT,
  FRAME_EFFECT,
}

enum class AbilityTargetMode(val label: String) {
  NEAR("Near"),
  TARGET("Target"),
  RANDOM("Random"),
}

enum class SkillDirection(val label: String, val dr: Int, val dc: Int) {
  FRONT("Front", -1, 0),
  BACK("Back", 1, 0),
  LEFT("Left", 0, -1),
  RIGHT("Right", 0, 1),
}

enum class TimelineSkillKind(val label: String) {
  ELIMINATION("Elimination"),
  SWAP("Swap"),
  TELEPORT("Teleport"),
  DASH("Dash"),
  SHIELD("Shield"),
  PULL("Pull"),
  FREEZE("Freeze"),
  STUN("Stun"),
  SPAWN("Spawn"),
  MORPH("Morph"),
  CLONE("Clone"),
  SMITE("Smite"),
  BARRIER("Barrier"),
  CONVERT("Convert"),
  REVIVE("Revive"),
  CLEANSE("Cleanse"),
  CHAIN("Chain"),
  SNIPE("Snipe"),
  METEOR("Meteor"),
  BLINK_KILL("Blink Strike"),
  RALLY("Rally"),
  SHATTER("Shatter"),
  VORTEX("Vortex"),
  SHOCKWAVE("Shockwave"),
  EXECUTE("Execute"),
  RECALL("Recall"),
}

enum class TimelineEffectKind(val label: String) {
  BEAM("Beam"),
  POP("Pop"),
  GRAB("Grab"),
  EXPANDING_CIRCLE("Expanding Circle"),
  ENCIRCLE("Encircle"),
  SWIRL("Swirl"),
  AURA("Aura"),
  RAY("Ray"),
  SLASH("Slash"),
  LIGHTNING("Lightning"),
  VORTEX("Vortex"),
  METEOR("Meteor"),
  NOVA("Nova"),
}

enum class FrameEffectKind(val label: String) {
  IMPACT_FRAME("Impact Frame"),
  INVERT("Invert"),
  SLASH_FRAME("Slash Frame"),
}

fun defaultLaneForCategory(category: TimelineCategory): Int =
  when (category) {
    TimelineCategory.FRAME_EFFECT -> 0
    TimelineCategory.EFFECT -> 1
    TimelineCategory.SKILL -> 2
  }

data class TimelineClip(
  val id: String = UUID.randomUUID().toString(),
  val category: TimelineCategory,
  val laneIndex: Int = defaultLaneForCategory(category),
  val skillKind: TimelineSkillKind? = null,
  val effectKind: TimelineEffectKind? = null,
  val frameKind: FrameEffectKind? = null,
  val startMs: Int = 0,
  val durationMs: Int = 300,
  val targetCount: Int = 1,
  val targetAlly: Boolean = false,
  val targetEmpty: Boolean = false,
  val rangeSteps: Int = 3,
  val speed: Int = 50,
  val multiple: Int = 1,
  val circleSize: Int = 3,
  val toSelf: Boolean = false,
  val toTarget: Boolean = true,
  val instant: Boolean = false,
  val sourceToTargetPos: Boolean = false,
  val throwBack: Boolean = false,
  val grabMode: Int = 1, // 1 = Throw, 2 = Pull, 3 = Hold
  val freezePulse: Boolean = false,
  val friendlyFire: Boolean = false,
  val targetQueenOrKing: Boolean = false,
  val highContrast: Boolean = true,
  val spawnPieceType: PieceType = PieceType.PAWN,
  val customModelId: String? = null,
  val targetMode: AbilityTargetMode = AbilityTargetMode.TARGET,
  val direction: SkillDirection = SkillDirection.FRONT,
  val isRanger: Boolean = false,
  val secondaryAccentHue: AbilityAccentHue = AbilityAccentHue.VIOLET,
  val accentHue: AbilityAccentHue =
    when {
      frameKind == FrameEffectKind.IMPACT_FRAME -> AbilityAccentHue.BLACK
      frameKind == FrameEffectKind.INVERT -> AbilityAccentHue.WHITE
      frameKind == FrameEffectKind.SLASH_FRAME -> AbilityAccentHue.CRIMSON
      effectKind == TimelineEffectKind.POP -> AbilityAccentHue.GOLD
      effectKind == TimelineEffectKind.GRAB -> AbilityAccentHue.VIOLET
      effectKind == TimelineEffectKind.EXPANDING_CIRCLE -> AbilityAccentHue.CYAN
      effectKind == TimelineEffectKind.ENCIRCLE -> AbilityAccentHue.GOLD
      effectKind == TimelineEffectKind.SWIRL -> AbilityAccentHue.CYAN
      effectKind == TimelineEffectKind.AURA -> AbilityAccentHue.EMERALD
      effectKind == TimelineEffectKind.RAY -> AbilityAccentHue.GOLD
      effectKind == TimelineEffectKind.SLASH -> AbilityAccentHue.CRIMSON
      effectKind == TimelineEffectKind.LIGHTNING -> AbilityAccentHue.CYAN
      effectKind == TimelineEffectKind.VORTEX -> AbilityAccentHue.VIOLET
      effectKind == TimelineEffectKind.METEOR -> AbilityAccentHue.ORANGE
      effectKind == TimelineEffectKind.NOVA -> AbilityAccentHue.GOLD
      skillKind == TimelineSkillKind.ELIMINATION -> AbilityAccentHue.CRIMSON
      skillKind == TimelineSkillKind.SWAP -> AbilityAccentHue.GOLD
      skillKind == TimelineSkillKind.DASH -> AbilityAccentHue.ORANGE
      skillKind == TimelineSkillKind.SHIELD -> AbilityAccentHue.EMERALD
      skillKind == TimelineSkillKind.PULL -> AbilityAccentHue.VIOLET
      skillKind == TimelineSkillKind.FREEZE -> AbilityAccentHue.CYAN
      skillKind == TimelineSkillKind.STUN -> AbilityAccentHue.GOLD
      skillKind == TimelineSkillKind.SPAWN -> AbilityAccentHue.EMERALD
      skillKind == TimelineSkillKind.MORPH -> AbilityAccentHue.VIOLET
      skillKind == TimelineSkillKind.CLONE -> AbilityAccentHue.CYAN
      skillKind == TimelineSkillKind.SMITE -> AbilityAccentHue.CRIMSON
      skillKind == TimelineSkillKind.BARRIER -> AbilityAccentHue.GOLD
      skillKind == TimelineSkillKind.CONVERT -> AbilityAccentHue.VIOLET
      skillKind == TimelineSkillKind.REVIVE -> AbilityAccentHue.EMERALD
      skillKind == TimelineSkillKind.CLEANSE -> AbilityAccentHue.WHITE
      skillKind == TimelineSkillKind.CHAIN -> AbilityAccentHue.CYAN
      skillKind == TimelineSkillKind.SNIPE -> AbilityAccentHue.CYAN
      skillKind == TimelineSkillKind.METEOR -> AbilityAccentHue.ORANGE
      skillKind == TimelineSkillKind.BLINK_KILL -> AbilityAccentHue.CRIMSON
      skillKind == TimelineSkillKind.RALLY -> AbilityAccentHue.EMERALD
      skillKind == TimelineSkillKind.SHATTER -> AbilityAccentHue.GOLD
      skillKind == TimelineSkillKind.VORTEX -> AbilityAccentHue.VIOLET
      skillKind == TimelineSkillKind.SHOCKWAVE -> AbilityAccentHue.BLUE
      skillKind == TimelineSkillKind.EXECUTE -> AbilityAccentHue.CRIMSON
      skillKind == TimelineSkillKind.RECALL -> AbilityAccentHue.CYAN
      else -> AbilityAccentHue.CYAN
    },
) {
  val title: String
    get() =
      when (category) {
        TimelineCategory.SKILL -> skillKind?.label ?: "Skill"
        TimelineCategory.EFFECT -> effectKind?.label ?: "Effect"
        TimelineCategory.FRAME_EFFECT -> frameKind?.label ?: "Frame"
      }
}

fun defaultAbilityTimelineClips(): List<TimelineClip> =
  listOf(
    TimelineClip(
      category = TimelineCategory.FRAME_EFFECT,
      frameKind = FrameEffectKind.IMPACT_FRAME,
      startMs = 0,
      durationMs = 240,
      accentHue = AbilityAccentHue.BLACK,
    ),
    TimelineClip(
      category = TimelineCategory.EFFECT,
      effectKind = TimelineEffectKind.BEAM,
      startMs = 140,
      durationMs = 420,
      speed = 60,
      multiple = 1,
      toSelf = false,
      toTarget = true,
      accentHue = AbilityAccentHue.CYAN,
    ),
    TimelineClip(
      category = TimelineCategory.SKILL,
      skillKind = TimelineSkillKind.ELIMINATION,
      startMs = 300,
      durationMs = 320,
      targetCount = 1,
      accentHue = AbilityAccentHue.CRIMSON,
    ),
  )

data class CustomAbility(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Arcane Cut",
  val cooldown: Int = 3,
  val isSelect: Boolean = true,
  val targetQueenOrKing: Boolean = false,
  val selectCount: Int = 1,
  val isRandom: Boolean = false,
  val randomCount: Int = 2,
  val patternType: AbilityPatternType = AbilityPatternType.TARGETED,
  val effectType: AbilityEffectType = AbilityEffectType.ELIMINATE,
  val friendlyFire: Boolean = false,
  val iFrames: Boolean = true,
  val impactFrames: Boolean = true,
  val trailStyle: AbilityTrailStyle = AbilityTrailStyle.CROSS_SLASH,
  val accentHue: AbilityAccentHue = AbilityAccentHue.CYAN,
  val heavyShake: Boolean = true,
  val condition: AbilityCondition = AbilityCondition.TARGET,
  val timelineClips: List<TimelineClip> = defaultAbilityTimelineClips(),
) {
  val totalTimelineMs: Int
    get() =
      (timelineClips.maxOfOrNull { it.startMs + it.durationMs } ?: 900).coerceIn(300, 9_999_000)

  fun targetingSummary(): String {
    val firstSkill = timelineClips.filter { it.category == TimelineCategory.SKILL }.minByOrNull { it.startMs }
    val count =
      if (firstSkill?.skillKind == TimelineSkillKind.ELIMINATION) firstSkill.targetCount.coerceIn(1, 6)
      else selectCount
    return when {
      isRandom || condition == AbilityCondition.RANDOM -> "Random(${randomCount}) · No Q/K"
      isSelect || condition == AbilityCondition.TARGET -> "Target($count)"
      else -> patternType.label
    }
  }
}

enum class StudioTab(val label: String) {
  BUILD_PIECE("Build"),
  MY_MODELS("My Models"),
  ABILITY_BUILDER("Ability Builder"),
  OWNED_ABILITIES("Abilities"),
  CODING("Coding"),
}

data class StudioBundle(
  val earlyAccessEnabled: Boolean = false,
  val models: List<CustomPieceModel> = emptyList(),
  val abilities: List<CustomAbility> = emptyList(),
  val universalAdaptations: List<UniversalCodeAdaptation> = emptyList(),
)

object OwnThingsRepository {
  private const val FILE_NAME = "own_things_v1.json"

  @Volatile private var appFilesDir: File? = null

  fun attachContext(context: Context) {
    appFilesDir = context.applicationContext.filesDir
  }

  fun load(): StudioBundle {
    val dir = appFilesDir ?: return StudioBundle()
    val file = File(dir, FILE_NAME)
    if (!file.exists()) return StudioBundle()
    return runCatching { decodeBundle(JSONObject(file.readText())) }.getOrDefault(StudioBundle())
  }

  fun save(bundle: StudioBundle) {
    val dir = appFilesDir ?: return
    runCatching {
      val file = File(dir, FILE_NAME)
      file.writeText(encodeBundle(bundle).toString())
    }
  }

  private fun encodeBundle(bundle: StudioBundle): JSONObject =
    JSONObject().apply {
      put("earlyAccessEnabled", bundle.earlyAccessEnabled)
      put("models", JSONArray().apply { bundle.models.forEach { put(encodeModel(it)) } })
      put("abilities", JSONArray().apply { bundle.abilities.forEach { put(encodeAbility(it)) } })
      put(
        "universalAdaptations",
        JSONArray().apply {
          bundle.universalAdaptations.forEach { a ->
            put(
              JSONObject().apply {
                put("id", a.id)
                put("name", a.name)
                put("code", a.code)
                put("targetType", a.targetType.name)
                put("enabled", a.enabled)
                put("focusMode", a.focusMode.name)
              }
            )
          }
        },
      )
    }

  private fun decodeBundle(obj: JSONObject): StudioBundle {
    val early = obj.optBoolean("earlyAccessEnabled", false)
    val modelsArr = obj.optJSONArray("models") ?: JSONArray()
    val models =
      (0 until modelsArr.length()).mapNotNull { i ->
        runCatching { decodeModel(modelsArr.getJSONObject(i)) }.getOrNull()
      }
    val abArr = obj.optJSONArray("abilities") ?: JSONArray()
    val abilities =
      (0 until abArr.length()).mapNotNull { i ->
        runCatching { decodeAbility(abArr.getJSONObject(i)) }.getOrNull()
      }
    val adArr = obj.optJSONArray("universalAdaptations") ?: JSONArray()
    val adaptations =
      (0 until adArr.length()).mapNotNull { i ->
        runCatching {
          val ao = adArr.getJSONObject(i)
          UniversalCodeAdaptation(
            id = ao.optString("id", UUID.randomUUID().toString()),
            name = ao.optString("name", "Coded Script"),
            code = ao.optString("code", ChessCodeManual.defaultStarterCode),
            targetType =
              runCatching { AdaptationTargetType.valueOf(ao.optString("targetType")) }
                .getOrDefault(AdaptationTargetType.ALL),
            enabled = ao.optBoolean("enabled", true),
            focusMode =
              runCatching { CodingFocusMode.valueOf(ao.optString("focusMode")) }
                .getOrDefault(CodingFocusMode.SKILL),
          )
        }.getOrNull()
      }
    return StudioBundle(
      earlyAccessEnabled = early,
      models = models,
      abilities = abilities,
      universalAdaptations = adaptations,
    )
  }

  private fun encodeModel(m: CustomPieceModel): JSONObject =
    JSONObject().apply {
      put("id", m.id)
      put("name", m.name)
      put("createdAt", m.createdAt)
      put(
        "parts",
        JSONArray().apply {
          m.parts.forEach { p ->
            put(
              JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("bodyLayer", p.bodyLayer.name)
                put("tool", p.tool.name)
                put("fillRole", p.fillRole.name)
                p.customColorArgb?.let { put("customColorArgb", it) }
                put("filled", p.filled)
                put("closed", p.closed)
                put("strokeWidth", p.strokeWidth.toDouble())
                put("mirrored", p.mirrored)
                put("visible", p.visible)
                put(
                  "points",
                  JSONArray().apply {
                    p.points.forEach { pt ->
                      put(
                        JSONObject().apply {
                          put("x", pt.x.toDouble())
                          put("y", pt.y.toDouble())
                        }
                      )
                    }
                  },
                )
              }
            )
          }
        },
      )
      put(
        "movement",
        JSONObject().apply {
          put("slideOrthogonal", m.movement.slideOrthogonal)
          put("slideDiagonal", m.movement.slideDiagonal)
          put("knightLeaps", m.movement.knightLeaps)
          put("pawnForward", m.movement.pawnForward)
          put("maxSlideSteps", m.movement.maxSlideSteps)
          put("camelLeaps", m.movement.camelLeaps)
          put("zebraLeaps", m.movement.zebraLeaps)
          put("giraffeLeaps", m.movement.giraffeLeaps)
          put("elephantLeaps", m.movement.elephantLeaps)
          put("dabbabaLeaps", m.movement.dabbabaLeaps)
          put("cannonHopper", m.movement.cannonHopper)
          put("phaseThrough", m.movement.phaseThrough)
          put(
            "stepOffsets",
            JSONArray().apply {
              m.movement.stepOffsets.forEach { off ->
                put(
                  JSONObject().apply {
                    put("dr", off.dr)
                    put("dc", off.dc)
                  }
                )
              }
            },
          )
          put(
            "customRays",
            JSONArray().apply {
              m.movement.customRays.forEach { ray ->
                put(
                  JSONObject().apply {
                    put("dr", ray.dr)
                    put("dc", ray.dc)
                    put("maxSteps", ray.maxSteps)
                  }
                )
              }
            },
          )
        },
      )
      put(
        "assignedAbilityIds",
        JSONArray().apply { m.assignedAbilityIds.take(3).forEach { put(it) } },
      )
    }

  private fun decodeModel(obj: JSONObject): CustomPieceModel {
    val partsArr = obj.optJSONArray("parts") ?: JSONArray()
    val parts =
      (0 until partsArr.length()).map { i ->
        val po = partsArr.getJSONObject(i)
        val ptsArr = po.optJSONArray("points") ?: JSONArray()
        val pts =
          (0 until ptsArr.length()).map { j ->
            val pt = ptsArr.getJSONObject(j)
            NormalizedPoint(pt.optDouble("x", 50.0).toFloat(), pt.optDouble("y", 50.0).toFloat())
          }
        val colorOpt =
          if (po.has("customColorArgb") && !po.isNull("customColorArgb")) po.optLong("customColorArgb")
          else null
        CustomPiecePart(
          id = po.optString("id", UUID.randomUUID().toString()),
          name = po.optString("name", "Layer ${i + 1}"),
          bodyLayer =
            runCatching { PieceBodyLayer.valueOf(po.optString("bodyLayer")) }.getOrDefault(PieceBodyLayer.BODY),
          tool = runCatching { BuilderTool.valueOf(po.optString("tool")) }.getOrDefault(BuilderTool.CURVE),
          points = pts,
          fillRole =
            runCatching { PartFillRole.valueOf(po.optString("fillRole")) }.getOrDefault(PartFillRole.PRIMARY_BODY),
          customColorArgb = colorOpt,
          filled = po.optBoolean("filled", false),
          closed = po.optBoolean("closed", false),
          strokeWidth = po.optDouble("strokeWidth", 3.2).toFloat(),
          mirrored = po.optBoolean("mirrored", true),
          visible = po.optBoolean("visible", true),
        )
      }
    val mvObj = obj.optJSONObject("movement") ?: JSONObject()
    val offArr = mvObj.optJSONArray("stepOffsets") ?: JSONArray()
    val offsets =
      (0 until offArr.length()).map { i ->
        val o = offArr.getJSONObject(i)
        GridOffset(o.optInt("dr"), o.optInt("dc"))
      }.toSet()
    val raysArr = mvObj.optJSONArray("customRays") ?: JSONArray()
    val customRays =
      (0 until raysArr.length()).map { i ->
        val ro = raysArr.getJSONObject(i)
        CustomRay(
          dr = ro.optInt("dr"),
          dc = ro.optInt("dc"),
          maxSteps = ro.optInt("maxSteps", 7).coerceIn(1, 7),
        )
      }
    val abArr = obj.optJSONArray("assignedAbilityIds") ?: JSONArray()
    val assigned = (0 until abArr.length()).map { abArr.getString(it) }.take(3)
    return CustomPieceModel(
      id = obj.optString("id", UUID.randomUUID().toString()),
      name = obj.optString("name", "Custom Piece"),
      parts = parts,
      movement =
        CustomMovementProfile(
          stepOffsets = offsets,
          slideOrthogonal = mvObj.optBoolean("slideOrthogonal", false),
          slideDiagonal = mvObj.optBoolean("slideDiagonal", false),
          knightLeaps = mvObj.optBoolean("knightLeaps", false),
          pawnForward = mvObj.optBoolean("pawnForward", false),
          maxSlideSteps = mvObj.optInt("maxSlideSteps", 7),
          customRays = customRays,
          camelLeaps = mvObj.optBoolean("camelLeaps", false),
          zebraLeaps = mvObj.optBoolean("zebraLeaps", false),
          giraffeLeaps = mvObj.optBoolean("giraffeLeaps", false),
          elephantLeaps = mvObj.optBoolean("elephantLeaps", false),
          dabbabaLeaps = mvObj.optBoolean("dabbabaLeaps", false),
          cannonHopper = mvObj.optBoolean("cannonHopper", false),
          phaseThrough = mvObj.optBoolean("phaseThrough", false),
        ),
      assignedAbilityIds = assigned,
      createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
    )
  }

  private fun decodeAccentHue(raw: String): AbilityAccentHue {
    return when (raw) {
      "AMBER" -> AbilityAccentHue.GOLD
      "PURE" -> AbilityAccentHue.WHITE
      else -> runCatching { AbilityAccentHue.valueOf(raw) }.getOrDefault(AbilityAccentHue.CYAN)
    }
  }

  private fun encodeAbility(a: CustomAbility): JSONObject =
    JSONObject().apply {
      put("id", a.id)
      put("name", a.name)
      put("cooldown", a.cooldown)
      put("isSelect", a.isSelect)
      put("targetQueenOrKing", a.targetQueenOrKing)
      put("selectCount", a.selectCount)
      put("isRandom", a.isRandom)
      put("randomCount", a.randomCount)
      put("patternType", a.patternType.name)
      put("effectType", a.effectType.name)
      put("friendlyFire", a.friendlyFire)
      put("iFrames", a.iFrames)
      put("impactFrames", a.impactFrames)
      put("trailStyle", a.trailStyle.name)
      put("accentHue", a.accentHue.name)
      put("heavyShake", a.heavyShake)
      put("condition", a.condition.name)
      put(
        "timelineClips",
        JSONArray().apply {
          a.timelineClips.forEach { clip ->
            put(
              JSONObject().apply {
                put("id", clip.id)
                put("category", clip.category.name)
                put("laneIndex", clip.laneIndex)
                clip.skillKind?.let { put("skillKind", it.name) }
                clip.effectKind?.let { put("effectKind", it.name) }
                clip.frameKind?.let { put("frameKind", it.name) }
                put("startMs", clip.startMs)
                put("durationMs", clip.durationMs)
                put("targetCount", clip.targetCount)
                put("targetAlly", clip.targetAlly)
                put("targetEmpty", clip.targetEmpty)
                put("rangeSteps", clip.rangeSteps)
                put("speed", clip.speed)
                put("multiple", clip.multiple)
                put("circleSize", clip.circleSize)
                put("toSelf", clip.toSelf)
                put("toTarget", clip.toTarget)
                put("instant", clip.instant)
                put("sourceToTargetPos", clip.sourceToTargetPos)
                put("throwBack", clip.throwBack)
                put("grabMode", clip.grabMode)
                put("freezePulse", clip.freezePulse)
                put("friendlyFire", clip.friendlyFire)
                put("targetQueenOrKing", clip.targetQueenOrKing)
                put("highContrast", clip.highContrast)
                put("spawnPieceType", clip.spawnPieceType.name)
                clip.customModelId?.let { put("customModelId", it) }
                put("targetMode", clip.targetMode.name)
                put("direction", clip.direction.name)
                put("isRanger", clip.isRanger)
                put("secondaryAccentHue", clip.secondaryAccentHue.name)
                put("accentHue", clip.accentHue.name)
              }
            )
          }
        },
      )
    }

  private fun decodeAbility(obj: JSONObject): CustomAbility {
    val clipsArr = obj.optJSONArray("timelineClips")
    val clips =
      if (clipsArr != null) {
        (0 until clipsArr.length()).mapNotNull { i ->
          val co = clipsArr.getJSONObject(i)
          val cat = runCatching { TimelineCategory.valueOf(co.optString("category")) }.getOrNull() ?: return@mapNotNull null
          val sk =
            co.optString("skillKind").takeIf { it.isNotEmpty() }?.let { raw ->
              runCatching { TimelineSkillKind.valueOf(raw) }.getOrNull()
            }
          val ek =
            co.optString("effectKind").takeIf { it.isNotEmpty() }?.let { raw ->
              when (raw) {
                "SMOKE" -> TimelineEffectKind.POP
                else -> runCatching { TimelineEffectKind.valueOf(raw) }.getOrNull()
              }
            }
          val fk =
            co.optString("frameKind").takeIf { it.isNotEmpty() }?.let { raw ->
              when (raw) {
                "BW_IMPACT", "CRIMSON_PARRY", "COMIC_SHATTER", "GOLD_OVERDRIVE" -> FrameEffectKind.IMPACT_FRAME
                "NEGATIVE_SNAP", "VOID_ECLIPSE", "WHITE_IFRAME" -> FrameEffectKind.INVERT
                else -> runCatching { FrameEffectKind.valueOf(raw) }.getOrNull()
              }
            }
          if (cat == TimelineCategory.SKILL && sk == null) return@mapNotNull null
          if (cat == TimelineCategory.EFFECT && ek == null) return@mapNotNull null
          if (cat == TimelineCategory.FRAME_EFFECT && fk == null) return@mapNotNull null
          TimelineClip(
            id = co.optString("id", UUID.randomUUID().toString()),
            category = cat,
            laneIndex = co.optInt("laneIndex", defaultLaneForCategory(cat)).coerceIn(0, 2),
            skillKind = sk,
            effectKind = ek,
            frameKind = fk,
            startMs = co.optInt("startMs", 0).coerceIn(0, 9_999_000),
            durationMs = co.optInt("durationMs", 300).coerceIn(10, 9_999_000),
            targetCount = co.optInt("targetCount", 1).coerceIn(1, 10),
            targetAlly = co.optBoolean("targetAlly", false),
            targetEmpty = co.optBoolean("targetEmpty", false),
            rangeSteps = co.optInt("rangeSteps", 3).coerceIn(1, 10),
            speed = co.optInt("speed", 50).coerceIn(10, 200),
            multiple = co.optInt("multiple", 1).coerceIn(1, 6),
            circleSize = co.optInt("circleSize", 3).coerceIn(1, 6),
            toSelf = co.optBoolean("toSelf", false),
            toTarget = co.optBoolean("toTarget", true),
            instant = co.optBoolean("instant", false),
            sourceToTargetPos = co.optBoolean("sourceToTargetPos", false),
            throwBack = co.optBoolean("throwBack", false),
            grabMode = co.optInt("grabMode", 1).coerceIn(1, 3),
            freezePulse = co.optBoolean("freezePulse", false),
            friendlyFire = co.optBoolean("friendlyFire", false),
            targetQueenOrKing = co.optBoolean("targetQueenOrKing", false),
            highContrast = co.optBoolean("highContrast", true),
            spawnPieceType =
              co.optString("spawnPieceType").takeIf { it.isNotEmpty() }?.let { raw ->
                runCatching { PieceType.valueOf(raw) }.getOrDefault(PieceType.PAWN)
              } ?: PieceType.PAWN,
            customModelId = co.optString("customModelId").takeIf { it.isNotEmpty() },
            targetMode =
              runCatching { AbilityTargetMode.valueOf(co.optString("targetMode")) }
                .getOrDefault(AbilityTargetMode.TARGET),
            direction =
              runCatching { SkillDirection.valueOf(co.optString("direction")) }
                .getOrDefault(SkillDirection.FRONT),
            isRanger = co.optBoolean("isRanger", false),
            secondaryAccentHue =
              if (co.has("secondaryAccentHue")) decodeAccentHue(co.optString("secondaryAccentHue"))
              else AbilityAccentHue.VIOLET,
            accentHue = decodeAccentHue(co.optString("accentHue")),
          )
        }
      } else {
        defaultAbilityTimelineClips()
      }
    val cond =
      runCatching { AbilityCondition.valueOf(obj.optString("condition")) }
        .getOrDefault(if (obj.optBoolean("isRandom", false)) AbilityCondition.RANDOM else AbilityCondition.TARGET)
    return CustomAbility(
      id = obj.optString("id", UUID.randomUUID().toString()),
      name = obj.optString("name", "Custom Skill"),
      cooldown = obj.optInt("cooldown", 3),
      isSelect = obj.optBoolean("isSelect", cond == AbilityCondition.TARGET),
      targetQueenOrKing = obj.optBoolean("targetQueenOrKing", false),
      selectCount = obj.optInt("selectCount", 1),
      isRandom = obj.optBoolean("isRandom", cond == AbilityCondition.RANDOM),
      randomCount = obj.optInt("randomCount", 2),
      patternType =
        runCatching { AbilityPatternType.valueOf(obj.optString("patternType")) }
          .getOrDefault(AbilityPatternType.TARGETED),
      effectType =
        runCatching { AbilityEffectType.valueOf(obj.optString("effectType")) }
          .getOrDefault(AbilityEffectType.ELIMINATE),
      friendlyFire = obj.optBoolean("friendlyFire", false),
      iFrames = obj.optBoolean("iFrames", true),
      impactFrames = obj.optBoolean("impactFrames", true),
      trailStyle =
        runCatching { AbilityTrailStyle.valueOf(obj.optString("trailStyle")) }
          .getOrDefault(AbilityTrailStyle.CROSS_SLASH),
      accentHue = decodeAccentHue(obj.optString("accentHue")),
      heavyShake = obj.optBoolean("heavyShake", true),
      condition = cond,
      timelineClips = clips,
    )
  }

  /** Helper to compute reachable preview squares on an 8x8 board for Functionality & Movement Studio. */
  fun computeMovementPreview(
    profile: CustomMovementProfile,
    origin: BoardCell = BoardCell(4, 3),
    board: List<List<Piece?>>? = null,
    moverColor: PieceColor = PieceColor.WHITE,
  ): Set<BoardCell> {
    val res = mutableSetOf<BoardCell>()
    fun canLand(r: Int, c: Int): Boolean {
      if (r !in 0..7 || c !in 0..7 || (r == origin.row && c == origin.col)) return false
      val occ = board?.getOrNull(r)?.getOrNull(c) ?: return true
      return occ.color != moverColor
    }

    for (off in profile.stepOffsets) {
      val r = origin.row + off.dr
      val c = origin.col + off.dc
      if (canLand(r, c)) res.add(BoardCell(r, c))
    }

    fun addLeaps(deltas: List<Pair<Int, Int>>) {
      for ((dr, dc) in deltas) {
        val r = origin.row + dr
        val c = origin.col + dc
        if (canLand(r, c)) res.add(BoardCell(r, c))
      }
    }

    if (profile.knightLeaps) addLeaps(listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1))
    if (profile.camelLeaps) addLeaps(listOf(-3 to -1, -3 to 1, -1 to -3, -1 to 3, 1 to -3, 1 to 3, 3 to -1, 3 to 1))
    if (profile.zebraLeaps) addLeaps(listOf(-3 to -2, -3 to 2, -2 to -3, -2 to 3, 2 to -3, 2 to 3, 3 to -2, 3 to 2))
    if (profile.giraffeLeaps) addLeaps(listOf(-4 to -1, -4 to 1, -1 to -4, -1 to 4, 1 to -4, 1 to 4, 4 to -1, 4 to 1))
    if (profile.elephantLeaps) addLeaps(listOf(-2 to -2, -2 to 2, 2 to -2, 2 to 2))
    if (profile.dabbabaLeaps) addLeaps(listOf(-2 to 0, 2 to 0, 0 to -2, 0 to 2))

    if (profile.pawnForward) {
      if (origin.row - 1 in 0..7 && board?.getOrNull(origin.row - 1)?.getOrNull(origin.col) == null) {
        res.add(BoardCell(origin.row - 1, origin.col))
        if (origin.row - 2 in 0..7 && board?.getOrNull(origin.row - 2)?.getOrNull(origin.col) == null) {
          res.add(BoardCell(origin.row - 2, origin.col))
        }
      }
      if (board != null) {
        for (dc in listOf(-1, 1)) {
          val nr = origin.row - 1
          val nc = origin.col + dc
          if (nr in 0..7 && nc in 0..7) {
            val occ = board[nr][nc]
            if (occ != null && occ.color != moverColor) res.add(BoardCell(nr, nc))
          }
        }
      }
    }

    fun castRay(dr: Int, dc: Int, stepsLimit: Int) {
      var blockersSeen = 0
      val maxBlockers = if (profile.phaseThrough) 1 else 0
      for (step in 1..stepsLimit.coerceIn(1, 7)) {
        val r = origin.row + dr * step
        val c = origin.col + dc * step
        if (r !in 0..7 || c !in 0..7) break
        val occ = board?.getOrNull(r)?.getOrNull(c)
        if (occ == null) {
          res.add(BoardCell(r, c))
        } else {
          if (occ.color != moverColor) res.add(BoardCell(r, c))
          if (blockersSeen < maxBlockers) {
            blockersSeen++
          } else {
            break
          }
        }
      }
    }

    val dirs = mutableListOf<Pair<Int, Int>>()
    if (profile.slideOrthogonal) dirs.addAll(listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
    if (profile.slideDiagonal) dirs.addAll(listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
    val maxSteps = profile.maxSlideSteps.coerceIn(1, 7)
    for ((dr, dc) in dirs) castRay(dr, dc, maxSteps)
    for (ray in profile.customRays) {
      if (ray.dr == 0 && ray.dc == 0) continue
      castRay(ray.dr, ray.dc, ray.maxSteps)
    }

    if (profile.cannonHopper) {
      val ortho = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
      for ((dr, dc) in ortho) {
        var jumpedScreen = false
        for (step in 1..maxSteps) {
          val r = origin.row + dr * step
          val c = origin.col + dc * step
          if (r !in 0..7 || c !in 0..7) break
          val occ = board?.getOrNull(r)?.getOrNull(c)
          if (!jumpedScreen) {
            if (occ == null) res.add(BoardCell(r, c))
            else jumpedScreen = true
          } else if (occ != null) {
            if (occ.color != moverColor) res.add(BoardCell(r, c))
            break
          }
        }
      }
    }
    return res
  }
}

object AbilityTargetingRules {
  const val TELEPORT_DEBUFF_RANGE = 2

  fun randomCandidateTargets(
    ability: CustomAbility,
    board: List<List<Piece?>>,
    casterColor: PieceColor = PieceColor.WHITE,
  ): Set<BoardCell> {
    val res = mutableSetOf<BoardCell>()
    for (r in board.indices) {
      for (c in board[r].indices) {
        val p = board[r][c] ?: continue
        val isRoyal = p.type == PieceType.QUEEN || p.type == PieceType.KING
        if (p.color != casterColor && p.type != PieceType.BARRICADE && !isRoyal) {
          res.add(BoardCell(r, c))
        }
      }
    }
    return res
  }

  fun targetPoolForSkill(
    skillClip: TimelineClip,
    board: List<List<Piece?>>,
    casterCell: BoardCell,
    casterColor: PieceColor = PieceColor.WHITE,
  ): Set<BoardCell> {
    val res = mutableSetOf<BoardCell>()
    when (skillClip.skillKind) {
      TimelineSkillKind.TELEPORT -> {
        // Debuffed range <= 2 Chebyshev cells onto empty squares
        for (r in board.indices) {
          for (c in board[r].indices) {
            if (board[r][c] != null) continue
            val dist = maxOf(abs(r - casterCell.row), abs(c - casterCell.col))
            if (dist in 1..TELEPORT_DEBUFF_RANGE) {
              res.add(BoardCell(r, c))
            }
          }
        }
      }

      TimelineSkillKind.SWAP -> {
        for (r in board.indices) {
          for (c in board[r].indices) {
            val cell = BoardCell(r, c)
            if (cell == casterCell) continue
            val p = board[r][c] ?: continue
            if (p.type == PieceType.KING || p.type == PieceType.BARRICADE) continue
            if (skillClip.targetAlly) {
              if (p.color == casterColor) res.add(cell)
            } else {
              if (p.color != casterColor) res.add(cell)
            }
          }
        }
      }

      TimelineSkillKind.DASH -> {
        val maxRange = skillClip.rangeSteps.coerceIn(1, 7)
        val dirs =
          listOf(
            -1 to 0,
            1 to 0,
            0 to -1,
            0 to 1,
            -1 to -1,
            -1 to 1,
            1 to -1,
            1 to 1,
          )
        for ((dr, dc) in dirs) {
          for (step in 1..maxRange) {
            val r = casterCell.row + dr * step
            val c = casterCell.col + dc * step
            if (r !in board.indices || c !in board[r].indices) break
            val p = board[r][c]
            if (p == null) {
              res.add(BoardCell(r, c))
            } else {
              val isRoyal = p.type == PieceType.QUEEN || p.type == PieceType.KING
              if (p.color != casterColor && p.type != PieceType.BARRICADE && !isRoyal) {
                res.add(BoardCell(r, c))
              } else {
                break
              }
            }
          }
        }
      }

      TimelineSkillKind.SHIELD -> {
        for (r in board.indices) {
          for (c in board[r].indices) {
            val p = board[r][c] ?: continue
            if (p.color == casterColor && p.type != PieceType.BARRICADE) {
              res.add(BoardCell(r, c))
            }
          }
        }
      }

      TimelineSkillKind.PULL -> {
        for (r in board.indices) {
          for (c in board[r].indices) {
            val cell = BoardCell(r, c)
            if (cell == casterCell) continue
            val p = board[r][c] ?: continue
            if (p.type == PieceType.KING || p.type == PieceType.BARRICADE) continue
            val teamMatch = if (skillClip.targetAlly) p.color == casterColor else p.color != casterColor
            if (!teamMatch) continue
            val dr =
              if (skillClip.throwBack) Integer.signum(r - casterCell.row)
              else Integer.signum(casterCell.row - r)
            val dc =
              if (skillClip.throwBack) Integer.signum(c - casterCell.col)
              else Integer.signum(casterCell.col - c)
            val nr = r + dr
            val nc = c + dc
            if (nr in board.indices && nc in board[nr].indices && (nr != casterCell.row || nc != casterCell.col) && board[nr][nc] == null) {
              res.add(cell)
            }
          }
        }
      }

      TimelineSkillKind.FREEZE -> {
        for (r in board.indices) {
          for (c in board[r].indices) {
            val cell = BoardCell(r, c)
            if (cell == casterCell) continue
            val p = board[r][c] ?: continue
            if (p.type == PieceType.KING || p.type == PieceType.BARRICADE || p.type == PieceType.WALL || p.type == PieceType.GATE) continue
            if (skillClip.targetAlly) {
              if (p.color == casterColor) res.add(cell)
            } else {
              if (p.color != casterColor) res.add(cell)
            }
          }
        }
      }

      TimelineSkillKind.STUN -> {
        res.addAll(resolveDirectionalEnemyPool(skillClip, board, casterCell, casterColor))
      }

      TimelineSkillKind.SPAWN,
      TimelineSkillKind.CLONE,
      TimelineSkillKind.BARRIER,
      TimelineSkillKind.REVIVE -> {
        val maxDist = if (skillClip.rangeSteps in 1..6) skillClip.rangeSteps else 7
        for (r in board.indices) {
          for (c in board[r].indices) {
            if (board[r][c] != null) continue
            val dist = maxOf(abs(r - casterCell.row), abs(c - casterCell.col))
            if (dist in 1..maxDist) res.add(BoardCell(r, c))
          }
        }
      }

      TimelineSkillKind.MORPH -> {
        for (r in board.indices) {
          for (c in board[r].indices) {
            val cell = BoardCell(r, c)
            if (cell == casterCell) continue
            val p = board[r][c] ?: continue
            if (p.type == PieceType.KING || p.type == PieceType.BARRICADE || p.type == PieceType.WALL || p.type == PieceType.GATE) continue
            if (skillClip.targetAlly) {
              if (p.color == casterColor) res.add(cell)
            } else {
              if (p.color != casterColor) res.add(cell)
            }
          }
        }
      }

      TimelineSkillKind.CONVERT -> {
        for (r in board.indices) {
          for (c in board[r].indices) {
            val p = board[r][c] ?: continue
            if (p.color == casterColor || p.type == PieceType.BARRICADE || p.type == PieceType.WALL || p.type == PieceType.GATE) continue
            val isRoyal = p.type == PieceType.QUEEN || p.type == PieceType.KING
            if (!isRoyal) res.add(BoardCell(r, c))
          }
        }
      }

      TimelineSkillKind.CLEANSE -> {
        for (r in board.indices) {
          for (c in board[r].indices) {
            val p = board[r][c] ?: continue
            if (p.color == casterColor && p.type != PieceType.BARRICADE && p.type != PieceType.WALL && p.type != PieceType.GATE) {
              res.add(BoardCell(r, c))
            }
          }
        }
      }

      TimelineSkillKind.SNIPE -> {
        val maxDist = skillClip.rangeSteps.coerceIn(1, 7)
        for (r in board.indices) {
          for (c in board[r].indices) {
            val p = board[r][c] ?: continue
            if (p.color == casterColor || p.type == PieceType.BARRICADE || p.type == PieceType.WALL || p.type == PieceType.GATE) continue
            val isRoyal = p.type == PieceType.QUEEN || p.type == PieceType.KING
            val dist = maxOf(abs(r - casterCell.row), abs(c - casterCell.col))
            if (!isRoyal && dist in 1..maxDist) res.add(BoardCell(r, c))
          }
        }
      }

      TimelineSkillKind.BLINK_KILL -> {
        val maxDist = skillClip.rangeSteps.coerceIn(1, 4)
        for (r in board.indices) {
          for (c in board[r].indices) {
            val p = board[r][c] ?: continue
            if (p.color == casterColor || p.type == PieceType.BARRICADE || p.type == PieceType.WALL || p.type == PieceType.GATE) continue
            val isRoyal = p.type == PieceType.QUEEN || p.type == PieceType.KING
            val dist = maxOf(abs(r - casterCell.row), abs(c - casterCell.col))
            if (!isRoyal && dist in 1..maxDist) res.add(BoardCell(r, c))
          }
        }
      }

      TimelineSkillKind.RALLY -> {
        for (r in board.indices) {
          for (c in board[r].indices) {
            val p = board[r][c] ?: continue
            if (p.color == casterColor && p.type != PieceType.BARRICADE && p.type != PieceType.WALL && p.type != PieceType.GATE) {
              res.add(BoardCell(r, c))
            }
          }
        }
      }

      TimelineSkillKind.SHATTER -> {
        for (r in board.indices) {
          for (c in board[r].indices) {
            val p = board[r][c] ?: continue
            if (p.color != casterColor && p.type != PieceType.KING) {
              res.add(BoardCell(r, c))
            }
          }
        }
      }

      TimelineSkillKind.RECALL -> {
        val hasAdjEmpty =
          (-1..1).any { dr ->
            (-1..1).any { dc ->
              if (dr == 0 && dc == 0) false
              else {
                val nr = casterCell.row + dr
                val nc = casterCell.col + dc
                nr in board.indices && nc in board[nr].indices && board[nr][nc] == null
              }
            }
          }
        if (hasAdjEmpty) {
          for (r in board.indices) {
            for (c in board[r].indices) {
              val cell = BoardCell(r, c)
              if (cell == casterCell) continue
              val p = board[r][c] ?: continue
              if (p.color == casterColor && p.type != PieceType.KING && p.type != PieceType.BARRICADE && p.type != PieceType.WALL && p.type != PieceType.GATE) {
                res.add(cell)
              }
            }
          }
        }
      }

      TimelineSkillKind.METEOR,
      TimelineSkillKind.VORTEX,
      TimelineSkillKind.SHOCKWAVE,
      TimelineSkillKind.EXECUTE,
      TimelineSkillKind.SMITE,
      TimelineSkillKind.CHAIN,
      TimelineSkillKind.ELIMINATION,
      null -> {
        for (r in board.indices) {
          for (c in board[r].indices) {
            val p = board[r][c] ?: continue
            if (p.type == PieceType.BARRICADE || p.type == PieceType.WALL || p.type == PieceType.GATE) continue
            if (p.color == casterColor) continue
            val isRoyal = p.type == PieceType.QUEEN || p.type == PieceType.KING
            if (!isRoyal) {
              res.add(BoardCell(r, c))
            }
          }
        }
      }
    }
    return res
  }

  fun requiredTargetCount(
    ability: CustomAbility,
    validPoolSize: Int = Int.MAX_VALUE,
  ): Int {
    val primary = ability.timelineClips.filter { it.category == TimelineCategory.SKILL }.minByOrNull { it.startMs }
    val raw =
      when (primary?.skillKind) {
        TimelineSkillKind.ELIMINATION,
        TimelineSkillKind.SPAWN,
        TimelineSkillKind.BARRIER -> primary.targetCount.coerceIn(1, 6)
        TimelineSkillKind.STUN ->
          when (primary.targetMode) {
            AbilityTargetMode.TARGET -> primary.targetCount.coerceIn(1, 5)
            AbilityTargetMode.RANDOM -> primary.targetCount.coerceIn(1, 10)
            AbilityTargetMode.NEAR -> 1
          }
        TimelineSkillKind.SHIELD,
        TimelineSkillKind.FREEZE,
        TimelineSkillKind.CLEANSE,
        TimelineSkillKind.CLONE,
        TimelineSkillKind.RALLY,
        TimelineSkillKind.SHATTER,
        TimelineSkillKind.EXECUTE,
        TimelineSkillKind.SNIPE -> primary.targetCount.coerceIn(1, 4)
        TimelineSkillKind.SWAP,
        TimelineSkillKind.TELEPORT,
        TimelineSkillKind.DASH,
        TimelineSkillKind.PULL,
        TimelineSkillKind.MORPH,
        TimelineSkillKind.SMITE,
        TimelineSkillKind.CONVERT,
        TimelineSkillKind.REVIVE,
        TimelineSkillKind.CHAIN,
        TimelineSkillKind.METEOR,
        TimelineSkillKind.BLINK_KILL,
        TimelineSkillKind.VORTEX,
        TimelineSkillKind.SHOCKWAVE,
        TimelineSkillKind.RECALL -> 1
        null -> ability.selectCount.coerceIn(1, 6)
      }
    return raw.coerceAtMost(validPoolSize.coerceAtLeast(1))
  }

  /**
   * Computes eligible enemy cells for Stun / Swirl using the 3-way targetMode:
   * - NEAR: directional ray if `isRanger` is true (length = rangeSteps 1..10), else Chebyshev radius 1..rangeSteps (1..10)
   * - TARGET / RANDOM: all valid enemies on the board
   */
  fun resolveDirectionalEnemyPool(
    clip: TimelineClip,
    board: List<List<Piece?>>,
    casterCell: BoardCell,
    casterColor: PieceColor,
  ): Set<BoardCell> {
    val res = mutableSetOf<BoardCell>()
    val maxRange = clip.rangeSteps.coerceIn(1, 10)
    val dirFlip = if (casterColor == PieceColor.BLACK) -1 else 1
    val dr = clip.direction.dr * dirFlip
    val dc = clip.direction.dc * dirFlip

    if (clip.targetMode == AbilityTargetMode.NEAR && clip.isRanger) {
      for (step in 1..maxRange) {
        val r = casterCell.row + dr * step
        val c = casterCell.col + dc * step
        if (r !in board.indices || c !in board[r].indices) break
        val p = board[r][c] ?: continue
        if (p.color != casterColor && p.type != PieceType.BARRICADE && p.type != PieceType.WALL && p.type != PieceType.GATE) {
          res.add(BoardCell(r, c))
        }
      }
      return res
    }

    for (r in board.indices) {
      for (c in board[r].indices) {
        val cell = BoardCell(r, c)
        if (cell == casterCell) continue
        val p = board[r][c] ?: continue
        if (p.color == casterColor || p.type == PieceType.BARRICADE || p.type == PieceType.WALL || p.type == PieceType.GATE) continue
        if (clip.targetMode == AbilityTargetMode.NEAR) {
          val dist = maxOf(abs(r - casterCell.row), abs(c - casterCell.col))
          if (dist in 1..maxRange) {
            res.add(cell)
          }
        } else {
          res.add(cell)
        }
      }
    }
    return res
  }

  fun manualTargetPool(
    ability: CustomAbility,
    board: List<List<Piece?>>,
    casterCell: BoardCell,
    casterColor: PieceColor = PieceColor.WHITE,
  ): Set<BoardCell> {
    if (ability.condition == AbilityCondition.RANDOM || ability.isRandom) return emptySet()

    val primarySkill =
      ability.timelineClips.filter { it.category == TimelineCategory.SKILL }.minByOrNull { it.startMs }
    if (primarySkill != null) {
      return targetPoolForSkill(primarySkill, board, casterCell, casterColor)
    }

    // Pure VFX ability fallback: enemy non-royal targets
    val res = mutableSetOf<BoardCell>()
    for (r in board.indices) {
      for (c in board[r].indices) {
        val p = board[r][c] ?: continue
        if (p.type == PieceType.BARRICADE || p.color == casterColor) continue
        val isRoyal = p.type == PieceType.QUEEN || p.type == PieceType.KING
        if (!isRoyal) res.add(BoardCell(r, c))
      }
    }
    return res
  }
}
