package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.chess.BoardCell
import com.example.chess.BrilliantMoveEvent
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BoardThemeOption
import com.example.ui.theme.JetBrainsMonoFontFamily

private data class TutorialPiece(val row: Int, val col: Int, val piece: Piece)

private data class BrilliantExample(
  val tabLabel: String,
  val title: String,
  val notation: String,
  val reason: String,
  val explanation: String,
  val gridRows: Int,
  val gridCols: Int,
  val moveFrom: BoardCell,
  val moveTo: BoardCell,
  val pieces: List<TutorialPiece>,
)

private val tutorialExamples =
  listOf(
    BrilliantExample(
      tabLabel = "Check",
      title = "Check Sacrifice",
      notation = "Bxf7+!!",
      reason = "Bishop Check Sacrifice!",
      explanation =
        "Move a piece worth 3+ so it gives check while an enemy King, Pawn, or cheaper piece can capture it.",
      gridRows = 4,
      gridCols = 4,
      moveFrom = BoardCell(3, 0),
      moveTo = BoardCell(1, 2),
      pieces =
        listOf(
          TutorialPiece(0, 1, Piece(PieceColor.BLACK, PieceType.KING)),
          TutorialPiece(1, 2, Piece(PieceColor.WHITE, PieceType.BISHOP)),
          TutorialPiece(3, 3, Piece(PieceColor.WHITE, PieceType.ROOK)),
        ),
    ),
    BrilliantExample(
      tabLabel = "Fork",
      title = "Fork Sacrifice",
      notation = "Nd6!!",
      reason = "Knight Fork Sacrifice!",
      explanation =
        "Jump a safe piece onto an attacked square where it attacks 2 or more enemy pieces worth 3+ (like Queen and Rook).",
      gridRows = 4,
      gridCols = 4,
      moveFrom = BoardCell(3, 0),
      moveTo = BoardCell(1, 1),
      pieces =
        listOf(
          TutorialPiece(0, 3, Piece(PieceColor.BLACK, PieceType.ROOK)),
          TutorialPiece(2, 3, Piece(PieceColor.BLACK, PieceType.QUEEN)),
          TutorialPiece(0, 0, Piece(PieceColor.BLACK, PieceType.PAWN)),
          TutorialPiece(1, 1, Piece(PieceColor.WHITE, PieceType.KNIGHT)),
        ),
    ),
    BrilliantExample(
      tabLabel = "Exchange",
      title = "Exchange Sacrifice",
      notation = "Rxe5!!",
      reason = "Exchange Sacrifice!",
      explanation =
        "Trade a Rook, Queen, or Carriage (5+) for an enemy piece worth 3+ while attacked by a cheaper piece like a Pawn or Knight.",
      gridRows = 4,
      gridCols = 4,
      moveFrom = BoardCell(3, 1),
      moveTo = BoardCell(1, 1),
      pieces =
        listOf(
          TutorialPiece(0, 2, Piece(PieceColor.BLACK, PieceType.PAWN)),
          TutorialPiece(0, 0, Piece(PieceColor.BLACK, PieceType.KING)),
          TutorialPiece(1, 1, Piece(PieceColor.WHITE, PieceType.ROOK)),
        ),
    ),
    BrilliantExample(
      tabLabel = "Mate",
      title = "Mate Sacrifice",
      notation = "Qh7#!!",
      reason = "Queen Mate Sacrifice!",
      explanation =
        "Deliver checkmate while your mating piece is attacked or captured a piece worth 3+ to finish the game in style.",
      gridRows = 4,
      gridCols = 4,
      moveFrom = BoardCell(3, 3),
      moveTo = BoardCell(1, 2),
      pieces =
        listOf(
          TutorialPiece(0, 3, Piece(PieceColor.BLACK, PieceType.KING)),
          TutorialPiece(1, 2, Piece(PieceColor.WHITE, PieceType.QUEEN)),
          TutorialPiece(3, 0, Piece(PieceColor.WHITE, PieceType.BISHOP)),
        ),
    ),
  )

