package com.starboyzind.metaforgepro.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starboyzind.metaforgepro.R
import com.starboyzind.metaforgepro.config.AppConfig
import com.starboyzind.metaforgepro.ui.theme.LocalStudioTokens

@Composable
fun StudioLoadingScreen(
    message: String = stringResource(R.string.loading_studio),
    modifier: Modifier = Modifier
) {
    val tokens = LocalStudioTokens.current
    val infinite = rememberInfiniteTransition(label = "studio_loader")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.bgDeep),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp)
        ) {
            Canvas(modifier = Modifier.size(96.dp)) {
                rotate(spin) {
                    drawCircle(
                        color = tokens.accentCyan.copy(alpha = 0.35f),
                        radius = size.minDimension / 2f,
                        style = Stroke(width = 4f)
                    )
                    drawArc(
                        color = tokens.accentCyan,
                        startAngle = 0f,
                        sweepAngle = 110f,
                        useCenter = false,
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = tokens.accentAmber,
                        startAngle = 180f,
                        sweepAngle = 80f,
                        useCenter = false,
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                }
                drawCircle(
                    color = tokens.accentCyan.copy(alpha = pulse),
                    radius = 14f,
                    center = Offset(size.width / 2f, size.height / 2f)
                )
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = AppConfig.APP_NAME,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = tokens.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                color = tokens.signalEmerald.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, tokens.signalEmerald.copy(alpha = 0.4f))
            ) {
                Text(
                    text = stringResource(R.string.offline_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.signalEmerald,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            LinearProgressIndicator(
                color = tokens.accentCyan,
                trackColor = tokens.borderHairline,
                modifier = Modifier
                    .width(200.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = message,
                fontSize = 13.sp,
                color = tokens.textMuted
            )
        }
    }
}
