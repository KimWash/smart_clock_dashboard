package com.kimwash.smartclock.ui.clock

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.kimwash.smartclock.domain.Weather
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class WeatherScene { CLEAR_DAY, CLEAR_NIGHT, CLOUDS_DAY, CLOUDS_NIGHT, RAIN, SNOW, THUNDER, FOG, DEFAULT }

fun sceneFor(weather: Weather?): WeatherScene {
    if (weather == null) return WeatherScene.DEFAULT
    val night = weather.iconCode.endsWith("n")
    return when (weather.conditionId) {
        in 200..299 -> WeatherScene.THUNDER
        in 300..399, in 500..599 -> WeatherScene.RAIN
        in 600..699 -> WeatherScene.SNOW
        in 700..799 -> WeatherScene.FOG
        800 -> if (night) WeatherScene.CLEAR_NIGHT else WeatherScene.CLEAR_DAY
        in 801..899 -> if (night) WeatherScene.CLOUDS_NIGHT else WeatherScene.CLOUDS_DAY
        else -> WeatherScene.DEFAULT
    }
}

/** 화면 텍스트/아이콘 색 (배경 밝기에 맞춤). */
data class ClockColors(val primary: Color, val subtle: Color)

private val LightContent = ClockColors(Color(0xFF1B2735), Color(0xCC22303F))
private val DarkContent = ClockColors(Color.White, Color(0xFFB8C0C8))

fun contentColorsFor(scene: WeatherScene): ClockColors = when (scene) {
    WeatherScene.CLOUDS_DAY, WeatherScene.SNOW, WeatherScene.FOG -> LightContent
    else -> DarkContent
}

private fun WeatherScene.gradient(): List<Color> = when (this) {
    WeatherScene.CLEAR_DAY -> listOf(Color(0xFF2E6FD6), Color(0xFF6FB0EE))
    WeatherScene.CLEAR_NIGHT -> listOf(Color(0xFF16224F), Color(0xFF3A4F9C))
    WeatherScene.CLOUDS_DAY -> listOf(Color(0xFF8FB1D8), Color(0xFFCBD8E6))
    WeatherScene.CLOUDS_NIGHT -> listOf(Color(0xFF1E2636), Color(0xFF394760))
    WeatherScene.RAIN -> listOf(Color(0xFF1F2A36), Color(0xFF3A4A5A))
    WeatherScene.SNOW -> listOf(Color(0xFF8794A8), Color(0xFFC6D2E0))
    WeatherScene.THUNDER -> listOf(Color(0xFF12162A), Color(0xFF2A3344))
    WeatherScene.FOG -> listOf(Color(0xFF9AA2AA), Color(0xFFC8CED4))
    WeatherScene.DEFAULT -> listOf(Color(0xFF000000), Color(0xFF0A0E14))
}

private fun WeatherScene.hasClouds() = this in setOf(
    WeatherScene.CLOUDS_DAY, WeatherScene.CLOUDS_NIGHT,
    WeatherScene.RAIN, WeatherScene.SNOW, WeatherScene.THUNDER,
)

private class Particle(val x: Float, val y: Float, val r: Float, val phase: Float, val speed: Float)

@Composable
fun WeatherBackground(scene: WeatherScene, modifier: Modifier = Modifier) {
    val timeSec = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var start = 0L
        while (true) {
            withFrameNanos { now ->
                if (start == 0L) start = now
                timeSec.floatValue = (now - start) / 1_000_000_000f
            }
        }
    }

    val stars = remember {
        val rnd = Random(42)
        List(70) { Particle(rnd.nextFloat(), rnd.nextFloat() * 0.9f, rnd.nextFloat() * 1.6f + 0.6f, rnd.nextFloat(), rnd.nextFloat() * 0.6f + 0.4f) }
    }
    val rain = remember {
        val rnd = Random(7)
        List(90) { Particle(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat() * 14f + 10f, rnd.nextFloat(), rnd.nextFloat() * 0.5f + 0.9f) }
    }
    val snow = remember {
        val rnd = Random(11)
        List(55) { Particle(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat() * 2.2f + 1.4f, rnd.nextFloat(), rnd.nextFloat() * 0.25f + 0.12f) }
    }
    // 구름은 화면 상단 띠에만 작고 부드럽게 배치 (중앙 시계 영역은 비움)
    val clouds = remember {
        val rnd = Random(23)
        List(4) { Particle(rnd.nextFloat(), rnd.nextFloat() * 0.16f + 0.02f, rnd.nextFloat() * 0.05f + 0.09f, rnd.nextFloat(), rnd.nextFloat() * 0.015f + 0.006f) }
    }

    val cloudAlpha = when (scene) {
        WeatherScene.CLOUDS_DAY -> 0.55f
        WeatherScene.SNOW -> 0.4f
        WeatherScene.CLOUDS_NIGHT -> 0.28f
        WeatherScene.RAIN -> 0.28f
        WeatherScene.THUNDER -> 0.22f
        else -> 0f
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1) 하늘 + 광원 + 별/안개 (배경)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = timeSec.floatValue
            drawRect(brush = Brush.verticalGradient(scene.gradient()))
            when (scene) {
                WeatherScene.CLEAR_DAY -> drawSunBloom()
                WeatherScene.CLEAR_NIGHT -> {
                    drawCornerGlow(Color.White.copy(alpha = 0.10f))
                    drawStars(stars, t)
                }
                WeatherScene.CLOUDS_NIGHT -> drawStars(stars.take(28), t)
                WeatherScene.FOG -> drawFog(t)
                else -> Unit
            }
        }

        // 2) 구름 레이어 (소프트 + 블러)
        if (scene.hasClouds()) {
            val cloudModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.fillMaxSize().blur(16.dp)
            } else {
                Modifier.fillMaxSize()
            }
            Canvas(modifier = cloudModifier) {
                val t = timeSec.floatValue
                clouds.forEach { c ->
                    val x = (((t * c.speed + c.phase) % 1.4f) - 0.2f) * size.width
                    drawSoftCloud(
                        cx = x,
                        cy = c.y * size.height,
                        scale = c.r * size.width,
                        alpha = cloudAlpha,
                    )
                }
            }
        }

        // 3) 강수 / 섬광 (전경)
        if (scene == WeatherScene.RAIN || scene == WeatherScene.THUNDER ||
            scene == WeatherScene.SNOW
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val t = timeSec.floatValue
                when (scene) {
                    WeatherScene.RAIN, WeatherScene.THUNDER -> drawRain(rain, t)
                    WeatherScene.SNOW -> drawSnow(snow, t)
                    else -> Unit
                }
                if (scene == WeatherScene.THUNDER) drawLightningFlash(t)
            }
        }
    }
}

