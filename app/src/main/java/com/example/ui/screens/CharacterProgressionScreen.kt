package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.jewelry.ChaosJewelryEngine
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.MoveSlot
import com.example.domain.progression.CharacterProgressionEngine
import com.example.domain.animation.SonicAnimationCatalog
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.state.MobiusUiState
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.theme.resolveCharacterVisualTheme
import kotlinx.coroutines.launch

/**
 * Logical horizontal slides for the borderless Character Progression experience.
 */
enum class ProgressionSlide(val labelResId: Int, val tagKey: String) {
  OVERVIEW(R.string.progression_slide_overview, "overview"),
  ATTRIBUTES(R.string.progression_slide_attributes, "attributes"),
  MOVES(R.string.progression_slide_moves, "moves"),
  REVIVAL(R.string.progression_slide_revival, "revival"),
}

/**
 * Borderless, horizontally swipeable Character Progression & Move Customization
 * screen in the Mobius Heroes White Foundation aesthetic.
 *
 * Uses a single outer [HorizontalPager] across Overview, Attributes, Moves, and
 * Revival with vertical scrolling strictly inside each slide to prevent
 * competing gesture traps. Character quick-switching and slide tabs remain
 * anchored above the pager.
 */
@Composable
fun CharacterProgressionScreen(
  state: MobiusUiState,
  onSelectCharacter: (String) -> Unit,
  onLevelUpCharacter: (String) -> Unit,
  onUpgradeMove: (String, MoveSlot) -> Unit,
  onSelectPassive: (String, MoveSlot, String) -> Unit,
  onToggleBattleLock: (Boolean) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  onSelectEssenceColor: (String, ChaosEmeraldColor) -> Unit = { _, _ -> },
  onEquipHeldItem: (String, String) -> Unit = { _, _ -> },
  onUnequipHeldItem: (String) -> Unit = {},
  onLevelUpChaosJewelry: (String) -> Unit = {},
) {
  BackHandler { onClose() }

  val activeHero = state.selectedProgressionCharacterId?.let { state.characterById(it) }
    ?: state.unlockedCharacters.first()
  val config = state.progressionConfigFor(activeHero.id)
  val progState = state.progressionStateFor(activeHero.id)
  val heroTheme = remember(activeHero) { resolveCharacterVisualTheme(activeHero) }
  val materialsById = remember(state.upgradeMaterials) {
    state.upgradeMaterials.associateBy { it.id }
  }

  val animatedPrimary by animateColorAsState(
    targetValue = heroTheme.primaryAccent,
    animationSpec = tween(durationMillis = 300),
    label = "progression_primary_accent",
  )
  val animatedSecondary by animateColorAsState(
    targetValue = heroTheme.secondaryAccent,
    animationSpec = tween(durationMillis = 300),
    label = "progression_secondary_accent",
  )

  val pagerState = rememberPagerState(
    initialPage = 0,
    pageCount = { ProgressionSlide.entries.size },
  )
  val coroutineScope = rememberCoroutineScope()

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          0.0f to MobiusLightPalette.PureWhite,
          0.28f to lerp(MobiusLightPalette.PureWhite, animatedPrimary, 0.08f),
          0.74f to lerp(MobiusLightPalette.PearlSurface, animatedSecondary, 0.055f),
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
        modifier = Modifier.testTag("progression_back_button"),
      ) {
        Icon(
          Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back",
          tint = animatedPrimary,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.progression_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MobiusLightPalette.InkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = stringResource(R.string.progression_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MobiusLightPalette.InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      // Borderless tonal battle-lock toggle (48.dp touch target)
      Row(
        modifier = Modifier
          .height(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(
            if (state.isInBattle) MobiusLightPalette.EnergeticRed.copy(alpha = 0.12f)
            else MobiusLightPalette.EmeraldGreen.copy(alpha = 0.12f),
          )
          .clickable { onToggleBattleLock(!state.isInBattle) }
          .padding(horizontal = 12.dp)
          .testTag("progression_battle_lock_toggle"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          if (state.isInBattle) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
          contentDescription = "Toggle battle passive lock preview",
          tint = if (state.isInBattle) MobiusLightPalette.EnergeticRed else MobiusLightPalette.EmeraldGreen,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = if (state.isInBattle) "IN BATTLE" else "FREE EDIT",
          style = MaterialTheme.typography.labelSmall,
          color = if (state.isInBattle) MobiusLightPalette.EnergeticRed else MobiusLightPalette.EmeraldGreen,
        )
      }
      Spacer(modifier = Modifier.width(4.dp))
    }

    // Character Quick-Switch Strip (borderless tonal pills, anchored above pager)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 2.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      state.unlockedCharacters.forEach { hero ->
        val selected = hero.id == activeHero.id
        val chipTheme = remember(hero) { resolveCharacterVisualTheme(hero) }
        Row(
          modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
              if (selected) chipTheme.primaryAccent.copy(alpha = 0.14f)
              else Color.Transparent,
            )
            .clickable { onSelectCharacter(hero.id) }
            .padding(horizontal = 10.dp)
            .testTag("progression_hero_${hero.id}"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          HeroAnimatedSprite(
            character = hero,
            clipId = if (selected) SonicAnimationCatalog.CLIP_COMBAT_READY else SonicAnimationCatalog.CLIP_IDLE,
            spriteSize = 26.dp,
            isRunning = false,
            useLightFoundation = true,
            equippedAura = state.effectiveAuraFor(hero.id),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${hero.codeLabel} · Lv.${hero.level}",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) chipTheme.primaryAccent else MobiusLightPalette.InkSecondary,
          )
        }
      }
    }

    // Clean Borderless Slide Selector Tabs (mirroring & controlling HorizontalPager)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 4.dp)
        .testTag("progression_slide_tabs"),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      ProgressionSlide.entries.forEachIndexed { idx, slide ->
        val selected = pagerState.currentPage == idx
        val indicatorWidth by animateDpAsState(
          targetValue = if (selected) 24.dp else 0.dp,
          animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
          label = "slide_tab_bar_$idx",
        )
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable {
              coroutineScope.launch { pagerState.animateScrollToPage(idx) }
            }
            .testTag("progression_tab_${slide.tagKey}"),
        ) {
          Text(
            text = stringResource(slide.labelResId).uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) animatedPrimary else MobiusLightPalette.InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Box(
            modifier = Modifier
              .width(indicatorWidth)
              .height(3.dp)
              .clip(CircleShape)
              .background(if (selected) animatedPrimary else Color.Transparent),
          )
        }
      }
    }

    if (config != null && progState != null) {
      val equippedItemId = state.equippedItemByCharacter[activeHero.id]
      val equippedJewelry = state.equippedJewelryFor(activeHero.id)
      val jewelryBonuses = state.resolvedJewelryBonusesFor(activeHero.id)
      val attrs = remember(config, progState.level, equippedItemId, equippedJewelry) {
        state.attributesFor(activeHero.id)
          ?: CharacterProgressionEngine.computeAttributes(config, progState.level)
      }
      val postBattleSecs = remember(config, attrs.fortitude, jewelryBonuses) {
        val baseSecs = CharacterProgressionEngine.computePostBattleReviveSeconds(config.revivalConfig, attrs.fortitude)
        ChaosJewelryEngine.applyPostBattleRevivalSpeedBonus(baseSecs, jewelryBonuses)
      }

      // Main Horizontal Swipeable Slides Container
      HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag("progression_pager"),
      ) { pageIndex ->
        when (ProgressionSlide.entries[pageIndex]) {
          ProgressionSlide.OVERVIEW -> ProgressionOverviewSlide(
            hero = activeHero,
            config = config,
            progState = progState,
            state = state,
            theme = heroTheme,
            onLevelUp = { onLevelUpCharacter(activeHero.id) },
            onSelectEssenceColor = { color -> onSelectEssenceColor(activeHero.id, color) },
            onEquipHeldItem = { itemId -> onEquipHeldItem(activeHero.id, itemId) },
            onUnequipHeldItem = { onUnequipHeldItem(activeHero.id) },
            onLevelUpChaosJewelry = onLevelUpChaosJewelry,
          )

          ProgressionSlide.ATTRIBUTES -> ProgressionAttributesSlide(
            hero = activeHero,
            attributes = attrs,
            theme = heroTheme,
          )

          ProgressionSlide.MOVES -> ProgressionMovesSlide(
            hero = activeHero,
            config = config,
            progState = progState,
            attributes = attrs,
            state = state,
            materialsById = materialsById,
            theme = heroTheme,
            onUpgradeMove = { slot -> onUpgradeMove(activeHero.id, slot) },
            onSelectPassive = { slot, passiveId ->
              onSelectPassive(activeHero.id, slot, passiveId)
            },
          )

          ProgressionSlide.REVIVAL -> ProgressionRevivalSlide(
            hero = activeHero,
            progState = progState,
            fortitude = attrs.fortitude,
            postBattleSeconds = postBattleSecs,
            theme = heroTheme,
          )
        }
      }

      // Subtle bottom page dots indicator
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 4.dp)
          .testTag("progression_page_indicators"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ProgressionSlide.entries.forEachIndexed { idx, slide ->
          val selected = pagerState.currentPage == idx
          val dotWidth by animateDpAsState(
            targetValue = if (selected) 22.dp else 7.dp,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
            label = "prog_dot_$idx",
          )
          val slideLabel = stringResource(slide.labelResId)
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 18.dp),
                onClick = { coroutineScope.launch { pagerState.animateScrollToPage(idx) } },
              )
              .semantics { contentDescription = "Go to $slideLabel slide" }
              .testTag("progression_dot_${slide.tagKey}"),
          ) {
            Box(
              modifier = Modifier
                .width(dotWidth)
                .height(7.dp)
                .clip(CircleShape)
                .background(
                  if (selected) animatedPrimary
                  else MobiusLightPalette.InkMuted.copy(alpha = 0.25f),
                ),
            )
          }
        }
      }
    }
  }
}
