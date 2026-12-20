package com.example.ui.gameplay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.animation.ProductionAssetRegistry
import com.example.domain.animation.SonicAnimationCatalog
import com.example.domain.animation.WorldObjectSpriteSpec
import com.example.domain.model.EmeraldAuraSpec
import com.example.domain.model.EnvironmentBackdrop
import com.example.domain.model.HeroCharacter
import com.example.domain.simulation.BossCombatPhase
import com.example.domain.simulation.CollidableSurfaceKind
import com.example.domain.simulation.FallingRockPhase
import com.example.domain.simulation.LaunchDeviceKind
import com.example.domain.simulation.LinearSlopeSurfaceResolver
import com.example.domain.simulation.PlayableStageRuntime
import com.example.domain.simulation.SimulationCamera
import com.example.domain.simulation.SquadCharacterIds
import com.example.domain.simulation.StageLifecycleState
import com.example.domain.simulation.TerrainCollisionWorld
import com.example.ui.animation.AndroidDrawableAtlasSource
import com.example.ui.animation.LoadedSpriteAtlas
import com.example.ui.animation.rememberSpriteAtlas
import com.example.ui.components.HeroAnimatedSprite
import com.example.ui.components.computeParallaxTileTranslationX
import com.example.ui.components.computeParallaxTileWidthPx
import com.example.ui.theme.EnvironmentAtmosphere
import com.example.ui.theme.MobiusGoldRing
import com.example.ui.theme.MobiusLightPalette
import com.example.ui.vfx.GlassPngAssetBank
import com.example.ui.vfx.drawRimTintedGlassPng
import com.example.ui.vfx.rememberGlassPngAssetBank
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private const val VERTICAL_BASELINE_RATIO = 0.72f
private const val CHARACTER_WORLD_HEIGHT = 64f
private val SlopeResolver = LinearSlopeSurfaceResolver()

/**
 * Calibrates apparent sprite size across padded Sonic Wave 1 cells (`320x368`, ~80% opaque fill),
 * tight-cropped Sonic Phase 4D gameplay frames (`sonic_gameplay_a/b`), Knuckles, and Tails so
 * canonical squad proportions stay consistent with zero height pop during clip transitions.
 */
internal fun computeCharacterSpriteScale(characterId: String, clipId: String): Float = when (characterId) {
  SquadCharacterIds.SONIC -> if (clipId in SonicAnimationCatalog.WAVE1_PACKED_CLIP_IDS) 1.12f else 0.90f
  SquadCharacterIds.KNUCKLES -> 0.86f
  SquadCharacterIds.TAILS -> 0.78f
  else -> 1.0f
}

/**
 * Production gameplay world renderer synchronized strictly with [PlayableStageRuntime]
 * and its authoritative [SimulationCamera].
 *
 * - Multi-layer parallax driven strictly by `camera.position.x` and [ProductionAssetRegistry]
 *   layer specs (seamless 3-tile mirrored continuity, zero independent scroll clock).
 * - Renders Frontier Coast pixel-art objects, terrain tiles, bridges, platforms, collectibles,
 *   hazards, enemies, and Coastal Scout Mech boss from cached lossless PNG atlases using
 *   `FilterQuality.None` nearest-neighbor slicing through the shared [rememberSpriteAtlas] cache.
 * - Renders Sonic, Tails, and Knuckles via the existing [HeroAnimatedSprite] pipeline.
 * - Honestly shows a fallback badge ONLY if a required production atlas is missing or failed to load.
 */
