package com.example.studio

import com.example.chess.PieceType
import java.util.UUID
import kotlin.math.roundToInt

object ChessCodeCompiler {
  private const val MAX_SECONDS_MS = 9_999_000
  private const val MAX_MS_LITERAL = 999

  /**
   * Parses timing tokens inside code:
   * - `0..999ms` -> milliseconds (clamped 0..999ms)
   * - `0..9999s` (or decimal seconds like `1.5s`) -> milliseconds (0..9_999_000ms)
   * - bare integer `0..9999` -> milliseconds (compat with `wait 180`, `vfx expand cyan 600`)
   */
  fun parseTimeMs(raw: String?): Int? {
    val s = raw?.trim()?.lowercase() ?: return null
    if (s.isEmpty()) return null
    return when {
      s.endsWith("ms") -> {
        val v = s.removeSuffix("ms").toDoubleOrNull() ?: return null
        if (v < 0.0 || v > MAX_MS_LITERAL) null else v.roundToInt().coerceIn(0, MAX_MS_LITERAL)
      }
      s.endsWith("s") -> {
        val v = s.removeSuffix("s").toDoubleOrNull() ?: return null
        if (v < 0.0 || v > 9999.0) null else (v * 1000.0).roundToInt().coerceIn(0, MAX_SECONDS_MS)
      }
      else -> {
        val v = s.toIntOrNull() ?: return null
        if (v < 0 || v > 9999) null else v.coerceIn(0, 9999)
      }
    }
  }

  private fun isExplicitTimeToken(raw: String): Boolean {
    val s = raw.lowercase()
    return (s.endsWith("ms") || s.endsWith("s")) && parseTimeMs(s) != null
  }

  private fun extractDurationMs(tokens: List<String>, defaultMs: Int, bareThreshold: Int = 50): Int {
    tokens.firstOrNull { isExplicitTimeToken(it) }?.let { return parseTimeMs(it)!!.coerceIn(30, MAX_SECONDS_MS) }
    tokens.mapNotNull { it.toIntOrNull() }.firstOrNull { it >= bareThreshold }?.let { return it.coerceIn(30, MAX_SECONDS_MS) }
    return defaultMs.coerceIn(30, MAX_SECONDS_MS)
  }

