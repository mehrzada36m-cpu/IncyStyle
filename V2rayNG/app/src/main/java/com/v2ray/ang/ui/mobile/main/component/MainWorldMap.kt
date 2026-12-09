package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Very coarse continent outlines as (longitude, latitude) pairs. They only decide which cells of
// the dot grid are drawn, so the shapes are decorative, not cartographic.
private val CONTINENTS: List<List<Pair<Double, Double>>> = listOf(
    // North America
    listOf(
        -168.0 to 65.0, -160.0 to 70.0, -140.0 to 70.0, -120.0 to 72.0, -95.0 to 73.0, -80.0 to 70.0,
        -65.0 to 62.0, -55.0 to 52.0, -67.0 to 45.0, -70.0 to 41.0, -75.0 to 35.0, -81.0 to 31.0,
        -80.0 to 25.0, -83.0 to 29.0, -89.0 to 30.0, -95.0 to 28.0, -97.0 to 22.0, -95.0 to 18.0,
        -90.0 to 21.0, -87.0 to 21.0, -88.0 to 16.0, -83.0 to 15.0, -83.0 to 9.0, -79.0 to 9.0,
        -85.0 to 10.0, -92.0 to 15.0, -105.0 to 20.0, -110.0 to 24.0, -113.0 to 31.0, -117.0 to 32.0,
        -121.0 to 35.0, -124.0 to 40.0, -124.0 to 48.0, -130.0 to 54.0, -140.0 to 60.0, -152.0 to 59.0,
        -165.0 to 55.0, -162.0 to 60.0
    ),
    // Greenland
    listOf(
        -55.0 to 60.0, -45.0 to 60.0, -20.0 to 70.0, -18.0 to 80.0, -40.0 to 83.0, -65.0 to 80.0,
        -72.0 to 76.0, -58.0 to 68.0
    ),
    // South America
    listOf(
        -80.0 to 9.0, -72.0 to 12.0, -62.0 to 10.0, -52.0 to 5.0, -50.0 to -1.0, -35.0 to -5.0,
        -39.0 to -14.0, -41.0 to -22.0, -48.0 to -26.0, -58.0 to -35.0, -62.0 to -40.0, -66.0 to -46.0,
        -69.0 to -52.0, -72.0 to -54.0, -75.0 to -46.0, -73.0 to -37.0, -71.0 to -28.0, -70.0 to -18.0,
        -76.0 to -14.0, -81.0 to -5.0, -80.0 to 0.0, -77.0 to 4.0
    ),
    // Europe
    listOf(
        -10.0 to 36.0, -9.0 to 43.0, -2.0 to 44.0, -4.0 to 48.0, 2.0 to 51.0, 8.0 to 54.0, 10.0 to 57.0,
        5.0 to 59.0, 5.0 to 62.0, 14.0 to 68.0, 25.0 to 71.0, 31.0 to 70.0, 40.0 to 67.0, 40.0 to 60.0,
        30.0 to 55.0, 40.0 to 47.0, 28.0 to 45.0, 26.0 to 40.0, 23.0 to 37.0, 19.0 to 40.0, 15.0 to 38.0,
        12.0 to 44.0, 8.0 to 44.0, 3.0 to 43.0, -1.0 to 37.0
    ),
    // British Isles
    listOf(-6.0 to 50.0, 1.0 to 51.0, 2.0 to 53.0, -3.0 to 58.0, -6.0 to 57.0),
    // Africa
    listOf(
        -17.0 to 21.0, -13.0 to 28.0, -6.0 to 35.0, 10.0 to 37.0, 20.0 to 32.0, 32.0 to 31.0, 35.0 to 28.0,
        43.0 to 12.0, 51.0 to 11.0, 48.0 to 3.0, 40.0 to -5.0, 40.0 to -15.0, 35.0 to -24.0, 32.0 to -29.0,
        20.0 to -35.0, 17.0 to -30.0, 12.0 to -17.0, 13.0 to -6.0, 9.0 to 3.0, 5.0 to 5.0, -8.0 to 4.0,
        -15.0 to 11.0, -17.0 to 15.0
    ),
    // Asia
    listOf(
        26.0 to 40.0, 30.0 to 46.0, 40.0 to 56.0, 40.0 to 67.0, 60.0 to 70.0, 80.0 to 74.0, 105.0 to 77.0,
        130.0 to 72.0, 160.0 to 70.0, 180.0 to 67.0, 165.0 to 60.0, 156.0 to 52.0, 142.0 to 52.0,
        135.0 to 45.0, 130.0 to 35.0, 126.0 to 36.0, 122.0 to 40.0, 122.0 to 30.0, 118.0 to 24.0,
        108.0 to 21.0, 106.0 to 10.0, 100.0 to 13.0, 103.0 to 2.0, 98.0 to 8.0, 97.0 to 17.0, 92.0 to 22.0,
        87.0 to 21.0, 80.0 to 15.0, 77.0 to 8.0, 73.0 to 17.0, 67.0 to 24.0, 57.0 to 26.0, 50.0 to 31.0,
        42.0 to 37.0, 36.0 to 36.0, 30.0 to 36.0
    ),
    // Arabian Peninsula
    listOf(
        35.0 to 30.0, 43.0 to 13.0, 52.0 to 16.0, 59.0 to 22.0, 56.0 to 26.0, 50.0 to 27.0, 48.0 to 30.0,
        40.0 to 32.0
    ),
    // Japan
    listOf(130.0 to 32.0, 135.0 to 34.0, 141.0 to 38.0, 142.0 to 45.0, 140.0 to 41.0, 131.0 to 34.0),
    // Borneo
    listOf(109.0 to 2.0, 118.0 to 7.0, 119.0 to -2.0, 110.0 to -3.0),
    // Sumatra / Java
    listOf(95.0 to 5.0, 98.0 to 4.0, 106.0 to -6.0, 102.0 to -4.0),
    listOf(106.0 to -6.0, 114.0 to -7.0, 114.0 to -9.0, 106.0 to -8.0),
    // Australia
    listOf(
        114.0 to -22.0, 122.0 to -18.0, 130.0 to -12.0, 137.0 to -12.0, 142.0 to -11.0, 146.0 to -19.0,
        153.0 to -26.0, 150.0 to -37.0, 141.0 to -38.0, 135.0 to -34.0, 129.0 to -32.0, 116.0 to -35.0,
        114.0 to -27.0
    ),
    // New Zealand
    listOf(172.0 to -35.0, 178.0 to -38.0, 174.0 to -41.0, 168.0 to -46.0, 167.0 to -45.0, 172.0 to -41.0)
)

