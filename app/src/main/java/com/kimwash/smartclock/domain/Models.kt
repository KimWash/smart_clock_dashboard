package com.kimwash.smartclock.domain

/** 대기질 등급 (에어코리아 grade 1~4 기준). */
enum class AirGrade(val grade: Int) {
    GOOD(1),
    MODERATE(2),
    BAD(3),
    VERY_BAD(4),
    UNKNOWN(0);

    companion object {
        fun fromCode(code: String?): AirGrade = when (code?.trim()) {
            "1" -> GOOD
            "2" -> MODERATE
            "3" -> BAD
            "4" -> VERY_BAD
            else -> UNKNOWN
        }
    }
}

/** 한 측정소의 실시간 대기질. */
data class AirQuality(
    val stationName: String,
    val pm10: Int?,
    val pm25: Int?,
    val pm10Grade: AirGrade,
    val pm25Grade: AirGrade,
    val khaiValue: Int?,
    val khaiGrade: AirGrade,
    val dataTime: String,
)

/** 현재 날씨. */
data class Weather(
    val tempC: Int,
    /** OpenWeather weather[0].main (예: Clear, Rain). */
    val condition: String,
    /** 한국어 설명 (예: 맑음, 약한 비). */
    val description: String,
    /** OpenWeather 아이콘 코드 (예: 01d, 10n). */
    val iconCode: String,
    /** OpenWeather condition id (그룹 매핑용). */
    val conditionId: Int,
)

/** 위경도 좌표. */
data class GeoPoint(val latitude: Double, val longitude: Double)

/** 재실 감지 상태 (아이폰 Bluetooth Classic 도달성 기반). */
enum class PresenceState { HOME, AWAY, UNKNOWN }

/** 페어링(본딩)된 휴대폰 후보. */
data class PairedPhone(val address: String, val name: String)

/** IoT 기기 종류 (공통 UI용). */
enum class IotDeviceType { LIGHT, OUTLET, BLINDS, SENSOR, OTHER }

/** 기기가 속한 플랫폼 (제어 라우팅용). */
enum class IotSource { DIRIGERA, SMARTTHINGS }

/** 플랫폼 공통 IoT 기기 모델. */
data class IotDevice(
    val id: String,
    val name: String,
    val source: IotSource,
    val type: IotDeviceType,
    /** on/off 가능 기기의 현재 상태 (제어 불가 기기는 null). */
    val isOn: Boolean?,
    val reachable: Boolean,
    /** 밝기 등 부가 표시값 (예: "40%"), 없으면 null. */
    val detail: String? = null,
)
