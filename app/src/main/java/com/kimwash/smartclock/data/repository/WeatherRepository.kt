package com.kimwash.smartclock.data.repository

import com.kimwash.smartclock.data.remote.OpenWeatherApi
import com.kimwash.smartclock.domain.GeoPoint
import com.kimwash.smartclock.domain.Weather
import kotlin.math.roundToInt

class WeatherRepository(private val api: OpenWeatherApi) {

    suspend fun current(point: GeoPoint, apiKey: String): Result<Weather> = runCatching {
        val res = api.currentWeather(point.latitude, point.longitude, apiKey)
        val w = res.weather.firstOrNull()
        Weather(
            tempC = res.main.temp.roundToInt(),
            condition = w?.main.orEmpty(),
            description = w?.description.orEmpty().replaceFirstChar { it.uppercase() },
            iconCode = w?.icon.orEmpty(),
            conditionId = w?.id ?: 0,
        )
    }
}
