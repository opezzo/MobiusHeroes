package com.example.domain.animation

import com.example.domain.progression.ChaosEmeraldCatalog

/**
 * Explicit artwork readiness status for Idle Banner character showcases.
 * Unillustrated characters MUST remain [PLACEHOLDER_PENDING_ARTWORK] and are
 * never promoted to [PRODUCTION_READY].
 */
enum class IdleShowcaseArtStatus(val label: String) {
  PRODUCTION_READY("Production Showcase Art"),
  PLACEHOLDER_PENDING_ARTWORK("Artwork Pending"),
}

/**
 * Multi-layer environmental backdrop configuration for an Idle Banner showcase.
 */
data class IdleShowcaseBackdropSpec(
  val backdropId: String,
  val primaryDrawableName: String?,
  val distantSkyDrawableName: String? = null,
  val foregroundAccentDrawableName: String? = null,
  val hasProductionBackdropArt: Boolean = !primaryDrawableName.isNullOrBlank(),
)

/**
 * Dedicated showcase illustration & idle loop specification for Idle Operations banners.
 * Keeps static collapsed artwork and animated expanded loop decoupled from gameplay
 * action atlases while reusing [FrameRect], [SpritePivot], and [SpriteAtlasRepository].
 */
data class IdleShowcaseSpec(
  val characterId: String,
  val artStatus: IdleShowcaseArtStatus,
  val atlasResourceName: String?,
  val atlasWidthPx: Int,
  val atlasHeightPx: Int,
  val staticFrameRect: FrameRect?,
  val loopFrames: List<FrameRect>,
  val loopFps: Int,
  val pivot: SpritePivot = SpritePivot(0.5f, 1.0f),
  val defaultBackdrop: IdleShowcaseBackdropSpec,
  val showcaseArchetypeTitle: String,
  val placeholderNotice: String? = null,
) {
  val isProductionArtwork: Boolean
    get() = artStatus == IdleShowcaseArtStatus.PRODUCTION_READY &&
      !atlasResourceName.isNullOrBlank() &&
      atlasWidthPx > 0 &&
      atlasHeightPx > 0 &&
      staticFrameRect != null &&
      loopFrames.isNotEmpty()
}

/**
 * Central, scalable registry mapping character IDs to dedicated Idle Showcase illustrations
 * and layered environmental artwork, while strictly isolating unillustrated placeholder heroes.
 */
object IdleShowcaseAssetRegistry {

  const val ATLAS_WIDTH_PX = 1024
  const val ATLAS_HEIGHT_PX = 256
  const val CELL_WIDTH_PX = 256
  const val CELL_HEIGHT_PX = 256

  const val ATLAS_SONIC_SHOWCASE = "sonic_idle_showcase_atlas_v1"
  const val ATLAS_TAILS_SHOWCASE = "tails_idle_showcase_atlas_v1"
  const val ATLAS_KNUCKLES_SHOWCASE = "knuckles_idle_showcase_atlas_v1"
  const val ATLAS_SHADOW_SHOWCASE = "shadow_idle_showcase_atlas_v1"

  const val BACKDROP_SHADOW_SHOWCASE = "img_env_shadow_showcase"

  private val standardFourFrames: List<FrameRect> = listOf(
    FrameRect(x = 0, y = 0, width = CELL_WIDTH_PX, height = CELL_HEIGHT_PX),
    FrameRect(x = 256, y = 0, width = CELL_WIDTH_PX, height = CELL_HEIGHT_PX),
    FrameRect(x = 512, y = 0, width = CELL_WIDTH_PX, height = CELL_HEIGHT_PX),
    FrameRect(x = 768, y = 0, width = CELL_WIDTH_PX, height = CELL_HEIGHT_PX),
  )

  private val backdropCoast = IdleShowcaseBackdropSpec(
    backdropId = "backdrop_coast_layered",
    primaryDrawableName = ProductionAssetRegistry.IMG_COAST_VISTA,
    distantSkyDrawableName = ProductionAssetRegistry.IMG_COAST_SKY_DISTANT,
    foregroundAccentDrawableName = ProductionAssetRegistry.IMG_COAST_FG_PALMS,
    hasProductionBackdropArt = true,
  )

  private val backdropWorkshop = IdleShowcaseBackdropSpec(
    backdropId = "backdrop_industrial_layered",
    primaryDrawableName = "img_env_industrial_parallax",
    distantSkyDrawableName = ProductionAssetRegistry.IMG_COAST_SKY_DISTANT,
    foregroundAccentDrawableName = null,
    hasProductionBackdropArt = true,
  )

