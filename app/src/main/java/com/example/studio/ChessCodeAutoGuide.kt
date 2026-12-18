package com.example.studio

data class AutoGuidePrediction(
  val ghostSuffix: String,
  val fullLineCompletion: String,
  val syntaxHint: String,
  val alternatives: List<String>,
  val lineStart: Int,
  val cursorIndex: Int,
)

object ChessCodeAutoGuide {
  private val colorWords = listOf("cyan", "gold", "crimson", "white", "black", "emerald", "blue", "violet", "orange")
  private val pieceWords = listOf("pawn", "knight", "bishop", "rook", "queen", "archer", "medic", "custom")
  private val adaptWords = listOf("all", "pawn", "knight", "bishop", "rook", "queen", "king", "custom")
  private val craftWords = listOf("skill", "movement")
  private val moveSubWords =
    listOf(
      "ortho", "diag", "omni", "knight", "king", "cross", "pawn",
      "camel", "zebra", "giraffe", "elephant", "dabbaba",
      "hopper", "phase", "charge", "retreat", "flank",
      "step", "jump", "hop", "mirror", "quad", "ray", "range",
    )
  private val skillSubWords =
    listOf(
      "elim", "dash", "snipe", "meteor", "blink_kill", "execute",
      "vortex", "shockwave", "rally", "shatter", "recall",
      "spawn", "smite", "chain", "swap", "teleport",
      "shield", "pull", "push", "freeze", "morph", "clone", "barrier",
      "convert", "revive", "cleanse",
    )
  private val vfxSubWords =
    listOf(
      "slash", "lightning", "vortex", "meteor", "nova",
      "beam", "pop", "grab", "expand", "encircle", "aura", "ray",
    )
  private val atPrefixes =
    listOf(
      "@500ms ",
      "@250ms ",
      "@1s ",
      "@2s ",
      "@500ms vfx nova gold 3",
      "@1s skill meteor 1",
    )

  fun predict(
    text: String,
    cursorIndex: Int,
    selectionCollapsed: Boolean = true,
    focusMode: CodingFocusMode? = null,
  ): AutoGuidePrediction? {
    if (!selectionCollapsed) return null
    val safeCursor = cursorIndex.coerceIn(0, text.length)
    val lineStart =
      if (safeCursor == 0) 0
      else {
        val prevNl = text.lastIndexOf('\n', safeCursor - 1)
        if (prevNl < 0) 0 else prevNl + 1
      }
    val lineEnd = text.indexOf('\n', safeCursor).let { if (it < 0) text.length else it }
    // Only inject inline ghost when cursor is at the end of the active line
    if (safeCursor < lineEnd) return null

    val rawBefore = text.substring(lineStart, safeCursor)
    val leadingWs = rawBefore.takeWhile { it == ' ' || it == '\t' }
    val typed = rawBefore.drop(leadingWs.length)
    if (typed.isEmpty() || typed.startsWith("#") || typed.startsWith("//")) return null

    if (typed.startsWith("@")) {
      return if (' ' in typed) {
        val prefix = typed.substringBefore(' ') + " "
        val rest = typed.substringAfter(' ')
        if (rest.isEmpty()) {
          val first = ChessCodeManual.entries.firstOrNull { it.command == "@time" }
          val alts = listOf("${prefix}vfx slash crimson 3", "${prefix}skill blink_kill 3", "${prefix}frame slash crimson")
          AutoGuidePrediction(
            ghostSuffix = "vfx slash crimson 3",
            fullLineCompletion = leadingWs + alts.first(),
            syntaxHint = first?.syntax ?: "@<time> <command>",
            alternatives = alts,
            lineStart = lineStart,
            cursorIndex = safeCursor,
          )
        } else {
          val sub = predictCommand(rest, leadingWs + prefix, lineStart, safeCursor, focusMode) ?: return null
          sub.copy(alternatives = sub.alternatives.map { prefix + it.removePrefix(leadingWs + prefix) })
        }
      } else {
        val matches = atPrefixes.filter { it.lowercase().startsWith(typed.lowercase()) && it.length > typed.length }
        val primary = matches.firstOrNull() ?: return null
        AutoGuidePrediction(
          ghostSuffix = primary.substring(typed.length),
          fullLineCompletion = leadingWs + primary,
          syntaxHint = "@<0-999ms | 0-9999s> <command>",
          alternatives = matches.take(3),
          lineStart = lineStart,
          cursorIndex = safeCursor,
        )
      }
    }

    return predictCommand(typed, leadingWs, lineStart, safeCursor, focusMode)
  }

