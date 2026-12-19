package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.IvoryElevated
import com.example.ui.theme.LightGold
import com.example.ui.theme.LightInk
import com.example.ui.theme.LightInkMuted
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.OceanSapphire
import com.example.ui.theme.PearlWhite
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val ext = LocalLembataColors.current
    var started by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.88f,
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        label = "splash_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 720),
        label = "splash_alpha"
    )

    LaunchedEffect(Unit) {
        started = true
        delay(1700L)
        onFinished()
    }

    val bgColors = if (ext.isDark) {
        listOf(Color(0xD8061A2C), Color(0x990B2942), Color(0xE6061A2C))
    } else {
        listOf(Color(0xC2026EB2), Color(0x66E6F4FD), Color(0xEBF5FAFF))
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_lamalera_whale_bg_1797646591919),
            contentDescription = "Nelayan tradisional Lamalera sedang menangkap ikan paus di laut biru Lembata",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors = bgColors))
        )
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
                    .clip(RoundedCornerShape(30.dp))
                    .border(2.dp, ext.goldAccent.copy(alpha = 0.65f), RoundedCornerShape(30.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_lembata_logo),
                    contentDescription = "LEMBATA PRIME official golden whale logo",
                    modifier = Modifier.size(236.dp),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.height(26.dp))
            Text(
                text = "ONE APP. EVERY MEDIA. PURE EXPERIENCE.",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp
                ),
                color = if (ext.isDark) ext.champagne else OceanSapphire,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .width(130.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = ext.goldAccent,
                trackColor = ext.goldAccent.copy(alpha = 0.18f)
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Created & Developed by Erik Kamalera",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                ),
                color = if (ext.isDark) MaterialTheme.colorScheme.onSurfaceVariant else LightInk,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Kabupaten Lembata, Nusa Tenggara Timur",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = if (ext.isDark) ext.goldAccent.copy(alpha = 0.8f) else LightInkMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}
