package com.example.ui.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.studio.AbilityAccentHue
import com.example.studio.AbilityCondition
import com.example.studio.AbilityTargetMode
import com.example.studio.CustomAbility
import com.example.studio.FrameEffectKind
import com.example.studio.SkillDirection
import com.example.studio.TimelineCategory
import com.example.studio.TimelineClip
import com.example.studio.TimelineEffectKind
import com.example.studio.TimelineSkillKind
import com.example.studio.TopToolType
import com.example.studio.defaultLaneForCategory
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CheckCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class PaletteTemplate(
  val id: String,
  val label: String,
  val category: TimelineCategory,
  val skillKind: TimelineSkillKind? = null,
  val effectKind: TimelineEffectKind? = null,
  val frameKind: FrameEffectKind? = null,
  val accentHue: AbilityAccentHue,
) {
  fun toClip(
    startMs: Int,
    laneIndex: Int = defaultLaneForCategory(category),
  ): TimelineClip =
    TimelineClip(
      category = category,
      laneIndex = laneIndex.coerceIn(0, 2),
      skillKind = skillKind,
      effectKind = effectKind,
      frameKind = frameKind,
      startMs = startMs.coerceIn(0, 2400),
      durationMs =
        when {
          effectKind == TimelineEffectKind.GRAB -> 500
          category == TimelineCategory.FRAME_EFFECT -> 220
          category == TimelineCategory.EFFECT -> 400
          else -> 320
        },
      targetCount = 1,
      targetAlly = false,
      rangeSteps = if (skillKind == TimelineSkillKind.FREEZE) 2 else 3,
      speed = 50,
      multiple = 1,
      circleSize = 3,
      grabMode = 1,
      freezePulse = false,
      accentHue = accentHue,
    )
}

internal fun paletteTemplatesForTool(tool: TopToolType): List<PaletteTemplate> =
  when (tool) {
    TopToolType.SKILL ->
      listOf(
        PaletteTemplate("skill_elim", "Elimination", TimelineCategory.SKILL, skillKind = TimelineSkillKind.ELIMINATION, accentHue = AbilityAccentHue.CRIMSON),
        PaletteTemplate("skill_swap", "Swap", TimelineCategory.SKILL, skillKind = TimelineSkillKind.SWAP, accentHue = AbilityAccentHue.GOLD),
        PaletteTemplate("skill_tp", "Teleport", TimelineCategory.SKILL, skillKind = TimelineSkillKind.TELEPORT, accentHue = AbilityAccentHue.CYAN),
        PaletteTemplate("skill_dash", "Dash", TimelineCategory.SKILL, skillKind = TimelineSkillKind.DASH, accentHue = AbilityAccentHue.ORANGE),
        PaletteTemplate("skill_shield", "Shield", TimelineCategory.SKILL, skillKind = TimelineSkillKind.SHIELD, accentHue = AbilityAccentHue.EMERALD),
        PaletteTemplate("skill_pull", "Pull", TimelineCategory.SKILL, skillKind = TimelineSkillKind.PULL, accentHue = AbilityAccentHue.VIOLET),
        PaletteTemplate("skill_freeze", "Freeze", TimelineCategory.SKILL, skillKind = TimelineSkillKind.FREEZE, accentHue = AbilityAccentHue.CYAN),
        PaletteTemplate("skill_stun", "Stun", TimelineCategory.SKILL, skillKind = TimelineSkillKind.STUN, accentHue = AbilityAccentHue.GOLD),
      )

    TopToolType.EFFECT ->
      listOf(
        PaletteTemplate("eff_beam", "Beam", TimelineCategory.EFFECT, effectKind = TimelineEffectKind.BEAM, accentHue = AbilityAccentHue.CYAN),
        PaletteTemplate("eff_pop", "Pop", TimelineCategory.EFFECT, effectKind = TimelineEffectKind.POP, accentHue = AbilityAccentHue.GOLD),
        PaletteTemplate("eff_grab", "Grab", TimelineCategory.EFFECT, effectKind = TimelineEffectKind.GRAB, accentHue = AbilityAccentHue.VIOLET),
        PaletteTemplate("eff_expand", "Expanding Circle", TimelineCategory.EFFECT, effectKind = TimelineEffectKind.EXPANDING_CIRCLE, accentHue = AbilityAccentHue.CYAN),
        PaletteTemplate("eff_encircle", "Encircle", TimelineCategory.EFFECT, effectKind = TimelineEffectKind.ENCIRCLE, accentHue = AbilityAccentHue.GOLD),
        PaletteTemplate("eff_swirl", "Swirl", TimelineCategory.EFFECT, effectKind = TimelineEffectKind.SWIRL, accentHue = AbilityAccentHue.CYAN),
      )

    TopToolType.FRAME_EFFECT ->
      listOf(
        PaletteTemplate("frm_impact", "Impact Frame", TimelineCategory.FRAME_EFFECT, frameKind = FrameEffectKind.IMPACT_FRAME, accentHue = AbilityAccentHue.BLACK),
        PaletteTemplate("frm_invert", "Invert", TimelineCategory.FRAME_EFFECT, frameKind = FrameEffectKind.INVERT, accentHue = AbilityAccentHue.WHITE),
      )
  }

internal fun formatFixedMetricTime(ms: Int): String = "${ms}ms"