private const val MAP_LON_MIN = -180.0
private const val MAP_LON_MAX = 180.0
private const val MAP_LAT_MAX = 84.0
private const val MAP_LAT_MIN = -58.0
private const val GRID_STEP_DEG = 2.4

private fun pointInPolygon(lon: Double, lat: Double, polygon: List<Pair<Double, Double>>): Boolean {
    var inside = false
    var j = polygon.lastIndex
    for (i in polygon.indices) {
        val (xi, yi) = polygon[i]
        val (xj, yj) = polygon[j]
        if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) {
            inside = !inside
        }
        j = i
    }
    return inside
}

/** Dot centres as fractions (0..1) of the map width and height. */
private fun buildDots(): List<Offset> {
    val dots = ArrayList<Offset>()
    val lonSpan = MAP_LON_MAX - MAP_LON_MIN
    val latSpan = MAP_LAT_MAX - MAP_LAT_MIN
    var lat = MAP_LAT_MAX
    while (lat >= MAP_LAT_MIN) {
        var lon = MAP_LON_MIN
        while (lon <= MAP_LON_MAX) {
            if (CONTINENTS.any { pointInPolygon(lon, lat, it) }) {
                dots.add(Offset(((lon - MAP_LON_MIN) / lonSpan).toFloat(), ((MAP_LAT_MAX - lat) / latSpan).toFloat()))
            }
            lon += GRID_STEP_DEG
        }
        lat -= GRID_STEP_DEG
    }
    return dots
}

/** Decorative dotted world map used as the main screen background. */
@Composable
fun WorldDotMap(color: Color, modifier: Modifier = Modifier) {
    val dots by produceState(emptyList<Offset>()) {
        value = withContext(Dispatchers.Default) { buildDots() }
    }
    Canvas(modifier.aspectRatio(((MAP_LON_MAX - MAP_LON_MIN) / (MAP_LAT_MAX - MAP_LAT_MIN)).toFloat())) {
        val radius = 1.6.dp.toPx()
        dots.forEach { dot ->
            drawCircle(color, radius, Offset(dot.x * size.width, dot.y * size.height))
        }
    }
}
