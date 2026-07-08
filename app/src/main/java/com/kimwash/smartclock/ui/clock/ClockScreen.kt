package com.kimwash.smartclock.ui.clock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import com.kimwash.smartclock.data.repository.PresenceStatus
import com.kimwash.smartclock.domain.AirGrade
import com.kimwash.smartclock.domain.AirQuality
import com.kimwash.smartclock.domain.PresenceState
import com.kimwash.smartclock.ui.theme.Poppins
import com.kimwash.smartclock.ui.theme.color

@Composable
fun ClockScreen(
    state: ClockUiState,
    onOpenSettings: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenIot: () -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scene = sceneFor(state.weather)
    val colors = contentColorsFor(scene)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onLongPress = { onOpenSettings() },
                )
            }
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total > 120f) onOpenDrawer()   // 오른쪽 슬라이드 → 앱 서랍
                        else if (total < -120f) onOpenIot() // 왼쪽 슬라이드 → IoT 대시보드
                    },
                    onHorizontalDrag = { _, delta -> total += delta },
                )
            },
    ) {
        // 날씨/주야에 따라 바뀌는 애니메이션 배경
        WeatherBackground(scene = scene)

        // 상단 중앙: 날씨 (아이콘 + 온도)
        state.weather?.let { w ->
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = w.icon(),
                    contentDescription = w.condition,
                    tint = colors.subtle,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${w.tempC}°",
                    color = colors.subtle,
                    fontFamily = Poppins,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // 좌상단: 미세먼지 요약 칩 + 재실 감지 상태
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 12.dp),
        ) {
            state.air?.let { air -> AirQualityChip(air = air, colors = colors) }
            if (state.settings.presenceEnabled && state.presence.state != PresenceState.UNKNOWN) {
                if (state.air != null) Spacer(Modifier.height(6.dp))
                PresenceChip(presence = state.presence, colors = colors)
            }
        }

        // 우상단: 설정 진입
        Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = "설정",
            tint = colors.subtle,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 16.dp)
                .clip(CircleShape)
                .pointerInput(Unit) { detectTapGestures(onTap = { onOpenSettings() }) }
                .size(28.dp),
        )

        // 중앙: 시계
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.Top) {
                if (state.amPm.isNotEmpty()) {
                    Text(
                        text = state.amPm,
                        color = colors.subtle,
                        fontFamily = Poppins,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 40.dp, end = 8.dp),
                    )
                }
                Text(
                    text = state.time,
                    color = colors.primary,
                    fontFamily = Poppins,
                    fontSize = 140.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            val subtitle = state.weather?.description ?: state.statusMessage
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.subtle,
                    fontFamily = Poppins,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        // 하단: 미세먼지 상세
        state.air?.let { air ->
            AirQualityDetail(
                air = air,
                colors = colors,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun AirQualityChip(air: AirQuality, colors: ClockColors, modifier: Modifier = Modifier) {
    val grade = air.pm25Grade.takeIf { it != AirGrade.UNKNOWN } ?: air.pm10Grade
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(grade.color()),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = grade.label(),
            color = colors.subtle,
            fontFamily = Poppins,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun PresenceChip(presence: PresenceStatus, colors: ClockColors, modifier: Modifier = Modifier) {
    val (dotColor, label) = when (presence.state) {
        PresenceState.HOME -> Color(0xFF4CAF50) to "재실"
        PresenceState.AWAY -> Color(0xFFE53935) to "외출"
        PresenceState.UNKNOWN -> Color(0xFF9E9E9E) to "감지중"
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            color = colors.subtle,
            fontFamily = Poppins,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun AirQualityDetail(air: AirQuality, colors: ClockColors, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Metric(label = "미세", value = air.pm10, grade = air.pm10Grade, colors = colors)
        Spacer(Modifier.width(18.dp))
        Metric(label = "초미세", value = air.pm25, grade = air.pm25Grade, colors = colors)
    }
}

@Composable
private fun Metric(label: String, value: Int?, grade: AirGrade, colors: ClockColors) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, color = colors.subtle, fontFamily = Poppins, fontSize = 17.sp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = value?.toString() ?: "--",
            color = grade.color(),
            fontFamily = Poppins,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

fun AirGrade.label(): String = when (this) {
    AirGrade.GOOD -> "좋음"
    AirGrade.MODERATE -> "보통"
    AirGrade.BAD -> "나쁨"
    AirGrade.VERY_BAD -> "매우나쁨"
    AirGrade.UNKNOWN -> "--"
}