@Composable
fun GameplayWorldRenderer(
  runtime: PlayableStageRuntime,
  characters: List<GameplayCharacterPresentationState>,
  heroCatalogById: Map<String, HeroCharacter>,
  environment: EnvironmentBackdrop,
  atmosphere: EnvironmentAtmosphere,
  vfxBursts: List<GameplayVfxBurst>,
  onViewportChanged: (widthPx: Float, heightPx: Float) -> Unit,
  modifier: Modifier = Modifier,
  recentDeviceActivationSeconds: Map<String, Double> = emptyMap(),
  recentEnemyHitSeconds: Map<String, Double> = emptyMap(),
  recentBossHitSeconds: Double? = null,
  equippedAurasByCharacterId: Map<String, EmeraldAuraSpec> = emptyMap(),
) {
  val context = LocalContext.current
  val stage = runtime.combat.stage
  val terrainSim = stage.terrainSim
  val authoritativeCamera = terrainSim.foundation.camera
  val baselineGroundY = remember(runtime.levelRuntime.levelId) { terrainSim.squad.initialGroundY }
  val camera = authoritativeCamera.copy(position = authoritativeCamera.position.copy(y = baselineGroundY))
  val density = LocalDensity.current

  // Reuse the existing cached SpriteAtlasRepository & GlassPngAssetBank — zero repeated decoding
  val objectsAtlas = rememberSpriteAtlas(ProductionAssetRegistry.ATLAS_FC_OBJECTS_V1)
  val enemiesBossAtlas = rememberSpriteAtlas(ProductionAssetRegistry.ATLAS_FC_ENEMIES_BOSS_V1)
  val extrasAtlas = rememberSpriteAtlas(ProductionAssetRegistry.ATLAS_FC_EXTRAS_V1)
  val glassAssetBank = rememberGlassPngAssetBank()

  val allParallaxLayers = remember(environment.id) {
    ProductionAssetRegistry.parallaxLayersFor(environment.id).filter { it.isProductionReady }
  }
  val backgroundParallaxLayers = remember(allParallaxLayers) {
    allParallaxLayers.filter { it.depthOrder < 0 }
  }
  val foregroundParallaxLayers = remember(allParallaxLayers) {
    allParallaxLayers.filter { it.depthOrder > 0 }
  }
  val skyBrush = remember(environment.id, atmosphere.primaryAccent) {
    Brush.verticalGradient(
      0f to atmosphere.primaryAccent.copy(alpha = 0.35f),
      0.55f to MobiusLightPalette.PearlSurface,
      1f to atmosphere.runwayCheckerLight.copy(alpha = 0.65f),
    )
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .clipToBounds()
      .background(skyBrush)
      .testTag("gameplay_world_canvas"),
  ) {
    val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
    val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

    LaunchedEffect(widthPx, heightPx) {
      onViewportChanged(widthPx, heightPx)
    }

    // 1. Authoritative camera-driven multi-layer seamless parallax backdrop
    val tileWidthPx = computeParallaxTileWidthPx(widthPx)
    val tileWidthDp = with(density) { tileWidthPx.toDp() }

    if (backgroundParallaxLayers.isNotEmpty()) {
      backgroundParallaxLayers.forEach { layer ->
        val resId = remember(layer.drawableResourceName, context) {
          AndroidDrawableAtlasSource.resolveDrawableResId(context, layer.drawableResourceName)
        }
        val effectiveResId = if (resId != 0) resId else environment.backdropResId
        val painter = painterResource(id = effectiveResId)
        val layerScroll = ((camera.position.x * layer.scrollFactorX) / tileWidthPx.toFloat())
          .let { raw -> val m = raw % 1f; if (m < 0f) m + 1f else m }

        // Render 3 contiguous tiles (normal, optional mirrored, normal) strictly translated from camera.position.x
        for (tileIndex in 0..2) {
          Image(
            painter = painter,
            contentDescription = if (tileIndex == 0 && layer.depthOrder == backgroundParallaxLayers.first().depthOrder) {
              "${environment.name} parallax backdrop (${layer.layerId})"
            } else {
              null
            },
            contentScale = ContentScale.Crop,
            alpha = layer.opacity,
            modifier = Modifier
              .fillMaxHeight()
              .requiredWidth(tileWidthDp)
              .graphicsLayer {
                translationX = computeParallaxTileTranslationX(tileIndex, layerScroll, tileWidthPx)
                scaleX = if (layer.mirrorAlternateTiles && tileIndex == 1) -1f else 1f
              },
          )
        }
      }
    } else {
      // Safe fallback to environment's single backdrop if no parallax layers registered
      val fallbackPainter = painterResource(id = environment.backdropResId)
      val scroll = ((camera.position.x * 0.25f) / tileWidthPx.toFloat())
        .let { raw -> val m = raw % 1f; if (m < 0f) m + 1f else m }
      for (tileIndex in 0..2) {
        Image(
          painter = fallbackPainter,
          contentDescription = if (tileIndex == 0) "${environment.name} backdrop" else null,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxHeight()
            .requiredWidth(tileWidthDp)
            .graphicsLayer {
              translationX = computeParallaxTileTranslationX(tileIndex, scroll, tileWidthPx)
              scaleX = if (tileIndex == 1) -1f else 1f
            },
        )
      }
    }

    // Subtle sunlit top atmospheric wash keeping HUD ultra-legible while showcasing vibrant coast art
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.26f),
            0.22f to Color.Transparent,
            0.88f to Color.Transparent,
            1f to Color(0xFF0A2A4A).copy(alpha = 0.16f),
          ),
        ),
    )

    // 2. Terrain tiles, slopes, bridges, platforms, props, collectibles, hazards, enemies, boss & VFX
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cw = size.width
      val ch = size.height
      val visMinX = camera.position.x - (cw * 0.65f) / camera.effectivePixelsPerWorldUnit
      val visMaxX = camera.position.x + (cw * 0.65f) / camera.effectivePixelsPerWorldUnit

      drawTerrainAndSlopes(terrainSim.terrainWorld, objectsAtlas, extrasAtlas, camera, visMinX, visMaxX, cw, ch, atmosphere, runtime.simulatedSeconds)
      drawBossArenaBoundaries(runtime, camera, visMinX, visMaxX, cw, ch)
      drawExtendedWorldObjects(runtime, objectsAtlas, extrasAtlas, camera, visMinX, visMaxX, cw, ch)
      drawInteractiveObjects(runtime, objectsAtlas, camera, visMinX, visMaxX, cw, ch, recentDeviceActivationSeconds)
      drawCollectiblesAndScatteredRings(runtime, objectsAtlas, camera, visMinX, visMaxX, cw, ch)
      drawEnemiesAndProjectiles(runtime, enemiesBossAtlas, extrasAtlas, camera, visMinX, visMaxX, cw, ch, recentEnemyHitSeconds)
      drawActiveBoss(runtime, enemiesBossAtlas, extrasAtlas, camera, cw, ch, recentBossHitSeconds)
      drawVfxBursts(vfxBursts, glassAssetBank, camera, cw, ch)
    }

    // 3. Deployed 3-character squad via existing HeroAnimatedSprite nearest-neighbor pipeline
    val isStageActive = runtime.lifecycleState == StageLifecycleState.RUNNING ||
      runtime.lifecycleState == StageLifecycleState.BOSS_ENCOUNTER
    val baseSpriteDp = with(density) {
      GameplayCameraMapper.worldUnitsToPx(camera, CHARACTER_WORLD_HEIGHT * 1.24f)
        .coerceIn(56f, 114f)
        .toDp()
    }

    // Render back-to-front (slot 2 -> slot 1 -> slot 0 so Sonic leads cleanly in front)
    characters.sortedByDescending { it.slotIndex }.forEach { charState ->
      val hero = heroCatalogById[charState.characterId] ?: return@forEach
      val charScale = computeCharacterSpriteScale(charState.characterId, charState.clipId)
      val charSpriteDp = baseSpriteDp * charScale
      val charSpritePx = with(density) { charSpriteDp.toPx() }
      val footAnchorRatio = if (charState.characterId == SquadCharacterIds.SONIC &&
        charState.clipId in SonicAnimationCatalog.WAVE1_PACKED_CLIP_IDS
      ) {
        0.88f
      } else {
        0.96f
      }
      val sx = GameplayCameraMapper.worldToScreenX(camera, charState.worldX, widthPx)
      val sy = GameplayCameraMapper.worldToScreenY(camera, charState.worldY, heightPx, VERTICAL_BASELINE_RATIO)

      val blinkAlpha = when {
        !charState.isAlive -> 0.35f
        charState.isInvulnerable -> if (((runtime.simulatedSeconds * 14.0).toInt() % 2) == 0) 0.55f else 0.98f
        else -> 1f
      }

      Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
          .offset {
            IntOffset(
              x = (sx - charSpritePx * 0.5f).roundToInt(),
              y = (sy - charSpritePx * footAnchorRatio).roundToInt(),
            )
          }
          .alpha(blinkAlpha)
          .testTag("gameplay_character_${charState.characterId}"),
      ) {
        HeroAnimatedSprite(
          character = hero,
          clipId = charState.clipId,
          spriteSize = charSpriteDp,
          environment = environment,
          isRunning = isStageActive && charState.isAlive,
          phaseOffset = charState.slotIndex * 0.31f,
          useLightFoundation = true,
          elevationNormalized = charState.elevationNormalized,
          vfxOverride = charState.vfxMotif,
          equippedAura = equippedAurasByCharacterId[charState.characterId],
          freezeAnimation = runtime.lifecycleState == StageLifecycleState.PAUSED,
        )
        // Honest fallback marker ONLY when a character lacks a packed production clip
        if (!charState.isUsingPackedAtlas) {
          Text(
            text = "TEMP",
            fontSize = 7.sp,
            fontWeight = FontWeight.Bold,
            color = MobiusLightPalette.InkSecondary,
            modifier = Modifier
              .align(Alignment.TopCenter)
              .background(MobiusLightPalette.PureWhite.copy(alpha = 0.80f), RoundedCornerShape(4.dp))
              .padding(horizontal = 3.dp, vertical = 1.dp),
          )
        }
      }
    }

    // 4. Authoritative camera-driven foreground parallax framing (e.g., Frontier Coast band_fg_palms)
    // Drawn with a transparent central band so characters, collectibles, hazards, and cues stay unobstructed.
    foregroundParallaxLayers.forEach { layer ->
      val resId = remember(layer.drawableResourceName, context) {
        AndroidDrawableAtlasSource.resolveDrawableResId(context, layer.drawableResourceName)
      }
      if (resId == 0) return@forEach
      val fgPainter = painterResource(id = resId)
      val fgScroll = ((camera.position.x * layer.scrollFactorX) / tileWidthPx.toFloat())
        .let { raw -> val m = raw % 1f; if (m < 0f) m + 1f else m }

      for (tileIndex in 0..2) {
        Image(
          painter = fgPainter,
          contentDescription = null,
          contentScale = ContentScale.FillBounds,
          alpha = layer.opacity,
          modifier = Modifier
            .fillMaxHeight()
            .requiredWidth(tileWidthDp)
            .graphicsLayer {
              translationX = computeParallaxTileTranslationX(tileIndex, fgScroll, tileWidthPx)
              scaleX = if (layer.mirrorAlternateTiles && tileIndex == 1) -1f else 1f
            }
            .testTag(if (tileIndex == 0) "gameplay_fg_parallax_${layer.layerId}" else "gameplay_fg_parallax_${layer.layerId}_$tileIndex"),
        )
      }
    }

    // Show fallback disclosure ONLY if a production world/enemy/extras atlas actually failed to load
    val missingAtlas = objectsAtlas == null || enemiesBossAtlas == null || extrasAtlas == null
    if (missingAtlas && (runtime.combat.activeEnemies.isNotEmpty() || runtime.combat.activeBoss != null)) {
      Text(
        text = "ASSET FALLBACK",
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
        color = MobiusLightPalette.InkSecondary,
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(start = 12.dp, bottom = 74.dp)
          .background(MobiusLightPalette.PureWhite.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
          .padding(horizontal = 6.dp, vertical = 2.dp)
          .testTag("gameplay_asset_fallback_badge"),
      )
    }
  }
}

private fun DrawScope.drawAtlasSprite(
  atlas: LoadedSpriteAtlas?,
  spec: WorldObjectSpriteSpec?,
  dstLeft: Float,
  dstTop: Float,
  dstWidth: Float,
  dstHeight: Float,
  elapsedSeconds: Double = 0.0,
  alpha: Float = 1f,
): Boolean {
  if (atlas == null || spec == null || !spec.isProductionReady) return false
  val frame = spec.frameAt(elapsedSeconds) ?: return false
  if (frame.x < 0 || frame.y < 0 || frame.x + frame.width > atlas.width || frame.y + frame.height > atlas.height) {
    return false
  }
  val drawW = dstWidth.roundToInt().coerceAtLeast(1)
  val drawH = dstHeight.roundToInt().coerceAtLeast(1)
  val drawX = dstLeft.roundToInt()
  val drawY = dstTop.roundToInt()

  if (spec.flipHorizontal) {
    val cx = drawX + drawW * 0.5f
    val cy = drawY + drawH * 0.5f
    withTransform({
      scale(scaleX = -1f, scaleY = 1f, pivot = Offset(cx, cy))
    }) {
      drawImage(
        image = atlas.bitmap,
        srcOffset = IntOffset(frame.x, frame.y),
        srcSize = IntSize(frame.width, frame.height),
        dstOffset = IntOffset(drawX, drawY),
        dstSize = IntSize(drawW, drawH),
        alpha = alpha,
        filterQuality = FilterQuality.None,
      )
    }
  } else {
    drawImage(
      image = atlas.bitmap,
      srcOffset = IntOffset(frame.x, frame.y),
      srcSize = IntSize(frame.width, frame.height),
      dstOffset = IntOffset(drawX, drawY),
      dstSize = IntSize(drawW, drawH),
      alpha = alpha,
      filterQuality = FilterQuality.None,
    )
  }
  return true
}

