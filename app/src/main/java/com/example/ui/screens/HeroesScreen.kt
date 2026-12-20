package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.ExplorationNode
import com.example.domain.model.ExplorationNodeType
import com.example.domain.model.WorldZone
import com.example.domain.world.LocationImplementationStatus
import com.example.domain.world.MobiusRegionGroup
import com.example.domain.world.ResolvedMobiusLocation
import com.example.ui.components.PlaceholderTag
import com.example.ui.state.MobiusUiState
import com.example.ui.state.PlayableActSummary
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.readableAccentOnWhite
import com.example.ui.worldmap.LocationInfoPanel
import com.example.ui.worldmap.PlanetMobiusGlobe
import com.example.ui.worldmap.markerColorForStatus
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Heroes Tab — White Foundation / Living Color / DS Lite-inspired holographic tabletop.
 * Preserves exact Milestone 1 layout, zone progression, off-world separation, and branching grids.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeroesScreen(
  state: MobiusUiState,
  onSelectZone: (String) -> Unit,
  onExitZoneGrid: () -> Unit,
  onSelectNode: (String) -> Unit,
  onDiscoverSecrets: () -> Unit,
  onOpenCombatPreview: (stageCode: String, stageTitle: String, envId: String, isBoss: Boolean) -> Unit,
  onSetFactionGuideOpen: (Boolean) -> Unit,
  topPadding: PaddingValues,
  modifier: Modifier = Modifier,
  onPlayAct: ((String) -> Unit)? = null,
  onSelectWorldLocation: ((String) -> Unit)? = null,
  onEnterWorldLocation: ((String) -> Unit)? = null,
  onSetRegionFilter: ((MobiusRegionGroup?) -> Unit)? = null,
  onRotationSettled: ((Float) -> Unit)? = null,
) {
  val selectedZone = state.selectedZone

  if (selectedZone != null) {
    BackHandler { onExitZoneGrid() }
    ZoneExplorationGridView(
      zone = selectedZone,
      selectedNodeId = state.selectedNodeId,
      acts = state.actsForZone(selectedZone.id),
      unlockedLevelIds = state.unlockedLevelIds,
      completedLevelIds = state.completedLevelIds,
      isZoneComplete = state.isZoneCompleted(selectedZone.id),
      onPlayAct = onPlayAct,
      onBack = onExitZoneGrid,
      onSelectNode = onSelectNode,
      onDiscoverSecrets = onDiscoverSecrets,
      onLaunchPreview = { node ->
        onOpenCombatPreview(
          node.stableCode,
          node.title,
          selectedZone.linkedEnvironmentId,
          node.isBossEncounter,
        )
      },
      topPadding = topPadding,
      modifier = modifier,
    )
  } else {
    HolographicMobiusMapView(
      state = state,
      onSelectLocation = { locationId ->
        onSelectWorldLocation?.invoke(locationId)
      },
      onEnterLocation = { locationId ->
        if (onEnterWorldLocation != null) {
          onEnterWorldLocation(locationId)
        } else {
          val zoneId = state.locationById(locationId)?.associatedZoneId
          if (zoneId != null && state.resolveLocation(state.locationById(locationId)!!).canEnterLocation) {
            onSelectZone(zoneId)
          }
        }
      },
      onSetRegionFilter = { filter -> onSetRegionFilter?.invoke(filter) },
      onRotationSettled = { lon -> onRotationSettled?.invoke(lon) },
      onOpenFactionGuide = { onSetFactionGuideOpen(true) },
      topPadding = topPadding,
      modifier = modifier,
    )
  }

  // Six Faction Concepts Sheet (clean white foundation)
  if (state.isFactionGuideOpen) {
    ModalBottomSheet(
      onDismissRequest = { onSetFactionGuideOpen(false) },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = MobiusLightPalette.PearlSurface,
      contentColor = MobiusLightPalette.InkPrimary,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      ) {
        Text(
          text = "Six Faction Concepts",
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = "Territorial influence concepts shaping Mobius after Eggman's past defeat. Final names, leaders, and borders remain open.",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.height(380.dp),
        ) {
          items(state.factionConcepts, key = { it.id }) { faction ->
            val fColor = readableAccentOnWhite(faction.colorHex)
            Surface(
              color = MobiusLightPalette.PureWhite,
              shape = RoundedCornerShape(16.dp),
              shadowElevation = 2.dp,
              border = BorderStroke(1.dp, fColor.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier
                  .background(
                    Brush.horizontalGradient(
                      listOf(fColor.copy(alpha = 0.08f), MobiusLightPalette.PureWhite),
                    ),
                  )
                  .padding(12.dp),
              ) {
                Text(
                  text = faction.conceptTitle,
                  style = MaterialTheme.typography.titleSmall,
                  color = fColor,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = faction.summary,
                  style = MaterialTheme.typography.bodySmall,
                  color = MobiusLightPalette.InkPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "World cues: ${faction.worldInfluenceNote}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MobiusLightPalette.InkSecondary,
                )
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(20.dp))
      }
    }
  }
}

@Composable
private fun HolographicMobiusMapView(
  state: MobiusUiState,
  onSelectLocation: (String) -> Unit,
  onEnterLocation: (String) -> Unit,
  onSetRegionFilter: (MobiusRegionGroup?) -> Unit,
  onRotationSettled: (Float) -> Unit,
  onOpenFactionGuide: () -> Unit,
  topPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  val allLocations = state.resolvedLocations
  val filteredLocations = state.filteredLocations
  val selectedLocation = state.selectedResolvedLocation ?: allLocations.firstOrNull()

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          listOf(
            MobiusLightPalette.PureWhite,
            Color(0xFFEAF5FF),
            Color(0xFFEFFBF6),
            MobiusLightPalette.PearlSurface,
          ),
        ),
      )
      .padding(topPadding)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.heroes_map_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.ElectricBlue,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = stringResource(R.string.world_map_subtitle, allLocations.size),
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
      }
      OutlinedButton(
        onClick = onOpenFactionGuide,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, MobiusLightPalette.ElectricBlue.copy(alpha = 0.45f)),
        colors = ButtonDefaults.outlinedButtonColors(
          containerColor = MobiusLightPalette.PureWhite,
          contentColor = MobiusLightPalette.ElectricBlue,
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier
          .height(48.dp)
          .shadow(2.dp, RoundedCornerShape(14.dp), ambientColor = MobiusLightPalette.ShadowTint.copy(alpha = 0.14f))
          .testTag("heroes_factions_button"),
      ) {
        Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(16.dp), tint = MobiusLightPalette.ElectricBlue)
        Spacer(modifier = Modifier.width(4.dp))
        Text("FACTIONS", style = MaterialTheme.typography.labelSmall, color = MobiusLightPalette.ElectricBlue)
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Interactive rotating Planet Mobius centerpiece (HD pixel-art orthographic globe)
    PlanetMobiusGlobe(
      locations = allLocations,
      selectedLocationId = selectedLocation?.id,
      centerLonDeg = state.planetCenterLonDeg,
      onRotationSettled = onRotationSettled,
      onSelectLocation = onSelectLocation,
      modifier = Modifier
        .fillMaxWidth()
        .height(336.dp),
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Selected location information panel (honest status, real art only, Frontier Coast entry)
    if (selectedLocation != null) {
      LocationInfoPanel(
        location = selectedLocation,
        onEnterLocation = onEnterLocation,
      )
      Spacer(modifier = Modifier.height(14.dp))
    }

    // Region filter chips for browsing the 45 canonical locations cleanly
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.world_map_directory_label),
        style = MaterialTheme.typography.labelSmall,
        color = MobiusLightPalette.InkSecondary,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = "${filteredLocations.size} shown",
        style = MaterialTheme.typography.labelSmall,
        color = MobiusLightPalette.InkMuted,
      )
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      RegionFilterChip(
        label = "All (${allLocations.size})",
        accent = MobiusLightPalette.ElectricBlue,
        selected = state.selectedRegionFilter == null,
        onClick = { onSetRegionFilter(null) },
        testTag = "region_filter_all",
      )
      MobiusRegionGroup.entries.forEach { group ->
        val count = allLocations.count { it.definition.regionGroup == group }
        RegionFilterChip(
          label = "${group.label} ($count)",
          accent = Color(group.accentColorHex),
          selected = state.selectedRegionFilter == group,
          onClick = { onSetRegionFilter(group) },
          testTag = "region_filter_${group.name.lowercase()}",
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    filteredLocations.forEach { loc ->
      LocationDirectoryCard(
        location = loc,
        isSelected = loc.id == selectedLocation?.id,
        onClick = {
          onSelectLocation(loc.id)
          onRotationSettled(loc.definition.anchor.longitudeDeg)
        },
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 8.dp)
          .testTag("location_card_${loc.id}"),
      )
    }

    Text(
      text = stringResource(R.string.world_map_exclusions_note),
      style = MaterialTheme.typography.labelSmall,
      color = MobiusLightPalette.InkMuted,
      modifier = Modifier.padding(vertical = 8.dp),
    )

    Spacer(modifier = Modifier.height(12.dp))
  }
}

