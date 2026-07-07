package com.kimwash.smartclock.ui.iot

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Power
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kimwash.smartclock.domain.IotDevice
import com.kimwash.smartclock.domain.IotDeviceType
import com.kimwash.smartclock.ui.theme.Poppins
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun IotScreen(
    hasHub: Boolean,
    onLoad: suspend () -> Result<List<IotDevice>>,
    onToggle: suspend (IotDevice) -> Result<Unit>,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onClose() }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total > 120f) onClose() }, // 오른쪽으로 슬라이드 → 시계로 복귀
                    onHorizontalDrag = { _, delta -> total += delta },
                )
            },
        color = Color(0xFF0E1218),
    ) {
        if (!hasHub) {
            EmptyHub(onOpenSettings)
            return@Surface
        }

        var devices by remember { mutableStateOf<List<IotDevice>>(emptyList()) }
        var error by remember { mutableStateOf<String?>(null) }
        var loading by remember { mutableStateOf(true) }
        var refreshKey by remember { mutableIntStateOf(0) }
        var isToggling by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()

        LaunchedEffect(refreshKey) {
            loading = true
            onLoad()
                .onSuccess { devices = it; error = null }
                .onFailure { error = it.message }
            loading = false
        }

        // 화면이 열려 있는 동안 주기적 폴링으로 외부 상태 변경을 반영 (토글 진행 중에는 건너뜀)
        LaunchedEffect(Unit) {
            while (true) {
                delay(5000)
                if (!isToggling) onLoad().onSuccess { devices = it }
            }
        }

        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("스마트홈", color = Color.White, fontFamily = Poppins, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                if (loading) Text("불러오는 중…", color = Color(0xFFB8C0C8), fontSize = 13.sp)
            }
            Spacer(Modifier.height(12.dp))

            when {
                error != null -> Text(error!!, color = Color(0xFFE57373), fontSize = 14.sp)
                devices.isEmpty() && !loading ->
                    Text("제어 가능한 기기가 없습니다", color = Color(0xFFB8C0C8), fontSize = 14.sp)
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(devices, key = { it.id }) { device ->
                        DeviceCard(device) {
                            val target = !(device.isOn ?: false)
                            // 낙관적 업데이트: 탭 즉시 반영
                            devices = devices.map { if (it.id == device.id) it.copy(isOn = target) else it }
                            error = null
                            isToggling = true
                            scope.launch {
                                onToggle(device)
                                    .onSuccess {
                                        delay(2000) // 클라우드 상태 반영 대기 후 정합
                                        onLoad().onSuccess { devices = it }
                                    }
                                    .onFailure { e ->
                                        error = e.message
                                        // 실패 시 롤백
                                        devices = devices.map {
                                            if (it.id == device.id) it.copy(isOn = !target) else it
                                        }
                                    }
                                isToggling = false
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceCard(device: IotDevice, onToggle: () -> Unit) {
    val on = device.isOn == true
    val accent = if (on) Color(0xFFFFC107) else Color(0xFF3A4250)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (on) Color(0xFF22303F) else Color(0xFF181D24))
            .clickable(enabled = device.isOn != null, onClick = onToggle)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = device.icon(on),
                contentDescription = null,
                tint = if (on) accent else Color(0xFF8A93A0),
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.weight(1f))
            if (device.isOn != null) {
                Switch(checked = on, onCheckedChange = { onToggle() })
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = device.name,
            color = Color.White,
            fontFamily = Poppins,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val status = when {
            !device.reachable -> "오프라인"
            device.isOn == null -> device.detail ?: ""
            on -> device.detail?.let { "켜짐 · $it" } ?: "켜짐"
            else -> "꺼짐"
        }
        if (status.isNotEmpty()) {
            Text(status, color = Color(0xFFB8C0C8), fontFamily = Poppins, fontSize = 13.sp)
        }
    }
}

@Composable
private fun EmptyHub(onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("스마트홈 미설정", color = Color.White, fontFamily = Poppins, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "설정에서 DIRIGERA 허브를 페어링하세요",
            color = Color(0xFFB8C0C8),
            fontSize = 14.sp,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenSettings) { Text("설정 열기") }
    }
}

private fun IotDevice.icon(on: Boolean) = when (type) {
    IotDeviceType.OUTLET -> if (on) Icons.Filled.Power else Icons.Outlined.Power
    else -> if (on) Icons.Filled.Lightbulb else Icons.Outlined.Lightbulb
}
