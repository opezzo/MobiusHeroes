package com.example.ui.animation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.domain.animation.AnimationClipSpec
import com.example.domain.animation.CharacterSpriteManifest
import com.example.domain.animation.ClipArtStatus
import com.example.domain.animation.FrameRect
import com.example.domain.animation.SpritePivot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

/**
 * Decoded, pixel-accurate sprite atlas held in memory for nearest-neighbor slicing.
 */
@Immutable
data class LoadedSpriteAtlas(
  val resourceName: String,
  val bitmap: ImageBitmap,
  val width: Int = bitmap.width,
  val height: Int = bitmap.height,
  val sizeKb: Int = ((width.toLong() * height.toLong() * 4L) / 1024L).toInt().coerceAtLeast(1),
)

/**
 * Explicit failure codes explaining why an atlas clip fell back to the procedural sprite.
 */
enum class SpriteAtlasValidationFailure {
  MISSING_MANIFEST,
  MISSING_ATLAS_RESOURCE_NAME,
  ATLAS_LOAD_FAILED,
  MISSING_CLIP,
  CLIP_NOT_PACKED,
  INVALID_FRAME_COUNT,
  INVALID_FPS,
  FRAME_COUNT_MISMATCH,
  INVALID_ATLAS_DIMENSIONS,
  NON_POSITIVE_FRAME_RECT,
  OUT_OF_BOUNDS_FRAME_RECT,
}

/**
 * Result of validating a manifest clip against a loaded sprite atlas bitmap.
 */
sealed interface SpriteClipResolution {
  data class Ready(
    val atlas: LoadedSpriteAtlas,
    val clip: AnimationClipSpec,
  ) : SpriteClipResolution {
    fun frameIndexAt(elapsedMs: Long): Int = clip.frameIndexAt(elapsedMs)

    fun frameRectAt(elapsedMs: Long): FrameRect {
      val idx = frameIndexAt(elapsedMs).coerceIn(0, clip.frames.lastIndex)
      return clip.frames[idx]
    }
  }

  data class Unavailable(
    val reason: SpriteAtlasValidationFailure,
  ) : SpriteClipResolution
}

/**
 * Aspect-ratio-preserving nearest-neighbor draw geometry computed for one sprite frame.
 */
@Immutable
data class SpriteFrameDrawSpec(
  val srcOffset: IntOffset,
  val srcSize: IntSize,
  val dstOffset: IntOffset,
  val dstSize: IntSize,
  val filterQuality: FilterQuality = FilterQuality.None,
)

/**
 * Snapshot emitted when a sprite frame is drawn (used by diagnostics and tests).
 */
@Immutable
data class SpriteRenderedFrameInfo(
  val characterId: String,
  val clipId: String,
  val frameIndex: Int,
  val frameRect: FrameRect,
  val filterQuality: FilterQuality,
  val atlasResourceName: String,
)

/**
 * Validates that [manifest], [clipOrAliasId], and [atlas] are complete, well-formed,
 * and every frame rectangle fits strictly inside the decoded atlas pixel bounds.
 */
fun validateAndResolveClip(
  manifest: CharacterSpriteManifest?,
  clipOrAliasId: String,
  atlas: LoadedSpriteAtlas?,
): SpriteClipResolution {
  if (manifest == null) {
    return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.MISSING_MANIFEST)
  }
  val clip = manifest.resolveClip(clipOrAliasId)
  val resourceName = manifest.resolveAtlasResourceName(clipOrAliasId)
  if (resourceName.isNullOrBlank()) {
    return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.MISSING_ATLAS_RESOURCE_NAME)
  }
  if (clip == null) {
    return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.MISSING_CLIP)
  }

  if (clip.artStatus != ClipArtStatus.PACKED_ATLAS) {
    return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.CLIP_NOT_PACKED)
  }
  if (clip.frameCount <= 0) {
    return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.INVALID_FRAME_COUNT)
  }
  if (clip.fps <= 0) {
    return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.INVALID_FPS)
  }
  if (clip.frames.size != clip.frameCount) {
    return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.FRAME_COUNT_MISMATCH)
  }
  if (atlas == null) {
    return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.ATLAS_LOAD_FAILED)
  }
  val sanitizedExpected = AndroidDrawableAtlasSource.sanitizeResourceName(resourceName)
  val sanitizedLoaded = AndroidDrawableAtlasSource.sanitizeResourceName(atlas.resourceName)
  if (
    atlas.resourceName != "inline_atlas" &&
    sanitizedExpected != null &&
    sanitizedLoaded != null &&
    sanitizedLoaded != sanitizedExpected
  ) {
    return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.ATLAS_LOAD_FAILED)
  }
  if (atlas.width <= 0 || atlas.height <= 0) {
    return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.INVALID_ATLAS_DIMENSIONS)
  }

  val atlasWidth = atlas.width.toLong()
  val atlasHeight = atlas.height.toLong()
  for (rect in clip.frames) {
    if (rect.width <= 0 || rect.height <= 0) {
      return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.NON_POSITIVE_FRAME_RECT)
    }
    val right = rect.x.toLong() + rect.width.toLong()
    val bottom = rect.y.toLong() + rect.height.toLong()
    if (rect.x < 0 || rect.y < 0 || right > atlasWidth || bottom > atlasHeight) {
      return SpriteClipResolution.Unavailable(SpriteAtlasValidationFailure.OUT_OF_BOUNDS_FRAME_RECT)
    }
  }

  return SpriteClipResolution.Ready(atlas = atlas, clip = clip)
}

