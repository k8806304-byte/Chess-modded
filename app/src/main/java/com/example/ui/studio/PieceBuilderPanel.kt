package com.example.ui.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.PieceColor
import com.example.studio.AbilityAccentHue
import com.example.studio.BuilderTool
import com.example.studio.CustomPieceModel
import com.example.studio.CustomPiecePart
import com.example.studio.NormalizedPoint
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CheckCrimson
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class ModelerTool {
  DRAW,
  FILL,
  COLOR,
}

@Composable
fun PieceBuilderPanel(
  draftParts: List<CustomPiecePart>,
  editingModel: CustomPieceModel?,
  onUpdateDraftParts: (List<CustomPiecePart>) -> Unit,
  onClearDraft: () -> Unit,
  onExportModel: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedPartIndex by remember(draftParts.size) {
    mutableIntStateOf(0.coerceAtMost((draftParts.size - 1).coerceAtLeast(0)))
  }
  val safeIndex = selectedPartIndex.coerceIn(0, (draftParts.size - 1).coerceAtLeast(0))
  val activePart = draftParts.getOrNull(safeIndex)
  var activeTool by remember { mutableStateOf<ModelerTool?>(null) }
  var showExportDialog by remember { mutableStateOf(false) }
  var exportName by remember(editingModel?.id) {
    mutableStateOf(editingModel?.name ?: "")
  }

  fun updateActivePart(transform: (CustomPiecePart) -> CustomPiecePart) {
    if (safeIndex !in draftParts.indices) return
    val next = draftParts.toMutableList()
    next[safeIndex] = transform(next[safeIndex])
    onUpdateDraftParts(next)
  }

  val colorPalette = AbilityAccentHue.entries
  val currentColorIdx =
    remember(activePart?.customColorArgb) {
      val idx = colorPalette.indexOfFirst { it.argb == activePart?.customColorArgb }
      if (idx >= 0) idx else 0
    }
  val hasGeometry = draftParts.any { it.points.isNotEmpty() }
  val allFilled = draftParts.isNotEmpty() && draftParts.all { it.filled }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 6.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Compact top strip (Redesign label if editing + Export button)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (editingModel != null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = editingModel.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = AmberGold,
          )
          TextButton(onClick = onClearDraft) {
            Text("New", fontSize = 11.sp)
          }
        }
      } else {
        Spacer(Modifier.width(1.dp))
      }

      Button(
        onClick = {
          exportName = editingModel?.name ?: ""
          showExportDialog = true
        },
        enabled = hasGeometry,
        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF1E1608)),
        modifier = Modifier.testTag("builder_export_button"),
      ) {
        Icon(Icons.Rounded.FileUpload, contentDescription = "Export", modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(if (editingModel != null) "Save" else "Export", fontSize = 12.sp, fontWeight = FontWeight.Bold)
      }
    }

    // 1. TOOLS EXTENSION PANEL (If required: Color 9-color slider OR Draw shape/mirror selector)
    val needsExtension = activeTool == ModelerTool.COLOR || activeTool == ModelerTool.DRAW
    AnimatedVisibility(
      visible = needsExtension && activePart != null,
      enter = expandVertically() + fadeIn(),
      exit = shrinkVertically() + fadeOut(),
    ) {
      if (activePart != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, AmberGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
              .testTag("modeler_tools_extension"),
        ) {
          when (activeTool) {
            ModelerTool.COLOR -> {
              Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Color",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = colorPalette[currentColorIdx].label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AmberGold,
                  )
                }
                Slider(
                  value = currentColorIdx.toFloat(),
                  onValueChange = { raw ->
                    val idx = raw.roundToInt().coerceIn(0, colorPalette.lastIndex)
                    val chosen = colorPalette[idx]
                    updateActivePart { it.copy(customColorArgb = chosen.argb) }
                  },
                  valueRange = 0f..colorPalette.lastIndex.toFloat(),
                  steps = (colorPalette.size - 2).coerceAtLeast(0),
                  colors =
                    SliderDefaults.colors(
                      thumbColor = Color(colorPalette[currentColorIdx].argb),
                      activeTrackColor = AmberGold,
                    ),
                  modifier = Modifier.fillMaxWidth().testTag("modeler_color_slider"),
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  colorPalette.forEachIndexed { idx, hue ->
                    val selected = idx == currentColorIdx && activePart.customColorArgb != null
                    Box(
                      modifier =
                        Modifier
                          .size(24.dp)
                          .clip(CircleShape)
                          .background(Color(hue.argb))
                          .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) AmberGold else Color.Black.copy(alpha = 0.45f),
                            shape = CircleShape,
                          )
                          .clickable {
                            updateActivePart { it.copy(customColorArgb = hue.argb) }
                          }
                          .testTag("modeler_color_${hue.name.lowercase()}"),
                    )
                  }
                }
              }
            }

            ModelerTool.DRAW -> {
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                BuilderTool.entries.forEach { shapeTool ->
                  val active = activePart.tool == shapeTool
                  ModelerExtensionChip(
                    label = shapeTool.label,
                    selected = active,
                    onClick = { updateActivePart { it.copy(tool = shapeTool) } },
                    testTag = "modeler_shape_${shapeTool.name.lowercase()}",
                  )
                }
                ModelerExtensionChip(
                  label = "Mirror X",
                  selected = activePart.mirrored,
                  onClick = { updateActivePart { it.copy(mirrored = !it.mirrored) } },
                  testTag = "modeler_mirror_toggle",
                )
              }
            }

            else -> Unit
          }
        }
      }
    }

    // 2. TOOLS (for your current layer)
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.56f),
      modifier =
        Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.24f), RoundedCornerShape(12.dp))
          .testTag("modeler_tools_bar"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ModelerToolButton(
          icon = Icons.Rounded.Brush,
          label = "Draw",
          selected = activeTool == ModelerTool.DRAW,
          testTag = "modeler_tool_draw",
          onClick = {
            activeTool = if (activeTool == ModelerTool.DRAW) null else ModelerTool.DRAW
          },
        )
        ModelerToolButton(
          icon = Icons.Rounded.FormatColorFill,
          label = "Fill",
          selected = allFilled,
          testTag = "modeler_tool_fill",
          onClick = {
            activeTool = null
            val targetFilled = !allFilled
            onUpdateDraftParts(draftParts.map { it.copy(filled = targetFilled) })
          },
        )
        ModelerToolButton(
          icon = Icons.Rounded.Palette,
          label = "Color",
          selected = activeTool == ModelerTool.COLOR,
          tintOverride = activePart?.customColorArgb?.let { Color(it) },
          testTag = "modeler_tool_color",
          onClick = {
            activeTool = if (activeTool == ModelerTool.COLOR) null else ModelerTool.COLOR
          },
        )
        ModelerToolButton(
          icon = Icons.AutoMirrored.Rounded.Undo,
          label = "Undo",
          selected = false,
          enabled = activePart?.points?.isNotEmpty() == true,
          testTag = "modeler_tool_undo",
          onClick = {
            updateActivePart {
              if (it.points.isNotEmpty()) it.copy(points = it.points.dropLast(1)) else it
            }
          },
        )
      }
    }

    // 3. PREVIEW (100x100 Interactive Canvas)
    val latestParts by rememberUpdatedState(draftParts)
    val latestIdx by rememberUpdatedState(safeIndex)
    var draggingPtIndex by remember { mutableStateOf<Int?>(null) }
    var drawingFreehand by remember { mutableStateOf(false) }

    Box(
      modifier =
        Modifier
          .widthIn(max = 336.dp)
          .fillMaxWidth()
          .aspectRatio(1f)
          .clip(RoundedCornerShape(14.dp))
          .border(1.5.dp, AmberGold.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
          .pointerInput(Unit) {
            detectTapGestures { offset ->
              val boxSize = minOf(size.width, size.height).toFloat().coerceAtLeast(1f)
              val nx = ((offset.x / boxSize) * 100f).coerceIn(4f, 96f)
              val ny = ((offset.y / boxSize) * 100f).coerceIn(4f, 96f)
              val sx = (nx / 5f).roundToInt() * 5f
              val sy = (ny / 5f).roundToInt() * 5f

              val curParts = latestParts.toMutableList()
              val idx = latestIdx
              if (idx !in curParts.indices) return@detectTapGestures
              val part = curParts[idx]
              val newPts =
                if (part.tool == BuilderTool.CIRCLE || part.tool == BuilderTool.BLOCK) {
                  if (part.points.size >= 2) listOf(part.points[0], NormalizedPoint(sx, sy))
                  else part.points + NormalizedPoint(sx, sy)
                } else {
                  part.points + NormalizedPoint(sx, sy)
                }
              curParts[idx] = part.copy(points = newPts)
              onUpdateDraftParts(curParts)
            }
          }
          .pointerInput(Unit) {
            detectDragGestures(
              onDragStart = { offset ->
                val boxSize = minOf(size.width, size.height).toFloat().coerceAtLeast(1f)
                val nx = ((offset.x / boxSize) * 100f).coerceIn(4f, 96f)
                val ny = ((offset.y / boxSize) * 100f).coerceIn(4f, 96f)
                val part = latestParts.getOrNull(latestIdx) ?: return@detectDragGestures
                var bestIdx: Int? = null
                var bestDist = 9f
                part.points.forEachIndexed { i, p ->
                  val d = hypot(p.x - nx, p.y - ny)
                  if (d < bestDist) {
                    bestDist = d
                    bestIdx = i
                  }
                }
                if (bestIdx != null) {
                  draggingPtIndex = bestIdx
                  drawingFreehand = false
                } else if (part.tool == BuilderTool.CURVE || part.tool == BuilderTool.STRAIGHT) {
                  drawingFreehand = true
                  draggingPtIndex = null
                  val sx = (nx / 5f).roundToInt() * 5f
                  val sy = (ny / 5f).roundToInt() * 5f
                  val lastPt = part.points.lastOrNull()
                  if (lastPt == null || hypot(sx - lastPt.x, sy - lastPt.y) >= 4f) {
                    val curParts = latestParts.toMutableList()
                    curParts[latestIdx] = part.copy(points = part.points + NormalizedPoint(sx, sy))
                    onUpdateDraftParts(curParts)
                  }
                } else {
                  draggingPtIndex = null
                  drawingFreehand = false
                }
              },
              onDrag = { change, _ ->
                change.consume()
                val boxSize = minOf(size.width, size.height).toFloat().coerceAtLeast(1f)
                val nx = ((change.position.x / boxSize) * 100f).coerceIn(4f, 96f)
                val ny = ((change.position.y / boxSize) * 100f).coerceIn(4f, 96f)
                val sx = (nx / 5f).roundToInt() * 5f
                val sy = (ny / 5f).roundToInt() * 5f

                val curParts = latestParts.toMutableList()
                val idx = latestIdx
                val part = curParts.getOrNull(idx) ?: return@detectDragGestures
                val ptIdx = draggingPtIndex
                if (ptIdx != null && ptIdx in part.points.indices) {
                  val nextPts = part.points.toMutableList()
                  nextPts[ptIdx] = NormalizedPoint(sx, sy)
                  curParts[idx] = part.copy(points = nextPts)
                  onUpdateDraftParts(curParts)
                } else if (drawingFreehand) {
                  val lastPt = part.points.lastOrNull()
                  if (lastPt == null || hypot(sx - lastPt.x, sy - lastPt.y) >= 8.5f) {
                    curParts[idx] = part.copy(points = part.points + NormalizedPoint(sx, sy))
                    onUpdateDraftParts(curParts)
                  }
                }
              },
              onDragEnd = {
                draggingPtIndex = null
                drawingFreehand = false
              },
              onDragCancel = {
                draggingPtIndex = null
                drawingFreehand = false
              },
            )
          }
          .testTag("piece_builder_canvas"),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val side = minOf(size.width, size.height)
        val cell = side / 4f
        val light = Color(0xFF342D26)
        val dark = Color(0xFF231E1A)
        for (r in 0..3) {
          for (c in 0..3) {
            drawRect(
              color = if ((r + c) % 2 == 0) light else dark,
              topLeft = Offset(c * cell, r * cell),
              size = Size(cell, cell),
            )
          }
        }
        drawLine(
          color = AmberGold.copy(alpha = 0.45f),
          start = Offset(side * 0.5f, 0f),
          end = Offset(side * 0.5f, side),
          strokeWidth = 1.6f,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
        )

        drawCustomPieceParts(
          parts = draftParts,
          color = PieceColor.WHITE,
          boxSize = side,
          highlightPartId = activePart?.id,
          isolateHighlight = false,
        )
      }
    }

    // 4. LAYERS (Small Plus on the top and Small Delete beside it)
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.54f),
      modifier =
        Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.24f), RoundedCornerShape(12.dp))
          .testTag("modeler_layers_panel"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Layers",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = {
                val nextPart =
                  CustomPiecePart(
                    name = "Layer ${draftParts.size + 1}",
                    tool = activePart?.tool ?: BuilderTool.CURVE,
                    customColorArgb = activePart?.customColorArgb,
                    filled = activePart?.filled ?: false,
                    mirrored = true,
                  )
                val next = draftParts + nextPart
                onUpdateDraftParts(next)
                selectedPartIndex = next.lastIndex
              },
              modifier = Modifier.size(28.dp).testTag("builder_add_part"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Add Layer", tint = AmberGold, modifier = Modifier.size(18.dp))
            }
            IconButton(
              onClick = {
                if (draftParts.size > 1) {
                  val next = draftParts.toMutableList().apply { removeAt(safeIndex) }
                  onUpdateDraftParts(next)
                  selectedPartIndex = safeIndex.coerceAtMost(next.lastIndex)
                } else if (draftParts.isNotEmpty()) {
                  onUpdateDraftParts(listOf(draftParts.first().copy(points = emptyList())))
                }
              },
              modifier = Modifier.size(28.dp).testTag("builder_delete_part"),
            ) {
              Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Layer", tint = CheckCrimson, modifier = Modifier.size(17.dp))
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          draftParts.forEachIndexed { idx, part ->
            val selected = idx == safeIndex
            Surface(
              shape = RoundedCornerShape(9.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,
              modifier =
                Modifier
                  .clip(RoundedCornerShape(9.dp))
                  .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) AmberGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.30f),
                    shape = RoundedCornerShape(9.dp),
                  )
                  .clickable { selectedPartIndex = idx }
                  .testTag("body_part_card_$idx"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(26.dp)
                      .clip(RoundedCornerShape(5.dp))
                      .background(Color(0xFF28221D))
                      .border(0.8.dp, AmberGold.copy(alpha = 0.4f), RoundedCornerShape(5.dp)),
                ) {
                  CustomPieceGraphic(
                    parts = listOf(part.copy(visible = true)),
                    color = PieceColor.WHITE,
                  )
                }
                Text(
                  text = part.name,
                  fontSize = 11.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
                Icon(
                  imageVector = if (part.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                  contentDescription = "Visibility",
                  modifier =
                    Modifier
                      .size(15.dp)
                      .clickable {
                        val next = draftParts.toMutableList()
                        next[idx] = part.copy(visible = !part.visible)
                        onUpdateDraftParts(next)
                      },
                )
              }
            }
          }
        }
      }
    }
  }

  if (showExportDialog) {
    AlertDialog(
      onDismissRequest = { showExportDialog = false },
      title = { Text(if (editingModel != null) "Save Model" else "Name Model") },
      text = {
        OutlinedTextField(
          value = exportName,
          onValueChange = { exportName = it },
          singleLine = true,
          label = { Text("Name") },
          modifier = Modifier.fillMaxWidth().testTag("export_piece_name_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val trimmed = exportName.trim()
            if (trimmed.isNotEmpty()) {
              showExportDialog = false
              onExportModel(trimmed)
            }
          },
          enabled = exportName.trim().isNotEmpty(),
          colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF1E1608)),
          modifier = Modifier.testTag("export_piece_confirm"),
        ) {
          Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text("Export")
        }
      },
      dismissButton = {
        TextButton(onClick = { showExportDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun ModelerToolButton(
  icon: ImageVector,
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  enabled: Boolean = true,
  tintOverride: Color? = null,
) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = if (selected) AmberGold else Color.Transparent,
    modifier =
      Modifier
        .height(38.dp)
        .clip(RoundedCornerShape(10.dp))
        .border(
          width = if (selected) 1.dp else 0.8.dp,
          color = if (selected) AmberGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
          shape = RoundedCornerShape(10.dp),
        )
        .clickable(enabled = enabled, onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint =
          when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            selected -> Color(0xFF1E1608)
            tintOverride != null -> tintOverride
            else -> MaterialTheme.colorScheme.onSurface
          },
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color =
          when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            selected -> Color(0xFF1E1608)
            else -> MaterialTheme.colorScheme.onSurface
          },
      )
    }
  }
}

@Composable
private fun ModelerExtensionChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = if (selected) AmberGold else MaterialTheme.colorScheme.surface,
    modifier =
      Modifier
        .clip(RoundedCornerShape(8.dp))
        .border(
          width = 1.dp,
          color = if (selected) AmberGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
          shape = RoundedCornerShape(8.dp),
        )
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Text(
      text = label,
      fontSize = 11.sp,
      fontWeight = FontWeight.SemiBold,
      color = if (selected) Color(0xFF1E1608) else MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
    )
  }
}
