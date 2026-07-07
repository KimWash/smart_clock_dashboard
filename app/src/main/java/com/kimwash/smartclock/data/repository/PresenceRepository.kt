package com.kimwash.smartclock.data.repository

import com.kimwash.smartclock.data.ble.BluetoothPresenceManager
import com.kimwash.smartclock.data.settings.AppSettings
import com.kimwash.smartclock.domain.PairedPhone
import com.kimwash.smartclock.domain.PresenceState
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PresenceStatus(
    val state: PresenceState = PresenceState.UNKNOWN,
    val changedAt: Instant? = null,
)

/**
 * [BluetoothPresenceManager]의 원시 프로브 신호를 디바운스해 [PresenceState]로 변환하고,
 * 상태 전환 시 설정된 IoT 기기를 자동 제어한다(선택적).
 *
 * - 재실 전환: 프로브 1회 성공만으로 즉시 반영 (복귀는 빠르게 알아도 무방).
 * - 외출 전환: 연속 [AWAY_THRESHOLD]회 실패해야 반영 (iOS가 유휴 상태에서 SDP 응답을
 *   건너뛰는 경우가 있어, 단발성 실패로 오탐하지 않도록 디바운스한다).
 */
class PresenceRepository(
    private val manager: BluetoothPresenceManager,
    private val iotRepository: IotRepository,
) {

    private val _status = MutableStateFlow(PresenceStatus())
    val status: StateFlow<PresenceStatus> = _status.asStateFlow()

    private var consecutiveFailures = 0
    private var currentSettings: AppSettings = AppSettings()
    private var automationScope: CoroutineScope? = null

    fun bondedPhones(): List<PairedPhone> = manager.bondedPhones()

    /** 최신 설정으로 감시를 (재)시작한다. 감지가 꺼져있거나 대상 기기가 없으면 정지한다. */
    fun start(scope: CoroutineScope, settings: AppSettings) {
        currentSettings = settings
        automationScope = scope
        if (!settings.presenceEnabled || settings.pairedPhoneAddress.isBlank()) {
            stop()
            return
        }
        consecutiveFailures = 0
        manager.start(
            scope = scope,
            address = settings.pairedPhoneAddress,
            probeIntervalMs = PROBE_INTERVAL_MS,
            probeTimeoutMs = PROBE_TIMEOUT_MS,
            onSignal = ::onSignal,
        )
    }

    private fun onSignal(reachable: Boolean) {
        val previous = _status.value.state
        if (reachable) {
            consecutiveFailures = 0
            if (previous != PresenceState.HOME) {
                _status.update { PresenceStatus(PresenceState.HOME, Instant.now()) }
                if (previous == PresenceState.AWAY) onTransition(PresenceState.HOME)
            }
        } else {
            consecutiveFailures++
            if (consecutiveFailures >= AWAY_THRESHOLD && previous != PresenceState.AWAY) {
                _status.update { PresenceStatus(PresenceState.AWAY, Instant.now()) }
                onTransition(PresenceState.AWAY)
            }
        }
    }

    private fun onTransition(newState: PresenceState) {
        val settings = currentSettings
        if (!settings.presenceAutomationEnabled || settings.presenceAwayDeviceIds.isEmpty()) return
        val scope = automationScope ?: return
        scope.launch {
            val devices = iotRepository.devices(settings).getOrNull() ?: return@launch
            val targets = devices.filter { it.id in settings.presenceAwayDeviceIds }
            val turnOn = newState == PresenceState.HOME
            targets.forEach { device -> iotRepository.setOn(device, settings, turnOn) }
        }
    }

    fun stop() {
        manager.stop()
        _status.update { it.copy(state = PresenceState.UNKNOWN) }
    }

    companion object {
        private const val PROBE_INTERVAL_MS = 60_000L
        private const val PROBE_TIMEOUT_MS = 10_000L
        private const val AWAY_THRESHOLD = 3
    }
}
