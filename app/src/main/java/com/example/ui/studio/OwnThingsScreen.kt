package com.example.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.studio.AdaptationTargetType
import com.example.studio.ChessCodeManual
import com.example.studio.CodingFocusMode
import com.example.studio.CustomAbility
import com.example.studio.CustomMovementProfile
import com.example.studio.CustomPieceModel
import com.example.studio.CustomPiecePart
import com.example.studio.StudioTab
import com.example.studio.UniversalCodeAdaptation
import com.example.ui.theme.AmberGold

private fun miniDrawerLabel(tab: StudioTab): String =
  when (tab) {
    StudioTab.OWNED_ABILITIES -> "Own Abilities"
    StudioTab.BUILD_PIECE -> "Models"
    StudioTab.MY_MODELS -> "My Own Models"
    StudioTab.ABILITY_BUILDER -> "Abilities Builder"
    StudioTab.CODING -> "Coding"
  }

@Composable
fun OwnThingsScreen(
  activeTab: StudioTab,
  draftParts: List<CustomPiecePart>,
  editingModel: CustomPieceModel?,
  models: List<CustomPieceModel>,
  draftAbility: CustomAbility,
  ownedAbilities: List<CustomAbility>,
  codingDraftCode: String = ChessCodeManual.defaultStarterCode,
  codingFocusMode: CodingFocusMode = CodingFocusMode.SKILL,
  codingTargetType: AdaptationTargetType = AdaptationTargetType.ALL,
  universalAdaptations: List<UniversalCodeAdaptation> = emptyList(),
  onSelectTab: (StudioTab) -> Unit,
  onUpdateDraftParts: (List<CustomPiecePart>) -> Unit,
  onClearDraft: () -> Unit,
  onExportModel: (String) -> Unit,
  onRedesignModel: (CustomPieceModel) -> Unit,
  onUpdateFunctionality: (String, CustomMovementProfile, List<String>) -> Unit,
  onDeleteModel: (String) -> Unit,
  onUpdateAbilityDraft: (CustomAbility) -> Unit,
  onSaveAbility: (CustomAbility) -> Unit,
  onEditOwnedAbility: (CustomAbility) -> Unit,
  onDeleteOwnedAbility: (String) -> Unit,
  onUpdateCodingDraft: (String) -> Unit = {},
  onSelectCodingFocusMode: (CodingFocusMode) -> Unit = {},
  onSelectCodingTargetType: (AdaptationTargetType) -> Unit = {},
  onSaveUniversalAdaptation: (String, AdaptationTargetType) -> Unit = { _, _ -> },
  onToggleUniversalAdaptation: (String) -> Unit = {},
  onDeleteUniversalAdaptation: (String) -> Unit = {},
  onLoadUniversalAdaptation: (UniversalCodeAdaptation) -> Unit = {},
  onApplyCodingToModel: (String, String) -> Unit = { _, _ -> },
  onClose: () -> Unit,
) {
  var drawerOpen by remember { mutableStateOf(false) }

  BackHandler {
    if (drawerOpen) drawerOpen = false else onClose()
  }

  val menuOrder =
    listOf(
      StudioTab.CODING,
      StudioTab.OWNED_ABILITIES,
      StudioTab.BUILD_PIECE,
      StudioTab.MY_MODELS,
      StudioTab.ABILITY_BUILDER,
    )

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.background,
    modifier = Modifier.fillMaxSize().testTag("own_things_screen"),
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      // Compact Studio Top Bar: Back + "Own Things" + Mini Drawer Menu Button beside it
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onClose,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("own_things_back"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
          Spacer(Modifier.width(2.dp))
          Text(
            text = "Own Things",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }

        // Mini Drawer Trigger right beside "Own Things"
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (drawerOpen) AmberGold else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
          modifier =
            Modifier
              .clip(RoundedCornerShape(10.dp))
              .border(
                width = 1.dp,
                color = if (drawerOpen) AmberGold else AmberGold.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
              )
              .clickable { drawerOpen = !drawerOpen }
              .testTag("own_things_mini_drawer_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Menu,
              contentDescription = "Menu Drawer",
              tint = if (drawerOpen) Color(0xFF1E1608) else AmberGold,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = miniDrawerLabel(activeTab),
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = if (drawerOpen) Color(0xFF1E1608) else MaterialTheme.colorScheme.onSurface,
            )
            Icon(
              imageVector = if (drawerOpen) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
              contentDescription = null,
              tint = if (drawerOpen) Color(0xFF1E1608) else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(15.dp),
            )
          }
        }
      }

      // Main Content Area + Anchored Mini Drawer Overlay
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (activeTab) {
          StudioTab.BUILD_PIECE ->
            PieceBuilderPanel(
              draftParts = draftParts,
              editingModel = editingModel,
              onUpdateDraftParts = onUpdateDraftParts,
              onClearDraft = onClearDraft,
              onExportModel = onExportModel,
            )

          StudioTab.MY_MODELS ->
            MyModelsPanel(
              models = models,
              ownedAbilities = ownedAbilities,
              onRedesignModel = onRedesignModel,
              onUpdateFunctionality = onUpdateFunctionality,
              onDeleteModel = onDeleteModel,
              onGoToBuilder = { onSelectTab(StudioTab.BUILD_PIECE) },
              onGoToAbilityBuilder = { onSelectTab(StudioTab.ABILITY_BUILDER) },
            )

          StudioTab.ABILITY_BUILDER ->
            AbilityBuilderPanel(
              draftAbility = draftAbility,
              onUpdateDraft = onUpdateAbilityDraft,
              onSaveAbility = onSaveAbility,
            )

          StudioTab.OWNED_ABILITIES ->
            OwnedAbilitiesPanel(
              abilities = ownedAbilities,
              onEditAbility = onEditOwnedAbility,
              onDeleteAbility = onDeleteOwnedAbility,
              onGoToBuilder = { onSelectTab(StudioTab.ABILITY_BUILDER) },
            )

          StudioTab.CODING ->
            CodingStudioPanel(
              draftCode = codingDraftCode,
              focusMode = codingFocusMode,
              targetType = codingTargetType,
              universalAdaptations = universalAdaptations,
              onSelectFocusMode = onSelectCodingFocusMode,
              onUpdateCode = onUpdateCodingDraft,
              onSaveAdaptation = onSaveUniversalAdaptation,
              onToggleAdaptation = onToggleUniversalAdaptation,
              onDeleteAdaptation = onDeleteUniversalAdaptation,
              onLoadAdaptation = onLoadUniversalAdaptation,
            )
        }

        // Scrim to close drawer on outside tap
        if (drawerOpen) {
          Box(
            modifier =
              Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f))
                .clickable { drawerOpen = false }
                .zIndex(10f),
          )
        }

        // Compact Mini Drawer anchored right below top-right button
        androidx.compose.animation.AnimatedVisibility(
          visible = drawerOpen,
          enter = expandVertically(tween(150)) + fadeIn(tween(150)),
          exit = shrinkVertically(tween(130)) + fadeOut(tween(120)),
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .padding(top = 4.dp, end = 10.dp)
              .zIndex(20f),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 10.dp,
            modifier =
              Modifier
                .width(196.dp)
                .border(1.dp, AmberGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .testTag("own_things_mini_drawer"),
          ) {
            Column(
              modifier = Modifier.padding(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              menuOrder.forEach { tab ->
                val selected = tab == activeTab
                val icon =
                  when (tab) {
                    StudioTab.BUILD_PIECE -> Icons.Rounded.Brush
                    StudioTab.MY_MODELS -> Icons.Rounded.ViewInAr
                    StudioTab.ABILITY_BUILDER -> Icons.Rounded.Bolt
                    StudioTab.OWNED_ABILITIES -> Icons.Rounded.AutoAwesome
                    StudioTab.CODING -> Icons.Rounded.Code
                  }
                val countText =
                  when (tab) {
                    StudioTab.MY_MODELS -> if (models.isNotEmpty()) "${models.size}" else null
                    StudioTab.OWNED_ABILITIES -> if (ownedAbilities.isNotEmpty()) "${ownedAbilities.size}" else null
                    StudioTab.CODING -> if (universalAdaptations.isNotEmpty()) "${universalAdaptations.size}" else null
                    else -> null
                  }
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = if (selected) AmberGold else Color.Transparent,
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(8.dp))
                      .clickable {
                        onSelectTab(tab)
                        drawerOpen = false
                      }
                      .testTag("studio_tab_${tab.name.lowercase()}"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) Color(0xFF1E1608) else AmberGold,
                        modifier = Modifier.size(16.dp),
                      )
                      Text(
                        text = miniDrawerLabel(tab),
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color(0xFF1E1608) else MaterialTheme.colorScheme.onSurface,
                      )
                    }
                    if (countText != null) {
                      Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (selected) Color(0xFF1E1608).copy(alpha = 0.16f) else AmberGold.copy(alpha = 0.18f),
                      ) {
                        Text(
                          text = countText,
                          fontSize = 10.sp,
                          fontWeight = FontWeight.Bold,
                          color = if (selected) Color(0xFF1E1608) else AmberGold,
                          modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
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
