package com.kimwash.smartclock.data.repository

import com.kimwash.smartclock.data.remote.DirigeraClient
import com.kimwash.smartclock.data.remote.DirigeraDevice
import com.kimwash.smartclock.data.remote.SmartThingsApi
import com.kimwash.smartclock.data.remote.StCommand
import com.kimwash.smartclock.data.remote.StCommandRequest
import com.kimwash.smartclock.data.remote.StDevice
import com.kimwash.smartclock.data.settings.AppSettings
import com.kimwash.smartclock.domain.IotDevice
import com.kimwash.smartclock.domain.IotDeviceType
import com.kimwash.smartclock.domain.IotSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class IotRepository(
    private val dirigera: DirigeraClient,
    private val smartThings: SmartThingsApi,
) {

    // --- DIRIGERA 페어링 ---
    suspend fun startPairing(ip: String) = dirigera.startPairing(ip)
    suspend fun completePairing(ip: String) = dirigera.completePairing(ip)

    /** 설정된 모든 플랫폼의 제어 가능 기기를 합쳐 반환. */
    suspend fun devices(s: AppSettings): Result<List<IotDevice>> {
        val all = mutableListOf<IotDevice>()
        var lastError: Throwable? = null

        if (s.hasDirigera) {
            dirigera.devices(s.dirigeraIp, s.dirigeraToken)
                .onSuccess { list ->
                    all += list.mapNotNull { it.toIotDevice() }
                        .filter { it.type == IotDeviceType.LIGHT || it.type == IotDeviceType.OUTLET }
                }
                .onFailure { lastError = it }
        }
        if (s.hasSmartThings) {
            runCatching { loadSmartThings(s.smartThingsToken) }
                .onSuccess { all += it }
                .onFailure { lastError = it }
        }

        return if (all.isEmpty() && lastError != null) {
            Result.failure(lastError!!)
        } else {
            Result.success(all.sortedBy { it.name })
        }
    }

    suspend fun setOn(device: IotDevice, s: AppSettings, on: Boolean): Result<Unit> =
        when (device.source) {
            IotSource.DIRIGERA -> dirigera.setOn(s.dirigeraIp, s.dirigeraToken, device.id, on)
            IotSource.SMARTTHINGS -> runCatching {
                val resp = smartThings.command(
                    auth = bearer(s.smartThingsToken),
                    deviceId = device.id,
                    body = StCommandRequest(listOf(StCommand(command = if (on) "on" else "off"))),
                )
                if (!resp.isSuccessful) error("SmartThings 제어 실패 (${resp.code()})")
            }
        }

    // --- SmartThings ---
    private suspend fun loadSmartThings(token: String): List<IotDevice> = coroutineScope {
        val auth = bearer(token)
        val switchable = smartThings.devices(auth).items
            .filter { "switch" in it.mainCapabilities }
        switchable.map { device ->
            async {
                val status = runCatching { smartThings.status(auth, device.deviceId) }.getOrNull()
                device.toIotDevice(status?.switchOn, status?.humidity)
            }
        }.awaitAll()
    }

    private fun StDevice.toIotDevice(on: Boolean?, humidity: Int?): IotDevice {
        val caps = mainCapabilities
        val type = when {
            caps.any { it in setOf("colorControl", "colorTemperature", "switchLevel") } -> IotDeviceType.LIGHT
            else -> IotDeviceType.OUTLET
        }
        return IotDevice(
            id = deviceId,
            name = label?.ifBlank { name } ?: name,
            source = IotSource.SMARTTHINGS,
            type = type,
            isOn = on,
            reachable = true,
            detail = humidity?.let { "습도 $it%" },
        )
    }

    private fun DirigeraDevice.toIotDevice(): IotDevice? {
        val kind = when (type.ifBlank { deviceType }) {
            "light" -> IotDeviceType.LIGHT
            "outlet" -> IotDeviceType.OUTLET
            "blinds" -> IotDeviceType.BLINDS
            "sensor", "environmentSensor", "motionSensor" -> IotDeviceType.SENSOR
            else -> IotDeviceType.OTHER
        }
        val deviceName = attributes.customName.ifBlank { return null }
        return IotDevice(
            id = id,
            name = deviceName,
            source = IotSource.DIRIGERA,
            type = kind,
            isOn = attributes.isOn,
            reachable = attributes.isReachable,
            detail = attributes.lightLevel?.let { "$it%" },
        )
    }

    private fun bearer(token: String) = "Bearer ${token.trim()}"
}
