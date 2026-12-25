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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.lerp
import com.example.chess.BoardCell
import com.example.chess.HellPathVfxEvent
import com.example.chess.IllusionTriggeredVfxEvent
import com.example.chess.IllusionaryBeamVfxEvent
import com.example.chess.JuggernautEngine
import com.example.chess.JuggernautHitVfxEvent
import com.example.chess.MultiSnapshot
import com.example.chess.OrbDisconnectVfxEvent
import com.example.chess.ScourgeRecoilVfxEvent
import com.example.chess.UnstableOrbVfxEvent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full-board violent VFX overlay for Juggernaut Boss mode:
 * - Unstable Orb: electromagnetic 5x5 containment perimeter, crackling plasma core, corona bolts & forked lightning tendrils
 *   whose thickness and color encode each enemy's randomized 2–6 stun level, plus retracting snap bursts on disconnect
 * - Hell Path: charging afterimage silhouettes, irregular rough fractured magma chasm, branching volcanic cracks,
 *   crushed-blocker eruption + seismic shockwave shove bolts, Scourge fire recoil bursts, and asymmetric fire tiles
 * - Illusionary Beam: rotating prismatic muzzle sigil, ultra-fast annihilation Rainbow 3x3 corridor with traveling shock rings,
 *   diamond prism-shatter bursts on killed enemies, and a strictly temporary rainbow outline hint on new illusions
 * - Boss Hit impact burst & Illusion vanish mirror shatter
 */
