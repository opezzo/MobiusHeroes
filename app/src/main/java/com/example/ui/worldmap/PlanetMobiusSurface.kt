package com.example.ui.worldmap

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Self-contained orthographic vector geography and surface renderer for Planet Mobius.
 *
 * Uses the exact same spherical orthographic projection as [PlanetProjection.project]
 * so all continents, islands, biome overlays, polar caps, and meridians rotate in
 * mathematical lockstep with the 45 canonical Planet Mobius markers—with zero external
 * bitmap or drawable resource dependencies.
 */
internal object PlanetMobiusSurface {

  private const val DEG_TO_RAD = (PI / 180.0).toFloat()

  internal data class GeoPoint(val latDeg: Float, val lonDeg: Float)

  internal data class LandmassPolygon(
    val id: String,
    val vertices: List<GeoPoint>,
    val fillColor: Color,
    val shoreColor: Color? = null,
    val shallowWaterColor: Color? = null,
    val drawCoastline: Boolean = true,
  )

  private data class Vec3(val x: Float, val y: Float, val z: Float)

  // Palette anchored to Mobius' sunlit sapphire oceans, lush emerald continents,
  // golden coastlines, desert canyons, alpine highlands, volcanic ridges, and polar ice.
  private val OceanCenter = Color(0xFF1986EE)
  private val OceanMid = Color(0xFF0E6BD8)
  private val OceanDeep = Color(0xFF084B9E)
  private val ShallowWater = Color(0xFF39C9F2)
  private val SandyCoast = Color(0xFFEBD48A)
  private val EmeraldLush = Color(0xFF28B45B)
  private val EmeraldBright = Color(0xFF3CC96A)
  private val JungleDeep = Color(0xFF1A8F4B)
  private val HighlandSage = Color(0xFF56A84C)
  private val CanyonOchre = Color(0xFFD99345)
  private val DesertGold = Color(0xFFE7BA5C)
  private val VolcanicBasalt = Color(0xFF4A3B42)
  private val VolcanicEmber = Color(0xFFD94A2B)
  private val IndustrialSlate = Color(0xFF596E82)
  private val PolarSnow = Color(0xFFEAF7FF)
  private val IceCapPeak = Color(0xFFDDF3FF)
  private val CrystalTeal = Color(0xFF43C9BA)

