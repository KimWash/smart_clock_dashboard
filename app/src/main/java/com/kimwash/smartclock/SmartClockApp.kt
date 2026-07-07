package com.kimwash.smartclock

import android.app.Application
import com.kimwash.smartclock.service.PresenceMonitorService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

class SmartClockApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // 설정에서 재실 감지를 켜고 대상 아이폰이 지정되면 포그라운드 서비스를 기동/중지한다.
        container.settingsRepository.settings
            .map { it.presenceEnabled && it.pairedPhoneAddress.isNotBlank() }
            .distinctUntilChanged()
            .onEach { shouldRun ->
                if (shouldRun) PresenceMonitorService.start(this) else PresenceMonitorService.stop(this)
            }
            .launchIn(appScope)
    }
}
