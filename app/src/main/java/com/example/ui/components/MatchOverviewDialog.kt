package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.chess.BoardCell
import com.example.chess.BrilliantMomentRecord
import com.example.chess.BrilliantMoveEvent
import com.example.chess.GameResult
import com.example.chess.MatchStats
import com.example.chess.MaterialSummary
import com.example.chess.MultiSnapshot
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.ui.theme.AmberGold
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

private fun formatDurationMmSs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@Composable
fun MatchOverviewDialog(
  snapshot: MultiSnapshot,
  stats: MatchStats,
  materialSummary: MaterialSummary,
  onPlayAgain: () -> Unit,
  onDismiss: () -> Unit,
) {
  val s2Result = snapshot.snapshot2P?.result
  val (headline, subtitle, isWin, winnerColor) =
    when {
      s2Result is GameResult.Checkmate ->
        OverviewHeader(
          headline = "${s2Result.winner.displayName} Wins!",
          subtitle = "Checkmate · ${snapshot.gameMode.label}",
          isWin = true,
          winnerColor = s2Result.winner,
        )
      s2Result is GameResult.Timeout ->
        OverviewHeader(
          headline = "${s2Result.winner.displayName} Wins!",
          subtitle = "Time Out · ${snapshot.gameMode.label}",
          isWin = true,
          winnerColor = s2Result.winner,
        )
      s2Result is GameResult.Resignation ->
        OverviewHeader(
          headline = "${s2Result.winner.displayName} Wins!",
          subtitle = "Resignation · ${snapshot.gameMode.label}",
          isWin = true,
          winnerColor = s2Result.winner,
        )
      snapshot.winner != null ->
        OverviewHeader(
          headline = "${snapshot.winner.displayName} Wins!",
          subtitle = "Victory · ${snapshot.gameMode.label}",
          isWin = true,
          winnerColor = snapshot.winner,
        )
      else ->
        OverviewHeader(
          headline = "Match Drawn",
          subtitle =
            when (s2Result) {
              GameResult.Stalemate -> "Stalemate"
              GameResult.InsufficientMaterial -> "Insufficient Material"
              GameResult.FiftyMoveRule -> "Fifty-Move Rule"
              GameResult.ThreefoldRepetition -> "Threefold Repetition"
              GameResult.DrawAgreed -> "Draw Agreed"
              else -> snapshot.gameMode.label
            },
          isWin = false,
          winnerColor = null,
        )
    }

  var replayingMoment by remember { mutableStateOf<BrilliantMomentRecord?>(null) }
  var replaySeq by remember { mutableLongStateOf(0L) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 10.dp,
      modifier =
        Modifier
          .fillMaxWidth(0.92f)
          .heightIn(max = 620.dp)
          .border(
            width = 1.5.dp,
            brush =
              Brush.linearGradient(
                listOf(
                  if (isWin) AmberGold else Color(0xFF64748B),
                  if (stats.totalBrilliants() > 0) BrilliantCyan else AmberGold.copy(alpha = 0.55f),
                )
              ),
            shape = RoundedCornerShape(22.dp),
          )
          .then(
            if (replayingMoment != null) {
              Modifier.pointerInput(Unit) {
                awaitEachGesture {
                  awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Final)
                  val up = waitForUpOrCancellation(pass = PointerEventPass.Final)
                  if (up != null) replayingMoment = null
                }
              }
            } else Modifier
          )
          .testTag("match_overview_dialog"),
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Hero Header
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(
                Brush.radialGradient(
                  listOf(
                    (if (isWin) AmberGold else Color(0xFF94A3B8)).copy(alpha = 0.24f),
                    Color.Transparent,
                  )
                )
              )
              .border(
                1.dp,
                (if (isWin) AmberGold else Color(0xFF64748B)).copy(alpha = 0.35f),
                RoundedCornerShape(16.dp),
              )
              .padding(vertical = 14.dp, horizontal = 14.dp),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .background((if (isWin) AmberGold else Color(0xFF475569)).copy(alpha = 0.22f))
                  .border(1.5.dp, if (isWin) AmberGold else Color(0xFF94A3B8), CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (isWin) Icons.Rounded.EmojiEvents else Icons.Rounded.Handshake,
                contentDescription = null,
                tint = if (isWin) AmberGold else Color(0xFFE2E8F0),
                modifier = Modifier.size(26.dp),
              )
            }
            Spacer(Modifier.height(2.dp))
            Text(
              text = headline,
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "$subtitle · ${formatDurationMmSs(stats.elapsedMillis())}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Key Match Counters (4 compact pills)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OverviewStatTile(
            label = "Moves",
            value = "${stats.totalMoves}",
            accent = AmberGold,
            modifier = Modifier.weight(1f),
          )
          OverviewStatTile(
            label = "Captures",
            value = "${stats.totalCaptures()}",
            accent = Color(0xFFF97316),
            modifier = Modifier.weight(1f),
          )
          OverviewStatTile(
            label = "Checks",
            value = "${stats.totalChecks()}",
            accent = Color(0xFFEF4444),
            modifier = Modifier.weight(1f),
          )
          OverviewStatTile(
            label = "Brilliant",
            value = "${stats.totalBrilliants()}",
            accent = BrilliantCyan,
            modifier = Modifier.weight(1f),
          )
        }

        // Player Breakdown Table
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Player Overview",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Player", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.6f))
              Text("M", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.6f))
              Text("Cap", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.7f))
              Text("Chk", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.7f))
              Text("!!", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BrilliantCyan, modifier = Modifier.weight(0.6f))
              if (snapshot.arcaneMode) {
                Text("Sk", fontSize = 10.sp, color = AmberGold, modifier = Modifier.weight(0.6f))
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            snapshot.activePlayers.forEach { color ->
              val (fill, stroke) = pieceColorsFor(color)
              val isPlayerWinner = winnerColor == color
              val matLead =
                if (snapshot.gameMode.isEightByEight) {
                  when (color) {
                    PieceColor.WHITE -> materialSummary.netAdvantageWhite.takeIf { it > 0 }?.let { "+$it" }
                    PieceColor.BLACK -> (-materialSummary.netAdvantageWhite).takeIf { it > 0 }?.let { "+$it" }
                    else -> null
                  }
                } else null

              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isPlayerWinner) AmberGold.copy(alpha = 0.12f) else Color.Transparent)
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  modifier = Modifier.weight(1.6f),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(fill)
                        .border(1.dp, stroke, CircleShape),
                  )
                  Text(
                    text = color.displayName + (if (matLead != null) " ($matLead)" else ""),
                    fontSize = 12.sp,
                    fontWeight = if (isPlayerWinner) FontWeight.Bold else FontWeight.Medium,
                    color = if (isPlayerWinner) AmberGold else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  text = "${stats.movesByColor[color] ?: 0}",
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 11.sp,
                  modifier = Modifier.weight(0.6f),
                )
                Text(
                  text = "${stats.capturesByColor[color] ?: 0}",
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 11.sp,
                  modifier = Modifier.weight(0.7f),
                )
                Text(
                  text = "${stats.checksByColor[color] ?: 0}",
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 11.sp,
                  modifier = Modifier.weight(0.7f),
                )
                Text(
                  text = "${stats.brilliantCountByColor[color] ?: 0}",
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = if ((stats.brilliantCountByColor[color] ?: 0) > 0) BrilliantCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.weight(0.6f),
                )
                if (snapshot.arcaneMode) {
                  Text(
                    text = "${stats.abilitiesCastByColor[color] ?: 0}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = AmberGold,
                    modifier = Modifier.weight(0.6f),
                  )
                }
              }
            }
          }
        }

        // Brilliant Moments Section (with attached video replay!)
        if (stats.brilliantMoments.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = BrilliantCyanDeep.copy(alpha = 0.14f),
            modifier =
              Modifier
                .fillMaxWidth()
                .border(1.dp, BrilliantCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = BrilliantCyan, modifier = Modifier.size(16.dp))
                Text(
                  text = "Brilliant Moments (${stats.brilliantMoments.size})",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = BrilliantCyanGlow,
                )
              }

              stats.brilliantMoments.take(5).forEach { moment ->
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(8.dp))
                      .background(Color(0xFF071A26))
                      .padding(horizontal = 10.dp, vertical = 6.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "#${moment.moveNumber} · ${moment.color.displayName} ${moment.notation}",
                      fontFamily = JetBrainsMonoFontFamily,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = BrilliantCyanGlow,
                    )
                    Text(
                      text = moment.reason,
                      fontSize = 10.sp,
                      color = Color(0xFFCBD5E1),
                    )
                  }
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BrilliantCyanDeep,
                    modifier =
                      Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                          replaySeq++
                          replayingMoment = moment
                        },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                      Icon(Icons.Rounded.PlayArrow, contentDescription = "Watch Brilliant Video", tint = Color.White, modifier = Modifier.size(14.dp))
                      Text("Clip", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                  }
                }
              }

              val activeReplay = replayingMoment
              if (activeReplay != null) {
                Box(
                  modifier = Modifier.fillMaxWidth(),
                  contentAlignment = Alignment.Center,
                ) {
                  BrilliantVideoCard(
                    event =
                      BrilliantMoveEvent(
                        id = replaySeq,
                        cell = BoardCell(0, 0),
                        piece = Piece(activeReplay.color, activeReplay.pieceType),
                        color = activeReplay.color,
                        notation = activeReplay.notation,
                        reason = activeReplay.reason,
                      ),
                    widthDp = 190.dp,
                    heightDp = 185.dp,
                    onDismiss = { replayingMoment = null },
                  )
                }
              }
            }
          }
        }

        // Actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f).testTag("overview_view_board_button"),
          ) {
            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("View Board")
          }
          Button(
            onClick = onPlayAgain,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = AmberGold,
                contentColor = Color(0xFF1E1608),
              ),
            modifier = Modifier.weight(1f).testTag("overview_play_again_button"),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Play Again", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

private data class OverviewHeader(
  val headline: String,
  val subtitle: String,
  val isWin: Boolean,
  val winnerColor: PieceColor?,
)

@Composable
private fun OverviewStatTile(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = accent.copy(alpha = 0.12f),
    modifier = modifier.border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = value,
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 16.sp,
        fontWeight = FontWeight.ExtraBold,
        color = accent,
      )
      Text(
        text = label,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}
