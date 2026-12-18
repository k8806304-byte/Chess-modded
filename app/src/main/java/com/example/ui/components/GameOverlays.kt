package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.example.R
import com.example.chess.GameMode
import com.example.chess.GameResult
import com.example.chess.MultiSnapshot
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BoardThemeOption
import com.example.viewmodel.BoardViewMode
import com.example.viewmodel.PendingPromotion
import com.example.viewmodel.SettingsMenuAnimation
import com.example.viewmodel.TimeControlOption

@Composable
fun PromotionDialog(
  promotion: PendingPromotion,
  rotated180: Boolean,
  onSelect: (PieceType) -> Unit,
  onDismiss: () -> Unit,
) {
  val choices = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 8.dp,
      modifier = Modifier.graphicsLayer { rotationZ = if (rotated180) 180f else 0f },
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = stringResource(R.string.promotion_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          choices.forEach { pieceType ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier =
                Modifier.size(58.dp)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable { onSelect(pieceType) }
                  .testTag("promote_${pieceType.name.lowercase()}"),
            ) {
              Box(modifier = Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                ChessPieceGraphic(piece = Piece(promotion.color, pieceType))
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun GameResultBanner(
  snapshot: MultiSnapshot,
  onPlayAgain: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenOverview: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  if (!snapshot.isTerminal) return

  val s2Result = snapshot.snapshot2P?.result
  val (title, isWin) =
    when {
      s2Result is GameResult.Checkmate ->
        "${s2Result.winner.displayName} Wins · Checkmate" to true
      s2Result is GameResult.Timeout ->
        "${s2Result.winner.displayName} Wins · Time Out" to true
      s2Result is GameResult.Resignation ->
        "${s2Result.winner.displayName} Wins · Resignation" to true
      s2Result == GameResult.Stalemate -> stringResource(R.string.status_stalemate) to false
      s2Result == GameResult.InsufficientMaterial ->
        stringResource(R.string.status_insufficient_material) to false
      s2Result == GameResult.FiftyMoveRule -> stringResource(R.string.status_fifty_move) to false
      s2Result == GameResult.ThreefoldRepetition ->
        stringResource(R.string.status_threefold) to false
      s2Result == GameResult.DrawAgreed -> stringResource(R.string.status_draw_agreed) to false
      snapshot.winner != null -> "${snapshot.winner.displayName} Wins!" to true
      else -> "Draw" to false
    }

  Surface(
    modifier = modifier.fillMaxWidth().testTag("game_result_banner"),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.primaryContainer,
    tonalElevation = 6.dp,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .border(1.5.dp, AmberGold, RoundedCornerShape(14.dp))
          .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(
          imageVector = if (isWin) Icons.Rounded.EmojiEvents else Icons.Rounded.Handshake,
          contentDescription = null,
          tint = AmberGold,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = onOpenOverview,
          modifier = Modifier.testTag("result_overview_button"),
        ) {
          Text("Overview")
        }
        TextButton(
          onClick = onOpenSettings,
          modifier = Modifier.testTag("result_setup_button"),
        ) {
          Text(stringResource(R.string.action_settings))
        }
        Button(
          onClick = onPlayAgain,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = AmberGold,
              contentColor = Color(0xFF1E1608),
            ),
          modifier = Modifier.testTag("play_again_button"),
        ) {
          Text(stringResource(R.string.play_again))
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGameBottomSheet(
  currentGameMode: GameMode,
  currentArcaneMode: Boolean,
  earlyAccessEnabled: Boolean,
  currentMenuAnimation: SettingsMenuAnimation,
  currentMode: BoardViewMode,
  currentTheme: BoardThemeOption,
  currentTimeControl: TimeControlOption,
  canUndo: Boolean,
  onUndo: () -> Unit,
  onRestart: () -> Unit,
  onSelectGameMode: (GameMode) -> Unit,
  onToggleArcaneMode: (Boolean) -> Unit,
  onToggleEarlyAccess: (Boolean) -> Unit,
  onSelectMenuAnimation: (SettingsMenuAnimation) -> Unit,
  onOpenOwnThings: () -> Unit,
  onOpenCoding: () -> Unit = {},
  onOpenBrilliantTutorial: () -> Unit = {},
  onSelectMode: (BoardViewMode) -> Unit,
  onSelectTheme: (BoardThemeOption) -> Unit,
  onStartMatch: (TimeControlOption) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    SettingsMenuContent(
      currentGameMode = currentGameMode,
      currentArcaneMode = currentArcaneMode,
      earlyAccessEnabled = earlyAccessEnabled,
      currentMenuAnimation = currentMenuAnimation,
      currentMode = currentMode,
      currentTheme = currentTheme,
      currentTimeControl = currentTimeControl,
      canUndo = canUndo,
      showCloseButton = false,
      onUndo = onUndo,
      onRestart = onRestart,
      onSelectGameMode = onSelectGameMode,
      onToggleArcaneMode = onToggleArcaneMode,
      onToggleEarlyAccess = onToggleEarlyAccess,
      onSelectMenuAnimation = onSelectMenuAnimation,
      onOpenOwnThings = onOpenOwnThings,
      onOpenCoding = onOpenCoding,
      onOpenBrilliantTutorial = onOpenBrilliantTutorial,
      onSelectMode = onSelectMode,
      onSelectTheme = onSelectTheme,
      onStartMatch = onStartMatch,
      onDismiss = onDismiss,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
    )
  }
}

@Composable
fun SidewaysSettingsDrawer(
  visible: Boolean,
  currentGameMode: GameMode,
  currentArcaneMode: Boolean,
  earlyAccessEnabled: Boolean,
  currentMenuAnimation: SettingsMenuAnimation,
  currentMode: BoardViewMode,
  currentTheme: BoardThemeOption,
  currentTimeControl: TimeControlOption,
  canUndo: Boolean,
  onUndo: () -> Unit,
  onRestart: () -> Unit,
  onSelectGameMode: (GameMode) -> Unit,
  onToggleArcaneMode: (Boolean) -> Unit,
  onToggleEarlyAccess: (Boolean) -> Unit,
  onSelectMenuAnimation: (SettingsMenuAnimation) -> Unit,
  onOpenOwnThings: () -> Unit,
  onOpenCoding: () -> Unit = {},
  onOpenBrilliantTutorial: () -> Unit = {},
  onSelectMode: (BoardViewMode) -> Unit,
  onSelectTheme: (BoardThemeOption) -> Unit,
  onStartMatch: (TimeControlOption) -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(enabled = visible) { onDismiss() }

  Box(modifier = Modifier.fillMaxSize().zIndex(60f)) {
    AnimatedVisibility(
      visible = visible,
      enter = fadeIn(tween(220)),
      exit = fadeOut(tween(180)),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) {
              onDismiss()
            }
      )
    }

    AnimatedVisibility(
      visible = visible,
      enter = slideInHorizontally(tween(260)) { it } + fadeIn(tween(180)),
      exit = slideOutHorizontally(tween(220)) { it } + fadeOut(tween(160)),
      modifier = Modifier.align(Alignment.CenterEnd),
    ) {
      Surface(
        shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 10.dp,
        shadowElevation = 18.dp,
        modifier =
          Modifier.fillMaxHeight()
            .widthIn(min = 290.dp, max = 356.dp)
            .fillMaxWidth(0.86f)
            .border(
              1.dp,
              AmberGold.copy(alpha = 0.25f),
              RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
            )
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) {}
            .testTag("settings_sideways_drawer"),
      ) {
        SettingsMenuContent(
          currentGameMode = currentGameMode,
          currentArcaneMode = currentArcaneMode,
          earlyAccessEnabled = earlyAccessEnabled,
          currentMenuAnimation = currentMenuAnimation,
          currentMode = currentMode,
          currentTheme = currentTheme,
          currentTimeControl = currentTimeControl,
          canUndo = canUndo,
          showCloseButton = true,
          onUndo = onUndo,
          onRestart = onRestart,
          onSelectGameMode = onSelectGameMode,
          onToggleArcaneMode = onToggleArcaneMode,
          onToggleEarlyAccess = onToggleEarlyAccess,
          onSelectMenuAnimation = onSelectMenuAnimation,
          onOpenOwnThings = onOpenOwnThings,
          onOpenCoding = onOpenCoding,
          onOpenBrilliantTutorial = onOpenBrilliantTutorial,
          onSelectMode = onSelectMode,
          onSelectTheme = onSelectTheme,
          onStartMatch = onStartMatch,
          onDismiss = onDismiss,
          modifier =
            Modifier.fillMaxSize()
              .windowInsetsPadding(WindowInsets.safeDrawing)
              .padding(horizontal = 18.dp, vertical = 14.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsMenuContent(
  currentGameMode: GameMode,
  currentArcaneMode: Boolean,
  earlyAccessEnabled: Boolean,
  currentMenuAnimation: SettingsMenuAnimation,
  currentMode: BoardViewMode,
  currentTheme: BoardThemeOption,
  currentTimeControl: TimeControlOption,
  canUndo: Boolean,
  showCloseButton: Boolean,
  onUndo: () -> Unit,
  onRestart: () -> Unit,
  onSelectGameMode: (GameMode) -> Unit,
  onToggleArcaneMode: (Boolean) -> Unit,
  onToggleEarlyAccess: (Boolean) -> Unit,
  onSelectMenuAnimation: (SettingsMenuAnimation) -> Unit,
  onOpenOwnThings: () -> Unit,
  onOpenCoding: () -> Unit,
  onOpenBrilliantTutorial: () -> Unit,
  onSelectMode: (BoardViewMode) -> Unit,
  onSelectTheme: (BoardThemeOption) -> Unit,
  onStartMatch: (TimeControlOption) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var gamemodeMenuExpanded by rememberSaveable { mutableStateOf(false) }
  var themeMenuExpanded by rememberSaveable { mutableStateOf(false) }

  Column(
    modifier = modifier.verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // 1. Settings Title Header
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = stringResource(R.string.action_settings),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.SemiBold,
        )
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text = com.example.BuildConfig.VERSION_NAME,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = AmberGold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }

      if (showCloseButton) {
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_close_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cancel),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // 2. Early Access directly below the Settings title (no descriptive info)
    Surface(
      shape = RoundedCornerShape(12.dp),
      color =
        if (earlyAccessEnabled) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .border(
            width = if (earlyAccessEnabled) 1.5.dp else 1.dp,
            color =
              if (earlyAccessEnabled) AmberGold
              else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
            shape = RoundedCornerShape(12.dp),
          )
          .clickable { onToggleEarlyAccess(!earlyAccessEnabled) }
          .testTag("settings_early_access_toggle"),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Science,
              contentDescription = null,
              tint = if (earlyAccessEnabled) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Early Access",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Switch(
            checked = earlyAccessEnabled,
            onCheckedChange = onToggleEarlyAccess,
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF1E1608),
                checkedTrackColor = AmberGold,
              ),
          )
        }

        if (earlyAccessEnabled) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = onOpenOwnThings,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = AmberGold,
                  contentColor = Color(0xFF1E1608),
                ),
              modifier = Modifier.weight(1f).testTag("settings_own_things_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(5.dp))
              Text("Own Things", maxLines = 1, fontSize = 12.sp)
            }
            Button(
              onClick = onOpenCoding,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = Color(0xFF0EA5E9),
                  contentColor = Color(0xFF041421),
                ),
              modifier = Modifier.weight(1f).testTag("settings_coding_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Code,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(5.dp))
              Text("Coding", maxLines = 1, fontSize = 12.sp)
            }
          }
        }
      }
    }

    // 3. Quick Match Actions: Restart & Undo
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Button(
        onClick = onRestart,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = AmberGold,
            contentColor = Color(0xFF1E1608),
          ),
        modifier = Modifier.weight(1f).testTag("settings_restart_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.action_restart))
      }

      OutlinedButton(
        onClick = onUndo,
        enabled = canUndo,
        modifier = Modifier.weight(1f).testTag("settings_undo_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.Undo,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.action_undo))
      }
    }

    // 4. Menu Animation: Default vs Sideways
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
      modifier =
        Modifier.fillMaxWidth()
          .border(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            RoundedCornerShape(12.dp),
          ),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "Menu Animation",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SettingsMenuAnimation.entries.forEach { anim ->
            val selected = anim == currentMenuAnimation
            if (selected) {
              Button(
                onClick = { onSelectMenuAnimation(anim) },
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = AmberGold,
                    contentColor = Color(0xFF1E1608),
                  ),
                modifier =
                  Modifier.weight(1f)
                    .testTag("settings_menu_animation_${anim.name.lowercase()}"),
              ) {
                Text(anim.label, maxLines = 1)
              }
            } else {
              OutlinedButton(
                onClick = { onSelectMenuAnimation(anim) },
                modifier =
                  Modifier.weight(1f)
                    .testTag("settings_menu_animation_${anim.name.lowercase()}"),
              ) {
                Text(anim.label, maxLines = 1)
              }
            }
          }
        }
      }
    }

    // 5. Gamemode Menu (Expandable)
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
      modifier =
        Modifier.fillMaxWidth()
          .border(
            1.dp,
            if (gamemodeMenuExpanded) AmberGold.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            RoundedCornerShape(14.dp),
          ),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clickable { gamemodeMenuExpanded = !gamemodeMenuExpanded }
              .padding(horizontal = 14.dp, vertical = 12.dp)
              .testTag("settings_gamemode_menu"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Gamepad,
              contentDescription = null,
              tint = AmberGold,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Gamemode Menu",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text = currentGameMode.label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = AmberGold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
            Icon(
              imageVector =
                if (gamemodeMenuExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        AnimatedVisibility(
          visible = gamemodeMenuExpanded,
          enter = expandVertically(tween(200)) + fadeIn(tween(180)),
          exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            val rows = GameMode.entries.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              rows.forEach { rowModes ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  rowModes.forEach { gm ->
                    val selected = gm == currentGameMode
                    if (selected) {
                      Button(
                        onClick = { onSelectGameMode(gm) },
                        colors =
                          ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = Color(0xFF1E1608),
                          ),
                        modifier =
                          Modifier.weight(1f).testTag("gamemode_${gm.name.lowercase()}"),
                      ) {
                        Text(gm.label, maxLines = 1, fontSize = 12.sp)
                      }
                    } else {
                      OutlinedButton(
                        onClick = { onSelectGameMode(gm) },
                        modifier =
                          Modifier.weight(1f).testTag("gamemode_${gm.name.lowercase()}"),
                      ) {
                        Text(gm.label, maxLines = 1, fontSize = 12.sp)
                      }
                    }
                  }
                }
              }
            }

            // Arcane Mode Toggle inside Gamemode Menu
            Surface(
              shape = RoundedCornerShape(10.dp),
              color =
                if (currentArcaneMode) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .border(
                    width = if (currentArcaneMode) 1.5.dp else 1.dp,
                    color =
                      if (currentArcaneMode) AmberGold
                      else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(10.dp),
                  )
                  .clickable { onToggleArcaneMode(!currentArcaneMode) }
                  .testTag("settings_arcane_mode_toggle"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Arcane Mode",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
                Switch(
                  checked = currentArcaneMode,
                  onCheckedChange = onToggleArcaneMode,
                  colors =
                    SwitchDefaults.colors(
                      checkedThumbColor = Color(0xFF1E1608),
                      checkedTrackColor = AmberGold,
                    ),
                )
              }
            }
          }
        }
      }
    }

    // 6. Theme Menu (Expandable: Board Theme + Piece Orientation + Time Control)
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
      modifier =
        Modifier.fillMaxWidth()
          .border(
            1.dp,
            if (themeMenuExpanded) AmberGold.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            RoundedCornerShape(14.dp),
          ),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clickable { themeMenuExpanded = !themeMenuExpanded }
              .padding(horizontal = 14.dp, vertical = 12.dp)
              .testTag("settings_theme_menu"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Palette,
              contentDescription = null,
              tint = AmberGold,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Theme Menu",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(modifier = Modifier.clip(CircleShape)) {
              Box(Modifier.size(9.dp, 16.dp).background(currentTheme.lightSquare))
              Box(Modifier.size(9.dp, 16.dp).background(currentTheme.darkSquare))
            }
            Text(
              text = currentTheme.label,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
              imageVector =
                if (themeMenuExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        AnimatedVisibility(
          visible = themeMenuExpanded,
          enter = expandVertically(tween(200)) + fadeIn(tween(180)),
          exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            // Board Theme Swatches
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = stringResource(R.string.board_theme_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                BoardThemeOption.entries.forEach { theme ->
                  val selected = theme == currentTheme
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color =
                      if (selected) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surface,
                    modifier =
                      Modifier.clip(RoundedCornerShape(10.dp))
                        .border(
                          width = if (selected) 1.5.dp else 1.dp,
                          color =
                            if (selected) AmberGold
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                          shape = RoundedCornerShape(10.dp),
                        )
                        .clickable { onSelectTheme(theme) }
                        .testTag("theme_${theme.name.lowercase()}"),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Row(modifier = Modifier.clip(CircleShape)) {
                        Box(Modifier.size(10.dp, 18.dp).background(theme.lightSquare))
                        Box(Modifier.size(10.dp, 18.dp).background(theme.darkSquare))
                      }
                      Text(text = theme.label, style = MaterialTheme.typography.labelMedium)
                    }
                  }
                }
              }
            }

            // Piece Orientation
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Piece Orientation",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              val modes =
                listOf(
                  Triple(
                    BoardViewMode.AUTO_FLIP,
                    stringResource(R.string.mode_auto_flip),
                    stringResource(R.string.mode_auto_flip_desc),
                  ),
                  Triple(
                    BoardViewMode.TABLETOP,
                    stringResource(R.string.mode_tabletop),
                    stringResource(R.string.mode_tabletop_desc),
                  ),
                )
              modes.forEach { (mode, title, desc) ->
                val selected = mode == currentMode
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color =
                    if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(10.dp))
                      .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color =
                          if (selected) AmberGold
                          else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp),
                      )
                      .clickable { onSelectMode(mode) }
                      .testTag("sheet_mode_${mode.name.lowercase()}"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                      )
                      Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (selected) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = AmberGold,
                      )
                    }
                  }
                }
              }
            }

            // Time Control Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = stringResource(R.string.time_control_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                TimeControlOption.entries.forEach { option ->
                  val isCurrent = option == currentTimeControl
                  if (isCurrent) {
                    Button(
                      onClick = { onStartMatch(option) },
                      modifier =
                        Modifier.weight(1f).testTag("new_game_${option.name.lowercase()}"),
                      colors =
                        ButtonDefaults.buttonColors(
                          containerColor = AmberGold,
                          contentColor = Color(0xFF1E1608),
                        ),
                    ) {
                      Text(option.label, maxLines = 1, fontSize = 11.sp)
                    }
                  } else {
                    OutlinedButton(
                      onClick = { onStartMatch(option) },
                      modifier =
                        Modifier.weight(1f).testTag("new_game_${option.name.lowercase()}"),
                    ) {
                      Text(option.label, maxLines = 1, fontSize = 11.sp)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    // 7. Tutorial: How to do a Brilliant (!!)
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = BrilliantCyanDeep.copy(alpha = 0.14f),
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .border(1.dp, BrilliantCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
          .clickable { onOpenBrilliantTutorial() }
          .testTag("settings_brilliant_tutorial"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Rounded.School,
            contentDescription = null,
            tint = BrilliantCyan,
            modifier = Modifier.size(20.dp),
          )
          Column {
            Text(
              text = "Tutorial",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "How to do a Brilliant",
              style = MaterialTheme.typography.bodySmall,
              color = BrilliantCyan,
            )
          }
        }
        Surface(
          shape = CircleShape,
          color = BrilliantCyanDeep,
          modifier = Modifier.border(1.dp, BrilliantCyanGlow, CircleShape),
        ) {
          Text(
            text = "!!",
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
    }
  }
}
