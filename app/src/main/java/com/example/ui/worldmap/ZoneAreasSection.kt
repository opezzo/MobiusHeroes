package com.example.ui.worldmap

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.world.LocationImplementationStatus
import com.example.domain.world.MobiusAreaType
import com.example.domain.world.ResolvedMobiusArea
import com.example.domain.world.ResolvedMobiusSubZone
import com.example.ui.theme.MobiusLightPalette

/**
 * Geographical Sub-zone selector displayed inside a Primary Zone ONLY when Sub-zones exist.
 * Primary Zones without Sub-zones omit this selector and proceed directly to their Areas.
 *
 * Sub-zones are strictly geographical subdivisions (never interchangeable with Acts or Areas).
 */
@Composable
fun ZoneSubZoneSelectorCard(
  zoneDisplayName: String,
  subZones: List<ResolvedMobiusSubZone>,
  selectedSubZoneId: String?,
  zoneAccent: Color,
  onSelectSubZone: (String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (subZones.isEmpty()) return

  Surface(
    color = MobiusLightPalette.PureWhite,
    shape = RoundedCornerShape(18.dp),
    shadowElevation = 2.dp,
    border = BorderStroke(1.2.dp, zoneAccent.copy(alpha = 0.30f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("zone_subzone_selector"),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Map,
          contentDescription = null,
          tint = zoneAccent,
          modifier = Modifier.size(16.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.heroes_zone_subzones_label),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MobiusLightPalette.InkPrimary,
          )
          Text(
            text = stringResource(R.string.heroes_zone_subzones_subtitle),
            style = MaterialTheme.typography.labelSmall,
            color = MobiusLightPalette.InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SubZoneChoiceChip(
          label = zoneDisplayName,
          badge = "MAIN ZONE",
          accent = zoneAccent,
          isSelected = selectedSubZoneId == null,
          onClick = { onSelectSubZone(null) },
          testTag = "zone_subzone_chip_main",
        )
        subZones.forEach { subZone ->
          val chipAccent = when (subZone.displayStatus) {
            LocationImplementationStatus.COMPLETED -> MobiusLightPalette.EmeraldGreen
            LocationImplementationStatus.IMPLEMENTED -> MobiusLightPalette.ElectricBlue
            LocationImplementationStatus.PLANNED -> Color(0xFFE65100)
            LocationImplementationStatus.LOCKED,
            LocationImplementationStatus.PLACEHOLDER,
            -> MobiusLightPalette.InkSecondary
          }
          val badgeText = when (subZone.displayStatus) {
            LocationImplementationStatus.COMPLETED -> "CLEAR"
            LocationImplementationStatus.IMPLEMENTED -> "SUB-ZONE"
            LocationImplementationStatus.PLANNED -> "PLANNED"
            LocationImplementationStatus.LOCKED -> "LOCKED"
            LocationImplementationStatus.PLACEHOLDER -> "FUTURE"
          }
          SubZoneChoiceChip(
            label = subZone.displayName,
            badge = badgeText,
            accent = chipAccent,
            isSelected = selectedSubZoneId == subZone.id,
            onClick = { onSelectSubZone(subZone.id) },
            testTag = "zone_subzone_chip_${subZone.id}",
          )
        }
      }
    }
  }
}

@Composable
private fun SubZoneChoiceChip(
  label: String,
  badge: String,
  accent: Color,
  isSelected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = if (isSelected) accent else MobiusLightPalette.PearlSurface,
    border = BorderStroke(1.2.dp, if (isSelected) accent else MobiusLightPalette.SoftDivider),
    shadowElevation = if (isSelected) 2.dp else 0.dp,
    modifier = Modifier
      .height(48.dp)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = if (isSelected) Color.White else MobiusLightPalette.InkPrimary,
        maxLines = 1,
      )
      Surface(
        color = if (isSelected) Color.White.copy(alpha = 0.22f) else accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
      ) {
        Text(
          text = badge,
          fontSize = 8.5.sp,
          fontWeight = FontWeight.Bold,
          color = if (isSelected) Color.White else accent,
          maxLines = 1,
          modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
      }
    }
  }
}