/**
 * Computes destination bounds inside a canvas of [canvasWidthPx] x [canvasHeightPx] that
 * preserve the frame's exact aspect ratio (no stretching or warping), honor [pivot]
 * (default bottom-center `(0.5, 1.0)`), and always lock to [FilterQuality.None].
 */
fun computeNearestNeighborDrawSpec(
  canvasWidthPx: Float,
  canvasHeightPx: Float,
  frameRect: FrameRect,
  pivot: SpritePivot = SpritePivot(),
): SpriteFrameDrawSpec {
  val safeCanvasW = canvasWidthPx.coerceAtLeast(1f)
  val safeCanvasH = canvasHeightPx.coerceAtLeast(1f)
  val srcW = frameRect.width.coerceAtLeast(1)
  val srcH = frameRect.height.coerceAtLeast(1)

  val scale = minOf(safeCanvasW / srcW.toFloat(), safeCanvasH / srcH.toFloat())
  val dstW = (srcW * scale).roundToInt().coerceAtLeast(1)
  val dstH = (srcH * scale).roundToInt().coerceAtLeast(1)
  val dstX = ((safeCanvasW - dstW) * pivot.x.coerceIn(0f, 1f)).roundToInt()
  val dstY = ((safeCanvasH - dstH) * pivot.y.coerceIn(0f, 1f)).roundToInt()

  return SpriteFrameDrawSpec(
    srcOffset = IntOffset(frameRect.x, frameRect.y),
    srcSize = IntSize(srcW, srcH),
    dstOffset = IntOffset(dstX, dstY),
    dstSize = IntSize(dstW, dstH),
    filterQuality = FilterQuality.None,
  )
}

/**
 * Source strategy for decoding a sprite atlas bitmap from a manifest resource name.
 * Defaults to [AndroidDrawableAtlasSource] and can be substituted in tests without
 * bundling synthetic images into production Android resources.
 */
fun interface SpriteAtlasBitmapSource {
  fun decodeAtlasBitmap(context: Context, resourceName: String): ImageBitmap?
}

/**
 * Default Android drawable resolver and pixel-exact bitmap decoder (API 24+ safe).
 * Decodes with `inScaled = false` so frame rectangles map 1:1 to source pixels.
 */
object AndroidDrawableAtlasSource : SpriteAtlasBitmapSource {
  private val validResourceNameRegex = Regex("^[a-z0-9_]+$")

  /**
   * Normalizes an atlas resource name (trimming whitespace, optional `drawable/` prefix,
   * and optional `.png`/`.webp` extension) and rejects malformed identifiers safely.
   */
  fun sanitizeResourceName(rawName: String?): String? {
    val trimmed = rawName?.trim()?.lowercase().orEmpty()
    if (trimmed.isEmpty()) return null
    val withoutPrefix = trimmed.removePrefix("drawable/").removePrefix("@drawable/")
    val withoutExt = withoutPrefix
      .removeSuffix(".png")
      .removeSuffix(".webp")
    return withoutExt.takeIf { validResourceNameRegex.matches(it) }
  }

  /**
   * Resolves [atlasResourceName] to an Android drawable resource ID, or `0` if unavailable.
   */
  @DrawableRes
  fun resolveDrawableResId(context: Context, atlasResourceName: String?): Int {
    val cleanName = sanitizeResourceName(atlasResourceName) ?: return 0
    return try {
      context.resources.getIdentifier(cleanName, "drawable", context.packageName)
    } catch (_: Exception) {
      0
    }
  }