private fun DrawScope.drawTerrainAndSlopes(
  terrainWorld: TerrainCollisionWorld,
  objectsAtlas: LoadedSpriteAtlas?,
  extrasAtlas: LoadedSpriteAtlas?,
  camera: SimulationCamera,
  visMinX: Float,
  visMaxX: Float,
  canvasWidth: Float,
  canvasHeight: Float,
  atmosphere: EnvironmentAtmosphere,
  simulatedSeconds: Double,
) {
  val groundSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_GROUND_TILE)
  val bridgeSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_BRIDGE_PLANK)
  val platformSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_PLATFORM_LEDGE)
  val slopeAscSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_SLOPE_ASC)
  val slopeDescSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_SLOPE_DESC)
  val cliffLeftSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_CLIFF_LEFT)
  val cliffRightSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_CLIFF_RIGHT)
  val waterSurfaceSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_WATER_SURFACE)
  val waterDeepSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_WATER_DEEP)

  // Production pixel-art coastal water across gaps beneath terrain baseline (vector fallback if missing)
  for (gap in terrainWorld.gaps) {
    if (gap.endX < visMinX || gap.startX > visMaxX) continue
    val gx0 = GameplayCameraMapper.worldToScreenX(camera, gap.startX, canvasWidth)
    val gx1 = GameplayCameraMapper.worldToScreenX(camera, gap.endX, canvasWidth)
    val gapW = (gx1 - gx0).coerceAtLeast(2f)
    val baseTop = GameplayCameraMapper.worldToScreenY(camera, 0f, canvasHeight, VERTICAL_BASELINE_RATIO)
    val waveShift = (sin(simulatedSeconds * 3.0) * 2.5).toFloat()
    val waterTop = baseTop + 22f + waveShift
    val waterH = (canvasHeight - waterTop).coerceAtLeast(36f)

    if (extrasAtlas != null && waterSurfaceSpec != null && waterDeepSpec != null) {
      val surfFrame = waterSurfaceSpec.frames[0]
      val deepFrame = waterDeepSpec.frames[0]
      val tileW = GameplayCameraMapper.worldUnitsToPx(camera, 108f).coerceAtLeast(72f)
      val surfH = tileW * (surfFrame.height.toFloat() / surfFrame.width.toFloat())
      val deepH = tileW * (deepFrame.height.toFloat() / deepFrame.width.toFloat())
      val driftPx = ((simulatedSeconds * 24.0) % tileW.toDouble()).toFloat()

      val waterClip = Path().apply {
        addRect(androidx.compose.ui.geometry.Rect(gx0, waterTop - 16f, gx1, canvasHeight + 4f))
      }
      clipPath(waterClip) {
        // Fill deep water rows first so no empty band ever appears below surface waves
        var wy = waterTop + surfH * 0.72f
        while (wy < canvasHeight + 4f) {
          var wx = gx0 - driftPx
          while (wx < gx1) {
            drawImage(
              image = extrasAtlas.bitmap,
              srcOffset = IntOffset(deepFrame.x, deepFrame.y),
              srcSize = IntSize(deepFrame.width, deepFrame.height),
              dstOffset = IntOffset(wx.roundToInt(), wy.roundToInt()),
              dstSize = IntSize(tileW.roundToInt().coerceAtLeast(1) + 1, deepH.roundToInt().coerceAtLeast(1) + 1),
              filterQuality = FilterQuality.None,
            )
            wx += tileW
          }
          wy += deepH
        }
        // Tiled animated white-capped turquoise coastal waves on top
        var sx = gx0 - driftPx
        while (sx < gx1) {
          drawImage(
            image = extrasAtlas.bitmap,
            srcOffset = IntOffset(surfFrame.x, surfFrame.y),
            srcSize = IntSize(surfFrame.width, surfFrame.height),
            dstOffset = IntOffset(sx.roundToInt(), (waterTop - surfH * 0.25f).roundToInt()),
            dstSize = IntSize(tileW.roundToInt().coerceAtLeast(1) + 1, surfH.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.None,
          )
          sx += tileW
        }
      }
    } else {
      // Explicit vector fallback if fc_world_extras_atlas_v1 is unavailable
      drawRect(
        brush = Brush.verticalGradient(
          0f to Color(0xFF29B6F6).copy(alpha = 0.86f),
          0.35f to Color(0xFF0288D1).copy(alpha = 0.90f),
          1f to Color(0xFF01579B).copy(alpha = 0.96f),
          startY = waterTop,
          endY = waterTop + waterH,
        ),
        topLeft = Offset(gx0, waterTop),
        size = Size(gapW, waterH),
      )
      var fx = gx0
      val crestStep = 28f
      var crestIdx = 0
      while (fx < gx1) {
        val segEnd = (fx + crestStep).coerceAtMost(gx1)
        val yOff = (sin(simulatedSeconds * 4.2 + crestIdx * 0.9) * 2.0).toFloat()
        drawLine(
          color = Color.White.copy(alpha = 0.85f),
          start = Offset(fx, waterTop + 2f + yOff),
          end = Offset(segEnd, waterTop + 2f - yOff * 0.5f),
          strokeWidth = 3.5f,
        )
        fx += crestStep
        crestIdx++
      }
    }
  }

  // Flat ground, one-way platforms, and coastal rope bridges
  for (surface in terrainWorld.surfaces) {
    if (surface.endX < visMinX || surface.startX > visMaxX) continue
    val sx0 = GameplayCameraMapper.worldToScreenX(camera, surface.startX, canvasWidth)
    val sx1 = GameplayCameraMapper.worldToScreenX(camera, surface.endX, canvasWidth)
    val sy = GameplayCameraMapper.worldToScreenY(camera, surface.surfaceY, canvasHeight, VERTICAL_BASELINE_RATIO)
    val width = (sx1 - sx0).coerceAtLeast(2f)

    when (surface.kind) {
      CollidableSurfaceKind.GROUND -> {
        val fillH = (canvasHeight - sy + 12f).coerceAtLeast(48f)
        // Base deep checkered earth underneath tiles so deep viewports never show empty void
        drawRect(
          color = Color(0xFF5D3A1A),
          topLeft = Offset(sx0, sy + 12f),
          size = Size(width, fillH),
        )
        if (objectsAtlas != null && groundSpec != null) {
          val tileW = GameplayCameraMapper.worldUnitsToPx(camera, 88f).coerceAtLeast(64f)
          val tileH = tileW * (225f / 256f)
          var tx = sx0
          while (tx < sx1) {
            val drawW = (sx1 - tx).coerceAtMost(tileW)
            // Crop source horizontally proportionally for clean right-edge termination
            val srcFrac = (drawW / tileW).coerceIn(0.01f, 1f)
            val f = groundSpec.frames[0]
            val srcW = (f.width * srcFrac).roundToInt().coerceAtLeast(1)
            drawImage(
              image = objectsAtlas.bitmap,
              srcOffset = IntOffset(f.x, f.y),
              srcSize = IntSize(srcW, f.height),
              dstOffset = IntOffset(tx.roundToInt(), (sy - 10f).roundToInt()),
              dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), tileH.roundToInt().coerceAtLeast(1)),
              filterQuality = FilterQuality.None,
            )
            tx += tileW
          }
          // Fill lower earth rows cleanly with checkerboard pattern matching ground_tile
          val belowY = sy - 10f + tileH
          if (belowY < canvasHeight) {
            val cell = (tileW / 4f).coerceAtLeast(16f)
            var cy = belowY
            var rIdx = 0
            while (cy < canvasHeight) {
              var cx = sx0
              var cIdx = 0
              while (cx < sx1) {
                val cw = (sx1 - cx).coerceAtMost(cell)
                drawRect(
                  color = if ((rIdx + cIdx) % 2 == 0) Color(0xFF9C662C) else Color(0xFF6B3E17),
                  topLeft = Offset(cx, cy),
                  size = Size(cw + 0.5f, cell + 0.5f),
                )
                cx += cell; cIdx++
              }
              cy += cell; rIdx++
            }
          }
          // Stamp weathered sandstone pixel-art cliff edge caps where ground borders a coastal water gap
          val hasLeftGap = terrainWorld.gaps.any { kotlin.math.abs(it.endX - surface.startX) < 12f }
          val hasRightGap = terrainWorld.gaps.any { kotlin.math.abs(it.startX - surface.endX) < 12f }
          if (hasLeftGap && extrasAtlas != null && cliffLeftSpec != null) {
            val f = cliffLeftSpec.frames[0]
            val capW = tileW.coerceAtMost(width)
            val capH = capW * (f.height.toFloat() / f.width.toFloat())
            drawImage(
              image = extrasAtlas.bitmap,
              srcOffset = IntOffset(f.x, f.y),
              srcSize = IntSize(f.width, f.height),
              dstOffset = IntOffset((sx0 - capW * 0.08f).roundToInt(), (sy - 10f).roundToInt()),
              dstSize = IntSize(capW.roundToInt().coerceAtLeast(1), capH.roundToInt().coerceAtLeast(1)),
              filterQuality = FilterQuality.None,
            )
          }
          if (hasRightGap && extrasAtlas != null && cliffRightSpec != null) {
            val f = cliffRightSpec.frames[0]
            val capW = tileW.coerceAtMost(width)
            val capH = capW * (f.height.toFloat() / f.width.toFloat())
            drawImage(
              image = extrasAtlas.bitmap,
              srcOffset = IntOffset(f.x, f.y),
              srcSize = IntSize(f.width, f.height),
              dstOffset = IntOffset((sx1 - capW * 0.92f).roundToInt(), (sy - 10f).roundToInt()),
              dstSize = IntSize(capW.roundToInt().coerceAtLeast(1), capH.roundToInt().coerceAtLeast(1)),
              filterQuality = FilterQuality.None,
            )
          }
        } else {
          drawRect(color = atmosphere.runwayCheckerDark, topLeft = Offset(sx0, sy), size = Size(width, fillH))
          drawRect(color = atmosphere.runwayTurfLight, topLeft = Offset(sx0, sy), size = Size(width, 12f))
        }
      }

      CollidableSurfaceKind.BRIDGE_TOP -> {
        val segW = GameplayCameraMapper.worldUnitsToPx(camera, 112f).coerceAtLeast(72f)
        val segH = segW * (173f / 256f)
        var drawn = false
        var tx = sx0
        while (tx < sx1) {
          val w = (sx1 - tx).coerceAtMost(segW)
          drawn = drawAtlasSprite(
            atlas = objectsAtlas,
            spec = bridgeSpec,
            dstLeft = tx,
            dstTop = sy - segH * 0.62f,
            dstWidth = w,
            dstHeight = segH,
          ) || drawn
          tx += segW
        }
        if (!drawn) {
          drawRoundRect(
            color = Color(0xFFB7791F),
            topLeft = Offset(sx0, sy),
            size = Size(width, 14f),
            cornerRadius = CornerRadius(6f, 6f),
          )
        }
      }

      CollidableSurfaceKind.PLATFORM_TOP -> {
        val platH = GameplayCameraMapper.worldUnitsToPx(camera, 68f).coerceAtLeast(42f)
        val drew = drawAtlasSprite(
          atlas = objectsAtlas,
          spec = platformSpec,
          dstLeft = sx0,
          dstTop = sy - 8f,
          dstWidth = width,
          dstHeight = platH,
        )
        if (!drew) {
          drawRoundRect(
            color = atmosphere.runwayTurfDark,
            topLeft = Offset(sx0, sy),
            size = Size(width, 18f),
            cornerRadius = CornerRadius(6f, 6f),
          )
        }
      }

      CollidableSurfaceKind.SLOPE -> Unit
    }
  }

  // Ascending and descending coastal slopes using production pixel-art slope tiles aligned strictly to collision bounds
  for (seg in terrainWorld.slopeSegments) {
    if (seg.endX < visMinX || seg.startX > visMaxX) continue
    val startSample = SlopeResolver.sampleSlopeAt(seg, seg.startX) ?: continue
    val endSample = SlopeResolver.sampleSlopeAt(seg, seg.endX) ?: continue
    val x0 = GameplayCameraMapper.worldToScreenX(camera, seg.startX, canvasWidth)
    val x1 = GameplayCameraMapper.worldToScreenX(camera, seg.endX, canvasWidth)
    val y0 = GameplayCameraMapper.worldToScreenY(camera, startSample.surfaceY, canvasHeight, VERTICAL_BASELINE_RATIO)
    val y1 = GameplayCameraMapper.worldToScreenY(camera, endSample.surfaceY, canvasHeight, VERTICAL_BASELINE_RATIO)

    val slopeFill = Path().apply {
      moveTo(x0, y0)
      lineTo(x1, y1)
      lineTo(x1, canvasHeight)
      lineTo(x0, canvasHeight)
      close()
    }
    val isAscending = y1 < y0
    val slopeSpec = if (isAscending) slopeAscSpec else slopeDescSpec

    if (extrasAtlas != null && slopeSpec != null) {
      // Base checkered sandstone body filling deep beneath the slope sprite down to canvas bottom
      clipPath(slopeFill) {
        val cell = 24f
        var cy = minOf(y0, y1)
        var rIdx = 0
        while (cy < canvasHeight) {
          var cx = x0
          var cIdx = 0
          while (cx < x1) {
            val cw = (x1 - cx).coerceAtMost(cell)
            drawRect(
              color = if ((rIdx + cIdx) % 2 == 0) Color(0xFFBA8239) else Color(0xFF8A541F),
              topLeft = Offset(cx, cy),
              size = Size(cw + 0.5f, cell + 0.5f),
            )
            cx += cell; cIdx++
          }
          cy += cell; rIdx++
        }
      }
      // Stamp the production pixel-art slope wedge spanning the exact authoritative collision endpoints
      val f = slopeSpec.frames[0]
      val topY = minOf(y0, y1)
      val botY = maxOf(y0, y1)
      val slopeW = (x1 - x0).coerceAtLeast(8f)
      val slopeH = (botY - topY + 26f).coerceAtLeast(36f)
      drawImage(
        image = extrasAtlas.bitmap,
        srcOffset = IntOffset(f.x, f.y),
        srcSize = IntSize(f.width, f.height),
        dstOffset = IntOffset(x0.roundToInt(), (topY - 6f).roundToInt()),
        dstSize = IntSize(slopeW.roundToInt().coerceAtLeast(1), slopeH.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.None,
      )
    } else {
      // Explicit vector fallback if fc_world_extras_atlas_v1 is unavailable
      drawPath(path = slopeFill, color = Color(0xFF7D4B1E))
      drawPath(path = slopeFill, color = Color(0xFFA86F33).copy(alpha = 0.45f), style = Stroke(width = 2f))
      drawLine(color = Color(0xFF28B83F), start = Offset(x0, y0 + 5f), end = Offset(x1, y1 + 5f), strokeWidth = 14f)
      drawLine(color = Color(0xFF69F04E), start = Offset(x0, y0 + 1f), end = Offset(x1, y1 + 1f), strokeWidth = 5f)
      drawLine(color = Color.White.copy(alpha = 0.72f), start = Offset(x0, y0), end = Offset(x1, y1), strokeWidth = 2f)
    }
  }
}