/** Packed Configure strip: zero bloat spacing, names + controls only. */
@Composable
internal fun AbilityConfigurePanel(
  clip: TimelineClip?,
  onUpdate: (TimelineClip) -> Unit,
  onDelete: (String) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = clip != null,
    enter = expandVertically(tween(150)) + fadeIn(tween(150)),
    exit = shrinkVertically(tween(130)) + fadeOut(tween(110)),
  ) {
    if (clip != null) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        modifier =
          modifier
            .fillMaxWidth()
            .border(1.dp, AmberGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .testTag("clip_inspector"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          // Top line: Component Name + Time Nudge + Delete + Close (packed, zero extra spacing)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = clip.title,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = if (clip.accentHue == AbilityAccentHue.BLACK) MaterialTheme.colorScheme.onSurface else Color(clip.accentHue.argb),
              maxLines = 1,
            )

            Row(
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              PackedStepperChip(
                label = "Start",
                valueText = "${clip.startMs}",
                onMinus = { onUpdate(clip.copy(startMs = (clip.startMs - 40).coerceAtLeast(0))) },
                onPlus = { onUpdate(clip.copy(startMs = (clip.startMs + 40).coerceAtMost(2400))) },
                testTag = "config_start",
              )
              PackedStepperChip(
                label = "Len",
                valueText = "${clip.durationMs}",
                onMinus = { onUpdate(clip.copy(durationMs = (clip.durationMs - 40).coerceAtLeast(80))) },
                onPlus = { onUpdate(clip.copy(durationMs = (clip.durationMs + 40).coerceAtMost(1200))) },
                testTag = "config_len",
              )
              IconButton(
                onClick = { onDelete(clip.id) },
                modifier = Modifier.size(24.dp).testTag("inspector_delete_clip"),
              ) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CheckCrimson, modifier = Modifier.size(15.dp))
              }
              IconButton(
                onClick = onClose,
                modifier = Modifier.size(24.dp).testTag("inspector_close"),
              ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(15.dp))
              }
            }
          }

          // Specific Packed Controls per Component Type (Name-only, no explanations)
          when {
            clip.category == TimelineCategory.SKILL && clip.skillKind == TimelineSkillKind.ELIMINATION -> {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Targets", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                PackedValueStepper(
                  value = clip.targetCount.coerceIn(1, 6),
                  onMinus = { onUpdate(clip.copy(targetCount = (clip.targetCount - 1).coerceAtLeast(1))) },
                  onPlus = { onUpdate(clip.copy(targetCount = (clip.targetCount + 1).coerceAtMost(6))) },
                  testTag = "config_elim_targets",
                )
              }
            }

            clip.category == TimelineCategory.SKILL && clip.skillKind == TimelineSkillKind.SWAP -> {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Ally", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  PackedBoolChip(
                    label = "True",
                    selected = clip.targetAlly,
                    onClick = { onUpdate(clip.copy(targetAlly = true)) },
                    testTag = "config_swap_ally_true",
                  )
                  PackedBoolChip(
                    label = "False",
                    selected = !clip.targetAlly,
                    onClick = { onUpdate(clip.copy(targetAlly = false)) },
                    testTag = "config_swap_ally_false",
                  )
                }
              }
            }

            clip.category == TimelineCategory.SKILL && clip.skillKind == TimelineSkillKind.TELEPORT -> {
              // Teleport has NO configure controls (debuffed range <= 2 automatic)
            }

            clip.category == TimelineCategory.SKILL && clip.skillKind == TimelineSkillKind.DASH -> {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Range", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                PackedValueStepper(
                  value = clip.rangeSteps.coerceIn(1, 7),
                  onMinus = { onUpdate(clip.copy(rangeSteps = (clip.rangeSteps - 1).coerceAtLeast(1))) },
                  onPlus = { onUpdate(clip.copy(rangeSteps = (clip.rangeSteps + 1).coerceAtMost(7))) },
                  testTag = "config_dash_range",
                )
              }
            }

            clip.category == TimelineCategory.SKILL && clip.skillKind == TimelineSkillKind.SHIELD -> {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Targets", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                PackedValueStepper(
                  value = clip.targetCount.coerceIn(1, 3),
                  onMinus = { onUpdate(clip.copy(targetCount = (clip.targetCount - 1).coerceAtLeast(1))) },
                  onPlus = { onUpdate(clip.copy(targetCount = (clip.targetCount + 1).coerceAtMost(3))) },
                  testTag = "config_shield_targets",
                )
              }
            }

            clip.category == TimelineCategory.SKILL && clip.skillKind == TimelineSkillKind.PULL -> {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Ally", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedBoolChip(
                    label = "True",
                    selected = clip.targetAlly,
                    onClick = { onUpdate(clip.copy(targetAlly = true)) },
                    testTag = "config_pull_ally_true",
                  )
                  PackedBoolChip(
                    label = "False",
                    selected = !clip.targetAlly,
                    onClick = { onUpdate(clip.copy(targetAlly = false)) },
                    testTag = "config_pull_ally_false",
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Throw", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedBoolChip(
                    label = "True",
                    selected = clip.throwBack,
                    onClick = { onUpdate(clip.copy(throwBack = true)) },
                    testTag = "config_pull_throw_true",
                  )
                  PackedBoolChip(
                    label = "False",
                    selected = !clip.throwBack,
                    onClick = { onUpdate(clip.copy(throwBack = false)) },
                    testTag = "config_pull_throw_false",
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Steps", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                PackedValueStepper(
                  value = clip.rangeSteps.coerceIn(1, 3),
                  onMinus = { onUpdate(clip.copy(rangeSteps = (clip.rangeSteps - 1).coerceAtLeast(1))) },
                  onPlus = { onUpdate(clip.copy(rangeSteps = (clip.rangeSteps + 1).coerceAtMost(3))) },
                  testTag = "config_pull_steps",
                )
              }
            }

            clip.category == TimelineCategory.SKILL && clip.skillKind == TimelineSkillKind.FREEZE -> {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Ally", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedBoolChip(
                    label = "True",
                    selected = clip.targetAlly,
                    onClick = { onUpdate(clip.copy(targetAlly = true)) },
                    testTag = "config_freeze_ally_true",
                  )
                  PackedBoolChip(
                    label = "False",
                    selected = !clip.targetAlly,
                    onClick = { onUpdate(clip.copy(targetAlly = false)) },
                    testTag = "config_freeze_ally_false",
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Targets", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedValueStepper(
                    value = clip.targetCount.coerceIn(1, 3),
                    onMinus = { onUpdate(clip.copy(targetCount = (clip.targetCount - 1).coerceAtLeast(1))) },
                    onPlus = { onUpdate(clip.copy(targetCount = (clip.targetCount + 1).coerceAtMost(3))) },
                    testTag = "config_freeze_targets",
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Turns", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                PackedValueStepper(
                  value = clip.rangeSteps.coerceIn(1, 4),
                  onMinus = { onUpdate(clip.copy(rangeSteps = (clip.rangeSteps - 1).coerceAtLeast(1))) },
                  onPlus = { onUpdate(clip.copy(rangeSteps = (clip.rangeSteps + 1).coerceAtMost(4))) },
                  testTag = "config_freeze_turns",
                )
              }
            }

            clip.category == TimelineCategory.SKILL && clip.skillKind == TimelineSkillKind.STUN -> {
              TargetModeDirectionConfigSection(
                clip = clip,
                onUpdate = onUpdate,
                tagPrefix = "config_stun",
              )
            }

            clip.category == TimelineCategory.EFFECT && clip.effectKind == TimelineEffectKind.BEAM -> {
              CompactNineColorRow(
                selected = clip.accentHue,
                onSelect = { onUpdate(clip.copy(accentHue = it)) },
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Speed", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedValueStepper(
                    value = clip.speed,
                    onMinus = { onUpdate(clip.copy(speed = (clip.speed - 10).coerceAtLeast(10))) },
                    onPlus = { onUpdate(clip.copy(speed = (clip.speed + 10).coerceAtMost(200))) },
                    testTag = "config_beam_speed",
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Instant", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedBoolChip(
                    label = "True",
                    selected = clip.instant,
                    onClick = { onUpdate(clip.copy(instant = true)) },
                    testTag = "config_beam_instant_true",
                  )
                  PackedBoolChip(
                    label = "False",
                    selected = !clip.instant,
                    onClick = { onUpdate(clip.copy(instant = false)) },
                    testTag = "config_beam_instant_false",
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Src->Tgt", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedBoolChip(
                    label = "True",
                    selected = clip.sourceToTargetPos,
                    onClick = { onUpdate(clip.copy(sourceToTargetPos = true)) },
                    testTag = "config_beam_srctgt_true",
                  )
                  PackedBoolChip(
                    label = "False",
                    selected = !clip.sourceToTargetPos,
                    onClick = { onUpdate(clip.copy(sourceToTargetPos = false)) },
                    testTag = "config_beam_srctgt_false",
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Multiple", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedValueStepper(
                    value = clip.multiple.coerceIn(1, 6),
                    onMinus = { onUpdate(clip.copy(multiple = (clip.multiple - 1).coerceAtLeast(1))) },
                    onPlus = { onUpdate(clip.copy(multiple = (clip.multiple + 1).coerceAtMost(6))) },
                    testTag = "config_beam_multiple",
                  )
                }
              }
            }

            clip.category == TimelineCategory.EFFECT && clip.effectKind == TimelineEffectKind.POP -> {
              CompactNineColorRow(
                selected = clip.accentHue,
                onSelect = { onUpdate(clip.copy(accentHue = it)) },
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Multiple", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                PackedValueStepper(
                  value = clip.multiple.coerceIn(1, 6),
                  onMinus = { onUpdate(clip.copy(multiple = (clip.multiple - 1).coerceAtLeast(1))) },
                  onPlus = { onUpdate(clip.copy(multiple = (clip.multiple + 1).coerceAtMost(6))) },
                  testTag = "config_pop_multiple",
                )
              }
            }

            clip.category == TimelineCategory.EFFECT && clip.effectKind == TimelineEffectKind.GRAB -> {
              CompactNineColorRow(
                selected = clip.accentHue,
                onSelect = { onUpdate(clip.copy(accentHue = it)) },
              )
              val modeIdx = clip.grabMode.coerceIn(1, 3)
              val modeLabel =
                when (modeIdx) {
                  1 -> "1:Throw"
                  2 -> "2:Pull"
                  else -> "3:Hold"
                }
              val durTenths = (clip.durationMs / 100).coerceIn(1, 20)
              val durLabel = "${durTenths / 10}.${durTenths % 10}s"
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Mode", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedTextStepper(
                    valueText = modeLabel,
                    onMinus = { onUpdate(clip.copy(grabMode = if (modeIdx <= 1) 3 else modeIdx - 1)) },
                    onPlus = { onUpdate(clip.copy(grabMode = if (modeIdx >= 3) 1 else modeIdx + 1)) },
                    testTag = "config_grab_mode",
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Dur", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedTextStepper(
                    valueText = durLabel,
                    onMinus = { onUpdate(clip.copy(durationMs = ((durTenths - 1).coerceAtLeast(1)) * 100)) },
                    onPlus = { onUpdate(clip.copy(durationMs = ((durTenths + 1).coerceAtMost(20)) * 100)) },
                    testTag = "config_grab_duration",
                  )
                }
              }
            }

            clip.category == TimelineCategory.EFFECT && clip.effectKind == TimelineEffectKind.EXPANDING_CIRCLE -> {
              CompactNineColorRow(
                selected = clip.accentHue,
                onSelect = { onUpdate(clip.copy(accentHue = it)) },
              )
              val durTenths = (clip.durationMs / 100).coerceIn(1, 20)
              val durLabel = "${durTenths / 10}.${durTenths % 10}s"
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Dur", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedTextStepper(
                    valueText = durLabel,
                    onMinus = { onUpdate(clip.copy(durationMs = ((durTenths - 1).coerceAtLeast(1)) * 100)) },
                    onPlus = { onUpdate(clip.copy(durationMs = ((durTenths + 1).coerceAtMost(20)) * 100)) },
                    testTag = "config_expand_duration",
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Frozen", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedBoolChip(
                    label = "True",
                    selected = clip.freezePulse,
                    onClick = { onUpdate(clip.copy(freezePulse = true)) },
                    testTag = "config_expand_frozen_true",
                  )
                  PackedBoolChip(
                    label = "False",
                    selected = !clip.freezePulse,
                    onClick = { onUpdate(clip.copy(freezePulse = false)) },
                    testTag = "config_expand_frozen_false",
                  )
                }
              }
            }

            clip.category == TimelineCategory.EFFECT && clip.effectKind == TimelineEffectKind.ENCIRCLE -> {
              CompactNineColorRow(
                selected = clip.accentHue,
                onSelect = { onUpdate(clip.copy(accentHue = it)) },
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Size", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedValueStepper(
                    value = clip.circleSize.coerceIn(1, 6),
                    onMinus = { onUpdate(clip.copy(circleSize = (clip.circleSize - 1).coerceAtLeast(1))) },
                    onPlus = { onUpdate(clip.copy(circleSize = (clip.circleSize + 1).coerceAtMost(6))) },
                    testTag = "config_encircle_size",
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("Speed", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                  PackedValueStepper(
                    value = clip.speed.coerceIn(10, 200),
                    onMinus = { onUpdate(clip.copy(speed = (clip.speed - 10).coerceAtLeast(10))) },
                    onPlus = { onUpdate(clip.copy(speed = (clip.speed + 10).coerceAtMost(200))) },
                    testTag = "config_encircle_speed",
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Target/Self", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  PackedBoolChip(
                    label = "True",
                    selected = clip.toSelf,
                    onClick = { onUpdate(clip.copy(toSelf = true, toTarget = false)) },
                    testTag = "config_encircle_self_true",
                  )
                  PackedBoolChip(
                    label = "False",
                    selected = !clip.toSelf,
                    onClick = { onUpdate(clip.copy(toSelf = false, toTarget = true)) },
                    testTag = "config_encircle_self_false",
                  )
                }
              }
            }

            clip.category == TimelineCategory.EFFECT && clip.effectKind == TimelineEffectKind.SWIRL -> {
              CompactNineColorRow(
                label = "Main",
                selected = clip.accentHue,
                onSelect = { onUpdate(clip.copy(accentHue = it)) },
                testTagPrefix = "inspector_swirl_main",
              )
              CompactNineColorRow(
                label = "Side",
                selected = clip.secondaryAccentHue,
                onSelect = { onUpdate(clip.copy(secondaryAccentHue = it)) },
                testTagPrefix = "inspector_swirl_side",
              )
              TargetModeDirectionConfigSection(
                clip = clip,
                onUpdate = onUpdate,
                tagPrefix = "config_swirl",
              )
            }

            clip.category == TimelineCategory.FRAME_EFFECT && clip.frameKind == FrameEffectKind.IMPACT_FRAME -> {
              CompactNineColorRow(
                selected = clip.accentHue,
                onSelect = { onUpdate(clip.copy(accentHue = it)) },
              )
            }

            clip.category == TimelineCategory.FRAME_EFFECT && clip.frameKind == FrameEffectKind.INVERT -> {
              // Invert needs no extra controls
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TargetModeDirectionConfigSection(
  clip: TimelineClip,
  onUpdate: (TimelineClip) -> Unit,
  tagPrefix: String,
) {
  // 3-way value changer: Near / Target / Random
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text("Mode", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      AbilityTargetMode.entries.forEach { mode ->
        PackedBoolChip(
          label = mode.label,
          selected = clip.targetMode == mode,
          onClick = {
            val clampedQty =
              when (mode) {
                AbilityTargetMode.TARGET -> clip.targetCount.coerceIn(1, 5)
                AbilityTargetMode.RANDOM -> clip.targetCount.coerceIn(1, 10)
                AbilityTargetMode.NEAR -> clip.targetCount.coerceIn(1, 10)
              }
            onUpdate(clip.copy(targetMode = mode, targetCount = clampedQty))
          },
          testTag = "${tagPrefix}_mode_${mode.name.lowercase()}",
        )
      }
    }
  }

  when (clip.targetMode) {
    AbilityTargetMode.NEAR -> {
      // 4-way Direction value changer: Front / Back / Right / Left
      val dirOrder = listOf(SkillDirection.FRONT, SkillDirection.BACK, SkillDirection.RIGHT, SkillDirection.LEFT)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Dir", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
          dirOrder.forEach { dir ->
            PackedBoolChip(
              label = dir.label,
              selected = clip.direction == dir,
              onClick = { onUpdate(clip.copy(direction = dir)) },
              testTag = "${tagPrefix}_dir_${dir.name.lowercase()}",
            )
          }
        }
      }
      // Ranger checkbox (selects directional line range)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          Checkbox(
            checked = clip.isRanger,
            onCheckedChange = { onUpdate(clip.copy(isRanger = it)) },
            colors = CheckboxDefaults.colors(checkedColor = AmberGold, checkmarkColor = Color(0xFF1E1608)),
            modifier = Modifier.size(28.dp).testTag("${tagPrefix}_ranger_checkbox"),
          )
          Text("Ranger", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(
          text = "Range ${clip.rangeSteps.coerceIn(1, 10)}",
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = AmberGold,
        )
      }
      // Range slider (1..10) unlocked for Near / Ranger
      Slider(
        value = clip.rangeSteps.coerceIn(1, 10).toFloat(),
        onValueChange = { onUpdate(clip.copy(rangeSteps = it.roundToInt().coerceIn(1, 10))) },
        valueRange = 1f..10f,
        steps = 8,
        colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold),
        modifier = Modifier.fillMaxWidth().height(26.dp).testTag("${tagPrefix}_range_slider"),
      )
    }

    AbilityTargetMode.RANDOM -> {
      val qty = clip.targetCount.coerceIn(1, 10)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Quantity", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(
          text = "$qty / 10",
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = AmberGold,
        )
      }
      Slider(
        value = qty.toFloat(),
        onValueChange = { onUpdate(clip.copy(targetCount = it.roundToInt().coerceIn(1, 10))) },
        valueRange = 1f..10f,
        steps = 8,
        colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold),
        modifier = Modifier.fillMaxWidth().height(26.dp).testTag("${tagPrefix}_random_qty_slider"),
      )
    }

    AbilityTargetMode.TARGET -> {
      val qty = clip.targetCount.coerceIn(1, 5)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Quantity", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(
          text = "$qty / 5",
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = AmberGold,
        )
      }
      Slider(
        value = qty.toFloat(),
        onValueChange = { onUpdate(clip.copy(targetCount = it.roundToInt().coerceIn(1, 5))) },
        valueRange = 1f..5f,
        steps = 3,
        colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold),
        modifier = Modifier.fillMaxWidth().height(26.dp).testTag("${tagPrefix}_target_qty_slider"),
      )
    }
  }
}