  /**
   * Primary continents & major islands aligned directly underneath the 6 canonical
   * Planet Mobius region clusters in [com.example.domain.world.MobiusLocationCatalog].
   */
  internal val primaryLandmasses: List<LandmassPolygon> = listOf(
    // 1. Frontier & Central Heartland Continent
    //    Hosts Frontier Coast (6,-18), Canyon Run (-8,24), Bridge (34,-18),
    //    Sky Base (44,12), Electric Egg (40,36), Jungle (-28,10),
    //    Sleeping Egg (-36,-8), Mecha Green Hill (-34,-36), Yellow Desert (-26,44)
    LandmassPolygon(
      id = "central_frontier_continent",
      vertices = listOf(
        GeoPoint(49f, 4f),
        GeoPoint(51f, 22f),
        GeoPoint(46f, 40f),
        GeoPoint(34f, 47f),
        GeoPoint(18f, 38f),
        GeoPoint(5f, 36f),
        GeoPoint(-8f, 44f),
        GeoPoint(-22f, 52f),
        GeoPoint(-34f, 48f),
        GeoPoint(-37f, 26f),
        GeoPoint(-42f, 6f),
        GeoPoint(-44f, -14f),
        GeoPoint(-42f, -38f),
        GeoPoint(-29f, -44f),
        GeoPoint(-16f, -30f),
        GeoPoint(-6f, -26f),
        GeoPoint(8f, -29f),
        GeoPoint(24f, -28f),
        GeoPoint(39f, -25f),
        GeoPoint(44f, -10f),
      ),
      fillColor = EmeraldLush,
      shoreColor = SandyCoast,
      shallowWaterColor = ShallowWater,
    ),

    // 2. South Island / Classic Sonic Mainland
    //    Hosts Green Hill (18,-52), Spring Yard (28,-38), Marble (-4,-72),
    //    Labyrinth (-24,-60), Star Light (12,-88), Scrap Brain (-16,-98)
    LandmassPolygon(
      id = "south_island_classic",
      vertices = listOf(
        GeoPoint(35f, -42f),
        GeoPoint(28f, -32f),
        GeoPoint(14f, -40f),
        GeoPoint(-4f, -48f),
        GeoPoint(-22f, -51f),
        GeoPoint(-33f, -62f),
        GeoPoint(-27f, -84f),
        GeoPoint(-22f, -104f),
        GeoPoint(-6f, -105f),
        GeoPoint(12f, -97f),
        GeoPoint(24f, -84f),
        GeoPoint(28f, -64f),
      ),
      fillColor = EmeraldBright,
      shoreColor = SandyCoast,
      shallowWaterColor = ShallowWater,
    ),

    // 2b. Blue Marine Southern Atoll (-40,-78)
    LandmassPolygon(
      id = "blue_marine_atoll",
      vertices = listOf(
        GeoPoint(-35f, -76f),
        GeoPoint(-38f, -68f),
        GeoPoint(-45f, -72f),
        GeoPoint(-47f, -84f),
        GeoPoint(-41f, -89f),
        GeoPoint(-35f, -84f),
      ),
      fillColor = CrystalTeal,
      shoreColor = SandyCoast,
      shallowWaterColor = ShallowWater,
    ),

    // 3. West Side Island / Sonic 2 Continent
    //    Hosts Emerald Hill (24,54), Aquatic Ruin (-4,64), Oil Ocean (-28,70),
    //    Chemical Plant (16,78), Hill Top (38,84), Casino Night (28,94),
    //    Mystic Cave (-12,106), Metropolis (12,116)
    LandmassPolygon(
      id = "west_side_continent",
      vertices = listOf(
        GeoPoint(44f, 74f),
        GeoPoint(45f, 94f),
        GeoPoint(33f, 108f),
        GeoPoint(20f, 121f),
        GeoPoint(4f, 122f),
        GeoPoint(-14f, 114f),
        GeoPoint(-24f, 98f),
        GeoPoint(-34f, 78f),
        GeoPoint(-34f, 62f),
        GeoPoint(-18f, 56f),
        GeoPoint(-2f, 55f),
        GeoPoint(16f, 47f),
        GeoPoint(31f, 51f),
        GeoPoint(37f, 62f),
      ),
      fillColor = EmeraldLush,
      shoreColor = SandyCoast,
      shallowWaterColor = ShallowWater,
    ),

    // 3b. Red Volcano Island (-38, 94)
    LandmassPolygon(
      id = "red_volcano_island",
      vertices = listOf(
        GeoPoint(-31f, 92f),
        GeoPoint(-34f, 103f),
        GeoPoint(-43f, 103f),
        GeoPoint(-46f, 92f),
        GeoPoint(-41f, 84f),
        GeoPoint(-34f, 85f),
      ),
      fillColor = VolcanicBasalt,
      shoreColor = Color(0xFF9C7B63),
      shallowWaterColor = ShallowWater,
    ),

    // 4. Angel Island Continent
    //    Hosts Angel Island (26,-138), Hydrocity (8,-122), Marble Garden (12,-150),
    //    Carnival Night (28,-114), Ice Cap (48,-132), Launch Base (24,-162),
    //    Mushroom Hill (-6,-146), Flying Battery (36,-124), Sandopolis (-14,-164),
    //    Lava Reef (-28,-142), Hidden Palace (-18,-128), Sky Sanctuary (40,-152)
    LandmassPolygon(
      id = "angel_island_continent",
      vertices = listOf(
        GeoPoint(54f, -134f),
        GeoPoint(47f, -118f),
        GeoPoint(34f, -108f),
        GeoPoint(14f, -113f),
        GeoPoint(-2f, -116f),
        GeoPoint(-22f, -120f),
        GeoPoint(-34f, -136f),
        GeoPoint(-32f, -156f),
        GeoPoint(-18f, -172f),
        GeoPoint(2f, -170f),
        GeoPoint(22f, -171f),
        GeoPoint(38f, -162f),
        GeoPoint(49f, -150f),
      ),
      fillColor = EmeraldBright,
      shoreColor = SandyCoast,
      shallowWaterColor = ShallowWater,
    ),

    // 5. Eastern Frontier & 8-Bit Archipelago
    //    Hosts Gigalopolis (-4,128), Gimmick Mountain (20,134), Underground (-22,138),
    //    Sky High (36,146), Aqua Lake (12,158), Scrambled Egg (-6,168), Turquoise Hill (26,172)
    LandmassPolygon(
      id = "eastern_archipelago_main",
      vertices = listOf(
        GeoPoint(43f, 144f),
        GeoPoint(38f, 162f),
        GeoPoint(32f, 178f),
        GeoPoint(16f, 178f),
        GeoPoint(-2f, 175f),
        GeoPoint(-16f, 168f),
        GeoPoint(-20f, 152f),
        GeoPoint(-29f, 140f),
        GeoPoint(-24f, 127f),
        GeoPoint(-6f, 122f),
        GeoPoint(14f, 126f),
        GeoPoint(31f, 130f),
      ),
      fillColor = EmeraldLush,
      shoreColor = SandyCoast,
      shallowWaterColor = ShallowWater,
    ),

    // 5b. Crystal Egg Southern Isle (-36, 154)
    LandmassPolygon(
      id = "crystal_egg_isle",
      vertices = listOf(
        GeoPoint(-30f, 152f),
        GeoPoint(-33f, 163f),
        GeoPoint(-42f, 162f),
        GeoPoint(-43f, 149f),
        GeoPoint(-36f, 145f),
      ),
      fillColor = CrystalTeal,
      shoreColor = SandyCoast,
      shallowWaterColor = ShallowWater,
    ),
  )

