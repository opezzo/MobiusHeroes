package com.example.ui.vfx

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.example.domain.animation.GlassVfxMotif
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Functional role bucket inferred from each glass PNG's filename or subfolder path.
 */
enum class GlassPngCategory {
  SHARD,
  CRACK_SHATTER,
  SLASH_ARC,
  STREAK_CHEVRON,
  SHIELD_PANE,
  RING_HALO,
  GLINT_FLARE,
  STATUS_ELEMENT,
  GENERIC,
}

/**
 * Decoded realistic glass PNG asset paired with a precomputed rim-only alpha mask
 * so rims can be dynamically color-tinted per character and attack without muddying
 * crystal interiors or bright white specular highlights.
 */
@Immutable
data class GlassPngTexture(
  val assetPath: String,
  val displayName: String,
  val category: GlassPngCategory,
  val baseBitmap: ImageBitmap,
  val rimMaskBitmap: ImageBitmap,
  val width: Int,
  val height: Int,
)

/**
 * Loaded collection of custom Glass VFX PNG assets from `assets/vfx/glass/`.
 */
@Immutable
data class GlassPngAssetBank(
  val allTextures: List<GlassPngTexture> = emptyList(),
  val byCategory: Map<GlassPngCategory, List<GlassPngTexture>> = emptyMap(),
) {
  val isEmpty: Boolean get() = allTextures.isEmpty()
  val count: Int get() = allTextures.size

  /**
   * Returns textures best suited for [motif], falling back to the full bank so
   * numbered assets (e.g. glass_01.png..glass_55.png) work out of the box.
   */
  fun texturesFor(motif: GlassVfxMotif): List<GlassPngTexture> {
    if (allTextures.isEmpty() || motif == GlassVfxMotif.NONE) return emptyList()
    val preferred = when (motif) {
      GlassVfxMotif.SLASH_CRESCENT -> listOf(GlassPngCategory.SLASH_ARC, GlassPngCategory.SHARD)
      GlassVfxMotif.CHEVRON_SURGE -> listOf(GlassPngCategory.STREAK_CHEVRON, GlassPngCategory.SHARD)
      GlassVfxMotif.ORBIT_SHATTER_VOLLEY -> listOf(GlassPngCategory.SHARD, GlassPngCategory.CRACK_SHATTER, GlassPngCategory.RING_HALO)
      GlassVfxMotif.S_RANK_PRISM_GLINT -> listOf(GlassPngCategory.GLINT_FLARE, GlassPngCategory.SHARD)
      GlassVfxMotif.HEX_GUARD_PANE -> listOf(GlassPngCategory.SHIELD_PANE, GlassPngCategory.CRACK_SHATTER)
      GlassVfxMotif.REFRACTION_GHOST -> listOf(GlassPngCategory.SHIELD_PANE, GlassPngCategory.STREAK_CHEVRON)
      GlassVfxMotif.IMPACT_SHARD_LIGHT,
      GlassVfxMotif.IMPACT_SHARD_HEAVY,
      GlassVfxMotif.IMPACT_SHARD_POWERFUL -> listOf(GlassPngCategory.CRACK_SHATTER, GlassPngCategory.SHARD)
      GlassVfxMotif.STATUS_BURNED,
      GlassVfxMotif.STATUS_POISONED,
      GlassVfxMotif.STATUS_FROZEN -> listOf(GlassPngCategory.STATUS_ELEMENT, GlassPngCategory.SHARD)
      GlassVfxMotif.SUPPORT_HALO -> listOf(GlassPngCategory.RING_HALO, GlassPngCategory.GLINT_FLARE)
      GlassVfxMotif.NONE -> emptyList()
    }
    val matched = preferred.flatMap { byCategory[it].orEmpty() }
    return if (matched.isNotEmpty()) matched else allTextures
  }

  /**
   * Returns a single hero overlay texture (e.g., shield pane, shatter crack, slash arc, ice shell)
   * when a dedicated category asset is available for [motif], or uses shard fragments only on
   * crystalline shatter/prism motifs where a centered shard reads cleanly.
   */
  fun heroOverlayFor(motif: GlassVfxMotif): GlassPngTexture? {
    val candidates = when (motif) {
      GlassVfxMotif.HEX_GUARD_PANE -> byCategory[GlassPngCategory.SHIELD_PANE]
      GlassVfxMotif.SLASH_CRESCENT -> byCategory[GlassPngCategory.SLASH_ARC]
      GlassVfxMotif.IMPACT_SHARD_LIGHT,
      GlassVfxMotif.IMPACT_SHARD_HEAVY,
      GlassVfxMotif.IMPACT_SHARD_POWERFUL -> byCategory[GlassPngCategory.CRACK_SHATTER]
      GlassVfxMotif.SUPPORT_HALO -> byCategory[GlassPngCategory.RING_HALO]
      GlassVfxMotif.S_RANK_PRISM_GLINT -> byCategory[GlassPngCategory.GLINT_FLARE]
      GlassVfxMotif.STATUS_FROZEN -> byCategory[GlassPngCategory.STATUS_ELEMENT]
      else -> null
    }
    if (!candidates.isNullOrEmpty()) return candidates.firstOrNull()
    return when (motif) {
      GlassVfxMotif.IMPACT_SHARD_HEAVY,
      GlassVfxMotif.IMPACT_SHARD_POWERFUL,
      GlassVfxMotif.STATUS_FROZEN -> texturesFor(motif).firstOrNull()
      else -> null
    }
  }
}

