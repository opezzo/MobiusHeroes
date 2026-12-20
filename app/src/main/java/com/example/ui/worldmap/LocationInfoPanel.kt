package com.example.ui.worldmap

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.world.LocationImplementationStatus
import com.example.domain.world.ResolvedMobiusLocation
import com.example.ui.theme.MobiusLightPalette

/**
 * Compact, honest location details panel shown below the Planet Mobius globe.
 * - Displays actual environmental artwork only when verified project assets exist.
 * - Allows entering `IMPLEMENTED` / `COMPLETED` unlocked locations (Frontier Coast) into
 *   the reusable Exploration Grid hierarchy (`Planet Mobius -> Location -> Grid -> Act`).
 * - Clearly marks `PLANNED` (Canyon Run) and `PLACEHOLDER` destinations as non-playable
 *   with zero fake acts, rewards, or completion percentages.
 */
@Composable
fun LocationInfoPanel(
  location: ResolvedMobiusLocation,
  onEnterLocation: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val status = location.displayStatus
  val statusColor = markerColorForStatus(status, location.definition.regionGroup.accentColorHex)
  val artworkResId = when (location.definition.artworkResName) {
    "img_env_coast_parallax" -> R.drawable.img_env_coast_parallax
    else -> null
  }

  Surface(
    color = MobiusLightPalette.PureWhite,
    shape = RoundedCornerShape(20.dp),
    shadowElevation = 4.dp,
    border = BorderStroke(
      width = 1.25.dp,
      color = statusColor.copy(alpha = if (location.canEnterLocation) 0.55f else 0.30f),
    ),
    modifier = modifier
      .fillMaxWidth()
      .testTag("location_info_panel"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      // Optional verified environment artwork header (never fake placeholder stock art)
      if (artworkResId != null) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp)),
        ) {
          Image(
            painter = painterResource(id = artworkResId),
            contentDescription = "${location.displayName} artwork",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)),
                ),
              ),
          )
          StatusBadgePill(
            status = status,
            color = statusColor,
            onDarkBackground = true,
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(8.dp),
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          val regionEyebrow = if (location.isSubZone && !location.parentZoneDisplayName.isNullOrBlank()) {
            "SUB-ZONE OF ${location.parentZoneDisplayName.uppercase()}"
          } else {
            "PRIMARY ZONE · ${location.definition.regionGroup.label.uppercase()}"
          }
          Text(
            text = regionEyebrow,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color(location.definition.regionGroup.accentColorHex),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(
              if (location.isSubZone) "location_panel_subzone_parent_badge"
              else "location_panel_primary_zone_badge",
            ),
          )
          Text(
            text = location.displayName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MobiusLightPalette.InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (artworkResId == null) {
          StatusBadgePill(
            status = status,
            color = statusColor,
            onDarkBackground = false,
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      val descriptionText = location.definition.description
        ?: if (location.isSubZone && !location.parentZoneDisplayName.isNullOrBlank()) {
          stringResource(R.string.world_map_subzone_placeholder_description, location.parentZoneDisplayName)
        } else {
          stringResource(R.string.world_map_placeholder_description)
        }
      Text(
        text = descriptionText,
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkSecondary,
        modifier = Modifier.testTag("location_panel_description"),
      )

      // Real completion & act metadata strictly when production content exists
      if (location.definition.hasPlayableContent) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (location.playableAreaCount > 0) {
            InfoMetaChip(
              label = "Areas",
              value = "${location.playableAreaCount} Active",
              accent = MobiusLightPalette.ElectricBlue,
            )
          } else if (location.playableActCount > 0) {
            InfoMetaChip(
              label = "Acts",
              value = "${location.playableActCount} Playable",
              accent = MobiusLightPalette.ElectricBlue,
            )
          }
          if (location.subZoneCount > 0) {
            InfoMetaChip(
              label = "Sub-zones",
              value = "${location.subZoneCount}",
              accent = MobiusLightPalette.RichPurple,
            )
          } else if (location.availableDestinationCount > 0) {
            InfoMetaChip(
              label = "Grid",
              value = "${location.availableDestinationCount} Open",
              accent = MobiusLightPalette.RichPurple,
            )
          }
          location.completionPercent?.let { pct ->
            InfoMetaChip(
              label = "Progress",
              value = "$pct%",
              accent = MobiusLightPalette.EmeraldGreen,
            )
          }
        }
        location.completionPercent?.let { pct ->
          Spacer(modifier = Modifier.height(8.dp))
          LinearProgressIndicator(
            progress = { (pct / 100f).coerceIn(0f, 1f) },
            color = if (location.isCompleted) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.ElectricBlue,
            trackColor = MobiusLightPalette.SoftDivider,
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
          )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
          onClick = { onEnterLocation(location.id) },
          enabled = location.canEnterLocation,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = if (location.isCompleted) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.ElectricBlue,
            contentColor = MobiusLightPalette.PureWhite,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("location_panel_enter_button"),
        ) {
          Icon(Icons.Outlined.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.world_map_enter_location),
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.width(4.dp))
          Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
        }
      } else {
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          color = if (status == LocationImplementationStatus.PLANNED) {
            Color(0xFFFFF3E0)
          } else {
            MobiusLightPalette.PearlSurface
          },
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(
            width = 1.dp,
            color = if (status == LocationImplementationStatus.PLANNED) {
              Color(0xFFE65100).copy(alpha = 0.35f)
            } else {
              MobiusLightPalette.SoftDivider
            },
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("location_panel_unplayable_notice"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = if (status == LocationImplementationStatus.PLANNED) {
                Icons.Filled.Schedule
              } else {
                Icons.Filled.Public
              },
              contentDescription = null,
              tint = statusColor,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = if (status == LocationImplementationStatus.PLANNED) {
                stringResource(R.string.world_map_planned_notice)
              } else {
                stringResource(R.string.world_map_future_notice)
              },
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.InkSecondary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StatusBadgePill(
  status: LocationImplementationStatus,
  color: Color,
  onDarkBackground: Boolean,
  modifier: Modifier = Modifier,
) {
  val bg = if (onDarkBackground) color.copy(alpha = 0.92f) else color.copy(alpha = 0.14f)
  val fg = if (onDarkBackground) Color.White else color
  Surface(
    color = bg,
    shape = RoundedCornerShape(8.dp),
    modifier = modifier.testTag("location_status_badge"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (status == LocationImplementationStatus.COMPLETED) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = fg, modifier = Modifier.size(11.dp))
      }
      Text(
        text = status.displayLabel.uppercase(),
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        color = fg,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun InfoMetaChip(
  label: String,
  value: String,
  accent: Color,
) {
  Surface(
    color = accent.copy(alpha = 0.10f),
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(text = "$label:", fontSize = 10.sp, color = MobiusLightPalette.InkSecondary)
      Text(text = value, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accent)
    }
  }
}
