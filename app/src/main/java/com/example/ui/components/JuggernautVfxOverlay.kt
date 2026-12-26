package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.chess.BoardCell
import com.example.chess.DamnedVfxEvent
import com.example.chess.DominionVfxEvent
import com.example.chess.EaterVfxEvent
import com.example.chess.EffortTickVfxEvent
import com.example.chess.IllusionTriggeredVfxEvent
import com.example.chess.IllusionaryBeamVfxEvent
import com.example.chess.JuggernautDodgeVfxEvent
import com.example.chess.JuggernautEngine
import com.example.chess.JuggernautHitVfxEvent
import com.example.chess.MultiSnapshot
import com.example.chess.OrbDisconnectVfxEvent
import com.example.chess.PierceVfxEvent
import com.example.chess.ScourgeRecoilVfxEvent
import com.example.chess.UnstableOrbVfxEvent
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

/**
 * Full-board VFX overlay for Juggernaut Boss Mode (Phase 1 & Phase 2 Apotheosis):
 * - Unstable Orb: continuous handoff with zero blink between launch & persistent 5x5 containment tendrils
 * - Eater: dark crimson orb expands within range 2, devours enemies into void tendrils & leaves 3s Withered tiles
 * - Illusionary Beam: rotating prismatic sigil, fast annihilation Rainbow 3x3 beam & temporary hint outline
 * - Phase 2 Apotheosis: massive faceted rainbow crystal wings + bold rainbow "Apotheosis" label (no flash frame)
 * - Damned: center row-split chasm + 2–5 staggered crimson snipes with black-and-red Impact Frame
 * - Effort: live 2s crackling beam held & dragged across the board with pulse rings on hit pieces
 */
