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
import com.example.ui.components.PlaceholderTag
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.readableAccentOnWhite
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
) {
  val selectedZone = state.selectedZone

  if (selectedZone != null) {
    BackHandler { onExitZoneGrid() }
    ZoneExplorationGridView(
      zone = selectedZone,
      selectedNodeId = state.selectedNodeId,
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
      onSelectZone = onSelectZone,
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
  onSelectZone: (String) -> Unit,
  onOpenFactionGuide: () -> Unit,
  topPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  val infinite = rememberInfiniteTransition(label = "holo_globe")
  val sweep by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(8000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "sweep",
  )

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
      Column {
        Text(
          text = stringResource(R.string.heroes_map_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.ElectricBlue,
        )
        Text(
          text = "Holographic World Map · Placeholder Geography",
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

    Spacer(modifier = Modifier.height(12.dp))

    // Luminous DS Lite Holographic Globe Tabletop Container
    Surface(
      color = MobiusLightPalette.PureWhite,
      shape = RoundedCornerShape(24.dp),
      shadowElevation = 6.dp,
      border = BorderStroke(1.25.dp, MobiusLightPalette.SkyBlue.copy(alpha = 0.45f)),
      modifier = Modifier
        .fillMaxWidth()
        .height(320.dp),
    ) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.radialGradient(
              colors = listOf(Color(0xFFD9F1FF), Color(0xFFF3F9FF), MobiusLightPalette.PureWhite),
            ),
          ),
      ) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()

        Canvas(modifier = Modifier.fillMaxSize()) {
          // Subtle sky-blue holographic grid
          val step = 36f
          var gx = 0f
          while (gx < size.width) {
            drawLine(
              color = MobiusLightPalette.SkyBlue.copy(alpha = 0.14f),
              start = Offset(gx, 0f),
              end = Offset(gx, size.height),
              strokeWidth = 1f,
            )
            gx += step
          }
          var gy = 0f
          while (gy < size.height) {
            drawLine(
              color = MobiusLightPalette.SkyBlue.copy(alpha = 0.14f),
              start = Offset(0f, gy),
              end = Offset(size.width, gy),
              strokeWidth = 1f,
            )
            gy += step
          }

          val globeCenter = Offset(size.width * 0.46f, size.height * 0.54f)
          val globeRadius = size.minDimension * 0.38f

          // Soft sunlit sky aura
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(MobiusLightPalette.SkyBlue.copy(alpha = 0.35f), Color.Transparent),
              center = globeCenter,
              radius = globeRadius * 1.48f,
            ),
            radius = globeRadius * 1.48f,
            center = globeCenter,
          )

          // Planet Mobius vibrant jewel-like sphere
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(Color(0xFF7BE3FF), Color(0xFF1995FF), Color(0xFF004F9E)),
              center = Offset(globeCenter.x - globeRadius * 0.25f, globeCenter.y - globeRadius * 0.28f),
              radius = globeRadius * 1.18f,
            ),
            radius = globeRadius,
            center = globeCenter,
          )
          // Specular highlight gloss
          drawCircle(
            color = Color.White.copy(alpha = 0.42f),
            radius = globeRadius * 0.26f,
            center = Offset(globeCenter.x - globeRadius * 0.32f, globeCenter.y - globeRadius * 0.34f),
          )
          drawCircle(
            color = MobiusLightPalette.PureWhite.copy(alpha = 0.9f),
            radius = globeRadius,
            center = globeCenter,
            style = Stroke(width = 3f),
          )

          // Latitude arcs
          for (f in listOf(-0.45f, 0f, 0.45f)) {
            drawOval(
              color = Color.White.copy(alpha = 0.45f),
              topLeft = Offset(globeCenter.x - globeRadius, globeCenter.y + globeRadius * f - globeRadius * 0.14f),
              size = Size(globeRadius * 2f, globeRadius * 0.28f),
              style = Stroke(width = 1.5f),
            )
          }
          // Rotating meridian pulse
          val meridianWidth = globeRadius * (0.2f + 0.78f * abs(sin(sweep * Math.PI).toFloat()))
          drawOval(
            color = Color(0xFF9BFFDF).copy(alpha = 0.65f),
            topLeft = Offset(globeCenter.x - meridianWidth, globeCenter.y - globeRadius),
            size = Size(meridianWidth * 2f, globeRadius * 2f),
            style = Stroke(width = 1.6f),
          )

          // Outer orbital boundary dashed ring (separates off-world destinations)
          drawCircle(
            color = MobiusLightPalette.RichPurple.copy(alpha = 0.55f),
            radius = globeRadius * 1.28f,
            center = globeCenter,
            style = Stroke(
              width = 1.8f,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
            ),
          )

          // Dotted route connecting planetary zones only (excludes off-world)
          val planetary = state.zones.filter { !it.isOffWorld }.sortedBy { it.zoneNumber }
          for (i in 0 until planetary.lastIndex) {
            val a = planetary[i]
            val b = planetary[i + 1]
            drawLine(
              color = if (b.isUnlocked) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.InkMuted.copy(alpha = 0.48f),
              start = Offset(a.mapPositionX * size.width, a.mapPositionY * size.height),
              end = Offset(b.mapPositionX * size.width, b.mapPositionY * size.height),
              strokeWidth = 3f,
              pathEffect = if (b.isUnlocked) null else PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
            )
          }
        }

        // Interactive White-Pill Zone Markers
        state.zones.forEach { zone ->
          val color = when {
            zone.isOffWorld -> MobiusLightPalette.RichPurple
            zone.isUnlocked -> readableAccentOnWhite(zone.factionConcept.colorHex)
            else -> MobiusLightPalette.InkMuted
          }
          Box(
            modifier = Modifier
              .offset {
                IntOffset(
                  (zone.mapPositionX * wPx).roundToInt() - 36,
                  (zone.mapPositionY * hPx).roundToInt() - 28,
                )
              }
              .shadow(4.dp, RoundedCornerShape(14.dp), ambientColor = MobiusLightPalette.ShadowTint.copy(alpha = 0.2f))
              .clip(RoundedCornerShape(14.dp))
              .background(MobiusLightPalette.PureWhite.copy(alpha = 0.96f))
              .border(1.5.dp, color, RoundedCornerShape(14.dp))
              .clickable { onSelectZone(zone.id) }
              .padding(horizontal = 8.dp, vertical = 5.dp)
              .testTag("map_zone_${zone.id}"),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              if (!zone.isUnlocked) {
                Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = color, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(3.dp))
              } else {
                Box(
                  modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
                )
                Spacer(modifier = Modifier.width(4.dp))
              }
              Text(
                text = if (zone.isOffWorld) "ORBITAL" else "Z${zone.zoneNumber}",
                style = MaterialTheme.typography.labelSmall,
                color = if (zone.isUnlocked) MobiusLightPalette.InkPrimary else color,
              )
            }
          }
        }

        // Legend pill
        PlaceholderTag(
          text = "LITTLE PLANET EXCLUDED · OFF-WORLD SEPARATED",
          accent = MobiusLightPalette.RichPurple,
          useLightFoundation = true,
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 10.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    Text(
      text = "AVAILABLE & LOCKED ZONES",
      style = MaterialTheme.typography.labelSmall,
      color = MobiusLightPalette.InkSecondary,
    )
    Spacer(modifier = Modifier.height(8.dp))

    state.zones.forEach { zone ->
      ZoneListCard(
        zone = zone,
        onClick = { onSelectZone(zone.id) },
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 10.dp)
          .testTag("zone_card_${zone.id}"),
      )
    }

    Spacer(modifier = Modifier.height(16.dp))
  }
}