@Composable
fun JuggernautVfxOverlay(
  snapshot: MultiSnapshot,
  boardFlipped: Boolean,
  modifier: Modifier = Modifier,
) {
  val orbProgress = remember { Animatable(1f) }
  val disconnectProgress = remember { Animatable(1f) }
  val hellProgress = remember { Animatable(1f) }
  val recoilProgress = remember { Animatable(1f) }
  val beamProgress = remember { Animatable(1f) }
  val illusionFlashProgress = remember { Animatable(1f) }
  val hitProgress = remember { Animatable(1f) }
  val illusionProgress = remember { Animatable(1f) }

  val orbEvent: UnstableOrbVfxEvent? = snapshot.lastUnstableOrbVfx
  val disconnectEvent: OrbDisconnectVfxEvent? = snapshot.lastOrbDisconnectVfx
  val hellEvent: HellPathVfxEvent? = snapshot.lastHellPathVfx
  val recoilEvent: ScourgeRecoilVfxEvent? = snapshot.lastScourgeRecoilVfx
  val beamEvent: IllusionaryBeamVfxEvent? = snapshot.lastIllusionaryBeamVfx
  val hitEvent: JuggernautHitVfxEvent? = snapshot.lastJuggernautHitVfx
  val illusionEvent: IllusionTriggeredVfxEvent? = snapshot.lastIllusionTriggeredVfx

  val hasPersistentTethers = snapshot.activeOrbCell != null && snapshot.orbTetheredCells.isNotEmpty()
  val hasScourgeFire = snapshot.scourgeFireTurns.isNotEmpty()

  val ambientTransition = rememberInfiniteTransition(label = "juggernaut_ambient")
  val ambientPhase by ambientTransition.animateFloat(
    initialValue = 0f,
    targetValue = (2.0 * PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(durationMillis = 1000, easing = LinearEasing), RepeatMode.Restart),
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
  LaunchedEffect(hellEvent?.id) {
    if (hellEvent != null) {
      hellProgress.snapTo(0f)
      hellProgress.animateTo(1f, tween(durationMillis = 780, easing = FastOutSlowInEasing))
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
      // Faster & more violent annihilation blast
      beamProgress.animateTo(1f, tween(durationMillis = 360, easing = FastOutLinearInEasing))
      // Brief rainbow outline hint strictly after the beam, then vanishes permanently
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

  val anyActive =
    hasPersistentTethers ||
      hasScourgeFire ||
      orbProgress.value < 1f ||
      disconnectProgress.value < 1f ||
      hellProgress.value < 1f ||
      recoilProgress.value < 1f ||
      beamProgress.value < 1f ||
      illusionFlashProgress.value < 1f ||
      hitProgress.value < 1f ||
      illusionProgress.value < 1f

  if (!anyActive) return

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

    // 0. Persistent Irregular Violent Scourge Fire fissures & asymmetric randomized flames
    if (hasScourgeFire) {
      snapshot.scourgeFireTurns.forEach { (cell, turns) ->
        val c = centerOf(cell)
        val intensity = (turns / 4f).coerceIn(0.48f, 1f)
        val tileSeed = (hellEvent?.id?.toInt() ?: 7) * 31 + cell.row * 97 + cell.col * 173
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
        alpha = 0.85f,
      )
      drawEnergyOrbCore(
        center = orbPt,
        cellW = cellW,
        phase = phase,
        alpha = 0.96f,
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
          alpha = 0.95f * unstableFlicker,
          seed = idx + tCell.row * 7 + tCell.col * 13,
          highPower = stunLeft >= 4,
        )
        // Crackling energy halo clinging to enemy; thicker violet for Overcharged (4-6), cyan for (2-3)
        val haloColor = if (stunLeft >= 4) Color(0xFFA78BFA) else Color(0xFF38BDF8)
        drawCircle(
          color = haloColor.copy(alpha = 0.82f * unstableFlicker),
          radius = cellW * (0.31f + (stunLeft * 0.015f) + sin(phase * 3.5f + idx) * 0.035f),
          center = dst,
          style = Stroke(width = 2.0f + stunLeft * 0.36f),
        )
        // Tiny orbiting corona sparks on tethered enemy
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

    // 1. Unstable Orb launch animation: propelled plasma ball -> range-2 shockwave -> clinging lightning tendrils
    val op = orbProgress.value
    if (orbEvent != null && op < 1f) {
      val start = centerOf(orbEvent.fromCell)
      val dest = centerOf(orbEvent.orbCell)
      val travelFrac = (op / 0.30f).coerceIn(0f, 1f)
      val orbPos = Offset(start.x + (dest.x - start.x) * travelFrac, start.y + (dest.y - start.y) * travelFrac)
      val fade = if (op < 0.78f) 1f else ((1f - op) / 0.22f).coerceIn(0f, 1f)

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
        cellW = cellW * (0.92f + if (travelFrac >= 1f) 0.18f * sin(op * 26f) else 0f),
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
              radius = cellW * (0.28f + strikeT * 0.22f),
              center = end,
              style = Stroke(width = 3.6f),
            )
          }
        }
      }
    }

    // 1.5 Lightning Tendril Disconnect snap VFX (when stun finishes or enemy moves beyond range 2)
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

    // 2. Hell Path — charging afterimages, irregular rough magma chasm, seismic shockwaves & flying magma shards
    val hp = hellProgress.value
    if (hellEvent != null && hellEvent.path.size >= 2 && hp < 1f) {
      val fade = (1f - hp).coerceIn(0f, 1f)
      val pts = hellEvent.path.map(::centerOf)
      val rng = Random(hellEvent.id * 7919L + 13L)

      val roughPath =
        Path().apply {
          moveTo(pts.first().x, pts.first().y)
          for (i in 1 until pts.size) {
            val prev = pts[i - 1]
            val cur = pts[i]
            val dx = cur.x - prev.x
            val dy = cur.y - prev.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val nx = -dy / len
            val ny = dx / len
            for (k in 1..2) {
              val t = k / 3f + (rng.nextFloat() - 0.5f) * 0.14f
              val jitter = (rng.nextFloat() - 0.5f) * cellW * 0.64f
              lineTo(prev.x + dx * t + nx * jitter, prev.y + dy * t + ny * jitter)
            }
            val endJitter = if (i < pts.lastIndex) (rng.nextFloat() - 0.5f) * cellW * 0.28f else 0f
            lineTo(cur.x + nx * endJitter, cur.y + ny * endJitter)
          }
        }

      // Charging fiery afterimage silhouettes racing down the path
      if (hp < 0.72f) {
        val trailT = (hp / 0.72f).coerceIn(0f, 1f)
        for (ghost in 0..2) {
          val gPos = (trailT - ghost * 0.14f).coerceIn(0f, 1f)
          val segF = gPos * (pts.size - 1)
          val segIdx = segF.toInt().coerceIn(0, pts.lastIndex - 1)
          val localT = segF - segIdx
          val gx = pts[segIdx].x + (pts[segIdx + 1].x - pts[segIdx].x) * localT
          val gy = pts[segIdx].y + (pts[segIdx + 1].y - pts[segIdx].y) * localT
          val gAlpha = (1f - trailT) * (0.65f - ghost * 0.18f)
          drawCircle(
            brush = Brush.radialGradient(
              listOf(Color(0xFFFEF08A).copy(alpha = gAlpha), Color(0xFFEA580C).copy(alpha = gAlpha * 0.6f), Color.Transparent),
              center = Offset(gx, gy),
              radius = cellW * 0.52f,
            ),
            radius = cellW * 0.52f,
            center = Offset(gx, gy),
          )
        }
      }

      // Asymmetric scorched soot splats & branching volcanic fracture cracks
      pts.forEach { pt ->
        val blotR = cellW * (0.44f + rng.nextFloat() * 0.36f)
        drawCircle(
          color = Color(0xFF1C0A0A).copy(alpha = fade * 0.68f),
          radius = blotR,
          center = Offset(pt.x + (rng.nextFloat() - 0.5f) * cellW * 0.35f, pt.y + (rng.nextFloat() - 0.5f) * cellH * 0.35f),
        )
        val branchCount = 2 + rng.nextInt(3)
        repeat(branchCount) {
          val ang = rng.nextDouble(0.0, 2.0 * PI)
          val reach = cellW * (0.48f + rng.nextFloat() * 0.58f)
          val mx = pt.x + (cos(ang) * reach * 0.45).toFloat() + (rng.nextFloat() - 0.5f) * cellW * 0.22f
          val my = pt.y + (sin(ang) * reach * 0.45).toFloat() + (rng.nextFloat() - 0.5f) * cellH * 0.22f
          val ex = pt.x + (cos(ang) * reach).toFloat()
          val ey = pt.y + (sin(ang) * reach).toFloat()
          val sp = Path().apply {
            moveTo(pt.x, pt.y)
            lineTo(mx, my)
            lineTo(ex, ey)
          }
          drawPath(sp, Color(0xFF7F1D1D).copy(alpha = fade * 0.88f), style = Stroke(width = 6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
          drawPath(sp, Color(0xFFFEF08A).copy(alpha = fade * 0.88f), style = Stroke(width = 1.9f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
        }
      }

      drawPath(roughPath, Color(0xFF450A0A).copy(alpha = fade * 0.90f), style = Stroke(width = cellW * 1.28f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
      drawPath(roughPath, Color(0xFFDC2626).copy(alpha = fade * 0.86f), style = Stroke(width = cellW * 0.86f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
      drawPath(roughPath, Color(0xFFF97316).copy(alpha = fade * 0.94f), style = Stroke(width = cellW * 0.44f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
      drawPath(roughPath, Color(0xFFFEF08A).copy(alpha = fade * 0.98f), style = Stroke(width = cellW * 0.14f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))

      // Chaotic irregular ember shards erupting along the rough trail
      pts.forEach { pt ->
        repeat(8) {
          val ang = rng.nextDouble(0.0, 2.0 * PI)
          val dist = cellW * (0.20f + hp * (0.48f + rng.nextFloat() * 0.88f))
          drawCircle(
            color = (if (rng.nextBoolean()) Color(0xFFFACC15) else Color(0xFFEF4444)).copy(alpha = fade),
            radius = cellW * (0.036f + rng.nextFloat() * 0.052f) * fade + 1f,
            center = Offset(pt.x + (cos(ang) * dist).toFloat(), pt.y + (sin(ang) * dist).toFloat()),
          )
        }
      }

      // Seismic shockwave push bolts onto adjacent shoved enemies
      hellEvent.shovedCells.forEach { (fromS, toS) ->
        val sPt = centerOf(fromS)
        val ePt = centerOf(toS)
        drawLine(
          color = Color(0xFFFB923C).copy(alpha = fade * 0.9f),
          start = sPt,
          end = ePt,
          strokeWidth = cellW * 0.16f * fade + 2f,
          cap = StrokeCap.Round,
        )
        drawCircle(
          color = Color(0xFFFDE047).copy(alpha = fade * 0.85f),
          radius = cellW * (0.24f + hp * 0.35f),
          center = ePt,
          style = Stroke(width = 3.2f * fade + 1f),
        )
      }

      // Blocker crush shockwave on intended last cell
      hellEvent.crushedCell?.let { cc ->
        val cpt = centerOf(cc)
        drawCircle(color = Color(0xFFDC2626).copy(alpha = fade * 0.62f), radius = cellW * (0.38f + hp * 1.32f), center = cpt)
        drawCircle(color = Color(0xFFFEF08A).copy(alpha = fade), radius = cellW * (0.28f + hp * 1.02f), center = cpt, style = Stroke(width = 7.5f * fade + 1.5f))
        for (s in 0 until 10) {
          val ang = s * (PI / 5.0) + hp * 1.2
          val r0 = cellW * (0.18f + hp * 0.4f)
          val r1 = cellW * (0.42f + hp * 1.1f)
          drawLine(
            color = Color(0xFFFACC15).copy(alpha = fade),
            start = Offset(cpt.x + (cos(ang) * r0).toFloat(), cpt.y + (sin(ang) * r0).toFloat()),
            end = Offset(cpt.x + (cos(ang) * r1).toFloat(), cpt.y + (sin(ang) * r1).toFloat()),
            strokeWidth = 3.5f * fade + 1f,
            cap = StrokeCap.Round,
          )
        }
      }
    }

    // 2.5 Scourge Fire Recoil eruption when an enemy walks onto fire and bounces 1 cell away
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

    // 3. Illusionary Beam — rotating prismatic sigil + ultra-fast annihilation Rainbow 3x3 beam + traveling shock rings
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

      // Peak discharge flash backdrop tint
      if (bp < 0.26f) {
        val flashAlpha = (1f - bp / 0.26f) * 0.30f
        drawRect(color = Color.White.copy(alpha = flashAlpha), size = size)
      }

      // Rotating octagonal prismatic muzzle sigil under Juggernaut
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
      // Outer violent 7-band rainbow blast sheath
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

      // Traveling prismatic shockwave rings surging down the beam corridor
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

      // 6 chaotic jagged annihilation arcs tearing along the beam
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

      // Blinding white-hot laser core + muzzle explosion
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

      // Annihilation diamond prism-shatter bursts over every killed enemy (3–5)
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

    // Brief rainbow outline hint strictly during the beam & short fade right after (never persists on future turns!)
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

    // 4. Boss Hit impact ring + shard flash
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

    // 5. Illusion vanished mirror-shatter burst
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
  // Outer plasma corona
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
  // Counter-rotating electric orbital arcs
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
  // Surface corona bolts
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

  // Secondary clinging sub-tendril fork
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

/** Draws an organic, irregular rough Scourge fire tile with randomized asymmetric flame tongues and scorched cracks. */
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

  // Irregular overflowing magma blotch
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

  // Irregular rough scorched floor cracks (randomized angles, lengths, kinks)
  val crackCount = 3 + rng.nextInt(3)
  repeat(crackCount) {
    val ang = rng.nextDouble(0.0, 2.0 * PI)
    val len1 = cellW * (0.16f + rng.nextFloat() * 0.18f)
    val len2 = len1 + cellW * (0.18f + rng.nextFloat() * 0.28f)
    val bend = (rng.nextFloat() - 0.5f) * 0.7f
    val mx = heatCenter.x + (cos(ang) * len1).toFloat()
    val my = heatCenter.y + (sin(ang) * len1).toFloat()
    val ex = heatCenter.x + (cos(ang + bend) * len2).toFloat()
    val ey = heatCenter.y + (sin(ang + bend) * len2).toFloat()
    val crack = Path().apply {
      moveTo(heatCenter.x, heatCenter.y)
      lineTo(mx, my)
      lineTo(ex, ey)
    }
    drawPath(crack, Color(0xFF450A0A).copy(alpha = 0.85f * intensity), style = Stroke(width = 4.5f, cap = StrokeCap.Butt))
    drawPath(crack, Color(0xFFFACC15).copy(alpha = 0.88f * intensity), style = Stroke(width = 1.6f, cap = StrokeCap.Butt))
  }

  // Asymmetric randomized spiked flame tongues with skewed lean
  val flameCount = 3 + rng.nextInt(3)
  repeat(flameCount) { idx ->
    val fx = center.x + (rng.nextFloat() - 0.5f) * cellW * 0.72f
    val baseY = center.y + cellH * (0.20f + rng.nextFloat() * 0.22f)
    val w = cellW * (0.09f + rng.nextFloat() * 0.10f)
    val lean = (rng.nextFloat() - 0.5f) * cellW * 0.28f
    val rawH = cellH * (0.28f + rng.nextFloat() * 0.36f)
    val spikeH = rawH * (0.78f + 0.28f * sin(phase * (4.0f + idx * 0.9f) + idx * 1.7f)) * intensity
    val flame = Path().apply {
      moveTo(fx - w, baseY)
      lineTo(fx + lean * 0.45f - w * 0.25f, baseY - spikeH * 0.65f)
      lineTo(fx + lean, baseY - spikeH * 1.35f)
      lineTo(fx + lean * 0.3f + w * 0.35f, baseY - spikeH * 0.5f)
      lineTo(fx + w, baseY)
      close()
    }
    drawPath(flame, (if (idx % 2 == 0) Color(0xFFDC2626) else Color(0xFFEA580C)).copy(alpha = 0.80f * intensity))
    drawLine(
      color = Color(0xFFFEF08A).copy(alpha = 0.90f * intensity),
      start = Offset(fx, baseY - 1f),
      end = Offset(fx + lean * 0.7f, baseY - spikeH * 0.92f),
      strokeWidth = 2.0f,
      cap = StrokeCap.Round,
    )
  }

  // Rising erratic micro-ember specks
  repeat(3) { e ->
    val drift = (phase / (2f * PI.toFloat()) + e * 0.33f) % 1f
    val ex = center.x + (rng.nextFloat() - 0.5f) * cellW * 0.76f + sin(phase * 3f + e) * 3f
    val ey = center.y + cellH * 0.30f - drift * cellH * 0.85f
    drawCircle(
      color = Color(0xFFFDE047).copy(alpha = (1f - drift) * 0.9f * intensity),
      radius = (1.5f + rng.nextFloat() * 1.8f) * intensity,
      center = Offset(ex, ey),
    )
  }
}