@Composable
private fun RegionFilterChip(
  label: String,
  accent: Color,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = if (selected) accent else MobiusLightPalette.PureWhite,
    border = BorderStroke(1.2.dp, if (selected) accent else MobiusLightPalette.SoftDivider),
    shadowElevation = if (selected) 2.dp else 0.dp,
    modifier = Modifier
      .height(48.dp)
      .testTag(testTag),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(horizontal = 12.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = if (selected) Color.White else MobiusLightPalette.InkPrimary,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun LocationDirectoryCard(
  location: ResolvedMobiusLocation,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val status = location.displayStatus
  val statusColor = markerColorForStatus(status, location.definition.regionGroup.accentColorHex)
  val isPlayable = location.definition.hasPlayableContent

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = when {
      isSelected -> MobiusLightPalette.PureWhite
      isPlayable -> MobiusLightPalette.PureWhite
      else -> MobiusLightPalette.SoftFrost
    },
    shadowElevation = if (isSelected || isPlayable) 3.dp else 0.dp,
    border = BorderStroke(
      width = if (isSelected) 1.8.dp else 1.dp,
      color = if (isSelected) statusColor else if (isPlayable) statusColor.copy(alpha = 0.45f) else MobiusLightPalette.SoftDivider,
    ),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(12.dp)
          .clip(CircleShape)
          .background(statusColor),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = location.displayName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = if (isPlayable || isSelected) FontWeight.Bold else FontWeight.Medium,
          color = if (isPlayable || isSelected) MobiusLightPalette.InkPrimary else MobiusLightPalette.InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = location.definition.regionGroup.label,
          style = MaterialTheme.typography.labelSmall,
          color = MobiusLightPalette.InkMuted,
          maxLines = 1,
        )
      }
      PlaceholderTag(
        text = when (status) {
          LocationImplementationStatus.COMPLETED -> "100%"
          LocationImplementationStatus.IMPLEMENTED -> location.completionPercent?.let { "$it%" } ?: "PLAYABLE"
          LocationImplementationStatus.PLANNED -> "PLANNED"
          LocationImplementationStatus.LOCKED -> "LOCKED"
          LocationImplementationStatus.PLACEHOLDER -> "FUTURE"
        },
        accent = statusColor,
        useLightFoundation = true,
      )
    }
  }
}