private fun DrawScope.drawStars(stars: List<Particle>, t: Float) {
    stars.forEach { s ->
        val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(2f * PI.toFloat() * (t * s.speed + s.phase)))
        drawCircle(
            color = Color.White.copy(alpha = twinkle.coerceIn(0f, 1f)),
            radius = s.r,
            center = Offset(s.x * size.width, s.y * size.height),
        )
    }
}

/** 맑은 낮: 우상단 코너의 부드러운 햇빛 블룸. */
private fun DrawScope.drawSunBloom() {
    val center = Offset(size.width * 0.92f, size.height * 0.06f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0f)),
            center = center,
            radius = size.width * 0.6f,
        ),
        radius = size.width * 0.6f,
        center = center,
    )
}

private fun DrawScope.drawCornerGlow(color: Color) {
    val center = Offset(size.width * 0.5f, size.height * 0.08f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color, Color.Transparent),
            center = center,
            radius = size.width * 0.4f,
        ),
        radius = size.width * 0.4f,
        center = center,
    )
}

/** 여러 개의 radial 그라데이션 퍼프로 만든 부드러운 구름. */
private fun DrawScope.drawSoftCloud(cx: Float, cy: Float, scale: Float, alpha: Float) {
    val puffs = listOf(
        Triple(0f, 0f, 1.0f),
        Triple(0.6f, 0.08f, 0.78f),
        Triple(-0.55f, 0.1f, 0.72f),
        Triple(0.2f, -0.14f, 0.74f),
    )
    puffs.forEach { (dx, dy, rr) ->
        val radius = scale * rr
        val center = Offset(cx + dx * scale, cy + dy * scale)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = alpha),
                    Color.White.copy(alpha = alpha * 0.35f),
                    Color.White.copy(alpha = 0f),
                ),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}

private fun DrawScope.drawRain(rain: List<Particle>, t: Float) {
    val color = Color.White.copy(alpha = 0.35f)
    rain.forEach { d ->
        val yNorm = (t * d.speed + d.phase) % 1f
        val x = d.x * size.width
        val y = yNorm * size.height
        drawLine(color = color, start = Offset(x, y), end = Offset(x - 3f, y + d.r), strokeWidth = 2f)
    }
}

private fun DrawScope.drawSnow(snow: List<Particle>, t: Float) {
    snow.forEach { s ->
        val yNorm = (t * s.speed + s.phase) % 1f
        val sway = 0.02f * sin(2f * PI.toFloat() * (t * 0.3f + s.phase))
        val x = (s.x + sway) * size.width
        val y = yNorm * size.height
        drawCircle(Color.White.copy(alpha = 0.9f), s.r, Offset(x, y))
    }
}

private fun DrawScope.drawFog(t: Float) {
    val color = Color.White.copy(alpha = 0.07f)
    for (i in 0..3) {
        val y = size.height * (0.3f + i * 0.18f)
        val x = (((t * 0.03f + i * 0.25f) % 1.4f) - 0.2f) * size.width
        drawCircle(color, size.width * 0.5f, Offset(x, y))
    }
}

private fun DrawScope.drawLightningFlash(t: Float) {
    val phase = t % 3.5f
    val intensity = when {
        phase < 0.08f -> 1f - phase / 0.08f
        phase in 0.16f..0.24f -> 1f - (phase - 0.16f) / 0.08f
        else -> 0f
    }
    if (intensity > 0f) drawRect(color = Color.White.copy(alpha = 0.45f * intensity))
}