  private val backdropRuins = IdleShowcaseBackdropSpec(
    backdropId = "backdrop_ruins_layered",
    primaryDrawableName = "img_env_ruins_parallax",
    distantSkyDrawableName = ProductionAssetRegistry.IMG_COAST_SKY_DISTANT,
    foregroundAccentDrawableName = null,
    hasProductionBackdropArt = true,
  )

  private val backdropShadowChaos = IdleShowcaseBackdropSpec(
    backdropId = "backdrop_shadow_chaos_layered",
    primaryDrawableName = BACKDROP_SHADOW_SHOWCASE,
    distantSkyDrawableName = null,
    foregroundAccentDrawableName = null,
    hasProductionBackdropArt = true,
  )

  private val backdropPlaceholder = IdleShowcaseBackdropSpec(
    backdropId = "backdrop_placeholder_restrained",
    primaryDrawableName = null,
    distantSkyDrawableName = null,
    foregroundAccentDrawableName = null,
    hasProductionBackdropArt = false,
  )

  private val specsByCharacterId: Map<String, IdleShowcaseSpec> = listOf(
    IdleShowcaseSpec(
      characterId = ChaosEmeraldCatalog.SONIC_CHARACTER_ID,
      artStatus = IdleShowcaseArtStatus.PRODUCTION_READY,
      atlasResourceName = ATLAS_SONIC_SHOWCASE,
      atlasWidthPx = ATLAS_WIDTH_PX,
      atlasHeightPx = ATLAS_HEIGHT_PX,
      staticFrameRect = standardFourFrames.first(),
      loopFrames = standardFourFrames,
      loopFps = 4,
      defaultBackdrop = backdropCoast,
      showcaseArchetypeTitle = "Velocity Courier",
    ),
    IdleShowcaseSpec(
      characterId = ChaosEmeraldCatalog.TAILS_CHARACTER_ID,
      artStatus = IdleShowcaseArtStatus.PRODUCTION_READY,
      atlasResourceName = ATLAS_TAILS_SHOWCASE,
      atlasWidthPx = ATLAS_WIDTH_PX,
      atlasHeightPx = ATLAS_HEIGHT_PX,
      staticFrameRect = standardFourFrames.first(),
      loopFrames = standardFourFrames,
      loopFps = 5,
      defaultBackdrop = backdropWorkshop,
      showcaseArchetypeTitle = "Workshop Telemetry",
    ),
    IdleShowcaseSpec(
      characterId = ChaosEmeraldCatalog.KNUCKLES_CHARACTER_ID,
      artStatus = IdleShowcaseArtStatus.PRODUCTION_READY,
      atlasResourceName = ATLAS_KNUCKLES_SHOWCASE,
      atlasWidthPx = ATLAS_WIDTH_PX,
      atlasHeightPx = ATLAS_HEIGHT_PX,
      staticFrameRect = standardFourFrames.first(),
      loopFrames = standardFourFrames,
      loopFps = 4,
      defaultBackdrop = backdropRuins,
      showcaseArchetypeTitle = "Guardian Bastion",
    ),
    IdleShowcaseSpec(
      characterId = ChaosEmeraldCatalog.SHADOW_CHARACTER_ID,
      artStatus = IdleShowcaseArtStatus.PRODUCTION_READY,
      atlasResourceName = ATLAS_SHADOW_SHOWCASE,
      atlasWidthPx = ATLAS_WIDTH_PX,
      atlasHeightPx = ATLAS_HEIGHT_PX,
      staticFrameRect = standardFourFrames.first(),
      loopFrames = standardFourFrames,
      loopFps = 5,
      defaultBackdrop = backdropShadowChaos,
      showcaseArchetypeTitle = "Chaos Spear Unit",
    ),
    IdleShowcaseSpec(
      characterId = "hero_slot_04",
      artStatus = IdleShowcaseArtStatus.PLACEHOLDER_PENDING_ARTWORK,
      atlasResourceName = null,
      atlasWidthPx = 0,
      atlasHeightPx = 0,
      staticFrameRect = null,
      loopFrames = emptyList(),
      loopFps = 0,
      defaultBackdrop = backdropPlaceholder,
      showcaseArchetypeTitle = "Prism Runner",
      placeholderNotice = "Artwork Pending · Placeholder Showcase",
    ),
    IdleShowcaseSpec(
      characterId = "hero_slot_05",
      artStatus = IdleShowcaseArtStatus.PLACEHOLDER_PENDING_ARTWORK,
      atlasResourceName = null,
      atlasWidthPx = 0,
      atlasHeightPx = 0,
      staticFrameRect = null,
      loopFrames = emptyList(),
      loopFps = 0,
      defaultBackdrop = backdropPlaceholder,
      showcaseArchetypeTitle = "Relay Matrix",
      placeholderNotice = "Artwork Pending · Placeholder Showcase",
    ),
    IdleShowcaseSpec(
      characterId = "hero_slot_06",
      artStatus = IdleShowcaseArtStatus.PLACEHOLDER_PENDING_ARTWORK,
      atlasResourceName = null,
      atlasWidthPx = 0,
      atlasHeightPx = 0,
      staticFrameRect = null,
      loopFrames = emptyList(),
      loopFps = 0,
      defaultBackdrop = backdropPlaceholder,
      showcaseArchetypeTitle = "Harmonic Conduit",
      placeholderNotice = "Artwork Pending · Placeholder Showcase",
    ),
  ).associateBy { it.characterId }