@Composable
private fun ZoneExplorationGridView(
  zone: WorldZone,
  selectedNodeId: String?,
  acts: List<PlayableActSummary>,
  unlockedLevelIds: Set<String>,
  completedLevelIds: Set<String>,
  isZoneComplete: Boolean,
  onPlayAct: ((String) -> Unit)?,
  onBack: () -> Unit,
  onSelectNode: (String) -> Unit,
  onDiscoverSecrets: () -> Unit,
  onLaunchPreview: (ExplorationNode) -> Unit,
  topPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  val visibleNodes = zone.explorationNodes.filter { !it.isHiddenSecret || it.isDiscovered }
  val hiddenCount = zone.explorationNodes.count { it.isHiddenSecret && !it.isDiscovered }
  val selectedNode = visibleNodes.firstOrNull { it.id == selectedNodeId } ?: visibleNodes.firstOrNull()
  val zoneAccent = readableAccentOnWhite(zone.factionConcept.colorHex)

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          listOf(MobiusLightPalette.PureWhite, zoneAccent.copy(alpha = 0.08f), MobiusLightPalette.PearlSurface),
        ),
      )
      .padding(topPadding)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("zone_grid_back_button"),
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Mobius map", tint = zoneAccent)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = zone.label,
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Grid Exploration Map · Stable Numbering",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
      }
      if (hiddenCount > 0) {
        OutlinedButton(
          onClick = onDiscoverSecrets,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MobiusLightPalette.PureWhite,
            contentColor = MobiusLightPalette.EmeraldGreen,
          ),
          border = BorderStroke(1.25.dp, MobiusLightPalette.EmeraldGreen),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier
            .height(48.dp)
            .testTag("discover_secret_button"),
        ) {
          Icon(Icons.Outlined.Radar, contentDescription = null, modifier = Modifier.size(16.dp), tint = MobiusLightPalette.EmeraldGreen)
          Spacer(modifier = Modifier.width(4.dp))
          Text("SCAN", style = MaterialTheme.typography.labelSmall, color = MobiusLightPalette.EmeraldGreen)
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Repository-backed Playable Campaign Acts strip (connected to PlayableStageRuntime)
    if (acts.isNotEmpty() && onPlayAct != null) {
      Surface(
        color = MobiusLightPalette.PureWhite,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 3.dp,
        border = BorderStroke(
          1.25.dp,
          if (isZoneComplete) MobiusLightPalette.EmeraldGreen.copy(alpha = 0.55f)
          else zoneAccent.copy(alpha = 0.30f),
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("zone_playable_acts_card"),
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
            Text(
              text = stringResource(R.string.heroes_playable_acts_label),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MobiusLightPalette.InkPrimary,
            )
            if (isZoneComplete) {
              Surface(
                color = MobiusLightPalette.EmeraldGreen.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("zone_complete_badge"),
              ) {
                Text(
                  text = stringResource(R.string.heroes_zone_complete_badge),
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  color = MobiusLightPalette.EmeraldGreen,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
          }

          acts.forEach { act ->
            val isCompleted = act.levelId in completedLevelIds
            val isUnlocked = act.levelId in unlockedLevelIds || isCompleted
            val statusColor = when {
              isCompleted -> MobiusLightPalette.EmeraldGreen
              isUnlocked -> MobiusLightPalette.ElectricBlue
              else -> MobiusLightPalette.InkMuted
            }
            val statusLabel = when {
              isCompleted -> stringResource(R.string.heroes_act_completed)
              isUnlocked -> "READY"
              else -> stringResource(R.string.heroes_act_locked)
            }
            Surface(
              color = if (isUnlocked) MobiusLightPalette.PearlSurface else MobiusLightPalette.PearlSurface.copy(alpha = 0.55f),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(
                width = 1.dp,
                color = if (isCompleted) MobiusLightPalette.EmeraldGreen.copy(alpha = 0.45f)
                else MobiusLightPalette.SoftDivider,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("zone_act_row_${act.levelId}"),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = "Act ${act.actNumber}",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      color = if (isUnlocked) MobiusLightPalette.InkPrimary else MobiusLightPalette.InkMuted,
                    )
                    Surface(
                      color = statusColor.copy(alpha = 0.14f),
                      shape = RoundedCornerShape(6.dp),
                    ) {
                      Text(
                        text = statusLabel,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                      )
                    }
                    if (act.hasBossEncounter) {
                      Surface(
                        color = Color(0xFFD32F2F).copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp),
                      ) {
                        Text(
                          text = stringResource(R.string.heroes_act_boss_badge),
                          fontSize = 9.sp,
                          fontWeight = FontWeight.Bold,
                          color = Color(0xFFD32F2F),
                          modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                      }
                    }
                  }
                  Text(
                    text = act.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MobiusLightPalette.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Button(
                  onClick = { onPlayAct(act.levelId) },
                  enabled = isUnlocked,
                  shape = RoundedCornerShape(12.dp),
                  colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCompleted) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.ElectricBlue,
                    contentColor = MobiusLightPalette.PureWhite,
                    disabledContainerColor = MobiusLightPalette.SoftDivider,
                    disabledContentColor = MobiusLightPalette.InkMuted,
                  ),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                  modifier = Modifier
                    .height(48.dp)
                    .testTag("zone_act_play_${act.levelId}"),
                ) {
                  if (isUnlocked) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(stringResource(R.string.heroes_act_play), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  } else {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(stringResource(R.string.heroes_act_locked), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
    }

    // Luminous Branching Grid Tabletop Card
    Surface(
      color = MobiusLightPalette.PureWhite,
      shape = RoundedCornerShape(22.dp),
      shadowElevation = 5.dp,
      border = BorderStroke(1.25.dp, zoneAccent.copy(alpha = 0.35f)),
      modifier = Modifier
        .fillMaxWidth()
        .height(270.dp),
    ) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.radialGradient(
              listOf(zoneAccent.copy(alpha = 0.10f), MobiusLightPalette.PureWhite),
            ),
          )
          .padding(18.dp),
      ) {
        val cols = 3
        val rows = 3
        val cellW = constraints.maxWidth / cols.toFloat()
        val cellH = constraints.maxHeight / rows.toFloat()

        fun nodeCenter(node: ExplorationNode): Offset = Offset(
          x = node.gridCol * cellW + cellW / 2f,
          y = node.gridRow * cellH + cellH / 2f,
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
          for (c in 0 until cols) {
            for (r in 0 until rows) {
              drawCircle(
                color = MobiusLightPalette.SoftDivider,
                radius = 5f,
                center = Offset(c * cellW + cellW / 2f, r * cellH + cellH / 2f),
              )
            }
          }

          val byId = visibleNodes.associateBy { it.id }
          visibleNodes.forEach { from ->
            val p1 = nodeCenter(from)
            from.connectedNodeIds.forEach { targetId ->
              val to = byId[targetId] ?: return@forEach
              val p2 = nodeCenter(to)
              drawLine(
                color = if (to.isHiddenSecret) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.ElectricBlue.copy(alpha = 0.65f),
                start = p1,
                end = p2,
                strokeWidth = 3.5f,
                pathEffect = if (to.isHiddenSecret) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null,
              )
            }
          }
        }

        visibleNodes.forEach { node ->
          val center = nodeCenter(node)
          val isSelected = selectedNode?.id == node.id
          val nodeColor = when (node.type) {
            ExplorationNodeType.BOSS -> MobiusLightPalette.EnergeticRed
            ExplorationNodeType.SECRET -> MobiusLightPalette.EmeraldGreen
            ExplorationNodeType.EMERALD_TRIAL -> MobiusLightPalette.WarmGold
            ExplorationNodeType.CHARACTER_UNLOCK -> MobiusLightPalette.RichPurple
            else -> MobiusLightPalette.ElectricBlue
          }
          Surface(
            onClick = { onSelectNode(node.id) },
            shape = RoundedCornerShape(14.dp),
            color = if (isSelected) nodeColor.copy(alpha = 0.12f) else MobiusLightPalette.PureWhite,
            shadowElevation = if (isSelected) 4.dp else 2.dp,
            border = BorderStroke(
              width = if (isSelected) 2.dp else 1.25.dp,
              color = if (node.isCompleted) MobiusLightPalette.EmeraldGreen else nodeColor,
            ),
            modifier = Modifier
              .offset { IntOffset((center.x).roundToInt() - 62, (center.y).roundToInt() - 36) }
              .size(width = 86.dp, height = 56.dp)
              .testTag("grid_node_${node.stableCode}"),
          ) {
            Column(
              modifier = Modifier.fillMaxSize().padding(4.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Text(
                text = node.stableCode,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = if (node.isCompleted) MobiusLightPalette.EmeraldGreen else nodeColor,
              )
              Text(
                text = node.type.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                color = MobiusLightPalette.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (hiddenCount > 0) {
      Text(
        text = "$hiddenCount hidden secret branch in this zone. Tap SCAN to verify stable numbering stays unchanged.",
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.EmeraldGreen,
      )
      Spacer(modifier = Modifier.height(10.dp))
    }

    // Selected Node Details Panel
    selectedNode?.let { node ->
      Surface(
        color = MobiusLightPalette.PureWhite,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 4.dp,
        border = BorderStroke(1.25.dp, zoneAccent.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            PlaceholderTag(
              text = "${node.stableCode} · ${node.type.label.uppercase()}",
              accent = MobiusLightPalette.ElectricBlue,
              useLightFoundation = true,
            )
            PlaceholderTag(
              text = if (node.isCompleted) "REVISIT READY" else if (node.isUnlocked) "OPEN" else "LOCKED",
              accent = if (node.isCompleted) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.WarmGold,
              useLightFoundation = true,
            )
          }
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = node.title,
            style = MaterialTheme.typography.titleLarge,
            color = MobiusLightPalette.InkPrimary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Rewards: ${node.rewardPreview}",
            style = MaterialTheme.typography.bodyMedium,
            color = MobiusLightPalette.InkSecondary,
          )
          if (node.requiredTraversalTag != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Branch Requirement: ${node.requiredTraversalTag} character tag",
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.WarmGold,
            )
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = if (node.isBossEncounter) {
              "Encounter blueprint: Multi-part boss camera & targetable components"
            } else {
              "Encounter blueprint: ${node.enemyFormationPreviewCount} enemy formation slots"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.ElectricBlue,
          )
          Spacer(modifier = Modifier.height(12.dp))
          Button(
            onClick = { onLaunchPreview(node) },
            colors = ButtonDefaults.buttonColors(
              containerColor = MobiusLightPalette.ElectricBlue,
              contentColor = MobiusLightPalette.PureWhite,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("launch_stage_preview_button"),
          ) {
            Icon(Icons.Outlined.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "PREVIEW SIDE-SCROLL → BATTLEFIELD",
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(20.dp))
  }
}
