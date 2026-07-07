package com.kimwash.smartclock.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.GET

/** 공인 IP 기반 위치 조회 (ipwho.is, 무료·키 불필요·HTTPS). */
interface IpGeoApi {
    @GET(".")
    suspend fun lookup(): IpGeoResponse

    companion object {
        const val BASE_URL = "https://ipwho.is/"
    }
}

@Serializable
data class IpGeoResponse(
    val success: Boolean = false,
    val message: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val city: String = "",
    val region: String = "",
)