/**
 * Classifies a Glass VFX asset path into its functional [GlassPngCategory].
 */
fun classifyGlassPngPath(assetPath: String): GlassPngCategory {
  val lower = assetPath.lowercase()
  return when {
    lower.contains("crack") || lower.contains("shatter") || lower.contains("fracture") || lower.contains("web") ->
      GlassPngCategory.CRACK_SHATTER
    lower.contains("slash") || lower.contains("crescent") || lower.contains("arc") || lower.contains("swipe") ->
      GlassPngCategory.SLASH_ARC
    lower.contains("chevron") || lower.contains("streak") || lower.contains("speed") || lower.contains("trail") || lower.contains("dash") ->
      GlassPngCategory.STREAK_CHEVRON
    lower.contains("shield") || lower.contains("hex") || lower.contains("pane") || lower.contains("barrier") || lower.contains("guard") ->
      GlassPngCategory.SHIELD_PANE
    lower.contains("ring") || lower.contains("halo") || lower.contains("aura") || lower.contains("support") ->
      GlassPngCategory.RING_HALO
    lower.contains("glint") || lower.contains("spark") || lower.contains("flare") || lower.contains("star") || lower.contains("shine") ->
      GlassPngCategory.GLINT_FLARE
    lower.contains("ice") || lower.contains("frost") || lower.contains("frozen") ||
      lower.contains("burn") || lower.contains("ember") || lower.contains("fire") ||
      lower.contains("poison") || lower.contains("toxic") || lower.contains("drop") ->
      GlassPngCategory.STATUS_ELEMENT
    lower.contains("shard") || lower.contains("fragment") || lower.contains("splinter") || lower.contains("crystal") || lower.contains("prism") ->
      GlassPngCategory.SHARD
    else -> GlassPngCategory.GENERIC
  }
}

/**
 * If a supplied glass PNG has an opaque pure-white studio matte (all 4 corners R,G,B >= 248, A >= 248)
 * instead of baked alpha transparency, converts the white matte into realistic crystal glass alpha
 * while preserving beveled edges, internal micro-bubbles, and translucent shading.
 * Leaves already-transparent PNGs untouched.
 */
