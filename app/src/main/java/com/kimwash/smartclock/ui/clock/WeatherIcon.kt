package com.kimwash.smartclock.ui.clock

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import com.kimwash.smartclock.domain.Weather

/** OpenWeather condition id + 주/야 → Material 아이콘. */
fun Weather.icon(): ImageVector {
    val isNight = iconCode.endsWith("n")
    return when (conditionId) {
        in 200..299 -> Icons.Outlined.Thunderstorm
        in 300..399 -> Icons.Outlined.Grain      // 이슬비
        in 500..599 -> Icons.Outlined.Grain      // 비
        in 600..699 -> Icons.Outlined.AcUnit      // 눈
        in 700..799 -> Icons.Outlined.Air         // 안개/연무
        800 -> if (isNight) Icons.Outlined.Bedtime else Icons.Outlined.WbSunny
        in 801..899 -> Icons.Outlined.Cloud       // 구름
        else -> Icons.Outlined.Cloud
    }
}
