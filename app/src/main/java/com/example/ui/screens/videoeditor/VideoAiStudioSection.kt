package com.example.ui.screens.videoeditor

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiImageUiState
import com.example.ai.AiPlanUiState
import com.example.ai.AiRenderMp4UiState
import com.example.ai.AiStoryboardScene
import com.example.ai.AiVideoPlan
import com.example.ai.ExternalVideoBackendConfig
import com.example.ai.ExternalVideoProvider
import com.example.ai.ExternalVideoUiState
import com.example.ai.VideoAiParsers
import com.example.ai.VideoAiViewModel
import com.example.ai.validateExternalBackendUrl
import com.example.media.EditorAspectRatio
import com.example.ui.screens.aimusic.AiStudioColors
import com.example.ui.screens.aimusic.StudioCard
import com.example.ui.screens.aimusic.StudioInfoBanner
import com.example.ui.screens.aimusic.StudioPillButton
import com.example.ui.screens.aimusic.StudioSectionHeader
import kotlin.math.roundToInt

/**
 * Modular Stage 1 + Stage 2 AI Video Creation Studio inside Video Editor Tab 02:
 * - Panel 1 (Stage 1): Firebase AI Logic Storyboard, Viral Hook, Caption & Hashtag Planner
 * - Panel 2 (Stage 1): AI Scene Image Generator & Image-to-Image Editor (gemini-nano-banana-2.1)
 * - Panel 3 (Stage 1): Real on-device H.264 MP4 Storyboard Renderer (MediaCodec + MediaMuxer)
 * - Panel 4 (Stage 2): External Full-Motion Video AI Backend Client (Veo / Runway / Kling / Replicate)
 */