fun normalizeGlassAlphaIfWhiteMatte(source: Bitmap): Bitmap {
  val w = source.width
  val h = source.height
  if (w < 4 || h < 4) return source

  fun isOpaqueWhite(px: Int): Boolean {
    val a = (px ushr 24) and 0xFF
    val r = (px ushr 16) and 0xFF
    val g = (px ushr 8) and 0xFF
    val b = px and 0xFF
    return a >= 248 && r >= 248 && g >= 248 && b >= 248
  }

  val cornersOpaqueWhite =
    isOpaqueWhite(source.getPixel(0, 0)) &&
      isOpaqueWhite(source.getPixel(w - 1, 0)) &&
      isOpaqueWhite(source.getPixel(0, h - 1)) &&
      isOpaqueWhite(source.getPixel(w - 1, h - 1))
  if (!cornersOpaqueWhite) return source

  val pixels = IntArray(w * h)
  source.getPixels(pixels, 0, w, 0, 0, w, h)
  val out = IntArray(w * h)

  for (i in pixels.indices) {
    val px = pixels[i]
    val r = (px ushr 16) and 0xFF
    val g = (px ushr 8) and 0xFF
    val b = px and 0xFF
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val chroma = maxC - minC
    val darkness = 255 - ((r * 77 + g * 150 + b * 29) shr 8)
    // Preserve tinted crystal bevels (high chroma) & sculpted shadow facets (darkness)
    val glassAlpha = max(darkness * 2, chroma * 3).coerceIn(0, 255)
    if (glassAlpha < 10) {
      out[i] = 0
    } else {
      // Lift glass pixels toward crisp bright crystal so dark/light stages both glow cleanly
      val nr = min(255, (r * 0.55f + 115f).toInt())
      val ng = min(255, (g * 0.55f + 118f).toInt())
      val nb = min(255, (b * 0.55f + 122f).toInt())
      out[i] = (glassAlpha shl 24) or (nr shl 16) or (ng shl 8) or nb
    }
  }
  return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

/**
 * Builds a realistic rim-only alpha mask bitmap from a glass PNG once at load time.
 * Highlights pixels along thick sculpted transparency boundaries, chromatic crystal bevels,
 * and crisp edge-luminance ridges so character/attack color tints focus cleanly on glass rims
 * while leaving clear interiors transparent and peak specular highlights bright.
 */
fun extractGlassRimMask(source: Bitmap): Bitmap {
  val w = source.width
  val h = source.height
  val pixels = IntArray(w * h)
  source.getPixels(pixels, 0, w, 0, 0, w, h)
  val rimPixels = IntArray(w * h)

  fun alphaAt(x: Int, y: Int): Int {
    if (x < 0 || x >= w || y < 0 || y >= h) return 0
    return (pixels[y * w + x] ushr 24) and 0xFF
  }

  fun lumaAt(x: Int, y: Int): Int {
    if (x < 0 || x >= w || y < 0 || y >= h) return 0
    val px = pixels[y * w + x]
    val r = (px ushr 16) and 0xFF
    val g = (px ushr 8) and 0xFF
    val b = px and 0xFF
    return (r * 77 + g * 150 + b * 29) shr 8
  }

  val wideR = (min(w, h) / 48).coerceIn(2, 5)
  for (y in 0 until h) {
    val rowOffset = y * w
    for (x in 0 until w) {
      val idx = rowOffset + x
      val px = pixels[idx]
      val a = (px ushr 24) and 0xFF
      if (a < 10) {
        rimPixels[idx] = 0
        continue
      }

      // Detect crisp inner+outer beveled glass rim thickness scaled to asset resolution
      val minNearAlpha = min(
        min(alphaAt(x - 2, y), alphaAt(x + 2, y)),
        min(alphaAt(x, y - 2), alphaAt(x, y + 2)),
      )
      val minWideAlpha = if (wideR > 2) {
        min(
          min(alphaAt(x - wideR, y), alphaAt(x + wideR, y)),
          min(alphaAt(x, y - wideR), alphaAt(x, y + wideR)),
        )
      } else {
        minNearAlpha
      }
      val alphaEdge = max(
        (a - minNearAlpha).coerceIn(0, 255),
        (((a - minWideAlpha).coerceIn(0, 255)) * 7) / 10,
      )

      // Detect internal faceted glass bevel ridges via luminance gradient + natural teal/aqua rim chroma
      val r = (px ushr 16) and 0xFF
      val g = (px ushr 8) and 0xFF
      val b = px and 0xFF
      val chroma = max(r, max(g, b)) - min(r, min(g, b))
      val luma = lumaAt(x, y)
      val lumaDelta = max(
        abs(luma - lumaAt(x + 1, y)),
        abs(luma - lumaAt(x, y + 1)),
      )
      val bevelSignal = max(lumaDelta * 2, chroma * 2).coerceIn(0, 255)

      // Combine rim + bevel ridge while keeping solid transparent interiors clean
      val rimAlpha = max(alphaEdge, (bevelSignal * a) / 255)
        .coerceIn(0, a)
      rimPixels[idx] = (rimAlpha shl 24) or 0x00FFFFFF
    }
  }

  return Bitmap.createBitmap(rimPixels, w, h, Bitmap.Config.ARGB_8888)
}

/**
 * Builds a subtle glass-body color filter that lightly harmonizes translucent glass interiors
 * toward [tint] while preserving crisp white specular highlights.
 */
fun buildGlassBodyColorFilter(tint: Color, strength: Float = 0.24f): ColorFilter {
  val s = strength.coerceIn(0f, 0.65f)
  val inv = 1f - s
  val matrix = ColorMatrix(
    floatArrayOf(
      inv + tint.red * s, 0f, 0f, 0f, tint.red * s * 28f,
      0f, inv + tint.green * s, 0f, 0f, tint.green * s * 28f,
      0f, 0f, inv + tint.blue * s, 0f, tint.blue * s * 28f,
      0f, 0f, 0f, 1f, 0f,
    ),
  )
  return ColorFilter.colorMatrix(matrix)
}

/**
 * Asset manager loader & memory cache for `app/src/main/assets/vfx/glass/`.
 */
object GlassPngAssetLoader {
  const val ROOT_ASSET_DIR = "vfx/glass"
  private const val MAX_DECODE_DIMENSION = 256

  @Volatile
  private var cachedBank: GlassPngAssetBank? = null

  fun peekCachedBank(): GlassPngAssetBank? = cachedBank

  fun clearCache() {
    cachedBank = null
  }

  /**
   * Scans `assets/vfx/glass` recursively for `.png` / `.webp` glass VFX sprites, decodes them
   * cleanly downsampled to <= 256px for 60 FPS mobile budgets, and precomputes rim masks.
   */
  suspend fun loadBank(context: Context): GlassPngAssetBank {
    cachedBank?.let { return it }
    return withContext(Dispatchers.IO) {
      cachedBank?.let { return@withContext it }
      val appContext = context.applicationContext
      val discoveredPaths = mutableListOf<String>()
      collectAssetFiles(appContext, ROOT_ASSET_DIR, discoveredPaths)
      discoveredPaths.sort()

      val textures = discoveredPaths.mapNotNull { path ->
        decodeGlassTexture(appContext, path)
      }
      val bank = GlassPngAssetBank(
        allTextures = textures,
        byCategory = textures.groupBy { it.category },
      )
      cachedBank = bank
      bank
    }
  }

  private fun collectAssetFiles(context: Context, dir: String, out: MutableList<String>) {
    val entries = try {
      context.assets.list(dir) ?: emptyArray()
    } catch (_: Exception) {
      emptyArray()
    }
    for (entry in entries) {
      val fullPath = if (dir.isEmpty()) entry else "$dir/$entry"
      val lower = entry.lowercase()
      if (lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
        out.add(fullPath)
      } else if (!entry.contains('.')) {
        collectAssetFiles(context, fullPath, out)
      }
    }
  }

  private fun decodeGlassTexture(context: Context, assetPath: String): GlassPngTexture? {
    return try {
      val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, boundsOpts) }
      val rawW = boundsOpts.outWidth
      val rawH = boundsOpts.outHeight
      if (rawW <= 0 || rawH <= 0) return null

      var sampleSize = 1
      while (max(rawW / sampleSize, rawH / sampleSize) > MAX_DECODE_DIMENSION) {
        sampleSize *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val rawBitmap = context.assets.open(assetPath).use {
        BitmapFactory.decodeStream(it, null, decodeOpts)
      } ?: return null

      val bitmap = normalizeGlassAlphaIfWhiteMatte(rawBitmap)
      val rimMask = extractGlassRimMask(bitmap)
      val fileName = assetPath.substringAfterLast('/').substringBeforeLast('.')
      GlassPngTexture(
        assetPath = assetPath,
        displayName = fileName,
        category = classifyGlassPngPath(assetPath),
        baseBitmap = bitmap.asImageBitmap(),
        rimMaskBitmap = rimMask.asImageBitmap(),
        width = bitmap.width,
        height = bitmap.height,
      )
    } catch (_: Exception) {
      null
    }
  }
}

/**
 * Composable helper that asynchronously loads and remembers the [GlassPngAssetBank] from assets.
 */
@Composable
fun rememberGlassPngAssetBank(): GlassPngAssetBank {
  val context = LocalContext.current
  var bank by remember { mutableStateOf(GlassPngAssetLoader.peekCachedBank() ?: GlassPngAssetBank()) }
  LaunchedEffect(context) {
    if (bank.isEmpty) {
      bank = GlassPngAssetLoader.loadBank(context)
    }
  }
  return bank
}
