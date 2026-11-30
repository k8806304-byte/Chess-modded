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
  private val formWords = listOf("crown", "blade", "tower", "orb", "prism", "titan")
  private val adaptWords = listOf("all", "pawn", "knight", "bishop", "rook", "queen", "king", "custom")
  private val moveSubWords = listOf("ortho", "diag", "omni", "knight", "king", "cross", "pawn", "step", "jump", "ray", "range")
  private val skillSubWords =
    listOf(
      "elim", "dash", "spawn", "smite", "chain", "swap", "teleport",
      "shield", "pull", "push", "freeze", "morph", "clone", "barrier",
      "convert", "revive", "cleanse",
    )
  private val vfxSubWords = listOf("beam", "pop", "grab", "expand", "encircle", "aura", "ray")
  private val atPrefixes = listOf("@500ms ", "@250ms ", "@1s ", "@2s ", "@500ms vfx pop gold", "@1s skill elim 1")

  fun predict(
    text: String,
    cursorIndex: Int,
    selectionCollapsed: Boolean = true,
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
          val alts = listOf("${prefix}vfx pop gold", "${prefix}skill elim 1", "${prefix}frame impact black")
          AutoGuidePrediction(
            ghostSuffix = "vfx pop gold",
            fullLineCompletion = leadingWs + alts.first(),
            syntaxHint = first?.syntax ?: "@<time> <command>",
            alternatives = alts,
            lineStart = lineStart,
            cursorIndex = safeCursor,
          )
        } else {
          val sub = predictCommand(rest, leadingWs + prefix, lineStart, safeCursor) ?: return null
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

    return predictCommand(typed, leadingWs, lineStart, safeCursor)
  }

  private fun predictCommand(
    typed: String,
    leadingWs: String,
    lineStart: Int,
    safeCursor: Int,
  ): AutoGuidePrediction? {
    val lower = typed.lowercase()
    val syntax = resolveSyntaxHint(lower)

    // 1. Direct letter-by-letter prefix matches against all documented snippets
    val snippetMatches =
      ChessCodeManual.entries
        .map { it.snippet }
        .filter { it.lowercase().startsWith(lower) && it.length > typed.length }
        .distinct()

    // 2. Context-aware token completion for partial subcommands & arguments (colors, pieces, presets, timing)
    val tokenMatches = contextualCompletions(typed)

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

  private fun contextualCompletions(typed: String): List<Pair<String, String>> {
    val trailingSpace = typed.endsWith(' ')
    val parts = typed.trimStart().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return emptyList()

    val currentWord = if (trailingSpace) "" else parts.last()
    val curLower = currentWord.lowercase()
    val prior = (if (trailingSpace) parts else parts.dropLast(1)).map { it.lowercase() }
    val basePrefix = if (trailingSpace) typed else typed.dropLast(currentWord.length)

    if (prior.isEmpty()) {
      // Single command word prefix: also include full snippets & root commands
      val roots =
        ChessCodeManual.entries
          .map { it.snippet }
          .filter { it.lowercase().startsWith(curLower) && it.length > currentWord.length }
      return roots.map { it to it.substring(currentWord.length) }
    }

    val options: List<String> =
      when (prior[0]) {
        "move" ->
          when (prior.size) {
            1 -> moveSubWords
            2 ->
              when (prior[1]) {
                "ortho", "diag", "omni", "range" -> listOf("3", "4", "7")
                "step", "jump", "ray" -> listOf("-1 0", "-1 1", "-1 2 3", "1 0")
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
                "elim", "dash", "shield", "clone", "barrier", "cleanse", "chain", "smite", "push" -> listOf("1", "2", "3", "4")
                else -> emptyList()
              }
            3 ->
              when (prior[1]) {
                "morph", "spawn" -> listOf("1", "2", "enemy", "ally")
                "pull", "freeze" -> listOf("1", "2", "3")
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
                "encircle", "aura" -> listOf("3", "4", "self", "target")
                "beam" -> listOf("80", "95", "instant")
                "ray" -> listOf("4", "3", "500ms")
                "pop" -> listOf("2", "3", "400ms")
                else -> emptyList()
              }
            4 ->
              when (prior[1]) {
                "encircle", "aura" -> listOf("self", "target")
                "expand" -> listOf("frozen")
                "grab" -> listOf("500ms", "700ms", "1s")
                "beam" -> listOf("instant", "srctgt")
                else -> emptyList()
              }
            else -> emptyList()
          }

        "frame" ->
          when (prior.size) {
            1 -> listOf("impact black", "invert")
            2 -> if (prior[1] == "impact") colorWords else emptyList()
            else -> emptyList()
          }

        "form" ->
          when (prior.size) {
            1 -> formWords
            2 -> colorWords
            else -> emptyList()
          }

        "part" ->
          when (prior.size) {
            1 -> listOf("diamond", "circle", "block")
            2 -> listOf("50")
            3 -> listOf("35", "50", "70")
            4 -> listOf("14", "18", "40")
            5 -> colorWords
            else -> colorWords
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
