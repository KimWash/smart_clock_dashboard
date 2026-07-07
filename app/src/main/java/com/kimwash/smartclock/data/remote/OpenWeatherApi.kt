package com.kimwash.smartclock.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

interface OpenWeatherApi {
    @GET("data/2.5/weather")
    suspend fun currentWeather(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("appid") appId: String,
        @Query("units") units: String = "metric",
        @Query("lang") lang: String = "kr",
    ): OpenWeatherResponse

    companion object {
        const val BASE_URL = "https://api.openweathermap.org/"
    }
}

@Serializable
data class OpenWeatherResponse(
    val weather: List<WeatherDto> = emptyList(),
    val main: MainDto = MainDto(),
)

@Serializable
data class WeatherDto(
    val id: Int = 0,
    val main: String = "",
    val description: String = "",
    val icon: String = "",
)

@Serializable
data class MainDto(
    val temp: Double = 0.0,
    @SerialName("feels_like") val feelsLike: Double = 0.0,
    val humidity: Int = 0,
)
