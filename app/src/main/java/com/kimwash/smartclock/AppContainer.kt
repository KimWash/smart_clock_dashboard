package com.kimwash.smartclock

import android.content.Context
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.kimwash.smartclock.data.ble.BluetoothPresenceManager
import com.kimwash.smartclock.data.remote.AirKoreaApi
import com.kimwash.smartclock.data.remote.DirigeraClient
import com.kimwash.smartclock.data.remote.IpGeoApi
import com.kimwash.smartclock.data.remote.OpenWeatherApi
import com.kimwash.smartclock.data.remote.SmartThingsApi
import com.kimwash.smartclock.data.repository.AirQualityRepository
import com.kimwash.smartclock.data.repository.IotRepository
import com.kimwash.smartclock.data.repository.IpLocationRepository
import com.kimwash.smartclock.data.repository.PresenceRepository
import com.kimwash.smartclock.data.repository.WeatherRepository
import com.kimwash.smartclock.data.settings.SettingsRepository
import com.kimwash.smartclock.data.settings.dataStore
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

/** 간단한 수동 DI 컨테이너. */
class AppContainer(context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true // 요청 본문에서 기본값(component/capability 등)이 생략되지 않도록
    }

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) {
                    HttpLoggingInterceptor.Level.BASIC
                } else {
                    HttpLoggingInterceptor.Level.NONE
                }
            },
        )
        .build()

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    private val converter = json.asConverterFactory("application/json".toMediaType())

    private val weatherApi: OpenWeatherApi = Retrofit.Builder()
        .baseUrl(OpenWeatherApi.BASE_URL)
        .client(okHttp)
        .addConverterFactory(converter)
        .build()
        .create(OpenWeatherApi::class.java)

    private val airKoreaApi: AirKoreaApi = Retrofit.Builder()
        .baseUrl(AirKoreaApi.BASE_URL)
        .client(okHttp)
        .addConverterFactory(converter)
        .build()
        .create(AirKoreaApi::class.java)

    private val ipGeoApi: IpGeoApi = Retrofit.Builder()
        .baseUrl(IpGeoApi.BASE_URL)
        .client(okHttp)
        .addConverterFactory(converter)
        .build()
        .create(IpGeoApi::class.java)

    private val smartThingsApi: SmartThingsApi = Retrofit.Builder()
        .baseUrl(SmartThingsApi.BASE_URL)
        .client(okHttp)
        .addConverterFactory(converter)
        .build()
        .create(SmartThingsApi::class.java)

    val settingsRepository = SettingsRepository(context.dataStore)
    val weatherRepository = WeatherRepository(weatherApi)
    val airQualityRepository = AirQualityRepository(airKoreaApi)
    val ipLocationRepository = IpLocationRepository(ipGeoApi)
    val iotRepository = IotRepository(DirigeraClient(), smartThingsApi)

    private val bluetoothPresenceManager = BluetoothPresenceManager(context)
    val presenceRepository = PresenceRepository(bluetoothPresenceManager, iotRepository)
}
