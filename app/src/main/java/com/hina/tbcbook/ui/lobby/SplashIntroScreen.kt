package com.hina.tbcbook.ui.lobby

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashIntroScreen(
    onFinished: () -> Unit
) {
    val alphaAnim = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(0.93f) }
    val lineWidthFrac = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // 0.0s -> 1.3s: Hiện dần lên + phóng nhẹ mượt
        val fadeInJob = launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1300, easing = FastOutSlowInEasing)
            )
        }
        val scaleInJob = launch {
            scaleAnim.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 1500, easing = LinearOutSlowInEasing)
            )
        }
        val lineInJob = launch {
            delay(250)
            lineWidthFrac.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing)
            )
        }
        fadeInJob.join()
        scaleInJob.join()
        lineInJob.join()

        // 1.5s -> 2.7s: Giữ chữ sáng rõ
        delay(1200)

        // 2.7s -> 4.0s: Từ từ mờ đi rồi chuyển vào giao diện chính
        val fadeOutJob = launch {
            alphaAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 1300, easing = FastOutSlowInEasing)
            )
        }
        val scaleOutJob = launch {
            scaleAnim.animateTo(
                targetValue = 1.04f,
                animationSpec = tween(durationMillis = 1300, easing = FastOutSlowInEasing)
            )
        }
        fadeOutJob.join()
        scaleOutJob.join()

        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .alpha(alphaAnim.value)
                .scale(scaleAnim.value)
        ) {
            Text(
                text = "Miyan hina",
                color = Color.White,
                fontSize = 38.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 6.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .width((160f * lineWidthFrac.value).dp)
                    .height(1.5.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xCC64D2FF),
                                Color.White,
                                Color(0xCC64D2FF),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}
