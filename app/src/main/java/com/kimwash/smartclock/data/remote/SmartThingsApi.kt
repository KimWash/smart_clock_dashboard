package com.kimwash.smartclock.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * SmartThings 클라우드 API. PAT(Personal Access Token) Bearer 인증.
 * 인증 헤더는 "Bearer <PAT>" 형식으로 전달한다.
 */
interface SmartThingsApi {

    @GET("v1/devices")
    suspend fun devices(@Header("Authorization") auth: String): StDevicesResponse

    @GET("v1/devices/{id}/status")
    suspend fun status(
        @Header("Authorization") auth: String,
        @Path("id") deviceId: String,
    ): StStatusResponse

    @POST("v1/devices/{id}/commands")
    suspend fun command(
        @Header("Authorization") auth: String,
        @Path("id") deviceId: String,
        @Body body: StCommandRequest,
    ): Response<Unit>

    companion object {
        const val BASE_URL = "https://api.smartthings.com/"
    }
}

@Serializable
data class StDevicesResponse(val items: List<StDevice> = emptyList())

@Serializable
data class StDevice(
    val deviceId: String = "",
    val label: String? = null,
    val name: String = "",
    val components: List<StComponent> = emptyList(),
) {
    val mainCapabilities: List<String>
        get() = components.firstOrNull { it.id == "main" }?.capabilities?.map { it.id } ?: emptyList()
}

@Serializable
data class StComponent(
    val id: String = "main",
    val capabilities: List<StCapability> = emptyList(),
)

@Serializable
data class StCapability(val id: String = "")

@Serializable
data class StStatusResponse(
    // components -> capability -> attribute -> { value }
    val components: Map<String, Map<String, Map<String, StAttribute>>> = emptyMap(),
) {
    /** main 컴포넌트 switch 상태 (on/off). */
    val switchOn: Boolean?
        get() = components["main"]?.get("switch")?.get("switch")?.value
            ?.toString()?.trim('"')?.let { it == "on" }

    /** main 컴포넌트 상대습도(%) — 제습기 등. */
    val humidity: Int?
        get() = components["main"]?.get("relativeHumidityMeasurement")?.get("humidity")?.value
            ?.toString()?.trim('"')?.toDoubleOrNull()?.toInt()
}

@Serializable
data class StAttribute(val value: JsonElement? = null)

@Serializable
data class StCommandRequest(val commands: List<StCommand>)

@Serializable
data class StCommand(
    val component: String = "main",
    val capability: String = "switch",
    val command: String,
)
