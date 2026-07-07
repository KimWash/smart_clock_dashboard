package com.kimwash.smartclock.ui.clock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kimwash.smartclock.AppContainer
import com.kimwash.smartclock.data.repository.AirQualityRepository
import com.kimwash.smartclock.data.repository.IpLocationRepository
import com.kimwash.smartclock.data.repository.PresenceRepository
import com.kimwash.smartclock.data.repository.PresenceStatus
import com.kimwash.smartclock.data.repository.WeatherRepository
import com.kimwash.smartclock.data.settings.AppSettings
import com.kimwash.smartclock.data.settings.SettingsRepository
import com.kimwash.smartclock.data.settings.StationMode
import com.kimwash.smartclock.domain.AirQuality
import com.kimwash.smartclock.domain.GeoPoint
import com.kimwash.smartclock.domain.Weather
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

data class ClockUiState(
    val time: String = "--:--",
    val amPm: String = "",
    val date: String = "",
    val weather: Weather? = null,
    val air: AirQuality? = null,
    val settings: AppSettings = AppSettings(),
    val statusMessage: String? = null,
    val presence: PresenceStatus = PresenceStatus(),
)

class ClockViewModel(
    private val settingsRepository: SettingsRepository,
    private val weatherRepository: WeatherRepository,
    private val airQualityRepository: AirQualityRepository,
    private val ipLocationRepository: IpLocationRepository,
    private val presenceRepository: PresenceRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ClockUiState())
    val state: StateFlow<ClockUiState> = _state.asStateFlow()

    private val dateFormatter =
        DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)

    init {
        startClock()
        observeSettings()
        startPeriodicRefresh()
        observePresence()
    }

    private fun startClock() = viewModelScope.launch {
        while (true) {
            val now = LocalDateTime.now()
            val use24h = _state.value.settings.use24h
            val pattern = if (use24h) "HH:mm" else "h:mm"
            _state.update {
                it.copy(
                    time = now.format(DateTimeFormatter.ofPattern(pattern)),
                    amPm = if (use24h) "" else now.format(DateTimeFormatter.ofPattern("a", Locale.ENGLISH)),
                    date = now.format(dateFormatter),
                )
            }
            delay(1000)
        }
    }

    private fun observeSettings() = viewModelScope.launch {
        settingsRepository.settings.collect { settings ->
            _state.update { it.copy(settings = settings) }
        }
    }

    /** 재실 감지 상태 표시용. 실제 감시(BT 프로빙)는 PresenceMonitorService가 담당한다. */
    private fun observePresence() = viewModelScope.launch {
        presenceRepository.status.collect { status ->
            _state.update { it.copy(presence = status) }
        }
    }

    /** API 키/측정소 설정이 바뀌면 즉시 새로고침을 트리거. */
    private fun startPeriodicRefresh() = viewModelScope.launch {
        // 설정의 핵심 값이 바뀔 때마다 + 10분 주기로 새로고침
        settingsRepository.settings
            .map { it.copy(use24h = false) } // 시간 형식 변경은 새로고침 트리거 제외
            .distinctUntilChanged()
            .collect {
                refreshLoop()
            }
    }

    private var refreshJob: kotlinx.coroutines.Job? = null

    private fun refreshLoop() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            while (true) {
                refresh()
                delay(REFRESH_INTERVAL_MS)
            }
        }
    }

    fun save(settings: AppSettings) = viewModelScope.launch {
        settingsRepository.update(settings)
    }

    fun refresh() = viewModelScope.launch {
        val settings = _state.value.settings
        if (!settings.isConfigured) {
            _state.update { it.copy(statusMessage = "설정에서 API 키를 입력하세요") }
            return@launch
        }
        _state.update { it.copy(statusMessage = null) }

        val point = resolvePoint(settings)

        // 날씨
        weatherRepository.current(point, settings.openWeatherKey)
            .onSuccess { w -> _state.update { it.copy(weather = w) } }

        // 대기질
        val airResult = when (settings.stationMode) {
            StationMode.MANUAL ->
                if (settings.manualStation.isNotBlank()) {
                    airQualityRepository.byStation(settings.manualStation, settings.airKoreaKey)
                } else {
                    Result.failure(IllegalStateException("측정소명을 입력하세요"))
                }
            StationMode.AUTO ->
                airQualityRepository.byLocation(point, settings.airKoreaKey)
        }
        airResult.onSuccess { air -> _state.update { it.copy(air = air) } }
            .onFailure { e ->
                if (_state.value.air == null) {
                    _state.update { it.copy(statusMessage = "대기질: ${e.message}") }
                }
            }
    }

    /** IP 기반 위치(타임아웃 8초)를 우선 사용하고, 실패하면 설정한 수동 좌표를 사용. */
    private suspend fun resolvePoint(settings: AppSettings): GeoPoint {
        if (settings.useIpLocation) {
            withTimeoutOrNull(10_000) { ipLocationRepository.locate().getOrNull() }
                ?.let { return it }
        }
        return GeoPoint(settings.latitude, settings.longitude)
    }

    companion object {
        private const val REFRESH_INTERVAL_MS = 10 * 60 * 1000L

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ClockViewModel(
                        container.settingsRepository,
                        container.weatherRepository,
                        container.airQualityRepository,
                        container.ipLocationRepository,
                        container.presenceRepository,
                    ) as T
                }
            }
    }
}
