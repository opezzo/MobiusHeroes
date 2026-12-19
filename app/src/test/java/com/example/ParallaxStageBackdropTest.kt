package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.placeholder.PlaceholderMobiusRepository
import com.example.ui.components.ParallaxStageBackdrop
import com.example.ui.components.computeForegroundRunwayOffsetPx
import com.example.ui.components.computeParallaxTileOffsets
import com.example.ui.state.MobiusViewModel
import com.example.ui.theme.MobiusHeroesTheme
import com.example.ui.theme.resolveEnvironmentAtmosphere
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/**
 * Phase 2D Batch 1 focused parallax resource and draw-phase rendering verification tests.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Pinned to API 36 for Robolectric 4.16.1 compatibility
class ParallaxStageBackdropTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  @Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
  fun `all three parallax JPEGs decode at exact 1376x768 without xxhdpi density inflation`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val density = context.resources.displayMetrics.density
    assertTrue("Expected xxhdpi test density >= 2.9f (got $density)", density >= 2.9f)

    val parallaxResources = listOf(
      "img_env_coast_parallax" to R.drawable.img_env_coast_parallax,
      "img_env_industrial_parallax" to R.drawable.img_env_industrial_parallax,
      "img_env_ruins_parallax" to R.drawable.img_env_ruins_parallax,
    )

    for ((name, resId) in parallaxResources) {
      assertTrue("Expected valid drawable resource ID for $name", resId != 0)
      // Default decodeResource uses inScaled = true; drawable-nodpi must keep exact 1376x768 pixels
      val decoded = BitmapFactory.decodeResource(context.resources, resId)
      assertNotNull("Expected $name to decode cleanly", decoded)
      assertEquals("Density inflation detected on width for $name", 1376, decoded.width)
      assertEquals("Density inflation detected on height for $name", 768, decoded.height)
    }
  }

  @Test
  fun `parallax tile offset math preserves 1_35x width, seamless alignment, and foreground scroll depth`() {
    val containerW = 1000f
    val start = computeParallaxTileOffsets(bgScroll = 0f, containerWidthPx = containerW)
    assertEquals(1350f, start.tileWidthPx, 0.01f)
    assertEquals(0f, start.tile0X, 0.01f)
    assertEquals(1350f, start.tile1X, 0.01f)
    assertEquals(2700f, start.tile2X, 0.01f)

    val mid = computeParallaxTileOffsets(bgScroll = 0.5f, containerWidthPx = containerW)
    assertEquals(-675f, mid.tile0X, 0.01f)
    assertEquals(675f, mid.tile1X, 0.01f)
    assertEquals(2025f, mid.tile2X, 0.01f)
    // Seamless adjacency between tile 0 -> tile 1 -> tile 2
    assertTrue(abs((mid.tile1X - mid.tile0X) - mid.tileWidthPx) <= 1f)
    assertTrue(abs((mid.tile2X - mid.tile1X) - mid.tileWidthPx) <= 1f)

    val wrap = computeParallaxTileOffsets(bgScroll = 1.0f, containerWidthPx = containerW)
    assertEquals(-1350f, wrap.tile0X, 0.01f)
    assertEquals(0f, wrap.tile1X, 0.01f)
    assertEquals(1350f, wrap.tile2X, 0.01f)

    // Foreground runway advances 2 cells per cycle
    assertEquals(0f, computeForegroundRunwayOffsetPx(fgScroll = 0f, cellSizePx = 28f), 0.01f)
    assertEquals(28f, computeForegroundRunwayOffsetPx(fgScroll = 0.5f, cellSizePx = 28f), 0.01f)
    assertEquals(56f, computeForegroundRunwayOffsetPx(fgScroll = 1.0f, cellSizePx = 28f), 0.01f)
  }

  @Test
  fun `ParallaxStageBackdrop scrolls in draw phase without recomposing host and supports environment switching`() {
    val environments = PlaceholderMobiusRepository().getEnvironments()
    assertTrue("Expected at least 3 environments in repository", environments.size >= 3)

    var selectedEnvIndex by mutableIntStateOf(0)
    var hostCompositionCount = 0

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MobiusHeroesTheme {
        val env = environments[selectedEnvIndex]
        val atmosphere = resolveEnvironmentAtmosphere(env)
        SideEffect { hostCompositionCount++ }
        ParallaxStageBackdrop(
          environment = env,
          useWhiteAtmosphere = true,
          atmosphere = atmosphere,
          modifier = Modifier.size(width = 360.dp, height = 640.dp),
        )
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    assertEquals(1, hostCompositionCount)
    composeTestRule.onNodeWithContentDescription("${environments[0].name} side-scrolling backdrop").assertIsDisplayed()

    // Advance 20 animation frames (320ms): continuous bgScroll/fgScroll must NOT trigger host recompositions
    repeat(20) {
      composeTestRule.mainClock.advanceTimeBy(16L)
    }
    assertEquals(
      "Continuous parallax scrolling must run in draw phase without triggering recompositions",
      1,
      hostCompositionCount,
    )

    // Switch through remaining environments (Ruins, Industrial, etc.) and verify each renders cleanly
    for (idx in 1 until environments.size) {
      composeTestRule.runOnIdle { selectedEnvIndex = idx }
      composeTestRule.mainClock.advanceTimeByFrame()
      composeTestRule.onNodeWithContentDescription("${environments[idx].name} side-scrolling backdrop").assertIsDisplayed()
    }
    assertEquals(environments.size, hostCompositionCount)
  }

  @Test
  fun `parallax tile translations maintain exact zero-pixel seams across odd widths and fractional scroll steps`() {
    val testWidths = listOf(411f, 720f, 1081f, 1179f, 1440f)
    for (w in testWidths) {
      for (step in 0..100) {
        val scroll = step / 100f
        val offsets = computeParallaxTileOffsets(bgScroll = scroll, containerWidthPx = w)
        assertEquals(
          "Zero seam gap required between tile 0 and tile 1 (w=$w, scroll=$scroll)",
          offsets.tileWidthPx,
          offsets.tile1X - offsets.tile0X,
          0.0f,
        )
        assertEquals(
          "Zero seam gap required between tile 1 and tile 2 (w=$w, scroll=$scroll)",
          offsets.tileWidthPx,
          offsets.tile2X - offsets.tile1X,
          0.0f,
        )
      }
    }
  }

  @Test
  fun `ParallaxStageBackdrop dark vignette mode scrolls in draw phase without host recomposition`() {
    val coast = PlaceholderMobiusRepository().getEnvironments().first()
    var hostCompositionCount = 0

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MobiusHeroesTheme {
        SideEffect { hostCompositionCount++ }
        ParallaxStageBackdrop(
          environment = coast,
          useWhiteAtmosphere = false,
          atmosphere = null,
          showFloatingRings = true,
          modifier = Modifier.size(width = 360.dp, height = 640.dp),
        )
      }
    }

    composeTestRule.mainClock.advanceTimeByFrame()
    assertEquals(1, hostCompositionCount)
    composeTestRule.onNodeWithContentDescription("${coast.name} side-scrolling backdrop").assertIsDisplayed()

    repeat(20) {
      composeTestRule.mainClock.advanceTimeBy(16L)
    }
    assertEquals(
      "Dark vignette parallax scrolling must run in draw phase without recomposing host",
      1,
      hostCompositionCount,
    )
  }

  @Test
  fun `MobiusViewModel environment selection updates active backdrop across all unlocked environments`() {
    val vm = MobiusViewModel()
    val unlocked = vm.uiState.value.environments.filter { it.isUnlocked }
    assertTrue("Expected at least 2 unlocked environments", unlocked.size >= 2)

    for (env in unlocked) {
      vm.selectTeamEnvironment(env.id)
      assertEquals(env.id, vm.uiState.value.selectedTeamEnvironment.id)
      assertEquals(env.backdropResId, vm.uiState.value.selectedTeamEnvironment.backdropResId)
    }
  }
}