/**
 * Honest geographical overview shown when a selected Sub-zone does not yet have playable Areas.
 */
@Composable
fun SubZoneEmptyNoticeCard(
  subZone: ResolvedMobiusSubZone,
  parentZoneName: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MobiusLightPalette.PureWhite,
    shape = RoundedCornerShape(18.dp),
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
    modifier = modifier
      .fillMaxWidth()
      .testTag("zone_subzone_empty_notice"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "SUB-ZONE OF ${parentZoneName.uppercase()}",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MobiusLightPalette.InkSecondary,
          )
          Text(
            text = subZone.displayName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MobiusLightPalette.InkPrimary,
          )
        }
        AreaMiniPill(
          text = subZone.displayStatus.displayLabel.uppercase(),
          color = MobiusLightPalette.InkSecondary,
        )
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Public,
          contentDescription = null,
          tint = MobiusLightPalette.InkMuted,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = subZone.definition.description
            ?: stringResource(R.string.heroes_zone_subzone_empty_body, subZone.displayName, parentZoneName),
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
        )
      }
    }
  }
}

/**
 * Zone Areas selection and entry interface representing the canonical hierarchy:
 * `Planet Mobius -> Primary Zone -> Optional Sub-zone -> Areas -> Appropriate Experience`.
 *
 * Supports all [MobiusAreaType] destinations (Act, City, Town, Village, Puzzle, Ruins, Altar,
 * Challenge, Special Location, Story Location) with honest status indicators and preserves
 * existing `zone_playable_acts_card`, `zone_act_row_*`, `zone_act_play_*`, and `zone_complete_badge`
 * test tags for seamless campaign regression compatibility.
 */
@Composable
fun ZoneAreasSection(
  areas: List<ResolvedMobiusArea>,
  selectedAreaId: String?,
  isZoneComplete: Boolean,
  zoneAccent: Color,
  onSelectArea: (String) -> Unit,
  onEnterArea: (ResolvedMobiusArea) -> Unit,
  modifier: Modifier = Modifier,
  geographyHeading: String? = null,
) {
  if (areas.isEmpty()) return

  val selectedArea = areas.firstOrNull { it.id == selectedAreaId } ?: areas.firstOrNull()

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("zone_areas_section"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      color = MobiusLightPalette.PureWhite,
      shape = RoundedCornerShape(18.dp),
      shadowElevation = 3.dp,
      border = BorderStroke(
        width = 1.25.dp,
        color = if (isZoneComplete) MobiusLightPalette.EmeraldGreen.copy(alpha = 0.55f)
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
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = geographyHeading ?: stringResource(R.string.heroes_playable_acts_label),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MobiusLightPalette.InkPrimary,
            )
            Text(
              text = stringResource(R.string.heroes_zone_areas_subtitle),
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.InkSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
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

        areas.forEach { area ->
          ZoneAreaCardRow(
            area = area,
            isSelected = area.id == selectedArea?.id,
            onSelect = { onSelectArea(area.id) },
            onEnter = { onEnterArea(area) },
          )
        }

        if (selectedArea != null) {
          SelectedAreaSummaryBar(
            area = selectedArea,
            zoneAccent = zoneAccent,
            onEnter = { onEnterArea(selectedArea) },
          )
        }
      }
    }
  }
}

