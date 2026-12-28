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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.ui.components.PremiumButton
import com.example.ui.components.PremiumButtonTier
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
            title = "Ide & Naskah Video",
            subtitle = "Susun hook, caption & urutan adegan otomatis",
            accent = AiStudioColors.Cyan,
            badge = "SIAP"
        )
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("Ide / topik video (contoh: Wisata sunset Lembata 15 detik)", color = Color.White.copy(alpha = 0.65f)) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = AiStudioColors.Cyan,
                focusedBorderColor = AiStudioColors.Cyan,
                unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
            ),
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
        val isPlanBusy = planState is AiPlanUiState.Loading || planState is AiPlanUiState.Streaming
        PremiumButton(
            text = if (isPlanBusy) "Menyusun Storyboard AI..." else "Buat Hook, Skrip & Storyboard AI",
            onClick = { viewModel.generateStoryboardPlan(topic, selectedStyle, sceneCount, activeRatio) },
            enabled = !isPlanBusy,
            isLoading = isPlanBusy,
            tier = PremiumButtonTier.PRIMARY,
            leadingIcon = Icons.Default.AutoAwesome,
            accentColor = AiStudioColors.Cyan,
            contentColor = Color(0xFF040720),
            fontSize = 13.sp,
            cornerRadius = 14.dp,
            modifier = Modifier.fillMaxWidth(),
            testTag = "ve_ai_plan_btn"
        )

        when (val st = planState) {
            is AiPlanUiState.Loading -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = AiStudioColors.Cyan, strokeWidth = 2.dp)
                    Text("Menyusun ide & naskah video otomatis...", color = AiStudioColors.Cyan, fontSize = 12.sp)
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
                        PremiumButton(
                            text = "Pasang Subtitle",
                            onClick = { onApplyPlanCaptions(plan) },
                            tier = PremiumButtonTier.SECONDARY,
                            leadingIcon = Icons.Default.Subtitles,
                            accentColor = AiStudioColors.Cyan,
                            contentColor = Color.White,
                            fontSize = 11.sp,
                            cornerRadius = 12.dp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f),
                            testTag = "ve_ai_apply_captions_btn"
                        )
                        if (plan.viralHook.isNotBlank()) {
                            PremiumButton(
                                text = "Baca Hook",
                                onClick = { onSpeakHook(plan.viralHook) },
                                tier = PremiumButtonTier.SECONDARY,
                                leadingIcon = Icons.Default.RecordVoiceOver,
                                accentColor = AiStudioColors.Gold,
                                contentColor = Color.White,
                                fontSize = 11.sp,
                                cornerRadius = 12.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            )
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
            title = "Buat & Edit Gambar",
            subtitle = "Hasilkan atau ubah gambar adegan dari teks",
            accent = AiStudioColors.Magenta,
            badge = "GAMBAR"
        )
        OutlinedTextField(
            value = customImgPrompt,
            onValueChange = { customImgPrompt = it },
            label = { Text("Deskripsikan gambar atau perubahan foto...", color = Color.White.copy(alpha = 0.65f)) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = AiStudioColors.Magenta,
                focusedBorderColor = AiStudioColors.Magenta,
                unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
            ),
            modifier = Modifier.fillMaxWidth().testTag("ve_ai_img_prompt"),
            minLines = 2
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PremiumButton(
                text = if (editRefPhotoUri != null) "Foto Terpilih" else "Foto Referensi",
                onClick = { editPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                tier = PremiumButtonTier.SECONDARY,
                leadingIcon = Icons.Default.AddPhotoAlternate,
                accentColor = AiStudioColors.Gold,
                contentColor = Color.White,
                fontSize = 11.sp,
                cornerRadius = 12.dp,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            )
            val isImgBusy = customImgState is AiImageUiState.Loading
            PremiumButton(
                text = if (editRefPhotoUri != null) "Edit Foto AI" else "Buat Gambar AI",
                onClick = { viewModel.generateCustomImage(customImgPrompt, activeRatio, editRefPhotoUri) },
                enabled = !isImgBusy,
                isLoading = isImgBusy,
                tier = PremiumButtonTier.PRIMARY,
                accentColor = AiStudioColors.Magenta,
                contentColor = Color.White,
                fontSize = 12.sp,
                cornerRadius = 12.dp,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f),
                testTag = "ve_ai_img_btn"
            )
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
                    PremiumButton(
                        text = "Tambahkan Gambar AI ke Timeline",
                        onClick = { onAddImageClipToTimeline(saved.toString(), "AI_Image", 4) },
                        tier = PremiumButtonTier.SECONDARY,
                        accentColor = AiStudioColors.Magenta,
                        contentColor = Color.White,
                        fontSize = 12.sp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            is AiImageUiState.Idle -> Unit
        }
    }

    // 3. STAGE 1 — On-device H.264 MP4 Storyboard Renderer
    StudioCard(accent = AiStudioColors.Gold) {
        StudioSectionHeader(
            title = "Rakit Video ke MP4",
            subtitle = "Efek gerak halus, transisi & subtitle • rasio ${activeRatio.label}",
            accent = AiStudioColors.Gold,
            badge = "MP4"
        )
        val readySceneCount = (planState as? AiPlanUiState.Success)?.plan?.scenes?.count { it.generatedBitmap != null } ?: 0
        val hasSingleImg = customImgState is AiImageUiState.Success
        Text(
            if (readySceneCount > 0) "$readySceneCount adegan bergambar siap dirakit menjadi video MP4."
            else if (hasSingleImg) "1 gambar AI kustom siap dirakit menjadi klip MP4 5 detik."
            else "Buat minimal 1 gambar adegan AI di atas untuk merakit file .mp4 asli.",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 12.sp
        )
        val isRendering = renderState is AiRenderMp4UiState.Rendering
        PremiumButton(
            text = if (isRendering) "Merakit Video MP4..." else "Rakit & Simpan Video AI (.mp4)",
            onClick = { viewModel.renderStoryboardMp4(activeRatio, onMediaSaved) },
            enabled = !isRendering && (readySceneCount > 0 || hasSingleImg),
            isLoading = isRendering,
            tier = PremiumButtonTier.PRIMARY,
            leadingIcon = Icons.Default.MovieCreation,
            accentColor = AiStudioColors.Gold,
            contentColor = Color(0xFF040720),
            fontSize = 13.sp,
            cornerRadius = 14.dp,
            modifier = Modifier.fillMaxWidth(),
            testTag = "ve_ai_render_mp4_btn"
        )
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
            title = "Video Gerak Penuh",
            subtitle = "Terhubung ke layanan Google Veo, Runway, Kling, atau Replicate",
            accent = AiStudioColors.Blue,
            badge = if (backendCfg.isConfigured) "SIAP" else "ATUR"
        )
        StudioInfoBanner(
            text = "Fitur ini memerlukan alamat server HTTPS yang sudah terhubung ke penyedia video pilihan Anda.",
            accent = AiStudioColors.Amber
        )
        PremiumButton(
            text = if (showBackendSetup) "Tutup Pengaturan Server" else "Atur Server Video (${backendCfg.provider.displayName})",
            onClick = { showBackendSetup = !showBackendSetup },
            tier = PremiumButtonTier.SECONDARY,
            leadingIcon = Icons.Default.CloudUpload,
            accentColor = AiStudioColors.Blue,
            contentColor = Color.White,
            fontSize = 12.sp,
            cornerRadius = 12.dp,
            modifier = Modifier.fillMaxWidth(),
            testTag = "ve_ext_toggle_setup_btn"
        )

        if (showBackendSetup) {
            Text("Pilih Layanan:", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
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
                label = { Text("Alamat Server HTTPS (contoh: https://api.domainanda.com)", color = Color.White.copy(alpha = 0.65f)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = AiStudioColors.Blue,
                    focusedBorderColor = AiStudioColors.Blue,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth().testTag("ve_ext_url_input"),
                singleLine = true
            )
            OutlinedTextField(
                value = draftToken,
                onValueChange = { draftToken = it },
                label = { Text("Token Akses (opsional)", color = Color.White.copy(alpha = 0.65f)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = AiStudioColors.Blue,
                    focusedBorderColor = AiStudioColors.Blue,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                ),
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            val urlValidation = validateExternalBackendUrl(draftUrl)
            if (draftUrl.isNotBlank() && urlValidation != null) {
                Text(urlValidation, color = AiStudioColors.Red, fontSize = 11.sp)
            }
            PremiumButton(
                text = "Simpan Pengaturan",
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
                tier = PremiumButtonTier.PRIMARY,
                accentColor = AiStudioColors.Blue,
                contentColor = Color(0xFF040720),
                fontSize = 12.5.sp,
                cornerRadius = 12.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "ve_ext_save_cfg_btn"
            )
            Text(
                "Masukkan alamat HTTPS server yang terhubung ke layanan video pilihan Anda.",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 10.sp
            )
        }

        OutlinedTextField(
            value = extPrompt,
            onValueChange = { extPrompt = it },
            label = { Text("Deskripsikan adegan video (contoh: Drone di atas pantai biru saat senja)", color = Color.White.copy(alpha = 0.65f)) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = AiStudioColors.Blue,
                focusedBorderColor = AiStudioColors.Blue,
                unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
            ),
            modifier = Modifier.fillMaxWidth().testTag("ve_ext_prompt_input"),
            minLines = 2
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PremiumButton(
                text = if (extRefPhotoUri != null) "Gambar Terpilih ✓" else "Gambar Awal",
                onClick = { extPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                tier = PremiumButtonTier.SECONDARY,
                contentColor = Color.White,
                fontSize = 11.sp,
                cornerRadius = 12.dp,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            )
            listOf(5, 8).forEach { sec ->
                StudioPillButton("${sec}d", extDuration == sec, AiStudioColors.Blue) { extDuration = sec }
            }
        }
        val extBusy = extJobState is ExternalVideoUiState.Submitting ||
            extJobState is ExternalVideoUiState.Polling ||
            extJobState is ExternalVideoUiState.Downloading
        PremiumButton(
            text = if (backendCfg.isConfigured) "Buat Video dengan ${backendCfg.provider.displayName}"
            else "Hubungkan Server Terlebih Dahulu",
            onClick = {
                viewModel.submitExternalVideoJob(
                    prompt = extPrompt,
                    aspectRatioLabel = activeRatio.label,
                    durationSec = extDuration,
                    referencePhotoUri = extRefPhotoUri,
                    onSaved = onMediaSaved
                )
            },
            enabled = backendCfg.isConfigured && !extBusy,
            isLoading = extBusy,
            tier = PremiumButtonTier.PRIMARY,
            accentColor = AiStudioColors.Blue,
            contentColor = Color(0xFF040720),
            fontSize = 12.sp,
            cornerRadius = 14.dp,
            modifier = Modifier.fillMaxWidth(),
            testTag = "ve_ext_generate_btn"
        )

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
            PremiumButton(
                text = if (scene.isGeneratingImage) "30–60d..." else if (scene.generatedBitmap != null) "Buat Ulang" else "Buat Gambar AI",
                onClick = onGenerateImage,
                enabled = !scene.isGeneratingImage,
                isLoading = scene.isGeneratingImage,
                tier = PremiumButtonTier.SECONDARY,
                accentColor = AiStudioColors.Magenta,
                contentColor = Color.White,
                fontSize = 11.sp,
                cornerRadius = 12.dp,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            )
            if (scene.savedImageUri != null) {
                PremiumButton(
                    text = "+ Timeline",
                    onClick = onAddToTimeline,
                    tier = PremiumButtonTier.PRIMARY,
                    accentColor = AiStudioColors.Cyan,
                    contentColor = Color(0xFF040720),
                    fontSize = 11.sp,
                    cornerRadius = 12.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