@Composable
fun VideoAiStudioSection(
    viewModel: VideoAiViewModel,
    activeRatio: EditorAspectRatio,
    onApplyPlanCaptions: (AiVideoPlan) -> Unit,
    onSpeakHook: (String) -> Unit,
    onAddImageClipToTimeline: (uri: String, label: String, durationSec: Int) -> Unit,
    onMediaSaved: (uri: String, fileName: String, isVideo: Boolean) -> Unit,
    onPlayVideo: (uri: String, fileName: String) -> Unit
) {
    val planState by viewModel.planState.collectAsStateWithLifecycle()
    val customImgState by viewModel.customImageState.collectAsStateWithLifecycle()
    val renderState by viewModel.renderState.collectAsStateWithLifecycle()
    val backendCfg by viewModel.backendConfig.collectAsStateWithLifecycle()
    val extJobState by viewModel.externalJobState.collectAsStateWithLifecycle()

    val styles = remember { VideoAiParsers.buildStoryboardStyles() }
    var topic by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(styles.first()) }
    var sceneCount by remember { mutableIntStateOf(3) }

    var customImgPrompt by remember { mutableStateOf("") }
    var editRefPhotoUri by remember { mutableStateOf<Uri?>(null) }

    var extPrompt by remember { mutableStateOf("") }
    var extDuration by remember { mutableIntStateOf(5) }
    var extRefPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var showBackendSetup by remember { mutableStateOf(!backendCfg.isConfigured) }
    var draftUrl by remember(backendCfg.baseUrl) { mutableStateOf(backendCfg.baseUrl) }
    var draftToken by remember(backendCfg.bearerToken) { mutableStateOf(backendCfg.bearerToken) }
    var draftProvider by remember(backendCfg.provider) { mutableStateOf(backendCfg.provider) }

    val editPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> editRefPhotoUri = uri }

    val extPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> extRefPhotoUri = uri }

    // 1. STAGE 1 — AI Storyboard & Script Generator (Firebase AI Logic)
    StudioCard(accent = AiStudioColors.Cyan) {
        StudioSectionHeader(
            title = "AI Storyboard, Hook & Skrip (Tahap 1)",
            subtitle = "Firebase AI Logic • Gemini 4 Hydrogen + fallback cepat",
            accent = AiStudioColors.Cyan,
            badge = "AKTIF"
        )
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("Ide / topik video (contoh: Wisata sunset Lembata 15 detik)") },
            modifier = Modifier.fillMaxWidth().testTag("ve_ai_topic_input"),
            minLines = 2
        )
        Text("Gaya Konten:", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            styles.forEach { st ->
                StudioPillButton(st, selectedStyle == st, AiStudioColors.Cyan) { selectedStyle = st }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Adegan:", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            listOf(3, 4, 5).forEach { cnt ->
                StudioPillButton("$cnt klip", sceneCount == cnt, AiStudioColors.Gold) { sceneCount = cnt }
            }
        }
        Button(
            onClick = { viewModel.generateStoryboardPlan(topic, selectedStyle, sceneCount, activeRatio) },
            enabled = planState !is AiPlanUiState.Loading && planState !is AiPlanUiState.Streaming,
            colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Cyan, contentColor = Color(0xFF040720)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ve_ai_plan_btn")
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(
                if (planState is AiPlanUiState.Loading || planState is AiPlanUiState.Streaming) "Menyusun Storyboard AI..."
                else "Buat Hook, Skrip & Storyboard AI",
                fontWeight = FontWeight.Bold
            )
        }

        when (val st = planState) {
            is AiPlanUiState.Loading -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = AiStudioColors.Cyan, strokeWidth = 2.dp)
                    Text("Menghubungi Gemini AI via Firebase App Check...", color = AiStudioColors.Cyan, fontSize = 12.sp)
                }
            }
            is AiPlanUiState.Streaming -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = AiStudioColors.Gold, strokeWidth = 2.dp)
                    Text("Menerima rancangan (${st.partialText.length} karakter)...", color = AiStudioColors.Gold, fontSize = 12.sp)
                }
            }
            is AiPlanUiState.Error -> {
                Text(st.message, color = AiStudioColors.Red, fontSize = 12.sp)
            }
            is AiPlanUiState.Success -> {
                val plan = st.plan
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(plan.title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    if (plan.viralHook.isNotBlank()) {
                        Text("Hook 3 Detik: \"${plan.viralHook}\"", color = AiStudioColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (plan.caption.isNotBlank()) {
                        Text("Caption: ${plan.caption}", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                    }
                    if (plan.hashtags.isNotEmpty()) {
                        Text(plan.hashtags.joinToString(" "), color = AiStudioColors.Cyan, fontSize = 11.sp)
                    }
                    Text("Mood Musik: ${plan.musicMood}", color = AiStudioColors.Green, fontSize = 11.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onApplyPlanCaptions(plan) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ve_ai_apply_captions_btn")
                        ) {
                            Icon(Icons.Default.Subtitles, contentDescription = null, tint = AiStudioColors.Cyan)
                            Spacer(Modifier.width(4.dp))
                            Text("Pasang Subtitle", color = Color.White, fontSize = 11.sp, maxLines = 1)
                        }
                        if (plan.viralHook.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onSpeakHook(plan.viralHook) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = AiStudioColors.Gold)
                                Spacer(Modifier.width(4.dp))
                                Text("Baca Hook", color = Color.White, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }

                    plan.scenes.forEach { scene ->
                        StoryboardSceneRow(
                            scene = scene,
                            onGenerateImage = { viewModel.generateImageForScene(scene.id, activeRatio) },
                            onAddToTimeline = {
                                scene.savedImageUri?.let { uriStr ->
                                    onAddImageClipToTimeline(uriStr, "AI_${scene.index}_${scene.title.take(10)}", scene.durationSec)
                                }
                            }
                        )
                    }
                }
            }
            is AiPlanUiState.Idle -> Unit
        }
    }

    // 2. STAGE 1 — Custom AI Scene Image Generator & Photo Remix (gemini-nano-banana-2.1)
    StudioCard(accent = AiStudioColors.Magenta) {
        StudioSectionHeader(
            title = "Generator & Edit Gambar AI (Tahap 1)",
            subtitle = "Model gemini-nano-banana-2.1 • memerlukan Firebase Blaze plan",
            accent = AiStudioColors.Magenta,
            badge = "IMAGE AI"
        )
        OutlinedTextField(
            value = customImgPrompt,
            onValueChange = { customImgPrompt = it },
            label = { Text("Prompt visual atau instruksi edit foto...") },
            modifier = Modifier.fillMaxWidth().testTag("ve_ai_img_prompt"),
            minLines = 2
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { editPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = AiStudioColors.Gold)
                Spacer(Modifier.width(4.dp))
                Text(if (editRefPhotoUri != null) "Foto Terpilih" else "Foto Referensi", color = Color.White, fontSize = 11.sp, maxLines = 1)
            }
            Button(
                onClick = { viewModel.generateCustomImage(customImgPrompt, activeRatio, editRefPhotoUri) },
                enabled = customImgState !is AiImageUiState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Magenta),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ve_ai_img_btn")
            ) {
                Text(if (editRefPhotoUri != null) "Edit Foto AI" else "Buat Gambar AI", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
        when (val im = customImgState) {
            is AiImageUiState.Loading -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = AiStudioColors.Magenta, strokeWidth = 2.dp)
                    Text("Mensintesis gambar AI (estimasi 30–60 detik)...", color = AiStudioColors.Magenta, fontSize = 12.sp)
                }
            }
            is AiImageUiState.Error -> {
                Text(im.message, color = AiStudioColors.Red, fontSize = 12.sp)
            }
            is AiImageUiState.Success -> {
                Image(
                    bitmap = im.bitmap.asImageBitmap(),
                    contentDescription = "Gambar hasil AI",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, AiStudioColors.Magenta.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                )
                im.savedUri?.let { saved ->
                    OutlinedButton(
                        onClick = { onAddImageClipToTimeline(saved.toString(), "AI_Image", 4) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Tambahkan Gambar AI ke Timeline", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
            is AiImageUiState.Idle -> Unit
        }
    }

    // 3. STAGE 1 — On-device H.264 MP4 Storyboard Renderer
    StudioCard(accent = AiStudioColors.Gold) {
        StudioSectionHeader(
            title = "Rakit Video AI ke MP4 (Lokal H.264)",
            subtitle = "Ken Burns zoom/pan + crossfade + subtitle • rasio ${activeRatio.label}",
            accent = AiStudioColors.Gold,
            badge = "MP4"
        )
        val readySceneCount = (planState as? AiPlanUiState.Success)?.plan?.scenes?.count { it.generatedBitmap != null } ?: 0
        val hasSingleImg = customImgState is AiImageUiState.Success
        Text(
            if (readySceneCount > 0) "$readySceneCount adegan bergambar siap dirakit menjadi video MP4."
            else if (hasSingleImg) "1 gambar AI kustom siap dirakit menjadi klip MP4 5 detik."
            else "Generate minimal 1 gambar adegan AI di atas untuk merakit file .mp4 asli.",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 12.sp
        )
        Button(
            onClick = { viewModel.renderStoryboardMp4(activeRatio, onMediaSaved) },
            enabled = renderState !is AiRenderMp4UiState.Rendering && (readySceneCount > 0 || hasSingleImg),
            colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Gold, contentColor = Color(0xFF040720)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ve_ai_render_mp4_btn")
        ) {
            Icon(Icons.Default.MovieCreation, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Rakit & Simpan Video AI (.mp4)", fontWeight = FontWeight.Black)
        }
        when (val rs = renderState) {
            is AiRenderMp4UiState.Rendering -> {
                LinearProgressIndicator(
                    progress = { rs.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = AiStudioColors.Gold
                )
                Text(rs.statusLabel, color = AiStudioColors.Gold, fontSize = 11.sp)
            }
            is AiRenderMp4UiState.Error -> Text(rs.message, color = AiStudioColors.Red, fontSize = 12.sp)
            is AiRenderMp4UiState.Success -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AiStudioColors.Green)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rs.fileName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${rs.sceneCount} adegan • ${(rs.durationMs / 1000f).roundToInt()}d tersimpan", color = AiStudioColors.Green, fontSize = 11.sp)
                    }
                    Button(
                        onClick = { onPlayVideo(rs.uri.toString(), rs.fileName) },
                        colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Green, contentColor = Color(0xFF040720)),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Putar video MP4")
                    }
                }
            }
            is AiRenderMp4UiState.Idle -> Unit
        }
    }

    // 4. STAGE 2 — External Full-Motion AI Video Backend Client (Veo / Runway / Kling / Replicate)
    StudioCard(accent = AiStudioColors.Blue) {
        StudioSectionHeader(
            title = "AI Video Gerak Penuh (Tahap 2 — Backend)",
            subtitle = "Klien proxy HTTPS untuk Google Veo, Runway, Kling, atau Replicate",
            accent = AiStudioColors.Blue,
            badge = if (backendCfg.isConfigured) "SIAP" else "SETUP"
        )
        StudioInfoBanner(
            text = "Untuk video AI gerak penuh (Text-to-Video / Image-to-Video), aplikasi ini tidak menyimpan API key di APK. Hubungkan ke server proxy HTTPS milik Anda sendiri (kunci provider, billing GPU, penyimpanan video, dan moderasi dijalankan di server Anda).",
            accent = AiStudioColors.Amber
        )
        OutlinedButton(
            onClick = { showBackendSetup = !showBackendSetup },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ve_ext_toggle_setup_btn")
        ) {
            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = AiStudioColors.Blue)
            Spacer(Modifier.width(6.dp))
            Text(
                if (showBackendSetup) "Sembunyikan Konfigurasi Proxy" else "Atur Backend Proxy (${backendCfg.provider.displayName})",
                color = Color.White,
                fontSize = 12.sp
            )
        }

        if (showBackendSetup) {
            Text("Pilih Provider:", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExternalVideoProvider.entries.forEach { p ->
                    StudioPillButton(p.displayName, draftProvider == p, AiStudioColors.Blue) { draftProvider = p }
                }
            }
            Text(draftProvider.note, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
            OutlinedTextField(
                value = draftUrl,
                onValueChange = { draftUrl = it },
                label = { Text("URL Proxy Backend HTTPS (https://api.domainanda.com)") },
                modifier = Modifier.fillMaxWidth().testTag("ve_ext_url_input"),
                singleLine = true
            )
            OutlinedTextField(
                value = draftToken,
                onValueChange = { draftToken = it },
                label = { Text("Bearer Token Sesi Pengguna (opsional)") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            val urlValidation = validateExternalBackendUrl(draftUrl)
            if (draftUrl.isNotBlank() && urlValidation != null) {
                Text(urlValidation, color = AiStudioColors.Red, fontSize = 11.sp)
            }
            Button(
                onClick = {
                    viewModel.updateBackendConfig(
                        ExternalVideoBackendConfig(
                            provider = draftProvider,
                            baseUrl = draftUrl.trim(),
                            bearerToken = draftToken.trim()
                        )
                    )
                    if (validateExternalBackendUrl(draftUrl) == null) showBackendSetup = false
                },
                colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Blue, contentColor = Color(0xFF040720)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ve_ext_save_cfg_btn")
            ) {
                Text("Simpan Konfigurasi Proxy", fontWeight = FontWeight.Bold)
            }
            Text(
                "Kontrak Endpoint Backend:\n• POST /v1/video/generate -> { jobId, status, progress }\n• GET /v1/video/jobs/{jobId} -> { jobId, status, progress, videoUrl }",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 10.sp
            )
        }

        OutlinedTextField(
            value = extPrompt,
            onValueChange = { extPrompt = it },
            label = { Text("Prompt video gerak penuh (mis: Drone flying over blue volcanic coast at golden hour)") },
            modifier = Modifier.fillMaxWidth().testTag("ve_ext_prompt_input"),
            minLines = 2
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { extPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text(if (extRefPhotoUri != null) "Image-to-Video ✓" else "Gambar Awal", color = Color.White, fontSize = 11.sp)
            }
            listOf(5, 8).forEach { sec ->
                StudioPillButton("${sec}d", extDuration == sec, AiStudioColors.Blue) { extDuration = sec }
            }
        }
        Button(
            onClick = {
                viewModel.submitExternalVideoJob(
                    prompt = extPrompt,
                    aspectRatioLabel = activeRatio.label,
                    durationSec = extDuration,
                    referencePhotoUri = extRefPhotoUri,
                    onSaved = onMediaSaved
                )
            },
            enabled = backendCfg.isConfigured &&
                extJobState !is ExternalVideoUiState.Submitting &&
                extJobState !is ExternalVideoUiState.Polling &&
                extJobState !is ExternalVideoUiState.Downloading,
            colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Blue, contentColor = Color(0xFF040720)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ve_ext_generate_btn")
        ) {
            Text(
                if (backendCfg.isConfigured) "Kirim Job ke ${backendCfg.provider.displayName}"
                else "Isi URL Proxy HTTPS Terlebih Dahulu",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }

        when (val ex = extJobState) {
            is ExternalVideoUiState.Submitting -> Text("Mengirim job ke ${ex.providerName}...", color = AiStudioColors.Blue, fontSize = 12.sp)
            is ExternalVideoUiState.Polling -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { (ex.job.progressPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = AiStudioColors.Blue
                )
                Text("Job ${ex.job.jobId} • ${ex.job.phase} (${ex.job.progressPercent}%)", color = AiStudioColors.Gold, fontSize = 11.sp)
            }
            is ExternalVideoUiState.Downloading -> Text("Mengunduh video MP4 hasil (${ex.jobId})...", color = AiStudioColors.Cyan, fontSize = 12.sp)
            is ExternalVideoUiState.Error -> Text(ex.message, color = AiStudioColors.Red, fontSize = 12.sp)
            is ExternalVideoUiState.Completed -> Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AiStudioColors.Green)
                Text(ex.fileName, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Button(
                    onClick = { onPlayVideo(ex.uri.toString(), ex.fileName) },
                    colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Green, contentColor = Color(0xFF040720)),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Putar video AI")
                }
            }
            is ExternalVideoUiState.Idle -> Unit
        }
    }
}

