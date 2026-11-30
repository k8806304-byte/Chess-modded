package com.example.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.BoardCell
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.studio.AbilityCondition
import com.example.studio.AbilityTargetingRules
import com.example.studio.AdaptationTargetType
import com.example.studio.ChessCodeAutoGuide
import com.example.studio.ChessCodeCompiler
import com.example.studio.ChessCodeManual
import com.example.studio.CustomAbility
import com.example.studio.CustomPieceModel
import com.example.studio.OwnThingsRepository
import com.example.studio.TimelineCategory
import com.example.studio.TimelineClip
import com.example.studio.TimelineSkillKind
import com.example.studio.UniversalCodeAdaptation
import com.example.ui.components.drawChessPiece
import com.example.ui.components.drawSecondLifeMarker
import com.example.ui.components.drawTimelineClipVfx
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CheckCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CODE_PREVIEW_MODEL_ID = "__code_form_preview__"

private data class CodingCastPlayback(
  val seq: Long,
  val clips: List<TimelineClip>,
  val origin: BoardCell,
  val hitCells: List<BoardCell>,
)

private fun buildCodingPreviewGrid(
  hasCodeForm: Boolean,
  previewModelId: String?,
): List<List<Piece?>> {
  val g = List(8) { MutableList<Piece?>(8) { null } }
  g[1][2] = Piece(PieceColor.BLACK, PieceType.PAWN)
  g[1][4] = Piece(PieceColor.BLACK, PieceType.ROOK)
  g[2][5] = Piece(PieceColor.BLACK, PieceType.BISHOP)
  g[2][3] = Piece(PieceColor.BLACK, PieceType.KNIGHT)
  g[3][2] = Piece(PieceColor.BLACK, PieceType.PAWN)
  g[5][2] = Piece(PieceColor.WHITE, PieceType.PAWN)
  g[5][5] = Piece(PieceColor.WHITE, PieceType.PAWN)
  g[5][4] =
    when {
      previewModelId != null -> Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = previewModelId)
      hasCodeForm -> Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = CODE_PREVIEW_MODEL_ID)
      else -> Piece(PieceColor.WHITE, PieceType.QUEEN)
    }
  return g.map { it.toList() }
}