  private fun prioritizedEntries(focusMode: CodingFocusMode?): List<CodeManualEntry> =
    when (focusMode) {
      CodingFocusMode.MOVEMENT ->
        ChessCodeManual.entries.sortedBy { entry ->
          when (entry.category) {
            "Move" -> 0
            "Adapt" -> 1
            "Flow" -> 2
            else -> 3
          }
        }
      CodingFocusMode.SKILL ->
        ChessCodeManual.entries.sortedBy { entry ->
          when (entry.category) {
            "Skill" -> 0
            "VFX" -> 1
            "Frame" -> 2
            "Time" -> 3
            "Adapt" -> 4
            "Flow" -> 5
            else -> 6
          }
        }
      null -> ChessCodeManual.entries
    }

  private fun predictCommand(
    typed: String,
    leadingWs: String,
    lineStart: Int,
    safeCursor: Int,
    focusMode: CodingFocusMode?,
  ): AutoGuidePrediction? {
    val lower = typed.lowercase()
    val syntax = resolveSyntaxHint(lower)
    val ordered = prioritizedEntries(focusMode)

    // 1. Direct letter-by-letter prefix matches against documented snippets
    val snippetMatches =
      ordered
        .map { it.snippet }
        .filter { it.lowercase().startsWith(lower) && it.length > typed.length }
        .distinct()

    // 2. Context-aware token completion for partial subcommands & arguments
    val tokenMatches = contextualCompletions(typed, ordered)

    val combined = (tokenMatches.map { it.first to it.second } + snippetMatches.map { it to it.substring(typed.length) })
      .distinctBy { it.first.lowercase() }

    val (bestFull, bestGhost) = combined.firstOrNull() ?: return null
    val alts = combined.map { it.first }.take(3)

    return AutoGuidePrediction(
      ghostSuffix = bestGhost,
      fullLineCompletion = leadingWs + bestFull,
      syntaxHint = syntax ?: bestFull,
      alternatives = alts,
      lineStart = lineStart,
      cursorIndex = safeCursor,
    )
  }