@Composable
private fun StoryboardSceneRow(
    scene: AiStoryboardScene,
    onGenerateImage: () -> Unit,
    onAddToTimeline: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(10.dp))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Adegan ${scene.index}: ${scene.title}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text("${scene.durationSec}d • ${scene.cameraMotion.label}", color = AiStudioColors.Gold, fontSize = 10.sp)
        }
        if (scene.overlayText.isNotBlank()) {
            Text("Teks Layar: \"${scene.overlayText}\"", color = AiStudioColors.Cyan, fontSize = 11.sp)
        }
        if (scene.narration.isNotBlank()) {
            Text("Narasi: ${scene.narration}", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
        }
        scene.generatedBitmap?.let { bmp ->
            if (!bmp.isRecycled) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Visual adegan ${scene.index}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                }
            }
        }
        scene.imageError?.let { err ->
            Text(err, color = AiStudioColors.Red, fontSize = 11.sp)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onGenerateImage,
                enabled = !scene.isGeneratingImage,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                if (scene.isGeneratingImage) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AiStudioColors.Magenta)
                    Spacer(Modifier.width(6.dp))
                    Text("30–60d...", color = Color.White, fontSize = 11.sp)
                } else {
                    Text(if (scene.generatedBitmap != null) "Buat Ulang" else "Buat Gambar AI", color = Color.White, fontSize = 11.sp)
                }
            }
            if (scene.savedImageUri != null) {
                Button(
                    onClick = onAddToTimeline,
                    colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Cyan, contentColor = Color(0xFF040720)),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("+ Timeline", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
    }
}
