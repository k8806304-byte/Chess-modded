package com.example.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.studio.CustomAbility
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CheckCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnedAbilitiesPanel(
  abilities: List<CustomAbility>,
  onEditAbility: (CustomAbility) -> Unit,
  onDeleteAbility: (String) -> Unit,
  onGoToBuilder: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (abilities.isEmpty()) {
    Box(
      modifier = modifier.fillMaxSize().padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.AutoAwesome,
          contentDescription = null,
          tint = AmberGold.copy(alpha = 0.7f),
          modifier = Modifier.size(48.dp),
        )
        Text(
          text = "No Owned Abilities Yet",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Craft custom skills with I-Frames, Impact Frames, and targeting rules in Ability Builder.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
          onClick = onGoToBuilder,
          colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF1E1608)),
        ) {
          Text("Open Ability Builder")
        }
      }
    }
    return
  }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    abilities.forEach { ab ->
      val accent = Color(ab.accentHue.argb)
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier =
          Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .testTag("owned_ability_card_${ab.id}"),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(accent))
              Text(
                text = ab.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            Surface(shape = RoundedCornerShape(6.dp), color = AmberGold.copy(alpha = 0.16f)) {
              Text(
                text = "CD: ${ab.cooldown}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = AmberGold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }

          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SkillTagPill(ab.targetingSummary(), accent)
            SkillTagPill("${ab.totalTimelineMs}ms", Color.White.copy(alpha = 0.78f))
            if (ab.timelineClips.isNotEmpty()) {
              SkillTagPill("${ab.timelineClips.size} Timeline Clips", accent)
              ab.timelineClips.take(3).forEach { clip ->
                SkillTagPill(clip.title, Color(clip.accentHue.argb))
              }
            } else {
              SkillTagPill("${ab.patternType.label} · ${ab.effectType.label}", Color.White.copy(alpha = 0.78f))
              if (ab.iFrames) SkillTagPill("I-Frames", Color(0xFFE2E8F0))
              if (ab.impactFrames) SkillTagPill("Impact Frames", AmberGold)
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = { onEditAbility(ab) },
              modifier = Modifier.weight(1f).testTag("edit_owned_ability_${ab.id}"),
            ) {
              Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Test / Edit", fontSize = 11.sp)
            }
            OutlinedButton(
              onClick = { onDeleteAbility(ab.id) },
              modifier = Modifier.weight(0.75f).testTag("delete_owned_ability_${ab.id}"),
            ) {
              Icon(Icons.Rounded.Delete, contentDescription = null, tint = CheckCrimson, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Delete", color = CheckCrimson, fontSize = 11.sp)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SkillTagPill(text: String, tint: Color) {
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = tint.copy(alpha = 0.14f),
  ) {
    Text(
      text = text,
      fontSize = 10.sp,
      fontWeight = FontWeight.Medium,
      color = tint,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}