@Composable
private fun CompactNineColorRow(
  selected: AbilityAccentHue,
  onSelect: (AbilityAccentHue) -> Unit,
  label: String = "Color",
  testTagPrefix: String = "inspector_color",
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
      AbilityAccentHue.entries.forEach { hue ->
        val active = hue == selected
        Box(
          modifier =
            Modifier
              .size(18.dp)
              .clip(CircleShape)
              .background(Color(hue.argb))
              .border(
                width = if (active) 2.dp else 1.dp,
                color = if (active) AmberGold else Color.Gray.copy(alpha = 0.6f),
                shape = CircleShape,
              )
              .clickable { onSelect(hue) }
              .testTag("${testTagPrefix}_${hue.name.lowercase()}"),
        )
      }
    }
  }
}

@Composable
private fun PackedValueStepper(
  value: Int,
  onMinus: () -> Unit,
  onPlus: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(7.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    modifier = Modifier.testTag(testTag),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
        contentDescription = "Decrease",
        modifier = Modifier.size(18.dp).clickable(onClick = onMinus).testTag("${testTag}_minus"),
      )
      Text(
        text = "$value",
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
      )
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = "Increase",
        modifier = Modifier.size(18.dp).clickable(onClick = onPlus).testTag("${testTag}_plus"),
      )
    }
  }
}