  fun registeredCharacterIds(): Set<String> = specsByCharacterId.keys

  fun productionCharacterIds(): Set<String> =
    specsByCharacterId.values.filter { it.isProductionArtwork }.map { it.characterId }.toSet()

  fun placeholderCharacterIds(): Set<String> =
    specsByCharacterId.values.filter { !it.isProductionArtwork }.map { it.characterId }.toSet()

  fun resolve(characterId: String): IdleShowcaseSpec =
    specsByCharacterId[characterId] ?: IdleShowcaseSpec(
      characterId = characterId,
      artStatus = IdleShowcaseArtStatus.PLACEHOLDER_PENDING_ARTWORK,
      atlasResourceName = null,
      atlasWidthPx = 0,
      atlasHeightPx = 0,
      staticFrameRect = null,
      loopFrames = emptyList(),
      loopFps = 0,
      defaultBackdrop = backdropPlaceholder,
      showcaseArchetypeTitle = "Field Operative",
      placeholderNotice = "Artwork Pending · Placeholder Showcase",
    )

  /**
   * Resolves the environmental backdrop for an Idle Banner showcase.
   * Shadow preserves his dark obsidian Chaos showcase backdrop; other heroes combine
   * their signature showcase backdrop with sector-aligned atmospheric art when assigned.
   */
  fun resolveBackdrop(characterId: String, environmentId: String?): IdleShowcaseBackdropSpec {
    val spec = resolve(characterId)
    if (!spec.isProductionArtwork) return spec.defaultBackdrop
    if (characterId == ChaosEmeraldCatalog.SHADOW_CHARACTER_ID) {
      return backdropShadowChaos
    }
    return when (environmentId) {
      "env_ruins" -> backdropRuins
      "env_industrial" -> backdropWorkshop
      "env_coast" -> backdropCoast
      else -> spec.defaultBackdrop
    }
  }

  /**
   * Validates all registered production showcase entries for positive dimensions,
   * non-empty loop frames, and strictly in-bounds frame rectangles.
   */
  fun validateAll(): List<String> {
    val errors = mutableListOf<String>()
    specsByCharacterId.values.forEach { spec ->
      when (spec.artStatus) {
        IdleShowcaseArtStatus.PRODUCTION_READY -> {
          if (spec.atlasResourceName.isNullOrBlank()) {
            errors += "${spec.characterId}: missing atlasResourceName"
          }
          if (spec.atlasWidthPx <= 0 || spec.atlasHeightPx <= 0) {
            errors += "${spec.characterId}: invalid atlas dimensions ${spec.atlasWidthPx}x${spec.atlasHeightPx}"
          }
          if (spec.staticFrameRect == null) {
            errors += "${spec.characterId}: missing staticFrameRect"
          }
          if (spec.loopFrames.isEmpty() || spec.loopFps <= 0) {
            errors += "${spec.characterId}: invalid loopFrames/loopFps"
          }
          val allRects = listOfNotNull(spec.staticFrameRect) + spec.loopFrames
          allRects.forEachIndexed { i, rect ->
            if (rect.width <= 0 || rect.height <= 0 ||
              rect.x < 0 || rect.y < 0 ||
              rect.x + rect.width > spec.atlasWidthPx ||
              rect.y + rect.height > spec.atlasHeightPx
            ) {
              errors += "${spec.characterId}: rect[$i]=$rect out of bounds ${spec.atlasWidthPx}x${spec.atlasHeightPx}"
            }
          }
          if (!spec.defaultBackdrop.hasProductionBackdropArt) {
            errors += "${spec.characterId}: production hero missing production backdrop art"
          }
        }
        IdleShowcaseArtStatus.PLACEHOLDER_PENDING_ARTWORK -> {
          if (spec.isProductionArtwork) {
            errors += "${spec.characterId}: placeholder hero falsely reported isProductionArtwork=true"
          }
        }
      }
    }
    return errors
  }
}
