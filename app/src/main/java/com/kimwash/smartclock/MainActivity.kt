package com.kimwash.smartclock

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kimwash.smartclock.ui.clock.ClockScreen
import com.kimwash.smartclock.ui.clock.ClockViewModel
import com.kimwash.smartclock.ui.drawer.AppDrawerScreen
import com.kimwash.smartclock.ui.iot.IotScreen
import com.kimwash.smartclock.ui.settings.SettingsScreen
import com.kimwash.smartclock.ui.theme.SmartClockTheme

private enum class Screen { CLOCK, SETTINGS, DRAWER, IOT }

class MainActivity : ComponentActivity() {

    private val container by lazy { (application as SmartClockApp).container }

    private val viewModel: ClockViewModel by viewModels {
        ClockViewModel.factory(container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            SmartClockTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                var screen by remember { mutableStateOf(Screen.CLOCK) }

                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        when (targetState) {
                            Screen.DRAWER ->
                                (slideInHorizontally(tween(280)) { it } + fadeIn()) togetherWith
                                    (slideOutHorizontally(tween(280)) { -it / 4 } + fadeOut())
                            Screen.IOT ->
                                (slideInHorizontally(tween(280)) { -it } + fadeIn()) togetherWith
                                    (slideOutHorizontally(tween(280)) { it / 4 } + fadeOut())
                            else -> fadeIn(tween(200)) togetherWith fadeOut(tween(200))
                        }
                    },
                    label = "screen",
                ) { target ->
                    when (target) {
                        Screen.CLOCK -> ClockScreen(
                            state = state,
                            onOpenSettings = { screen = Screen.SETTINGS },
                            onOpenDrawer = { screen = Screen.DRAWER },
                            onOpenIot = { screen = Screen.IOT },
                            onTap = { viewModel.refresh() },
                        )
                        Screen.SETTINGS -> SettingsScreen(
                            initial = state.settings,
                            onSave = {
                                viewModel.save(it)
                                screen = Screen.CLOCK
                            },
                            onClose = { screen = Screen.CLOCK },
                            onSetDefaultLauncher = { openHomeSettings() },
                            onPairStart = { ip -> container.iotRepository.startPairing(ip) },
                            onPairComplete = { ip -> container.iotRepository.completePairing(ip) },
                            onListBondedPhones = { container.presenceRepository.bondedPhones() },
                            onOpenBluetoothSettings = { openBluetoothSettings() },
                            onLoadIotDevices = { container.iotRepository.devices(state.settings) },
                        )
                        Screen.DRAWER -> AppDrawerScreen(
                            onLaunch = { launchApp(it) },
                            onClose = { screen = Screen.CLOCK },
                        )
                        Screen.IOT -> IotScreen(
                            hasHub = state.settings.hasIot,
                            onLoad = { container.iotRepository.devices(state.settings) },
                            onToggle = { device ->
                                container.iotRepository.setOn(
                                    device,
                                    state.settings,
                                    !(device.isOn ?: false),
                                )
                            },
                            onClose = { screen = Screen.CLOCK },
                            onOpenSettings = { screen = Screen.SETTINGS },
                        )
                    }
                }
            }
        }
    }

    private fun launchApp(packageName: String) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            startActivity(intent)
        } else {
            Toast.makeText(this, "실행할 수 없는 앱입니다", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openHomeSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    private fun openBluetoothSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }
    }
}
