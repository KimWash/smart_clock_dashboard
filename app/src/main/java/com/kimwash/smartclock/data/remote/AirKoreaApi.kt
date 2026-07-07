package com.kimwash.smartclock.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 한국환경공단 에어코리아 OpenAPI (공공데이터포털).
 *
 * serviceKey 는 "디코딩(Decoding)" 키를 그대로 전달한다 (Retrofit 이 인코딩 처리).
 */
interface AirKoreaApi {

    /** TM 좌표 기준 근접 측정소 목록. */
    @GET("B552584/MsrstnInfoInqireSvc/getNearbyMsrstnList")
    suspend fun nearbyStations(
        @Query("serviceKey") serviceKey: String,
        @Query("tmX") tmX: Double,
        @Query("tmY") tmY: Double,
        @Query("returnType") returnType: String = "json",
        @Query("ver") ver: String = "1.1",
    ): DataGoResponse<NearbyStationItem>

    /** 측정소명 기준 실시간 측정정보. */
    @GET("B552584/ArpltnInforInqireSvc/getMsrstnAcctoRltmMesureDnsty")
    suspend fun realtimeByStation(
        @Query("serviceKey") serviceKey: String,
        @Query("stationName") stationName: String,
        @Query("returnType") returnType: String = "json",
        @Query("dataTerm") dataTerm: String = "DAILY",
        @Query("numOfRows") numOfRows: Int = 1,
        @Query("pageNo") pageNo: Int = 1,
        @Query("ver") ver: String = "1.3",
    ): DataGoResponse<RealtimeItem>

    companion object {
        const val BASE_URL = "https://apis.data.go.kr/"
    }
}

@Serializable
data class DataGoResponse<T>(val response: DataGoResponseBody<T> = DataGoResponseBody())

@Serializable
data class DataGoResponseBody<T>(
    val header: DataGoHeader = DataGoHeader(),
    val body: DataGoResultBody<T> = DataGoResultBody(),
)

@Serializable
data class DataGoHeader(
    val resultCode: String = "",
    val resultMsg: String = "",
)

@Serializable
data class DataGoResultBody<T>(
    val totalCount: Int = 0,
    val items: List<T> = emptyList(),
)

@Serializable
data class NearbyStationItem(
    val stationName: String = "",
    val addr: String = "",
    /** 측정소까지 거리(km). */
    val tm: Double = 0.0,
)

@Serializable
data class RealtimeItem(
    val stationName: String = "",
    val dataTime: String = "",
    val pm10Value: String = "-",
    val pm25Value: String = "-",
    val pm10Grade: String = "",
    val pm25Grade: String = "",
    val khaiValue: String = "-",
    val khaiGrade: String = "",
)