  override fun decodeAtlasBitmap(context: Context, resourceName: String): ImageBitmap? {
    val resId = resolveDrawableResId(context, resourceName)
    if (resId == 0) return null
    return try {
      val options = BitmapFactory.Options().apply {
        inScaled = false
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      BitmapFactory.decodeResource(context.resources, resId, options)?.asImageBitmap()
    } catch (_: OutOfMemoryError) {
      null
    } catch (_: Exception) {
      null
    }
  }
}

/**
 * Memory-bounded LRU cache and lifecycle-friendly loader for decoded sprite atlases.
 * Avoids repeated decoding across Compose recompositions and caches negative misses safely.
 */
class SpriteAtlasRepository(
  private val bitmapSource: SpriteAtlasBitmapSource = AndroidDrawableAtlasSource,
  maxCacheSizeKb: Int = DEFAULT_MAX_CACHE_KB,
) {
  private val cacheLock = Any()
  private val bitmapCache = object : LruCache<String, LoadedSpriteAtlas>(maxCacheSizeKb.coerceAtLeast(64)) {
    override fun sizeOf(key: String, value: LoadedSpriteAtlas): Int = value.sizeKb
  }
  private val missingKeys = ConcurrentHashMap.newKeySet<String>()
  private val decodeAttemptCounter = AtomicInteger(0)
  private val cacheHitCounter = AtomicInteger(0)

  val decodeAttempts: Int get() = decodeAttemptCounter.get()
  val cacheHits: Int get() = cacheHitCounter.get()

  /**
   * Returns a cached atlas synchronously if already decoded, without performing I/O.
   */
  fun getCached(resourceName: String?): LoadedSpriteAtlas? {
    val key = AndroidDrawableAtlasSource.sanitizeResourceName(resourceName) ?: return null
    val cached = synchronized(cacheLock) { bitmapCache.get(key) }
    if (cached != null) {
      cacheHitCounter.incrementAndGet()
    }
    return cached
  }

  /**
   * Synchronous load/cache lookup (intended for background dispatchers and unit tests).
   */
  fun loadAtlasSync(context: Context, resourceName: String?): LoadedSpriteAtlas? {
    val key = AndroidDrawableAtlasSource.sanitizeResourceName(resourceName) ?: return null
    synchronized(cacheLock) {
      bitmapCache.get(key)?.let { hit ->
        cacheHitCounter.incrementAndGet()
        return hit
      }
    }
    if (missingKeys.contains(key)) {
      return null
    }

    decodeAttemptCounter.incrementAndGet()
    val decoded = bitmapSource.decodeAtlasBitmap(context.applicationContext, key)
    if (decoded == null || decoded.width <= 0 || decoded.height <= 0) {
      missingKeys.add(key)
      return null
    }

    val loaded = LoadedSpriteAtlas(resourceName = key, bitmap = decoded)
    synchronized(cacheLock) {
      bitmapCache.put(key, loaded)
    }
    return loaded
  }

  /**
   * Lifecycle-safe suspend loader executing bitmap decoding off the main thread.
   */
  suspend fun loadAtlas(context: Context, resourceName: String?): LoadedSpriteAtlas? {
    val key = AndroidDrawableAtlasSource.sanitizeResourceName(resourceName) ?: return null
    getCached(key)?.let { return it }
    if (missingKeys.contains(key)) return null
    val appContext = context.applicationContext
    return withContext(Dispatchers.IO) {
      loadAtlasSync(appContext, key)
    }
  }

  /**
   * Clears both cached bitmaps and negative-miss entries.
   */
  fun clearCache() {
    synchronized(cacheLock) {
      bitmapCache.evictAll()
    }
    missingKeys.clear()
  }

  companion object {
    const val DEFAULT_MAX_CACHE_KB: Int = 48 * 1024 // 48 MB pixel-atlas budget (holds multi-atlas Wave 1 concurrently)
  }
}

/**
 * Shared production atlas repository cached across screens, overridable in Compose tests
 * via [LocalSpriteAtlasRepository].
 */
val DefaultSpriteAtlasRepository: SpriteAtlasRepository = SpriteAtlasRepository()

val LocalSpriteAtlasRepository = staticCompositionLocalOf { DefaultSpriteAtlasRepository }

/**
 * Lifecycle-aware Compose state hook that resolves and caches a manifest's sprite atlas
 * without re-decoding during ordinary recompositions.
 */
@Composable
fun rememberSpriteAtlas(
  atlasResourceName: String?,
  repository: SpriteAtlasRepository = LocalSpriteAtlasRepository.current,
): LoadedSpriteAtlas? {
  val context = LocalContext.current
  val sanitizedKey = remember(atlasResourceName) {
    AndroidDrawableAtlasSource.sanitizeResourceName(atlasResourceName)
  }

  var loadedAtlas by remember(sanitizedKey, repository) {
    mutableStateOf(repository.getCached(sanitizedKey))
  }

  LaunchedEffect(sanitizedKey, repository) {
    if (sanitizedKey == null) {
      loadedAtlas = null
      return@LaunchedEffect
    }
    val cached = repository.getCached(sanitizedKey)
    if (cached != null) {
      loadedAtlas = cached
    } else {
      loadedAtlas = repository.loadAtlas(context, sanitizedKey)
    }
  }

  return loadedAtlas
}