@Composable
private fun ZoneAreaCardRow(
  area: ResolvedMobiusArea,
  isSelected: Boolean,
  onSelect: () -> Unit,
  onEnter: () -> Unit,
) {
  val def = area.definition
  val typeAccent = accentForAreaType(area.areaType)
  val statusColor = when (area.displayStatus) {
    LocationImplementationStatus.COMPLETED -> MobiusLightPalette.EmeraldGreen
    LocationImplementationStatus.IMPLEMENTED -> MobiusLightPalette.ElectricBlue
    LocationImplementationStatus.PLANNED -> Color(0xFFE65100)
    LocationImplementationStatus.LOCKED,
    LocationImplementationStatus.PLACEHOLDER,
    -> MobiusLightPalette.InkMuted
  }
  val statusLabel = when (area.displayStatus) {
    LocationImplementationStatus.COMPLETED -> stringResource(R.string.heroes_act_completed)
    LocationImplementationStatus.IMPLEMENTED -> "READY"
    LocationImplementationStatus.PLANNED -> "PLANNED"
    LocationImplementationStatus.PLACEHOLDER -> "FUTURE"
    LocationImplementationStatus.LOCKED -> stringResource(R.string.heroes_act_locked)
  }

  val rowBg = when {
    isSelected -> MobiusLightPalette.PureWhite
    area.canEnterArea -> MobiusLightPalette.PearlSurface
    else -> MobiusLightPalette.PearlSurface.copy(alpha = 0.55f)
  }
  val borderColor = when {
    isSelected -> typeAccent
    area.isCompleted -> MobiusLightPalette.EmeraldGreen.copy(alpha = 0.45f)
    else -> MobiusLightPalette.SoftDivider
  }
  val levelId = def.playableLevelId

  Surface(
    onClick = onSelect,
    color = rowBg,
    shape = RoundedCornerShape(14.dp),
    shadowElevation = if (isSelected) 2.dp else 0.dp,
    border = BorderStroke(
      width = if (isSelected) 1.6.dp else 1.dp,
      color = borderColor,
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("zone_area_card_${area.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .then(if (levelId != null) Modifier.testTag("zone_act_row_$levelId") else Modifier)
        .padding(horizontal = 10.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        color = typeAccent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.size(34.dp),
      ) {
        Icon(
          imageVector = iconForAreaType(area.areaType),
          contentDescription = area.areaType.displayLabel,
          tint = if (area.canEnterArea) typeAccent else MobiusLightPalette.InkMuted,
          modifier = Modifier.padding(7.dp),
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          val headingText = if (area.areaType == MobiusAreaType.ACT && def.actNumber != null) {
            "Act ${def.actNumber}"
          } else {
            area.areaType.displayLabel
          }
          Text(
            text = headingText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (area.canEnterArea) MobiusLightPalette.InkPrimary else MobiusLightPalette.InkMuted,
            maxLines = 1,
          )
          AreaMiniPill(
            text = area.areaType.displayLabel.uppercase(),
            color = typeAccent,
          )
          AreaMiniPill(
            text = statusLabel,
            color = statusColor,
          )
          if (def.hasBossEncounter) {
            AreaMiniPill(
              text = stringResource(R.string.heroes_act_boss_badge),
              color = Color(0xFFD32F2F),
            )
          }
        }
        Text(
          text = area.displayName,
          style = MaterialTheme.typography.labelSmall,
          color = MobiusLightPalette.InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (def.rooms.isNotEmpty()) {
          Text(
            text = "${def.rooms.size} internal sections · ${area.entryMode.displayLabel}",
            fontSize = 10.sp,
            color = MobiusLightPalette.InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      val actionTag = if (levelId != null) {
        "zone_act_play_$levelId"
      } else {
        "zone_area_enter_${area.id}"
      }
      Button(
        onClick = onEnter,
        enabled = area.canEnterArea,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (area.isCompleted) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.ElectricBlue,
          contentColor = MobiusLightPalette.PureWhite,
          disabledContainerColor = MobiusLightPalette.SoftDivider,
          disabledContentColor = MobiusLightPalette.InkMuted,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        modifier = Modifier
          .height(48.dp)
          .testTag(actionTag),
      ) {
        if (area.canEnterArea) {
          Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(3.dp))
          Text(
            text = if (area.areaType == MobiusAreaType.ACT) {
              stringResource(R.string.heroes_act_play)
            } else {
              "ENTER"
            },
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
          )
        } else {
          Icon(
            imageVector = if (area.displayStatus == LocationImplementationStatus.LOCKED) {
              Icons.Filled.Lock
            } else {
              Icons.Filled.Schedule
            },
            contentDescription = null,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(3.dp))
          Text(
            text = statusLabel,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@Composable
private fun SelectedAreaSummaryBar(
  area: ResolvedMobiusArea,
  zoneAccent: Color,
  onEnter: () -> Unit,
) {
  val def = area.definition
  Surface(
    color = zoneAccent.copy(alpha = 0.06f),
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, zoneAccent.copy(alpha = 0.28f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("zone_selected_area_panel"),
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = area.displayName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MobiusLightPalette.InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${area.areaType.displayLabel} · ${area.entryMode.displayLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = MobiusLightPalette.InkSecondary,
            maxLines = 1,
          )
        }
        AreaMiniPill(
          text = area.displayStatus.displayLabel.uppercase(),
          color = if (area.isCompleted) MobiusLightPalette.EmeraldGreen else zoneAccent,
        )
      }

      val detailText = def.description ?: when {
        area.canEnterArea && area.areaType == MobiusAreaType.ACT ->
          "Playable side-scrolling stage routed directly into the stage runtime."
        area.canEnterArea ->
          "Selectable Area destination ready to enter."
        area.displayStatus == LocationImplementationStatus.LOCKED ->
          "Complete the prerequisite destination in this Zone to unlock."
        else ->
          "Not yet implemented — no playable destination exists yet."
      }
      Text(
        text = detailText,
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkSecondary,
      )

      Button(
        onClick = onEnter,
        enabled = area.canEnterArea,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (area.isCompleted) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.ElectricBlue,
          contentColor = MobiusLightPalette.PureWhite,
          disabledContainerColor = MobiusLightPalette.SoftDivider,
          disabledContentColor = MobiusLightPalette.InkMuted,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("zone_selected_area_enter_button"),
      ) {
        Text(
          text = if (area.canEnterArea) {
            stringResource(R.string.heroes_zone_enter_area)
          } else {
            area.displayStatus.displayLabel.uppercase()
          },
          fontWeight = FontWeight.Bold,
        )
        if (area.canEnterArea) {
          Spacer(modifier = Modifier.width(6.dp))
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun AreaMiniPill(
  text: String,
  color: Color,
) {
  Surface(
    color = color.copy(alpha = 0.14f),
    shape = RoundedCornerShape(6.dp),
  ) {
    Text(
      text = text,
      fontSize = 9.sp,
      fontWeight = FontWeight.Bold,
      color = color,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
    )
  }
}

private fun iconForAreaType(type: MobiusAreaType): ImageVector = when (type) {
  MobiusAreaType.ACT -> Icons.Outlined.PlayArrow
  MobiusAreaType.CITY -> Icons.Filled.LocationCity
  MobiusAreaType.TOWN -> Icons.Filled.Home
  MobiusAreaType.VILLAGE -> Icons.Filled.Home
  MobiusAreaType.PUZZLE -> Icons.Filled.Extension
  MobiusAreaType.RUINS -> Icons.Filled.Terrain
  MobiusAreaType.ALTAR -> Icons.Filled.AccountBalance
  MobiusAreaType.CHALLENGE -> Icons.Filled.EmojiEvents
  MobiusAreaType.SPECIAL_LOCATION -> Icons.Filled.AutoAwesome
  MobiusAreaType.STORY_LOCATION -> Icons.AutoMirrored.Filled.MenuBook
}

private fun accentForAreaType(type: MobiusAreaType): Color = when (type) {
  MobiusAreaType.ACT -> MobiusLightPalette.ElectricBlue
  MobiusAreaType.CITY -> Color(0xFF00838F)
  MobiusAreaType.TOWN -> Color(0xFF2E7D32)
  MobiusAreaType.VILLAGE -> Color(0xFF558B2F)
  MobiusAreaType.PUZZLE -> MobiusLightPalette.RichPurple
  MobiusAreaType.RUINS -> Color(0xFF8D6E63)
  MobiusAreaType.ALTAR -> MobiusLightPalette.WarmGold
  MobiusAreaType.CHALLENGE -> MobiusLightPalette.EnergeticRed
  MobiusAreaType.SPECIAL_LOCATION -> Color(0xFF6A1B9A)
  MobiusAreaType.STORY_LOCATION -> Color(0xFF1565C0)
}