private fun DrawScope.drawBossArenaBoundaries(
  runtime: PlayableStageRuntime,
  camera: SimulationCamera,
  visMinX: Float,
  visMaxX: Float,
  canvasWidth: Float,
  canvasHeight: Float,
) {
  for (enc in runtime.levelRuntime.encounterBoundaries) {
    if (enc.arenaEndX < visMinX || enc.arenaStartX > visMaxX) continue
    val isActive = runtime.lifecycleState == StageLifecycleState.BOSS_ENCOUNTER &&
      runtime.combat.activeBoss?.encounterId == enc.encounterId
    val alpha = if (isActive) 0.72f else 0.25f
    val startPx = GameplayCameraMapper.worldToScreenX(camera, enc.arenaStartX, canvasWidth)
    val endPx = GameplayCameraMapper.worldToScreenX(camera, enc.arenaEndX, canvasWidth)
    val pillarColor = if (isActive) Color(0xFFE53935) else Color(0xFF7E57C2)
    drawLine(pillarColor.copy(alpha = alpha), Offset(startPx, 0f), Offset(startPx, canvasHeight), strokeWidth = 4f)
    drawLine(pillarColor.copy(alpha = alpha), Offset(endPx, 0f), Offset(endPx, canvasHeight), strokeWidth = 4f)
    if (isActive) {
      drawRect(
        color = Color(0xFFE53935).copy(alpha = 0.08f),
        topLeft = Offset(startPx, 0f),
        size = Size((endPx - startPx).coerceAtLeast(1f), canvasHeight),
      )
    }
  }
}