  /**
   * Layered interior biome detail polygons (deserts, canyons, highland ridges,
   * jungles, volcanic peaks, industrial sectors, and polar caps) that sit cleanly
   * over the base continents without altering silhouette clarity.
   */
  internal val biomeOverlays: List<LandmassPolygon> = listOf(
    // Canyon Run & Yellow Desert interior
    LandmassPolygon(
      id = "biome_canyon_desert",
      vertices = listOf(
        GeoPoint(2f, 16f),
        GeoPoint(-2f, 34f),
        GeoPoint(-18f, 48f),
        GeoPoint(-31f, 45f),
        GeoPoint(-31f, 26f),
        GeoPoint(-16f, 12f),
      ),
      fillColor = CanyonOchre,
      drawCoastline = false,
    ),
    LandmassPolygon(
      id = "biome_yellow_desert_core",
      vertices = listOf(
        GeoPoint(-16f, 32f),
        GeoPoint(-21f, 47f),
        GeoPoint(-31f, 44f),
        GeoPoint(-29f, 32f),
      ),
      fillColor = DesertGold,
      drawCoastline = false,
    ),
    // Southern Jungle & Frontier Coast lush foliage
    LandmassPolygon(
      id = "biome_central_jungle",
      vertices = listOf(
        GeoPoint(-18f, -24f),
        GeoPoint(-20f, 12f),
        GeoPoint(-34f, 16f),
        GeoPoint(-39f, -10f),
        GeoPoint(-36f, -34f),
      ),
      fillColor = JungleDeep,
      drawCoastline = false,
    ),
    // Northern Bridge / Sky Base highlands
    LandmassPolygon(
      id = "biome_northern_highlands",
      vertices = listOf(
        GeoPoint(44f, -4f),
        GeoPoint(46f, 24f),
        GeoPoint(36f, 34f),
        GeoPoint(26f, 12f),
        GeoPoint(31f, -14f),
      ),
      fillColor = HighlandSage,
      drawCoastline = false,
    ),
    // Scrap Brain western industrial cape
    LandmassPolygon(
      id = "biome_scrap_brain",
      vertices = listOf(
        GeoPoint(4f, -94f),
        GeoPoint(-8f, -84f),
        GeoPoint(-22f, -90f),
        GeoPoint(-20f, -102f),
        GeoPoint(-6f, -102f),
      ),
      fillColor = IndustrialSlate,
      drawCoastline = false,
    ),
    // Hill Top ridge & Chemical Plant / Metropolis highlands on West Side
    LandmassPolygon(
      id = "biome_hill_top",
      vertices = listOf(
        GeoPoint(41f, 76f),
        GeoPoint(41f, 94f),
        GeoPoint(28f, 98f),
        GeoPoint(25f, 76f),
      ),
      fillColor = HighlandSage,
      drawCoastline = false,
    ),
    // Red Volcano glowing caldera
    LandmassPolygon(
      id = "biome_red_volcano_caldera",
      vertices = listOf(
        GeoPoint(-35f, 92f),
        GeoPoint(-37f, 98f),
        GeoPoint(-42f, 96f),
        GeoPoint(-40f, 89f),
      ),
      fillColor = VolcanicEmber,
      drawCoastline = false,
    ),
    // Angel Island Ice Cap snow peak
    LandmassPolygon(
      id = "biome_ice_cap",
      vertices = listOf(
        GeoPoint(53f, -135f),
        GeoPoint(49f, -122f),
        GeoPoint(40f, -126f),
        GeoPoint(41f, -144f),
        GeoPoint(49f, -146f),
      ),
      fillColor = IceCapPeak,
      drawCoastline = false,
    ),
    // Angel Island Sandopolis dunes
    LandmassPolygon(
      id = "biome_sandopolis",
      vertices = listOf(
        GeoPoint(-4f, -164f),
        GeoPoint(-8f, -152f),
        GeoPoint(-22f, -154f),
        GeoPoint(-22f, -168f),
      ),
      fillColor = DesertGold,
      drawCoastline = false,
    ),
    // Angel Island Lava Reef volcanic ridge
    LandmassPolygon(
      id = "biome_lava_reef",
      vertices = listOf(
        GeoPoint(-20f, -146f),
        GeoPoint(-20f, -130f),
        GeoPoint(-31f, -136f),
        GeoPoint(-30f, -150f),
      ),
      fillColor = VolcanicBasalt,
      drawCoastline = false,
    ),
    LandmassPolygon(
      id = "biome_lava_reef_ember",
      vertices = listOf(
        GeoPoint(-24f, -143f),
        GeoPoint(-24f, -135f),
        GeoPoint(-29f, -139f),
      ),
      fillColor = VolcanicEmber,
      drawCoastline = false,
    ),
    // Eastern Archipelago Gimmick Mountain / Sky High green massif
    LandmassPolygon(
      id = "biome_eastern_mountains",
      vertices = listOf(
        GeoPoint(36f, 142f),
        GeoPoint(32f, 160f),
        GeoPoint(14f, 154f),
        GeoPoint(16f, 134f),
      ),
      fillColor = HighlandSage,
      drawCoastline = false,
    ),
    // North Polar Ice Shelf
    LandmassPolygon(
      id = "polar_cap_north",
      vertices = buildPolarRing(baseLatDeg = 71f, waveAmpDeg = 3.5f, isNorth = true),
      fillColor = PolarSnow,
      drawCoastline = false,
    ),
    // South Polar Ice Shelf
    LandmassPolygon(
      id = "polar_cap_south",
      vertices = buildPolarRing(baseLatDeg = -72f, waveAmpDeg = 3.2f, isNorth = false),
      fillColor = PolarSnow,
      drawCoastline = false,
    ),
  )