@Composable
fun JuggernautVfxOverlay(
  snapshot: MultiSnapshot,
  boardFlipped: Boolean,
  activeEffortTipNorm: Offset? = null,
  modifier: Modifier = Modifier,
) {
  val orbProgress = remember { Animatable(1f) }
  val disconnectProgress = remember { Animatable(1f) }
  val eaterProgress = remember { Animatable(1f) }
  val recoilProgress = remember { Animatable(1f) }
  val beamProgress = remember { Animatable(1f) }
  val illusionFlashProgress = remember { Animatable(1f) }
  val hitProgress = remember { Animatable(1f) }
  val illusionProgress = remember { Animatable(1f) }
  val damnedProgress = remember { Animatable(1f) }
  val dominionProgress = remember { Animatable(1f) }
  val effortTickProgress = remember { Animatable(1f) }
  val dodgeProgress = remember { Animatable(1f) }
  val pierceProgress = remember { Animatable(1f) }
  val apotheosisTitleProgress = remember { Animatable(1f) }

  val orbEvent: UnstableOrbVfxEvent? = snapshot.lastUnstableOrbVfx
  val disconnectEvent: OrbDisconnectVfxEvent? = snapshot.lastOrbDisconnectVfx
  val eaterEvent: EaterVfxEvent? = snapshot.lastEaterVfx
  val recoilEvent: ScourgeRecoilVfxEvent? = snapshot.lastScourgeRecoilVfx
  val beamEvent: IllusionaryBeamVfxEvent? = snapshot.lastIllusionaryBeamVfx
  val hitEvent: JuggernautHitVfxEvent? = snapshot.lastJuggernautHitVfx
  val illusionEvent: IllusionTriggeredVfxEvent? = snapshot.lastIllusionTriggeredVfx
  val damnedEvent: DamnedVfxEvent? = snapshot.lastDamnedVfx
  val dominionEvent: DominionVfxEvent? = snapshot.lastDominionVfx
  val effortEvent: EffortTickVfxEvent? = snapshot.lastEffortTickVfx
  val dodgeEvent: JuggernautDodgeVfxEvent? = snapshot.lastJuggernautDodgeVfx
  val pierceEvent: PierceVfxEvent? = snapshot.lastPierceVfx

  val hasPersistentTethers = snapshot.activeOrbCell != null && snapshot.orbTetheredCells.isNotEmpty()
  val hasScourgeFire = snapshot.scourgeFireTurns.isNotEmpty()
  val hasWithered = snapshot.witheredUntilMs.isNotEmpty()
  val isApotheosis = snapshot.juggernautPhase >= 2
  val isFallenPhase = snapshot.juggernautPhase >= 3

  var clockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(hasWithered) {
    while (hasWithered) {
      clockMs = System.currentTimeMillis()
      delay(60L)
    }
  }

  val ambientTransition = rememberInfiniteTransition(label = "juggernaut_ambient")
  val ambientPhase by ambientTransition.animateFloat(
    initialValue = 0f,
    targetValue = (2.0 * PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(durationMillis = 1200, easing = LinearEasing), RepeatMode.Restart),
    label = "juggernaut_phase",
  )

  LaunchedEffect(orbEvent?.id) {
    if (orbEvent != null) {
      orbProgress.snapTo(0f)
      orbProgress.animateTo(1f, tween(durationMillis = 820, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(disconnectEvent?.id) {
    if (disconnectEvent != null) {
      disconnectProgress.snapTo(0f)
      disconnectProgress.animateTo(1f, tween(durationMillis = 500, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(eaterEvent?.id) {
    if (eaterEvent != null) {
      eaterProgress.snapTo(0f)
      eaterProgress.animateTo(1f, tween(durationMillis = 820, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(recoilEvent?.id) {
    if (recoilEvent != null) {
      recoilProgress.snapTo(0f)
      recoilProgress.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(beamEvent?.id) {
    if (beamEvent != null) {
      beamProgress.snapTo(0f)
      illusionFlashProgress.snapTo(0f)
      beamProgress.animateTo(1f, tween(durationMillis = 360, easing = FastOutLinearInEasing))
      illusionFlashProgress.animateTo(1f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(hitEvent?.id) {
    if (hitEvent != null) {
      hitProgress.snapTo(0f)
      hitProgress.animateTo(1f, tween(durationMillis = 460, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(illusionEvent?.id) {
    if (illusionEvent != null) {
      illusionProgress.snapTo(0f)
      illusionProgress.animateTo(1f, tween(durationMillis = 660, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(damnedEvent?.id) {
    if (damnedEvent != null) {
      damnedProgress.snapTo(0f)
      damnedProgress.animateTo(1f, tween(durationMillis = 1280, easing = LinearEasing))
    }
  }
  LaunchedEffect(dominionEvent?.id) {
    if (dominionEvent != null) {
      dominionProgress.snapTo(0f)
      dominionProgress.animateTo(1f, tween(durationMillis = 1320, easing = LinearEasing))
    }
  }
  LaunchedEffect(effortEvent?.id) {
    if (effortEvent != null) {
      effortTickProgress.snapTo(0f)
      effortTickProgress.animateTo(1f, tween(durationMillis = 460, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(dodgeEvent?.id) {
    if (dodgeEvent != null) {
      dodgeProgress.snapTo(0f)
      dodgeProgress.animateTo(1f, tween(durationMillis = 540, easing = FastOutSlowInEasing))
    }
  }
  LaunchedEffect(pierceEvent?.id) {
    if (pierceEvent != null) {
      pierceProgress.snapTo(0f)
      pierceProgress.animateTo(1f, tween(durationMillis = 580, easing = LinearEasing))
    }
  }
  LaunchedEffect(snapshot.juggernautPhase) {
    if (snapshot.juggernautPhase >= 2) {
      apotheosisTitleProgress.snapTo(0f)
      apotheosisTitleProgress.animateTo(1f, tween(durationMillis = 3200, easing = LinearEasing))
    } else {
      apotheosisTitleProgress.snapTo(1f)
    }
  }

  val anyActive =
    isApotheosis ||
      hasPersistentTethers ||
      hasScourgeFire ||
      hasWithered ||
      activeEffortTipNorm != null ||
      orbProgress.value < 1f ||
      disconnectProgress.value < 1f ||
      eaterProgress.value < 1f ||
      recoilProgress.value < 1f ||
      beamProgress.value < 1f ||
      illusionFlashProgress.value < 1f ||
      hitProgress.value < 1f ||
      illusionProgress.value < 1f ||
      damnedProgress.value < 1f ||
      dominionProgress.value < 1f ||
      effortTickProgress.value < 1f ||
      dodgeProgress.value < 1f ||
      pierceProgress.value < 1f ||
      apotheosisTitleProgress.value < 1f

  if (!anyActive) return

  val textMeasurer = rememberTextMeasurer()

  Canvas(modifier = modifier.fillMaxSize()) {
    val rows = snapshot.gridSizeRows.coerceAtLeast(1)
    val cols = snapshot.gridCols.coerceAtLeast(1)
    val cellW = size.width / cols
    val cellH = size.height / rows

    fun centerOf(cell: BoardCell): Offset {
      val vr = if (boardFlipped) (rows - 1 - cell.row) else cell.row
      val vc = if (boardFlipped) (cols - 1 - cell.col) else cell.col
      return Offset((vc + 0.5f) * cellW, (vr + 0.5f) * cellH)
    }

    val phase = ambientPhase
    val nowMs = clockMs

    // 0A. Persistent 3-second Withered dark cracked void tiles (from Eater)
    if (hasWithered) {
      snapshot.witheredUntilMs.forEach { (cell, untilMs) ->
        val remMs = (untilMs - nowMs).coerceAtLeast(0L)
        if (remMs > 0L) {
          val frac = (remMs.toFloat() / JuggernautEngine.WITHERED_DURATION_MS.toFloat()).coerceIn(0f, 1f)
          drawWitheredVoidTile(
            center = centerOf(cell),
            cellW = cellW,
            cellH = cellH,
            phase = phase + cell.row * 1.1f + cell.col * 1.7f,
            remainingFrac = frac,
            seed = cell.row * 53 + cell.col * 97,
          )
        }
      }
    }

    // 0B. Legacy Scourge fire tiles if present
    if (hasScourgeFire) {
      snapshot.scourgeFireTurns.forEach { (cell, turns) ->
        val c = centerOf(cell)
        val intensity = (turns / 4f).coerceIn(0.48f, 1f)
        val tileSeed = cell.row * 97 + cell.col * 173 + 7
        drawIrregularScourgeTile(
          center = c,
          cellW = cellW,
          cellH = cellH,
          phase = phase + cell.row * 1.37f + cell.col * 2.13f,
          intensity = intensity,
          seed = tileSeed,
        )
      }
    }

    // 0.5 Persistent Unstable Orb 5x5 electromagnetic containment field + core + live tendrils
    val liveOrb = snapshot.activeOrbCell
    if (liveOrb != null && snapshot.orbTetheredCells.isNotEmpty() && orbProgress.value >= 1f) {
      val orbPt = centerOf(liveOrb)
      drawOrbContainmentPerimeter(
        orbCell = liveOrb,
        rows = rows,
        cols = cols,
        cellW = cellW,
        cellH = cellH,
        boardFlipped = boardFlipped,
        phase = phase,
        alpha = 0.88f,
      )
      drawEnergyOrbCore(
        center = orbPt,
        cellW = cellW,
        phase = phase,
        alpha = 0.98f,
        tetherCount = snapshot.orbTetheredCells.size,
      )
      snapshot.orbTetheredCells.forEachIndexed { idx, tCell ->
        val dst = centerOf(tCell)
        val stunLeft = (snapshot.cellMeta[tCell]?.stunTurns ?: 1).coerceIn(1, 6)
        val powerScale = 0.58f + (stunLeft / 6f) * 0.62f
        val unstableFlicker = if (stunLeft <= 1) (0.5f + 0.5f * sin(phase * 14f + idx)).coerceIn(0.35f, 1f) else 1f
        drawLightningTendril(
          start = orbPt,
          end = dst,
          cellW = cellW * powerScale,
          phase = phase + idx * 1.9f,
          alpha = 0.96f * unstableFlicker,
          seed = idx + tCell.row * 7 + tCell.col * 13,
          highPower = stunLeft >= 4,
        )
        val haloColor = if (stunLeft >= 4) Color(0xFFA78BFA) else Color(0xFF38BDF8)
        drawCircle(
          color = haloColor.copy(alpha = 0.82f * unstableFlicker),
          radius = cellW * (0.31f + (stunLeft * 0.015f) + sin(phase * 3.5f + idx) * 0.035f),
          center = dst,
          style = Stroke(width = 2.0f + stunLeft * 0.36f),
        )
        for (sp in 0..1) {
          val sAng = phase * (2.6f + sp) + idx * 1.7f + sp * PI.toFloat()
          val sr = cellW * 0.38f
          drawCircle(
            color = Color(0xFFFDE047).copy(alpha = 0.85f * unstableFlicker),
            radius = cellW * 0.038f,
            center = Offset(dst.x + cos(sAng) * sr, dst.y + sin(sAng) * sr),
          )
        }
      }
    }

    // 1. Unstable Orb launch animation (fixed seamless handoff: no fade-out blink before persistent orb starts!)
    val op = orbProgress.value
    if (orbEvent != null && op < 1f) {
      val start = centerOf(orbEvent.fromCell)
      val dest = centerOf(orbEvent.orbCell)
      val travelFrac = (op / 0.30f).coerceIn(0f, 1f)
      val orbPos = Offset(start.x + (dest.x - start.x) * travelFrac, start.y + (dest.y - start.y) * travelFrac)
      val keepContinuous = hasPersistentTethers && snapshot.activeOrbCell == orbEvent.orbCell
      val fade = if (keepContinuous || op < 0.78f) 1f else ((1f - op) / 0.22f).coerceIn(0f, 1f)

      if (travelFrac < 1f) {
        drawLine(
          color = Color(0xFF0EA5E9).copy(alpha = 0.72f),
          start = start,
          end = orbPos,
          strokeWidth = cellW * 0.34f * (1f - travelFrac * 0.25f),
          cap = StrokeCap.Round,
        )
        drawLine(
          color = Color(0xFFA78BFA).copy(alpha = 0.62f),
          start = start,
          end = orbPos,
          strokeWidth = cellW * 0.18f,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = Color.White.copy(alpha = 0.96f),
          start = start,
          end = orbPos,
          strokeWidth = cellW * 0.085f,
          cap = StrokeCap.Round,
        )
      }

      if (op >= 0.26f) {
        val fieldAlpha = (((op - 0.26f) / 0.3f).coerceIn(0f, 1f)) * fade
        drawOrbContainmentPerimeter(
          orbCell = orbEvent.orbCell,
          rows = rows,
          cols = cols,
          cellW = cellW,
          cellH = cellH,
          boardFlipped = boardFlipped,
          phase = phase + op * 6f,
          alpha = fieldAlpha,
        )
      }

      drawEnergyOrbCore(
        center = orbPos,
        cellW = cellW * (0.94f + if (travelFrac >= 1f) 0.12f * sin(op * 24f) else 0f),
        phase = phase + op * 8f,
        alpha = fade,
        tetherCount = orbEvent.zappedCells.size,
      )

      if (op >= 0.28f) {
        val strikeT = ((op - 0.28f) / 0.72f).coerceIn(0f, 1f)
        val shockRadius = cellW * (0.35f + strikeT * 2.28f)
        drawCircle(
          color = Color(0xFF22D3EE).copy(alpha = (1f - strikeT) * 0.76f),
          radius = shockRadius,
          center = dest,
          style = Stroke(width = cellW * 0.15f * (1f - strikeT) + 1.8f),
        )
        drawCircle(
          color = Color(0xFFA78BFA).copy(alpha = (1f - strikeT) * 0.54f),
          radius = shockRadius * 0.76f,
          center = dest,
          style = Stroke(width = 3.5f),
        )

        orbEvent.zappedCells.forEachIndexed { idx, target ->
          val end = centerOf(target)
          val tendrilReach = (strikeT * 3.1f).coerceIn(0f, 1f)
          val curEnd = Offset(dest.x + (end.x - dest.x) * tendrilReach, dest.y + (end.y - dest.y) * tendrilReach)
          val stunLvl = (orbEvent.stunTurnsByCell[target] ?: snapshot.cellMeta[target]?.stunTurns ?: 2).coerceIn(2, 6)
          val powerScale = 0.64f + (stunLvl / 6f) * 0.58f
          drawLightningTendril(
            start = dest,
            end = curEnd,
            cellW = cellW * powerScale,
            phase = phase + idx * 1.7f + strikeT * 14f,
            alpha = fade,
            seed = idx + target.row * 5,
            highPower = stunLvl >= 4,
          )
          if (tendrilReach >= 0.9f) {
            drawCircle(
              color = (if (stunLvl >= 4) Color(0xFFE879F9) else Color(0xFFFDE047)).copy(alpha = fade * 0.94f),
              radius = cellW * (0.28f + (1f - strikeT) * 0.18f),
              center = end,
              style = Stroke(width = 3.6f),
            )
          }
        }
      }
    }

    // 1.5 Lightning Tendril Disconnect snap VFX
    val dp = disconnectProgress.value
    if (disconnectEvent != null && dp < 1f) {
      val orbPt = centerOf(disconnectEvent.orbCell)
      val fromPt = centerOf(disconnectEvent.toCell)
      val mid = Offset((orbPt.x + fromPt.x) * 0.5f, (orbPt.y + fromPt.y) * 0.5f)
      val fade = (1f - dp).coerceIn(0f, 1f)
      val retractA = Offset(mid.x + (orbPt.x - mid.x) * (0.12f + dp * 0.88f), mid.y + (orbPt.y - mid.y) * (0.12f + dp * 0.88f))
      val retractB = Offset(mid.x + (fromPt.x - mid.x) * (0.12f + dp * 0.88f), mid.y + (fromPt.y - mid.y) * (0.12f + dp * 0.88f))
      drawLightningTendril(orbPt, retractA, cellW * 0.9f, phase + dp * 18f, alpha = fade, seed = 41, highPower = false)
      drawLightningTendril(fromPt, retractB, cellW * 0.9f, phase + dp * 21f, alpha = fade, seed = 53, highPower = true)
      for (i in 0 until 12) {
        val ang = i * (PI / 6.0) + dp * 1.8
        val r = cellW * (0.08f + dp * 0.68f)
        drawCircle(
          color = (if (i % 2 == 0) Color(0xFF7DD3FC) else Color(0xFFFDE047)).copy(alpha = fade),
          radius = (cellW * 0.068f * fade).coerceAtLeast(1.5f),
          center = Offset(mid.x + (cos(ang) * r).toFloat(), mid.y + (sin(ang) * r).toFloat()),
        )
      }
      drawCircle(
        color = Color.White.copy(alpha = fade * 0.92f),
        radius = cellW * (0.14f + dp * 0.42f),
        center = mid,
        style = Stroke(width = 3.4f * fade + 1f),
      )
    }

    // 2. Eater — crimson blood-red orb thrown to target, expands within range 2, blackens & devours touched cells
    val ep = eaterProgress.value
    if (eaterEvent != null && ep < 1f) {
      val start = centerOf(eaterEvent.fromCell)
      val dest = centerOf(eaterEvent.orbCell)
      val travelT = (ep / 0.28f).coerceIn(0f, 1f)
      val orbPos = Offset(start.x + (dest.x - start.x) * travelT, start.y + (dest.y - start.y) * travelT)
      val fade = if (ep < 0.72f) 1f else ((1f - ep) / 0.28f).coerceIn(0f, 1f)

      if (travelT < 1f) {
        drawLine(
          color = Color(0xFF7F1D1D).copy(alpha = 0.85f),
          start = start,
          end = orbPos,
          strokeWidth = cellW * 0.36f,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = Color(0xFFEF4444).copy(alpha = 0.92f),
          start = start,
          end = orbPos,
          strokeWidth = cellW * 0.16f,
          cap = StrokeCap.Round,
        )
      }

      val orbRadius =
        if (ep < 0.28f) cellW * 0.56f
        else cellW * (0.56f + ((ep - 0.28f) / 0.72f) * 2.15f)

      // Expanding crimson devour aura with obsidian blackening center
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            Color.Black.copy(alpha = fade * 0.92f),
            Color(0xFF450A0A).copy(alpha = fade * 0.86f),
            Color(0xFFDC2626).copy(alpha = fade * 0.78f),
            Color(0xFFFF1744).copy(alpha = fade * 0.42f),
            Color.Transparent,
          ),
          center = orbPos,
          radius = orbRadius * 1.18f,
        ),
        radius = orbRadius * 1.18f,
        center = orbPos,
      )
      drawCircle(
        color = Color(0xFFFF1744).copy(alpha = fade * 0.92f),
        radius = orbRadius,
        center = orbPos,
        style = Stroke(width = 4.2f * fade + 1.4f),
      )

      // Blackening tendrils & devoured cell implosions
      if (ep >= 0.28f) {
        val devourT = ((ep - 0.28f) / 0.72f).coerceIn(0f, 1f)
        eaterEvent.devouredCells.forEachIndexed { idx, dc ->
          val dPt = centerOf(dc)
          drawLine(
            color = Color.Black.copy(alpha = fade * 0.92f),
            start = dest,
            end = dPt,
            strokeWidth = cellW * 0.16f * fade,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = Color(0xFFEF4444).copy(alpha = fade * 0.84f),
            start = dest,
            end = dPt,
            strokeWidth = cellW * 0.055f * fade,
            cap = StrokeCap.Round,
          )
          val implR = cellW * (0.52f * (1f - devourT * 0.65f))
          drawCircle(
            color = Color.Black.copy(alpha = fade * 0.90f),
            radius = implR,
            center = dPt,
          )
          drawCircle(
            color = Color(0xFFDC2626).copy(alpha = fade * 0.94f),
            radius = cellW * (0.28f + devourT * 0.34f),
            center = dPt,
            style = Stroke(width = 3.2f * fade + 1f),
          )
        }
      }
    }

    // 2.5 Scourge Fire Recoil eruption (legacy compatibility)
    val rp = recoilProgress.value
    if (recoilEvent != null && rp < 1f) {
      val firePt = centerOf(recoilEvent.fireCell)
      val bouncePt = centerOf(recoilEvent.bouncedToCell)
      val fade = (1f - rp).coerceIn(0f, 1f)
      drawCircle(
        color = Color(0xFFF97316).copy(alpha = fade * 0.72f),
        radius = cellW * (0.24f + rp * 0.80f),
        center = firePt,
        style = Stroke(width = 5f * fade + 1.2f),
      )
      drawLine(
        color = Color(0xFFFEF08A).copy(alpha = fade * 0.9f),
        start = firePt,
        end = Offset(firePt.x + (bouncePt.x - firePt.x) * rp, firePt.y + (bouncePt.y - firePt.y) * rp),
        strokeWidth = cellW * 0.14f * fade + 2f,
        cap = StrokeCap.Round,
      )
    }

    // 3. Illusionary Beam
    val bp = beamProgress.value
    val rainbow =
      listOf(
        Color(0xFFFF1744),
        Color(0xFFFF9100),
        Color(0xFFFFEA00),
        Color(0xFF00E676),
        Color(0xFF00E5FF),
        Color(0xFF651FFF),
        Color(0xFFFF4081),
      )
    if (beamEvent != null && bp < 1f) {
      val fade = if (bp < 0.52f) 1f else ((1f - bp) / 0.48f).coerceIn(0f, 1f)
      val from = centerOf(beamEvent.fromCell)
      val through = centerOf(beamEvent.targetCell)
      val dx = through.x - from.x
      val dy = through.y - from.y
      val len = hypot(dx, dy).coerceAtLeast(1f)
      val ux = dx / len
      val uy = dy / len
      val nx = -uy
      val ny = ux
      val beamReach = hypot(size.width, size.height) * (0.68f + (bp * 3.1f).coerceAtMost(1f) * 1.15f)
      val end = Offset(from.x + ux * beamReach, from.y + uy * beamReach)

      if (bp < 0.26f) {
        val flashAlpha = (1f - bp / 0.26f) * 0.30f
        drawRect(color = Color.White.copy(alpha = flashAlpha), size = size)
      }

      val sigilR = cellW * (0.95f + bp * 0.5f)
      val sigilPath = Path().apply {
        for (k in 0 until 8) {
          val a = k * (PI / 4.0) + bp * 4.5
          val px = from.x + (cos(a) * sigilR).toFloat()
          val py = from.y + (sin(a) * sigilR).toFloat()
          if (k == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
      }
      drawPath(
        path = sigilPath,
        color = rainbow[(bp * 16).toInt() % rainbow.size].copy(alpha = fade * 0.92f),
        style = Stroke(width = 3.8f),
      )

      val totalWidth = cellW * (3.72f + sin(bp * 56f) * 0.38f)
      rainbow.forEachIndexed { idx, color ->
        val t = (idx.toFloat() / (rainbow.size - 1)) - 0.5f
        val offX = nx * t * totalWidth
        val offY = ny * t * totalWidth
        drawLine(
          color = color.copy(alpha = fade * 0.90f),
          start = Offset(from.x + offX, from.y + offY),
          end = Offset(end.x + offX, end.y + offY),
          strokeWidth = totalWidth / rainbow.size * 1.58f,
          cap = StrokeCap.Butt,
        )
      }

      for (ringIdx in 0..2) {
        val ringF = ((bp * 1.6f + ringIdx * 0.28f) % 1f)
        val rCenter = Offset(from.x + (end.x - from.x) * ringF * 0.55f, from.y + (end.y - from.y) * ringF * 0.55f)
        val halfSpan = totalWidth * 0.58f
        drawLine(
          color = Color.White.copy(alpha = fade * (1f - ringF) * 0.95f),
          start = Offset(rCenter.x - nx * halfSpan, rCenter.y - ny * halfSpan),
          end = Offset(rCenter.x + nx * halfSpan, rCenter.y + ny * halfSpan),
          strokeWidth = cellW * 0.14f,
          cap = StrokeCap.Round,
        )
      }

      for (arcIdx in 0..5) {
        val side = if (arcIdx % 2 == 0) 1f else -1f
        val arcPath =
          Path().apply {
            val steps = 11
            for (s in 0..steps) {
              val f = s.toFloat() / steps
              val jag =
                if (s == 0 || s == steps) 0f
                else sin(s * 4.5f + bp * 64f + arcIdx * 1.7f) * cellW * (1.08f + (arcIdx % 3) * 0.34f) * side
              val px = from.x + (end.x - from.x) * f + nx * jag
              val py = from.y + (end.y - from.y) * f + ny * jag
              if (s == 0) moveTo(px, py) else lineTo(px, py)
            }
          }
        drawPath(
          path = arcPath,
          color = rainbow[(arcIdx * 2 + (bp * 18).toInt()) % rainbow.size].copy(alpha = fade),
          style = Stroke(width = cellW * 0.17f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
        )
        drawPath(
          path = arcPath,
          color = Color.White.copy(alpha = fade),
          style = Stroke(width = cellW * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
        )
      }

      drawLine(color = Color.White.copy(alpha = fade), start = from, end = end, strokeWidth = cellW * 0.66f, cap = StrokeCap.Round)
      drawCircle(
        brush = Brush.radialGradient(
          listOf(Color.White.copy(alpha = fade), Color(0xFFFF4081).copy(alpha = fade * 0.74f), Color(0xFF00E5FF).copy(alpha = fade * 0.38f), Color.Transparent),
          center = from,
          radius = cellW * 1.95f,
        ),
        radius = cellW * 1.95f,
        center = from,
      )

      beamEvent.killedCells.forEachIndexed { idx, kc ->
        val kpt = centerOf(kc)
        drawCircle(color = Color.White.copy(alpha = fade * 0.88f), radius = cellW * (0.36f + bp * 0.92f), center = kpt)
        drawCircle(
          color = rainbow[(idx * 2 + (bp * 10).toInt()) % rainbow.size].copy(alpha = fade * 0.90f),
          radius = cellW * (0.44f + bp * 1.15f),
          center = kpt,
          style = Stroke(width = 6.5f * fade + 1.5f),
        )
        for (s in 0 until 8) {
          val ang = s * (PI / 4.0) + idx * 0.6 + bp * 4.0
          val sr = cellW * (0.18f + bp * 0.95f)
          drawLine(
            color = Color.White.copy(alpha = fade),
            start = kpt,
            end = Offset(kpt.x + (cos(ang) * sr).toFloat(), kpt.y + (sin(ang) * sr).toFloat()),
            strokeWidth = 4.8f * fade + 1f,
            cap = StrokeCap.Round,
          )
        }
      }
    }

    val ifp = illusionFlashProgress.value
    if (beamEvent != null && (bp < 1f || ifp < 1f)) {
      val flashAlpha = if (bp < 1f) 1f else (1f - ifp).coerceIn(0f, 1f)
      val illList = beamEvent.illusionCells.ifEmpty { listOfNotNull(beamEvent.illusionCell) }
      illList.forEachIndexed { idx, illCell ->
        val pt = centerOf(illCell)
        val c1 = rainbow[(idx * 2 + (ifp * 12).toInt()) % rainbow.size]
        val c2 = rainbow[(idx * 2 + 3 + (ifp * 12).toInt()) % rainbow.size]
        val tl = Offset(pt.x - cellW * 0.5f, pt.y - cellH * 0.5f)
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(c1.copy(alpha = flashAlpha * 0.44f), c2.copy(alpha = flashAlpha * 0.44f)),
            start = tl,
            end = Offset(pt.x + cellW * 0.5f, pt.y + cellH * 0.5f),
          ),
          topLeft = tl,
          size = Size(cellW, cellH),
        )
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(c1.copy(alpha = flashAlpha), c2.copy(alpha = flashAlpha), rainbow[(idx + 5) % rainbow.size].copy(alpha = flashAlpha)),
            start = tl,
            end = Offset(pt.x + cellW * 0.5f, pt.y + cellH * 0.5f),
          ),
          topLeft = tl,
          size = Size(cellW, cellH),
          style = Stroke(width = 4.6f),
        )
        drawCircle(
          color = lerp(c1, Color.White, 0.35f).copy(alpha = flashAlpha),
          radius = cellW * (0.34f + ifp * 0.24f),
          center = pt,
          style = Stroke(width = 3.8f),
        )
      }
    }

    // 4. Phase 2 Apotheosis: Damned (board-halving divide across Left/Right 4x8 half + 3–6 staggered Demon Snipes with BLACK & RED Impact Frame)
    val dmp = damnedProgress.value
    if (damnedEvent != null && dmp < 1f) {
      val from = centerOf(damnedEvent.bossCell)
      val fadeSplit = (1f - (dmp / 0.62f).coerceIn(0f, 1f))
      if (fadeSplit > 0.01f && damnedEvent.halvedCols.isNotEmpty()) {
        val minC = damnedEvent.halvedCols.minOrNull() ?: 0
        val maxC = damnedEvent.halvedCols.maxOrNull() ?: 3
        val dispMinC = if (boardFlipped) (cols - 1 - maxC) else minC
        val dispMaxC = if (boardFlipped) (cols - 1 - minC) else maxC
        val halfX0 = dispMinC * cellW
        val halfW = (dispMaxC - dispMinC + 1) * cellW
        val cleaveProgress = (dmp / 0.18f).coerceIn(0f, 1f)

        // Deep obsidian-crimson abyss across the halved 4x8 half of the chessboard
        drawRect(
          brush = Brush.horizontalGradient(
            colors = listOf(
              Color(0xFF090305).copy(alpha = fadeSplit * 0.78f),
              Color(0xFF450A0A).copy(alpha = fadeSplit * 0.84f),
              Color(0xFF991B1B).copy(alpha = fadeSplit * 0.76f),
            ),
            startX = halfX0,
            endX = halfX0 + halfW,
          ),
          topLeft = Offset(halfX0, 0f),
          size = Size(halfW, size.height),
        )
        // Crimson border framing the halved 4x8 zone
        drawRect(
          color = Color(0xFFFF1744).copy(alpha = fadeSplit * 0.90f),
          topLeft = Offset(halfX0, 0f),
          size = Size(halfW, size.height),
          style = Stroke(width = 4.2f),
        )

        // Shatter fissure lines across the divided half
        for (i in 0 until 7) {
          val fy = size.height * ((i + 0.5f) / 7f)
          val zig = Path().apply {
            moveTo(halfX0, fy)
            lineTo(halfX0 + halfW * 0.35f, fy + (if (i % 2 == 0) -cellH * 0.28f else cellH * 0.28f))
            lineTo(halfX0 + halfW * 0.72f, fy + (if (i % 2 == 0) cellH * 0.22f else -cellH * 0.22f))
            lineTo(halfX0 + halfW, fy)
          }
          drawPath(zig, Color.Black.copy(alpha = fadeSplit * 0.85f), style = Stroke(width = 4.0f))
          drawPath(zig, Color(0xFFEF4444).copy(alpha = fadeSplit * 0.82f), style = Stroke(width = 1.8f))
        }

        // Massive vertical center chasm dividing the chessboard in half!
        val seamX = size.width * 0.5f
        val chasmPath = Path().apply {
          val segs = 16
          for (s in 0..segs) {
            val t = s.toFloat() / segs
            val jag = if (s == 0 || s == segs) 0f else sin(s * 2.9f + dmp * 8f) * cellW * 0.16f
            val px = seamX + jag
            val py = size.height * t * cleaveProgress
            if (s == 0) moveTo(px, py) else lineTo(px, py)
          }
        }
        drawPath(
          path = chasmPath,
          color = Color.Black.copy(alpha = fadeSplit),
          style = Stroke(width = cellW * 0.38f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
        )
        drawPath(
          path = chasmPath,
          color = Color(0xFFFF1744).copy(alpha = fadeSplit),
          style = Stroke(width = cellW * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Miter),
        )
      } else if (fadeSplit > 0.01f && damnedEvent.splitRows.isNotEmpty()) {
        val topRow = damnedEvent.splitRows.minOrNull() ?: 3
        val botRow = damnedEvent.splitRows.maxOrNull() ?: 4
        val y0 = topRow * cellH
        val bandH = (botRow - topRow + 1) * cellH
        drawRect(
          brush = Brush.verticalGradient(
            listOf(Color(0xFF450A0A).copy(alpha = fadeSplit * 0.72f), Color(0xFFDC2626).copy(alpha = fadeSplit * 0.85f), Color(0xFF450A0A).copy(alpha = fadeSplit * 0.72f)),
            startY = y0,
            endY = y0 + bandH,
          ),
          topLeft = Offset(0f, y0),
          size = Size(size.width, bandH),
        )
      }

      // Check staggered Demon Snipes for Black & Red Impact Frame + Crimson Snipe Beams
      val strikeWindow = 0.24f
      val impactWindow = 0.075f
      var impactColorBurst = false
      var activeImpactCenter = from
      for (strike in damnedEvent.strikes) {
        val local = ((dmp - strike.delayFraction) / impactWindow)
        if (local in 0f..1f) {
          impactColorBurst = true
          activeImpactCenter = centerOf(strike.targetCell)
          break
        }
      }
      if (impactColorBurst) {
        drawRect(color = Color.Black.copy(alpha = 0.80f), size = size)
        // Sharp crimson impact speedlines radiating from the Demon Snipe point
        for (i in 0 until 14) {
          val ang = i * (2.0 * PI / 14.0) + dmp * 12.0
          val inner = cellW * 0.55f
          val outer = hypot(size.width, size.height)
          drawLine(
            color = if (i % 2 == 0) Color(0xFFDC2626) else Color(0xFF7F1D1D),
            start = Offset(activeImpactCenter.x + (cos(ang) * inner).toFloat(), activeImpactCenter.y + (sin(ang) * inner).toFloat()),
            end = Offset(activeImpactCenter.x + (cos(ang) * outer).toFloat(), activeImpactCenter.y + (sin(ang) * outer).toFloat()),
            strokeWidth = 6.5f,
          )
        }
      }

      damnedEvent.strikes.forEachIndexed { idx, strike ->
        val localT = ((dmp - strike.delayFraction) / strikeWindow).coerceIn(0f, 1f)
        if (dmp >= strike.delayFraction && localT < 1f) {
          val dst = centerOf(strike.targetCell)
          val sFade = (1f - localT).coerceIn(0f, 1f)
          // Black outer casing + violent crimson Demon Snipe core
          drawLine(
            color = Color.Black.copy(alpha = sFade * 0.94f),
            start = from,
            end = dst,
            strokeWidth = cellW * 0.36f * sFade + 4f,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = Color(0xFF991B1B).copy(alpha = sFade * 0.92f),
            start = from,
            end = dst,
            strokeWidth = cellW * 0.24f * sFade + 3f,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = Color(0xFFFF1744).copy(alpha = sFade),
            start = from,
            end = dst,
            strokeWidth = cellW * 0.10f * sFade + 1.5f,
            cap = StrokeCap.Round,
          )
          // Impact crimson X shatter on Demon Sniped piece
          val xr = cellW * (0.34f + localT * 0.62f)
          drawCircle(
            color = Color(0xFFEF4444).copy(alpha = sFade * 0.85f),
            radius = xr,
            center = dst,
            style = Stroke(width = 4.5f * sFade + 1.5f),
          )
          drawLine(Color(0xFFFF1744).copy(alpha = sFade), Offset(dst.x - xr, dst.y - xr), Offset(dst.x + xr, dst.y + xr), strokeWidth = 4.5f * sFade + 1f)
          drawLine(Color(0xFFFF1744).copy(alpha = sFade), Offset(dst.x + xr, dst.y - xr), Offset(dst.x - xr, dst.y + xr), strokeWidth = 4.5f * sFade + 1f)

          if (idx == 0) {
            val tag = textMeasurer.measure(
              text = "CRIMSON SNIPE",
              style = TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = Color(0xFFFF1744).copy(alpha = sFade),
              ),
            )
            drawText(
              tag,
              topLeft = Offset(
                (dst.x - tag.size.width * 0.5f).coerceIn(4f, size.width - tag.size.width - 4f),
                (dst.y - xr - tag.size.height - 4f).coerceAtLeast(4f),
              ),
            )
          }
        }
      }
    }

    // 4.5. Phase 2 Apotheosis Skill 3: Dominion (2 floating Rainbow Crystals flanking Boss + up to 2 rainbow snipes)
    val domP = dominionProgress.value
    if (dominionEvent != null && domP < 1f) {
      val bossPt = centerOf(dominionEvent.bossCell)
      val fade = when {
        domP < 0.14f -> (domP / 0.14f).coerceIn(0f, 1f)
        domP > 0.80f -> ((1f - domP) / 0.20f).coerceIn(0f, 1f)
        else -> 1f
      }
      val floatY = sin(domP * 11f) * cellH * 0.08f
      val crystalCenters = listOf(
        Offset(bossPt.x - cellW * 0.96f, bossPt.y - cellH * 0.12f + floatY),
        Offset(bossPt.x + cellW * 0.96f, bossPt.y - cellH * 0.12f - floatY),
      )

      crystalCenters.forEachIndexed { idx, cPt ->
        val crystalScale = if (domP < 0.18f) (domP / 0.18f).coerceIn(0.2f, 1f) else 1f
        // Rainbow aura halo behind crystal
        drawCircle(
          brush = Brush.sweepGradient(
            colors = listOf(
              Color(0xFFFF1744).copy(alpha = fade * 0.85f),
              Color(0xFFFFEA00).copy(alpha = fade * 0.85f),
              Color(0xFF00E676).copy(alpha = fade * 0.85f),
              Color(0xFF00E5FF).copy(alpha = fade * 0.85f),
              Color(0xFFD946EF).copy(alpha = fade * 0.85f),
              Color(0xFFFF1744).copy(alpha = fade * 0.85f),
            ),
            center = cPt,
          ),
          radius = cellW * 0.36f * crystalScale,
          center = cPt,
          style = Stroke(width = 2.6f),
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.72f * fade), Color(0x4400E5FF), Color.Transparent),
            center = cPt,
            radius = cellW * 0.44f * crystalScale,
          ),
          radius = cellW * 0.44f * crystalScale,
          center = cPt,
        )
        val cCol = if (idx == 0) Color(0xFF00E5FF) else Color(0xFFE879F9)
        drawFacetedCrystalBlade(
          root = Offset(cPt.x, cPt.y - cellH * 0.42f * crystalScale),
          tip = Offset(cPt.x, cPt.y + cellH * 0.42f * crystalScale),
          halfWidth = cellW * 0.20f * crystalScale,
          lightColor = Color.White.copy(alpha = fade),
          midColor = cCol.copy(alpha = fade),
          deepColor = Color(0xFF7C3AED).copy(alpha = fade),
          isDoubleTip = true,
        )
      }

      val strikeWin = 0.34f
      dominionEvent.strikes.forEachIndexed { idx, strike ->
        val localT = ((domP - strike.delayFraction) / strikeWin).coerceIn(0f, 1f)
        if (domP >= strike.delayFraction && localT < 1f) {
          val origin = crystalCenters[idx % crystalCenters.size]
          val dst = centerOf(strike.targetCell)
          val sFade = (1f - localT).coerceIn(0f, 1f)
          val rainbowLine = Brush.linearGradient(
            colors = listOf(
              Color.White.copy(alpha = sFade),
              Color(0xFFFF1744).copy(alpha = sFade),
              Color(0xFFFFEA00).copy(alpha = sFade),
              Color(0xFF00E676).copy(alpha = sFade),
              Color(0xFF00E5FF).copy(alpha = sFade),
              Color(0xFFD946EF).copy(alpha = sFade),
            ),
            start = origin,
            end = dst,
          )
          drawLine(
            brush = rainbowLine,
            start = origin,
            end = dst,
            strokeWidth = cellW * 0.28f * sFade + 3f,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = Color.White.copy(alpha = sFade),
            start = origin,
            end = dst,
            strokeWidth = cellW * 0.08f * sFade + 1.5f,
            cap = StrokeCap.Round,
          )
          drawPrismaticCrystalImpact(
            center = dst,
            cellW = cellW,
            progress = localT,
            isLiveTip = false,
            phase = phase + idx * 1.3f,
          )
          if (idx == 0) {
            val tag = textMeasurer.measure(
              text = "DOMINION",
              style = TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = Color(0xFF00E5FF).copy(alpha = sFade),
              ),
            )
            drawText(
              tag,
              topLeft = Offset(
                (dst.x - tag.size.width * 0.5f).coerceIn(4f, size.width - tag.size.width - 4f),
                (dst.y - cellW * 0.55f - tag.size.height).coerceAtLeast(4f),
              ),
            )
          }
        }
      }
    }

    // 5. Phase 2 Apotheosis: Effort live continuous Prismatic Crystal Rainbow Laser (4s, 0.5 dmg per 0.5s)
    val bossCell = JuggernautEngine.findBossCell(snapshot.board)
    val liveTip = activeEffortTipNorm
    val etp = effortTickProgress.value
    if (bossCell != null && liveTip != null) {
      val origin = centerOf(bossCell)
      val tip = Offset(liveTip.x.coerceIn(0f, 1f) * size.width, liveTip.y.coerceIn(0f, 1f) * size.height)
      drawPrismaticCrystalLaser(
        origin = origin,
        tip = tip,
        cellW = cellW,
        phase = phase,
      )
      drawPrismaticCrystalImpact(
        center = tip,
        cellW = cellW,
        progress = ((phase / (2f * PI.toFloat())) % 1f),
        isLiveTip = true,
        phase = phase,
      )
    }

    // Replicated Prismatic Crystal Impact animation on every struck enemy cell
    if (effortEvent != null && etp < 1f) {
      effortEvent.hitCells.forEach { hc ->
        drawPrismaticCrystalImpact(
          center = centerOf(hc),
          cellW = cellW,
          progress = etp,
          isLiveTip = false,
          phase = phase,
        )
      }
    }

    // 6. Phase 2 "Apotheosis" / Phase 3 "Imperfect Fallen" title: horizontally centered with gentle drift, fading softly
    val titleP = apotheosisTitleProgress.value
    if (isApotheosis && bossCell != null && titleP < 1f) {
      val rawAlpha =
        when {
          titleP < 0.18f -> {
            val u = (titleP / 0.18f).coerceIn(0f, 1f)
            u * u * (3f - 2f * u)
          }
          titleP < 0.52f -> 1f
          else -> {
            val u = ((titleP - 0.52f) / 0.48f).coerceIn(0f, 1f)
            val smooth = 1f - (u * u * (3f - 2f * u))
            smooth * smooth
          }
        }.coerceIn(0f, 1f)

      if (rawAlpha > 0.01f) {
        val fontSp = (cellW / density * (if (isFallenPhase) 0.30f else 0.34f)).coerceIn(12f, 22f).sp
        val titleBrush =
          if (isFallenPhase) {
            Brush.horizontalGradient(
              colors = listOf(
                Color(0xFF94A3B8),
                Color(0xFFE2E8F0),
                Color(0xFF64748B),
                Color(0xFFCBD5E1),
                Color(0xFF475569),
              )
            )
          } else {
            Brush.horizontalGradient(
              colors = listOf(
                Color(0xFFFF1744),
                Color(0xFFFF9100),
                Color(0xFFFFEA00),
                Color(0xFF00E676),
                Color(0xFF00E5FF),
                Color(0xFF7C4DFF),
                Color(0xFFFF4081),
              )
            )
          }
        val labelStr = if (isFallenPhase) "Imperfect Fallen" else "Apotheosis"
        val darkOutline = textMeasurer.measure(
          text = labelStr,
          style = TextStyle(
            fontSize = fontSp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.2.sp,
            color = Color.Black,
            drawStyle = Stroke(width = 6.5f, join = StrokeJoin.Round),
          ),
        )
        val mainFill = textMeasurer.measure(
          text = labelStr,
          style = TextStyle(
            fontSize = fontSp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.2.sp,
            brush = titleBrush,
          ),
        )
        val tx = size.width * 0.5f - mainFill.size.width * 0.5f
        val ty = (size.height * 0.5f - cellH * 0.92f - cellH * 0.16f * titleP) - mainFill.size.height * 0.5f
        drawText(darkOutline, topLeft = Offset(tx, ty), alpha = rawAlpha)
        drawText(mainFill, topLeft = Offset(tx, ty), alpha = rawAlpha)
      }
    }

    // 6.5. Phase 3 Imperfect Fallen: Dodge Side-Step VFX (ash afterimage + supersonic streak + "DODGE")
    val dgP = dodgeProgress.value
    if (dodgeEvent != null && dgP < 1f) {
      val oldPt = centerOf(dodgeEvent.fromBossCell)
      val newPt = centerOf(dodgeEvent.sideStepToCell)
      val fade = (1f - dgP).coerceIn(0f, 1f)

      // Ash-gray afterimage at the cell now occupied by the attacker
      drawCircle(
        color = Color(0xFFCBD5E1).copy(alpha = fade * 0.65f),
        radius = cellW * (0.36f - dgP * 0.12f),
        center = oldPt,
        style = Stroke(width = 3.2f),
      )
      drawLine(
        brush = Brush.linearGradient(
          listOf(Color(0xFF64748B).copy(alpha = fade * 0.85f), Color.White.copy(alpha = fade)),
          start = oldPt,
          end = newPt,
        ),
        start = oldPt,
        end = newPt,
        strokeWidth = cellW * 0.24f * fade + 2f,
        cap = StrokeCap.Round,
      )
      for (i in -1..1) {
        val offY = i * cellH * 0.16f
        drawLine(
          color = Color(0xFFE2E8F0).copy(alpha = fade * 0.72f),
          start = Offset(oldPt.x, oldPt.y + offY),
          end = Offset(newPt.x, newPt.y + offY),
          strokeWidth = 2.0f,
          cap = StrokeCap.Round,
        )
      }
      drawCircle(
        color = Color.White.copy(alpha = fade * 0.85f),
        radius = cellW * (0.28f + dgP * 0.50f),
        center = newPt,
        style = Stroke(width = 3.2f * fade + 1f),
      )
      val dodgeTag = textMeasurer.measure(
        text = "DODGE (${dodgeEvent.remainingDodges})",
        style = TextStyle(
          fontSize = 11.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = 0.8.sp,
          color = Color(0xFFE2E8F0).copy(alpha = fade),
        ),
      )
      drawText(
        dodgeTag,
        topLeft = Offset(
          (newPt.x - dodgeTag.size.width * 0.5f).coerceIn(4f, size.width - dodgeTag.size.width - 4f),
          (newPt.y - cellH * 0.62f - dgP * cellH * 0.22f).coerceAtLeast(4f),
        ),
      )
    }

    // 6.8. Phase 3 Imperfect Fallen Sole Ability: Pierce (Gray Diamond manifests & hurls at high speed into targetCell)
    val prP = pierceProgress.value
    if (pierceEvent != null && prP < 1f) {
      val origin = centerOf(pierceEvent.fromCell)
      val dst = centerOf(pierceEvent.targetCell)
      val fade = if (prP > 0.74f) ((1f - prP) / 0.26f).coerceIn(0f, 1f) else 1f
      val manifestEnd = 0.24f
      val flightEnd = 0.56f

      val curPos =
        if (prP < manifestEnd) {
          origin
        } else {
          val u = ((prP - manifestEnd) / (flightEnd - manifestEnd)).coerceIn(0f, 1f)
          // Rapid high-speed acceleration curve
          val fastU = 1f - (1f - u) * (1f - u) * (1f - u)
          Offset(origin.x + (dst.x - origin.x) * fastU, origin.y + (dst.y - origin.y) * fastU)
        }

      // High-speed supersonic silver wake trail from origin to current diamond position
      if (prP >= manifestEnd) {
        drawLine(
          color = Color(0xFF0F172A).copy(alpha = fade * 0.85f),
          start = origin,
          end = curPos,
          strokeWidth = cellW * 0.26f * fade + 3f,
          cap = StrokeCap.Round,
        )
        drawLine(
          brush = Brush.linearGradient(
            listOf(Color(0xFF475569).copy(alpha = fade), Color(0xFFE2E8F0).copy(alpha = fade)),
            start = origin,
            end = curPos,
          ),
          start = origin,
          end = curPos,
          strokeWidth = cellW * 0.14f * fade + 2f,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = Color.White.copy(alpha = fade * 0.92f),
          start = origin,
          end = curPos,
          strokeWidth = cellW * 0.045f * fade + 1f,
          cap = StrokeCap.Round,
        )
      }

      // Gray diamond projectile while manifesting & hurling
      if (prP < flightEnd + 0.08f) {
        val dScale = if (prP < manifestEnd) (prP / manifestEnd).coerceIn(0.2f, 1f) else 1f
        val dR = cellW * 0.44f * dScale
        val dx = dst.x - origin.x
        val dy = dst.y - origin.y
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val ux = dx / len
        val uy = dy / len
        val tipPt = Offset(curPos.x + ux * dR, curPos.y + uy * dR)
        val tailPt = Offset(curPos.x - ux * dR * 0.85f, curPos.y - uy * dR * 0.85f)
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0xFFE2E8F0).copy(alpha = 0.72f * fade), Color(0xFF64748B).copy(alpha = 0.35f * fade), Color.Transparent),
            center = curPos,
            radius = dR * 1.4f,
          ),
          radius = dR * 1.4f,
          center = curPos,
        )
        drawFacetedCrystalBlade(
          root = tailPt,
          tip = tipPt,
          halfWidth = cellW * 0.24f * dScale,
          lightColor = Color(0xFFF8FAFC).copy(alpha = fade),
          midColor = Color(0xFF94A3B8).copy(alpha = fade),
          deepColor = Color(0xFF1E293B).copy(alpha = fade),
          isDoubleTip = true,
        )
      }

      // Shatter bursts on target & all pierced White piece cells
      if (prP >= flightEnd * 0.85f) {
        val impactT = ((prP - flightEnd * 0.85f) / (1f - flightEnd * 0.85f)).coerceIn(0f, 1f)
        val iFade = (1f - impactT).coerceIn(0f, 1f)
        (pierceEvent.piercedCells + pierceEvent.targetCell).distinct().forEach { hc ->
          val pt = centerOf(hc)
          drawCircle(
            color = Color(0xFFCBD5E1).copy(alpha = iFade * 0.88f),
            radius = cellW * (0.24f + impactT * 0.62f),
            center = pt,
            style = Stroke(width = 3.8f * iFade + 1.2f),
          )
          for (s in 0 until 6) {
            val ang = s * (PI / 3.0) + impactT * 1.1
            val r0 = cellW * 0.16f
            val r1 = cellW * (0.36f + impactT * 0.56f)
            drawLine(
              color = Color(0xFF94A3B8).copy(alpha = iFade),
              start = Offset(pt.x + (cos(ang) * r0).toFloat(), pt.y + (sin(ang) * r0).toFloat()),
              end = Offset(pt.x + (cos(ang) * r1).toFloat(), pt.y + (sin(ang) * r1).toFloat()),
              strokeWidth = 3f * iFade + 1f,
              cap = StrokeCap.Round,
            )
          }
        }
      }
    }

    // 7. Boss Hit impact ring + shard flash
    val hitP = hitProgress.value
    if (hitEvent != null && hitP < 1f) {
      val pt = centerOf(hitEvent.cell)
      val fade = (1f - hitP).coerceIn(0f, 1f)
      drawCircle(color = Color(0xFFEF4444).copy(alpha = fade * 0.62f), radius = cellW * (0.32f + hitP * 0.72f), center = pt)
      drawCircle(color = Color.White.copy(alpha = fade * 0.94f), radius = cellW * (0.22f + hitP * 0.55f), center = pt, style = Stroke(width = 4.2f))
      for (s in 0 until 6) {
        val ang = s * (PI / 3.0) + hitP * 1.4
        val r0 = cellW * 0.25f
        val r1 = cellW * (0.42f + hitP * 0.65f)
        drawLine(
          color = Color(0xFFFCA5A5).copy(alpha = fade),
          start = Offset(pt.x + (cos(ang) * r0).toFloat(), pt.y + (sin(ang) * r0).toFloat()),
          end = Offset(pt.x + (cos(ang) * r1).toFloat(), pt.y + (sin(ang) * r1).toFloat()),
          strokeWidth = 3f * fade + 1f,
          cap = StrokeCap.Round,
        )
      }
    }

    // 8. Illusion vanished mirror-shatter burst
    val illP = illusionProgress.value
    if (illusionEvent != null && illP < 1f) {
      val pt = centerOf(illusionEvent.cell)
      val fade = (1f - illP).coerceIn(0f, 1f)
      val sparkColors = listOf(Color(0xFF22D3EE), Color(0xFFC084FC), Color(0xFFF472B6), Color(0xFFFDE047))
      for (i in 0 until 10) {
        val angle = (i * 36.0) * PI / 180.0 + illP * 1.5
        val dist = cellW * (0.18f + illP * 0.72f)
        val sx = pt.x + (cos(angle) * dist).toFloat()
        val sy = pt.y + (sin(angle) * dist).toFloat()
        drawCircle(color = sparkColors[i % sparkColors.size].copy(alpha = fade), radius = cellW * 0.085f * fade + 1.5f, center = Offset(sx, sy))
      }
      drawCircle(color = Color(0xFFE879F9).copy(alpha = fade * 0.85f), radius = cellW * (0.28f + illP * 0.52f), center = pt, style = Stroke(width = 3.5f))
      drawCircle(color = Color(0xFF67E8F9).copy(alpha = fade * 0.65f), radius = cellW * (0.18f + illP * 0.72f), center = pt, style = Stroke(width = 2.2f))
    }
  }
}

/**
 * Draws the large, intricate faceted Rainbow Crystal Wings behind the Boss piece in Phase 2 (Apotheosis),
 * faithfully replicating the twin shoulder halo rings (with 4 cardinal spikes), 7 spectral faceted crystal primary
 * feathers (Red -> Orange -> Yellow -> Green -> Cyan -> Cobalt -> Magenta), inner lower crystal plumage,
 * and detached crimson-gold lower diamond shards. Zero flash frame effects.
 */
@Composable
fun ApotheosisWingsUnderlay(
  snapshot: MultiSnapshot,
  boardFlipped: Boolean,
  modifier: Modifier = Modifier,
) {
  if (snapshot.gameMode != com.example.chess.GameMode.JUGGERNAUT || snapshot.juggernautPhase < 2) return
  val bossCell = JuggernautEngine.findBossCell(snapshot.board) ?: return

  val ambientTransition = rememberInfiniteTransition(label = "apotheosis_wings_anim")
  val breathPhase by ambientTransition.animateFloat(
    initialValue = 0f,
    targetValue = (2.0 * PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(durationMillis = 2600, easing = LinearEasing), RepeatMode.Restart),
    label = "wings_breath",
  )

  Canvas(modifier = modifier.fillMaxSize()) {
    val rows = snapshot.gridSizeRows.coerceAtLeast(1)
    val cols = snapshot.gridCols.coerceAtLeast(1)
    val cellW = size.width / cols
    val cellH = size.height / rows
    val vr = if (boardFlipped) (rows - 1 - bossCell.row) else bossCell.row
    val vc = if (boardFlipped) (cols - 1 - bossCell.col) else bossCell.col
    val bossPt = Offset((vc + 0.5f) * cellW, (vr + 0.5f) * cellH)

    val wingScale = cellW * (1.28f + 0.045f * sin(breathPhase))
    val flapY = sin(breathPhase) * cellH * 0.06f

    val isFallen = snapshot.juggernautPhase >= 3

    // Subtle soft aura behind Boss (prismatic in Phase 2, cold shattered ash-gray mist in Phase 3)
    drawCircle(
      brush = Brush.radialGradient(
        colors =
          if (isFallen) {
            listOf(
              Color(0x5564748B),
              Color(0x33334155),
              Color(0x2294A3B8),
              Color.Transparent,
            )
          } else {
            listOf(
              Color(0x55FF1744),
              Color(0x337C3AED),
              Color(0x2200E5FF),
              Color.Transparent,
            )
          },
        center = bossPt,
        radius = wingScale * (if (isFallen) 1.75f else 2.15f),
      ),
      radius = wingScale * (if (isFallen) 1.75f else 2.15f),
      center = bossPt,
    )

    if (isFallen) {
      // Phase 3 Imperfect Fallen: Left wing is GONE (broken ash shoulder stub); right wing is SHATTERED & GRAYED OUT!
      drawBrokenMissingWingStub(bossPt, wingScale, flapY, side = -1f)
      drawCrystalWingSide(bossPt, wingScale, flapY, side = 1f, shatteredGray = true)
    } else {
      // Phase 2 Apotheosis: Full twin Rainbow Crystal Wings
      drawCrystalWingSide(bossPt, wingScale, flapY, side = -1f, shatteredGray = false)
      drawCrystalWingSide(bossPt, wingScale, flapY, side = 1f, shatteredGray = false)
    }
  }
}

private data class WingFeatherSpec(
  val rootAngleDeg: Float,
  val tipAngleDeg: Float,
  val lengthScale: Float,
  val widthScale: Float,
  val lightColor: Color,
  val midColor: Color,
  val deepColor: Color,
)

private fun DrawScope.drawBrokenMissingWingStub(
  bossCenter: Offset,
  scale: Float,
  flapY: Float,
  side: Float,
) {
  val hub = Offset(
    x = bossCenter.x + side * scale * 0.56f,
    y = bossCenter.y - scale * 0.14f + flapY * 0.25f,
  )
  // Tiny cracked ash-gray shoulder splinter showing where the missing wing tore off
  drawFacetedCrystalBlade(
    root = Offset(hub.x, hub.y - scale * 0.04f),
    tip = Offset(hub.x + side * scale * 0.34f, hub.y - scale * 0.20f),
    halfWidth = scale * 0.075f,
    lightColor = Color(0xFF94A3B8),
    midColor = Color(0xFF475569),
    deepColor = Color(0xFF1E293B),
  )
  drawFacetedCrystalBlade(
    root = Offset(hub.x, hub.y + scale * 0.05f),
    tip = Offset(hub.x + side * scale * 0.26f, hub.y + scale * 0.18f),
    halfWidth = scale * 0.06f,
    lightColor = Color(0xFFCBD5E1),
    midColor = Color(0xFF475569),
    deepColor = Color(0xFF0F172A),
  )
}

private fun DrawScope.drawCrystalWingSide(
  bossCenter: Offset,
  scale: Float,
  flapY: Float,
  side: Float, // -1f = left wing, +1f = right wing
  shatteredGray: Boolean = false,
) {
  // Shoulder Halo Ring center flanking Boss
  val hub = Offset(
    x = bossCenter.x + side * scale * 0.62f,
    y = bossCenter.y - scale * 0.14f + flapY * 0.35f,
  )
  val hubR = scale * 0.27f

  // Helper to convert (localForwardX, localDownY) mirrored by side
  fun pt(dx: Float, dy: Float): Offset = Offset(hub.x + side * dx * scale, hub.y + dy * scale)

  // 1. Primary 7 Faceted Crystal Feathers (missing parts when shatteredGray == true)
  val primaryFeathers = listOf(
    WingFeatherSpec(-132f, -142f, 2.02f, 0.21f, Color(0xFFFF6B81), Color(0xFFEF4444), Color(0xFF991B1B)), // Red
    WingFeatherSpec(-148f, -152f, 1.72f, 0.19f, Color(0xFFFFB74D), Color(0xFFF97316), Color(0xFFC2410C)), // Orange
    WingFeatherSpec(-163f, -166f, 1.46f, 0.18f, Color(0xFFFEF08A), Color(0xFFFACC15), Color(0xFFCA8A04)), // Yellow
    WingFeatherSpec(-178f, 179f, 1.24f, 0.17f, Color(0xFF86EFAC), Color(0xFF22C55E), Color(0xFF15803D)),  // Green
    WingFeatherSpec(166f, 162f, 1.54f, 0.19f, Color(0xFF7DD3FC), Color(0xFF06B6D4), Color(0xFF0E7490)),   // Cyan
    WingFeatherSpec(149f, 146f, 1.76f, 0.20f, Color(0xFF60A5FA), Color(0xFF2563EB), Color(0xFF1E3A8A)),   // Cobalt
    WingFeatherSpec(132f, 130f, 1.62f, 0.18f, Color(0xFFE879F9), Color(0xFF9333EA), Color(0xFF581C87)),   // Magenta-Violet
  )
  val omittedPrimary = setOf(1, 3, 5) // Missing feathers in shattered Phase 3

  for ((idx, f) in primaryFeathers.withIndex()) {
    if (shatteredGray && idx in omittedPrimary) continue
    val fanAngles = floatArrayOf(-44f, -31f, -18f, -4f, 11f, 27f, 43f)
    val deg = fanAngles[idx]
    val rad = (deg * PI / 180.0).toFloat()
    val dirX = cos(rad)
    val dirY = sin(rad)
    val rootOffset = scale * 0.23f
    val lenFactor = if (shatteredGray) (0.76f - (idx % 2) * 0.10f) else 1f
    val root = Offset(hub.x + side * dirX * rootOffset, hub.y + dirY * rootOffset)
    val tip = Offset(
      hub.x + side * dirX * scale * f.lengthScale * lenFactor,
      hub.y + dirY * scale * f.lengthScale * lenFactor + flapY * (0.4f + (6 - idx) * 0.12f),
    )
    drawFacetedCrystalBlade(
      root = root,
      tip = tip,
      halfWidth = scale * f.widthScale * (if (shatteredGray) 0.90f else 1f),
      lightColor = if (shatteredGray) Color(0xFFCBD5E1) else f.lightColor,
      midColor = if (shatteredGray) Color(0xFF64748B) else f.midColor,
      deepColor = if (shatteredGray) Color(0xFF1E293B) else f.deepColor,
    )
    if (shatteredGray) {
      // Dark fracture notch across surviving gray wing feathers
      val midX = root.x + (tip.x - root.x) * 0.52f
      val midY = root.y + (tip.y - root.y) * 0.52f
      drawLine(
        color = Color(0xFF090D16),
        start = Offset(midX - scale * 0.08f, midY - scale * 0.07f),
        end = Offset(midX + scale * 0.09f, midY + scale * 0.08f),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round,
      )
    }
  }

  // 2. Lower Secondary Layered Crystal Feathers (missing parts when shatteredGray == true)
  val lowerFeathers = listOf(
    Triple(pt(-0.08f, 0.22f), pt(0.28f, 0.96f), Triple(Color(0xFFFB923C), Color(0xFFEA580C), Color(0xFF9A3412))),
    Triple(pt(-0.02f, 0.26f), pt(-0.18f, 1.24f), Triple(Color(0xFF86EFAC), Color(0xFF16A34A), Color(0xFF14532D))),
    Triple(pt(0.06f, 0.30f), pt(0.18f, 1.44f), Triple(Color(0xFF67E8F9), Color(0xFF06B6D4), Color(0xFF155E75))),
    Triple(pt(0.12f, 0.34f), pt(0.46f, 1.52f), Triple(Color(0xFF93C5FD), Color(0xFF2563EB), Color(0xFF1E3A8A))),
    Triple(pt(0.10f, 0.36f), pt(0.76f, 1.72f), Triple(Color(0xFFF0ABFC), Color(0xFFA855F7), Color(0xFF4C1D95))),
    Triple(pt(-0.04f, 0.32f), pt(-0.02f, 1.62f), Triple(Color(0xFF818CF8), Color(0xFF4F46E5), Color(0xFF312E81))),
  )
  val omittedLower = setOf(1, 3, 4)
  lowerFeathers.forEachIndexed { idx, (rPt, tPt, cols) ->
    if (shatteredGray && idx in omittedLower) return@forEachIndexed
    val adjTip =
      if (shatteredGray) {
        Offset(rPt.x + (tPt.x - rPt.x) * 0.72f, rPt.y + (tPt.y - rPt.y) * 0.72f + flapY * 0.35f)
      } else {
        Offset(tPt.x, tPt.y + flapY * 0.45f)
      }
    drawFacetedCrystalBlade(
      root = rPt,
      tip = adjTip,
      halfWidth = scale * (0.145f - idx * 0.008f),
      lightColor = if (shatteredGray) Color(0xFF94A3B8) else cols.first,
      midColor = if (shatteredGray) Color(0xFF475569) else cols.second,
      deepColor = if (shatteredGray) Color(0xFF0F172A) else cols.third,
    )
  }

  // 3. Detached Crystal Diamond Shard (present in Apotheosis, missing/shattered away in Imperfect Fallen)
  if (!shatteredGray) {
    val shardCenter = Offset(hub.x + side * scale * 1.12f, hub.y + scale * 1.04f + flapY * 0.5f)
    val shardTop = Offset(shardCenter.x - side * scale * 0.14f, shardCenter.y - scale * 0.25f)
    val shardBot = Offset(shardCenter.x + side * scale * 0.16f, shardCenter.y + scale * 0.30f)
    drawFacetedCrystalBlade(
      root = shardTop,
      tip = shardBot,
      halfWidth = scale * 0.11f,
      lightColor = Color(0xFFFCA5A5),
      midColor = Color(0xFFEF4444),
      deepColor = Color(0xFFF59E0B),
      isDoubleTip = true,
    )
  }

  // 4. Twin Circular Halo Shoulder Ring + Spikes (broken/cracked grayed out arc in Phase 3)
  if (shatteredGray) {
    drawArc(
      color = Color(0xFF64748B).copy(alpha = 0.78f),
      startAngle = -70f,
      sweepAngle = 215f,
      useCenter = false,
      topLeft = Offset(hub.x - hubR, hub.y - hubR),
      size = Size(hubR * 2f, hubR * 2f),
      style = Stroke(width = scale * 0.082f, cap = StrokeCap.Round),
    )
    drawArc(
      color = Color(0xFFCBD5E1).copy(alpha = 0.85f),
      startAngle = -65f,
      sweepAngle = 195f,
      useCenter = false,
      topLeft = Offset(hub.x - hubR, hub.y - hubR),
      size = Size(hubR * 2f, hubR * 2f),
      style = Stroke(width = scale * 0.022f, cap = StrokeCap.Round),
    )
    // Only 2 surviving broken gray cardinal spikes
    val brokenSpikes = listOf(Offset(0f, -1f) to 0.22f, Offset(side, 0f) to 0.24f)
    for ((dir, lenRatio) in brokenSpikes) {
      val sRoot = Offset(hub.x + dir.x * hubR * 0.72f, hub.y + dir.y * hubR * 0.72f)
      val sTip = Offset(hub.x + dir.x * (hubR + scale * lenRatio), hub.y + dir.y * (hubR + scale * lenRatio))
      drawFacetedCrystalBlade(
        root = sRoot,
        tip = sTip,
        halfWidth = scale * 0.05f,
        lightColor = Color(0xFFE2E8F0),
        midColor = Color(0xFF64748B),
        deepColor = Color(0xFF1E293B),
      )
    }
  } else {
    drawCircle(
      color = Color(0x66FF1744),
      radius = hubR * 1.32f,
      center = hub,
      style = Stroke(width = scale * 0.07f),
    )
    drawCircle(
      brush = Brush.sweepGradient(
        colors = listOf(
          Color(0xFFFF1744),
          Color(0xFFFFEA00),
          Color(0xFFE040FB),
          Color(0xFF7C4DFF),
          Color(0xFFFF1744),
        ),
        center = hub,
      ),
      radius = hubR,
      center = hub,
      style = Stroke(width = scale * 0.088f),
    )
    drawCircle(
      color = Color(0xFFFFF8E1),
      radius = hubR,
      center = hub,
      style = Stroke(width = scale * 0.024f),
    )

    val spikeDirs = listOf(
      Offset(0f, -1f) to 0.34f,
      Offset(0f, 1f) to 0.24f,
      Offset(side, 0f) to 0.34f,
      Offset(-side, 0f) to 0.22f,
    )
    for ((dir, lenRatio) in spikeDirs) {
      val sRoot = Offset(hub.x + dir.x * hubR * 0.72f, hub.y + dir.y * hubR * 0.72f)
      val sTip = Offset(hub.x + dir.x * (hubR + scale * lenRatio), hub.y + dir.y * (hubR + scale * lenRatio))
      drawFacetedCrystalBlade(
        root = sRoot,
        tip = sTip,
        halfWidth = scale * 0.055f,
        lightColor = Color.White,
        midColor = Color(0xFFFF4081),
        deepColor = Color(0xFF9333EA),
      )
    }
  }
}

private fun DrawScope.drawFacetedCrystalBlade(
  root: Offset,
  tip: Offset,
  halfWidth: Float,
  lightColor: Color,
  midColor: Color,
  deepColor: Color,
  isDoubleTip: Boolean = false,
) {
  val dx = tip.x - root.x
  val dy = tip.y - root.y
  val len = hypot(dx, dy).coerceAtLeast(1f)
  val ux = dx / len
  val uy = dy / len
  val nx = -uy
  val ny = ux

  val midFrac = if (isDoubleTip) 0.50f else 0.34f
  val midPt = Offset(root.x + dx * midFrac, root.y + dy * midFrac)
  val leftWing = Offset(midPt.x + nx * halfWidth, midPt.y + ny * halfWidth)
  val rightWing = Offset(midPt.x - nx * halfWidth, midPt.y - ny * halfWidth)

  // Upper bright crystalline facet
  val upperFacet = Path().apply {
    moveTo(root.x, root.y)
    lineTo(leftWing.x, leftWing.y)
    lineTo(tip.x, tip.y)
    close()
  }
  drawPath(
    path = upperFacet,
    brush = Brush.linearGradient(listOf(lightColor, midColor), start = root, end = tip),
  )

  // Lower saturated facet
  val lowerFacet = Path().apply {
    moveTo(root.x, root.y)
    lineTo(rightWing.x, rightWing.y)
    lineTo(tip.x, tip.y)
    close()
  }
  drawPath(
    path = lowerFacet,
    brush = Brush.linearGradient(listOf(midColor, deepColor), start = root, end = tip),
  )

  // Faceted inner diagonal crystal glint polygon
  val innerPt = Offset(root.x + dx * 0.58f, root.y + dy * 0.58f)
  val glint = Path().apply {
    moveTo(midPt.x, midPt.y)
    lineTo(leftWing.x * 0.65f + midPt.x * 0.35f, leftWing.y * 0.65f + midPt.y * 0.35f)
    lineTo(innerPt.x, innerPt.y)
    close()
  }
  drawPath(glint, Color.White.copy(alpha = 0.48f))

  // Crisp white crystalline edge & central bevel ridge
  val outline = Path().apply {
    moveTo(root.x, root.y)
    lineTo(leftWing.x, leftWing.y)
    lineTo(tip.x, tip.y)
    lineTo(rightWing.x, rightWing.y)
    close()
  }
  drawPath(outline, Color.White.copy(alpha = 0.72f), style = Stroke(width = 1.4f, join = StrokeJoin.Miter))
  drawLine(
    color = Color.White.copy(alpha = 0.85f),
    start = root,
    end = tip,
    strokeWidth = 1.35f,
    cap = StrokeCap.Round,
  )
}

/** Draws a 3-second Withered obsidian-crimson cracked void square blocking movement & revive. */
private fun DrawScope.drawWitheredVoidTile(
  center: Offset,
  cellW: Float,
  cellH: Float,
  phase: Float,
  remainingFrac: Float,
  seed: Int,
) {
  val tl = Offset(center.x - cellW * 0.5f, center.y - cellH * 0.5f)
  val alpha = (0.35f + 0.65f * remainingFrac).coerceIn(0.25f, 1f)
  drawRect(
    brush = Brush.radialGradient(
      colors = listOf(
        Color(0xFF09050C).copy(alpha = 0.92f * alpha),
        Color(0xFF1F0A14).copy(alpha = 0.86f * alpha),
        Color(0xFF450A0A).copy(alpha = 0.74f * alpha),
      ),
      center = center,
      radius = cellW * 0.72f,
    ),
    topLeft = tl,
    size = Size(cellW, cellH),
  )
  drawRect(
    color = Color(0xFFDC2626).copy(alpha = 0.80f * alpha),
    topLeft = tl,
    size = Size(cellW, cellH),
    style = Stroke(width = 2.0f),
  )

  val rng = Random(seed)
  for (i in 0 until 5) {
    val ang = rng.nextDouble(0.0, 2.0 * PI)
    val len = cellW * (0.28f + rng.nextFloat() * 0.22f)
    val mx = center.x + (cos(ang) * len * 0.45).toFloat()
    val my = center.y + (sin(ang) * len * 0.45).toFloat()
    val ex = center.x + (cos(ang + 0.35) * len).toFloat()
    val ey = center.y + (sin(ang + 0.35) * len).toFloat()
    val p = Path().apply {
      moveTo(center.x, center.y)
      lineTo(mx, my)
      lineTo(ex, ey)
    }
    drawPath(p, Color(0xFFEF4444).copy(alpha = 0.75f * alpha), style = Stroke(width = 1.6f))
  }

  // Shrinking circular timer arc showing exact 3s decay remaining
  val ringR = cellW * 0.24f
  drawArc(
    color = Color(0xFFFCA5A5).copy(alpha = 0.92f * alpha),
    startAngle = -90f,
    sweepAngle = 360f * remainingFrac,
    useCenter = false,
    topLeft = Offset(center.x - ringR, center.y - ringR),
    size = Size(ringR * 2f, ringR * 2f),
    style = Stroke(width = 2.4f, cap = StrokeCap.Round),
  )
  // Dark rising void wisps
  val wispShift = (phase / (2f * PI.toFloat())) % 1f
  drawCircle(
    color = Color.Black.copy(alpha = 0.75f * (1f - wispShift) * alpha),
    radius = cellW * 0.08f,
    center = Offset(center.x + sin(phase * 3f) * cellW * 0.14f, center.y - wispShift * cellH * 0.36f),
  )
}

/** Draws the 5x5 range-2 electromagnetic containment field around the active Unstable Orb. */
private fun DrawScope.drawOrbContainmentPerimeter(
  orbCell: BoardCell,
  rows: Int,
  cols: Int,
  cellW: Float,
  cellH: Float,
  boardFlipped: Boolean,
  phase: Float,
  alpha: Float,
) {
  val minR = (orbCell.row - JuggernautEngine.ORB_ZAP_RANGE).coerceIn(0, rows - 1)
  val maxR = (orbCell.row + JuggernautEngine.ORB_ZAP_RANGE).coerceIn(0, rows - 1)
  val minC = (orbCell.col - JuggernautEngine.ORB_ZAP_RANGE).coerceIn(0, cols - 1)
  val maxC = (orbCell.col + JuggernautEngine.ORB_ZAP_RANGE).coerceIn(0, cols - 1)

  val dispMinR = if (boardFlipped) (rows - 1 - maxR) else minR
  val dispMaxR = if (boardFlipped) (rows - 1 - minR) else maxR
  val dispMinC = if (boardFlipped) (cols - 1 - maxC) else minC
  val dispMaxC = if (boardFlipped) (cols - 1 - minC) else maxC

  val tl = Offset(dispMinC * cellW, dispMinR * cellH)
  val sz = Size((dispMaxC - dispMinC + 1) * cellW, (dispMaxR - dispMinR + 1) * cellH)
  val pulse = 0.72f + 0.28f * sin(phase * 3f)

  drawRect(
    color = Color(0xFF0EA5E9).copy(alpha = 0.08f * alpha * pulse),
    topLeft = tl,
    size = sz,
  )
  drawRect(
    color = Color(0xFF38BDF8).copy(alpha = 0.56f * alpha * pulse),
    topLeft = tl,
    size = sz,
    style = Stroke(
      width = 2.4f,
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), phase * 18f),
    ),
  )
}

private fun DrawScope.drawEnergyOrbCore(
  center: Offset,
  cellW: Float,
  phase: Float,
  alpha: Float,
  tetherCount: Int = 0,
) {
  val pulse = 1f + sin(phase * 4f) * 0.12f
  val r = cellW * (0.58f + (tetherCount.coerceAtMost(6) * 0.025f)) * pulse
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        Color.White.copy(alpha = alpha),
        Color(0xFF22D3EE).copy(alpha = alpha * 0.95f),
        Color(0xFF6366F1).copy(alpha = alpha * 0.65f),
        Color(0xFFA855F7).copy(alpha = alpha * 0.30f),
        Color.Transparent,
      ),
      center = center,
      radius = r * 1.60f,
    ),
    radius = r * 1.60f,
    center = center,
  )
  val orbitSize = Size(r * 1.52f, r * 1.52f)
  val orbitTL = Offset(center.x - r * 0.76f, center.y - r * 0.76f)
  val spinDeg = (phase * 180f / PI.toFloat()) * 1.9f
  for (i in 0..1) {
    drawArc(
      color = (if (i == 0) Color(0xFF7DD3FC) else Color(0xFFC084FC)).copy(alpha = alpha * 0.94f),
      startAngle = spinDeg + i * 180f,
      sweepAngle = 112f,
      useCenter = false,
      topLeft = orbitTL,
      size = orbitSize,
      style = Stroke(width = 3.0f, cap = StrokeCap.Round),
    )
    drawArc(
      color = Color.White.copy(alpha = alpha * 0.88f),
      startAngle = -spinDeg * 1.35f + i * 180f + 50f,
      sweepAngle = 64f,
      useCenter = false,
      topLeft = Offset(center.x - r * 0.56f, center.y - r * 0.56f),
      size = Size(r * 1.12f, r * 1.12f),
      style = Stroke(width = 2.1f, cap = StrokeCap.Round),
    )
  }
  for (s in 0 until 6) {
    val ang = phase * 3.4f + s * (PI.toFloat() / 3f)
    val p1 = Offset(center.x + cos(ang) * r * 0.38f, center.y + sin(ang) * r * 0.38f)
    val p2 = Offset(center.x + cos(ang + 0.28f) * r * 0.92f, center.y + sin(ang + 0.28f) * r * 0.92f)
    drawLine(Color(0xFFFDE047).copy(alpha = alpha * 0.82f), p1, p2, strokeWidth = 1.9f, cap = StrokeCap.Round)
  }
  drawCircle(color = Color.White.copy(alpha = alpha), radius = cellW * 0.20f * pulse, center = center)
}

private fun DrawScope.drawLightningTendril(
  start: Offset,
  end: Offset,
  cellW: Float,
  phase: Float,
  alpha: Float,
  seed: Int,
  highPower: Boolean,
) {
  val dx = end.x - start.x
  val dy = end.y - start.y
  val len = hypot(dx, dy).coerceAtLeast(1f)
  val nx = -dy / len
  val ny = dx / len

  val mainPath =
    Path().apply {
      moveTo(start.x, start.y)
      val segs = 7
      for (s in 1 until segs) {
        val t = s.toFloat() / segs
        val wobble = sin(phase * 5.0f + s * 2.5f + seed * 1.3f) * cellW * 0.20f
        lineTo(start.x + dx * t + nx * wobble, start.y + dy * t + ny * wobble)
      }
      lineTo(end.x, end.y)
    }
  val outerColor = if (highPower) Color(0xFF9333EA) else Color(0xFF0EA5E9)
  val midColor = if (highPower) Color(0xFFE879F9) else Color(0xFF7DD3FC)
  drawPath(mainPath, outerColor.copy(alpha = alpha * 0.68f), style = Stroke(width = cellW * 0.165f, cap = StrokeCap.Round, join = StrokeJoin.Miter))
  drawPath(mainPath, midColor.copy(alpha = alpha * 0.96f), style = Stroke(width = cellW * 0.088f, cap = StrokeCap.Round, join = StrokeJoin.Miter))
  drawPath(mainPath, Color.White.copy(alpha = alpha), style = Stroke(width = cellW * 0.034f, cap = StrokeCap.Round, join = StrokeJoin.Miter))

  val forkStartT = 0.36f
  val fx = start.x + dx * forkStartT
  val fy = start.y + dy * forkStartT
  val forkWobble = (if (seed % 2 == 0) 1f else -1f) * cellW * 0.27f * cos(phase * 3.6f + seed)
  val forkPath =
    Path().apply {
      moveTo(fx, fy)
      lineTo(fx + dx * 0.28f + nx * forkWobble, fy + dy * 0.28f + ny * forkWobble)
      lineTo(end.x + nx * forkWobble * 0.3f, end.y + ny * forkWobble * 0.3f)
    }
  drawPath(forkPath, Color(0xFFFDE047).copy(alpha = alpha * 0.74f), style = Stroke(width = cellW * 0.044f, cap = StrokeCap.Round, join = StrokeJoin.Miter))
}

private fun DrawScope.drawIrregularScourgeTile(
  center: Offset,
  cellW: Float,
  cellH: Float,
  phase: Float,
  intensity: Float,
  seed: Int,
) {
  val rng = Random(seed)
  val flicker = 0.80f + sin(phase * 4.2f) * 0.20f
  val baseR = cellW * (0.60f + rng.nextFloat() * 0.16f) * flicker
  val offX = (rng.nextFloat() - 0.5f) * cellW * 0.16f
  val offY = (rng.nextFloat() - 0.5f) * cellH * 0.16f
  val heatCenter = Offset(center.x + offX, center.y + offY)

  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        Color(0xFFFEF08A).copy(alpha = 0.64f * intensity),
        Color(0xFFEA580C).copy(alpha = 0.60f * intensity),
        Color(0xFF7F1D1D).copy(alpha = 0.50f * intensity),
        Color.Transparent,
      ),
      center = heatCenter,
      radius = baseR * 1.18f,
    ),
    radius = baseR * 1.18f,
    center = heatCenter,
  )
}

private fun sampleLaserSpectrum(t: Float): Color {
  val stops = listOf(
    0.00f to Color(0xFFFF1744),
    0.16f to Color(0xFFFF7A00),
    0.32f to Color(0xFFFFEA00),
    0.48f to Color(0xFF00E676),
    0.64f to Color(0xFF00E5FF),
    0.78f to Color(0xFF2979FF),
    0.90f to Color(0xFF9333EA),
    1.00f to Color(0xFFFF00AA),
  )
  val clamped = t.coerceIn(0f, 1f)
  for (i in 0 until stops.lastIndex) {
    val (t0, c0) = stops[i]
    val (t1, c1) = stops[i + 1]
    if (clamped <= t1) {
      val frac = ((clamped - t0) / (t1 - t0).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
      return lerp(c0, c1, frac)
    }
  }
  return stops.last().second
}

/**
 * Replicates the prismatic crystal rainbow laser beam:
 * - Foreshortened crimson-magenta concentric muzzle halo rings + radial needle spikes at origin
 * - Full-spectrum jagged crystal prism sheath (Red -> Orange -> Yellow -> Green -> Cyan -> Blue -> Violet -> Magenta)
 * - Diagonal white crystal facet glints + blinding white core needle tapering to a crystal spearhead
 * - Detached rainbow diamond shards flanking the beam
 */
private fun DrawScope.drawPrismaticCrystalLaser(
  origin: Offset,
  tip: Offset,
  cellW: Float,
  phase: Float,
) {
  val dx = tip.x - origin.x
  val dy = tip.y - origin.y
  val rawLen = hypot(dx, dy)
  val len = rawLen.coerceAtLeast(cellW * 0.85f)
  val angleDeg = if (rawLen < 1f) 0f else Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()

  rotate(degrees = angleDeg, pivot = origin) {
    val ox = origin.x
    val oy = origin.y
    val pulse = 1f + sin(phase * 10f) * 0.08f

    // 1. Concentric foreshortened crimson-magenta-orange muzzle halo rings (left side of reference)
    val haloCx = ox - cellW * 0.03f
    drawOval(
      color = Color(0x55FF1744),
      topLeft = Offset(haloCx - cellW * 0.34f, oy - cellW * 1.18f),
      size = Size(cellW * 0.68f, cellW * 2.36f),
    )
    drawOval(
      brush = Brush.verticalGradient(
        listOf(Color(0xFFFF1744), Color(0xFFFF5252), Color(0xFFFF007F)),
        startY = oy - cellW * 1.04f,
        endY = oy + cellW * 1.04f,
      ),
      topLeft = Offset(haloCx - cellW * 0.27f, oy - cellW * 1.04f),
      size = Size(cellW * 0.54f, cellW * 2.08f),
      style = Stroke(width = cellW * 0.068f),
    )
    drawOval(
      color = Color.White.copy(alpha = 0.78f),
      topLeft = Offset(haloCx - cellW * 0.27f, oy - cellW * 1.04f),
      size = Size(cellW * 0.54f, cellW * 2.08f),
      style = Stroke(width = cellW * 0.018f),
    )
    drawOval(
      color = Color(0xFFFF3D00).copy(alpha = 0.92f),
      topLeft = Offset(haloCx - cellW * 0.19f, oy - cellW * 0.74f),
      size = Size(cellW * 0.38f, cellW * 1.48f),
      style = Stroke(width = cellW * 0.056f),
    )
    drawOval(
      color = Color(0xFFFF9100).copy(alpha = 0.95f),
      topLeft = Offset(haloCx - cellW * 0.11f, oy - cellW * 0.45f),
      size = Size(cellW * 0.22f, cellW * 0.90f),
      style = Stroke(width = cellW * 0.042f),
    )

    // Radial crimson crystal spikes around the muzzle ring
    val muzzleAngles = listOf(-92f, -66f, -38f, 38f, 66f, 92f, 138f, 180f, -138f)
    muzzleAngles.forEachIndexed { idx, deg ->
      val rad = (deg * PI / 180.0).toFloat()
      val rx = cellW * 0.22f
      val ry = cellW * 0.88f
      val root = Offset(haloCx + cos(rad) * rx * 0.78f, oy + sin(rad) * ry * 0.78f)
      val reachMul = if (idx == 0 || idx == 5) 1.56f else 1.24f
      val sTip = Offset(haloCx + cos(rad) * rx * reachMul * 1.35f, oy + sin(rad) * ry * reachMul)
      drawFacetedCrystalBlade(
        root = root,
        tip = sTip,
        halfWidth = cellW * 0.052f,
        lightColor = Color(0xFFFFCDD2),
        midColor = Color(0xFFFF1744),
        deepColor = Color(0xFF991B1B),
      )
    }

    // 2. Jagged Rainbow Crystal Prism Laser Body
    val rainbowBrush = Brush.linearGradient(
      colorStops = arrayOf(
        0.00f to Color.White,
        0.07f to Color(0xFFFF1744),
        0.20f to Color(0xFFFF7A00),
        0.34f to Color(0xFFFFEA00),
        0.49f to Color(0xFF00E676),
        0.64f to Color(0xFF00E5FF),
        0.78f to Color(0xFF2979FF),
        0.90f to Color(0xFF8B5CF6),
        1.00f to Color(0xFFFF00AA),
      ),
      start = Offset(ox, oy),
      end = Offset(ox + len, oy),
    )

    val segs = (len / (cellW * 0.24f)).toInt().coerceIn(7, 24)
    val baseHalf = cellW * 0.34f * pulse

    fun buildCrystalSheathPath(widthScale: Float): Path {
      val topPts = mutableListOf<Offset>()
      val botPts = mutableListOf<Offset>()
      topPts.add(Offset(ox, oy - baseHalf * 0.42f * widthScale))
      botPts.add(Offset(ox, oy + baseHalf * 0.42f * widthScale))

      for (i in 1 until segs) {
        val t = i.toFloat() / segs
        val xBase = ox + len * t
        val env = when {
          t < 0.12f -> 0.65f + (t / 0.12f) * 0.35f
          t > 0.84f -> ((1f - t) / 0.16f).coerceAtLeast(0.18f) * 1.15f
          else -> 0.96f + t * 0.16f
        }
        val isSpike = i % 2 == 1
        val waveTop = 1f + sin(phase * 11f + i * 1.7f) * 0.18f
        val waveBot = 1f + cos(phase * 11f + i * 1.9f) * 0.18f
        val spikeForward = if (isSpike) cellW * 0.13f else -cellW * 0.03f
        val topMag = if (isSpike) baseHalf * (1.28f * waveTop) else baseHalf * 0.56f
        val botMag = if (isSpike) baseHalf * (1.24f * waveBot) else baseHalf * 0.56f
        topPts.add(Offset((xBase + spikeForward).coerceAtMost(ox + len * 0.97f), oy - topMag * env * widthScale))
        botPts.add(Offset((xBase + spikeForward * 0.85f).coerceAtMost(ox + len * 0.97f), oy + botMag * env * widthScale))
      }

      return Path().apply {
        moveTo(topPts.first().x, topPts.first().y)
        for (i in 1 until topPts.size) {
          lineTo(topPts[i].x, topPts[i].y)
        }
        lineTo(ox + len, oy) // Sharp crystalline spearhead tip
        for (i in botPts.indices.reversed()) {
          lineTo(botPts[i].x, botPts[i].y)
        }
        close()
      }
    }

    val outerGlowPath = buildCrystalSheathPath(widthScale = 1.38f)
    drawPath(outerGlowPath, brush = rainbowBrush, alpha = 0.28f)

    val crystalSheathPath = buildCrystalSheathPath(widthScale = 1.0f)
    drawPath(crystalSheathPath, brush = rainbowBrush, alpha = 0.95f)
    drawPath(
      crystalSheathPath,
      color = Color.White.copy(alpha = 0.86f),
      style = Stroke(width = 1.7f, join = StrokeJoin.Miter),
    )

    // Diagonal crystal prism facet highlights inside the sheath
    val facetCount = (segs / 2).coerceAtLeast(3)
    for (f in 1..facetCount) {
      val ft = (f.toFloat() / (facetCount + 1)).coerceIn(0.08f, 0.90f)
      val fx = ox + len * ft
      val fHalf = baseHalf * (0.72f - (ft - 0.5f).let { it * it } * 0.3f)
      drawLine(
        color = Color.White.copy(alpha = 0.62f),
        start = Offset(fx - cellW * 0.14f, oy - fHalf),
        end = Offset(fx + cellW * 0.14f, oy + fHalf * 0.25f),
        strokeWidth = 1.8f,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = Color.White.copy(alpha = 0.50f),
        start = Offset(fx - cellW * 0.10f, oy + fHalf),
        end = Offset(fx + cellW * 0.16f, oy - fHalf * 0.25f),
        strokeWidth = 1.6f,
        cap = StrokeCap.Round,
      )
    }

    // 3. Blinding White Inner Core Spearhead
    val whiteCore = Path().apply {
      moveTo(ox, oy - cellW * 0.16f * pulse)
      lineTo(ox + len * 0.14f, oy - cellW * 0.085f * pulse)
      lineTo(ox + len * 0.88f, oy - cellW * 0.068f * pulse)
      lineTo(ox + len * 0.99f, oy)
      lineTo(ox + len * 0.88f, oy + cellW * 0.068f * pulse)
      lineTo(ox + len * 0.14f, oy + cellW * 0.085f * pulse)
      lineTo(ox, oy + cellW * 0.16f * pulse)
      close()
    }
    drawPath(whiteCore, Color.White.copy(alpha = 0.55f), style = Stroke(width = cellW * 0.09f, join = StrokeJoin.Round))
    drawPath(whiteCore, Color.White)

    // 4. Detached floating rainbow crystal shards streaking along the flanks
    val shardFracs = floatArrayOf(0.20f, 0.30f, 0.41f, 0.53f, 0.64f, 0.75f, 0.84f, 0.91f)
    shardFracs.forEachIndexed { idx, sf ->
      val flowT = ((sf + (phase / (2f * PI.toFloat())) * 0.22f) % 0.86f + 0.12f).coerceIn(0.12f, 0.96f)
      val sideSign = if (idx % 2 == 0) -1f else 1f
      val sx = ox + len * flowT
      val sy = oy + sideSign * (baseHalf * (1.35f + (idx % 3) * 0.22f))
      val shardCol = sampleLaserSpectrum(flowT)
      drawFacetedCrystalBlade(
        root = Offset(sx - cellW * 0.12f, sy - sideSign * cellW * 0.03f),
        tip = Offset(sx + cellW * 0.14f, sy + sideSign * cellW * 0.04f),
        halfWidth = cellW * 0.055f,
        lightColor = Color.White,
        midColor = shardCol,
        deepColor = shardCol.copy(alpha = 0.85f),
        isDoubleTip = true,
      )
    }

    // 5. Blinding white starburst flare at muzzle hub
    drawCircle(
      brush = Brush.radialGradient(
        listOf(Color.White, Color(0xFFFFD54F).copy(alpha = 0.72f), Color.Transparent),
        center = Offset(ox, oy),
        radius = cellW * 0.48f * pulse,
      ),
      radius = cellW * 0.48f * pulse,
      center = Offset(ox, oy),
    )
    for (sp in 0 until 6) {
      val sAng = sp * (PI / 3.0) + phase * 0.4f
      val sLen = cellW * (if (sp % 2 == 0) 0.42f else 0.28f) * pulse
      drawLine(
        color = Color.White.copy(alpha = 0.92f),
        start = Offset(ox - (cos(sAng) * sLen).toFloat(), oy - (sin(sAng) * sLen).toFloat()),
        end = Offset(ox + (cos(sAng) * sLen).toFloat(), oy + (sin(sAng) * sLen).toFloat()),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round,
      )
    }
  }
}

/**
 * Replicates the Prismatic Crystal Impact animation both at the live laser tip and on hit enemy pieces:
 * expanding concentric crimson-cyan-magenta rings, radial rainbow crystal spikes, scattering shards, & white core flare.
 */
private fun DrawScope.drawPrismaticCrystalImpact(
  center: Offset,
  cellW: Float,
  progress: Float,
  isLiveTip: Boolean,
  phase: Float,
) {
  val fade = if (isLiveTip) 0.92f else (1f - progress).coerceIn(0f, 1f)
  if (fade <= 0.01f) return
  val expand = if (isLiveTip) 0.34f + 0.14f * sin(phase * 12f) else 0.22f + progress * 0.76f
  val ringPulse = if (isLiveTip) 1f + 0.12f * cos(phase * 11f) else 1f

  // Outer prismatic burst glow
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        Color.White.copy(alpha = 0.85f * fade),
        Color(0xFFFF00AA).copy(alpha = 0.55f * fade),
        Color(0xFF00E5FF).copy(alpha = 0.36f * fade),
        Color.Transparent,
      ),
      center = center,
      radius = cellW * (expand + 0.45f) * ringPulse,
    ),
    radius = cellW * (expand + 0.45f) * ringPulse,
    center = center,
  )

  // Concentric prismatic shockwave rings
  drawCircle(
    brush = Brush.sweepGradient(
      colors = listOf(
        Color(0xFFFF1744).copy(alpha = fade),
        Color(0xFFFFEA00).copy(alpha = fade),
        Color(0xFF00E676).copy(alpha = fade),
        Color(0xFF00E5FF).copy(alpha = fade),
        Color(0xFFFF00AA).copy(alpha = fade),
        Color(0xFFFF1744).copy(alpha = fade),
      ),
      center = center,
    ),
    radius = cellW * expand * ringPulse,
    center = center,
    style = Stroke(width = (cellW * 0.075f * fade).coerceAtLeast(1.8f)),
  )
  drawCircle(
    color = Color.White.copy(alpha = fade * 0.88f),
    radius = cellW * (expand * 0.68f) * ringPulse,
    center = center,
    style = Stroke(width = (cellW * 0.042f * fade).coerceAtLeast(1.2f)),
  )

  // Radial rainbow crystal spikes bursting outward
  val spikeCount = 8
  for (i in 0 until spikeCount) {
    val angle = (i * (2.0 * PI / spikeCount)) + (if (isLiveTip) phase * 1.4 else progress * 0.9)
    val t = i.toFloat() / spikeCount
    val col = sampleLaserSpectrum(t)
    val rInner = cellW * (if (isLiveTip) 0.12f else 0.14f + progress * 0.18f)
    val rOuter = cellW * (if (isLiveTip) (0.56f + (i % 2) * 0.22f) else (0.48f + progress * 0.70f + (i % 2) * 0.15f))
    val root = Offset(center.x + (cos(angle) * rInner).toFloat(), center.y + (sin(angle) * rInner).toFloat())
    val tipPt = Offset(center.x + (cos(angle) * rOuter).toFloat(), center.y + (sin(angle) * rOuter).toFloat())
    drawFacetedCrystalBlade(
      root = root,
      tip = tipPt,
      halfWidth = cellW * (0.068f * (0.45f + 0.55f * fade)),
      lightColor = Color.White.copy(alpha = fade),
      midColor = col.copy(alpha = fade),
      deepColor = col.copy(alpha = fade * 0.85f),
    )
  }

  // Scattering crystal shards on hit ticks
  if (!isLiveTip) {
    for (s in 0 until 6) {
      val sAng = s * (PI / 3.0) + 0.35 + progress * 0.6
      val dist = cellW * (0.30f + progress * 0.86f)
      val col = sampleLaserSpectrum(s / 6f)
      val sc = Offset(center.x + (cos(sAng) * dist).toFloat(), center.y + (sin(sAng) * dist).toFloat())
      val dir = Offset(cos(sAng).toFloat(), sin(sAng).toFloat())
      drawFacetedCrystalBlade(
        root = Offset(sc.x - dir.x * cellW * 0.09f, sc.y - dir.y * cellW * 0.09f),
        tip = Offset(sc.x + dir.x * cellW * 0.12f, sc.y + dir.y * cellW * 0.12f),
        halfWidth = cellW * 0.048f * fade,
        lightColor = Color.White.copy(alpha = fade),
        midColor = col.copy(alpha = fade),
        deepColor = col.copy(alpha = fade * 0.8f),
        isDoubleTip = true,
      )
    }
  }

  // Intense white core starburst
  val coreR = cellW * (if (isLiveTip) 0.24f * ringPulse else 0.30f * fade)
  drawCircle(Color.White.copy(alpha = fade * 0.95f), radius = coreR, center = center)
}