private fun DrawScope.drawExtendedWorldObjects(
  runtime: PlayableStageRuntime,
  objectsAtlas: LoadedSpriteAtlas?,
  extrasAtlas: LoadedSpriteAtlas?,
  camera: SimulationCamera,
  visMinX: Float,
  visMaxX: Float,
  canvasWidth: Float,
  canvasHeight: Float,
) {
  val stage = runtime.combat.stage
  val catalog = stage.extendedCatalog
  val extState = stage.extendedState
  val wallSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_BREAKABLE_WALL)
  val rockSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_FALLING_ROCK)
  val goalSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_GOAL_SIGNPOST)
  val railSegSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_ZIP_RAIL_SEGMENT)
  val railAnchorSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_ZIP_RAIL_ANCHOR)
  val turretProjSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_PROJECTILE_TURRET)

  // Breakable cracked sandstone walls
  for (wall in catalog.breakableWalls) {
    if (wall.id in extState.brokenWallIds) continue
    if (wall.x + wall.halfThicknessUnits < visMinX || wall.x - wall.halfThicknessUnits > visMaxX) continue
    val x0 = GameplayCameraMapper.worldToScreenX(camera, wall.x - wall.halfThicknessUnits, canvasWidth)
    val x1 = GameplayCameraMapper.worldToScreenX(camera, wall.x + wall.halfThicknessUnits, canvasWidth)
    val yTop = GameplayCameraMapper.worldToScreenY(camera, wall.maxY, canvasHeight, VERTICAL_BASELINE_RATIO)
    val yBot = GameplayCameraMapper.worldToScreenY(camera, wall.minY, canvasHeight, VERTICAL_BASELINE_RATIO)
    val w = (x1 - x0).coerceAtLeast(24f)
    val h = (yBot - yTop).coerceAtLeast(24f)
    if (!drawAtlasSprite(objectsAtlas, wallSpec, x0, yTop, w, h)) {
      drawRoundRect(Color(0xFF8D6E63), Offset(x0, yTop), Size(w, h), CornerRadius(4f, 4f))
    }
  }

  // Zip rails rendered with production pixel-art steel/cyan rail segment + metallic anchor brackets
  for (rail in catalog.zipRails) {
    if (rail.endX < visMinX || rail.startX > visMaxX) continue
    val x0 = GameplayCameraMapper.worldToScreenX(camera, rail.startX, canvasWidth)
    val y0 = GameplayCameraMapper.worldToScreenY(camera, rail.startY, canvasHeight, VERTICAL_BASELINE_RATIO)
    val x1 = GameplayCameraMapper.worldToScreenX(camera, rail.endX, canvasWidth)
    val y1 = GameplayCameraMapper.worldToScreenY(camera, rail.endY, canvasHeight, VERTICAL_BASELINE_RATIO)
    val dx = x1 - x0
    val dy = y1 - y0
    val lengthPx = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(4f)
    val angleDeg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()

    if (extrasAtlas != null && railSegSpec != null) {
      val f = railSegSpec.frames[0]
      val railThicknessPx = GameplayCameraMapper.worldUnitsToPx(camera, 10f).coerceIn(10f, 18f)
      val segSpanPx = (railThicknessPx * (f.width.toFloat() / f.height.toFloat())).coerceAtLeast(56f)
      withTransform({
        translate(left = x0, top = y0)
        rotate(degrees = angleDeg, pivot = Offset.Zero)
      }) {
        var rx = 0f
        while (rx < lengthPx) {
          val drawW = (lengthPx - rx).coerceAtMost(segSpanPx)
          val srcW = (f.width * (drawW / segSpanPx)).roundToInt().coerceAtLeast(1)
          drawImage(
            image = extrasAtlas.bitmap,
            srcOffset = IntOffset(f.x, f.y),
            srcSize = IntSize(srcW, f.height),
            dstOffset = IntOffset(rx.roundToInt(), (-railThicknessPx * 0.5f).roundToInt()),
            dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), railThicknessPx.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.None,
          )
          rx += segSpanPx
        }
      }
      // Stamp metallic riveted anchor brackets at both endpoints
      if (railAnchorSpec != null) {
        val af = railAnchorSpec.frames[0]
        val anchorH = railThicknessPx * 2.4f
        val anchorW = anchorH * (af.width.toFloat() / af.height.toFloat())
        drawAtlasSprite(extrasAtlas, railAnchorSpec, x0 - anchorW * 0.5f, y0 - anchorH * 0.5f, anchorW, anchorH)
        drawAtlasSprite(extrasAtlas, railAnchorSpec, x1 - anchorW * 0.5f, y1 - anchorH * 0.5f, anchorW, anchorH)
      }
    } else {
      // Explicit vector fallback if fc_world_extras_atlas_v1 is unavailable
      drawLine(Color(0xFF263238), Offset(x0, y0 + 2f), Offset(x1, y1 + 2f), strokeWidth = 9f)
      drawLine(Color(0xFF00E5FF), Offset(x0, y0), Offset(x1, y1), strokeWidth = 5f)
      drawLine(Color.White.copy(alpha = 0.85f), Offset(x0, y0 - 1.5f), Offset(x1, y1 - 1.5f), strokeWidth = 2f)
    }
  }

  // Falling boulders
  for (rock in catalog.fallingRocks) {
    if (rock.x + rock.halfWidth < visMinX || rock.x - rock.halfWidth > visMaxX) continue
    val rState = extState.fallingRockStates[rock.id] ?: continue
    val cx = GameplayCameraMapper.worldToScreenX(camera, rock.x, canvasWidth)
    val cy = GameplayCameraMapper.worldToScreenY(camera, rState.currentY, canvasHeight, VERTICAL_BASELINE_RATIO)
    val rw = GameplayCameraMapper.worldUnitsToPx(camera, rock.halfWidth * 2f).coerceAtLeast(28f)
    val rh = GameplayCameraMapper.worldUnitsToPx(camera, rock.halfHeight * 2f).coerceAtLeast(28f)
    if (rState.phase == FallingRockPhase.TELEGRAPHING) {
      drawCircle(Color(0xFFFFB300).copy(alpha = 0.45f), radius = rw * 0.72f, center = Offset(cx, cy))
    }
    if (!drawAtlasSprite(objectsAtlas, rockSpec, cx - rw * 0.5f, cy - rh * 0.5f, rw, rh)) {
      drawRoundRect(Color(0xFF607D8B), Offset(cx - rw * 0.5f, cy - rh * 0.5f), Size(rw, rh), CornerRadius(6f, 6f))
    }
  }

  // Turret plasma projectiles (production amber-orange plasma orb with vector fallback)
  for (proj in extState.activeProjectiles) {
    if (proj.x < visMinX - 40f || proj.x > visMaxX + 40f) continue
    val px = GameplayCameraMapper.worldToScreenX(camera, proj.x, canvasWidth)
    val py = GameplayCameraMapper.worldToScreenY(camera, proj.y, canvasHeight, VERTICAL_BASELINE_RATIO)
    val rad = GameplayCameraMapper.worldUnitsToPx(camera, proj.radiusUnits).coerceAtLeast(8f)
    val diam = rad * 2.25f
    drawCircle(Color(0xFFFF9100).copy(alpha = 0.24f), radius = rad * 1.45f, center = Offset(px, py))
    if (!drawAtlasSprite(extrasAtlas, turretProjSpec, px - diam * 0.5f, py - diam * 0.5f, diam, diam)) {
      drawCircle(Color(0xFFFF6D00), radius = rad, center = Offset(px, py))
      drawCircle(Color(0xFFFFF59D), radius = rad * 0.48f, center = Offset(px, py))
    }
  }

  // Ornate spinning gold GOAL signpost with unlocked beacon halo
  for (goal in catalog.goalSignposts) {
    if (goal.x + 100f < visMinX || goal.x - 100f > visMaxX) continue
    val gx = GameplayCameraMapper.worldToScreenX(camera, goal.x, canvasWidth)
    val gyBase = GameplayCameraMapper.worldToScreenY(camera, goal.y, canvasHeight, VERTICAL_BASELINE_RATIO)
    val gh = GameplayCameraMapper.worldUnitsToPx(camera, goal.halfHeight * 2.1f).coerceAtLeast(78f)
    val gw = gh * (205f / 241f)
    val activated = goal.id in extState.activatedGoalIds
    val bossUnlocked = goal.triggerBossEncounterId == null ||
      goal.triggerBossEncounterId in extState.completedBossEncounterIds
    if (activated) {
      drawCircle(Color(0xFF00E676).copy(alpha = 0.34f), radius = gw * 0.68f, center = Offset(gx, gyBase - gh * 0.6f))
    } else if (bossUnlocked && runtime.lifecycleState == StageLifecycleState.RUNNING) {
      val pulse = (sin(runtime.simulatedSeconds * 6.0) * 0.5 + 0.5).toFloat()
      drawCircle(
        MobiusGoldRing.copy(alpha = 0.14f + pulse * 0.18f),
        radius = gw * (0.58f + pulse * 0.14f),
        center = Offset(gx, gyBase - gh * 0.6f),
      )
    }
    if (!drawAtlasSprite(objectsAtlas, goalSpec, gx - gw * 0.5f, gyBase - gh, gw, gh)) {
      drawRoundRect(MobiusGoldRing, Offset(gx - 26f, gyBase - gh), Size(52f, 34f), CornerRadius(6f, 6f))
    }
  }
}

