package com.example.ui.components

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.EconomyWallet
import com.example.domain.model.HeroCharacter
import com.example.domain.model.MainTab
import com.example.ui.theme.MobiusAbyssNavy
import com.example.ui.theme.MobiusChaosEmerald
import com.example.ui.theme.MobiusDeepVoid
import com.example.ui.theme.MobiusElectricCyan
import com.example.ui.theme.MobiusGoldRing
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.MobiusOutlineGlow
import com.example.ui.theme.MobiusSurfaceSlate
import com.example.ui.theme.MobiusTextMuted
import com.example.ui.theme.MobiusTextPrimary
import com.example.ui.theme.readableAccentOnWhite
import kotlin.math.abs
import kotlin.math.sin

private val HudCapsuleShape = RoundedCornerShape(percent = 50)

/**
 * Formats currency balances cleanly without locale drift or text wrapping.
 * - `0..999_999` -> comma-grouped (`1,480`, `999,999`)
 * - `1_000_000..999_949_999` -> compact millions (`1M`, `1.3M`, `999.9M`)
 * - `>= 999_950_000` -> `999M+`
 */
internal fun formatHudBalance(amount: Int): String {
  val safe = amount.coerceAtLeast(0)
  if (safe < 1_000_000) {
    val raw = safe.toString()
    if (raw.length <= 3) return raw
    val sb = StringBuilder(raw.length + 1)
    for (i in raw.indices) {
      val remaining = raw.length - i
      if (i > 0 && remaining % 3 == 0) {
        sb.append(',')
      }
      sb.append(raw[i])
    }
    return sb.toString()
  }
  if (safe >= 999_950_000) return "999M+"
  val tenths = (safe.toLong() + 50_000L) / 100_000L
  val whole = tenths / 10L
  val rem = tenths % 10L
  return if (rem == 0L) "${whole}M" else "${whole}.${rem}M"
}

/**
 * Shared three-element rectangular-oval HUD:
 * 1. Coins (backed by canonical `wallet.goldRings`)
 * 2. Shards (backed by canonical `wallet.chaosShards`)
 * 3. Profile (player identity + access to `ProfileScreen`)
 */
