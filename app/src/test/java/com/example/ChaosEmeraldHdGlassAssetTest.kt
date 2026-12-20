package com.example

import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.EmeraldAuraSpec
import com.example.ui.animation.SpriteAtlasRepository
import com.example.ui.components.ChaosEmeraldGlassAtlas
import com.example.ui.components.EmeraldAuraOverlay
import com.example.ui.components.PhysicalChaosEmeraldIcon
import com.example.ui.theme.MobiusHeroesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChaosEmeraldHdGlassAssetTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `hd glass chaos emerald atlas decodes at 1792x256 with clean transparent borders and solid crystal centers`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = SpriteAtlasRepository()
    val loaded = repository.loadAtlasSync(context, ChaosEmeraldGlassAtlas.ATLAS_RESOURCE_NAME)

    assertNotNull("Expected HD glass Chaos Emerald atlas to decode cleanly", loaded)
    val imageBitmap = loaded!!.bitmap
    assertTrue("Atlas bitmap should satisfy ChaosEmeraldGlassAtlas validity", ChaosEmeraldGlassAtlas.isValidAtlasBitmap(imageBitmap))
    assertEquals(ChaosEmeraldGlassAtlas.ATLAS_WIDTH_PX, imageBitmap.width)
    assertEquals(ChaosEmeraldGlassAtlas.ATLAS_HEIGHT_PX, imageBitmap.height)

    val androidBitmap = imageBitmap.asAndroidBitmap()
    val seenOffsets = mutableSetOf<Int>()

    ChaosEmeraldColor.entries.forEach { color ->
      val offset = ChaosEmeraldGlassAtlas.cellOffsetFor(color)
      assertTrue("Duplicate cell offset for ${color.name}", seenOffsets.add(offset.x))
      assertEquals(0, offset.y)
      assertTrue(offset.x >= 0 && offset.x + ChaosEmeraldGlassAtlas.CELL_SIZE_PX <= androidBitmap.width)

      // All 4 corners of each 256x256 emerald cell must be fully transparent (zero black matte or neighbor slivers)
      val cornerCoords = listOf(
        offset.x + 2 to 2,
        offset.x + ChaosEmeraldGlassAtlas.CELL_SIZE_PX - 3 to 2,
        offset.x + 2 to ChaosEmeraldGlassAtlas.CELL_SIZE_PX - 3,
        offset.x + ChaosEmeraldGlassAtlas.CELL_SIZE_PX - 3 to ChaosEmeraldGlassAtlas.CELL_SIZE_PX - 3,
      )
      cornerCoords.forEach { (cx, cy) ->
        val cornerAlpha = AndroidColor.alpha(androidBitmap.getPixel(cx, cy))
        assertTrue(
          "Expected transparent corner ($cx,$cy) for ${color.name} emerald, got alpha=$cornerAlpha",
          cornerAlpha <= 8,
        )
      }

      // Center of each cut-glass gem must remain fully opaque (no hollow interior facets)
      val centerAlpha = AndroidColor.alpha(
        androidBitmap.getPixel(
          offset.x + ChaosEmeraldGlassAtlas.CELL_SIZE_PX / 2,
          ChaosEmeraldGlassAtlas.CELL_SIZE_PX / 2,
        ),
      )
      assertTrue(
        "Expected solid optical crystal center for ${color.name} emerald, got alpha=$centerAlpha",
        centerAlpha >= 220,
      )
    }
    assertEquals(7, seenOffsets.size)
  }

  @Test
  fun `hd glass emerald icons and orbiting aura compose cleanly for all 7 colors`() {
    composeTestRule.setContent {
      MobiusHeroesTheme {
        Row {
          ChaosEmeraldColor.entries.forEach { color ->
            PhysicalChaosEmeraldIcon(
              color = color,
              showGlow = true,
              showSheen = false,
              modifier = Modifier
                .size(40.dp)
                .testTag("hd_emerald_${color.name.lowercase()}"),
            )
          }
          EmeraldAuraOverlay(
            aura = EmeraldAuraSpec(
              emeraldColor = ChaosEmeraldColor.GREEN,
              primaryColorHex = ChaosEmeraldColor.GREEN.accentColorHex,
              secondaryColorHex = ChaosEmeraldColor.GREEN.auraSecondaryHex,
            ),
            spriteSize = 72.dp,
            characterId = "sonic",
            animate = false,
          )
        }
      }
    }

    ChaosEmeraldColor.entries.forEach { color ->
      composeTestRule.onNodeWithTag("hd_emerald_${color.name.lowercase()}").assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag("emerald_aura_sonic_green").assertIsDisplayed()
  }
}