@Composable
fun BrilliantTutorialDialog(
  boardTheme: BoardThemeOption,
  onDismiss: () -> Unit,
) {
  var selectedIdx by remember { mutableIntStateOf(0) }
  var showClipPreview by remember { mutableStateOf(false) }
  var previewSeq by remember { mutableLongStateOf(1L) }
  val activeExample = tutorialExamples[selectedIdx]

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
          .heightIn(max = 650.dp)
          .border(
            width = 1.5.dp,
            brush = Brush.linearGradient(listOf(BrilliantCyan, AmberGold.copy(alpha = 0.7f))),
            shape = RoundedCornerShape(22.dp),
          )
          .then(
            if (showClipPreview) {
              Modifier.pointerInput(Unit) {
                awaitEachGesture {
                  awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Final)
                  val up = waitForUpOrCancellation(pass = PointerEventPass.Final)
                  if (up != null) showClipPreview = false
                }
              }
            } else Modifier
          )
          .testTag("brilliant_tutorial_dialog"),
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Box(
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(BrilliantCyanDeep.copy(alpha = 0.25f))
                  .border(1.5.dp, BrilliantCyan, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "!!",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = BrilliantCyanGlow,
              )
            }
            Column {
              Text(
                text = "How to Do a Brilliant",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.School,
                  contentDescription = null,
                  tint = BrilliantCyan,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = "Tutorial · Tactical Sacrifices",
                  style = MaterialTheme.typography.labelSmall,
                  color = BrilliantCyan,
                )
              }
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("tutorial_close_icon"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close Brilliant Tutorial",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Core rule banner
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = BrilliantCyanDeep.copy(alpha = 0.14f),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, BrilliantCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
        ) {
          Text(
            text =
              "Move a piece worth 3 or more (Knight, Bishop, Rook, Queen, Archer, Medic, Carriage, or Custom) into danger to create a check, mate, fork, exchange, or gambit.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          )
        }

        // Interactive Example Selector Tabs
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          tutorialExamples.forEachIndexed { idx, ex ->
            val selected = idx == selectedIdx
            Surface(
              shape = RoundedCornerShape(10.dp),
              color =
                if (selected) BrilliantCyanDeep
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
              modifier =
                Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(10.dp))
                  .border(
                    width = 1.dp,
                    color = if (selected) BrilliantCyanGlow else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(10.dp),
                  )
                  .clickable { selectedIdx = idx }
                  .testTag("tutorial_tab_${ex.tabLabel.lowercase()}"),
            ) {
              Box(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = ex.tabLabel,
                  fontSize = 11.5.sp,
                  fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                  color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                )
              }
            }
          }
        }

        // Visual Mini Chessboard Example Card
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            MiniBrilliantBoard(
              example = activeExample,
              boardTheme = boardTheme,
              modifier = Modifier.size(136.dp),
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(7.dp),
                color = BrilliantCyanDeep,
                modifier = Modifier.border(1.dp, BrilliantCyanGlow, RoundedCornerShape(7.dp)),
              ) {
                Text(
                  text = activeExample.notation,
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
              Text(
                text = activeExample.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = activeExample.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp,
              )
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        // All Brilliant Trigger Conditions
        Text(
          text = "All Ways to Trigger !!",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          TutorialRuleRow("Mate Sacrifice / Checkmate", "Checkmate with a piece worth 3+ (extra flair if attacked).")
          TutorialRuleRow("Check Sacrifice", "Give check while hanging or attacked by a cheaper piece.")
          TutorialRuleRow("Fork Sacrifice", "Safe piece jumps into danger attacking 2+ enemy pieces (3+).")
          TutorialRuleRow("Exchange Sacrifice", "Piece (5+) takes an enemy (3+) while attacked by a cheaper piece.")
          TutorialRuleRow("Piece Sacrifice", "Piece (5+) captures an enemy (1+) while attacked by a cheaper piece.")
          TutorialRuleRow("Gambit", "Piece (5+) moves undefended into attack, targeting a 3+ enemy.")
        }

        // Good to Know / Exclusions
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = AmberGold,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "What Doesn't Count",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = AmberGold,
              )
            }
            Text(
              text =
                "• Pawns (value 1) and Kings never trigger Brilliant.\n" +
                  "• Running away from an already-hanging square won't trigger Fork, Exchange, or Gambit.\n" +
                  "• Works in 2P, Custom, Medieval, and 4P modes (skipped in Checkers and 3P Hex).",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              lineHeight = 16.sp,
            )
          }
        }

        // Optional live clip preview with sound
        if (showClipPreview) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "In-Game Brilliant Clip Preview",
              style = MaterialTheme.typography.labelSmall,
              color = BrilliantCyan,
              fontWeight = FontWeight.SemiBold,
            )
            BrilliantVideoCard(
              event =
                BrilliantMoveEvent(
                  id = previewSeq,
                  cell = activeExample.moveTo,
                  piece = Piece(PieceColor.WHITE, PieceType.BISHOP),
                  color = PieceColor.WHITE,
                  notation = activeExample.notation,
                  reason = activeExample.reason,
                ),
              widthDp = 152.dp,
              heightDp = 148.dp,
              onDismiss = { showClipPreview = false },
            )
          }
        }

        // Bottom Actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              previewSeq += 1L
              showClipPreview = true
            },
            modifier = Modifier.weight(1f).testTag("tutorial_preview_brilliant_clip"),
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = BrilliantCyan,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text("Preview Clip", maxLines = 1)
          }
          Button(
            onClick = onDismiss,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = BrilliantCyan,
                contentColor = Color(0xFF041421),
              ),
            modifier = Modifier.weight(1f).testTag("tutorial_close_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text("Got It", fontWeight = FontWeight.Bold, maxLines = 1)
          }
        }
      }
    }
  }
}