@Composable
fun PersistentTopHud(
  wallet: EconomyWallet,
  playerName: String,
  accountLevel: Int,
  favoriteColorHex: Long,
  onProfileClick: () -> Unit,
  useLightFoundation: Boolean = false,
  environmentAccent: Color = MobiusLightPalette.ElectricBlue,
  compact: Boolean = false,
  applyStatusBarPadding: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val coinsAccent = if (useLightFoundation) MobiusLightPalette.WarmGold else MobiusGoldRing
  val shardsAccent = if (useLightFoundation) MobiusLightPalette.EmeraldGreen else MobiusChaosEmerald
  val profileAccent = if (useLightFoundation) environmentAccent else MobiusElectricCyan
  val coinsLabelColor = if (useLightFoundation) Color(0xFF945E00) else Color(0xFFFFE082)
  val shardsLabelColor = if (useLightFoundation) Color(0xFF007A58) else Color(0xFF8CFFDC)
  val profileLevelColor = if (useLightFoundation) environmentAccent else MobiusElectricCyan
  val primaryText = if (useLightFoundation) MobiusLightPalette.InkPrimary else MobiusTextPrimary

  val formattedCoins = formatHudBalance(wallet.goldRings)
  val formattedShards = formatHudBalance(wallet.chaosShards)
  val coinsDesc = "${stringResource(R.string.hud_rings_desc)}: $formattedCoins"
  val shardsDesc = "${stringResource(R.string.hud_shards_desc)}: $formattedShards"
  val firstName = playerName.trim().substringBefore(" ").ifBlank { playerName.ifBlank { "Hero" } }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier),
    contentAlignment = Alignment.TopCenter,
  ) {
    val isNarrow = maxWidth < 360.dp
    val capsuleHeight = 48.dp
    val horizontalOuterPadding = when {
      compact -> 0.dp
      isNarrow -> 8.dp
      else -> 12.dp
    }
    val verticalOuterPadding = if (compact) 0.dp else 8.dp
    val itemGap = if (isNarrow || compact) 5.dp else 8.dp
    val iconBadgeSize = if (isNarrow || compact) 20.dp else 26.dp
    val iconInnerSize = if (isNarrow || compact) 13.dp else 16.dp
    val avatarSize = if (isNarrow || compact) 26.dp else 30.dp
    val innerHorizontalPad = if (isNarrow || compact) 6.dp else 9.dp
    val innerGap = if (isNarrow || compact) 4.dp else 6.dp

    Row(
      modifier = Modifier
        .widthIn(max = 580.dp)
        .fillMaxWidth()
        .padding(horizontal = horizontalOuterPadding, vertical = verticalOuterPadding)
        .testTag("mobius_resource_hud"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(itemGap),
    ) {
      // 1. Coins capsule (backed by wallet.goldRings)
      HudResourceCapsule(
        label = stringResource(R.string.hud_coins_label),
        value = formattedCoins,
        labelColor = coinsLabelColor,
        valueColor = primaryText,
        accentColor = coinsAccent,
        useLightFoundation = useLightFoundation,
        capsuleHeight = capsuleHeight,
        iconBadgeSize = iconBadgeSize,
        innerHorizontalPad = innerHorizontalPad,
        innerGap = innerGap,
        isNarrow = isNarrow,
        contentDesc = coinsDesc,
        modifier = Modifier
          .weight(1f)
          .testTag("hud_gold_rings"),
        leadingIcon = { GoldRingIcon(modifier = Modifier.size(iconInnerSize)) },
      )

      // 2. Shards capsule (backed by wallet.chaosShards)
      HudResourceCapsule(
        label = stringResource(R.string.hud_shards_label),
        value = formattedShards,
        labelColor = shardsLabelColor,
        valueColor = primaryText,
        accentColor = shardsAccent,
        useLightFoundation = useLightFoundation,
        capsuleHeight = capsuleHeight,
        iconBadgeSize = iconBadgeSize,
        innerHorizontalPad = innerHorizontalPad,
        innerGap = innerGap,
        isNarrow = isNarrow,
        contentDesc = shardsDesc,
        modifier = Modifier
          .weight(1f)
          .testTag("hud_chaos_shards"),
        leadingIcon = { ChaosShardIcon(modifier = Modifier.size(iconInnerSize)) },
      )

      // 3. Profile capsule (rectangular-oval match + guaranteed >= 48dp touch target)
      val profileBrush = if (useLightFoundation) {
        Brush.verticalGradient(
          listOf(
            MobiusLightPalette.PureWhite,
            lerp(MobiusLightPalette.PureWhite, profileAccent, 0.08f),
          ),
        )
      } else {
        Brush.verticalGradient(
          listOf(
            MobiusAbyssNavy.copy(alpha = 0.94f),
            MobiusDeepVoid.copy(alpha = 0.94f),
          ),
        )
      }

      Surface(
        onClick = onProfileClick,
        shape = HudCapsuleShape,
        color = Color.Transparent,
        border = BorderStroke(
          width = if (useLightFoundation) 1.5.dp else 1.25.dp,
          color = profileAccent.copy(alpha = if (useLightFoundation) 0.58f else 0.68f),
        ),
        shadowElevation = if (useLightFoundation) 3.dp else 0.dp,
        modifier = Modifier
          .weight(1.18f)
          .minimumInteractiveComponentSize()
          .heightIn(min = capsuleHeight)
          .testTag("hud_profile_button")
          .semantics { contentDescription = "Open profile for $playerName level $accountLevel" },
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(capsuleHeight)
            .clip(HudCapsuleShape)
            .background(profileBrush)
            .padding(start = innerHorizontalPad + 2.dp, end = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.Center,
          ) {
            Text(
              text = "LV.$accountLevel",
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (isNarrow) 8.sp else 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
                lineHeight = 10.sp,
              ),
              color = profileLevelColor,
              maxLines = 1,
              softWrap = false,
            )
            Text(
              text = firstName,
              style = MaterialTheme.typography.labelMedium.copy(
                fontSize = if (isNarrow) 11.sp else 12.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 14.sp,
              ),
              color = primaryText,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.width(innerGap))
          Box(
            modifier = Modifier
              .size(avatarSize)
              .clip(CircleShape)
              .background(
                Brush.linearGradient(
                  if (useLightFoundation) {
                    listOf(Color(favoriteColorHex), environmentAccent)
                  } else {
                    listOf(Color(favoriteColorHex), MobiusSurfaceSlate)
                  },
                ),
              )
              .border(
                width = 1.5.dp,
                color = if (useLightFoundation) MobiusLightPalette.PureWhite else MobiusElectricCyan,
                shape = CircleShape,
              ),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = firstName.take(1).uppercase(),
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (isNarrow) 10.5.sp else 12.sp,
              ),
              color = MobiusLightPalette.PureWhite,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HudResourceCapsule(
  label: String,
  value: String,
  labelColor: Color,
  valueColor: Color,
  accentColor: Color,
  useLightFoundation: Boolean,
  capsuleHeight: Dp,
  iconBadgeSize: Dp,
  innerHorizontalPad: Dp,
  innerGap: Dp,
  isNarrow: Boolean,
  contentDesc: String,
  leadingIcon: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  val capsuleBrush = if (useLightFoundation) {
    Brush.verticalGradient(
      listOf(
        MobiusLightPalette.PureWhite,
        lerp(MobiusLightPalette.PureWhite, accentColor, 0.09f),
      ),
    )
  } else {
    Brush.verticalGradient(
      listOf(
        MobiusAbyssNavy.copy(alpha = 0.94f),
        MobiusDeepVoid.copy(alpha = 0.94f),
      ),
    )
  }
  val valueFontSize = when {
    isNarrow && value.length >= 6 -> 11.sp
    isNarrow -> 12.sp
    value.length >= 6 -> 12.sp
    else -> 13.sp
  }

  Surface(
    shape = HudCapsuleShape,
    color = Color.Transparent,
    border = BorderStroke(
      width = if (useLightFoundation) 1.5.dp else 1.25.dp,
      color = accentColor.copy(alpha = if (useLightFoundation) 0.60f else 0.62f),
    ),
    shadowElevation = if (useLightFoundation) 3.dp else 0.dp,
    modifier = modifier
      .height(capsuleHeight)
      .semantics(mergeDescendants = true) { contentDescription = contentDesc },
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(capsuleHeight)
        .clip(HudCapsuleShape)
        .background(capsuleBrush)
        .padding(horizontal = innerHorizontalPad),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(iconBadgeSize)
          .clip(CircleShape)
          .background(accentColor.copy(alpha = if (useLightFoundation) 0.14f else 0.22f))
          .border(1.dp, accentColor.copy(alpha = 0.40f), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        leadingIcon()
      }
      Spacer(modifier = Modifier.width(innerGap))
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.Center,
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(
            fontSize = if (isNarrow) 8.sp else 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = if (isNarrow) 0.4.sp else 0.6.sp,
            lineHeight = 10.sp,
          ),
          color = labelColor,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = value,
          style = MaterialTheme.typography.labelLarge.copy(
            fontSize = valueFontSize,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 15.sp,
          ),
          color = valueColor,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun GoldRingIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val strokeWidth = size.minDimension * 0.22f
    val radius = (size.minDimension - strokeWidth) / 2f
    drawCircle(
      color = Color(0xFFD98A00),
      radius = radius,
      center = Offset(center.x, center.y + size.minDimension * 0.04f),
      style = Stroke(width = strokeWidth),
    )
    drawCircle(
      color = MobiusGoldRing,
      radius = radius,
      center = center,
      style = Stroke(width = strokeWidth),
    )
    drawCircle(
      color = Color(0xFFFFF1A8),
      radius = strokeWidth * 0.45f,
      center = Offset(center.x - radius * 0.55f, center.y - radius * 0.55f),
    )
  }
}

@Composable
fun ChaosShardIcon(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
      moveTo(w * 0.5f, h * 0.05f)
      lineTo(w * 0.9f, h * 0.46f)
      lineTo(w * 0.5f, h * 0.95f)
      lineTo(w * 0.1f, h * 0.46f)
      close()
    }
    drawPath(
      path = path,
      brush = Brush.linearGradient(
        listOf(Color(0xFF9BFFDF), MobiusChaosEmerald, Color(0xFF009B72)),
      ),
    )
    drawPath(
      path = path,
      color = Color.White.copy(alpha = 0.65f),
      style = Stroke(width = w * 0.06f),
    )
    // Inner highlight facet
    val facet = Path().apply {
      moveTo(w * 0.5f, h * 0.16f)
      lineTo(w * 0.66f, h * 0.46f)
      lineTo(w * 0.5f, h * 0.72f)
      lineTo(w * 0.34f, h * 0.46f)
      close()
    }
    drawPath(facet, color = Color.White.copy(alpha = 0.3f))
  }
}

@Composable
fun PlaceholderTag(
  text: String = stringResource(R.string.placeholder_badge),
  accent: Color = MobiusElectricCyan,
  useLightFoundation: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val bg = if (useLightFoundation) MobiusLightPalette.PureWhite.copy(alpha = 0.92f) else accent.copy(alpha = 0.16f)
  val borderColor = if (useLightFoundation) accent.copy(alpha = 0.55f) else accent.copy(alpha = 0.5f)
  val textColor = if (useLightFoundation) accent else accent

  Box(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .background(bg)
      .border(1.dp, borderColor, RoundedCornerShape(8.dp))
      .padding(horizontal = 7.dp, vertical = 3.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = textColor,
      maxLines = 1,
    )
  }
}

/**
 * Primary bottom navigation bar strictly containing Team, Heroes, and Idle.
 * Explicitly respects WindowInsets.navigationBars.
 */
@Composable
fun MobiusBottomNavBar(
  currentTab: MainTab,
  onSelectTab: (MainTab) -> Unit,
  useLightFoundation: Boolean = false,
  environmentAccent: Color = MobiusLightPalette.ElectricBlue,
  modifier: Modifier = Modifier,
) {
  val containerColor = if (useLightFoundation) {
    MobiusLightPalette.PureWhite.copy(alpha = 0.97f)
  } else {
    MobiusDeepVoid.copy(alpha = 0.94f)
  }
  val borderColor = if (useLightFoundation) {
    environmentAccent.copy(alpha = 0.30f)
  } else {
    MobiusOutlineGlow.copy(alpha = 0.55f)
  }

  Surface(
    modifier = modifier.fillMaxWidth(),
    color = containerColor,
    shadowElevation = if (useLightFoundation) 8.dp else 0.dp,
    border = BorderStroke(1.dp, borderColor),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 12.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      MainNavItem(
        tab = MainTab.TEAM,
        label = stringResource(R.string.nav_team),
        selected = currentTab == MainTab.TEAM,
        onClick = { onSelectTab(MainTab.TEAM) },
        useLightFoundation = useLightFoundation,
        environmentAccent = environmentAccent,
        modifier = Modifier.weight(1f).testTag("nav_tab_team"),
      )
      MainNavItem(
        tab = MainTab.HEROES,
        label = stringResource(R.string.nav_heroes),
        selected = currentTab == MainTab.HEROES,
        onClick = { onSelectTab(MainTab.HEROES) },
        useLightFoundation = useLightFoundation,
        environmentAccent = environmentAccent,
        modifier = Modifier.weight(1f).testTag("nav_tab_heroes"),
      )
      MainNavItem(
        tab = MainTab.IDLE,
        label = stringResource(R.string.nav_idle),
        selected = currentTab == MainTab.IDLE,
        onClick = { onSelectTab(MainTab.IDLE) },
        useLightFoundation = useLightFoundation,
        environmentAccent = environmentAccent,
        modifier = Modifier.weight(1f).testTag("nav_tab_idle"),
      )
    }
  }
}

@Composable
private fun MainNavItem(
  tab: MainTab,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  useLightFoundation: Boolean = false,
  environmentAccent: Color = MobiusLightPalette.ElectricBlue,
  modifier: Modifier = Modifier,
) {
  val icon = when (tab) {
    MainTab.TEAM -> if (selected) Icons.Filled.Groups else Icons.Outlined.Groups
    MainTab.HEROES -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
    MainTab.IDLE -> if (selected) Icons.Filled.HourglassTop else Icons.Outlined.HourglassTop
  }
  val activeColor = if (useLightFoundation) environmentAccent else MobiusElectricCyan
  val inactiveColor = if (useLightFoundation) MobiusLightPalette.InkMuted else MobiusTextMuted
  val pillAlpha = if (useLightFoundation) 0.14f else 0.14f

  Column(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(16.dp))
      .background(if (selected) activeColor.copy(alpha = pillAlpha) else Color.Transparent)
      .then(
        if (selected && useLightFoundation) {
          Modifier.border(1.dp, activeColor.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
        } else Modifier,
      )
      .clickable(onClick = onClick)
      .padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (selected) activeColor else inactiveColor,
      modifier = Modifier.size(22.dp),
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = label.uppercase(),
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      ),
      color = if (selected) activeColor else inactiveColor,
      maxLines = 1,
    )
  }
}