private fun DrawScope.drawInteractiveObjects(
  runtime: PlayableStageRuntime,
  objectsAtlas: LoadedSpriteAtlas?,
  camera: SimulationCamera,
  visMinX: Float,
  visMaxX: Float,
  canvasWidth: Float,
  canvasHeight: Float,
  recentDeviceActivationSeconds: Map<String, Double>,
) {
  val nowSec = runtime.simulatedSeconds
  val catalog = runtime.combat.stage.terrainSim.objectCatalog
  val activeCpOrder = runtime.combat.stage.terrainSim.interactionState.activeCheckpoint?.orderIndex ?: -1
  val springUpSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_SPRING_UP)
  val springDiagSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_SPRING_DIAGONAL)
  val dashRingSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_DASH_RING)
  val boosterSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_SPEED_BOOSTER)
  val spikesSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_SPIKES)
  val cpOffSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_CHECKPOINT_OFF)
  val cpOnSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_CHECKPOINT_ON)

  // Launch devices: springs (with recoil bounce), directional launchers, dash rings (with gentle aura pulse)
  for (dev in catalog.launchDevices) {
    if (dev.x + dev.halfWidth < visMinX || dev.x - dev.halfWidth > visMaxX) continue
    val cx = GameplayCameraMapper.worldToScreenX(camera, dev.x, canvasWidth)
    val baseY = GameplayCameraMapper.worldToScreenY(camera, dev.y, canvasHeight, VERTICAL_BASELINE_RATIO)
    val w = GameplayCameraMapper.worldUnitsToPx(camera, dev.halfWidth * 1.9f).coerceAtLeast(36f)
    val h = GameplayCameraMapper.worldUnitsToPx(camera, dev.halfHeight * 1.9f).coerceAtLeast(36f)
    val sinceAct = recentDeviceActivationSeconds[dev.id]?.let { nowSec - it }
    val bounceScaleY = if (sinceAct != null && sinceAct in 0.0..0.32) {
      1f + (sin(sinceAct * 26.0) * (1.0 - sinceAct / 0.32) * 0.24).toFloat()
    } else {
      1f
    }

    when (dev.kind) {
      LaunchDeviceKind.DASH_RING -> {
        val cy = GameplayCameraMapper.worldToScreenY(camera, dev.y + dev.halfHeight, canvasHeight, VERTICAL_BASELINE_RATIO)
        val size = maxOf(w, h).coerceAtLeast(48f) * bounceScaleY
        val pulseAlpha = 0.14f + (sin(nowSec * 5.0 + dev.x * 0.01) * 0.08f).toFloat()
        drawCircle(
          color = MobiusGoldRing.copy(alpha = if (sinceAct != null && sinceAct < 0.3) 0.42f else pulseAlpha),
          radius = size * 0.56f,
          center = Offset(cx, cy),
        )
        if (!drawAtlasSprite(objectsAtlas, dashRingSpec, cx - size * 0.5f, cy - size * 0.5f, size, size)) {
          drawCircle(MobiusGoldRing, radius = size * 0.4f, center = Offset(cx, cy), style = Stroke(width = 6f))
        }
      }
      LaunchDeviceKind.DIRECTIONAL_LAUNCH -> {
        val drawH = h * bounceScaleY
        if (!drawAtlasSprite(objectsAtlas, springDiagSpec, cx - w * 0.5f, baseY - drawH, w, drawH)) {
          drawRoundRect(Color(0xFFE53935), Offset(cx - w * 0.5f, baseY - drawH * 0.5f), Size(w, drawH * 0.5f), CornerRadius(6f, 6f))
        }
      }
      LaunchDeviceKind.SPRING -> {
        val drawH = h * bounceScaleY
        val sw = h * (138f / 174f)
        if (!drawAtlasSprite(objectsAtlas, springUpSpec, cx - sw * 0.5f, baseY - drawH, sw, drawH)) {
          drawRoundRect(Color(0xFFE53935), Offset(cx - w * 0.5f, baseY - drawH * 0.5f), Size(w, drawH * 0.5f), CornerRadius(6f, 6f))
        }
      }
    }
  }

  // Speed boosters with restrained rightward cyan chevron pulse
  for (boost in catalog.speedBoosters) {
    if (boost.x + boost.halfWidth < visMinX || boost.x - boost.halfWidth > visMaxX) continue
    val cx = GameplayCameraMapper.worldToScreenX(camera, boost.x, canvasWidth)
    val baseY = GameplayCameraMapper.worldToScreenY(camera, boost.y, canvasHeight, VERTICAL_BASELINE_RATIO)
    val w = GameplayCameraMapper.worldUnitsToPx(camera, boost.halfWidth * 1.9f).coerceAtLeast(52f)
    val h = w * (136f / 238f)
    val sinceAct = recentDeviceActivationSeconds[boost.id]?.let { nowSec - it }
    val glowAlpha = if (sinceAct != null && sinceAct in 0.0..0.45) 0.55f else 0.25f
    if (!drawAtlasSprite(objectsAtlas, boosterSpec, cx - w * 0.5f, baseY - h * 0.65f, w, h)) {
      drawRoundRect(Color(0xFF00B8D4), Offset(cx - w * 0.5f, baseY - 10f), Size(w, 10f), CornerRadius(4f, 4f))
    }
    val sweep = ((nowSec * 2.2) % 1.0).toFloat()
    val chevronX = (cx - w * 0.36f) + sweep * (w * 0.72f)
    val chevronY = baseY - h * 0.20f
    drawLine(Color(0xFF84FFFF).copy(alpha = glowAlpha), Offset(chevronX - 6f, chevronY - 5f), Offset(chevronX, chevronY), strokeWidth = 3f)
    drawLine(Color(0xFF84FFFF).copy(alpha = glowAlpha), Offset(chevronX - 6f, chevronY + 5f), Offset(chevronX, chevronY), strokeWidth = 3f)
  }

  // Spikes & static/patrolling hazards
  for (hazard in catalog.hazards) {
    val activeX = hazard.currentXAt(nowSec)
    if (activeX + hazard.halfWidth < visMinX || activeX - hazard.halfWidth > visMaxX) continue
    val cx = GameplayCameraMapper.worldToScreenX(camera, activeX, canvasWidth)
    val cyBase = GameplayCameraMapper.worldToScreenY(camera, hazard.y, canvasHeight, VERTICAL_BASELINE_RATIO)
    val w = GameplayCameraMapper.worldUnitsToPx(camera, hazard.halfWidth * 1.7f).coerceAtLeast(38f)
    val h = w.coerceAtLeast(38f)
    if (!drawAtlasSprite(objectsAtlas, spikesSpec, cx - w * 0.5f, cyBase - h, w, h)) {
      drawRoundRect(Color(0xFFCFD8DC), Offset(cx - w * 0.5f, cyBase - h), Size(w, h), CornerRadius(4f, 4f))
    }
  }

  // Checkpoints (unactivated blue lamp -> pulsing emerald beacon activated lamp)
  for (cp in catalog.checkpoints) {
    if (cp.x + 48f < visMinX || cp.x - 48f > visMaxX) continue
    val cx = GameplayCameraMapper.worldToScreenX(camera, cp.x, canvasWidth)
    val cyBase = GameplayCameraMapper.worldToScreenY(camera, cp.y, canvasHeight, VERTICAL_BASELINE_RATIO)
    val isActivated = activeCpOrder >= cp.orderIndex
    val spec = if (isActivated) cpOnSpec else cpOffSpec
    val h = 74f
    val w = h * ((spec?.frames?.firstOrNull()?.width ?: 99).toFloat() / (spec?.frames?.firstOrNull()?.height ?: 241).toFloat())
    if (isActivated) {
      val pulse = 0.20f + (sin(nowSec * 5.0) * 0.10f).toFloat()
      drawCircle(Color(0xFF00E676).copy(alpha = pulse), radius = 22f + pulse * 18f, center = Offset(cx, cyBase - h + 14f))
    }
    if (!drawAtlasSprite(objectsAtlas, spec, cx - w * 0.5f, cyBase - h, w, h)) {
      drawCircle(if (isActivated) Color(0xFF00E676) else Color(0xFF0288D1), radius = 11f, center = Offset(cx, cyBase - 50f))
    }
  }
}