  fun compile(source: String, existingId: String = UUID.randomUUID().toString()): CompiledChessCode {
    val lines = source.split('\n')
    var name = "Coded Script"
    var cooldown = 2
    var condition = AbilityCondition.TARGET
    var randomCount = 2
    var targetTypeHint: AdaptationTargetType? = null
    var focusModeHint: CodingFocusMode? = null
    var defaultTargetAlly = false
    var defaultRangeSteps = 3
    var explicitShake: Boolean? = null

    val steps = mutableSetOf<GridOffset>()
    val customRays = mutableListOf<CustomRay>()
    var slideOrtho = false
    var slideDiag = false
    var knightLeaps = false
    var pawnForward = false
    var camelLeaps = false
    var zebraLeaps = false
    var giraffeLeaps = false
    var elephantLeaps = false
    var dabbabaLeaps = false
    var cannonHopper = false
    var phaseThrough = false
    var maxSlide = 1
    var hasMovement = false

    val clips = mutableListOf<TimelineClip>()
    val diagnostics = mutableListOf<CodeDiagnostic>()
    var cursorMs = 0
    var pendingDurationMs: Int? = null
    var commandCount = 0

    fun takeDur(fallback: Int): Int {
      val d = pendingDurationMs ?: fallback
      pendingDurationMs = null
      return d.coerceIn(30, MAX_SECONDS_MS)
    }

    fun executeCommand(lineNum: Int, tokens: List<String>) {
      if (tokens.isEmpty()) return
      commandCount++
      val cmd = tokens[0].lowercase()
      when (cmd) {
        "craft" -> {
          val parsed = ChessCodeManual.parseFocusMode(tokens.getOrNull(1))
          if (parsed == null) {
            diagnostics.add(CodeDiagnostic(lineNum, "craft expects skill or movement"))
          } else {
            focusModeHint = parsed
          }
        }

        "name" -> {
          val label = tokens.drop(1).joinToString(" ").trim()
          if (label.isEmpty()) {
            diagnostics.add(CodeDiagnostic(lineNum, "name requires a title"))
          } else {
            name = label.take(28)
          }
        }

        "cooldown",
        "cd" -> {
          val valInt = tokens.getOrNull(1)?.toIntOrNull()
          if (valInt == null) {
            diagnostics.add(CodeDiagnostic(lineNum, "cooldown expects 0..8"))
          } else {
            cooldown = valInt.coerceIn(0, 8)
          }
        }

        "mode" -> {
          when (tokens.getOrNull(1)?.lowercase()) {
            "random",
            "rand" -> {
              condition = AbilityCondition.RANDOM
              randomCount = (tokens.getOrNull(2)?.toIntOrNull() ?: randomCount).coerceIn(1, 4)
            }
            "target",
            "select" -> condition = AbilityCondition.TARGET
            else -> diagnostics.add(CodeDiagnostic(lineNum, "mode must be target or random"))
          }
        }

        "adapt",
        "bind" -> {
          val parsed = ChessCodeManual.parseAdaptTarget(tokens.getOrNull(1))
          if (parsed == null) {
            diagnostics.add(CodeDiagnostic(lineNum, "adapt expects all, pawn, knight, bishop, rook, queen, king, or custom"))
          } else {
            targetTypeHint = parsed
          }
        }

        "target" -> {
          when (tokens.getOrNull(1)?.lowercase()) {
            "ally",
            "self" -> defaultTargetAlly = true
            "enemy",
            "foe",
            "any",
            "empty" -> defaultTargetAlly = false
            else -> diagnostics.add(CodeDiagnostic(lineNum, "target expects enemy, ally, empty, or any"))
          }
        }

        "range" -> {
          val r = tokens.getOrNull(1)?.toIntOrNull()
          if (r == null) {
            diagnostics.add(CodeDiagnostic(lineNum, "range expects 1..7"))
          } else {
            defaultRangeSteps = r.coerceIn(1, 7)
          }
        }

        "shake" -> {
          val flag = tokens.getOrNull(1)?.lowercase()
          explicitShake = flag != "off" && flag != "false"
        }

        "wait",
        "delay",
        "step_time" -> {
          val ms = parseTimeMs(tokens.getOrNull(1))
          if (ms == null) {
            diagnostics.add(CodeDiagnostic(lineNum, "wait expects 0-999ms or 0-9999s (e.g. wait 250ms, wait 2s)"))
          } else {
            cursorMs = (cursorMs + ms).coerceIn(0, MAX_SECONDS_MS)
          }
        }

        "at",
        "time" -> {
          val ms = parseTimeMs(tokens.getOrNull(1))
          if (ms == null) {
            diagnostics.add(CodeDiagnostic(lineNum, "at expects 0-999ms or 0-9999s (e.g. at 500ms, at 1.5s)"))
          } else {
            cursorMs = ms.coerceIn(0, MAX_SECONDS_MS)
          }
        }

        "dur",
        "duration" -> {
          val ms = parseTimeMs(tokens.getOrNull(1))
          if (ms == null) {
            diagnostics.add(CodeDiagnostic(lineNum, "dur expects 0-999ms or 0-9999s (e.g. dur 600ms)"))
          } else {
            pendingDurationMs = ms.coerceIn(30, MAX_SECONDS_MS)
          }
        }

        "loop",
        "repeat" -> {
          val count = tokens.getOrNull(1)?.toIntOrNull()?.coerceIn(2, 4)
          val inner = tokens.drop(2)
          if (count == null || inner.isEmpty()) {
            diagnostics.add(CodeDiagnostic(lineNum, "loop expects <2..4> <command...> (e.g. loop 3 vfx pop gold)"))
          } else if (inner[0].equals("loop", true) || inner[0].equals("repeat", true)) {
            diagnostics.add(CodeDiagnostic(lineNum, "Nested loops are not supported"))
          } else {
            repeat(count) {
              executeCommand(lineNum, inner)
            }
          }
        }

        "form",
        "part" -> {
          diagnostics.add(CodeDiagnostic(lineNum, "Piece modeling moved to Models tab; Coding supports Skill & Movement making"))
        }

        "move" -> {
          val kind = tokens.getOrNull(1)?.lowercase()
          when (kind) {
            "ortho",
            "orthogonal" -> {
              hasMovement = true
              slideOrtho = true
              val r = tokens.getOrNull(2)?.toIntOrNull() ?: 7
              maxSlide = maxOf(maxSlide, r.coerceIn(1, 7))
            }
            "diag",
            "diagonal" -> {
              hasMovement = true
              slideDiag = true
              val r = tokens.getOrNull(2)?.toIntOrNull() ?: 7
              maxSlide = maxOf(maxSlide, r.coerceIn(1, 7))
            }
            "omni",
            "queen" -> {
              hasMovement = true
              slideOrtho = true
              slideDiag = true
              val r = tokens.getOrNull(2)?.toIntOrNull() ?: 7
              maxSlide = maxOf(maxSlide, r.coerceIn(1, 7))
            }
            "king",
            "royal" -> {
              hasMovement = true
              for (dr in -1..1) {
                for (dc in -1..1) {
                  if (dr != 0 || dc != 0) steps.add(GridOffset(dr, dc))
                }
              }
            }
            "cross",
            "crisscross" -> {
              hasMovement = true
              for (dr in -1..1) {
                for (dc in -1..1) {
                  if (dr != 0 || dc != 0) steps.add(GridOffset(dr, dc))
                }
              }
              customRays.add(CustomRay(-1, -1, 3))
              customRays.add(CustomRay(-1, 1, 3))
              customRays.add(CustomRay(1, -1, 3))
              customRays.add(CustomRay(1, 1, 3))
            }
            "knight" -> {
              hasMovement = true
              knightLeaps = true
            }
            "pawn" -> {
              hasMovement = true
              pawnForward = true
            }
            "camel" -> {
              hasMovement = true
              camelLeaps = true
            }
            "zebra" -> {
              hasMovement = true
              zebraLeaps = true
            }
            "giraffe" -> {
              hasMovement = true
              giraffeLeaps = true
            }
            "elephant",
            "alfil" -> {
              hasMovement = true
              elephantLeaps = true
            }
            "dabbaba" -> {
              hasMovement = true
              dabbabaLeaps = true
            }
            "hopper",
            "cannon" -> {
              hasMovement = true
              cannonHopper = true
              val explicitRange = tokens.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 7)
              if (explicitRange != null) {
                maxSlide = maxOf(maxSlide, explicitRange)
              } else if (!slideOrtho && !slideDiag) {
                maxSlide = maxOf(maxSlide, 7)
              }
            }
            "phase",
            "ghost" -> {
              hasMovement = true
              phaseThrough = true
            }
            "charge" -> {
              val len = (tokens.getOrNull(2)?.toIntOrNull() ?: 5).coerceIn(1, 7)
              hasMovement = true
              customRays.add(CustomRay(-1, 0, len))
            }
            "retreat" -> {
              val len = (tokens.getOrNull(2)?.toIntOrNull() ?: 3).coerceIn(1, 7)
              hasMovement = true
              customRays.add(CustomRay(1, 0, len))
            }
            "flank",
            "strafe" -> {
              val len = (tokens.getOrNull(2)?.toIntOrNull() ?: 4).coerceIn(1, 7)
              hasMovement = true
              customRays.add(CustomRay(0, -1, len))
              customRays.add(CustomRay(0, 1, len))
            }
            "step",
            "jump",
            "leap",
            "hop" -> {
              val dr = tokens.getOrNull(2)?.toIntOrNull()
              val dc = tokens.getOrNull(3)?.toIntOrNull()
              if (dr == null || dc == null || (dr == 0 && dc == 0)) {
                diagnostics.add(CodeDiagnostic(lineNum, "move $kind expects <dr> <dc> (non-zero)"))
              } else {
                hasMovement = true
                steps.add(GridOffset(dr.coerceIn(-6, 6), dc.coerceIn(-6, 6)))
              }
            }
            "mirror" -> {
              val dr = tokens.getOrNull(2)?.toIntOrNull()
              val dc = tokens.getOrNull(3)?.toIntOrNull()
              if (dr == null || dc == null || (dr == 0 && dc == 0)) {
                diagnostics.add(CodeDiagnostic(lineNum, "move mirror expects <dr> <dc> (non-zero)"))
              } else {
                hasMovement = true
                val cdr = dr.coerceIn(-6, 6)
                val cdc = dc.coerceIn(-6, 6)
                steps.add(GridOffset(cdr, cdc))
                steps.add(GridOffset(cdr, -cdc))
              }
            }
            "quad" -> {
              val dr = tokens.getOrNull(2)?.toIntOrNull()
              val dc = tokens.getOrNull(3)?.toIntOrNull()
              if (dr == null || dc == null || (dr == 0 && dc == 0)) {
                diagnostics.add(CodeDiagnostic(lineNum, "move quad expects <dr> <dc> (non-zero)"))
              } else {
                hasMovement = true
                val cdr = dr.coerceIn(-6, 6)
                val cdc = dc.coerceIn(-6, 6)
                steps.add(GridOffset(cdr, cdc))
                steps.add(GridOffset(cdr, -cdc))
                steps.add(GridOffset(-cdr, cdc))
                steps.add(GridOffset(-cdr, -cdc))
              }
            }
            "ray" -> {
              val dr = tokens.getOrNull(2)?.toIntOrNull()
              val dc = tokens.getOrNull(3)?.toIntOrNull()
              val len = (tokens.getOrNull(4)?.toIntOrNull() ?: 7).coerceIn(1, 7)
              if (dr == null || dc == null || (dr == 0 && dc == 0)) {
                diagnostics.add(CodeDiagnostic(lineNum, "move ray expects <dr> <dc> [len 1..7]"))
              } else {
                hasMovement = true
                customRays.add(CustomRay(dr.coerceIn(-3, 3), dc.coerceIn(-3, 3), len))
              }
            }
            "range" -> {
              val r = tokens.getOrNull(2)?.toIntOrNull()
              if (r == null) {
                diagnostics.add(CodeDiagnostic(lineNum, "move range expects 1..7"))
              } else {
                hasMovement = true
                maxSlide = r.coerceIn(1, 7)
              }
            }
            else -> diagnostics.add(CodeDiagnostic(lineNum, "Unknown move '$kind'"))
          }
        }

        "skill" -> {
          val kind = tokens.getOrNull(1)?.lowercase()
          val rest = tokens.drop(2)
          when (kind) {
            "elim",
            "elimination",
            "kill" -> {
              val count = rest.firstOrNull()?.toIntOrNull()?.coerceIn(1, 6) ?: 1
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.ELIMINATION,
                  startMs = cursorMs,
                  durationMs = takeDur(320),
                  targetCount = count,
                  accentHue = AbilityAccentHue.CRIMSON,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "swap" -> {
              val ally = rest.any { it.equals("ally", true) || it.equals("true", true) } || defaultTargetAlly
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.SWAP,
                  startMs = cursorMs,
                  durationMs = takeDur(300),
                  targetAlly = ally,
                  accentHue = AbilityAccentHue.GOLD,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "teleport",
            "tp",
            "blink" -> {
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.TELEPORT,
                  startMs = cursorMs,
                  durationMs = takeDur(280),
                  accentHue = AbilityAccentHue.CYAN,
                )
              )
              cursorMs = (cursorMs + 240).coerceIn(0, MAX_SECONDS_MS)
            }

            "dash" -> {
              val range = (rest.firstOrNull()?.toIntOrNull() ?: defaultRangeSteps).coerceIn(1, 7)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.DASH,
                  startMs = cursorMs,
                  durationMs = takeDur(340),
                  rangeSteps = range,
                  accentHue = AbilityAccentHue.ORANGE,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "shield",
            "ward" -> {
              val count = rest.firstOrNull()?.toIntOrNull()?.coerceIn(1, 3) ?: 1
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.SHIELD,
                  startMs = cursorMs,
                  durationMs = takeDur(300),
                  targetCount = count,
                  targetAlly = true,
                  accentHue = AbilityAccentHue.EMERALD,
                )
              )
              cursorMs = (cursorMs + 240).coerceIn(0, MAX_SECONDS_MS)
            }

            "pull",
            "throw",
            "push" -> {
              val nums = rest.mapNotNull { it.toIntOrNull() }
              val ally = rest.any { it.equals("ally", true) || it.equals("true", true) } || defaultTargetAlly
              val throwBack = kind == "throw" || kind == "push" || rest.any { it.equals("throw", true) || it.equals("push", true) }
              val stepsPull = (nums.firstOrNull() ?: 2).coerceIn(1, 3)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.PULL,
                  startMs = cursorMs,
                  durationMs = takeDur(340),
                  targetAlly = ally,
                  throwBack = throwBack,
                  rangeSteps = stepsPull,
                  accentHue = AbilityAccentHue.VIOLET,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "freeze",
            "stun" -> {
              val nums = rest.mapNotNull { it.toIntOrNull() }
              val ally = rest.any { it.equals("ally", true) || it.equals("true", true) } || defaultTargetAlly
              val count = (nums.getOrNull(0) ?: 1).coerceIn(1, 3)
              val turns = (nums.getOrNull(1) ?: 2).coerceIn(1, 4)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.FREEZE,
                  startMs = cursorMs,
                  durationMs = takeDur(320),
                  targetAlly = ally,
                  targetCount = count,
                  rangeSteps = turns,
                  accentHue = AbilityAccentHue.CYAN,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "spawn",
            "summon" -> {
              val pType = ChessCodeManual.parsePieceType(rest.firstOrNull()) ?: PieceType.PAWN
              val count = (rest.mapNotNull { it.toIntOrNull() }.firstOrNull() ?: 1).coerceIn(1, 4)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.SPAWN,
                  startMs = cursorMs,
                  durationMs = takeDur(320),
                  targetCount = count,
                  targetEmpty = true,
                  rangeSteps = defaultRangeSteps,
                  spawnPieceType = pType,
                  accentHue = AbilityAccentHue.EMERALD,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "morph",
            "transform" -> {
              val pType = ChessCodeManual.parsePieceType(rest.firstOrNull()) ?: PieceType.PAWN
              val ally = rest.any { it.equals("ally", true) || it.equals("true", true) } || defaultTargetAlly
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.MORPH,
                  startMs = cursorMs,
                  durationMs = takeDur(320),
                  targetAlly = ally,
                  spawnPieceType = pType,
                  accentHue = AbilityAccentHue.VIOLET,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "clone",
            "duplicate" -> {
              val count = (rest.firstOrNull()?.toIntOrNull() ?: 1).coerceIn(1, 3)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.CLONE,
                  startMs = cursorMs,
                  durationMs = takeDur(320),
                  targetCount = count,
                  targetEmpty = true,
                  rangeSteps = defaultRangeSteps,
                  accentHue = AbilityAccentHue.CYAN,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "smite",
            "blast",
            "area" -> {
              val radius = (rest.firstOrNull()?.toIntOrNull() ?: 1).coerceIn(1, 2)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.SMITE,
                  startMs = cursorMs,
                  durationMs = takeDur(360),
                  rangeSteps = radius,
                  accentHue = AbilityAccentHue.CRIMSON,
                )
              )
              cursorMs = (cursorMs + 280).coerceIn(0, MAX_SECONDS_MS)
            }

            "barrier",
            "wall",
            "fortify" -> {
              val count = (rest.firstOrNull()?.toIntOrNull() ?: 1).coerceIn(1, 4)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.BARRIER,
                  startMs = cursorMs,
                  durationMs = takeDur(300),
                  targetCount = count,
                  targetEmpty = true,
                  rangeSteps = defaultRangeSteps,
                  accentHue = AbilityAccentHue.GOLD,
                )
              )
              cursorMs = (cursorMs + 240).coerceIn(0, MAX_SECONDS_MS)
            }

            "convert",
            "charm" -> {
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.CONVERT,
                  startMs = cursorMs,
                  durationMs = takeDur(340),
                  accentHue = AbilityAccentHue.VIOLET,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "revive",
            "resurrect" -> {
              val pType = ChessCodeManual.parsePieceType(rest.firstOrNull()) ?: PieceType.PAWN
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.REVIVE,
                  startMs = cursorMs,
                  durationMs = takeDur(340),
                  targetEmpty = true,
                  rangeSteps = defaultRangeSteps,
                  spawnPieceType = pType,
                  accentHue = AbilityAccentHue.EMERALD,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "cleanse",
            "purify" -> {
              val count = (rest.firstOrNull()?.toIntOrNull() ?: 1).coerceIn(1, 3)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.CLEANSE,
                  startMs = cursorMs,
                  durationMs = takeDur(300),
                  targetCount = count,
                  targetAlly = true,
                  accentHue = AbilityAccentHue.WHITE,
                )
              )
              cursorMs = (cursorMs + 240).coerceIn(0, MAX_SECONDS_MS)
            }

            "chain",
            "arc" -> {
              val hops = (rest.firstOrNull()?.toIntOrNull() ?: 2).coerceIn(1, 4)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.CHAIN,
                  startMs = cursorMs,
                  durationMs = takeDur(360),
                  rangeSteps = hops,
                  accentHue = AbilityAccentHue.CYAN,
                )
              )
              cursorMs = (cursorMs + 280).coerceIn(0, MAX_SECONDS_MS)
            }

            "snipe" -> {
              val range = (rest.firstOrNull()?.toIntOrNull() ?: 6).coerceIn(1, 7)
              val count = (rest.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 4)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.SNIPE,
                  startMs = cursorMs,
                  durationMs = takeDur(340),
                  rangeSteps = range,
                  targetCount = count,
                  accentHue = AbilityAccentHue.CYAN,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "meteor" -> {
              val radius = (rest.firstOrNull()?.toIntOrNull() ?: 1).coerceIn(1, 2)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.METEOR,
                  startMs = cursorMs,
                  durationMs = takeDur(400),
                  rangeSteps = radius,
                  accentHue = AbilityAccentHue.ORANGE,
                )
              )
              cursorMs = (cursorMs + 300).coerceIn(0, MAX_SECONDS_MS)
            }

            "blink_kill",
            "assassinate" -> {
              val range = (rest.firstOrNull()?.toIntOrNull() ?: 3).coerceIn(1, 4)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.BLINK_KILL,
                  startMs = cursorMs,
                  durationMs = takeDur(340),
                  rangeSteps = range,
                  accentHue = AbilityAccentHue.CRIMSON,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "rally",
            "inspire" -> {
              val count = (rest.firstOrNull()?.toIntOrNull() ?: 3).coerceIn(1, 4)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.RALLY,
                  startMs = cursorMs,
                  durationMs = takeDur(300),
                  targetCount = count,
                  targetAlly = true,
                  accentHue = AbilityAccentHue.EMERALD,
                )
              )
              cursorMs = (cursorMs + 240).coerceIn(0, MAX_SECONDS_MS)
            }