@Composable
private fun MiniBrilliantBoard(
  example: BrilliantExample,
  boardTheme: BoardThemeOption,
  modifier: Modifier = Modifier,
) {
  val cellDp = 34.dp
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(10.dp))
        .border(1.5.dp, BrilliantCyan.copy(alpha = 0.7f), RoundedCornerShape(10.dp)),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      for (r in 0 until example.gridRows) {
        Row(modifier = Modifier.weight(1f)) {
          for (c in 0 until example.gridCols) {
            val isLight = (r + c) % 2 == 0
            val baseColor = if (isLight) boardTheme.lightSquare else boardTheme.darkSquare
            val isOrigin = example.moveFrom.row == r && example.moveFrom.col == c
            val isDest = example.moveTo.row == r && example.moveTo.col == c
            val tp = example.pieces.firstOrNull { it.row == r && it.col == c }

            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .fillMaxSize()
                  .background(baseColor)
                  .then(
                    if (isOrigin) Modifier.background(AmberGold.copy(alpha = 0.28f)) else Modifier
                  ),
              contentAlignment = Alignment.Center,
            ) {
              if (isDest) {
                BrilliantPieceGlow(squareSideDp = cellDp)
              }
              if (tp != null) {
                ChessPieceGraphic(
                  piece = tp.piece,
                  modifier = Modifier.fillMaxSize(0.84f),
                )
              }
              if (isDest) {
                BrilliantSquareBadge(
                  squareSideDp = cellDp,
                  modifier = Modifier.align(Alignment.TopEnd),
                )
              }
            }
          }
        }
      }
    }

    // Subtle glowing move arrow from origin to destination
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cellW = size.width / example.gridCols
      val cellH = size.height / example.gridRows
      val start = Offset((example.moveFrom.col + 0.5f) * cellW, (example.moveFrom.row + 0.5f) * cellH)
      val end = Offset((example.moveTo.col + 0.5f) * cellW, (example.moveTo.row + 0.5f) * cellH)
      drawLine(
        color = BrilliantCyanGlow.copy(alpha = 0.8f),
        start = start,
        end = end,
        strokeWidth = 5f,
        cap = StrokeCap.Round,
      )
      drawCircle(
        color = AmberGold.copy(alpha = 0.9f),
        radius = 6f,
        center = start,
      )
    }
  }
}

@Composable
private fun TutorialRuleRow(title: String, detail: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Icon(
      imageVector = Icons.Rounded.CheckCircle,
      contentDescription = null,
      tint = BrilliantCyan,
      modifier = Modifier.padding(top = 2.dp).size(15.dp),
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Start,
      )
      Text(
        text = detail,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        lineHeight = 15.sp,
      )
    }
  }
}
