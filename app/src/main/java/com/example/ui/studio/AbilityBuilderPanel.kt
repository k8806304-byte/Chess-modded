package com.example.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.chess.BoardCell
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.studio.AbilityCondition
import com.example.studio.AbilityTargetMode
import com.example.studio.AbilityTargetingRules
import com.example.studio.CustomAbility
import com.example.studio.TimelineCategory
import com.example.studio.TimelineClip
import com.example.studio.TimelineEffectKind
import com.example.studio.TimelineSkillKind
import com.example.studio.TopToolType
import com.example.ui.components.drawChessPiece
import com.example.ui.components.drawSecondLifeMarker
import com.example.ui.components.drawTimelineClipVfx
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CheckCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class TimelineCastPlayback(
  val seq: Long,
  val origin: BoardCell,
  val hitCells: List<BoardCell>,
  val clips: List<TimelineClip>,
  val totalMs: Int,
  val isRandom: Boolean,
)

private fun buildInitialArenaGrid(): List<List<Piece?>> {
  val g = List(8) { MutableList<Piece?>(8) { null } }
  val back =
    listOf(
      PieceType.ROOK,
      PieceType.KNIGHT,
      PieceType.BISHOP,
      PieceType.QUEEN,
      PieceType.KING,
      PieceType.BISHOP,
      PieceType.KNIGHT,
      PieceType.ROOK,
    )
  for (c in 0..7) {
    g[0][c] = Piece(PieceColor.BLACK, back[c])
    g[1][c] = Piece(PieceColor.BLACK, PieceType.PAWN)
  }
  g[6][4] = Piece(PieceColor.WHITE, PieceType.PAWN)
  return g.map { it.toList() }
}

private fun stepTowardWithRangeLimit(
  from: BoardCell,
  toward: BoardCell,
  board: List<List<Piece?>>,
  maxRange: Int = AbilityTargetingRules.TELEPORT_DEBUFF_RANGE,
): BoardCell? {
  val dist = maxOf(abs(toward.row - from.row), abs(toward.col - from.col))
  if (dist in 1..maxRange && board.getOrNull(toward.row)?.getOrNull(toward.col) == null) {
    return toward
  }
  var best: BoardCell? = null
  var bestScore = Int.MAX_VALUE
  for (r in board.indices) {
    for (c in board[r].indices) {
      if (board[r][c] != null) continue
      val dFrom = maxOf(abs(r - from.row), abs(c - from.col))
      if (dFrom !in 1..maxRange) continue
      val dTo = abs(r - toward.row) + abs(c - toward.col)
      if (dTo < bestScore) {
        bestScore = dTo
        best = BoardCell(r, c)
      }
    }
  }
  return best
}

