package com.example.ui.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Hardware
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.BoardCell
import com.example.chess.PieceColor
import com.example.studio.CustomAbility
import com.example.studio.CustomMovementProfile
import com.example.studio.CustomPieceModel
import com.example.studio.GridOffset
import com.example.studio.OwnThingsRepository
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CheckCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun MyModelsPanel(
  models: List<CustomPieceModel>,
  ownedAbilities: List<CustomAbility>,
  onRedesignModel: (CustomPieceModel) -> Unit,
  onUpdateFunctionality: (String, CustomMovementProfile, List<String>) -> Unit,
  onDeleteModel: (String) -> Unit,
  onGoToBuilder: () -> Unit,
  onGoToAbilityBuilder: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var expandedModelId by remember { mutableStateOf<String?>(null) }
  var editingFuncModel by remember { mutableStateOf<CustomPieceModel?>(null) }

  if (models.isEmpty()) {
    Box(
      modifier = modifier.fillMaxSize().padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.ViewInAr,
          contentDescription = null,
          tint = AmberGold.copy(alpha = 0.7f),
          modifier = Modifier.size(48.dp),
        )
        Text(
          text = "No Custom Models Yet",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Design a chess piece in Build Piece and export it to see it on a mini chessboard box.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
          onClick = onGoToBuilder,
          colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF1E1608)),
        ) {
          Text("Open Piece Builder")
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
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    models.forEach { model ->
      val isExpanded = expandedModelId == model.id
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
      ) {
        // Model Card with Specialized Mini Chessboard Background Box
        Surface(
          shape =
            if (isExpanded) RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
            else RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(
                if (isExpanded) RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
                else RoundedCornerShape(14.dp)
              )
              .border(
                width = if (isExpanded) 1.5.dp else 1.dp,
                color = if (isExpanded) AmberGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape =
                  if (isExpanded) RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
                  else RoundedCornerShape(14.dp),
              )
              .clickable {
                expandedModelId = if (isExpanded) null else model.id
              }
              .testTag("model_card_${model.id}"),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Specialized Mini Chessboard Box
            Box(
              modifier =
                Modifier
                  .size(72.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(1.5.dp, AmberGold.copy(alpha = 0.75f), RoundedCornerShape(10.dp)),
              contentAlignment = Alignment.Center,
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = size.minDimension / 4f
                val light = Color(0xFFD8C3A5)
                val dark = Color(0xFF5D4635)
                for (r in 0..3) {
                  for (c in 0..3) {
                    drawRect(
                      color = if ((r + c) % 2 == 0) light else dark,
                      topLeft = Offset(c * cell, r * cell),
                      size = Size(cell, cell),
                    )
                  }
                }
                drawCustomPieceParts(
                  parts = model.parts,
                  color = PieceColor.WHITE,
                  boxSize = size.minDimension,
                )
              }
            }

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = model.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Move: ${model.movement.summaryText()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = AmberGold.copy(alpha = 0.16f),
                ) {
                  Text(
                    text = "Arcane Skills: ${model.assignedAbilityIds.size}/3",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AmberGold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
                Text(
                  text = "${model.parts.size} parts",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        // Animated Action Drawer Directly Below Clicked Model
        AnimatedVisibility(
          visible = isExpanded,
          enter = expandVertically(),
          exit = shrinkVertically(),
        ) {
          Surface(
            shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp),
            color = Color(0xFF1F1B17),
            modifier =
              Modifier
                .fillMaxWidth()
                .border(
                  width = 1.dp,
                  color = AmberGold.copy(alpha = 0.55f),
                  shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp),
                )
                .testTag("model_drawer_${model.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = { onRedesignModel(model) },
                modifier = Modifier.weight(1f).testTag("model_redesign_${model.id}"),
              ) {
                Icon(Icons.Rounded.Hardware, contentDescription = "Redesign", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Redesign", fontSize = 11.sp, maxLines = 1)
              }
              OutlinedButton(
                onClick = { editingFuncModel = model },
                modifier = Modifier.weight(1f).testTag("model_functionality_${model.id}"),
              ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Functionality", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Function", fontSize = 11.sp, maxLines = 1)
              }
              OutlinedButton(
                onClick = {
                  expandedModelId = null
                  onDeleteModel(model.id)
                },
                modifier = Modifier.weight(0.9f).testTag("model_delete_${model.id}"),
              ) {
                Icon(
                  Icons.Rounded.Delete,
                  contentDescription = "Delete",
                  tint = CheckCrimson,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Delete", color = CheckCrimson, fontSize = 11.sp, maxLines = 1)
              }
            }
          }
        }
      }
    }
  }

  val targetModel = editingFuncModel
  if (targetModel != null) {
    FunctionalityEditorDialog(
      model = targetModel,
      ownedAbilities = ownedAbilities,
      onSave = { moveProfile, skillIds ->
        onUpdateFunctionality(targetModel.id, moveProfile, skillIds)
        editingFuncModel = null
      },
      onGoToAbilityBuilder = {
        editingFuncModel = null
        onGoToAbilityBuilder()
      },
      onDismiss = { editingFuncModel = null },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FunctionalityEditorDialog(
  model: CustomPieceModel,
  ownedAbilities: List<CustomAbility>,
  onSave: (CustomMovementProfile, List<String>) -> Unit,
  onGoToAbilityBuilder: () -> Unit,
  onDismiss: () -> Unit,
) {
  var profile by remember(model.id) { mutableStateOf(model.movement) }
  var assignedIds by remember(model.id) { mutableStateOf(model.assignedAbilityIds.take(3)) }
  var slideRange by remember(model.id) { mutableIntStateOf(model.movement.maxSlideSteps.coerceIn(1, 7)) }

  val previewSquares = remember(profile) { OwnThingsRepository.computeMovementPreview(profile) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column {
        Text("Functionality · ${model.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
          text = "Customize movement & up to 3 Arcane skills",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Movement Toggles
        Text("Movement Pattern", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          FilterChip(
            selected = profile.slideOrthogonal,
            onClick = { profile = profile.copy(slideOrthogonal = !profile.slideOrthogonal) },
            label = { Text("Ortho Rays", fontSize = 11.sp) },
          )
          FilterChip(
            selected = profile.slideDiagonal,
            onClick = { profile = profile.copy(slideDiagonal = !profile.slideDiagonal) },
            label = { Text("Diag Rays", fontSize = 11.sp) },
          )
          FilterChip(
            selected = profile.knightLeaps,
            onClick = { profile = profile.copy(knightLeaps = !profile.knightLeaps) },
            label = { Text("Knight Jump", fontSize = 11.sp) },
          )
          FilterChip(
            selected = profile.pawnForward,
            onClick = { profile = profile.copy(pawnForward = !profile.pawnForward) },
            label = { Text("Pawn Step", fontSize = 11.sp) },
          )
        }

        if (profile.slideOrthogonal || profile.slideDiagonal) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Ray Range: $slideRange cells", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              OutlinedButton(
                onClick = {
                  slideRange = (slideRange - 1).coerceAtLeast(1)
                  profile = profile.copy(maxSlideSteps = slideRange)
                },
              ) { Text("-") }
              OutlinedButton(
                onClick = {
                  slideRange = (slideRange + 1).coerceAtMost(7)
                  profile = profile.copy(maxSlideSteps = slideRange)
                },
              ) { Text("+") }
            }
          }
        }

        // Interactive 5x5 Custom Step Matrix + Mini 8x8 Preview Side-by-Side
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("5×5 Custom Steps", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              for (dr in -2..2) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                  for (dc in -2..2) {
                    val isCenter = dr == 0 && dc == 0
                    val off = GridOffset(dr, dc)
                    val active = off in profile.stepOffsets
                    Box(
                      modifier =
                        Modifier
                          .size(22.dp)
                          .clip(RoundedCornerShape(4.dp))
                          .background(
                            when {
                              isCenter -> AmberGold
                              active -> Color(0xFF34D399)
                              else -> Color(0xFF2B2520)
                            }
                          )
                          .clickable(enabled = !isCenter) {
                            val next =
                              if (active) profile.stepOffsets - off else profile.stepOffsets + off
                            profile = profile.copy(stepOffsets = next)
                          },
                      contentAlignment = Alignment.Center,
                    ) {
                      if (isCenter) {
                        Text("★", fontSize = 10.sp, color = Color(0xFF1E1608))
                      }
                    }
                  }
                }
              }
            }
          }

          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("8×8 Preview", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(4.dp))
            Box(
              modifier =
                Modifier
                  .size(116.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .border(1.dp, AmberGold.copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = size.minDimension / 8f
                val origin = BoardCell(4, 3)
                for (r in 0..7) {
                  for (c in 0..7) {
                    val sq = BoardCell(r, c)
                    drawRect(
                      color = if ((r + c) % 2 == 0) Color(0xFFD6C2A3) else Color(0xFF6B4E38),
                      topLeft = Offset(c * cell, r * cell),
                      size = Size(cell, cell),
                    )
                    if (sq in previewSquares) {
                      drawCircle(
                        color = Color(0xFF10B981).copy(alpha = 0.85f),
                        radius = cell * 0.25f,
                        center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                      )
                    }
                    if (sq == origin) {
                      drawCircle(
                        color = AmberGold,
                        radius = cell * 0.34f,
                        center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Arcane Variant Skill Assignment (Max 3)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Arcane Skills (${assignedIds.size}/3)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
          Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
        }

        if (ownedAbilities.isEmpty()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "No Owned Abilities yet. Build custom skills in Ability Builder first!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              OutlinedButton(onClick = onGoToAbilityBuilder) {
                Text("Go to Ability Builder", fontSize = 11.sp)
              }
            }
          }
        } else {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ownedAbilities.forEach { ab ->
              val picked = ab.id in assignedIds
              FilterChip(
                selected = picked,
                onClick = {
                  assignedIds =
                    when {
                      picked -> assignedIds - ab.id
                      assignedIds.size < 3 -> assignedIds + ab.id
                      else -> assignedIds
                    }
                },
                label = { Text("${ab.name} (CD:${ab.cooldown})", fontSize = 11.sp) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AmberGold,
                    selectedLabelColor = Color(0xFF1E1608),
                  ),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(profile, assignedIds) },
        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF1E1608)),
        modifier = Modifier.testTag("functionality_save_button"),
      ) {
        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
