package com.kimwash.smartclock.data.settings

import android.content.Context
import com.kimwash.smartclock.BuildConfig
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class StationMode { AUTO, MANUAL }

/** 기본 제공 키 (디코딩 형태 — Retrofit @Query 가 다시 인코딩한다). gitignore 처리된 secrets.properties → BuildConfig 에서 주입. */
val DEFAULT_OPEN_WEATHER_KEY: String = BuildConfig.OPEN_WEATHER_KEY
val DEFAULT_AIR_KOREA_KEY: String = BuildConfig.AIR_KOREA_KEY

/** 기본 위치: 서울시청. */
const val DEFAULT_LATITUDE = 37.5663
const val DEFAULT_LONGITUDE = 126.9779

/** 기본 IoT 설정 (DIRIGERA 토큰은 페어링으로만 발급되므로 제외). */
val DEFAULT_DIRIGERA_IP: String = BuildConfig.DIRIGERA_IP
val DEFAULT_SMARTTHINGS_TOKEN: String = BuildConfig.SMARTTHINGS_TOKEN

data class AppSettings(
    val openWeatherKey: String = DEFAULT_OPEN_WEATHER_KEY,
    val airKoreaKey: String = DEFAULT_AIR_KOREA_KEY,
    val stationMode: StationMode = StationMode.AUTO,
    val manualStation: String = "",
    /** 위치 자동 추정 실패 시 사용할 수동 좌표(기본 서울). */
    val latitude: Double = DEFAULT_LATITUDE,
    val longitude: Double = DEFAULT_LONGITUDE,
    /** 공인 IP 기반 위치 자동 추정 사용 여부(고정형 기기 기본값). */
    val useIpLocation: Boolean = true,
    val use24h: Boolean = true,
    /** IKEA DIRIGERA 허브 IP / 페어링 토큰. */
    val dirigeraIp: String = DEFAULT_DIRIGERA_IP,
    val dirigeraToken: String = "",
    /** SmartThings PAT. */
    val smartThingsToken: String = DEFAULT_SMARTTHINGS_TOKEN,
    /** 재실 감지 활성 여부. */
    val presenceEnabled: Boolean = false,
    /** 감지 대상 아이폰의 본딩된 Bluetooth Classic 주소. */
    val pairedPhoneAddress: String = "",
    val pairedPhoneName: String = "",
    /** 외출/재실 전환 시 IoT 기기 자동 제어 활성 여부. */
    val presenceAutomationEnabled: Boolean = false,
    /** 외출 시 끄고(재실 복귀 시 켜는) 대상 IoT 기기 id 목록. */
    val presenceAwayDeviceIds: Set<String> = emptySet(),
) {
    val hasDirigera: Boolean get() = dirigeraIp.isNotBlank() && dirigeraToken.isNotBlank()
    val hasSmartThings: Boolean get() = smartThingsToken.isNotBlank()
    val hasIot: Boolean get() = hasDirigera || hasSmartThings

    val isConfigured: Boolean
        get() = openWeatherKey.isNotBlank() && airKoreaKey.isNotBlank()
}

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    private object Keys {
        val OPEN_WEATHER = stringPreferencesKey("open_weather_key")
        val AIR_KOREA = stringPreferencesKey("air_korea_key")
        val STATION_MODE = stringPreferencesKey("station_mode")
        val MANUAL_STATION = stringPreferencesKey("manual_station")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val USE_IP_LOCATION = booleanPreferencesKey("use_ip_location")
        val USE_24H = booleanPreferencesKey("use_24h")
        val DIRIGERA_IP = stringPreferencesKey("dirigera_ip")
        val DIRIGERA_TOKEN = stringPreferencesKey("dirigera_token")
        val SMARTTHINGS_TOKEN = stringPreferencesKey("smartthings_token")
        val PRESENCE_ENABLED = booleanPreferencesKey("presence_enabled")
        val PAIRED_PHONE_ADDRESS = stringPreferencesKey("paired_phone_address")
        val PAIRED_PHONE_NAME = stringPreferencesKey("paired_phone_name")
        val PRESENCE_AUTOMATION_ENABLED = booleanPreferencesKey("presence_automation_enabled")
        val PRESENCE_AWAY_DEVICE_IDS = stringSetPreferencesKey("presence_away_device_ids")
    }

    val settings: Flow<AppSettings> = dataStore.data.map { p ->
        AppSettings(
            openWeatherKey = p[Keys.OPEN_WEATHER] ?: DEFAULT_OPEN_WEATHER_KEY,
            airKoreaKey = p[Keys.AIR_KOREA] ?: DEFAULT_AIR_KOREA_KEY,
            stationMode = runCatching { StationMode.valueOf(p[Keys.STATION_MODE] ?: "AUTO") }
                .getOrDefault(StationMode.AUTO),
            manualStation = p[Keys.MANUAL_STATION].orEmpty(),
            latitude = p[Keys.LATITUDE] ?: DEFAULT_LATITUDE,
            longitude = p[Keys.LONGITUDE] ?: DEFAULT_LONGITUDE,
            useIpLocation = p[Keys.USE_IP_LOCATION] ?: true,
            use24h = p[Keys.USE_24H] ?: true,
            dirigeraIp = p[Keys.DIRIGERA_IP] ?: DEFAULT_DIRIGERA_IP,
            dirigeraToken = p[Keys.DIRIGERA_TOKEN].orEmpty(),
            smartThingsToken = p[Keys.SMARTTHINGS_TOKEN] ?: DEFAULT_SMARTTHINGS_TOKEN,
            presenceEnabled = p[Keys.PRESENCE_ENABLED] ?: false,
            pairedPhoneAddress = p[Keys.PAIRED_PHONE_ADDRESS].orEmpty(),
            pairedPhoneName = p[Keys.PAIRED_PHONE_NAME].orEmpty(),
            presenceAutomationEnabled = p[Keys.PRESENCE_AUTOMATION_ENABLED] ?: false,
            presenceAwayDeviceIds = p[Keys.PRESENCE_AWAY_DEVICE_IDS].orEmpty(),
        )
    }

    suspend fun update(settings: AppSettings) {
        dataStore.edit { p ->
            p[Keys.OPEN_WEATHER] = settings.openWeatherKey.trim()
            p[Keys.AIR_KOREA] = settings.airKoreaKey.trim()
            p[Keys.STATION_MODE] = settings.stationMode.name
            p[Keys.MANUAL_STATION] = settings.manualStation.trim()
            p[Keys.LATITUDE] = settings.latitude
            p[Keys.LONGITUDE] = settings.longitude
            p[Keys.USE_IP_LOCATION] = settings.useIpLocation
            p[Keys.USE_24H] = settings.use24h
            p[Keys.DIRIGERA_IP] = settings.dirigeraIp.trim()
            p[Keys.DIRIGERA_TOKEN] = settings.dirigeraToken.trim()
            p[Keys.SMARTTHINGS_TOKEN] = settings.smartThingsToken.trim()
            p[Keys.PRESENCE_ENABLED] = settings.presenceEnabled
            p[Keys.PAIRED_PHONE_ADDRESS] = settings.pairedPhoneAddress.trim()
            p[Keys.PAIRED_PHONE_NAME] = settings.pairedPhoneName.trim()
            p[Keys.PRESENCE_AUTOMATION_ENABLED] = settings.presenceAutomationEnabled
            p[Keys.PRESENCE_AWAY_DEVICE_IDS] = settings.presenceAwayDeviceIds
        }
    }
}