  private fun contextualCompletions(
    typed: String,
    orderedEntries: List<CodeManualEntry>,
  ): List<Pair<String, String>> {
    val trailingSpace = typed.endsWith(' ')
    val parts = typed.trimStart().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return emptyList()

    val currentWord = if (trailingSpace) "" else parts.last()
    val curLower = currentWord.lowercase()
    val prior = (if (trailingSpace) parts else parts.dropLast(1)).map { it.lowercase() }
    val basePrefix = if (trailingSpace) typed else typed.dropLast(currentWord.length)

    if (prior.isEmpty()) {
      val roots =
        orderedEntries
          .map { it.snippet }
          .filter { it.lowercase().startsWith(curLower) && it.length > currentWord.length }
      return roots.map { it to it.substring(currentWord.length) }
    }

    val options: List<String> =
      when (prior[0]) {
        "craft" -> if (prior.size == 1) craftWords else emptyList()

        "move" ->
          when (prior.size) {
            1 -> moveSubWords
            2 ->
              when (prior[1]) {
                "ortho", "diag", "omni", "range", "charge", "retreat", "flank", "hopper" -> listOf("3", "4", "5", "7")
                "step", "jump", "hop", "ray" -> listOf("-1 0", "-1 1", "-1 2 3", "1 0")
                "mirror" -> listOf("-1 2", "-1 1", "1 2")
                "quad" -> listOf("2 1", "2 2", "3 1")
                else -> emptyList()
              }
            else -> emptyList()
          }

        "skill" ->
          when (prior.size) {
            1 -> skillSubWords
            2 ->
              when (prior[1]) {
                "spawn", "morph", "revive" -> pieceWords
                "swap", "pull", "freeze" -> listOf("enemy", "ally")
                "snipe" -> listOf("6", "4", "7")
                "blink_kill" -> listOf("3", "4", "2")
                "meteor", "vortex", "shockwave", "smite" -> listOf("1", "2")
                "elim", "dash", "shield", "clone", "barrier", "cleanse", "chain", "push", "rally", "shatter", "execute" ->
                  listOf("1", "2", "3", "4")
                else -> emptyList()
              }
            3 ->
              when (prior[1]) {
                "morph", "spawn" -> listOf("1", "2", "enemy", "ally")
                "pull", "freeze", "snipe" -> listOf("1", "2", "3")
                else -> emptyList()
              }
            else -> emptyList()
          }

        "vfx", "effect" ->
          when (prior.size) {
            1 -> vfxSubWords
            2 -> colorWords
            3 ->
              when (prior[1]) {
                "grab" -> listOf("pull", "throw", "hold")
                "expand" -> listOf("600ms", "500ms", "frozen")
                "encircle", "aura", "vortex" -> listOf("3", "4", "self", "target")
                "beam" -> listOf("80", "95", "instant")
                "ray", "slash", "lightning" -> listOf("3", "4", "500ms")
                "meteor", "nova" -> listOf("3", "4", "600ms")
                "pop" -> listOf("2", "3", "400ms")
                else -> emptyList()
              }
            4 ->
              when (prior[1]) {
                "encircle", "aura", "vortex" -> listOf("self", "target")
                "expand" -> listOf("frozen")
                "grab" -> listOf("500ms", "700ms", "1s")
                "beam" -> listOf("instant", "srctgt")
                else -> listOf("450ms", "600ms", "1s")
              }
            else -> emptyList()
          }

        "frame" ->
          when (prior.size) {
            1 -> listOf("slash crimson", "impact black", "invert")
            2 -> if (prior[1] == "impact" || prior[1] == "slash") colorWords else emptyList()
            else -> emptyList()
          }

        "loop", "repeat" ->
          when (prior.size) {
            1 -> listOf("2", "3", "4")
            2 -> listOf("vfx slash crimson 2", "vfx pop gold", "vfx lightning cyan 3", "skill elim 1")
            else -> emptyList()
          }

        "adapt", "bind" -> if (prior.size == 1) adaptWords else emptyList()
        "mode" -> if (prior.size == 1) listOf("target", "random") else emptyList()
        "target" -> if (prior.size == 1) listOf("enemy", "ally", "empty", "any") else emptyList()
        "shake" -> if (prior.size == 1) listOf("on", "off") else emptyList()
        "cooldown", "cd" -> if (prior.size == 1) listOf("1", "2", "3", "4") else emptyList()
        "range" -> if (prior.size == 1) listOf("3", "4", "7") else emptyList()
        "at", "wait", "dur", "duration" ->
          if (prior.size == 1) {
            if (curLower.isNotEmpty() && curLower.all { it.isDigit() }) {
              listOf("${curLower}0ms", "${curLower}ms", "${curLower}s")
            } else {
              listOf("250ms", "500ms", "0ms", "1s", "2s")
            }
          } else {
            emptyList()
          }

        else -> emptyList()
      }

    return options
      .filter { it.lowercase().startsWith(curLower) && it.length > currentWord.length }
      .map { opt -> (basePrefix + opt) to opt.substring(currentWord.length) }
  }

  private fun resolveSyntaxHint(lower: String): String? {
    val exactTwo =
      ChessCodeManual.entries.firstOrNull { entry ->
        val cmd = entry.command.lowercase()
        ' ' in cmd && (lower.startsWith(cmd) || cmd.startsWith(lower))
      }
    if (exactTwo != null) return exactTwo.syntax
    val single =
      ChessCodeManual.entries.firstOrNull { entry ->
        val cmd = entry.command.lowercase()
        lower.startsWith(cmd) || cmd.startsWith(lower)
      }
    return single?.syntax
  }
}
