package com.example.ui.studio

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.studio.AbilityAccentHue
import com.example.studio.ChessCodeManual
import com.example.studio.CodingFocusMode
import com.example.ui.theme.AmberGold
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CodingManualDialog(
  initialFocusMode: CodingFocusMode = CodingFocusMode.SKILL,
  onInsertSnippet: (String) -> Unit,
  onLoadExample: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedCat by remember(initialFocusMode) {
    mutableStateOf(if (initialFocusMode == CodingFocusMode.MOVEMENT) "Move" else "Skill")
  }
  val categories = listOf("All", "Skill", "Move", "VFX", "Frame", "Time", "Adapt", "Flow")
  val filtered =
    remember(selectedCat) {
      if (selectedCat == "All") ChessCodeManual.entries
      else ChessCodeManual.entries.filter { it.category == selectedCat }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.Code, contentDescription = null, tint = AmberGold)
        Text("Coding Manual (${ChessCodeManual.entries.size} Codes)", fontWeight = FontWeight.Bold)
      }
    },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 430.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          categories.forEach { cat ->
            FilterChip(
              selected = selectedCat == cat,
              onClick = { selectedCat = cat },
              label = { Text(cat, fontSize = 11.sp) },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = AmberGold,
                  selectedLabelColor = Color(0xFF1E1608),
                ),
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Text(
              text = "Focus: craft <skill|movement> · Time: 0-999ms or 0-9999s (at, @time, wait, dur, loop)",
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 10.sp,
              color = Color(0xFF7DD3FC),
            )
            Text(
              text = "Colors: " + AbilityAccentHue.entries.joinToString(", ") { it.name.lowercase() },
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 10.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        filtered.forEach { entry ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                .clickable {
                  onInsertSnippet(entry.snippet)
                  onDismiss()
                },
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = entry.syntax,
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = AmberGold,
                )
                Text(
                  text = entry.category,
                  fontSize = 9.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = Color(0xFF38BDF8),
                )
              }
              Text(
                text = entry.description,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        Text("Skill & Movement Starter Scripts", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        ChessCodeManual.examples.forEach { ex ->
          val badgeColor = if (ex.focusMode == CodingFocusMode.MOVEMENT) Color(0xFF34D399) else AmberGold
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF0E1726),
            modifier =
              Modifier
                .fillMaxWidth()
                .border(1.dp, badgeColor.copy(alpha = 0.42f), RoundedCornerShape(10.dp)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(ex.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                  Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = badgeColor.copy(alpha = 0.16f),
                  ) {
                    Text(
                      text = if (ex.focusMode == CodingFocusMode.MOVEMENT) "Movement" else "Skill",
                      fontSize = 9.sp,
                      fontWeight = FontWeight.Bold,
                      color = badgeColor,
                      modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                  }
                }
                Text(ex.summary, fontSize = 10.sp, color = Color(0xFF94A3B8))
              }
              Spacer(Modifier.width(8.dp))
              OutlinedButton(
                onClick = {
                  onLoadExample(ex.code)
                  onDismiss()
                },
              ) {
                Text("Load", fontSize = 11.sp, color = AmberGold)
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Close", color = AmberGold, fontWeight = FontWeight.Bold)
      }
    },
  )
}
