package com.kimwash.smartclock.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kimwash.smartclock.R
import com.kimwash.smartclock.domain.AirGrade

// 대기질 등급 색상 (에어코리아 표준 색상에 가깝게)
val GradeGood = Color(0xFF2196F3)     // 파랑
val GradeModerate = Color(0xFF4CAF50) // 초록
val GradeBad = Color(0xFFFFB300)      // 노랑/주황
val GradeVeryBad = Color(0xFFE53935)  // 빨강
val GradeUnknown = Color(0xFF9E9E9E)  // 회색

fun AirGrade.color(): Color = when (this) {
    AirGrade.GOOD -> GradeGood
    AirGrade.MODERATE -> GradeModerate
    AirGrade.BAD -> GradeBad
    AirGrade.VERY_BAD -> GradeVeryBad
    AirGrade.UNKNOWN -> GradeUnknown
}

private val DarkColors = darkColorScheme(
    background = Color.Black,
    surface = Color(0xFF101418),
    onBackground = Color.White,
    onSurface = Color.White,
    primary = Color.White,
)

// Google Sans 와 유사한 기하학적 산세리프 (OFL, 번들 가능)
val Poppins = FontFamily(
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
)

private val AppTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.Light,
        fontSize = 132.sp,
        letterSpacing = (-2).sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
    ),
)

@Composable
fun SmartClockTheme(content: @Composable () -> Unit) {
    // 항상 어두운 테마 (시계 기기 특성)
    MaterialTheme(
        colorScheme = DarkColors,
        typography = AppTypography,
        content = content,
    )
}