private fun DrawScope.drawCollectiblesAndScatteredRings(
  runtime: PlayableStageRuntime,
  objectsAtlas: LoadedSpriteAtlas?,
  camera: SimulationCamera,
  visMinX: Float,
  visMaxX: Float,
  canvasWidth: Float,
  canvasHeight: Float,
) {
  val interaction = runtime.combat.stage.terrainSim.interactionState
  val ringSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_RING)
  val shardSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_CHAOS_SHARD)
  val bob = (sin(runtime.simulatedSeconds * 5.0) * 4.0).toFloat()

  for (item in runtime.combat.stage.terrainSim.objectCatalog.collectibles) {
    if (item.id in interaction.collectedSharedIds) continue
    if (item.x < visMinX - 40f || item.x > visMaxX + 40f) continue
    val cx = GameplayCameraMapper.worldToScreenX(camera, item.x, canvasWidth)
    val cy = GameplayCameraMapper.worldToScreenY(camera, item.y + bob, canvasHeight, VERTICAL_BASELINE_RATIO)
    val isShard = item.itemKind.contains("shard", ignoreCase = true)
    if (isShard) {
      val h = 38f
      val w = h * (122f / 212f)
      val shardGlow = 0.16f + (sin(runtime.simulatedSeconds * 6.0 + item.x * 0.02) * 0.10f).toFloat()
      drawCircle(Color(0xFF9C4DFF).copy(alpha = shardGlow), radius = h * 0.62f, center = Offset(cx, cy))
      if (!drawAtlasSprite(objectsAtlas, shardSpec, cx - w * 0.5f, cy - h * 0.5f, w, h)) {
        drawCircle(Color(0xFF7C4DFF), radius = 12f, center = Offset(cx, cy))
      }
    } else {
      val frame = ringSpec?.frameAt(runtime.simulatedSeconds + (item.x * 0.003))
      val size = 28f
      val w = if (frame != null) size * (frame.width.toFloat() / frame.height.toFloat()) else size
      if (!drawAtlasSprite(
          atlas = objectsAtlas,
          spec = ringSpec,
          dstLeft = cx - w * 0.5f,
          dstTop = cy - size * 0.5f,
          dstWidth = w,
          dstHeight = size,
          elapsedSeconds = runtime.simulatedSeconds + (item.x * 0.003),
        )
      ) {
        drawCircle(MobiusGoldRing, radius = 10f, center = Offset(cx, cy), style = Stroke(width = 3.5f))
      }
    }
  }

  for (ring in runtime.combat.survival.scatteredRings) {
    if (ring.x < visMinX - 40f || ring.x > visMaxX + 40f) continue
    val cx = GameplayCameraMapper.worldToScreenX(camera, ring.x, canvasWidth)
    val cy = GameplayCameraMapper.worldToScreenY(camera, ring.y, canvasHeight, VERTICAL_BASELINE_RATIO)
    if (!drawAtlasSprite(objectsAtlas, ringSpec, cx - 12f, cy - 12f, 24f, 24f, runtime.simulatedSeconds)) {
      drawCircle(MobiusGoldRing, radius = 8.5f, center = Offset(cx, cy), style = Stroke(width = 3f))
    }
  }
}

private fun DrawScope.drawEnemiesAndProjectiles(
  runtime: PlayableStageRuntime,
  enemiesBossAtlas: LoadedSpriteAtlas?,
  extrasAtlas: LoadedSpriteAtlas?,
  camera: SimulationCamera,
  visMinX: Float,
  visMaxX: Float,
  canvasWidth: Float,
  canvasHeight: Float,
  recentEnemyHitSeconds: Map<String, Double>,
) {
  val nowSec = runtime.simulatedSeconds
  val enemyProjSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_PROJECTILE_ENEMY)
  for (enemy in runtime.combat.activeEnemies) {
    if (enemy.isDefeated) continue
    if (enemy.x < visMinX - 72f || enemy.x > visMaxX + 72f) continue
    val isDrone = enemy.archetypeId.contains("drone", ignoreCase = true)
    val motionBobPx = if (isDrone) {
      (sin(nowSec * 5.2 + enemy.x * 0.03) * 5.5).toFloat()
    } else if (!enemy.archetypeId.contains("turret", ignoreCase = true)) {
      kotlin.math.abs((sin(nowSec * 6.4 + enemy.x * 0.04) * 2.5).toFloat())
    } else {
      0f
    }
    val cx = GameplayCameraMapper.worldToScreenX(camera, enemy.x, canvasWidth)
    val cy = GameplayCameraMapper.worldToScreenY(camera, enemy.y, canvasHeight, VERTICAL_BASELINE_RATIO) - motionBobPx
    val archetype = runtime.combat.enemyArchetypes[enemy.archetypeId]
    val spec = ProductionAssetRegistry.enemyVisualForArchetype(enemy.archetypeId)
    val targetH = GameplayCameraMapper.worldUnitsToPx(camera, (archetype?.halfHeight ?: 24f) * 2.25f)
      .coerceIn(40f, 84f)
    val aspect = spec?.frames?.firstOrNull()?.let { it.width.toFloat() / it.height.toFloat() } ?: 1.2f
    val rw = targetH * aspect

    val sinceHit = recentEnemyHitSeconds[enemy.enemyId]?.let { nowSec - it }
    val isHitFlashing = sinceHit != null && sinceHit in 0.0..0.18
    if (isHitFlashing) {
      drawCircle(Color(0xFFFFF59D).copy(alpha = 0.48f), radius = maxOf(rw, targetH) * 0.62f, center = Offset(cx, cy))
    }

    if (!drawAtlasSprite(enemiesBossAtlas, spec, cx - rw * 0.5f, cy - targetH * 0.5f, rw, targetH, alpha = if (isHitFlashing) 0.72f else 1f)) {
      drawRoundRect(
        color = if (isHitFlashing) Color(0xFFFFEB3B) else Color(0xFFD84315),
        topLeft = Offset(cx - rw * 0.5f, cy - targetH * 0.5f),
        size = Size(rw, targetH),
        cornerRadius = CornerRadius(10f, 10f),
      )
    }

    // Compact enemy HP bar above unit
    val hpFrac = (enemy.currentHp.toFloat() / enemy.maxHp.toFloat()).coerceIn(0f, 1f)
    val barW = rw.coerceAtLeast(36f)
    drawRect(Color.Black.copy(alpha = 0.55f), Offset(cx - barW * 0.5f, cy - targetH * 0.5f - 10f), Size(barW, 5f))
    drawRect(Color(0xFFFF5252), Offset(cx - barW * 0.5f, cy - targetH * 0.5f - 10f), Size(barW * hpFrac, 5f))
  }

  for (proj in runtime.combat.activeEnemyProjectiles) {
    if (proj.x < visMinX - 40f || proj.x > visMaxX + 40f) continue
    val px = GameplayCameraMapper.worldToScreenX(camera, proj.x, canvasWidth)
    val py = GameplayCameraMapper.worldToScreenY(camera, proj.y, canvasHeight, VERTICAL_BASELINE_RATIO)
    val rad = GameplayCameraMapper.worldUnitsToPx(camera, proj.radiusUnits).coerceAtLeast(8f)
    val diam = rad * 2.3f
    drawCircle(Color(0xFFFF4081).copy(alpha = 0.24f), radius = rad * 1.45f, center = Offset(px, py))
    if (!drawAtlasSprite(extrasAtlas, enemyProjSpec, px - diam * 0.5f, py - diam * 0.5f, diam, diam)) {
      drawCircle(Color(0xFFFF6D00), radius = rad, center = Offset(px, py))
      drawCircle(Color.White, radius = rad * 0.45f, center = Offset(px, py))
    }
  }
}

