package com.kimwash.smartclock.data.repository

import com.kimwash.smartclock.data.remote.IpGeoApi
import com.kimwash.smartclock.domain.GeoPoint

class IpLocationRepository(private val api: IpGeoApi) {

    suspend fun locate(): Result<GeoPoint> = runCatching {
        val r = api.lookup()
        if (!r.success || (r.latitude == 0.0 && r.longitude == 0.0)) {
            error(r.message.ifBlank { "IP 위치 조회 실패" })
        }
        GeoPoint(r.latitude, r.longitude)
    }
}
