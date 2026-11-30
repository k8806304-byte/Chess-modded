package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.AbilityCooldownState
import com.example.chess.ArcaneSummonOption
import com.example.chess.PieceMeta
import com.example.chess.PieceType
import com.example.chess.QueenSacrificeOption
import com.example.studio.AbilityCondition
import com.example.studio.CustomAbility
import com.example.ui.theme.AmberGold
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class AbilityMenuPage {
  MAIN,
  SACRIFICE,
  SUMMON,
}

@Composable
fun PieceAbilityRadialMenuOverlay(
  arcaneMode: Boolean,
  pieceType: PieceType,
  pieceMeta: PieceMeta,
  anchorPxX: Float,
  anchorPxY: Float,
  boardWidthPx: Float,
  boardHeightPx: Float,
  page: AbilityMenuPage,
  cooldowns: AbilityCooldownState,
  playerKills: Int,
  canSacrificeKnight: Boolean,
  canSacrificeRook: Boolean,
  canSacrificeBishop: Boolean,
  canRecruit: Boolean,
  canUpgrade: Boolean,
  canBarricade: Boolean,
  canEnforge: Boolean,
  canDropoff: Boolean,
  canBishopSwitch: Boolean,
  canBishopSnipe: Boolean,
  canBishopStraight: Boolean,
  canRookFortitude: Boolean,
  canRookHalf: Boolean,
  canRookTeleport: Boolean,
  canSplitChess: Boolean,
  canBombardment: Boolean,
  canKingRewrite: Boolean,
  canClearance: Boolean,
  canTrample: Boolean = false,
  canSummonPawn: Boolean,
  canSummonRook: Boolean,
  canSummonBishop: Boolean,
  canSummonKnight: Boolean,
  canReplenish: Boolean,
  isRogueKing: Boolean = false,
  canRogueAnnihilate: Boolean = false,
  canRogueTakeover: Boolean = false,
  canRogueHurl: Boolean = false,
  abilityUsedThisTurn: Boolean,
  summonedThisTurn: Boolean = false,
  rotationDeg: Float,
  onOpenSacrificeMenu: () -> Unit,
  onOpenSummonMenu: () -> Unit,
  onBackToMain: () -> Unit,
  onSelectSacrificeOption: (QueenSacrificeOption) -> Unit,
  onSelectSummonOption: (ArcaneSummonOption) -> Unit,
  onCastRecruit: () -> Unit,
  onStartUpgrade: () -> Unit,
  onCastBarricade: () -> Unit,
  onStartEnforge: () -> Unit,
  onCastDropoff: () -> Unit,
  onStartBishopSwitch: () -> Unit,
  onStartBishopSnipe: () -> Unit,
  onCastBishopStraight: () -> Unit,
  onStartRookFortitude: () -> Unit,
  onStartRookHalf: () -> Unit,
  onStartRookTeleport: () -> Unit,
  onCastSplitChess: () -> Unit,
  onCastBombardment: () -> Unit,
  onCastKingRewrite: () -> Unit,
  onCastClearance: () -> Unit,
  onCastTrample: () -> Unit = {},
  onStartReplenish: () -> Unit,
  onStartRogueAnnihilate: () -> Unit = {},
  onCastRogueTakeover: () -> Unit = {},
  onStartRogueHurl: () -> Unit = {},
  customPieceAbilities: List<CustomAbility> = emptyList(),
  universalCodedAbilities: List<CustomAbility> = emptyList(),
  universalAbilityUsedThisTurn: Boolean = abilityUsedThisTurn,
  onCastCustomAbility: (CustomAbility) -> Unit = {},
  onDismiss: () -> Unit,
) {
  if (!arcaneMode && universalCodedAbilities.isEmpty()) return
  val menuSizeDp = 158.dp
  val haloSizeDp = 138.dp
  val density = LocalDensity.current
  val menuSizePx = with(density) { menuSizeDp.toPx() }
  val radiusPx = with(density) { 44.dp.toPx() }

  val clampedCenterX =
    anchorPxX.coerceIn(menuSizePx / 2f, (boardWidthPx - menuSizePx / 2f).coerceAtLeast(menuSizePx / 2f))
  val clampedCenterY =
    anchorPxY.coerceIn(menuSizePx / 2f, (boardHeightPx - menuSizePx / 2f).coerceAtLeast(menuSizePx / 2f))

  val topLeftX = (clampedCenterX - menuSizePx / 2f).roundToInt()
  val topLeftY = (clampedCenterY - menuSizePx / 2f).roundToInt()

  Box(modifier = Modifier.fillMaxSize()) {
    // Full-board scrim underneath menu to dismiss on outside tap
    Box(
      modifier =
        Modifier.fillMaxSize()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
          .testTag("ability_radial_scrim")
    )

    // Unclipped radial menu container so offset child nodes never get clipped or lose clicks
    Box(
      modifier =
        Modifier.offset { IntOffset(topLeftX, topLeftY) }
          .size(menuSizeDp)
          .graphicsLayer { rotationZ = rotationDeg }
          .testTag("ability_radial_menu"),
      contentAlignment = Alignment.Center,
    ) {
      // Translucent 45%-opacity circular backdrop that absorbs stray taps near buttons
      Box(
        modifier =
          Modifier.size(haloSizeDp)
            .clip(CircleShape)
            .background(Color(0xFF14110F).copy(alpha = 0.45f))
            .border(1.dp, AmberGold.copy(alpha = 0.45f), CircleShape)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            )
      )

      val hasBuiltInArcane =
        arcaneMode &&
          pieceType in
          setOf(
            PieceType.KING,
            PieceType.QUEEN,
            PieceType.BISHOP,
            PieceType.ENHANCED_BISHOP,
            PieceType.ROOK,
            PieceType.ENHANCED_ROOK,
            PieceType.KNIGHT,
            PieceType.HORSE,
          )

      if (hasBuiltInArcane) {
        when (pieceType) {
          PieceType.KING -> {
          RadialNodeButton(
            title = "×",
            subtitle = null,
            enabled = true,
            sizeDp = 30,
            alpha = 0.45f,
            tag = "ability_radial_close",
            onClick = onDismiss,
          )

          if (isRogueKing) {
            val annRad = Math.toRadians(-150.0)
            RadialNodeButton(
              title = "Annihilate",
              subtitle = "3W",
              enabled = canRogueAnnihilate,
              sizeDp = 46,
              alpha = 0.45f,
              tag = "king_rogue_annihilate",
              onClick = onStartRogueAnnihilate,
              modifier =
                Modifier.offset {
                  IntOffset(
                    (cos(annRad) * radiusPx).roundToInt(),
                    (sin(annRad) * radiusPx).roundToInt(),
                  )
                },
            )

            val takeRad = Math.toRadians(-30.0)
            RadialNodeButton(
              title = "Takeover",
              subtitle = "Spin",
              enabled = canRogueTakeover,
              sizeDp = 46,
              alpha = 0.45f,
              tag = "king_rogue_takeover",
              onClick = onCastRogueTakeover,
              modifier =
                Modifier.offset {
                  IntOffset(
                    (cos(takeRad) * radiusPx).roundToInt(),
                    (sin(takeRad) * radiusPx).roundToInt(),
                  )
                },
            )

            val hurlRad = Math.toRadians(90.0)
            RadialNodeButton(
              title = "Hurl",
              subtitle = "Hit",
              enabled = canRogueHurl,
              sizeDp = 46,
              alpha = 0.45f,
              tag = "king_rogue_hurl",
              onClick = onStartRogueHurl,
              modifier =
                Modifier.offset {
                  IntOffset(
                    (cos(hurlRad) * radiusPx).roundToInt(),
                    (sin(hurlRad) * radiusPx).roundToInt(),
                  )
                },
            )
          } else {
            val splitSub =
              if (cooldowns.splitChessCooldown > 0) "CD:${cooldowns.splitChessCooldown}" else "Cut"
            val bombSub =
              if (cooldowns.bombardmentCooldown > 0) "CD:${cooldowns.bombardmentCooldown}" else "2T"
            val rewriteSub =
              if (cooldowns.kingRewriteCooldown > 0) "CD:${cooldowns.kingRewriteCooldown}" else "Pawn"

            val splitRad = Math.toRadians(-150.0)
            RadialNodeButton(
              title = "Split",
              subtitle = splitSub,
              enabled = canSplitChess,
              sizeDp = 46,
              alpha = 0.45f,
              tag = "king_skill_split",
              onClick = onCastSplitChess,
              modifier =
                Modifier.offset {
                  IntOffset(
                    (cos(splitRad) * radiusPx).roundToInt(),
                    (sin(splitRad) * radiusPx).roundToInt(),
                  )
                },
            )

            val bombRad = Math.toRadians(-30.0)
            RadialNodeButton(
              title = "Bombard",
              subtitle = bombSub,
              enabled = canBombardment,
              sizeDp = 46,
              alpha = 0.45f,
              tag = "king_skill_bombard",
              onClick = onCastBombardment,
              modifier =
                Modifier.offset {
                  IntOffset(
                    (cos(bombRad) * radiusPx).roundToInt(),
                    (sin(bombRad) * radiusPx).roundToInt(),
                  )
                },
            )

            val rewriteRad = Math.toRadians(90.0)
            RadialNodeButton(
              title = "Rewrite",
              subtitle = rewriteSub,
              enabled = canKingRewrite,
              sizeDp = 46,
              alpha = 0.45f,
              tag = "king_skill_rewrite",
              onClick = onCastKingRewrite,
              modifier =
                Modifier.offset {
                  IntOffset(
                    (cos(rewriteRad) * radiusPx).roundToInt(),
                    (sin(rewriteRad) * radiusPx).roundToInt(),
                  )
                },
            )
          }
        }

        PieceType.QUEEN -> {
          when (page) {
            AbilityMenuPage.MAIN,
            AbilityMenuPage.SACRIFICE -> {
              RadialNodeButton(
                title = "×",
                subtitle = null,
                enabled = true,
                sizeDp = 30,
                alpha = 0.45f,
                tag = "ability_radial_close",
                onClick = onDismiss,
              )

              val clrSub =
                if (cooldowns.clearanceCooldown > 0) "CD:${cooldowns.clearanceCooldown}" else "1-3"
              val clrRad = Math.toRadians(-150.0)
              RadialNodeButton(
                title = "Clearance",
                subtitle = clrSub,
                enabled = canClearance,
                sizeDp = 46,
                alpha = 0.45f,
                tag = "queen_skill_clearance",
                onClick = onCastClearance,
                modifier =
                  Modifier.offset {
                    IntOffset(
                      (cos(clrRad) * radiusPx).roundToInt(),
                      (sin(clrRad) * radiusPx).roundToInt(),
                    )
                  },
              )

              val sumRad = Math.toRadians(-30.0)
              RadialNodeButton(
                title = "Summon",
                subtitle = if (summonedThisTurn) "1/Turn" else "Menu",
                enabled = !abilityUsedThisTurn && !summonedThisTurn,
                sizeDp = 46,
                alpha = 0.45f,
                tag = "queen_skill_summon",
                onClick = onOpenSummonMenu,
                modifier =
                  Modifier.offset {
                    IntOffset(
                      (cos(sumRad) * radiusPx).roundToInt(),
                      (sin(sumRad) * radiusPx).roundToInt(),
                    )
                  },
              )

              val repSub =
                if (cooldowns.replenishCooldown > 0) "CD:${cooldowns.replenishCooldown}" else "Reset"
              val repRad = Math.toRadians(90.0)
              RadialNodeButton(
                title = "Replenish",
                subtitle = repSub,
                enabled = canReplenish,
                sizeDp = 46,
                alpha = 0.45f,
                tag = "queen_skill_replenish",
                onClick = onStartReplenish,
                modifier =
                  Modifier.offset {
                    IntOffset(
                      (cos(repRad) * radiusPx).roundToInt(),
                      (sin(repRad) * radiusPx).roundToInt(),
                    )
                  },
              )
            }

            AbilityMenuPage.SUMMON -> {
              RadialNodeButton(
                title = "Back",
                subtitle = null,
                enabled = true,
                sizeDp = 32,
                alpha = 0.45f,
                tag = "queen_summon_back",
                onClick = onBackToMain,
              )

              val items =
                listOf(
                  Triple(
                    -90.0,
                    Triple(
                      "Pawn",
                      if (cooldowns.summonPawnCooldown > 0) "CD:${cooldowns.summonPawnCooldown}" else "3x",
                      canSummonPawn,
                    ),
                    ArcaneSummonOption.PAWN,
                  ),
                  Triple(
                    0.0,
                    Triple(
                      "Rook",
                      if (cooldowns.summonRookCooldown > 0) "CD:${cooldowns.summonRookCooldown}" else "2x",
                      canSummonRook,
                    ),
                    ArcaneSummonOption.ROOK,
                  ),
                  Triple(
                    90.0,
                    Triple(
                      "Bishop",
                      if (cooldowns.summonBishopCooldown > 0) "CD:${cooldowns.summonBishopCooldown}" else "2x",
                      canSummonBishop,
                    ),
                    ArcaneSummonOption.BISHOP,
                  ),
                  Triple(
                    180.0,
                    Triple(
                      "Knight",
                      if (cooldowns.summonKnightCooldown > 0) "CD:${cooldowns.summonKnightCooldown}" else "2x",
                      canSummonKnight,
                    ),
                    ArcaneSummonOption.KNIGHT,
                  ),
                )

              items.forEach { (deg, meta, opt) ->
                val (label, sub, enabled) = meta
                val rad = Math.toRadians(deg)
                RadialNodeButton(
                  title = label,
                  subtitle = sub,
                  enabled = enabled,
                  sizeDp = 44,
                  alpha = 0.45f,
                  tag = "queen_summon_${label.lowercase()}",
                  onClick = { onSelectSummonOption(opt) },
                  modifier =
                    Modifier.offset {
                      IntOffset(
                        (cos(rad) * radiusPx).roundToInt(),
                        (sin(rad) * radiusPx).roundToInt(),
                      )
                    },
                )
              }
            }
          }
        }

        PieceType.BISHOP,
        PieceType.ENHANCED_BISHOP -> {
          RadialNodeButton(
            title = "×",
            subtitle = null,
            enabled = true,
            sizeDp = 30,
            alpha = 0.45f,
            tag = "ability_radial_close",
            onClick = onDismiss,
          )

          val snipeSub =
            if (cooldowns.bishopSnipeCooldown > 0) "CD:${cooldowns.bishopSnipeCooldown}" else "2x"
          val switchSub =
            if (cooldowns.bishopSwitchCooldown > 0) "CD:${cooldowns.bishopSwitchCooldown}" else "Cross"
          val straightSub =
            if (cooldowns.bishopStraightCooldown > 0) "CD:${cooldowns.bishopStraightCooldown}" else "Rail"

          val snipeRad = Math.toRadians(-150.0)
          RadialNodeButton(
            title = "Snipe",
            subtitle = snipeSub,
            enabled = canBishopSnipe,
            sizeDp = 46,
            alpha = 0.45f,
            tag = "bishop_skill_snipe",
            onClick = onStartBishopSnipe,
            modifier =
              Modifier.offset {
                IntOffset(
                  (cos(snipeRad) * radiusPx).roundToInt(),
                  (sin(snipeRad) * radiusPx).roundToInt(),
                )
              },
          )

          val switchRad = Math.toRadians(-30.0)
          RadialNodeButton(
            title = "Switch",
            subtitle = switchSub,
            enabled = canBishopSwitch,
            sizeDp = 46,
            alpha = 0.45f,
            tag = "bishop_skill_switch",
            onClick = onStartBishopSwitch,
            modifier =
              Modifier.offset {
                IntOffset(
                  (cos(switchRad) * radiusPx).roundToInt(),
                  (sin(switchRad) * radiusPx).roundToInt(),
                )
              },
          )

          val straightRad = Math.toRadians(90.0)
          RadialNodeButton(
            title = "Straight",
            subtitle = straightSub,
            enabled = canBishopStraight,
            sizeDp = 46,
            alpha = 0.45f,
            tag = "bishop_skill_straight",
            onClick = onCastBishopStraight,
            modifier =
              Modifier.offset {
                IntOffset(
                  (cos(straightRad) * radiusPx).roundToInt(),
                  (sin(straightRad) * radiusPx).roundToInt(),
                )
              },
          )
        }

        PieceType.ROOK,
        PieceType.ENHANCED_ROOK -> {
          RadialNodeButton(
            title = "×",
            subtitle = null,
            enabled = true,
            sizeDp = 30,
            alpha = 0.45f,
            tag = "ability_radial_close",
            onClick = onDismiss,
          )

          val fortSub =
            if (cooldowns.fortitudeCooldown > 0) "CD:${cooldowns.fortitudeCooldown}" else "2L"
          val halfSub =
            if (cooldowns.halfLineCooldown > 0) "CD:${cooldowns.halfLineCooldown}" else "2C"
          val teleSub =
            if (cooldowns.rookTeleportCooldown > 0) "CD:${cooldowns.rookTeleportCooldown}" else "Warp"

          val fortRad = Math.toRadians(-150.0)
          RadialNodeButton(
            title = "Fortitude",
            subtitle = fortSub,
            enabled = canRookFortitude,
            sizeDp = 46,
            alpha = 0.45f,
            tag = "rook_skill_fortitude",
            onClick = onStartRookFortitude,
            modifier =
              Modifier.offset {
                IntOffset(
                  (cos(fortRad) * radiusPx).roundToInt(),
                  (sin(fortRad) * radiusPx).roundToInt(),
                )
              },
          )

          val halfRad = Math.toRadians(-30.0)
          RadialNodeButton(
            title = "Half",
            subtitle = halfSub,
            enabled = canRookHalf,
            sizeDp = 46,
            alpha = 0.45f,
            tag = "rook_skill_half",
            onClick = onStartRookHalf,
            modifier =
              Modifier.offset {
                IntOffset(
                  (cos(halfRad) * radiusPx).roundToInt(),
                  (sin(halfRad) * radiusPx).roundToInt(),
                )
              },
          )

          val teleRad = Math.toRadians(90.0)
          RadialNodeButton(
            title = "Teleport",
            subtitle = teleSub,
            enabled = canRookTeleport,
            sizeDp = 46,
            alpha = 0.45f,
            tag = "rook_skill_teleport",
            onClick = onStartRookTeleport,
            modifier =
              Modifier.offset {
                IntOffset(
                  (cos(teleRad) * radiusPx).roundToInt(),
                  (sin(teleRad) * radiusPx).roundToInt(),
                )
              },
          )
        }

        PieceType.KNIGHT,
        PieceType.HORSE -> {
          RadialNodeButton(
            title = "×",
            subtitle = null,
            enabled = true,
            sizeDp = 30,
            alpha = 0.45f,
            tag = "ability_radial_close",
            onClick = onDismiss,
          )
          val tramSub = if (cooldowns.trampleCooldown > 0) "CD:${cooldowns.trampleCooldown}" else "Rand"
          val tramRad = Math.toRadians(-90.0)
          RadialNodeButton(
            title = "Trample",
            subtitle = tramSub,
            enabled = canTrample,
            sizeDp = 48,
            alpha = 0.45f,
            tag = "knight_skill_trample",
            onClick = onCastTrample,
            modifier =
              Modifier.offset {
                IntOffset(
                  (cos(tramRad) * radiusPx).roundToInt(),
                  (sin(tramRad) * radiusPx).roundToInt(),
                )
              },
          )
        }

        PieceType.CUSTOM -> {
          if (arcaneMode) {
            RadialNodeButton(
              title = "×",
              subtitle = null,
              enabled = true,
              sizeDp = 30,
              alpha = 0.45f,
              tag = "ability_radial_close",
              onClick = onDismiss,
            )
            val skills = (customPieceAbilities + universalCodedAbilities).distinctBy { it.id }.take(3)
            val angles =
              when (skills.size) {
                1 -> listOf(-90.0)
                2 -> listOf(-150.0, -30.0)
                else -> listOf(-150.0, -30.0, 90.0)
              }
            skills.forEachIndexed { idx, ab ->
              val cd = pieceMeta.customCooldowns[ab.id] ?: 0
              val isRand = ab.condition == AbilityCondition.RANDOM || ab.isRandom
              val sub = if (cd > 0) "CD:$cd" else if (isRand) "Rand" else "Cast"
              val rad = Math.toRadians(angles.getOrElse(idx) { -90.0 })
              RadialNodeButton(
                title = ab.name.take(9),
                subtitle = sub,
                enabled = !abilityUsedThisTurn && cd == 0,
                sizeDp = 46,
                alpha = 0.45f,
                tag = "custom_skill_$idx",
                onClick = { onCastCustomAbility(ab) },
                modifier =
                  Modifier.offset {
                    IntOffset(
                      (cos(rad) * radiusPx).roundToInt(),
                      (sin(rad) * radiusPx).roundToInt(),
                    )
                  },
              )
            }
          }
        }

        else -> Unit
      }
      }

      // Render Universal Coded Abilities: centered ring if no built-in Arcane nodes, else extra outer nodes
      val extraUniversal =
        if (pieceType == PieceType.CUSTOM && arcaneMode) emptyList()
        else universalCodedAbilities.take(3)
      if (extraUniversal.isNotEmpty()) {
        if (!hasBuiltInArcane && !(pieceType == PieceType.CUSTOM && arcaneMode)) {
          RadialNodeButton(
            title = "×",
            subtitle = null,
            enabled = true,
            sizeDp = 30,
            alpha = 0.45f,
            tag = "ability_radial_close",
            onClick = onDismiss,
          )
        }
        val uAngles =
          if (!hasBuiltInArcane) {
            when (extraUniversal.size) {
              1 -> listOf(-90.0)
              2 -> listOf(-150.0, -30.0)
              else -> listOf(-150.0, -30.0, 90.0)
            }
          } else {
            listOf(30.0, 150.0, -90.0)
          }
        extraUniversal.forEachIndexed { idx, ab ->
          val cd = pieceMeta.customCooldowns[ab.id] ?: 0
          val isRand = ab.condition == AbilityCondition.RANDOM || ab.isRandom
          val sub = if (cd > 0) "CD:$cd" else if (isRand) "Rand" else "Code"
          val rad = Math.toRadians(uAngles.getOrElse(idx) { 30.0 })
          val dist = if (hasBuiltInArcane) radiusPx * 1.18f else radiusPx
          RadialNodeButton(
            title = ab.name.take(9),
            subtitle = sub,
            enabled = !universalAbilityUsedThisTurn && cd == 0,
            sizeDp = 44,
            alpha = 0.55f,
            tag = "universal_coded_skill_$idx",
            onClick = { onCastCustomAbility(ab) },
            modifier =
              Modifier.offset {
                IntOffset(
                  (cos(rad) * dist).roundToInt(),
                  (sin(rad) * dist).roundToInt(),
                )
              },
          )
        }
      }
    }
  }
}

@Composable
private fun RadialNodeButton(
  title: String,
  subtitle: String?,
  enabled: Boolean,
  sizeDp: Int,
  alpha: Float,
  tag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val effectiveAlpha = if (enabled) alpha else alpha * 0.55f
  val textAlpha = if (enabled) 0.96f else 0.45f

  Box(
    modifier =
      modifier
        .size(sizeDp.dp)
        .clip(CircleShape)
        .background(Color(0xFF26211D).copy(alpha = effectiveAlpha))
        .border(
          width = 0.8.dp,
          color = if (enabled) AmberGold.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.25f),
          shape = CircleShape,
        )
        .clickable(enabled = enabled, onClick = onClick)
        .padding(2.dp)
        .testTag(tag),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = title,
        fontSize = 7.sp,
        lineHeight = 8.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color.White.copy(alpha = textAlpha),
        textAlign = TextAlign.Center,
        maxLines = 1,
      )
      if (subtitle != null) {
        Text(
          text = subtitle,
          fontSize = 6.2.sp,
          lineHeight = 7.sp,
          fontWeight = FontWeight.Medium,
          color = AmberGold.copy(alpha = textAlpha),
          textAlign = TextAlign.Center,
          maxLines = 1,
        )
      }
    }
  }
}
