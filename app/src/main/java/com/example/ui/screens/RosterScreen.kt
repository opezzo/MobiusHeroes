package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AttributeSnapshot
import com.example.domain.model.DefiningAttribute
import com.example.domain.model.EmeraldAuraSpec
import com.example.domain.model.HeldEquipmentItem
import com.example.domain.model.HeroCharacter
import com.example.domain.animation.SonicPresentationRouter
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.components.PhysicalChaosEmeraldIcon
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.CharacterVisualTheme
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.drawCharacterMotif
import com.example.ui.theme.readableAccentOnWhite
import com.example.ui.theme.resolveCharacterVisualTheme
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

/**
 * Borderless, horizontally swipeable Roster showcase in the Mobius Heroes
 * White Foundation aesthetic.
 *
 * Strictly displays unlocked characters only, adapts background gradients and
 * decorative accents to each character's existing visual palette, preserves
 * read-only IN TEAM and FAV indicators, and keeps Combat Deployment, Running
 * Showcase, and Profile Favorite completely independent.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RosterScreen(
  state: MobiusUiState,
  onSelectCharacter: (String) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onClose() }

  val unlocked = state.unlockedCharacters
  val lockedCount = state.characters.count { !it.isUnlocked }
  val pagerState = rememberPagerState(
    initialPage = 0,
    pageCount = { unlocked.size.coerceAtLeast(1) },
  )
  val coroutineScope = rememberCoroutineScope()

  val activeHero = unlocked.getOrNull(pagerState.currentPage.coerceIn(0, (unlocked.size - 1).coerceAtLeast(0)))
  val activeTheme = remember(activeHero) { resolveCharacterVisualTheme(activeHero) }

  val animatedPrimary by animateColorAsState(
    targetValue = activeTheme.primaryAccent,
    animationSpec = tween(durationMillis = 320),
    label = "roster_primary_wash",
  )
  val animatedSecondary by animateColorAsState(
    targetValue = activeTheme.secondaryAccent,
    animationSpec = tween(durationMillis = 320),
    label = "roster_secondary_wash",
  )

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          0.0f to MobiusLightPalette.PureWhite,
          0.32f to lerp(MobiusLightPalette.PureWhite, animatedPrimary, 0.08f),
          0.74f to lerp(MobiusLightPalette.PearlSurface, animatedSecondary, 0.06f),
          1.0f to MobiusLightPalette.PearlSurface,
        ),
      )
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    // Borderless Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier.testTag("roster_back_button"),
      ) {
        Icon(
          Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back to Team",
          tint = animatedPrimary,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.roster_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.InkPrimary,
        )
        Text(
          text = stringResource(R.string.roster_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      BorderlessTonalTag(
        text = "${unlocked.size} UNLOCKED",
        accent = animatedPrimary,
        modifier = Modifier.padding(end = 8.dp),
      )
    }

    if (unlocked.isEmpty()) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "No unlocked characters available yet.",
          style = MaterialTheme.typography.bodyLarge,
          color = MobiusLightPalette.InkSecondary,
          textAlign = TextAlign.Center,
        )
      }
    } else {
      // Swipeable borderless hero slides
      HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = 24.dp),
        pageSpacing = 14.dp,
        beyondViewportPageCount = 1,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag("roster_grid"),
      ) { pageIndex ->
        val hero = unlocked[pageIndex]
        val heroTheme = remember(hero) { resolveCharacterVisualTheme(hero) }
        val isDeployed = hero.id in state.deployedCharacterIds
        val isFavorite = hero.id == state.profile.favoriteCharacterId
        val attrs = remember(
          hero.id,
          state.progressionConfigs,
          state.progressionStates,
          state.equippedItemByCharacter,
        ) {
          state.attributesFor(hero.id)
        }
        val equippedItem = state.equippedHeldItemFor(hero.id)
        val equippedAura = state.effectiveAuraFor(hero.id)
        val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction).absoluteValue
        val scale = (1f - pageOffset * 0.055f).coerceIn(0.92f, 1f)
        val alpha = (1f - pageOffset * 0.25f).coerceIn(0.72f, 1f)

        RosterHeroSlide(
          character = hero,
          theme = heroTheme,
          attributes = attrs,
          equippedItem = equippedItem,
          equippedAura = equippedAura,
          isDeployed = isDeployed,
          isFavorite = isFavorite,
          isActivePage = pageIndex == pagerState.currentPage,
          slideIndex = pageIndex + 1,
          totalSlides = unlocked.size,
          onOpenProgression = { onSelectCharacter(hero.id) },
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
              this.alpha = alpha
            }
            .testTag("roster_card_${hero.id}"),
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Borderless animated slide indicator + quick jump dots
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.Center,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("roster_page_indicators"),
        ) {
          unlocked.forEachIndexed { idx, hero ->
            val selected = idx == pagerState.currentPage
            val dotAccent = remember(hero) { resolveCharacterVisualTheme(hero).primaryAccent }
            val dotWidth by animateDpAsState(
              targetValue = if (selected) 26.dp else 8.dp,
              animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
              label = "roster_dot_$idx",
            )
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = ripple(bounded = false, radius = 20.dp),
                  onClick = {
                    coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                  },
                )
                .semantics { contentDescription = "Show ${hero.displayName}" }
                .testTag("roster_indicator_$idx"),
            ) {
              Box(
                modifier = Modifier
                  .width(dotWidth)
                  .height(8.dp)
                  .clip(CircleShape)
                  .background(
                    if (selected) dotAccent else MobiusLightPalette.InkMuted.copy(alpha = 0.28f),
                  ),
              )
            }
          }
        }

        Text(
          text = "${(pagerState.currentPage + 1).coerceAtMost(unlocked.size)} / ${unlocked.size} · ${stringResource(R.string.roster_swipe_hint)}",
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkMuted,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("roster_page_counter"),
        )

        if (lockedCount > 0) {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "$lockedCount locked character${if (lockedCount == 1) "" else "s"} excluded until unlocked through gameplay.",
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkMuted.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 8.dp)
              .testTag("roster_locked_notice"),
          )
        } else {
          Spacer(modifier = Modifier.height(8.dp))
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RosterHeroSlide(
  character: HeroCharacter,
  theme: CharacterVisualTheme,
  attributes: AttributeSnapshot?,
  equippedItem: HeldEquipmentItem?,
  equippedAura: EmeraldAuraSpec?,
  isDeployed: Boolean,
  isFavorite: Boolean,
  isActivePage: Boolean,
  slideIndex: Int,
  totalSlides: Int,
  onOpenProgression: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberScrollState()

  Box(
    modifier = modifier
      .clip(RoundedCornerShape(32.dp))
      .background(
        Brush.verticalGradient(
          0.0f to MobiusLightPalette.PureWhite.copy(alpha = 0.96f),
          0.42f to theme.softWash,
          0.86f to theme.secondaryWash,
          1.0f to MobiusLightPalette.PureWhite.copy(alpha = 0.95f),
        ),
      )
      .drawBehind { drawCharacterMotif(theme) }
      .clickable(onClick = onOpenProgression),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 520.dp)
        .align(Alignment.TopCenter)
        .verticalScroll(scrollState)
        .padding(horizontal = 22.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top identity row: Level + read-only team/favorite status tags
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "LV.${character.level}",
          style = MaterialTheme.typography.labelLarge,
          color = theme.primaryAccent,
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (isDeployed) {
            BorderlessTonalTag(
              text = "IN TEAM",
              accent = MobiusLightPalette.EmeraldGreen,
              icon = {
                Icon(
                  Icons.Filled.Groups,
                  contentDescription = null,
                  tint = MobiusLightPalette.EmeraldGreen,
                  modifier = Modifier.size(12.dp),
                )
              },
              modifier = Modifier.testTag("roster_badge_in_team_${character.id}"),
            )
          }
          if (isFavorite) {
            BorderlessTonalTag(
              text = "FAV",
              accent = MobiusLightPalette.WarmGold,
              icon = {
                Icon(
                  Icons.Filled.Favorite,
                  contentDescription = null,
                  tint = MobiusLightPalette.WarmGold,
                  modifier = Modifier.size(12.dp),
                )
              },
              modifier = Modifier.testTag("roster_badge_fav_${character.id}"),
            )
          }
          if (!isDeployed && !isFavorite) {
            Text(
              text = "$slideIndex / $totalSlides",
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.InkMuted,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // Subtle radiant halo behind existing pixel-art sprite (no box border)
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(164.dp)
          .background(
            Brush.radialGradient(
              listOf(
                theme.primaryAccent.copy(alpha = 0.22f),
                theme.secondaryAccent.copy(alpha = 0.10f),
                Color.Transparent,
              ),
            ),
            shape = CircleShape,
          ),
      ) {
        HeroAnimatedSprite(
          character = character,
          clipId = SonicPresentationRouter.rosterShowcaseClip(
            isActivePage = isActivePage,
            isDeployed = isDeployed,
            isFavorite = isFavorite,
          ),
          spriteSize = 112.dp,
          isRunning = false,
          showCodeLabel = false,
          useLightFoundation = true,
          equippedAura = equippedAura,
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = character.codeLabel,
        style = MaterialTheme.typography.labelMedium.copy(
          letterSpacing = 1.6.sp,
          fontWeight = FontWeight.Bold,
        ),
        color = theme.primaryAccent,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = character.displayName,
        style = MaterialTheme.typography.displaySmall,
        color = MobiusLightPalette.InkPrimary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = character.archetype.label,
        style = MaterialTheme.typography.titleSmall,
        color = MobiusLightPalette.InkSecondary,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(12.dp))

      // Quiet character metadata pills (borderless)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        BorderlessTonalTag(
          text = character.traversalTag.uppercase(),
          accent = theme.secondaryAccent,
        )
        BorderlessTonalTag(
          text = character.signatureTag,
          accent = theme.highlightAccent,
        )
        val preferredColor = character.affinity.preferredEssenceColor
        if (preferredColor != null) {
          BorderlessTonalTag(
            text = "${preferredColor.colorName.uppercase()} AFFINITY",
            accent = readableAccentOnWhite(preferredColor.accentColorHex),
          )
        }
        if (equippedItem != null) {
          val equippedEmeraldColor = equippedItem.emeraldColor
          val emeraldAccent = equippedEmeraldColor?.let { readableAccentOnWhite(it.accentColorHex) }
            ?: theme.primaryAccent
          BorderlessTonalTag(
            text = "HELD: ${equippedItem.name.uppercase()}",
            accent = emeraldAccent,
            icon = equippedEmeraldColor?.let { emeraldColor ->
              {
                PhysicalChaosEmeraldIcon(
                  color = emeraldColor,
                  showGlow = false,
                  modifier = Modifier.size(16.dp),
                )
              }
            },
          )
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      HorizontalDivider(
        color = theme.hairlineAccent,
        thickness = 1.dp,
        modifier = Modifier.padding(horizontal = 8.dp),
      )

      Spacer(modifier = Modifier.height(16.dp))

      // Defining attributes snapshot (clean borderless columns)
      if (attributes != null) {
        Text(
          text = "DEFINING PROFILE",
          style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
          color = MobiusLightPalette.InkMuted,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          DefiningAttribute.entries.forEach { defAttr ->
            val attrColor = readableAccentOnWhite(defAttr.colorHex)
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.weight(1f),
            ) {
              Text(
                text = "${attributes[defAttr]}",
                style = MaterialTheme.typography.headlineMedium,
                color = attrColor,
              )
              Text(
                text = defAttr.displayName.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MobiusLightPalette.InkSecondary,
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = "HP ${attributes.hp} · ATK ${attributes.atk} · SPC ${attributes.special} · DEF ${attributes.def} · CTR ${attributes.counter}",
          style = MaterialTheme.typography.labelMedium,
          color = MobiusLightPalette.InkSecondary,
          textAlign = TextAlign.Center,
        )
      }

      Spacer(modifier = Modifier.weight(1f, fill = true))
      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = theme.paletteSourceLabel,
        style = MaterialTheme.typography.bodySmall,
        color = MobiusLightPalette.InkMuted,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Button(
        onClick = onOpenProgression,
        shape = RoundedCornerShape(18.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = theme.primaryAccent,
          contentColor = MobiusLightPalette.PureWhite,
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("roster_open_progression_${character.id}"),
      ) {
        Text(
          text = stringResource(R.string.roster_open_progression),
          style = MaterialTheme.typography.labelLarge,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
          Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

/**
 * Shared borderless tonal pill used across Roster and Progression slides
 * to preserve crisp visual hierarchy without heavy outlines.
 */
@Composable
internal fun BorderlessTonalTag(
  text: String,
  accent: Color,
  modifier: Modifier = Modifier,
  icon: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(accent.copy(alpha = 0.11f))
      .padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (icon != null) icon()
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = accent,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