/**
 * Adaptive NavigationRail for expanded tablet/foldable layouts.
 */
@Composable
fun MobiusNavRail(
  currentTab: MainTab,
  onSelectTab: (MainTab) -> Unit,
  useLightFoundation: Boolean = false,
  environmentAccent: Color = MobiusLightPalette.ElectricBlue,
  modifier: Modifier = Modifier,
) {
  val containerColor = if (useLightFoundation) {
    MobiusLightPalette.PureWhite.copy(alpha = 0.96f)
  } else {
    MobiusDeepVoid.copy(alpha = 0.96f)
  }
  val activeColor = if (useLightFoundation) environmentAccent else MobiusElectricCyan
  val inactiveColor = if (useLightFoundation) MobiusLightPalette.InkMuted else MobiusTextMuted

  NavigationRail(
    modifier = modifier,
    containerColor = containerColor,
  ) {
    Spacer(modifier = Modifier.height(16.dp))
    MainTab.entries.forEach { tab ->
      val selected = tab == currentTab
      val label = when (tab) {
        MainTab.TEAM -> stringResource(R.string.nav_team)
        MainTab.HEROES -> stringResource(R.string.nav_heroes)
        MainTab.IDLE -> stringResource(R.string.nav_idle)
      }
      val icon = when (tab) {
        MainTab.TEAM -> if (selected) Icons.Filled.Groups else Icons.Outlined.Groups
        MainTab.HEROES -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
        MainTab.IDLE -> if (selected) Icons.Filled.HourglassTop else Icons.Outlined.HourglassTop
      }
      NavigationRailItem(
        selected = selected,
        onClick = { onSelectTab(tab) },
        icon = { Icon(icon, contentDescription = label) },
        label = { Text(label.uppercase(), style = MaterialTheme.typography.labelSmall) },
        colors = NavigationRailItemDefaults.colors(
          selectedIconColor = activeColor,
          selectedTextColor = activeColor,
          indicatorColor = activeColor.copy(alpha = 0.16f),
          unselectedIconColor = inactiveColor,
          unselectedTextColor = inactiveColor,
        ),
      )
    }
  }
}