  private fun buildPolarRing(
    baseLatDeg: Float,
    waveAmpDeg: Float,
    isNorth: Boolean,
  ): List<GeoPoint> {
    val steps = 24
    return (0 until steps).map { idx ->
      val lon = -180f + (idx.toFloat() / steps) * 360f
      val wave = sin(idx * 0.9f) * waveAmpDeg + cos(idx * 1.7f) * (waveAmpDeg * 0.45f)
      val lat = if (isNorth) {
        (baseLatDeg + wave).coerceIn(64f, 84f)
      } else {
        (baseLatDeg - wave).coerceIn(-84f, -64f)
      }
      GeoPoint(latDeg = lat, lonDeg = lon)
    }
  }

  /**
   * Draws Planet Mobius' rotating oceans, shallow shelves, golden shorelines, continents,
   * biome regions, polar caps, and rotating longitude meridians inside the clipped sphere.
   */
  fun DrawScope.drawPlanetSurface(
    centerX: Float,
    centerY: Float,
    radiusPx: Float,
    centerLonDeg: Float,
    centerLatDeg: Float,
  ) {
    // Rich luminous Mobius ocean sphere gradient (sunlit upper-left to deep pelagic rim)
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(OceanCenter, OceanMid, OceanDeep),
        center = Offset(centerX - radiusPx * 0.24f, centerY - radiusPx * 0.24f),
        radius = radiusPx * 1.28f,
      ),
      radius = radiusPx,
      center = Offset(centerX, centerY),
    )

    // Subtle rotating meridian arcs so ocean stretches convey smooth spherical rotation
    drawRotatingMeridians(
      centerX = centerX,
      centerY = centerY,
      radiusPx = radiusPx,
      centerLonDeg = centerLonDeg,
      centerLatDeg = centerLatDeg,
    )

    // Pass 1: Shallow turquoise coastal shelves behind all primary landmasses
    primaryLandmasses.forEach { landmass ->
      val shelfColor = landmass.shallowWaterColor ?: return@forEach
      val path = projectPolygonToPath(
        vertices = landmass.vertices,
        centerLonDeg = centerLonDeg,
        centerLatDeg = centerLatDeg,
        centerX = centerX,
        centerY = centerY,
        radiusPx = radiusPx,
      ) ?: return@forEach
      drawPath(
        path = path,
        color = shelfColor.copy(alpha = 0.34f),
        style = Stroke(
          width = (radiusPx * 0.055f).coerceAtLeast(4f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round,
        ),
      )
    }

    // Pass 2: Primary continents with warm sandy shoreline border and emerald land fill
    primaryLandmasses.forEach { landmass ->
      val path = projectPolygonToPath(
        vertices = landmass.vertices,
        centerLonDeg = centerLonDeg,
        centerLatDeg = centerLatDeg,
        centerX = centerX,
        centerY = centerY,
        radiusPx = radiusPx,
      ) ?: return@forEach
      if (landmass.drawCoastline && landmass.shoreColor != null) {
        drawPath(
          path = path,
          color = landmass.shoreColor.copy(alpha = 0.90f),
          style = Stroke(
            width = (radiusPx * 0.022f).coerceAtLeast(2f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
          ),
        )
      }
      drawPath(path = path, color = landmass.fillColor)
    }

    // Pass 3: Interior biomes (canyons, deserts, highlands, jungles, volcanoes, polar caps)
    biomeOverlays.forEach { overlay ->
      val path = projectPolygonToPath(
        vertices = overlay.vertices,
        centerLonDeg = centerLonDeg,
        centerLatDeg = centerLatDeg,
        centerX = centerX,
        centerY = centerY,
        radiusPx = radiusPx,
      ) ?: return@forEach
      drawPath(path = path, color = overlay.fillColor)
    }
  }

  private fun DrawScope.drawRotatingMeridians(
    centerX: Float,
    centerY: Float,
    radiusPx: Float,
    centerLonDeg: Float,
    centerLatDeg: Float,
  ) {
    val meridianColor = Color.White.copy(alpha = 0.13f)
    for (lonStep in -150..180 step 30) {
      val lonDeg = lonStep.toFloat()
      val path = Path()
      var started = false
      var latDeg = -78f
      while (latDeg <= 78f) {
        val v = toCameraSpace(latDeg, lonDeg, centerLonDeg, centerLatDeg)
        if (v.z > 0.01f) {
          val sx = centerX + v.x * radiusPx
          val sy = centerY - v.y * radiusPx
          if (!started) {
            path.moveTo(sx, sy)
            started = true
          } else {
            path.lineTo(sx, sy)
          }
        } else {
          started = false
        }
        latDeg += 6f
      }
      if (started) {
        drawPath(
          path = path,
          color = meridianColor,
          style = Stroke(width = 1.0f),
        )
      }
    }
  }

  /**
   * Projects a geographic polygon onto the front hemisphere with exact `z = 0` plane clipping
   * and spherical limb-arc stitching, returning `null` if the polygon is completely back-facing.
   */
  internal fun projectPolygonVertices(
    vertices: List<GeoPoint>,
    centerLonDeg: Float,
    centerLatDeg: Float,
    centerX: Float,
    centerY: Float,
    radiusPx: Float,
  ): List<Offset> {
    if (vertices.size < 3) return emptyList()

    // Subdivide coarse edges in lat/lon so spherical curvature stays smooth across wide continents
    val dense = buildList {
      for (i in vertices.indices) {
        val a = vertices[i]
        val b = vertices[(i + 1) % vertices.size]
        val dLat = b.latDeg - a.latDeg
        val dLon = PlanetProjection.shortestLongitudeDelta(a.lonDeg, b.lonDeg)
        val steps = (hypot(dLat, dLon) / 8f).toInt().coerceIn(1, 8)
        for (s in 0 until steps) {
          val t = s.toFloat() / steps.toFloat()
          add(
            toCameraSpace(
              latDeg = a.latDeg + dLat * t,
              lonDeg = PlanetProjection.normalizeLongitude(a.lonDeg + dLon * t),
              centerLonDeg = centerLonDeg,
              centerLatDeg = centerLatDeg,
            ),
          )
        }
      }
    }

    // Sutherland-Hodgman clip against the front hemisphere plane z >= 0
    val clipped = mutableListOf<Vec3>()
    for (i in dense.indices) {
      val curr = dense[i]
      val next = dense[(i + 1) % dense.size]
      val currIn = curr.z >= 0f
      val nextIn = next.z >= 0f
      if (currIn) {
        clipped.add(curr)
      }
      if (currIn != nextIn) {
        val denom = curr.z - next.z
        if (abs(denom) > 1e-6f) {
          val t = (curr.z / denom).coerceIn(0f, 1f)
          val ix = curr.x + (next.x - curr.x) * t
          val iy = curr.y + (next.y - curr.y) * t
          val len = hypot(ix, iy).coerceAtLeast(1e-5f)
          clipped.add(Vec3(ix / len, iy / len, 0f))
        }
      }
    }

    if (clipped.size < 3) return emptyList()

    // Stitch any horizon-to-horizon transitions smoothly along the unit circle rim
    val screenPoints = ArrayList<Offset>(clipped.size + 12)
    for (i in clipped.indices) {
      val a = clipped[i]
      val b = clipped[(i + 1) % clipped.size]
      screenPoints.add(Offset(centerX + a.x * radiusPx, centerY - a.y * radiusPx))
      if (a.z == 0f && b.z == 0f) {
        val angA = atan2(a.y, a.x)
        val angB = atan2(b.y, b.x)
        var dAng = angB - angA
        while (dAng > PI.toFloat()) dAng -= (2.0 * PI).toFloat()
        while (dAng < -PI.toFloat()) dAng += (2.0 * PI).toFloat()
        val arcSteps = (abs(dAng) / 0.14f).toInt().coerceIn(0, 14)
        for (s in 1 until arcSteps) {
          val theta = angA + dAng * (s.toFloat() / arcSteps.toFloat())
          screenPoints.add(
            Offset(
              centerX + cos(theta) * radiusPx,
              centerY - sin(theta) * radiusPx,
            ),
          )
        }
      }
    }
    return screenPoints
  }

  private fun projectPolygonToPath(
    vertices: List<GeoPoint>,
    centerLonDeg: Float,
    centerLatDeg: Float,
    centerX: Float,
    centerY: Float,
    radiusPx: Float,
  ): Path? {
    val pts = projectPolygonVertices(
      vertices = vertices,
      centerLonDeg = centerLonDeg,
      centerLatDeg = centerLatDeg,
      centerX = centerX,
      centerY = centerY,
      radiusPx = radiusPx,
    )
    if (pts.size < 3) return null
    return Path().apply {
      moveTo(pts[0].x, pts[0].y)
      for (i in 1 until pts.size) {
        lineTo(pts[i].x, pts[i].y)
      }
      close()
    }
  }

  private fun toCameraSpace(
    latDeg: Float,
    lonDeg: Float,
    centerLonDeg: Float,
    centerLatDeg: Float,
  ): Vec3 {
    val lat = latDeg * DEG_TO_RAD
    val lat0 = centerLatDeg * DEG_TO_RAD
    val deltaLon = PlanetProjection.normalizeLongitude(lonDeg - centerLonDeg) * DEG_TO_RAD

    val cosLat = cos(lat)
    val sinLat = sin(lat)
    val cosLat0 = cos(lat0)
    val sinLat0 = sin(lat0)
    val cosDLon = cos(deltaLon)
    val sinDLon = sin(deltaLon)

    val x = cosLat * sinDLon
    val y = cosLat0 * sinLat - sinLat0 * cosLat * cosDLon
    val z = sinLat0 * sinLat + cosLat0 * cosLat * cosDLon
    return Vec3(x, y, z)
  }
}
