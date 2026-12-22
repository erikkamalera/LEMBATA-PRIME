package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightInk
import com.example.ui.theme.LightInkMuted
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.OceanSapphire
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val ext = LocalLembataColors.current
    var started by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.88f,
        animationSpec = tween(durationMillis = 780, easing = FastOutSlowInEasing),
        label = "splash_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 680),
        label = "splash_alpha"
    )

    LaunchedEffect(Unit) {
        started = true
        delay(1550L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    if (ext.isDark) listOf(Color(0xFF040720), Color(0xFF091347), Color(0xFF050826))
                    else listOf(Color(0xFFEAF1FF), Color(0xFFDCE7FF), Color(0xFFF3F6FF))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeonMagenta.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(size.width * 0.22f, size.height * 0.24f),
                    radius = size.maxDimension * 0.55f
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.22f, size.height * 0.24f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ElectricBlue.copy(alpha = 0.32f), Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.65f),
                    radius = size.maxDimension * 0.55f
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.82f, size.height * 0.65f)
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .scale(scale)
                .alpha(alpha)
        ) {
            Box(
                modifier = Modifier
                    .size(216.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(NeonMagenta.copy(alpha = 0.42f), ElectricBlue.copy(alpha = 0.22f), Color.Transparent)
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(182.dp)
                        .clip(RoundedCornerShape(34.dp))
                        .border(
                            3.dp,
                            Brush.linearGradient(listOf(ChampagneGold, ElectricBlue, NeonMagenta)),
                            RoundedCornerShape(34.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_lembata_logo),
                        contentDescription = "LEMBATA PRIME official logo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "LEMBATA PRIME",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.6.sp,
                    fontSize = 26.sp
                ),
                color = if (ext.isDark) Color.White else LightInk,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Play • Watch • Enjoy • Studio",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                color = if (ext.isDark) ChampagneGold else OceanSapphire,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .width(156.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = ChampagneGold,
                trackColor = NeonPurple.copy(alpha = 0.28f)
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Created & Developed by Erik Kamalera",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                ),
                color = if (ext.isDark) Color(0xFFB8C8F5) else LightInk,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Kabupaten Lembata, Nusa Tenggara Timur",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = if (ext.isDark) ElectricBlue.copy(alpha = 0.85f) else LightInkMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}