/**
 * Animated HD-pixel-style chibi placeholder runner silhouette rendered on a crisp pixel grid.
 * Distinct silhouettes, colors, and stride speeds prove roster variety without inventing
 * final Sonic sprite sheets prior to an approved art production plan.
 */
@Composable
fun ChibiRunnerCanvasSprite(
  character: HeroCharacter,
  spriteSize: Dp = 64.dp,
  isRunning: Boolean = true,
  phaseOffset: Float = 0f,
  showCodeLabel: Boolean = false,
  useLightFoundation: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "runner_${character.id}")
  val rawPhase by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = (Math.PI * 2).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(
        durationMillis = (520f / character.visualStyle.bobSpeedMultiplier).toInt().coerceAtLeast(300),
        easing = LinearEasing,
      ),
      repeatMode = RepeatMode.Restart,
    ),
    label = "stride_${character.id}",
  )
  val phase = if (isRunning) rawPhase + phaseOffset else 0f
  val primary = Color(character.visualStyle.primaryColorHex)
  val secondary = Color(character.visualStyle.secondaryColorHex)
  val accent = Color(character.visualStyle.accentColorHex)
  val shoe = Color(character.visualStyle.shoeColorHex)

  Column(
    modifier = modifier.semantics {
      contentDescription = "${character.displayName} placeholder sprite"
    },
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Canvas(modifier = Modifier.size(spriteSize)) {
      val grid = 16f
      val px = size.width / grid
      val bob = if (isRunning) abs(sin(phase)) * 0.7f else 0f
      val legSwing = if (isRunning) sin(phase) * 2.1f else 0f
      val lean = if (isRunning) 0.7f else 0f

      fun drawPx(x: Float, y: Float, w: Float, h: Float, color: Color) {
        drawRoundRect(
          color = color,
          topLeft = Offset(x * px, y * px),
          size = Size(w * px, h * px),
          cornerRadius = CornerRadius(px * 0.14f, px * 0.14f),
        )
      }

      // Ground shadow
      drawOval(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(3.5f * px, 14.3f * px),
        size = Size(9f * px, 1.4f * px),
      )

      // Motion speed streaks behind runner
      if (isRunning) {
        drawPx(0.3f, 6.5f - bob * 0.4f, 2.2f, 0.5f, accent.copy(alpha = 0.5f))
        drawPx(0.9f, 9.0f - bob * 0.4f, 1.8f, 0.45f, accent.copy(alpha = 0.35f))
      }

      // Silhouette-specific back features (spiky quills, twin tails, armor pack, etc.)
      when (character.visualStyle.silhouetteTag) {
        "Spiky" -> {
          drawPx(2.2f, 2.8f - bob, 3.6f, 1.8f, primary)
          drawPx(1.8f, 4.8f - bob, 3.8f, 1.6f, primary)
        }
        "Twin-Tail" -> {
          drawPx(1.6f, 9.4f - bob + legSwing * 0.25f, 3.8f, 1.6f, primary)
          drawPx(1.2f, 10.6f - bob + legSwing * 0.3f, 2.4f, 1.1f, secondary)
        }
        "Heavy" -> {
          drawPx(2.4f, 4.0f - bob, 3.2f, 3.8f, primary.copy(alpha = 0.9f))
          drawPx(10.0f, 8.2f - bob, 2.2f, 2.0f, accent)
        }
        "Tech" -> {
          drawPx(2.4f, 6.0f - bob, 2.8f, 2.8f, accent)
          drawPx(3.0f, 6.8f - bob, 1.2f, 1.2f, Color.White)
        }
        "Mystic" -> {
          drawPx(2.0f, 2.0f - bob, 3.2f, 2.4f, accent.copy(alpha = 0.85f))
          drawPx(2.4f, 5.2f - bob, 2.8f, 2.0f, primary)
        }
        else -> {
          drawPx(2.8f, 3.2f - bob, 3.0f, 2.2f, primary)
        }
      }

      // Back leg & shoe
      drawPx(6.8f - legSwing * 0.6f, 10.6f - bob, 1.6f, 2.6f, secondary)
      drawPx(6.4f - legSwing * 0.7f, 12.6f - bob, 3.2f, 1.8f, shoe)
      drawPx(6.8f - legSwing * 0.7f, 13.4f - bob, 2.2f, 0.5f, Color.White)

      // Torso
      drawPx(5.5f + lean, 7.6f - bob, 4.5f, 3.4f, primary)
      drawPx(6.8f + lean, 8.2f - bob, 2.4f, 2.2f, secondary)

      // Chibi Oversized Head
      drawPx(4.8f + lean, 2.0f - bob, 6.4f, 5.8f, primary)
      // Ear / Crest highlight
      drawPx(5.2f + lean, 0.8f - bob, 1.8f, 1.6f, primary)
      drawPx(8.2f + lean, 0.8f - bob, 1.8f, 1.6f, primary)
      // Face muzzle
      drawPx(7.4f + lean, 4.9f - bob, 3.8f, 2.5f, secondary)
      // Expressive Eyes
      drawPx(7.8f + lean, 3.2f - bob, 2.8f, 2.2f, Color.White)
      drawPx(9.4f + lean, 3.5f - bob, 0.9f, 1.5f, Color(0xFF0A1426))
      drawPx(9.6f + lean, 3.6f - bob, 0.35f, 0.45f, Color.White)

      // Front arm / glove
      drawPx(7.2f + lean + legSwing * 0.45f, 8.6f - bob, 2.6f, 1.6f, Color.White)

      // Front leg & shoe
      drawPx(7.2f + legSwing * 0.6f, 10.6f - bob, 1.6f, 2.6f, secondary)
      drawPx(6.8f + legSwing * 0.7f, 12.6f - bob, 3.4f, 1.9f, shoe)
      drawPx(7.4f + legSwing * 0.7f, 13.4f - bob, 2.4f, 0.55f, Color.White)

      // Crisp outline pixel rim highlight
      drawRoundRect(
        color = if (useLightFoundation) {
          MobiusLightPalette.InkPrimary.copy(alpha = 0.45f)
        } else {
          accent.copy(alpha = 0.5f)
        },
        topLeft = Offset((4.8f + lean) * px, (2.0f - bob) * px),
        size = Size(6.4f * px, 5.8f * px),
        cornerRadius = CornerRadius(px * 0.25f, px * 0.25f),
        style = Stroke(width = px * (if (useLightFoundation) 0.34f else 0.25f)),
      )
    }

    if (showCodeLabel) {
      val labelAccent = readableAccentOnWhite(character.visualStyle.accentColorHex)
      Spacer(modifier = Modifier.height(3.dp))
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(6.dp))
          .background(
            if (useLightFoundation) {
              MobiusLightPalette.PureWhite.copy(alpha = 0.92f)
            } else {
              MobiusDeepVoid.copy(alpha = 0.75f)
            },
          )
          .then(
            if (useLightFoundation) {
              Modifier.border(1.dp, labelAccent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            } else Modifier,
          )
          .padding(horizontal = 6.dp, vertical = 1.5.dp),
      ) {
        Text(
          text = character.codeLabel,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
          color = if (useLightFoundation) MobiusLightPalette.InkPrimary else MobiusTextPrimary,
          maxLines = 1,
        )
      }
    }
  }
}