@Composable
private fun ZoneListCard(
  zone: WorldZone,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = if (zone.isOffWorld) {
    MobiusLightPalette.RichPurple
  } else {
    readableAccentOnWhite(zone.factionConcept.colorHex)
  }
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = if (zone.isUnlocked) MobiusLightPalette.PureWhite else MobiusLightPalette.SoftFrost,
    shadowElevation = if (zone.isUnlocked) 3.dp else 0.dp,
    border = BorderStroke(
      width = 1.2.dp,
      color = if (zone.isUnlocked) accent.copy(alpha = 0.48f) else MobiusLightPalette.SoftDivider,
    ),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier
        .background(
          if (zone.isUnlocked) {
            Brush.horizontalGradient(listOf(accent.copy(alpha = 0.08f), MobiusLightPalette.PureWhite))
          } else {
            Brush.horizontalGradient(listOf(MobiusLightPalette.SoftFrost, MobiusLightPalette.PearlSurface))
          },
        )
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(accent.copy(alpha = 0.14f))
          .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
      ) {
        if (zone.isUnlocked) {
          Text(
            text = "Z${zone.zoneNumber}",
            style = MaterialTheme.typography.titleMedium,
            color = accent,
          )
        } else {
          Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = accent, modifier = Modifier.size(20.dp))
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = zone.label,
          style = MaterialTheme.typography.titleSmall,
          color = if (zone.isUnlocked) MobiusLightPalette.InkPrimary else MobiusLightPalette.InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = zone.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = if (zone.isOffWorld) "Off-World Late Unlock" else "Influence: ${zone.factionConcept.conceptTitle}",
          style = MaterialTheme.typography.labelSmall,
          color = accent,
          maxLines = 1,
        )
      }
      PlaceholderTag(
        text = if (zone.isUnlocked) "${zone.completionPercent}%" else "LOCKED",
        accent = if (zone.isUnlocked) MobiusLightPalette.EmeraldGreen else MobiusLightPalette.InkMuted,
        useLightFoundation = true,
      )
    }
  }
}

@Composable
private fun ZoneExplorationGridView(
  zone: WorldZone,
  selectedNodeId: String?,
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
