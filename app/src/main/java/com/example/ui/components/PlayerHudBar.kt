package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.chess.MedievalRecruitOption
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.formatResourceTenths
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CheckCrimson
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun PlayerHudBar(
  color: PieceColor,
  isActiveTurn: Boolean,
  isInCheck: Boolean,
  capturedPieceTypes: List<PieceType>,
  materialLead: Int,
  timeMillis: Long?,
  rotated180: Boolean,
  showRotateToggle: Boolean,
  onToggleRotate180: () -> Unit,
  modifier: Modifier = Modifier,
  isMedievalMode: Boolean = false,
  medievalResourceTenths: Int = 0,
  isRecruitMenuOpen: Boolean = false,
  onToggleRecruitMenu: () -> Unit = {},
  onDismissRecruitMenu: () -> Unit = {},
  onSelectRecruitOption: (MedievalRecruitOption) -> Unit = {},
) {
  val (pieceFill, _, _) = pieceColorsFor(color)

  val containerColor by
    animateColorAsState(
      targetValue =
        when {
          isInCheck -> CheckCrimson.copy(alpha = 0.18f)
          isActiveTurn -> MaterialTheme.colorScheme.surfaceVariant
          else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        },
      animationSpec = tween(200),
      label = "hudContainer",
    )

  val borderColor by
    animateColorAsState(
      targetValue =
        when {
          isInCheck -> CheckCrimson
          isActiveTurn -> AmberGold.copy(alpha = 0.85f)
          else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        },
      animationSpec = tween(200),
      label = "hudBorder",
    )

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer { rotationZ = if (rotated180) 180f else 0f }
        .testTag("hud_${color.name.lowercase()}"),
    shape = RoundedCornerShape(12.dp),
    color = containerColor,
    tonalElevation = if (isActiveTurn) 4.dp else 1.dp,
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .border(1.dp, borderColor, RoundedCornerShape(12.dp))
          .padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(28.dp)
              .clip(CircleShape)
              .background(pieceFill.copy(alpha = 0.22f))
              .border(
                width = 1.5.dp,
                color = if (isActiveTurn) AmberGold else MaterialTheme.colorScheme.outline,
                shape = CircleShape,
              )
              .padding(4.dp),
          contentAlignment = Alignment.Center,
        ) {
          ChessPieceGraphic(piece = Piece(color, PieceType.KING))
        }

        Spacer(Modifier.width(8.dp))

        Text(
          text = color.displayName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        if (isInCheck) {
          Spacer(Modifier.width(6.dp))
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(6.dp))
                .background(CheckCrimson)
                .padding(horizontal = 6.dp, vertical = 2.dp)
          ) {
            Text(
              text = stringResource(R.string.status_in_check),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = Color.White,
            )
          }
        } else if (isActiveTurn) {
          Spacer(Modifier.width(6.dp))
          Box(
            modifier = Modifier.size(7.dp).clip(CircleShape).background(AmberGold)
          )
        }

        if (isMedievalMode) {
          Spacer(Modifier.width(8.dp))
          Surface(
            shape = RoundedCornerShape(7.dp),
            color = Color(0xFF292014),
            modifier =
              Modifier.border(1.dp, AmberGold.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                .testTag("medieval_resource_${color.name.lowercase()}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Inventory2,
                contentDescription = "Resource units",
                tint = AmberGold,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = formatResourceTenths(medievalResourceTenths),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFDE68A),
              )
            }
          }

          Spacer(Modifier.width(6.dp))
          Box {
            Surface(
              shape = RoundedCornerShape(7.dp),
              color = if (isActiveTurn) AmberGold else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
              modifier =
                Modifier.clip(RoundedCornerShape(7.dp))
                  .clickable(enabled = isActiveTurn, onClick = onToggleRecruitMenu)
                  .testTag("medieval_recruit_button_${color.name.lowercase()}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = "Recruit",
                  tint = if (isActiveTurn) Color(0xFF1E1608) else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = "Recruit",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color =
                    if (isActiveTurn) Color(0xFF1E1608)
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
              }
            }

            DropdownMenu(
              expanded = isRecruitMenuOpen,
              onDismissRequest = onDismissRecruitMenu,
            ) {
              MedievalRecruitOption.entries.forEach { option ->
                val canAfford = medievalResourceTenths >= option.costTenths
                DropdownMenuItem(
                  enabled = canAfford,
                  onClick = { onSelectRecruitOption(option) },
                  modifier = Modifier.testTag("recruit_option_${option.name.lowercase()}"),
                  leadingIcon = {
                    Box(modifier = Modifier.size(22.dp)) {
                      ChessPieceGraphic(
                        piece = Piece(color, option.pieceType),
                        alpha = if (canAfford) 1f else 0.45f,
                      )
                    }
                  },
                  text = {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = option.label,
                        fontWeight = FontWeight.SemiBold,
                        color =
                          if (canAfford) MaterialTheme.colorScheme.onSurface
                          else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                      )
                      Spacer(Modifier.width(12.dp))
                      Text(
                        text = option.costDisplay,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color =
                          if (canAfford) AmberGold
                          else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                      )
                    }
                  },
                )
              }
            }
          }
        }

        if (capturedPieceTypes.isNotEmpty() || materialLead > 0) {
          Spacer(Modifier.width(8.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(18.dp),
          ) {
            val capturedPieceColor = color.opposite
            val visibleCaptured = capturedPieceTypes.take(7)
            visibleCaptured.forEach { pieceType ->
              Box(modifier = Modifier.size(14.dp)) {
                ChessPieceGraphic(piece = Piece(capturedPieceColor, pieceType))
              }
            }
            if (capturedPieceTypes.size > 7) {
              Text(
                text = "+${capturedPieceTypes.size - 7}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (materialLead > 0) {
              Spacer(Modifier.width(4.dp))
              Text(
                text = "+$materialLead",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = AmberGold,
              )
            }
          }
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        if (showRotateToggle) {
          IconButton(
            onClick = onToggleRotate180,
            modifier =
              Modifier.size(34.dp)
                .minimumInteractiveComponentSize()
                .testTag("toggle_face_to_face_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ScreenRotation,
              contentDescription = "Flip top player orientation",
              tint =
                if (rotated180) AmberGold
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        if (timeMillis != null) {
          Spacer(Modifier.width(4.dp))
          val isLow = timeMillis < 20_000L
          val clockBg =
            when {
              isActiveTurn && isLow -> CheckCrimson
              isActiveTurn -> MaterialTheme.colorScheme.primary
              else -> MaterialTheme.colorScheme.surface
            }
          val clockFg =
            when {
              isActiveTurn && isLow -> Color.White
              isActiveTurn -> MaterialTheme.colorScheme.onPrimary
              else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .background(clockBg)
                .padding(horizontal = 10.dp, vertical = 4.dp)
          ) {
            Text(
              text = formatClock(timeMillis),
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = clockFg,
            )
          }
        }
      }
    }
  }
}

@Composable
fun MultiplayerTurnStrip(
  players: List<PieceColor>,
  currentTurn: PieceColor,
  eliminatedPlayers: Set<PieceColor>,
  inCheckColors: Set<PieceColor>,
  timeRemainingMillis: Map<PieceColor, Long>,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    players.forEach { color ->
      val isEliminated = color in eliminatedPlayers
      val isTurn = color == currentTurn && !isEliminated
      val isCheck = color in inCheckColors && !isEliminated
      val (fillColor, _, _) = pieceColorsFor(color)
      val time = timeRemainingMillis[color]

      Surface(
        modifier = Modifier.weight(1f).testTag("multi_hud_${color.name.lowercase()}"),
        shape = RoundedCornerShape(10.dp),
        color =
          when {
            isEliminated -> MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)
            isCheck -> CheckCrimson.copy(alpha = 0.2f)
            isTurn -> MaterialTheme.colorScheme.surfaceVariant
            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
          },
      ) {
        Row(
          modifier =
            Modifier.border(
                width = if (isTurn) 1.5.dp else 1.dp,
                color =
                  when {
                    isCheck -> CheckCrimson
                    isTurn -> AmberGold
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                  },
                shape = RoundedCornerShape(10.dp),
              )
              .padding(horizontal = 6.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Box(
            modifier =
              Modifier.size(10.dp)
                .clip(CircleShape)
                .background(if (isEliminated) Color.Gray else fillColor)
          )
          Spacer(Modifier.width(5.dp))
          Text(
            text = color.displayName,
            style = MaterialTheme.typography.labelLarge,
            fontSize = 11.sp,
            color =
              if (isEliminated) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
              else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (time != null && !isEliminated) {
            Spacer(Modifier.width(4.dp))
            Text(
              text = formatClock(time),
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 10.sp,
              color = if (isTurn) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

fun formatClock(millis: Long): String {
  val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
  val minutes = totalSeconds / 60L
  val seconds = totalSeconds % 60L
  return if (millis in 1L..19_999L) {
    val tenths = (millis % 1000L) / 100L
    "%d:%02d.%d".format(minutes, seconds, tenths)
  } else {
    "%02d:%02d".format(minutes, seconds)
  }
}