@Composable
fun AbilityBuilderPanel(
  draftAbility: CustomAbility,
  onUpdateDraft: (CustomAbility) -> Unit,
  onSaveAbility: (CustomAbility) -> Unit,
  modifier: Modifier = Modifier,
) {
  var grid by remember { mutableStateOf(buildInitialArenaGrid()) }
  var pawnCell by remember { mutableStateOf(BoardCell(6, 4)) }
  var pawnSelected by remember { mutableStateOf(false) }
  var selectingTargets by remember { mutableStateOf(false) }
  var chosenTargets by remember { mutableStateOf<List<BoardCell>>(emptyList()) }

  var equippedTool by remember { mutableStateOf(TopToolType.SKILL) }
  var inspectedClipId by remember { mutableStateOf<String?>(draftAbility.timelineClips.firstOrNull()?.id) }

  // Drag-and-drop state shared between Components Slider (top) and Timeline Track (bottom)
  var rootBounds by remember { mutableStateOf(Rect.Zero) }
  var timelineBounds by remember { mutableStateOf(Rect.Zero) }
  var dragActiveTemplate by remember { mutableStateOf<PaletteTemplate?>(null) }
  var dragWindowPos by remember { mutableStateOf(Offset.Zero) }

  var playbackSeq by remember { mutableLongStateOf(0L) }
  var activePlayback by remember { mutableStateOf<TimelineCastPlayback?>(null) }
  var playheadMs by remember { mutableIntStateOf(0) }
  var scrubPlayheadMs by remember { mutableStateOf<Int?>(null) }
  var isPlaying by remember { mutableStateOf(false) }
  var showIdentityDialog by remember { mutableStateOf(false) }

  var wardedCells by remember { mutableStateOf(setOf<BoardCell>()) }
  var frozenCells by remember { mutableStateOf(setOf<BoardCell>()) }
  var stunnedCells by remember { mutableStateOf(setOf<BoardCell>()) }

  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val latestGrid by rememberUpdatedState(grid)
  val latestPawn by rememberUpdatedState(pawnCell)
  val latestDraft by rememberUpdatedState(draftAbility)
  val latestWards by rememberUpdatedState(wardedCells)
  val latestFrozen by rememberUpdatedState(frozenCells)
  val latestStunned by rememberUpdatedState(stunnedCells)

  fun applySkillClipStep(clip: TimelineClip, pickedTargets: List<BoardCell>, isRand: Boolean) {
    val mut = latestGrid.map { it.toMutableList() }.toMutableList()
    var nextPawn = latestPawn
    val nextWards = latestWards.toMutableSet()
    val nextFrozen = latestFrozen.toMutableSet()
    val nextStunned = latestStunned.toMutableSet()
    val sk = clip.skillKind ?: return

    when (sk) {
      TimelineSkillKind.ELIMINATION -> {
        val count = clip.targetCount.coerceIn(1, 6)
        val targets =
          if (isRand) {
            AbilityTargetingRules.randomCandidateTargets(latestDraft, mut).toList().shuffled().take(count)
          } else {
            val validDirect =
              pickedTargets.filter { cell ->
                val p = mut.getOrNull(cell.row)?.getOrNull(cell.col) ?: return@filter false
                val isRoyal = p.type == PieceType.QUEEN || p.type == PieceType.KING
                !isRoyal && p.color == PieceColor.BLACK
              }
            if (validDirect.isNotEmpty()) {
              validDirect.take(count)
            } else {
              // Following skill after Teleport/Swap: target closest non-royal enemies near selected/current spot
              val anchor = pickedTargets.lastOrNull() ?: nextPawn
              AbilityTargetingRules.targetPoolForSkill(clip, mut, nextPawn, PieceColor.WHITE)
                .sortedBy { abs(it.row - anchor.row) + abs(it.col - anchor.col) }
                .take(count)
            }
          }
        for (cell in targets) {
          if (cell in nextWards) {
            nextWards.remove(cell)
          } else {
            mut[cell.row][cell.col] = null
          }
        }
      }

      TimelineSkillKind.SWAP -> {
        val target =
          if (isRand) {
            AbilityTargetingRules.targetPoolForSkill(clip, mut, nextPawn, PieceColor.WHITE).randomOrNull()
          } else {
            val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextPawn, PieceColor.WHITE)
            pickedTargets.firstOrNull { it in pool }
              ?: pickedTargets.lastOrNull()?.let { anchor ->
                pool.minByOrNull { abs(it.row - anchor.row) + abs(it.col - anchor.col) }
              }
          }
        if (target != null) {
          val pawnPiece = mut[nextPawn.row][nextPawn.col]
          val swapPiece = mut[target.row][target.col]
          mut[nextPawn.row][nextPawn.col] = swapPiece
          mut[target.row][target.col] = pawnPiece
          val pawnHadWard = nextWards.remove(nextPawn)
          val targetHadWard = nextWards.remove(target)
          if (pawnHadWard) nextWards.add(target)
          if (targetHadWard) nextWards.add(nextPawn)
          nextPawn = target
        }
      }

      TimelineSkillKind.TELEPORT -> {
        val dst =
          if (isRand) {
            AbilityTargetingRules.targetPoolForSkill(clip, mut, nextPawn, PieceColor.WHITE).randomOrNull()
          } else {
            val toward = pickedTargets.lastOrNull()
            if (toward != null) stepTowardWithRangeLimit(nextPawn, toward, mut)
            else null
          }
        if (dst != null) {
          val moving = mut[nextPawn.row][nextPawn.col]
          if (moving != null) {
            mut[nextPawn.row][nextPawn.col] = null
            mut[dst.row][dst.col] = moving
            if (nextWards.remove(nextPawn)) nextWards.add(dst)
            nextPawn = dst
          }
        }
      }

      TimelineSkillKind.DASH -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextPawn, PieceColor.WHITE)
        val dst =
          if (isRand) {
            pool.randomOrNull()
          } else {
            pickedTargets.firstOrNull { it in pool }
              ?: pickedTargets.lastOrNull()?.let { anchor ->
                pool.minByOrNull { abs(it.row - anchor.row) + abs(it.col - anchor.col) }
              }
          }
        if (dst != null) {
          val dr = Integer.signum(dst.row - nextPawn.row)
          val dc = Integer.signum(dst.col - nextPawn.col)
          val steps = maxOf(abs(dst.row - nextPawn.row), abs(dst.col - nextPawn.col))
          var landCell = nextPawn
          for (step in 1..steps) {
            val nr = nextPawn.row + dr * step
            val nc = nextPawn.col + dc * step
            if (nr !in 0..7 || nc !in 0..7) break
            val stepCell = BoardCell(nr, nc)
            val occ = mut[nr][nc]
            if (occ == null) {
              landCell = stepCell
            } else {
              val isRoyal = occ.type == PieceType.QUEEN || occ.type == PieceType.KING
              if (occ.color == PieceColor.BLACK && occ.type != PieceType.BARRICADE && !isRoyal) {
                if (stepCell in nextWards) {
                  nextWards.remove(stepCell)
                  break
                } else {
                  mut[nr][nc] = null
                  landCell = stepCell
                }
              } else {
                break
              }
            }
          }
          if (landCell != nextPawn) {
            val moving = mut[nextPawn.row][nextPawn.col]
            if (moving != null) {
              mut[nextPawn.row][nextPawn.col] = null
              mut[landCell.row][landCell.col] = moving
              if (nextWards.remove(nextPawn)) nextWards.add(landCell)
              nextPawn = landCell
            }
          }
        }
      }

      TimelineSkillKind.SHIELD -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextPawn, PieceColor.WHITE)
        val count = clip.targetCount.coerceIn(1, 3)
        val targets =
          if (isRand) {
            pool.shuffled().take(count)
          } else {
            val direct = pickedTargets.filter { it in pool }.take(count)
            if (direct.isNotEmpty()) direct else listOf(nextPawn)
          }
        nextWards.addAll(targets)
      }

      TimelineSkillKind.PULL -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextPawn, PieceColor.WHITE)
        val target =
          if (isRand) {
            pool.randomOrNull()
          } else {
            pickedTargets.firstOrNull { it in pool }
              ?: pickedTargets.lastOrNull()?.let { anchor ->
                pool.minByOrNull { abs(it.row - anchor.row) + abs(it.col - anchor.col) }
              }
          }
        if (target != null) {
          val maxPull = clip.rangeSteps.coerceIn(1, 3)
          var curT: BoardCell = target
          for (step in 1..maxPull) {
            val dr =
              if (clip.throwBack) Integer.signum(curT.row - nextPawn.row)
              else Integer.signum(nextPawn.row - curT.row)
            val dc =
              if (clip.throwBack) Integer.signum(curT.col - nextPawn.col)
              else Integer.signum(nextPawn.col - curT.col)
            val nr = curT.row + dr
            val nc = curT.col + dc
            if (nr !in 0..7 || nc !in 0..7) break
            val nextCell = BoardCell(nr, nc)
            if (nextCell == nextPawn || mut[nr][nc] != null) break
            curT = nextCell
          }
          if (curT != target) {
            val pulled = mut[target.row][target.col]
            mut[target.row][target.col] = null
            mut[curT.row][curT.col] = pulled
            if (nextWards.remove(target)) nextWards.add(curT)
            if (nextFrozen.remove(target)) nextFrozen.add(curT)
          }
        }
      }

      TimelineSkillKind.FREEZE -> {
        val pool = AbilityTargetingRules.targetPoolForSkill(clip, mut, nextPawn, PieceColor.WHITE)
        val count = clip.targetCount.coerceIn(1, 3)
        val targets =
          if (isRand) {
            pool.shuffled().take(count)
          } else {
            val direct = pickedTargets.filter { it in pool }.take(count)
            if (direct.isNotEmpty()) {
              direct
            } else {
              val anchor = pickedTargets.lastOrNull() ?: nextPawn
              pool.sortedBy { abs(it.row - anchor.row) + abs(it.col - anchor.col) }.take(count)
            }
          }
        nextFrozen.addAll(targets)
      }

      TimelineSkillKind.STUN -> {
        val pool = AbilityTargetingRules.resolveDirectionalEnemyPool(clip, mut, nextPawn, PieceColor.WHITE)
        val targets =
          when (clip.targetMode) {
            AbilityTargetMode.NEAR -> {
              if (clip.isRanger) {
                pool.toList()
              } else {
                pool.sortedBy { abs(it.row - nextPawn.row) + abs(it.col - nextPawn.col) }.take(1)
              }
            }
            AbilityTargetMode.RANDOM -> {
              pool.shuffled().take(clip.targetCount.coerceIn(1, 10))
            }
            AbilityTargetMode.TARGET -> {
              val qty = clip.targetCount.coerceIn(1, 5)
              val direct = pickedTargets.filter { it in pool }.take(qty)
              if (direct.isNotEmpty()) direct
              else {
                val anchor = pickedTargets.lastOrNull() ?: nextPawn
                pool.sortedBy { abs(it.row - anchor.row) + abs(it.col - anchor.col) }.take(qty)
              }
            }
          }
        nextStunned.addAll(targets)
      }

      else -> Unit
    }

    grid = mut.map { it.toList() }
    pawnCell = nextPawn
    wardedCells = nextWards.toSet()
    frozenCells = nextFrozen.toSet()
    stunnedCells = nextStunned.toSet()
  }

  // Timeline playback initiates each Skill clip sequentially at its exact startMs after selection!
  LaunchedEffect(activePlayback?.seq) {
    val pb = activePlayback
    if (pb != null) {
      isPlaying = true
      playheadMs = 0
      val skillClips = pb.clips.filter { it.category == TimelineCategory.SKILL }.sortedBy { it.startMs }
      val executedIds = mutableSetOf<String>()
      val startNanos = withFrameNanos { it }
      while (true) {
        val nowNanos = withFrameNanos { it }
        val elapsedMs = ((nowNanos - startNanos) / 1_000_000L).toInt()
        for (sc in skillClips) {
          if (sc.id !in executedIds && elapsedMs >= sc.startMs) {
            applySkillClipStep(sc, pb.hitCells, pb.isRandom)
            executedIds.add(sc.id)
          }
        }
        if (elapsedMs >= pb.totalMs) {
          playheadMs = pb.totalMs
          break
        }
        playheadMs = elapsedMs
      }
      // Guarantee any remaining skill clips execute if frame jumped past totalMs
      for (sc in skillClips) {
        if (sc.id !in executedIds) {
          applySkillClipStep(sc, pb.hitCells, pb.isRandom)
          executedIds.add(sc.id)
        }
      }
      isPlaying = false
      playheadMs = 0
      activePlayback = null
    }
  }

  fun resetArena() {
    grid = buildInitialArenaGrid()
    pawnCell = BoardCell(6, 4)
    pawnSelected = false
    selectingTargets = false
    chosenTargets = emptyList()
    wardedCells = emptySet()
    frozenCells = emptySet()
    stunnedCells = emptySet()
    activePlayback = null
    isPlaying = false
    playheadMs = 0
    scrubPlayheadMs = null
  }

  fun addClip(clip: TimelineClip) {
    val updated = (latestDraft.timelineClips + clip).sortedBy { it.startMs }
    onUpdateDraft(syncAbilitySummaryFlags(latestDraft.copy(timelineClips = updated)))
    inspectedClipId = clip.id
  }

  fun updateClip(updatedClip: TimelineClip) {
    val updated =
      latestDraft.timelineClips.map { if (it.id == updatedClip.id) updatedClip else it }
        .sortedBy { it.startMs }
    onUpdateDraft(syncAbilitySummaryFlags(latestDraft.copy(timelineClips = updated)))
  }

  fun removeClip(clipId: String) {
    val updated = latestDraft.timelineClips.filterNot { it.id == clipId }
    if (inspectedClipId == clipId) inspectedClipId = updated.firstOrNull()?.id
    onUpdateDraft(syncAbilitySummaryFlags(latestDraft.copy(timelineClips = updated)))
  }

  fun startTimelineCast(ab: CustomAbility, pickedTargets: List<BoardCell>) {
    val isRand = ab.condition == AbilityCondition.RANDOM || ab.isRandom
    val resolvedHits =
      if (isRand) {
        AbilityTargetingRules.randomCandidateTargets(ab, grid).toList().shuffled().take(ab.randomCount.coerceIn(1, 4))
      } else {
        pickedTargets
      }

    pawnSelected = false
    selectingTargets = false
    chosenTargets = emptyList()

    val clipsToPlay = ab.timelineClips

    playbackSeq += 1L
    activePlayback =
      TimelineCastPlayback(
        seq = playbackSeq,
        origin = pawnCell,
        hitCells = resolvedHits.ifEmpty { listOf(BoardCell(1, pawnCell.col)) },
        clips = clipsToPlay,
        totalMs = (clipsToPlay.maxOfOrNull { it.startMs + it.durationMs } ?: 750).coerceIn(550, 3000),
        isRandom = isRand,
      )
    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
  }

  fun triggerDemoCast() {
    val ab = draftAbility
    val isRand = ab.condition == AbilityCondition.RANDOM || ab.isRandom
    if (isRand) {
      startTimelineCast(ab, emptyList())
      return
    }
    val pool = AbilityTargetingRules.manualTargetPool(ab, grid, pawnCell)
    if (pool.isEmpty()) {
      startTimelineCast(ab, emptyList())
      return
    }
    selectingTargets = true
    chosenTargets = emptyList()
    pawnSelected = false
  }

  val pbNow = activePlayback
  val isShakingNow =
    pbNow != null &&
      pbNow.clips.any {
        it.category == TimelineCategory.FRAME_EFFECT &&
          playheadMs in it.startMs..(it.startMs + it.durationMs)
      }
  val shakeOffsetX = if (isShakingNow) sin(playheadMs * 0.14f) * 6f else 0f

  val timelineSpanMs = remember(draftAbility.timelineClips) {
    maxOf(1200, (draftAbility.timelineClips.maxOfOrNull { it.startMs + it.durationMs } ?: 900) + 180)
  }
  val inspectedClip = draftAbility.timelineClips.firstOrNull { it.id == inspectedClipId }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .onGloballyPositioned { rootBounds = it.boundsInWindow() },
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 12.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // 1. Compact Header Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val candidatePool =
          if (selectingTargets) AbilityTargetingRules.manualTargetPool(draftAbility, grid, pawnCell)
          else emptySet()
        val reqTargets = AbilityTargetingRules.requiredTargetCount(draftAbility, candidatePool.size)

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(10.dp))
              .clickable { showIdentityDialog = true }
              .testTag("ability_name_badge"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text =
                  if (selectingTargets) "Target (${chosenTargets.size}/$reqTargets)"
                  else draftAbility.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selectingTargets) AmberGold else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
              )
              Text(
                text = "CD ${draftAbility.cooldown}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
              )
            }
            Icon(
              Icons.Rounded.Edit,
              contentDescription = "Edit Skill",
              tint = AmberGold,
              modifier = Modifier.size(15.dp),
            )
          }
        }

        Spacer(Modifier.width(6.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
          if (selectingTargets) {
            IconButton(
              onClick = {
                selectingTargets = false
                chosenTargets = emptyList()
              },
              modifier = Modifier.size(34.dp),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = CheckCrimson)
            }
          }
          OutlinedButton(
            onClick = { resetArena() },
            modifier = Modifier.height(34.dp).testTag("arena_reset_dummies"),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Reset", modifier = Modifier.size(15.dp))
          }
          Button(
            onClick = { triggerDemoCast() },
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF1E1608)),
            modifier = Modifier.height(34.dp).testTag("arena_cast_demo"),
          ) {
            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(2.dp))
            Text("Cast", fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
          Button(
            onClick = {
              val cleanName = draftAbility.name.trim().ifEmpty { "Custom Skill" }
              onSaveAbility(syncAbilitySummaryFlags(draftAbility.copy(name = cleanName)))
            },
            modifier = Modifier.height(34.dp).testTag("ability_save_button"),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = "Save", modifier = Modifier.size(15.dp))
          }
        }
      }

      // 2. CONFIGURE (Packed, zero extra spacing, names & controls only)
      AbilityConfigurePanel(
        clip = inspectedClip,
        onUpdate = { updateClip(it) },
        onDelete = { removeClip(it) },
        onClose = { inspectedClipId = null },
      )

      // 3. COMPONENTS LIST (Normal size cards, horizontal slider, ABOVE preview chess)
      AbilityComponentsSlider(
        equippedTool = equippedTool,
        onStartDrag = { tmpl, winPos ->
          dragActiveTemplate = tmpl
          dragWindowPos = winPos
        },
        onUpdateDrag = { winPos -> dragWindowPos = winPos },
        onEndDrag = { tmpl, dropWinPos ->
          if (!timelineBounds.isEmpty && timelineBounds.contains(dropWinPos)) {
            val xFrac = ((dropWinPos.x - timelineBounds.left) / timelineBounds.width.coerceAtLeast(1f)).coerceIn(0f, 0.92f)
            val yFrac = ((dropWinPos.y - timelineBounds.top) / timelineBounds.height.coerceAtLeast(1f)).coerceIn(0f, 0.99f)
            val targetLane = (yFrac * 3f).toInt().coerceIn(0, 2)
            val snappedStart = (((xFrac * timelineSpanMs) / 20f).roundToInt() * 20).coerceAtLeast(0)
            addClip(tmpl.toClip(startMs = snappedStart, laneIndex = targetLane))
          }
          dragActiveTemplate = null
        },
        onCancelDrag = { dragActiveTemplate = null },
        onTapAdd = { tmpl ->
          val endMs = latestDraft.timelineClips.maxOfOrNull { it.startMs + it.durationMs } ?: 0
          addClip(tmpl.toClip((endMs / 20) * 20))
        },
      )

      // 4. COMPONENTS BUTTON CATEGORIES (Below Components list, Above preview chess)
      AbilityCategoryButtonsBar(
        equippedTool = equippedTool,
        onSelectTool = { equippedTool = it },
      )

      // 5. PREVIEW CHESS BOARD (Offscreen compositing layer so Invert affects board/pieces/effects only!)
      val latestSelecting by rememberUpdatedState(selectingTargets)
      val latestChosen by rememberUpdatedState(chosenTargets)
      val latestSelected by rememberUpdatedState(pawnSelected)

      val candidateSet =
        if (selectingTargets) AbilityTargetingRules.manualTargetPool(draftAbility, grid, pawnCell)
        else emptySet()

      BoxWithConstraints(
        modifier =
          Modifier
            .widthIn(max = 336.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .graphicsLayer {
              translationX = shakeOffsetX
              compositingStrategy = CompositingStrategy.Offscreen
            }
            .clip(RoundedCornerShape(12.dp))
            .border(1.5.dp, AmberGold.copy(alpha = 0.68f), RoundedCornerShape(12.dp))
            .testTag("ability_builder_arena"),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .pointerInput(Unit) {
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false)
                  val sqPx = (minOf(size.width, size.height) / 8f).coerceAtLeast(1f)
                  val r = (down.position.y / sqPx).toInt().coerceIn(0, 7)
                  val c = (down.position.x / sqPx).toInt().coerceIn(0, 7)
                  val tapped = BoardCell(r, c)
                  var longHeld = false
                  val holdJob =
                    if (tapped == latestPawn && !latestSelecting) {
                      scope.launch {
                        delay(1000L)
                        longHeld = true
                        triggerDemoCast()
                      }
                    } else null

                  while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id }
                    if (ch == null || !ch.pressed) break
                    if ((ch.position - down.position).getDistance() > 22f) holdJob?.cancel()
                  }
                  holdJob?.cancel()

                  if (!longHeld) {
                    if (latestSelecting) {
                      val pool = AbilityTargetingRules.manualTargetPool(latestDraft, latestGrid, latestPawn)
                      if (tapped in latestChosen) {
                        chosenTargets = latestChosen.filterNot { it == tapped }
                      } else if (tapped in pool) {
                        val req = AbilityTargetingRules.requiredTargetCount(latestDraft, pool.size)
                        val next = latestChosen + tapped
                        if (next.size >= req) startTimelineCast(latestDraft, next)
                        else chosenTargets = next
                      }
                    } else {
                      if (tapped == latestPawn) {
                        if (tapped !in latestFrozen) {
                          pawnSelected = !latestSelected
                        }
                      } else if (latestSelected && latestGrid[tapped.row][tapped.col] == null) {
                        val mut = latestGrid.map { it.toMutableList() }.toMutableList()
                        mut[latestPawn.row][latestPawn.col] = null
                        mut[tapped.row][tapped.col] = Piece(PieceColor.WHITE, PieceType.PAWN)
                        grid = mut.map { it.toList() }
                        if (latestPawn in latestWards) {
                          wardedCells = (latestWards - latestPawn) + tapped
                        }
                        pawnCell = tapped
                        pawnSelected = false
                      } else {
                        pawnSelected = false
                      }
                    }
                  }
                }
              },
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val cellPx = size.minDimension / 8f
            val light = Color(0xFFE6D5B8)
            val dark = Color(0xFF7D5A3C)

            for (r in 0..7) {
              for (c in 0..7) {
                val cell = BoardCell(r, c)
                val topLeft = Offset(c * cellPx, r * cellPx)
                drawRect(color = if ((r + c) % 2 == 0) light else dark, topLeft = topLeft, size = Size(cellPx, cellPx))

                if (cell == pawnCell && pawnSelected) {
                  drawRect(color = AmberGold.copy(alpha = 0.35f), topLeft = topLeft, size = Size(cellPx, cellPx))
                } else if (pawnSelected && grid[r][c] == null) {
                  drawCircle(
                    color = Color(0x551C1917),
                    radius = cellPx * 0.14f,
                    center = Offset((c + 0.5f) * cellPx, (r + 0.5f) * cellPx),
                  )
                }

                if (selectingTargets && cell in candidateSet) {
                  val chosen = cell in chosenTargets
                  drawRect(
                    color = (if (chosen) CheckCrimson else Color(0xFF22D3EE)).copy(alpha = if (chosen) 0.42f else 0.22f),
                    topLeft = topLeft,
                    size = Size(cellPx, cellPx),
                  )
                  drawRect(
                    color = if (chosen) CheckCrimson else Color(0xFF22D3EE),
                    topLeft = topLeft,
                    size = Size(cellPx, cellPx),
                    style = Stroke(width = 2.5f),
                  )
                }

                val p = grid[r][c]
                if (p != null) {
                  val inset = cellPx * 0.08f
                  translate(left = topLeft.x + inset, top = topLeft.y + inset) {
                    drawChessPiece(piece = p, boxSize = cellPx - inset * 2f)
                  }
                  if (cell in wardedCells) {
                    drawSecondLifeMarker(
                      center = Offset(topLeft.x + cellPx * 0.78f, topLeft.y + cellPx * 0.22f),
                      radius = (cellPx * 0.16f).coerceAtLeast(4.5f),
                    )
                  }
                  if (cell in frozenCells) {
                    drawRect(
                      color = Color(0xFF38BDF8).copy(alpha = 0.28f),
                      topLeft = topLeft,
                      size = Size(cellPx, cellPx),
                    )
                    drawRect(
                      color = Color(0xFF7DD3FC).copy(alpha = 0.90f),
                      topLeft = topLeft,
                      size = Size(cellPx, cellPx),
                      style = Stroke(width = 2.8f),
                    )
                  }
                  if (cell in stunnedCells) {
                    drawRect(
                      color = Color(0xFFFACC15).copy(alpha = 0.26f),
                      topLeft = topLeft,
                      size = Size(cellPx, cellPx),
                    )
                    drawRect(
                      color = Color(0xFF38BDF8).copy(alpha = 0.95f),
                      topLeft = topLeft,
                      size = Size(cellPx, cellPx),
                      style = Stroke(width = 2.8f),
                    )
                  }
                }
              }
            }

            // Live Timeline-Synced VFX Playback (auto-played on cast OR scrubbed live)
            val pb = activePlayback
            val scrubMs = scrubPlayheadMs
            val renderMs = scrubMs ?: if (isPlaying) playheadMs else -1
            val renderOrigin = pb?.origin ?: pawnCell
            val renderHits =
              pb?.hitCells
                ?: chosenTargets.ifEmpty {
                  listOf(BoardCell(1, pawnCell.col), BoardCell(1, (pawnCell.col + 1).coerceAtMost(7)))
                }
            val renderClips = pb?.clips ?: draftAbility.timelineClips
            if (renderMs >= 0) {
              val originPt = Offset((renderOrigin.col + 0.5f) * cellPx, (renderOrigin.row + 0.5f) * cellPx)
              val liveOriginPt = Offset((pawnCell.col + 0.5f) * cellPx, (pawnCell.row + 0.5f) * cellPx)
              val targetPts = renderHits.map { Offset((it.col + 0.5f) * cellPx, (it.row + 0.5f) * cellPx) }
              drawTimelineClipVfx(
                clips = renderClips,
                renderMs = renderMs,
                originPt = originPt,
                targetPts = targetPts,
                cellPx = cellPx,
                liveOriginPt = liveOriginPt,
              )
            }
          }
        }
      }

      // 6. TIMELINE (Fixed metric time, live 2D dragging & scrubbing)
      AbilityTimelineTrack(
        draftAbility = draftAbility,
        playheadMs = scrubPlayheadMs ?: playheadMs,
        isPlaying = isPlaying || scrubPlayheadMs != null,
        inspectedClipId = inspectedClipId,
        dragActiveTemplate = dragActiveTemplate,
        dragWindowPos = dragWindowPos,
        onSelectClip = { inspectedClipId = it },
        onUpdateDraft = onUpdateDraft,
        onScrubPlayhead = { ms -> scrubPlayheadMs = ms },
        onTimelineBoundsChanged = { timelineBounds = it },
      )
    }

    // Floating Drag Ghost Overlay across upper Components List -> lower Timeline Track
    val ghost = dragActiveTemplate
    if (ghost != null && !rootBounds.isEmpty) {
      val localX = (dragWindowPos.x - rootBounds.left).roundToInt() - 56
      val localY = (dragWindowPos.y - rootBounds.top).roundToInt() - 24
      Surface(
        shape = RoundedCornerShape(9.dp),
        color = AmberGold.copy(alpha = 0.94f),
        shadowElevation = 8.dp,
        modifier =
          Modifier
            .zIndex(50f)
            .offset { IntOffset(localX, localY) },
      ) {
        Text(
          text = ghost.label,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF1E1608),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
      }
    }
  }

  if (showIdentityDialog) {
    AlertDialog(
      onDismissRequest = { showIdentityDialog = false },
      title = { Text("Skill Identity", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = draftAbility.name,
            onValueChange = { onUpdateDraft(draftAbility.copy(name = it)) },
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("ability_name_input"),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Cooldown", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              OutlinedButton(onClick = { onUpdateDraft(draftAbility.copy(cooldown = (draftAbility.cooldown - 1).coerceAtLeast(0))) }) {
                Text("-")
              }
              Text("${draftAbility.cooldown}", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
              OutlinedButton(onClick = { onUpdateDraft(draftAbility.copy(cooldown = (draftAbility.cooldown + 1).coerceAtMost(8))) }) {
                Text("+")
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showIdentityDialog = false }) {
          Text("Done", color = AmberGold, fontWeight = FontWeight.Bold)
        }
      },
    )
  }
}
