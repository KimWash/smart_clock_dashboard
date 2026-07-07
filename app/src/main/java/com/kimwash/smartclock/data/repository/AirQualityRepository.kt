package com.kimwash.smartclock.data.repository

import com.kimwash.smartclock.data.TmProjection
import com.kimwash.smartclock.data.remote.AirKoreaApi
import com.kimwash.smartclock.data.remote.RealtimeItem
import com.kimwash.smartclock.domain.AirGrade
import com.kimwash.smartclock.domain.AirQuality
import com.kimwash.smartclock.domain.GeoPoint

class AirQualityRepository(private val api: AirKoreaApi) {

    /** 측정소명을 직접 지정해 실시간 농도 조회. */
    suspend fun byStation(stationName: String, serviceKey: String): Result<AirQuality> =
        runCatching {
            val item = api.realtimeByStation(serviceKey = serviceKey, stationName = stationName)
                .response.body.items.firstOrNull()
                ?: error("측정 데이터 없음: $stationName")
            item.toAirQuality(stationName)
        }

    /**
     * 주어진 좌표 기준으로 가까운 측정소를 찾아 실시간 농도 조회.
     * 위경도 → TM 좌표(로컬 변환) → 근접 측정소 → 실시간 농도 순으로 진행.
     */
    suspend fun byLocation(point: GeoPoint, serviceKey: String): Result<AirQuality> = runCatching {
        val (tmX, tmY) = TmProjection.fromWgs84(point)

        val station = api.nearbyStations(serviceKey = serviceKey, tmX = tmX, tmY = tmY)
            .response.body.items.firstOrNull()
            ?: error("근접 측정소 없음")

        val item = api.realtimeByStation(serviceKey = serviceKey, stationName = station.stationName)
            .response.body.items.firstOrNull()
            ?: error("측정 데이터 없음: ${station.stationName}")

        item.toAirQuality(station.stationName)
    }

    private fun RealtimeItem.toAirQuality(stationName: String) = AirQuality(
        stationName = stationName.ifBlank { this.stationName },
        pm10 = pm10Value.toIntOrNullSafe(),
        pm25 = pm25Value.toIntOrNullSafe(),
        pm10Grade = AirGrade.fromCode(pm10Grade),
        pm25Grade = AirGrade.fromCode(pm25Grade),
        khaiValue = khaiValue.toIntOrNullSafe(),
        khaiGrade = AirGrade.fromCode(khaiGrade),
        dataTime = dataTime,
    )

    private fun String?.toIntOrNullSafe(): Int? =
        this?.trim()?.takeIf { it != "-" && it.isNotEmpty() }?.toDoubleOrNull()?.toInt()
}
