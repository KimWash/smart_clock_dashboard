package com.kimwash.smartclock.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kimwash.smartclock.data.settings.AppSettings
import com.kimwash.smartclock.data.settings.StationMode
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    initial: AppSettings,
    onSave: (AppSettings) -> Unit,
    onClose: () -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onPairStart: suspend (String) -> Result<Unit>,
    onPairComplete: suspend (String) -> Result<String>,
) {
    var openWeatherKey by remember { mutableStateOf(initial.openWeatherKey) }
    var airKoreaKey by remember { mutableStateOf(initial.airKoreaKey) }
    var stationMode by remember { mutableStateOf(initial.stationMode) }
    var manualStation by remember { mutableStateOf(initial.manualStation) }
    var latitude by remember { mutableStateOf(initial.latitude.toString()) }
    var longitude by remember { mutableStateOf(initial.longitude.toString()) }
    var useIpLocation by remember { mutableStateOf(initial.useIpLocation) }
    var use24h by remember { mutableStateOf(initial.use24h) }
    var dirigeraIp by remember { mutableStateOf(initial.dirigeraIp) }
    var dirigeraToken by remember { mutableStateOf(initial.dirigeraToken) }
    var smartThingsToken by remember { mutableStateOf(initial.smartThingsToken) }
    var pairStarted by remember { mutableStateOf(false) }
    var pairMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF101418)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text("설정", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = openWeatherKey,
                onValueChange = { openWeatherKey = it },
                label = { Text("OpenWeather API 키") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = airKoreaKey,
                onValueChange = { airKoreaKey = it },
                label = { Text("에어코리아 API 키 (디코딩 키)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            Text("측정소 선택", color = Color.White, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = stationMode == StationMode.AUTO,
                    onClick = { stationMode = StationMode.AUTO },
                    label = { Text("현재 위치 자동") },
                )
                FilterChip(
                    selected = stationMode == StationMode.MANUAL,
                    onClick = { stationMode = StationMode.MANUAL },
                    label = { Text("직접 입력") },
                )
            }

            if (stationMode == StationMode.MANUAL) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = manualStation,
                    onValueChange = { manualStation = it },
                    label = { Text("측정소명 (예: 종로구)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(12.dp))
            Text("위치", color = Color.White, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "IP 기반 자동 위치",
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = useIpLocation, onCheckedChange = { useIpLocation = it })
            }
            if (!useIpLocation) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latitude,
                        onValueChange = { latitude = it },
                        label = { Text("위도") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = longitude,
                        onValueChange = { longitude = it },
                        label = { Text("경도") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("24시간 형식", color = Color.White, modifier = Modifier.weight(1f))
                Switch(checked = use24h, onCheckedChange = { use24h = it })
            }

            Spacer(Modifier.height(16.dp))
            Text("스마트홈 (IKEA DIRIGERA)", color = Color.White, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = dirigeraIp,
                onValueChange = { dirigeraIp = it },
                label = { Text("허브 IP (예: 192.168.0.30)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        pairMsg = "페어링 시작 중…"
                        scope.launch {
                            onPairStart(dirigeraIp.trim())
                                .onSuccess {
                                    pairStarted = true
                                    pairMsg = "허브 밑면의 액션 버튼을 누른 뒤 [완료]를 누르세요"
                                }
                                .onFailure { pairMsg = "실패: ${it.message}" }
                        }
                    },
                    enabled = dirigeraIp.isNotBlank(),
                ) { Text("페어링 시작") }

                Button(
                    onClick = {
                        pairMsg = "토큰 발급 중…"
                        scope.launch {
                            onPairComplete(dirigeraIp.trim())
                                .onSuccess {
                                    dirigeraToken = it
                                    pairStarted = false
                                    pairMsg = "연결됨 ✓ (저장을 눌러 적용)"
                                }
                                .onFailure { pairMsg = "실패: ${it.message}" }
                        }
                    },
                    enabled = pairStarted,
                ) { Text("완료") }
            }
            val statusText = pairMsg ?: if (dirigeraToken.isNotBlank()) "연결됨 ✓" else "연결 안 됨"
            Text(statusText, color = Color(0xFFB8C0C8), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))

            Spacer(Modifier.height(12.dp))
            Text("스마트홈 (SmartThings)", color = Color.White, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = smartThingsToken,
                onValueChange = { smartThingsToken = it },
                label = { Text("Personal Access Token (PAT)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = onSetDefaultLauncher,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("기본 홈(런처)으로 지정")
            }

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onClose) { Text("닫기") }
                Spacer(Modifier.height(0.dp))
                Button(onClick = {
                    onSave(
                        AppSettings(
                            openWeatherKey = openWeatherKey,
                            airKoreaKey = airKoreaKey,
                            stationMode = stationMode,
                            manualStation = manualStation,
                            latitude = latitude.toDoubleOrNull() ?: initial.latitude,
                            longitude = longitude.toDoubleOrNull() ?: initial.longitude,
                            useIpLocation = useIpLocation,
                            use24h = use24h,
                            dirigeraIp = dirigeraIp,
                            dirigeraToken = dirigeraToken,
                            smartThingsToken = smartThingsToken,
                        ),
                    )
                }) { Text("저장") }
            }
        }
    }
}