private fun DrawScope.drawActiveBoss(
  runtime: PlayableStageRuntime,
  enemiesBossAtlas: LoadedSpriteAtlas?,
  extrasAtlas: LoadedSpriteAtlas?,
  camera: SimulationCamera,
  canvasWidth: Float,
  canvasHeight: Float,
  recentBossHitSeconds: Double?,
) {
  val boss = runtime.combat.activeBoss ?: return
  if (boss.isDefeated) return
  val nowSec = runtime.simulatedSeconds
  val def = runtime.combat.bossDefinitions[boss.bossId]
  val bossProjSpec = ProductionAssetRegistry.worldVisualFor(ProductionAssetRegistry.VIS_PROJECTILE_BOSS)
  val hoverBobPx = (sin(nowSec * 3.4) * 5.0).toFloat()
  val cx = GameplayCameraMapper.worldToScreenX(camera, boss.x, canvasWidth)
  val cy = GameplayCameraMapper.worldToScreenY(camera, boss.y, canvasHeight, VERTICAL_BASELINE_RATIO) - hoverBobPx
  val isTelegraphOrAttack = boss.phase == BossCombatPhase.TELEGRAPHING || boss.phase == BossCombatPhase.ATTACKING
  val spec = ProductionAssetRegistry.bossVisualFor(boss.bossId, isTelegraphOrAttack)
  val targetH = GameplayCameraMapper.worldUnitsToPx(camera, (def?.halfHeight ?: 58f) * 2.5f)
    .coerceIn(112f, 200f)
  val aspect = spec?.frames?.firstOrNull()?.let { it.width.toFloat() / it.height.toFloat() } ?: 0.9f
  val rw = targetH * aspect

  val sinceBossHit = recentBossHitSeconds?.let { nowSec - it }
  val isHitFlashing = sinceBossHit != null && sinceBossHit in 0.0..0.18
  val pulse = (sin(nowSec * 8.0) * 0.5 + 0.5).toFloat()

  val phaseAura = when {
    isHitFlashing -> Color(0xFFFFF59D)
    boss.phase == BossCombatPhase.TELEGRAPHING -> Color(0xFFFFB300)
    boss.phase == BossCombatPhase.ATTACKING -> Color(0xFFE53935)
    boss.phase == BossCombatPhase.VULNERABLE -> Color(0xFF00E676)
    else -> Color.Transparent
  }
  if (phaseAura != Color.Transparent) {
    drawCircle(
      phaseAura.copy(alpha = if (isHitFlashing) 0.44f else 0.16f + pulse * 0.16f),
      radius = maxOf(rw, targetH) * (0.58f + pulse * 0.06f),
      center = Offset(cx, cy),
    )
  }

  if (!drawAtlasSprite(enemiesBossAtlas, spec, cx - rw * 0.5f, cy - targetH * 0.5f, rw, targetH, alpha = if (isHitFlashing) 0.72f else 1f)) {
    drawRoundRect(
      color = if (isHitFlashing) Color(0xFFFFEB3B) else Color(0xFF263238),
      topLeft = Offset(cx - rw * 0.5f, cy - targetH * 0.5f),
      size = Size(rw, targetH),
      cornerRadius = CornerRadius(18f, 18f),
    )
  }

  // World-space combat window signifier positioned cleanly above boss silhouette
  val cueY = cy - targetH * 0.5f - 18f - pulse * 5f
  when (boss.phase) {
    BossCombatPhase.TELEGRAPHING -> {
      // Crisp amber warning diamond/ring signaling imminent attack
      drawCircle(
        color = Color(0xFFFFB300).copy(alpha = 0.45f + pulse * 0.35f),
        radius = maxOf(rw, targetH) * (0.55f + pulse * 0.08f),
        center = Offset(cx, cy),
        style = Stroke(width = 3.5f),
      )
      drawLine(Color(0xFFFFB300), Offset(cx, cueY - 9f), Offset(cx, cueY + 1f), strokeWidth = 4f)
      drawCircle(Color(0xFFFFB300), radius = 2.6f, center = Offset(cx, cueY + 6f))
    }
    BossCombatPhase.VULNERABLE -> {
      // Pulsing emerald downward chevron/reticle inviting immediate squad attack
      drawCircle(
        color = Color(0xFF00E676).copy(alpha = 0.50f + pulse * 0.35f),
        radius = maxOf(rw, targetH) * (0.54f + pulse * 0.05f),
        center = Offset(cx, cy),
        style = Stroke(width = 3.5f),
      )
      drawLine(Color(0xFF00E676), Offset(cx - 11f, cueY - 6f), Offset(cx, cueY + 5f), strokeWidth = 4f)
      drawLine(Color(0xFF00E676), Offset(cx + 11f, cueY - 6f), Offset(cx, cueY + 5f), strokeWidth = 4f)
    }
    else -> Unit
  }

  for (proj in boss.activeProjectiles) {
    val px = GameplayCameraMapper.worldToScreenX(camera, proj.x, canvasWidth)
    val py = GameplayCameraMapper.worldToScreenY(camera, proj.y, canvasHeight, VERTICAL_BASELINE_RATIO)
    val rad = GameplayCameraMapper.worldUnitsToPx(camera, proj.radiusUnits).coerceAtLeast(12f)
    val diam = rad * 2.5f
    drawCircle(Color(0xFFD50000).copy(alpha = 0.28f), radius = rad * 1.55f, center = Offset(px, py))
    if (extrasAtlas != null && bossProjSpec != null) {
      withTransform({
        rotate(degrees = ((nowSec * 140.0) % 360.0).toFloat(), pivot = Offset(px, py))
      }) {
        drawAtlasSprite(extrasAtlas, bossProjSpec, px - diam * 0.5f, py - diam * 0.5f, diam, diam)
      }
    } else {
      drawCircle(Color(0xFFD50000), radius = rad, center = Offset(px, py))
      drawCircle(Color(0xFFFFD600), radius = rad * 0.5f, center = Offset(px, py))
    }
  }
}

private fun DrawScope.drawVfxBursts(
  bursts: List<GameplayVfxBurst>,
  glassBank: GlassPngAssetBank,
  camera: SimulationCamera,
  canvasWidth: Float,
  canvasHeight: Float,
) {
  val shardTextures = glassBank.allTextures
  for (burst in bursts) {
    val p = burst.progress
    val alpha = (1f - p).coerceIn(0f, 1f)
    val cx = GameplayCameraMapper.worldToScreenX(camera, burst.worldX, canvasWidth)
    val cy = GameplayCameraMapper.worldToScreenY(camera, burst.worldY, canvasHeight, VERTICAL_BASELINE_RATIO)
    val baseColor = Color(burst.colorHex)
    val color = baseColor.copy(alpha = alpha)

    when (burst.kind) {
      GameplayVfxKind.ATTACK_SLASH,
      GameplayVfxKind.AIR_BURST,
      GameplayVfxKind.GLIDE_STREAK,
      -> {
        val radius = 18f + p * 44f
        drawArc(
          color = color,
          startAngle = -55f,
          sweepAngle = 110f,
          useCenter = false,
          topLeft = Offset(cx - radius, cy - radius),
          size = Size(radius * 2f, radius * 2f),
          style = Stroke(width = (1f - p) * 7f + 1.5f),
        )
        if (shardTextures.isNotEmpty()) {
          val shardSide = (24f + p * 8f).roundToInt().coerceAtLeast(14)
          for (s in 0 until 4) {
            val angle = (-0.85 + s * 0.55 + p * 0.45).toFloat()
            val sr = radius * (0.78f + (s % 2) * 0.22f)
            drawRimTintedGlassPng(
              texture = shardTextures[s % shardTextures.size],
              center = Offset(cx + cos(angle) * sr, cy + sin(angle) * sr),
              drawWidthPx = shardSide,
              drawHeightPx = shardSide,
              rotationDeg = angle * (180f / PI.toFloat()) + p * 85f,
              bodyTint = baseColor,
              rimTint = Color.White,
              alpha = alpha * 0.90f,
              mirrorX = (s % 2 == 1),
            )
          }
        }
      }

      GameplayVfxKind.BOSS_DEFEAT_NOVA,
      GameplayVfxKind.CHECKPOINT_PULSE,
      GameplayVfxKind.DASH_RING_WAVE,
      GameplayVfxKind.BOSS_TELEGRAPH_RING,
      -> {
        val radius = 16f + p * 78f
        drawCircle(
          color = color,
          radius = radius,
          center = Offset(cx, cy),
          style = Stroke(width = (1f - p) * 6f + 1.5f),
        )
        if (shardTextures.isNotEmpty() && burst.kind == GameplayVfxKind.BOSS_DEFEAT_NOVA) {
          val shardSide = (30f + p * 12f).roundToInt().coerceAtLeast(16)
          for (s in 0 until 6) {
            val angle = ((2.0 * PI * s) / 6.0 + p * 0.9).toFloat()
            val sr = radius * 0.88f
            drawRimTintedGlassPng(
              texture = shardTextures[s % shardTextures.size],
              center = Offset(cx + cos(angle) * sr, cy + sin(angle) * sr),
              drawWidthPx = shardSide,
              drawHeightPx = shardSide,
              rotationDeg = angle * (180f / PI.toFloat()) + p * 110f,
              bodyTint = baseColor,
              rimTint = Color(0xFFFFCA2C),
              alpha = alpha * 0.95f,
              mirrorX = (s % 2 == 1),
            )
          }
        }
      }

      else -> {
        val count = 6
        val dist = 10f + p * 34f
        val shardSide = (18f + (1f - p) * 6f).roundToInt().coerceAtLeast(12)
        for (i in 0 until count) {
          val angle = ((2.0 * PI * i) / count).toFloat()
          val ox = cx + cos(angle) * dist
          val oy = cy + sin(angle) * dist
          if (shardTextures.isNotEmpty() && i % 2 == 0) {
            drawRimTintedGlassPng(
              texture = shardTextures[i % shardTextures.size],
              center = Offset(ox, oy),
              drawWidthPx = shardSide,
              drawHeightPx = shardSide,
              rotationDeg = angle * (180f / PI.toFloat()) + p * 90f,
              bodyTint = baseColor,
              rimTint = Color.White,
              alpha = alpha * 0.88f,
              mirrorY = (i % 4 == 2),
            )
          } else {
            drawCircle(color = color, radius = (1f - p) * 6f + 2f, center = Offset(ox, oy))
          }
        }
      }
    }
  }
}