@Composable
private fun PackedTextStepper(
  valueText: String,
  onMinus: () -> Unit,
  onPlus: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(7.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    modifier = Modifier.testTag(testTag),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
        contentDescription = "Previous",
        modifier = Modifier.size(18.dp).clickable(onClick = onMinus).testTag("${testTag}_minus"),
      )
      Text(
        text = valueText,
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
      )
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = "Next",
        modifier = Modifier.size(18.dp).clickable(onClick = onPlus).testTag("${testTag}_plus"),
      )
    }
  }
}

@Composable
private fun PackedStepperChip(
  label: String,
  valueText: String,
  onMinus: () -> Unit,
  onPlus: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    modifier = Modifier.testTag(testTag),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
        contentDescription = "Decrease $label",
        modifier = Modifier.size(14.dp).clickable(onClick = onMinus),
      )
      Text(
        text = "$label $valueText",
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
      )
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = "Increase $label",
        modifier = Modifier.size(14.dp).clickable(onClick = onPlus),
      )
    }
  }
}

@Composable
private fun PackedBoolChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = if (selected) AmberGold else MaterialTheme.colorScheme.surfaceVariant,
    modifier =
      Modifier
        .clip(RoundedCornerShape(6.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Text(
      text = label,
      fontSize = 10.sp,
      fontWeight = FontWeight.Bold,
      color = if (selected) Color(0xFF1E1608) else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

/** Normal-sized Components scroller with arrow buttons at both ends, placed ABOVE the preview chessboard. */
@Composable
internal fun AbilityComponentsSlider(
  equippedTool: TopToolType,
  onStartDrag: (PaletteTemplate, Offset) -> Unit,
  onUpdateDrag: (Offset) -> Unit,
  onEndDrag: (PaletteTemplate, Offset) -> Unit,
  onCancelDrag: () -> Unit,
  onTapAdd: (PaletteTemplate) -> Unit,
  modifier: Modifier = Modifier,
) {
  val templates = remember(equippedTool) { paletteTemplatesForTool(equippedTool) }
  val scrollState = rememberScrollState()
  val scope = rememberCoroutineScope()
  LaunchedEffect(equippedTool) {
    scrollState.scrollTo(0)
  }

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
        .testTag("components_slider_panel"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = {
          scope.launch {
            scrollState.animateScrollTo((scrollState.value - 220).coerceAtLeast(0))
          }
        },
        enabled = scrollState.value > 0,
        modifier = Modifier.size(34.dp).testTag("components_scroll_left"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
          contentDescription = "Scroll Left",
          tint =
            if (scrollState.value > 0) AmberGold
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
          modifier = Modifier.size(22.dp),
        )
      }

      Row(
        modifier =
          Modifier
            .weight(1f)
            .horizontalScroll(scrollState)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        templates.forEach { tmpl ->
          key(tmpl.id) {
            var chipOriginInWindow by remember { mutableStateOf(Offset.Zero) }
            var lastWinDragPos by remember { mutableStateOf(Offset.Zero) }
            val accent =
              if (tmpl.accentHue == AbilityAccentHue.BLACK) AmberGold
              else Color(tmpl.accentHue.argb)
            Surface(
              shape = RoundedCornerShape(11.dp),
              color = MaterialTheme.colorScheme.surface,
              modifier =
                Modifier
                  .onGloballyPositioned { chipOriginInWindow = it.boundsInWindow().topLeft }
                  .border(1.2.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(11.dp))
                  .clickable { onTapAdd(tmpl) }
                  .pointerInput(tmpl.id) {
                    detectDragGestures(
                      onDragStart = { startOffset ->
                        lastWinDragPos = chipOriginInWindow + startOffset
                        onStartDrag(tmpl, lastWinDragPos)
                      },
                      onDrag = { change, dragAmount ->
                        change.consume()
                        lastWinDragPos += dragAmount
                        onUpdateDrag(lastWinDragPos)
                      },
                      onDragEnd = { onEndDrag(tmpl, lastWinDragPos) },
                      onDragCancel = { onCancelDrag() },
                    )
                  }
                  .testTag("palette_chip_${tmpl.id}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(9.dp)
                      .clip(CircleShape)
                      .background(Color(tmpl.accentHue.argb))
                      .border(0.8.dp, Color.Gray.copy(alpha = 0.5f), CircleShape),
                )
                Text(
                  text = tmpl.label,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }

      IconButton(
        onClick = {
          scope.launch {
            scrollState.animateScrollTo((scrollState.value + 220).coerceAtMost(scrollState.maxValue))
          }
        },
        enabled = scrollState.value < scrollState.maxValue,
        modifier = Modifier.size(34.dp).testTag("components_scroll_right"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
          contentDescription = "Scroll Right",
          tint =
            if (scrollState.value < scrollState.maxValue) AmberGold
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
          modifier = Modifier.size(22.dp),
        )
      }
    }
  }
}

/** Category buttons (Skill / Effect / Frame Effects) placed below Components list and above preview chess. */
@Composable
internal fun AbilityCategoryButtonsBar(
  equippedTool: TopToolType,
  onSelectTool: (TopToolType) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().testTag("toptools_bar"),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    TopToolType.entries.forEach { tool ->
      val isEquipped = equippedTool == tool
      val icon: ImageVector =
        when (tool) {
          TopToolType.SKILL -> Icons.Rounded.Bolt
          TopToolType.EFFECT -> Icons.Rounded.AutoAwesome
          TopToolType.FRAME_EFFECT -> Icons.Rounded.FlashOn
        }
      val expandAnim = remember { Animatable(0f) }
      LaunchedEffect(isEquipped) {
        if (isEquipped) {
          expandAnim.snapTo(0f)
          expandAnim.animateTo(1f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
        } else {
          expandAnim.snapTo(0f)
        }
      }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isEquipped) AmberGold else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        modifier =
          Modifier
            .weight(1f)
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(
              width = if (isEquipped) 1.5.dp else 1.dp,
              color = if (isEquipped) AmberGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
              shape = RoundedCornerShape(10.dp),
            )
            .clickable { onSelectTool(tool) }
            .testTag("toptool_${tool.name.lowercase()}"),
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = tool.label,
            tint = if (isEquipped) Color(0xFF1E1608) else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text(
            text = tool.label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (isEquipped) Color(0xFF1E1608) else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

/** Fixed-metric-time Timeline Track placed directly below the Preview Chess Board. */
@Composable
internal fun AbilityTimelineTrack(
  draftAbility: CustomAbility,
  playheadMs: Int,
  isPlaying: Boolean,
  inspectedClipId: String?,
  dragActiveTemplate: PaletteTemplate?,
  dragWindowPos: Offset,
  onSelectClip: (String?) -> Unit,
  onUpdateDraft: (CustomAbility) -> Unit,
  onScrubPlayhead: (Int?) -> Unit,
  onTimelineBoundsChanged: (Rect) -> Unit,
  modifier: Modifier = Modifier,
) {
  var timelineBounds by remember { mutableStateOf(Rect.Zero) }
  var activeDraggingClipId by remember { mutableStateOf<String?>(null) }
  var liveDragRangeText by remember { mutableStateOf<String?>(null) }

  val timelineSpanMs = remember(draftAbility.timelineClips) {
    maxOf(1200, (draftAbility.timelineClips.maxOfOrNull { it.startMs + it.durationMs } ?: 900) + 180)
  }

  val latestDraft by rememberUpdatedState(draftAbility)
  val latestSpanMs by rememberUpdatedState(timelineSpanMs)
  val latestOnUpdateDraft by rememberUpdatedState(onUpdateDraft)
  val latestOnScrubPlayhead by rememberUpdatedState(onScrubPlayhead)

  fun updateClip(updatedClip: TimelineClip) {
    val updated =
      latestDraft.timelineClips.map { if (it.id == updatedClip.id) updatedClip else it }
        .sortedBy { it.startMs }
    latestOnUpdateDraft(syncAbilitySummaryFlags(latestDraft.copy(timelineClips = updated)))
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
        .testTag("ability_timeline_panel"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // Condition Logos (Target / Random) + Fixed Metric Time label (ms)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Timeline (${timelineSpanMs}ms)",
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = AmberGold,
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ConditionLogoButton(
            icon = Icons.Rounded.GpsFixed,
            label = "Target",
            selected = draftAbility.condition == AbilityCondition.TARGET && !draftAbility.isRandom,
            testTag = "condition_target_button",
            onClick = {
              onUpdateDraft(
                draftAbility.copy(
                  condition = AbilityCondition.TARGET,
                  isSelect = true,
                  isRandom = false,
                )
              )
            },
          )
          ConditionLogoButton(
            icon = Icons.Rounded.Shuffle,
            label = "Random",
            selected = draftAbility.condition == AbilityCondition.RANDOM || draftAbility.isRandom,
            testTag = "condition_random_button",
            onClick = {
              onUpdateDraft(
                draftAbility.copy(
                  condition = AbilityCondition.RANDOM,
                  isSelect = false,
                  isRandom = true,
                )
              )
            },
          )
        }
      }

      val dropHighlight = dragActiveTemplate != null && !timelineBounds.isEmpty && timelineBounds.contains(dragWindowPos)
      val dropPreviewMs =
        if (dropHighlight) {
          val frac = ((dragWindowPos.x - timelineBounds.left) / timelineBounds.width.coerceAtLeast(1f)).coerceIn(0f, 0.94f)
          (((frac * timelineSpanMs) / 10f).roundToInt() * 10).coerceAtLeast(0)
        } else null

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF12141A))
            .border(
              width = if (dropHighlight) 2.dp else 1.dp,
              color = if (dropHighlight) AmberGold else Color.White.copy(alpha = 0.14f),
              shape = RoundedCornerShape(10.dp),
            )
            .onGloballyPositioned {
              val b = it.boundsInWindow()
              timelineBounds = b
              onTimelineBoundsChanged(b)
            }
            .testTag("ability_timeline_track"),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
          // Fixed Metric Time Ruler
          BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val rulerWidthPx = with(LocalDensity.current) { maxWidth.toPx().coerceAtLeast(1f) }
            val latestRulerW by rememberUpdatedState(rulerWidthPx)
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                      onDragStart = { offset ->
                        val ms = ((offset.x / latestRulerW) * latestSpanMs).roundToInt().coerceIn(0, latestSpanMs)
                        liveDragRangeText = formatFixedMetricTime(ms)
                        latestOnScrubPlayhead(ms)
                      },
                      onHorizontalDrag = { change, _ ->
                        change.consume()
                        val ms = ((change.position.x / latestRulerW) * latestSpanMs).roundToInt().coerceIn(0, latestSpanMs)
                        liveDragRangeText = formatFixedMetricTime(ms)
                        latestOnScrubPlayhead(ms)
                      },
                      onDragEnd = {
                        liveDragRangeText = null
                        latestOnScrubPlayhead(null)
                      },
                      onDragCancel = {
                        liveDragRangeText = null
                        latestOnScrubPlayhead(null)
                      },
                    )
                  }
                  .pointerInput(Unit) {
                    detectTapGestures { offset ->
                      val ms = ((offset.x / latestRulerW) * latestSpanMs).roundToInt().coerceIn(0, latestSpanMs)
                      latestOnScrubPlayhead(ms)
                    }
                  }
                  .testTag("timeline_ruler_scrub"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                for (step in 0..4) {
                  val msMark = (timelineSpanMs * step) / 4
                  Text(
                    text = formatFixedMetricTime(msMark),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    color = Color.White.copy(alpha = 0.62f),
                  )
                }
              }
              val liveBadge = liveDragRangeText
              if (liveBadge != null) {
                Text(
                  text = liveBadge,
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  color = AmberGold,
                  modifier = Modifier.align(Alignment.End),
                )
              }
            }
          }

          Spacer(Modifier.height(4.dp))

          // Track Lanes (Horizontal + Vertical Live Dragging)
          BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().height(98.dp),
          ) {
            val trackWidthPx = with(LocalDensity.current) { maxWidth.toPx().coerceAtLeast(1f) }
            val latestTrackW by rememberUpdatedState(trackWidthPx)
            val maxW = maxWidth

            Canvas(
              modifier =
                Modifier
                  .fillMaxSize()
                  .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                      onDragStart = { offset ->
                        val ms = ((offset.x / latestTrackW) * latestSpanMs).roundToInt().coerceIn(0, latestSpanMs)
                        liveDragRangeText = formatFixedMetricTime(ms)
                        latestOnScrubPlayhead(ms)
                      },
                      onHorizontalDrag = { change, _ ->
                        change.consume()
                        val ms = ((change.position.x / latestTrackW) * latestSpanMs).roundToInt().coerceIn(0, latestSpanMs)
                        liveDragRangeText = formatFixedMetricTime(ms)
                        latestOnScrubPlayhead(ms)
                      },
                      onDragEnd = {
                        liveDragRangeText = null
                        latestOnScrubPlayhead(null)
                      },
                      onDragCancel = {
                        liveDragRangeText = null
                        latestOnScrubPlayhead(null)
                      },
                    )
                  },
            ) {
              for (i in 1..3) {
                val x = size.width * i / 4f
                drawLine(Color.White.copy(alpha = 0.08f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
              }
              if (dropPreviewMs != null) {
                val dx = (dropPreviewMs.toFloat() / timelineSpanMs.toFloat()).coerceIn(0f, 1f) * size.width
                drawLine(Color(0xFF22D3EE), Offset(dx, 0f), Offset(dx, size.height), strokeWidth = 2.5f)
              }
              if (isPlaying || playheadMs > 0) {
                val px = (playheadMs.toFloat() / timelineSpanMs.toFloat()).coerceIn(0f, 1f) * size.width
                drawLine(AmberGold, Offset(px, 0f), Offset(px, size.height), strokeWidth = 2.5f)
                drawCircle(AmberGold, radius = 4.5f, center = Offset(px, 4f))
              }
            }

            if (draftAbility.timelineClips.isEmpty()) {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                  text = "Tap or drag components",
                  fontSize = 11.sp,
                  color = Color.White.copy(alpha = 0.45f),
                )
              }
            } else {
              Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                val laneHeightPx = with(LocalDensity.current) { 33.dp.toPx().coerceAtLeast(1f) }
                val latestLaneHeightPx by rememberUpdatedState(laneHeightPx)
                val dropHoverLane =
                  if (dropHighlight && !timelineBounds.isEmpty) {
                    (((dragWindowPos.y - timelineBounds.top) / timelineBounds.height.coerceAtLeast(1f)) * 3f).toInt().coerceIn(0, 2)
                  } else null

                (0..2).forEach { laneIdx ->
                  val laneClips = draftAbility.timelineClips.filter { it.laneIndex.coerceIn(0, 2) == laneIdx }
                  val laneHighlight = dropHoverLane == laneIdx
                  Box(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .height(29.dp)
                        .background(
                          if (laneHighlight) AmberGold.copy(alpha = 0.14f)
                          else Color.White.copy(alpha = 0.03f),
                          RoundedCornerShape(5.dp),
                        )
                        .testTag("timeline_lane_$laneIdx"),
                  ) {
                    Text(
                      text = "L${laneIdx + 1}",
                      fontFamily = JetBrainsMonoFontFamily,
                      fontSize = 8.sp,
                      color = Color.White.copy(alpha = 0.25f),
                      modifier = Modifier.align(Alignment.CenterStart).padding(start = 3.dp),
                    )
                    laneClips.forEach { clip ->
                      key(clip.id) {
                        val currentClip by rememberUpdatedState(clip)
                        var dragInitialStartMs by remember { mutableIntStateOf(0) }
                        var dragInitialLane by remember { mutableIntStateOf(0) }
                        var dragAccumX by remember { mutableFloatStateOf(0f) }
                        var dragAccumY by remember { mutableFloatStateOf(0f) }
                        var resizeInitialDurMs by remember { mutableIntStateOf(0) }
                        var resizeAccumX by remember { mutableFloatStateOf(0f) }

                        val leftDp = maxW * (clip.startMs.toFloat() / timelineSpanMs).coerceIn(0f, 0.90f)
                        val clipFrac = (clip.durationMs.toFloat() / timelineSpanMs).coerceIn(0.11f, 1f)
                        val widthDp = (maxW * clipFrac).coerceAtLeast(52.dp)
                        val clipColor =
                          if (clip.accentHue == AbilityAccentHue.BLACK) Color(0xFF64748B)
                          else Color(clip.accentHue.argb)
                        val selected = clip.id == inspectedClipId
                        val isDraggingThis = clip.id == activeDraggingClipId

                        Surface(
                          shape = RoundedCornerShape(6.dp),
                          color = clipColor.copy(alpha = if (isDraggingThis || selected) 0.48f else 0.25f),
                          modifier =
                            Modifier
                              .offset(x = leftDp)
                              .width(widthDp)
                              .fillMaxHeight()
                              .border(
                                width = if (isDraggingThis || selected) 1.5.dp else 1.dp,
                                color = if (isDraggingThis) AmberGold else if (selected) Color.White else clipColor.copy(alpha = 0.8f),
                                shape = RoundedCornerShape(6.dp),
                              )
                              .clickable { onSelectClip(if (selected) null else clip.id) }
                              .pointerInput(clip.id) {
                                detectDragGestures(
                                  onDragStart = {
                                    dragInitialStartMs = currentClip.startMs
                                    dragInitialLane = currentClip.laneIndex.coerceIn(0, 2)
                                    dragAccumX = 0f
                                    dragAccumY = 0f
                                    activeDraggingClipId = currentClip.id
                                    liveDragRangeText =
                                      "L${dragInitialLane + 1} · ${formatFixedMetricTime(currentClip.startMs)} → ${formatFixedMetricTime(currentClip.startMs + currentClip.durationMs)}"
                                    latestOnScrubPlayhead(currentClip.startMs)
                                  },
                                  onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragAccumX += dragAmount.x
                                    dragAccumY += dragAmount.y
                                    val deltaMs = ((dragAccumX / latestTrackW) * latestSpanMs).roundToInt()
                                    val newStart =
                                      (((dragInitialStartMs + deltaMs) / 10f).roundToInt() * 10)
                                        .coerceIn(0, 2600)
                                    val laneDelta = (dragAccumY / latestLaneHeightPx).roundToInt()
                                    val newLane = (dragInitialLane + laneDelta).coerceIn(0, 2)
                                    if (newStart != currentClip.startMs || newLane != currentClip.laneIndex) {
                                      updateClip(currentClip.copy(startMs = newStart, laneIndex = newLane))
                                    }
                                    liveDragRangeText =
                                      "L${newLane + 1} · ${formatFixedMetricTime(newStart)} → ${formatFixedMetricTime(newStart + currentClip.durationMs)}"
                                    latestOnScrubPlayhead(newStart)
                                  },
                                  onDragEnd = {
                                    activeDraggingClipId = null
                                    liveDragRangeText = null
                                    latestOnScrubPlayhead(null)
                                  },
                                  onDragCancel = {
                                    activeDraggingClipId = null
                                    liveDragRangeText = null
                                    latestOnScrubPlayhead(null)
                                  },
                                )
                              }
                              .testTag("timeline_clip_${clip.id}"),
                        ) {
                          Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                          ) {
                            Row(
                              modifier = Modifier.weight(1f).padding(start = 5.dp, end = 2.dp),
                              verticalAlignment = Alignment.CenterVertically,
                              horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                              Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(clip.accentHue.argb)))
                              Text(
                                text = clip.title,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                              )
                            }
                            Box(
                              modifier =
                                Modifier
                                  .width(12.dp)
                                  .fillMaxHeight()
                                  .background(Color.White.copy(alpha = 0.16f))
                                  .pointerInput("${clip.id}_resize") {
                                    detectHorizontalDragGestures(
                                      onDragStart = {
                                        resizeInitialDurMs = currentClip.durationMs
                                        resizeAccumX = 0f
                                        activeDraggingClipId = currentClip.id
                                        latestOnScrubPlayhead(currentClip.startMs + currentClip.durationMs)
                                      },
                                      onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        resizeAccumX += dragAmount
                                        val deltaMs = ((resizeAccumX / latestTrackW) * latestSpanMs).roundToInt()
                                        val newDur =
                                          (((resizeInitialDurMs + deltaMs) / 10f).roundToInt() * 10)
                                            .coerceIn(80, 1600)
                                        if (newDur != currentClip.durationMs) {
                                          updateClip(currentClip.copy(durationMs = newDur))
                                        }
                                        liveDragRangeText = "Len ${formatFixedMetricTime(newDur)}"
                                        latestOnScrubPlayhead(currentClip.startMs + newDur)
                                      },
                                      onDragEnd = {
                                        activeDraggingClipId = null
                                        liveDragRangeText = null
                                        latestOnScrubPlayhead(null)
                                      },
                                      onDragCancel = {
                                        activeDraggingClipId = null
                                        liveDragRangeText = null
                                        latestOnScrubPlayhead(null)
                                      },
                                    )
                                  }
                                  .testTag("timeline_clip_resize_${clip.id}"),
                            )
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ConditionLogoButton(
  icon: ImageVector,
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(9.dp),
    color = if (selected) AmberGold else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
    modifier =
      Modifier
        .height(30.dp)
        .clip(RoundedCornerShape(9.dp))
        .border(
          width = 1.dp,
          color = if (selected) AmberGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.30f),
          shape = RoundedCornerShape(9.dp),
        )
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (selected) Color(0xFF1E1608) else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = if (selected) Color(0xFF1E1608) else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

internal fun syncAbilitySummaryFlags(ability: CustomAbility): CustomAbility {
  val clips = ability.timelineClips
  val hasImpact =
    clips.any {
      it.category == TimelineCategory.FRAME_EFFECT &&
        it.frameKind == FrameEffectKind.IMPACT_FRAME
    }
  val hasInvert =
    clips.any {
      it.category == TimelineCategory.FRAME_EFFECT &&
        it.frameKind == FrameEffectKind.INVERT
    }
  val primaryHue = clips.lastOrNull()?.accentHue ?: ability.accentHue
  val isRand = ability.condition == AbilityCondition.RANDOM || ability.isRandom
  val firstElim = clips.firstOrNull { it.skillKind == TimelineSkillKind.ELIMINATION }
  return ability.copy(
    iFrames = hasInvert,
    impactFrames = hasImpact,
    accentHue = primaryHue,
    isRandom = isRand,
    isSelect = !isRand,
    selectCount = firstElim?.targetCount?.coerceIn(1, 6) ?: ability.selectCount,
    targetQueenOrKing = false,
  )
}