            "shatter",
            "break" -> {
              val count = (rest.firstOrNull()?.toIntOrNull() ?: 2).coerceIn(1, 4)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.SHATTER,
                  startMs = cursorMs,
                  durationMs = takeDur(320),
                  targetCount = count,
                  accentHue = AbilityAccentHue.GOLD,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "vortex",
            "gravity" -> {
              val radius = (rest.firstOrNull()?.toIntOrNull() ?: 2).coerceIn(1, 2)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.VORTEX,
                  startMs = cursorMs,
                  durationMs = takeDur(380),
                  rangeSteps = radius,
                  accentHue = AbilityAccentHue.VIOLET,
                )
              )
              cursorMs = (cursorMs + 280).coerceIn(0, MAX_SECONDS_MS)
            }

            "shockwave",
            "repulse" -> {
              val radius = (rest.firstOrNull()?.toIntOrNull() ?: 1).coerceIn(1, 2)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.SHOCKWAVE,
                  startMs = cursorMs,
                  durationMs = takeDur(340),
                  rangeSteps = radius,
                  accentHue = AbilityAccentHue.BLUE,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "execute",
            "pierce" -> {
              val count = (rest.firstOrNull()?.toIntOrNull() ?: 1).coerceIn(1, 3)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.EXECUTE,
                  startMs = cursorMs,
                  durationMs = takeDur(340),
                  targetCount = count,
                  accentHue = AbilityAccentHue.CRIMSON,
                )
              )
              cursorMs = (cursorMs + 260).coerceIn(0, MAX_SECONDS_MS)
            }

            "recall" -> {
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.SKILL,
                  skillKind = TimelineSkillKind.RECALL,
                  startMs = cursorMs,
                  durationMs = takeDur(320),
                  targetAlly = true,
                  accentHue = AbilityAccentHue.CYAN,
                )
              )
              cursorMs = (cursorMs + 240).coerceIn(0, MAX_SECONDS_MS)
            }

            else -> diagnostics.add(CodeDiagnostic(lineNum, "Unknown skill '$kind'"))
          }
        }

        "vfx",
        "effect" -> {
          val kind = tokens.getOrNull(1)?.lowercase()
          val rest = tokens.drop(2)
          when (kind) {
            "beam" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.CYAN)
              val nums = rest.filterNot { isExplicitTimeToken(it) }.mapNotNull { it.toIntOrNull() }
              val speed = (nums.firstOrNull() ?: 60).coerceIn(10, 200)
              val durMs = takeDur(extractDurationMs(rest, 420, bareThreshold = 201))
              val multiToken = rest.firstOrNull { it.startsWith("multi=", true) }?.substringAfter("=")?.toIntOrNull()
              val multiple = (multiToken ?: 1).coerceIn(1, 6)
              val instant = rest.any { it.equals("instant", true) }
              val srcTgt = rest.any { it.equals("srctgt", true) || it.equals("src->tgt", true) }
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.BEAM,
                  startMs = cursorMs,
                  durationMs = durMs,
                  speed = speed,
                  multiple = multiple,
                  instant = instant,
                  sourceToTargetPos = srcTgt,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 120).coerceIn(0, MAX_SECONDS_MS)
            }

            "pop",
            "burst" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.GOLD)
              val multiple = (rest.filterNot { isExplicitTimeToken(it) }.mapNotNull { it.toIntOrNull() }.firstOrNull { it in 1..6 } ?: 1)
              val durMs = takeDur(extractDurationMs(rest, 360, bareThreshold = 30))
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.POP,
                  startMs = cursorMs,
                  durationMs = durMs,
                  multiple = multiple,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 120).coerceIn(0, MAX_SECONDS_MS)
            }

            "grab" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.VIOLET)
              val grabMode =
                when {
                  rest.any { it.equals("pull", true) } -> 2
                  rest.any { it.equals("hold", true) } -> 3
                  else -> 1
                }
              val durMs = takeDur(extractDurationMs(rest, 500, bareThreshold = 50))
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.GRAB,
                  startMs = cursorMs,
                  durationMs = durMs,
                  grabMode = grabMode,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 140).coerceIn(0, MAX_SECONDS_MS)
            }

            "expand",
            "expanding_circle",
            "circle" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.CYAN)
              val durMs = takeDur(extractDurationMs(rest, 500, bareThreshold = 50))
              val frozen = rest.any { it.equals("frozen", true) || it.equals("freeze", true) }
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.EXPANDING_CIRCLE,
                  startMs = cursorMs,
                  durationMs = durMs,
                  freezePulse = frozen,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 120).coerceIn(0, MAX_SECONDS_MS)
            }

            "encircle",
            "ring" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.GOLD)
              val nums = rest.filterNot { isExplicitTimeToken(it) }.mapNotNull { it.toIntOrNull() }
              val size = (nums.getOrNull(0) ?: 3).coerceIn(1, 6)
              val speed = (nums.getOrNull(1) ?: 60).coerceIn(10, 200)
              val toSelf = rest.any { it.equals("self", true) || it.equals("true", true) }
              val durMs = takeDur(extractDurationMs(rest, 460, bareThreshold = 201))
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.ENCIRCLE,
                  startMs = cursorMs,
                  durationMs = durMs,
                  circleSize = size,
                  speed = speed,
                  toSelf = toSelf,
                  toTarget = !toSelf,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 120).coerceIn(0, MAX_SECONDS_MS)
            }

            "aura",
            "halo" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.EMERALD)
              val nums = rest.filterNot { isExplicitTimeToken(it) }.mapNotNull { it.toIntOrNull() }
              val size = (nums.firstOrNull { it in 1..6 } ?: 3).coerceIn(1, 6)
              val toSelf = rest.any { it.equals("self", true) || it.equals("true", true) }
              val durMs = takeDur(extractDurationMs(rest, 550, bareThreshold = 40))
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.AURA,
                  startMs = cursorMs,
                  durationMs = durMs,
                  circleSize = size,
                  toSelf = toSelf,
                  toTarget = !toSelf,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 120).coerceIn(0, MAX_SECONDS_MS)
            }

            "ray",
            "spear" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.GOLD)
              val nums = rest.filterNot { isExplicitTimeToken(it) }.mapNotNull { it.toIntOrNull() }
              val multi = (nums.firstOrNull { it in 1..6 } ?: 3).coerceIn(1, 6)
              val durMs = takeDur(extractDurationMs(rest, 480, bareThreshold = 40))
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.RAY,
                  startMs = cursorMs,
                  durationMs = durMs,
                  multiple = multi,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 120).coerceIn(0, MAX_SECONDS_MS)
            }

            "slash",
            "cut" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.CRIMSON)
              val nums = rest.filterNot { isExplicitTimeToken(it) }.mapNotNull { it.toIntOrNull() }
              val multi = (nums.firstOrNull { it in 1..6 } ?: 2).coerceIn(1, 6)
              val durMs = takeDur(extractDurationMs(rest, 420, bareThreshold = 40))
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.SLASH,
                  startMs = cursorMs,
                  durationMs = durMs,
                  multiple = multi,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 120).coerceIn(0, MAX_SECONDS_MS)
            }

            "lightning",
            "bolt" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.CYAN)
              val nums = rest.filterNot { isExplicitTimeToken(it) }.mapNotNull { it.toIntOrNull() }
              val multi = (nums.firstOrNull { it in 1..6 } ?: 3).coerceIn(1, 6)
              val durMs = takeDur(extractDurationMs(rest, 460, bareThreshold = 40))
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.LIGHTNING,
                  startMs = cursorMs,
                  durationMs = durMs,
                  multiple = multi,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 130).coerceIn(0, MAX_SECONDS_MS)
            }

            "vortex",
            "spiral" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.VIOLET)
              val nums = rest.filterNot { isExplicitTimeToken(it) }.mapNotNull { it.toIntOrNull() }
              val size = (nums.firstOrNull { it in 1..6 } ?: 4).coerceIn(1, 6)
              val toSelf = rest.any { it.equals("self", true) || it.equals("true", true) }
              val durMs = takeDur(extractDurationMs(rest, 560, bareThreshold = 40))
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.VORTEX,
                  startMs = cursorMs,
                  durationMs = durMs,
                  circleSize = size,
                  toSelf = toSelf,
                  toTarget = !toSelf,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 140).coerceIn(0, MAX_SECONDS_MS)
            }

            "meteor",
            "comet" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.ORANGE)
              val nums = rest.filterNot { isExplicitTimeToken(it) }.mapNotNull { it.toIntOrNull() }
              val size = (nums.firstOrNull { it in 1..6 } ?: 3).coerceIn(1, 6)
              val durMs = takeDur(extractDurationMs(rest, 620, bareThreshold = 40))
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.METEOR,
                  startMs = cursorMs,
                  durationMs = durMs,
                  circleSize = size,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 150).coerceIn(0, MAX_SECONDS_MS)
            }

            "nova",
            "starburst" -> {
              val hue = ChessCodeManual.parseHue(rest.firstOrNull(), AbilityAccentHue.GOLD)
              val nums = rest.filterNot { isExplicitTimeToken(it) }.mapNotNull { it.toIntOrNull() }
              val size = (nums.firstOrNull { it in 1..6 } ?: 4).coerceIn(1, 6)
              val durMs = takeDur(extractDurationMs(rest, 520, bareThreshold = 40))
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.EFFECT,
                  effectKind = TimelineEffectKind.NOVA,
                  startMs = cursorMs,
                  durationMs = durMs,
                  circleSize = size,
                  accentHue = hue,
                )
              )
              cursorMs = (cursorMs + 140).coerceIn(0, MAX_SECONDS_MS)
            }

            else -> diagnostics.add(CodeDiagnostic(lineNum, "Unknown vfx '$kind'"))
          }
        }

        "frame" -> {
          val kind = tokens.getOrNull(1)?.lowercase()
          when (kind) {
            "impact" -> {
              val hue = ChessCodeManual.parseHue(tokens.getOrNull(2), AbilityAccentHue.BLACK)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.FRAME_EFFECT,
                  frameKind = FrameEffectKind.IMPACT_FRAME,
                  startMs = cursorMs,
                  durationMs = takeDur(220),
                  accentHue = hue,
                )
              )
            }
            "invert" -> {
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.FRAME_EFFECT,
                  frameKind = FrameEffectKind.INVERT,
                  startMs = cursorMs,
                  durationMs = takeDur(200),
                  accentHue = AbilityAccentHue.WHITE,
                )
              )
            }
            "slash" -> {
              val hue = ChessCodeManual.parseHue(tokens.getOrNull(2), AbilityAccentHue.CRIMSON)
              clips.add(
                TimelineClip(
                  id = "code_clip_${clips.size}",
                  category = TimelineCategory.FRAME_EFFECT,
                  frameKind = FrameEffectKind.SLASH_FRAME,
                  startMs = cursorMs,
                  durationMs = takeDur(230),
                  accentHue = hue,
                )
              )
            }
            else -> diagnostics.add(CodeDiagnostic(lineNum, "Unknown frame '$kind' (use impact, invert, or slash)"))
          }
        }

        else -> diagnostics.add(CodeDiagnostic(lineNum, "Unknown keyword '${tokens[0]}'"))
      }
    }

    lines.forEachIndexed { index, rawLine ->
      val lineNum = index + 1
      val stripped = rawLine.substringBefore("#").substringBefore("//").trim().trimEnd(';')
      if (stripped.isEmpty()) return@forEachIndexed

      var tokens = stripped.split(Regex("\\s+")).filter { it.isNotEmpty() }
      if (tokens.isEmpty()) return@forEachIndexed

      // Support `@<time> <command...>` inline timestamp prefix
      if (tokens[0].startsWith("@")) {
        val timePart = tokens[0].removePrefix("@")
        val ms = parseTimeMs(timePart)
        if (ms == null) {
          diagnostics.add(CodeDiagnostic(lineNum, "Invalid timestamp '${tokens[0]}' (use 0-999ms or 0-9999s)"))
          return@forEachIndexed
        }
        cursorMs = ms.coerceIn(0, MAX_SECONDS_MS)
        tokens = tokens.drop(1)
        if (tokens.isEmpty()) {
          commandCount++
          return@forEachIndexed
        }
      }

      executeCommand(lineNum, tokens)
    }

    val movementProfile =
      CustomMovementProfile(
        stepOffsets = steps,
        slideOrthogonal = slideOrtho,
        slideDiagonal = slideDiag,
        knightLeaps = knightLeaps,
        pawnForward = pawnForward,
        maxSlideSteps = maxSlide.coerceIn(1, 7),
        customRays = customRays.toList(),
        camelLeaps = camelLeaps,
        zebraLeaps = zebraLeaps,
        giraffeLeaps = giraffeLeaps,
        elephantLeaps = elephantLeaps,
        dabbabaLeaps = dabbabaLeaps,
        cannonHopper = cannonHopper,
        phaseThrough = phaseThrough,
      )

    val sortedClips = clips.sortedBy { it.startMs }
    val hasImpact =
      sortedClips.any {
        it.category == TimelineCategory.FRAME_EFFECT &&
          (it.frameKind == FrameEffectKind.IMPACT_FRAME || it.frameKind == FrameEffectKind.SLASH_FRAME)
      }
    val hasInvert = sortedClips.any { it.category == TimelineCategory.FRAME_EFFECT && it.frameKind == FrameEffectKind.INVERT }
    val primaryHue = sortedClips.lastOrNull()?.accentHue ?: AbilityAccentHue.CYAN
    val firstElim = sortedClips.firstOrNull { it.skillKind == TimelineSkillKind.ELIMINATION }

    val resolvedFocusMode =
      focusModeHint
        ?: if (hasMovement && sortedClips.none { it.category == TimelineCategory.SKILL }) {
          CodingFocusMode.MOVEMENT
        } else {
          CodingFocusMode.SKILL
        }

    val compiledAbility =
      CustomAbility(
        id = existingId,
        name = name,
        cooldown = cooldown,
        isSelect = condition == AbilityCondition.TARGET,
        targetQueenOrKing = false,
        selectCount = firstElim?.targetCount?.coerceIn(1, 6) ?: 1,
        isRandom = condition == AbilityCondition.RANDOM,
        randomCount = randomCount,
        iFrames = hasInvert,
        impactFrames = hasImpact,
        accentHue = primaryHue,
        heavyShake = explicitShake ?: hasImpact,
        condition = condition,
        timelineClips = sortedClips,
      )

    return CompiledChessCode(
      name = name,
      hasMovementOverride = hasMovement,
      movement = movementProfile,
      ability = compiledAbility,
      diagnostics = diagnostics,
      commandCount = commandCount,
      targetTypeHint = targetTypeHint,
      focusModeHint = resolvedFocusMode,
    )
  }
}