@Composable
fun CodingStudioPanel(
  draftCode: String,
  targetType: AdaptationTargetType,
  customModels: List<CustomPieceModel>,
  universalAdaptations: List<UniversalCodeAdaptation>,
  onUpdateCode: (String) -> Unit,
  onSaveAdaptation: (String, AdaptationTargetType) -> Unit,
  onToggleAdaptation: (String) -> Unit,
  onDeleteAdaptation: (String) -> Unit,
  onLoadAdaptation: (UniversalCodeAdaptation) -> Unit,
  modifier: Modifier = Modifier,
) {
  val compiled = remember(draftCode) { ChessCodeCompiler.compile(draftCode) }
  var showGuide by remember { mutableStateOf(false) }

  // Built-in interactive 8x8 Preview Chessboard & Cast Playback state
  val hasCodeForm = compiled.generatedParts.isNotEmpty()
  var previewModelId by remember { mutableStateOf<String?>(null) }
  var grid by remember { mutableStateOf(buildCodingPreviewGrid(hasCodeForm, null)) }
  var casterCell by remember { mutableStateOf(BoardCell(5, 4)) }
  var casterSelected by remember { mutableStateOf(false) }
  var selectingTargets by remember { mutableStateOf(false) }
  var chosenTargets by remember { mutableStateOf<List<BoardCell>>(emptyList()) }
  var wardedCells by remember { mutableStateOf<Set<BoardCell>>(emptySet()) }
  var frozenCells by remember { mutableStateOf<Set<BoardCell>>(emptySet()) }

  var playbackSeq by remember { mutableLongStateOf(0L) }
  var activePlayback by remember { mutableStateOf<CodingCastPlayback?>(null) }
  var playheadMs by remember { mutableIntStateOf(0) }
  var isPlaying by remember { mutableStateOf(false) }

  val customModelsById =
    remember(customModels, compiled.generatedParts, compiled.name) {
      val base = customModels.associateBy { it.id }.toMutableMap()
      if (compiled.generatedParts.isNotEmpty()) {
        base[CODE_PREVIEW_MODEL_ID] =
          CustomPieceModel(
            id = CODE_PREVIEW_MODEL_ID,
            name = compiled.name,
            parts = compiled.generatedParts,
            movement = compiled.movement,
          )
      }
      base.toMap()
    }

  // Keep caster preview form synced live when writing `form` / `part` in code
  LaunchedEffect(hasCodeForm, previewModelId) {
    if (previewModelId == null) {
      val mut = grid.map { it.toMutableList() }.toMutableList()
      mut[casterCell.row][casterCell.col] =
        if (hasCodeForm) Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = CODE_PREVIEW_MODEL_ID)
        else Piece(PieceColor.WHITE, PieceType.QUEEN)
      grid = mut.map { it.toList() }
    }
  }

  val codedMoveCells =
    remember(compiled, casterCell) {
      if (compiled.hasMovementOverride) OwnThingsRepository.computeMovementPreview(compiled.movement, casterCell)
      else emptySet()
    }

  val scope = rememberCoroutineScope()
  val snippetScroll = rememberScrollState()
  val latestGrid by rememberUpdatedState(grid)
  val latestCaster by rememberUpdatedState(casterCell)
  val latestCompiled by rememberUpdatedState(compiled)
  val latestWards by rememberUpdatedState(wardedCells)
  val latestFrozen by rememberUpdatedState(frozenCells)

  fun resetArena() {
    grid = buildCodingPreviewGrid(latestCompiled.generatedParts.isNotEmpty(), previewModelId)
    casterCell = BoardCell(5, 4)
    casterSelected = false
    selectingTargets = false
    chosenTargets = emptyList()
    wardedCells = emptySet()
    frozenCells = emptySet()
    activePlayback = null
    playheadMs = 0
    isPlaying = false
  }

  fun applySkillClipStep(clip: TimelineClip, picked: List<BoardCell>, ability: CustomAbility) {
    val mut = latestGrid.map { it.toMutableList() }.toMutableList()
    var nextCaster = latestCaster
    val nextWards = latestWards.toMutableSet()
    val nextFrozen = latestFrozen.toMutableSet()
    val isRand = ability.condition == AbilityCondition.RANDOM || ability.isRandom
    val sk = clip.skillKind ?: return
    val spawnModelId =
      clip.customModelId
        ?: if (clip.spawnPieceType == PieceType.CUSTOM && latestCompiled.generatedParts.isNotEmpty()) CODE_PREVIEW_MODEL_ID else null

    when (sk) {
      TimelineSkillKind.ELIMINATION -> {
        val count = clip.targetCount.coerceIn(1, 6)
        val targets =
          if (isRand) AbilityTargetingRules.randomCandidateTargets(ability, mut).toList().shuffled().take(count)
          else picked.filter { mut[it.row][it.col]?.color == PieceColor.BLACK }.ifEmpty {
            AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE).take(count)
          }
        targets.forEach { c ->
          if (!nextWards.remove(c)) mut[c.row][c.col] = null
        }
      }

      TimelineSkillKind.SWAP -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val target = if (isRand) pool.randomOrNull() else picked.firstOrNull { it in pool } ?: pool.firstOrNull()
        if (target != null) {
          val a = mut[nextCaster.row][nextCaster.col]
          val b = mut[target.row][target.col]
          mut[nextCaster.row][nextCaster.col] = b
          mut[target.row][target.col] = a
          nextCaster = target
        }
      }

      TimelineSkillKind.TELEPORT -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val dst = if (isRand) pool.randomOrNull() else picked.lastOrNull { it in pool } ?: pool.firstOrNull()
        if (dst != null) {
          mut[dst.row][dst.col] = mut[nextCaster.row][nextCaster.col]
          mut[nextCaster.row][nextCaster.col] = null
          nextCaster = dst
        }
      }

      TimelineSkillKind.DASH -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val dst = if (isRand) pool.randomOrNull() else picked.firstOrNull { it in pool } ?: pool.firstOrNull()
        if (dst != null) {
          val dr = (dst.row - nextCaster.row).sign
          val dc = (dst.col - nextCaster.col).sign
          val steps = maxOf(abs(dst.row - nextCaster.row), abs(dst.col - nextCaster.col))
          var land = nextCaster
          for (s in 1..steps) {
            val nr = nextCaster.row + dr * s
            val nc = nextCaster.col + dc * s
            if (nr !in 0..7 || nc !in 0..7) break
            val occ = mut[nr][nc]
            if (occ == null) land = BoardCell(nr, nc)
            else if (occ.color == PieceColor.BLACK) {
              mut[nr][nc] = null
              land = BoardCell(nr, nc)
            } else break
          }
          if (land != nextCaster) {
            mut[land.row][land.col] = mut[nextCaster.row][nextCaster.col]
            mut[nextCaster.row][nextCaster.col] = null
            nextCaster = land
          }
        }
      }

      TimelineSkillKind.SHIELD -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val targets = if (isRand) pool.shuffled().take(clip.targetCount) else picked.filter { it in pool }.ifEmpty { listOf(nextCaster) }
        nextWards.addAll(targets)
      }

      TimelineSkillKind.PULL -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val target = if (isRand) pool.randomOrNull() else picked.firstOrNull { it in pool } ?: pool.firstOrNull()
        if (target != null) {
          val dr = if (clip.throwBack) (target.row - nextCaster.row).sign else (nextCaster.row - target.row).sign
          val dc = if (clip.throwBack) (target.col - nextCaster.col).sign else (nextCaster.col - target.col).sign
          var cur: BoardCell = target
          repeat(clip.rangeSteps.coerceIn(1, 3)) {
            val nr = cur.row + dr
            val nc = cur.col + dc
            if (nr in 0..7 && nc in 0..7 && mut[nr][nc] == null) {
              mut[nr][nc] = mut[cur.row][cur.col]
              mut[cur.row][cur.col] = null
              cur = BoardCell(nr, nc)
            }
          }
        }
      }

      TimelineSkillKind.FREEZE -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val targets = if (isRand) pool.shuffled().take(clip.targetCount) else picked.filter { it in pool }.ifEmpty { pool.take(1) }
        nextFrozen.addAll(targets)
      }

      TimelineSkillKind.SPAWN,
      TimelineSkillKind.REVIVE -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val count = clip.targetCount.coerceIn(1, 4)
        val targets =
          if (isRand) pool.shuffled().take(count)
          else picked.filter { it in pool }.ifEmpty { pool.sortedBy { abs(it.row - nextCaster.row) + abs(it.col - nextCaster.col) } }.take(count)
        targets.forEach { c ->
          if (mut[c.row][c.col] == null) {
            mut[c.row][c.col] = Piece(PieceColor.WHITE, clip.spawnPieceType, customModelId = spawnModelId)
          }
        }
      }

      TimelineSkillKind.MORPH -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val target = if (isRand) pool.randomOrNull() else picked.firstOrNull { it in pool } ?: pool.firstOrNull()
        if (target != null) {
          val old = mut[target.row][target.col]
          if (old != null) {
            mut[target.row][target.col] = Piece(old.color, clip.spawnPieceType, customModelId = spawnModelId)
          }
        }
      }

      TimelineSkillKind.CLONE -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val count = clip.targetCount.coerceIn(1, 3)
        val casterPiece = mut[nextCaster.row][nextCaster.col]
        if (casterPiece != null) {
          val targets =
            if (isRand) pool.shuffled().take(count)
            else picked.filter { it in pool }.ifEmpty { pool.sortedBy { abs(it.row - nextCaster.row) + abs(it.col - nextCaster.col) } }.take(count)
          targets.forEach { c ->
            if (mut[c.row][c.col] == null) mut[c.row][c.col] = casterPiece.copy()
          }
        }
      }

      TimelineSkillKind.SMITE -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val center = if (isRand) pool.randomOrNull() else picked.firstOrNull() ?: pool.firstOrNull()
        if (center != null) {
          val rad = clip.rangeSteps.coerceIn(1, 2)
          for (r in (center.row - rad)..(center.row + rad)) {
            for (c in (center.col - rad)..(center.col + rad)) {
              val p = mut.getOrNull(r)?.getOrNull(c) ?: continue
              if (p.color == PieceColor.BLACK && p.type != PieceType.KING && p.type != PieceType.QUEEN && p.type != PieceType.BARRICADE) {
                val cell = BoardCell(r, c)
                if (!nextWards.remove(cell)) mut[r][c] = null
              }
            }
          }
        }
      }

      TimelineSkillKind.BARRIER -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val count = clip.targetCount.coerceIn(1, 4)
        val targets =
          if (isRand) pool.shuffled().take(count)
          else picked.filter { it in pool }.ifEmpty { pool.sortedBy { abs(it.row - nextCaster.row) + abs(it.col - nextCaster.col) } }.take(count)
        targets.forEach { c ->
          if (mut[c.row][c.col] == null) mut[c.row][c.col] = Piece(PieceColor.WHITE, PieceType.BARRICADE)
        }
      }

      TimelineSkillKind.CONVERT -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val target = if (isRand) pool.randomOrNull() else picked.firstOrNull { it in pool } ?: pool.firstOrNull()
        if (target != null) {
          val old = mut[target.row][target.col]
          if (old != null) mut[target.row][target.col] = old.copy(color = PieceColor.WHITE)
        }
      }

      TimelineSkillKind.CLEANSE -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE)
        val targets =
          if (isRand) pool.shuffled().take(clip.targetCount)
          else picked.filter { it in pool }.ifEmpty { listOf(nextCaster) }.take(clip.targetCount)
        targets.forEach { c ->
          nextFrozen.remove(c)
          nextWards.add(c)
        }
      }

      TimelineSkillKind.CHAIN -> {
        val hops = clip.rangeSteps.coerceIn(1, 4)
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextCaster, PieceColor.WHITE).toMutableSet()
        var curNode = if (isRand) pool.randomOrNull() else picked.firstOrNull { it in pool } ?: pool.firstOrNull()
        var step = 0
        while (curNode != null && step < hops) {
          val node = curNode
          pool.remove(node)
          if (!nextWards.remove(node)) mut[node.row][node.col] = null
          step++
          curNode =
            pool
              .filter { maxOf(abs(it.row - node.row), abs(it.col - node.col)) <= 3 }
              .minByOrNull { abs(it.row - node.row) + abs(it.col - node.col) }
        }
      }
    }
    grid = mut.map { it.toList() }
    casterCell = nextCaster
    wardedCells = nextWards
    frozenCells = nextFrozen
  }

  fun startCodedCast(picked: List<BoardCell>) {
    val ab = latestCompiled.ability
    val seq = playbackSeq + 1L
    playbackSeq = seq
    selectingTargets = false
    chosenTargets = emptyList()
    casterSelected = false
    val hits =
      picked.ifEmpty {
        AbilityTargetingRules.randomCandidateTargets(ab, latestGrid).toList().shuffled().take(ab.randomCount.coerceIn(1, 4))
      }.ifEmpty { listOf(BoardCell(2, 4)) }
    activePlayback = CodingCastPlayback(seq = seq, clips = ab.timelineClips, origin = latestCaster, hitCells = hits)
    isPlaying = true
    playheadMs = 0

    val skillClips = ab.timelineClips.filter { it.category == TimelineCategory.SKILL }.sortedBy { it.startMs }
    skillClips.forEach { clip ->
      scope.launch {
        delay(clip.startMs.toLong())
        if (playbackSeq == seq) applySkillClipStep(clip, hits, ab)
      }
    }
  }

  LaunchedEffect(activePlayback?.seq) {
    val pb = activePlayback ?: return@LaunchedEffect
    val totalMs = (pb.clips.maxOfOrNull { it.startMs + it.durationMs } ?: 800).coerceIn(300, 9_999_000)
    val startNs = withFrameNanos { it }
    while (playbackSeq == pb.seq) {
      val nowNs = withFrameNanos { it }
      val elapsed = ((nowNs - startNs) / 1_000_000L).toInt()
      playheadMs = elapsed.coerceAtMost(totalMs)
      if (elapsed >= totalMs) break
    }
    if (playbackSeq == pb.seq) isPlaying = false
  }

  val candidateSet =
    if (selectingTargets) AbilityTargetingRules.manualTargetPool(compiled.ability, grid, casterCell, PieceColor.WHITE)
    else emptySet()
  val shakeOffsetX =
    if (isPlaying && compiled.ability.heavyShake) {
      val activeImpact =
        activePlayback?.clips?.any {
          it.category == TimelineCategory.FRAME_EFFECT && playheadMs in it.startMs..(it.startMs + it.durationMs)
        } == true
      if (activeImpact) sin(playheadMs * 0.25f) * 8f else 0f
    } else 0f

  val effectiveTarget = compiled.targetTypeHint ?: targetType

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 6.dp)
        .testTag("coding_studio_panel"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // 1. Header: Status + Guide + Save (No Adapt button/dialog, no visual Timeline)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = compiled.name,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val statusColor = if (compiled.diagnostics.isEmpty()) Color(0xFF22C55E) else CheckCrimson
        val statusText =
          if (compiled.diagnostics.isEmpty()) {
            val formTag = if (compiled.generatedParts.isNotEmpty()) "Code Form · " else ""
            val playTag = if (isPlaying) " · ${playheadMs}ms" else ""
            "${compiled.commandCount} cmds · $formTag${effectiveTarget.label} · ${compiled.movement.summaryText()}$playTag"
          } else {
            val first = compiled.diagnostics.first()
            "Line ${first.lineNumber}: ${first.message}"
          }
        Text(
          text = statusText,
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 10.sp,
          color = statusColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("coding_diagnostic_status"),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
          onClick = { showGuide = true },
          modifier = Modifier.height(38.dp).testTag("coding_guide_button"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = AmberGold, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text("Guide", fontSize = 11.sp, color = AmberGold)
        }
        Button(
          onClick = { onSaveAdaptation(draftCode, effectiveTarget) },
          enabled = compiled.isValid,
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9), contentColor = Color(0xFF041421)),
          modifier = Modifier.height(38.dp).testTag("coding_save_button"),
        ) {
          Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text("Save", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    // 2. Custom Code Editor with Auto Guide (small gray inline letter-by-letter prediction)
    var editorValue by remember {
      mutableStateOf(TextFieldValue(draftCode, TextRange(draftCode.length)))
    }
    LaunchedEffect(draftCode) {
      if (draftCode != editorValue.text) {
        editorValue = TextFieldValue(draftCode, TextRange(draftCode.length))
      }
    }

    val autoGuide =
      remember(editorValue.text, editorValue.selection) {
        ChessCodeAutoGuide.predict(
          text = editorValue.text,
          cursorIndex = editorValue.selection.start,
          selectionCollapsed = editorValue.selection.collapsed,
        )
      }

    fun applyAutoGuideLine(replacementLine: String) {
      val pred = autoGuide ?: return
      val txt = editorValue.text
      val lineStart = pred.lineStart.coerceIn(0, txt.length)
      val cursor = pred.cursorIndex.coerceIn(lineStart, txt.length)
      val nextText = txt.substring(0, lineStart) + replacementLine + txt.substring(cursor)
      val nextCursor = lineStart + replacementLine.length
      editorValue = TextFieldValue(nextText, TextRange(nextCursor))
      onUpdateCode(nextText)
    }

    val ghostText = autoGuide?.ghostSuffix.orEmpty()
    val ghostCursor = editorValue.selection.start.coerceIn(0, editorValue.text.length)
    val autoGuideVisualTransformation =
      remember(editorValue.text, ghostCursor, ghostText) {
        if (ghostText.isEmpty()) {
          VisualTransformation.None
        } else {
          VisualTransformation { original ->
            val safeCursor = ghostCursor.coerceIn(0, original.text.length)
            val annotated =
              buildAnnotatedString {
                append(original.text.substring(0, safeCursor))
                withStyle(SpanStyle(color = Color(0xFF8B949E), fontSize = 10.5.sp)) {
                  append(ghostText)
                }
                append(original.text.substring(safeCursor))
              }
            val gLen = ghostText.length
            val mapping =
              object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int {
                  val clamped = offset.coerceIn(0, original.text.length)
                  return if (clamped <= safeCursor) clamped else clamped + gLen
                }

                override fun transformedToOriginal(offset: Int): Int {
                  val clamped = offset.coerceIn(0, original.text.length + gLen)
                  return when {
                    clamped <= safeCursor -> clamped
                    clamped <= safeCursor + gLen -> safeCursor
                    else -> (clamped - gLen).coerceIn(0, original.text.length)
                  }
                }
              }
            TransformedText(annotated, mapping)
          }
        }
      }

    OutlinedTextField(
      value = editorValue,
      onValueChange = { next ->
        editorValue = next
        if (next.text != draftCode) onUpdateCode(next.text)
      },
      visualTransformation = autoGuideVisualTransformation,
      textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = Color(0xFFE2E8F0)),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedContainerColor = Color(0xFF0D1117),
          unfocusedContainerColor = Color(0xFF0D1117),
          focusedBorderColor = Color(0xFF38BDF8),
          unfocusedBorderColor = Color(0xFF334155),
          cursorColor = AmberGold,
        ),
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 148.dp, max = 210.dp)
          .onPreviewKeyEvent { keyEvent ->
            if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Tab && autoGuide != null) {
              applyAutoGuideLine(autoGuide.fullLineCompletion)
              true
            } else {
              false
            }
          }
          .testTag("coding_editor_input"),
    )

    // 2b. Compact Auto Guide Bar (small gray letter prediction + tap-to-complete chips)
    Surface(
      shape = RoundedCornerShape(8.dp),
      color = Color(0xFF11161F),
      modifier =
        Modifier
          .fillMaxWidth()
          .border(1.dp, Color(0xFF334155).copy(alpha = 0.65f), RoundedCornerShape(8.dp))
          .testTag("coding_auto_guide_bar"),
    ) {
      if (autoGuide != null) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = autoGuide.syntaxHint,
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 10.sp,
              color = Color(0xFF9CA3AF),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f).testTag("coding_auto_guide_syntax"),
            )
            Text(
              text = "tap to fill",
              fontSize = 9.sp,
              color = Color(0xFF6B7280),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            autoGuide.alternatives.forEachIndexed { idx, alt ->
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (idx == 0) Color(0xFF1F2937) else Color(0xFF161B22),
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .border(
                      1.dp,
                      if (idx == 0) Color(0xFF6B7280) else Color(0xFF374151),
                      RoundedCornerShape(6.dp),
                    )
                    .clickable { applyAutoGuideLine(alt) }
                    .testTag("coding_auto_guide_chip_$idx"),
              ) {
                Text(
                  text = alt,
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 10.sp,
                  color = if (idx == 0) Color(0xFFD1D5DB) else Color(0xFF9CA3AF),
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                )
              }
            }
          }
        }
      } else {
        Text(
          text = "Auto Guide: type letters (move, skill, vfx, form, adapt, at, @500ms) for live predictions",
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 10.sp,
          color = Color(0xFF6B7280),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
      }
    }

    // 3. Arrow-scrolled Quick Command Snippets
    Surface(
      shape = RoundedCornerShape(10.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { scope.launch { snippetScroll.animateScrollTo((snippetScroll.value - 200).coerceAtLeast(0)) } },
          enabled = snippetScroll.value > 0,
          modifier = Modifier.minimumInteractiveComponentSize().size(34.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Scroll Left", tint = AmberGold)
        }
        Row(
          modifier = Modifier.weight(1f).horizontalScroll(snippetScroll).testTag("coding_snippets_row"),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ChessCodeManual.quickSnippets.forEach { (label, codeLine) ->
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color(0xFF1E293B),
              modifier =
                Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                  .clickable {
                    val base = draftCode.trimEnd()
                    onUpdateCode(if (base.isEmpty()) codeLine else "$base\n$codeLine")
                  },
            ) {
              Text(
                text = "+ $label",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = Color(0xFF7DD3FC),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
              )
            }
          }
        }
        IconButton(
          onClick = { scope.launch { snippetScroll.animateScrollTo((snippetScroll.value + 200).coerceAtMost(snippetScroll.maxValue)) } },
          enabled = snippetScroll.value < snippetScroll.maxValue,
          modifier = Modifier.minimumInteractiveComponentSize().size(34.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Scroll Right", tint = AmberGold)
        }
      }
    }

    // 4. Built-In Chess Preview Model + Cast Controls (zero preloaded assets required!)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = if (selectingTargets) "Pick targets (${chosenTargets.size})" else "Preview Board",
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = if (selectingTargets) Color(0xFF38BDF8) else AmberGold,
        )
        if (customModels.isNotEmpty() || hasCodeForm) {
          Surface(
            shape = RoundedCornerShape(7.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier =
              Modifier.clip(RoundedCornerShape(7.dp)).clickable {
                if (customModels.isNotEmpty()) {
                  val idx = customModels.indexOfFirst { it.id == previewModelId }
                  val nextId = if (idx < 0) customModels.first().id else customModels.getOrNull(idx + 1)?.id
                  previewModelId = nextId
                  val mut = grid.map { it.toMutableList() }.toMutableList()
                  mut[casterCell.row][casterCell.col] =
                    when {
                      nextId != null -> Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = nextId)
                      hasCodeForm -> Piece(PieceColor.WHITE, PieceType.CUSTOM, customModelId = CODE_PREVIEW_MODEL_ID)
                      else -> Piece(PieceColor.WHITE, PieceType.QUEEN)
                    }
                  grid = mut.map { it.toList() }
                }
              },
          ) {
            val label =
              customModels.firstOrNull { it.id == previewModelId }?.name
                ?: if (hasCodeForm) "Code Form" else "Queen"
            Text("Model: $label", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
          onClick = { resetArena() },
          modifier = Modifier.height(36.dp).testTag("coding_reset_button"),
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = "Reset", modifier = Modifier.size(14.dp))
          Spacer(Modifier.width(4.dp))
          Text("Reset", fontSize = 11.sp)
        }
        Button(
          onClick = {
            if (selectingTargets) {
              selectingTargets = false
              chosenTargets = emptyList()
            } else if (compiled.ability.condition == AbilityCondition.RANDOM || compiled.ability.isRandom) {
              startCodedCast(emptyList())
            } else {
              val pool = AbilityTargetingRules.manualTargetPool(compiled.ability, grid, casterCell, PieceColor.WHITE)
              if (pool.isEmpty()) startCodedCast(emptyList())
              else {
                selectingTargets = true
                chosenTargets = emptyList()
                casterSelected = false
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF1E1608)),
          modifier = Modifier.height(36.dp).testTag("coding_cast_button"),
        ) {
          Icon(if (selectingTargets) Icons.Rounded.Close else Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(14.dp))
          Spacer(Modifier.width(4.dp))
          Text(if (selectingTargets) "Cancel" else "Cast", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
      val boardDp = minOf(maxWidth, 260.dp)
      Box(
        modifier =
          Modifier
            .widthIn(max = boardDp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .graphicsLayer {
              translationX = shakeOffsetX
              compositingStrategy = CompositingStrategy.Offscreen
            }
            .clip(RoundedCornerShape(12.dp))
            .border(1.5.dp, AmberGold.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .pointerInput(compiled, selectingTargets, casterSelected, grid, casterCell) {
              detectTapGestures { offset ->
                val sqPx = (minOf(size.width, size.height) / 8f).coerceAtLeast(1f)
                val tapped = BoardCell((offset.y / sqPx).toInt().coerceIn(0, 7), (offset.x / sqPx).toInt().coerceIn(0, 7))
                if (selectingTargets) {
                  val pool = AbilityTargetingRules.manualTargetPool(compiled.ability, grid, casterCell, PieceColor.WHITE)
                  if (tapped in chosenTargets) chosenTargets = chosenTargets - tapped
                  else if (tapped in pool) {
                    val req = AbilityTargetingRules.requiredTargetCount(compiled.ability, pool.size)
                    val next = chosenTargets + tapped
                    if (next.size >= req) startCodedCast(next) else chosenTargets = next
                  }
                } else if (tapped == casterCell) {
                  casterSelected = !casterSelected
                } else if (casterSelected && (tapped in codedMoveCells || (!compiled.hasMovementOverride && grid[tapped.row][tapped.col]?.color != PieceColor.WHITE))) {
                  val mut = grid.map { it.toMutableList() }.toMutableList()
                  val moving = mut[casterCell.row][casterCell.col]
                  mut[casterCell.row][casterCell.col] = null
                  mut[tapped.row][tapped.col] = moving
                  grid = mut.map { it.toList() }
                  casterCell = tapped
                  casterSelected = false
                } else {
                  casterSelected = false
                }
              }
            }
            .testTag("coding_preview_board"),
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val cellPx = size.minDimension / 8f
          val light = Color(0xFFE6D5B8)
          val dark = Color(0xFF7D5A3C)
          for (r in 0..7) {
            for (c in 0..7) {
              val cell = BoardCell(r, c)
              val topLeft = Offset(c * cellPx, r * cellPx)
              drawRect(if ((r + c) % 2 == 0) light else dark, topLeft = topLeft, size = Size(cellPx, cellPx))
              if (cell == casterCell && casterSelected) {
                drawRect(AmberGold.copy(alpha = 0.36f), topLeft = topLeft, size = Size(cellPx, cellPx))
              } else if (casterSelected && (cell in codedMoveCells || (!compiled.hasMovementOverride && grid[r][c]?.color != PieceColor.WHITE))) {
                val canCap = grid[r][c]?.color == PieceColor.BLACK
                drawCircle(
                  color = if (canCap) CheckCrimson.copy(alpha = 0.7f) else Color(0xAA10B981),
                  radius = cellPx * 0.16f,
                  center = Offset((c + 0.5f) * cellPx, (r + 0.5f) * cellPx),
                )
              }
              if (selectingTargets && cell in candidateSet) {
                val chosen = cell in chosenTargets
                drawRect((if (chosen) CheckCrimson else Color(0xFF22D3EE)).copy(alpha = 0.30f), topLeft = topLeft, size = Size(cellPx, cellPx))
                drawRect(if (chosen) CheckCrimson else Color(0xFF22D3EE), topLeft = topLeft, size = Size(cellPx, cellPx), style = Stroke(2.2f))
              }
              val p = grid[r][c]
              if (p != null) {
                val inset = cellPx * 0.08f
                translate(left = topLeft.x + inset, top = topLeft.y + inset) {
                  drawChessPiece(piece = p, boxSize = cellPx - inset * 2f, customModelsById = customModelsById)
                }
                if (cell in wardedCells) {
                  drawSecondLifeMarker(Offset(topLeft.x + cellPx * 0.78f, topLeft.y + cellPx * 0.22f), (cellPx * 0.16f).coerceAtLeast(4f))
                }
                if (cell in frozenCells) {
                  drawRect(Color(0xFF38BDF8).copy(alpha = 0.3f), topLeft = topLeft, size = Size(cellPx, cellPx))
                }
              }
            }
          }
          val pb = activePlayback
          if (pb != null && isPlaying) {
            val originPt = Offset((pb.origin.col + 0.5f) * cellPx, (pb.origin.row + 0.5f) * cellPx)
            val livePt = Offset((casterCell.col + 0.5f) * cellPx, (casterCell.row + 0.5f) * cellPx)
            val targetPts = pb.hitCells.map { Offset((it.col + 0.5f) * cellPx, (it.row + 0.5f) * cellPx) }
            drawTimelineClipVfx(pb.clips, playheadMs, originPt, targetPts, cellPx, livePt)
          }
        }
      }
    }

    // 5. Saved Coded Adaptations List
    if (universalAdaptations.isNotEmpty()) {
      Text("Saved Scripts (${universalAdaptations.count { it.enabled }} active)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AmberGold)
      Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        universalAdaptations.forEach { ad ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onLoadAdaptation(ad) },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(ad.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Target: ${ad.targetType.label}", fontSize = 10.sp, color = Color(0xFF38BDF8))
              }
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Switch(
                  checked = ad.enabled,
                  onCheckedChange = { onToggleAdaptation(ad.id) },
                  colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF1E1608), checkedTrackColor = AmberGold),
                )
                IconButton(onClick = { onDeleteAdaptation(ad.id) }, modifier = Modifier.minimumInteractiveComponentSize().size(32.dp)) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CheckCrimson, modifier = Modifier.size(16.dp))
                }
              }
            }
          }
        }
      }
    }
  }

  if (showGuide) {
    CodingManualDialog(
      onInsertSnippet = { snippet ->
        val base = draftCode.trimEnd()
        onUpdateCode(if (base.isEmpty()) snippet else "$base\n$snippet")
      },
      onLoadExample = { exCode ->
        onUpdateCode(exCode)
        resetArena()
      },
      onDismiss = { showGuide = false },
    )
  }
}
