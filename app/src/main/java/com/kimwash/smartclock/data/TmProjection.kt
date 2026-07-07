package com.kimwash.smartclock.data

import com.kimwash.smartclock.domain.GeoPoint
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * WGS84(위경도) → 한국 중부원점 TM 좌표(EPSG:5181, GRS80) 변환.
 *
 * 에어코리아 `getNearbyMsrstnList` 가 기대하는 좌표계이며, 실측으로 근접 측정소가
 * 0.3~2km 오차 내로 매칭됨을 확인했다(서울시청→중구, 부산시청→연산동 등).
 */
object TmProjection {
    private const val A = 6378137.0          // GRS80 장반경
    private const val F = 1 / 298.257222101  // 편평률
    private const val K0 = 1.0
    private const val LON0 = 127.0           // 중부원점 경도
    private const val LAT0 = 38.0            // 중부원점 위도
    private const val FALSE_EASTING = 200000.0
    private const val FALSE_NORTHING = 500000.0

    /** @return Pair(tmX = easting, tmY = northing) */
    fun fromWgs84(point: GeoPoint): Pair<Double, Double> {
        val e2 = F * (2 - F)
        val ep2 = e2 / (1 - e2)
        val lat = Math.toRadians(point.latitude)
        val lon = Math.toRadians(point.longitude)
        val lon0 = Math.toRadians(LON0)
        val lat0 = Math.toRadians(LAT0)

        val n = A / sqrt(1 - e2 * sin(lat).pow(2))
        val t = tan(lat).pow(2)
        val c = ep2 * cos(lat).pow(2)
        val a1 = cos(lat) * (lon - lon0)

        val x = FALSE_EASTING + K0 * n * (
            a1 + (1 - t + c) * a1.pow(3) / 6 +
                (5 - 18 * t + t * t + 72 * c - 58 * ep2) * a1.pow(5) / 120
            )
        val y = FALSE_NORTHING + K0 * (
            meridian(lat, e2) - meridian(lat0, e2) +
                n * tan(lat) * (
                    a1.pow(2) / 2 +
                        (5 - t + 9 * c + 4 * c * c) * a1.pow(4) / 24 +
                        (61 - 58 * t + t * t + 600 * c - 330 * ep2) * a1.pow(6) / 720
                    )
            )
        return x to y
    }

    private fun meridian(lat: Double, e2: Double): Double = A * (
        (1 - e2 / 4 - 3 * e2 * e2 / 64 - 5 * e2 * e2 * e2 / 256) * lat -
            (3 * e2 / 8 + 3 * e2 * e2 / 32 + 45 * e2 * e2 * e2 / 1024) * sin(2 * lat) +
            (15 * e2 * e2 / 256 + 45 * e2 * e2 * e2 / 1024) * sin(4 * lat) -
            (35 * e2 * e2 * e2 / 3072) * sin(6 * lat)
        )
}
