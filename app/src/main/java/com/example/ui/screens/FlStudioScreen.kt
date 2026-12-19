package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.FlChannelMix
import com.example.media.FlChannelType
import com.example.media.FlNote
import com.example.media.FlPattern
import com.example.media.FlStudioAudioEngine
import com.example.media.FlStudioPresets
import com.example.media.FlStudioProject
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val FlBg = Color(0xFF14181E)
private val FlToolbar = Color(0xFF1E242D)
private val FlPanel = Color(0xFF232A34)
private val FlSlotDark = Color(0xFF2E3642)
private val FlOrange = Color(0xFFFF7A2F)
private val FlGreen = Color(0xFF47D16C)
private val FlRed = Color(0xFFFF4F5E)

private enum class FlTab(val label: String, val icon: ImageVector) {
    RACK("Rack", Icons.Default.GridView),
    PIANO("Piano Roll", Icons.Default.Piano),
    MIXER("Mixer", Icons.Default.Tune),
    PLAYLIST("Playlist", Icons.Default.ViewTimeline)
}

@Composable
fun FlStudioScreen(
    initialBpm: Float? = null,
    onBack: () -> Unit,
    onExported: (String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { FlStudioAudioEngine() }

    var project by remember {
        val base = FlStudioPresets.edmClub()
        mutableStateOf(if (initialBpm != null) base.copy(bpm = initialBpm.coerceIn(55f, 195f)) else base)
    }
    var selectedPresetName by remember { mutableStateOf("EDM Club") }
    var activePatternIdx by remember { mutableIntStateOf(0) }
    var activeTab by remember { mutableStateOf(FlTab.RACK) }
    var selectedChannel by remember { mutableIntStateOf(6) } // Default LEAD for Piano Roll
    var isPlaying by remember { mutableStateOf(false) }
    var playheadStep by remember { mutableIntStateOf(-1) }
    var playheadBar by remember { mutableIntStateOf(0) }
    var vuLevels by remember { mutableStateOf(FloatArray(8)) }
    var showExportDialog by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportName by remember { mutableStateOf("LEMBATA_BEAT_${(System.currentTimeMillis() / 1000) % 10000}") }
    var exportFullSong by remember { mutableStateOf(true) }
    var undoStack by remember { mutableStateOf<List<FlStudioProject>>(emptyList()) }

    val recordUndo: () -> Unit = {
        undoStack = (undoStack + project).takeLast(16)
    }

    LaunchedEffect(project, activePatternIdx) {
        engine.updateProject(project, activePatternIdx)
    }

    LaunchedEffect(initialBpm) {
        if (initialBpm != null && initialBpm in 55f..195f) {
            project = project.copy(bpm = initialBpm.roundToInt().toFloat())
        }
    }

    DisposableEffect(Unit) {
        onDispose { engine.stop() }
    }

    val currentPattern: FlPattern = project.patterns.getOrElse(activePatternIdx) { project.patterns.first() }

    val updatePattern: (FlPattern) -> Unit = { updated ->
        recordUndo()
        val next = project.patterns.toMutableList()
        next[activePatternIdx] = updated
        project = project.copy(patterns = next)
    }

    val toggleStep: (Int, Int) -> Unit = { ch, st ->
        val rows = currentPattern.steps.toMutableList()
        val cols = rows[ch].toMutableList()
        val newVal = !cols[st]
        cols[st] = newVal
        rows[ch] = cols
        updatePattern(currentPattern.copy(steps = rows))
        if (newVal) {
            engine.triggerPreviewNote(ch, if (ch == 5) 45 else if (ch == 6) 69 else 60, 0.85f)
        }
    }

    val updateChannelMix: (Int, (FlChannelMix) -> FlChannelMix) -> Unit = { ch, fn ->
        val list = project.mixer.toMutableList()
        list[ch] = fn(list[ch])
        project = project.copy(mixer = list)
    }

    val togglePlay: () -> Unit = {
        if (isPlaying) {
            engine.stop()
            isPlaying = false
            playheadStep = -1
            vuLevels = FloatArray(8)
        } else {
            isPlaying = true
            engine.start(scope, project, activePatternIdx) { bar, step, vu ->
                playheadBar = bar
                playheadStep = step
                vuLevels = vu
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(FlBg)) {
        // FL-style Transport Bar
        Surface(color = FlToolbar, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            engine.stop()
                            onBack()
                        },
                        modifier = Modifier.testTag("fl_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "FL AUDIO STUDIO",
                            color = FlOrange,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            "${if (project.songMode) "SONG BAR ${playheadBar + 1}/8" else "PAT ${activePatternIdx + 1}: ${currentPattern.name}"}",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Undo button
                    IconButton(
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                project = undoStack.last()
                                undoStack = undoStack.dropLast(1)
                            }
                        },
                        enabled = undoStack.isNotEmpty(),
                        modifier = Modifier.testTag("fl_undo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.25f)
                        )
                    }
                    // PAT / SONG mode toggle
                    Surface(
                        onClick = { project = project.copy(songMode = !project.songMode) },
                        color = if (project.songMode) FlGreen.copy(alpha = 0.2f) else FlOrange.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(48.dp).testTag("fl_mode_toggle")
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (project.songMode) "SONG" else "PAT",
                                color = if (project.songMode) FlGreen else FlOrange,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(
                        onClick = togglePlay,
                        modifier = Modifier.testTag("fl_play_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (isPlaying) FlRed else FlOrange),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Stop" else "Putar",
                                tint = Color(0xFF140B03)
                            )
                        }
                    }
                    IconButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier.testTag("fl_export_button")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = "Ekspor WAV", tint = FlGreen)
                    }
                }

                // BPM + Swing + Presets strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // BPM stepper
                    Surface(color = FlPanel, shape = RoundedCornerShape(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { project = project.copy(bpm = (project.bpm - 1f).coerceAtLeast(55f)) }
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Kurangi BPM", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                "${project.bpm.roundToInt()} BPM",
                                color = FlOrange,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            IconButton(
                                onClick = { project = project.copy(bpm = (project.bpm + 1f).coerceAtMost(195f)) }
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Tambah BPM", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Pattern quick tabs (PAT 1..4)
                    for (p in 0..3) {
                        val active = activePatternIdx == p && !project.songMode
                        Surface(
                            onClick = {
                                activePatternIdx = p
                                project = project.copy(songMode = false)
                            },
                            color = if (active) FlOrange else FlPanel,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    "P${p + 1}",
                                    color = if (active) Color(0xFF1A0D02) else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    // Genre presets
                    FlStudioPresets.all.forEach { (name, factory) ->
                        val active = selectedPresetName == name
                        Surface(
                            onClick = {
                                selectedPresetName = name
                                project = factory()
                                activePatternIdx = 0
                                onShowMessage("Preset '$name' dimuat (${project.bpm.roundToInt()} BPM)")
                            },
                            color = if (active) FlGreen.copy(alpha = 0.22f) else FlSlotDark,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .border(if (active) 1.dp else 0.dp, if (active) FlGreen else Color.Transparent, RoundedCornerShape(8.dp))
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    name,
                                    color = if (active) FlGreen else Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Main Workspace Area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                FlTab.RACK -> FlChannelRackView(
                    pattern = currentPattern,
                    mixer = project.mixer,
                    playheadStep = playheadStep,
                    selectedChannel = selectedChannel,
                    vuLevels = vuLevels,
                    onSelectChannel = { ch ->
                        selectedChannel = ch
                        engine.triggerPreviewNote(ch, if (ch == 5) 45 else if (ch == 6) 69 else 60)
                    },
                    onToggleStep = toggleStep,
                    onToggleMute = { ch -> updateChannelMix(ch) { it.copy(muted = !it.muted) } },
                    onClearPattern = {
                        updatePattern(FlStudioPresets.emptyPattern(activePatternIdx).copy(name = currentPattern.name))
                        onShowMessage("Pattern ${activePatternIdx + 1} dikosongkan.")
                    },
                    onFillFourKick = {
                        val rows = currentPattern.steps.toMutableList()
                        rows[0] = List(16) { it % 4 == 0 }
                        updatePattern(currentPattern.copy(steps = rows))
                        engine.triggerPreviewNote(0, 60, 0.9f)
                    },
                    onFillHats = {
                        val rows = currentPattern.steps.toMutableList()
                        rows[3] = List(16) { it % 2 == 0 }
                        updatePattern(currentPattern.copy(steps = rows))
                        engine.triggerPreviewNote(3, 60, 0.7f)
                    },
                    onCloneToNext = {
                        recordUndo()
                        val targetIdx = (activePatternIdx + 1) % 4
                        val next = project.patterns.toMutableList()
                        next[targetIdx] = currentPattern.copy(index = targetIdx, name = "Clone P${activePatternIdx + 1}")
                        project = project.copy(patterns = next)
                        activePatternIdx = targetIdx
                        onShowMessage("Pattern disalin ke P${targetIdx + 1}.")
                    },
                    onRandomizeGroove = {
                        val rows = currentPattern.steps.toMutableList()
                        rows[0] = List(16) { it == 0 || it == 8 || (it % 4 == 0 && kotlin.random.Random.nextFloat() < 0.7f) || (it == 14 && kotlin.random.Random.nextBoolean()) }
                        rows[1] = List(16) { it == 4 || it == 12 || (it == 15 && kotlin.random.Random.nextFloat() < 0.35f) }
                        rows[3] = List(16) { kotlin.random.Random.nextFloat() < 0.48f }
                        rows[4] = List(16) { kotlin.random.Random.nextFloat() < 0.25f }
                        updatePattern(currentPattern.copy(steps = rows))
                        onShowMessage("Groove ritme baru dibuat acak!")
                    },
                    onOpenPianoRoll = { ch ->
                        selectedChannel = ch
                        activeTab = FlTab.PIANO
                    }
                )

                FlTab.PIANO -> FlPianoRollView(
                    pattern = currentPattern,
                    selectedChannel = selectedChannel,
                    playheadStep = playheadStep,
                    onSelectChannel = { ch ->
                        selectedChannel = ch
                        engine.triggerPreviewNote(ch, if (ch == 5) 45 else if (ch == 6) 69 else 60)
                    },
                    onPreviewMidi = { midi ->
                        engine.triggerPreviewNote(selectedChannel.takeIf { FlChannelType.entries[it].isMelodic } ?: 6, midi, 0.85f)
                    },
                    onToggleNote = { step, midi ->
                        val activeCh = if (FlChannelType.entries[selectedChannel].isMelodic) selectedChannel else 6
                        val existing = currentPattern.pianoRoll[activeCh].orEmpty().toMutableList()
                        val idx = existing.indexOfFirst { it.step == step && it.midiNote == midi }
                        if (idx >= 0) {
                            existing.removeAt(idx)
                        } else {
                            existing.add(FlNote(step = step, midiNote = midi, lengthSteps = if (activeCh == 7) 4 else 2, velocity = 0.88f))
                            engine.triggerPreviewNote(activeCh, midi, 0.9f)
                        }
                        val nextRoll = currentPattern.pianoRoll.toMutableMap()
                        nextRoll[activeCh] = existing
                        updatePattern(currentPattern.copy(pianoRoll = nextRoll))
                    },
                    onAddChord = { step, intervals ->
                        val activeCh = if (FlChannelType.entries[selectedChannel].isMelodic) selectedChannel else 6
                        val existing = currentPattern.pianoRoll[activeCh].orEmpty().toMutableList()
                        val shift = if (activeCh == 5) -12 else 0
                        intervals.forEach { midi ->
                            val target = (midi + shift).coerceIn(36, 76)
                            if (existing.none { it.step == step && it.midiNote == target }) {
                                existing.add(FlNote(step = step, midiNote = target, lengthSteps = if (activeCh == 7) 8 else 4, velocity = 0.76f))
                            }
                            engine.triggerPreviewNote(activeCh, target, 0.65f)
                        }
                        val nextRoll = currentPattern.pianoRoll.toMutableMap()
                        nextRoll[activeCh] = existing
                        updatePattern(currentPattern.copy(pianoRoll = nextRoll))
                    },
                    onClearChannelNotes = {
                        val activeCh = if (FlChannelType.entries[selectedChannel].isMelodic) selectedChannel else 6
                        val nextRoll = currentPattern.pianoRoll.toMutableMap()
                        nextRoll[activeCh] = emptyList()
                        updatePattern(currentPattern.copy(pianoRoll = nextRoll))
                    }
                )

                FlTab.MIXER -> FlMixerView(
                    project = project,
                    vuLevels = vuLevels,
                    onUpdateChannel = updateChannelMix,
                    onUpdateMaster = { fn -> project = fn(project) },
                    onResetMixer = {
                        recordUndo()
                        project = project.copy(
                            masterVolume = 0.90f,
                            masterEqLow = 0f,
                            masterEqMid = 0f,
                            masterEqHigh = 0f,
                            swing = 0.08f,
                            mixer = FlStudioProject.defaultMixer()
                        )
                        onShowMessage("Mixer & EQ dikembalikan ke setelan awal.")
                    }
                )

                FlTab.PLAYLIST -> FlPlaylistView(
                    project = project,
                    activePatternIdx = activePatternIdx,
                    playheadBar = playheadBar,
                    isPlaying = isPlaying,
                    onToggleCell = { bar, patIdx ->
                        val nextPl = project.playlist.toMutableList()
                        nextPl[bar] = if (nextPl[bar] == patIdx) -1 else patIdx
                        project = project.copy(playlist = nextPl, songMode = true)
                    },
                    onSelectPattern = { p -> activePatternIdx = p },
                    onExportClick = { showExportDialog = true }
                )
            }
        }

        // Bottom FL Studio Module Switcher
        Surface(color = FlToolbar, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FlTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Surface(
                        onClick = { activeTab = tab },
                        color = if (selected) FlOrange else FlPanel,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("fl_tab_${tab.name.lowercase()}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) Color(0xFF1A0D02) else Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                tab.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color(0xFF1A0D02) else Color.White.copy(alpha = 0.8f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { if (!isExporting) showExportDialog = false },
            containerColor = FlToolbar,
            title = { Text("Ekspor Audio Studio (WAV)", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = exportName,
                        onValueChange = { exportName = it.replace(Regex("[^a-zA-Z0-9_\\-]"), "") },
                        label = { Text("Nama File WAV") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { exportFullSong = false },
                            color = if (!exportFullSong) FlOrange else FlPanel,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("Pattern Ini (2 Bar)", color = if (!exportFullSong) Color(0xFF1A0D02) else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            onClick = { exportFullSong = true },
                            color = if (exportFullSong) FlGreen else FlPanel,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("Full Song (8 Bar)", color = if (exportFullSong) Color(0xFF041410) else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(
                        "Tersimpan stereo 44.1 kHz 16-bit ke Music/LEMBATA_STUDIO/",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 11.sp
                    )
                    if (isExporting) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = FlGreen, strokeWidth = 2.dp)
                            Text("Merender audio studio...", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = FlGreen, contentColor = Color(0xFF041410)),
                    onClick = {
                        isExporting = true
                        scope.launch {
                            val res = engine.exportToWav(
                                context = context,
                                project = project,
                                patternIdx = activePatternIdx,
                                exportFullSong = exportFullSong,
                                fileName = exportName.ifBlank { "LEMBATA_STUDIO_BEAT" }
                            )
                            isExporting = false
                            showExportDialog = false
                            res.onSuccess { (uri, name) ->
                                onExported(uri, name)
                            }.onFailure { err ->
                                onShowMessage(err.message ?: "Gagal mengekspor audio.")
                            }
                        }
                    }
                ) {
                    Text("Render WAV", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !isExporting, onClick = { showExportDialog = false }) {
                    Text("Batal", color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }
}

@Composable
private fun FlChannelRackView(
    pattern: FlPattern,
    mixer: List<FlChannelMix>,
    playheadStep: Int,
    selectedChannel: Int,
    vuLevels: FloatArray,
    onSelectChannel: (Int) -> Unit,
    onToggleStep: (Int, Int) -> Unit,
    onToggleMute: (Int) -> Unit,
    onClearPattern: () -> Unit,
    onFillFourKick: () -> Unit,
    onFillHats: () -> Unit,
    onCloneToNext: () -> Unit,
    onRandomizeGroove: () -> Unit,
    onOpenPianoRoll: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "CHANNEL RACK • 16 STEP SEQUENCER",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        // Quick FL producer action bar
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onFillFourKick, modifier = Modifier.height(48.dp)) {
                Text("Kick 4×4", color = FlOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onFillHats, modifier = Modifier.height(48.dp)) {
                Text("Hats 8th", color = FlGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onRandomizeGroove, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = Color(0xFF56D4DD), modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Acak", color = Color(0xFF56D4DD), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onCloneToNext, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Clone", color = Color.White, fontSize = 11.sp)
            }
            OutlinedButton(onClick = onClearPattern, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = FlRed, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Clear", color = FlRed, fontSize = 11.sp)
            }
        }

        // Scrollable 16-step matrix with pinned channel column
        val hScroll = rememberScrollState()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Step number ruler
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(126.dp))
                Row(modifier = Modifier.horizontalScroll(hScroll), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (s in 0 until 16) {
                        val isPlay = s == playheadStep
                        val isBeat = s % 4 == 0
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isPlay) FlOrange else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${s + 1}",
                                fontSize = 10.sp,
                                fontWeight = if (isBeat || isPlay) FontWeight.Bold else FontWeight.Normal,
                                color = if (isPlay) Color(0xFF1A0D02) else if (isBeat) FlOrange else Color.White.copy(alpha = 0.45f)
                            )
                        }
                    }
                }
            }

            FlChannelType.entries.forEachIndexed { ch, chType ->
                val chColor = Color(chType.colorHex)
                val mix = mixer.getOrElse(ch) { FlChannelMix() }
                val isSel = selectedChannel == ch
                val rowSteps = pattern.steps.getOrElse(ch) { List(16) { false } }
                val vu = vuLevels.getOrElse(ch) { 0f }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Channel header button
                    Row(
                        modifier = Modifier
                            .width(120.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSel) chColor.copy(alpha = 0.22f) else FlPanel)
                            .border(if (isSel) 1.dp else 0.dp, if (isSel) chColor else Color.Transparent, RoundedCornerShape(10.dp))
                            .clickable {
                                if (chType.isMelodic && isSel) onOpenPianoRoll(ch) else onSelectChannel(ch)
                            }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // LED Mute toggle
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (mix.muted) Color(0xFF3E4550) else FlGreen)
                                .clickable { onToggleMute(ch) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                chType.shortLabel.trim(),
                                color = if (mix.muted) Color.White.copy(alpha = 0.4f) else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                            // Mini VU level bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.Black.copy(alpha = 0.4f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(vu.coerceIn(0f, 1f))
                                        .background(chColor)
                                )
                            }
                        }
                        if (chType.isMelodic) {
                            Icon(Icons.Default.Piano, contentDescription = "Piano Roll", tint = chColor, modifier = Modifier.size(14.dp))
                        }
                    }

                    Spacer(Modifier.width(6.dp))

                    // 16 step pads
                    Row(modifier = Modifier.horizontalScroll(hScroll), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (s in 0 until 16) {
                            val on = rowSteps.getOrElse(s) { false }
                            val isBeatGroupOdd = (s / 4) % 2 == 1
                            val isPlay = s == playheadStep
                            val baseColor = when {
                                on -> chColor
                                isBeatGroupOdd -> Color(0xFF39424F)
                                else -> FlSlotDark
                            }
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(baseColor)
                                    .border(
                                        width = if (isPlay) 2.dp else 0.dp,
                                        color = if (isPlay) Color.White else Color.Transparent,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable { onToggleStep(ch, s) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (on) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.85f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Text(
            "Tip: Ketuk nama instrumen BASS/LEAD/PAD dua kali untuk membuka Piano Roll.",
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun FlPianoRollView(
    pattern: FlPattern,
    selectedChannel: Int,
    playheadStep: Int,
    onSelectChannel: (Int) -> Unit,
    onPreviewMidi: (Int) -> Unit,
    onToggleNote: (step: Int, midiNote: Int) -> Unit,
    onAddChord: (step: Int, chordNotes: List<Int>) -> Unit,
    onClearChannelNotes: () -> Unit
) {
    val activeCh = if (FlChannelType.entries[selectedChannel].isMelodic) selectedChannel else 6
    val notes = pattern.pianoRoll[activeCh].orEmpty()
    val chColor = Color(FlChannelType.entries[activeCh].colorHex)
    val hScroll = rememberScrollState()
    val midiRange = remember { (72 downTo 48).toList() } // C5 down to C3
    val chordBank = remember {
        listOf(
            "Am" to listOf(57, 60, 64),
            "Cm" to listOf(60, 63, 67),
            "Fm" to listOf(53, 56, 60),
            "G" to listOf(55, 59, 62),
            "Em" to listOf(52, 55, 59)
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Channel selector pills (BASS / LEAD / PAD) + Chord Palette + Clear
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(5, 6, 7).forEach { ch ->
                val t = FlChannelType.entries[ch]
                val sel = activeCh == ch
                Surface(
                    onClick = { onSelectChannel(ch) },
                    color = if (sel) Color(t.colorHex) else FlPanel,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        Text(t.label, color = if (sel) Color(0xFF0A0D12) else Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
            chordBank.forEach { (label, chordNotes) ->
                OutlinedButton(
                    onClick = { onAddChord(0, chordNotes) },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("+$label", color = FlGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            OutlinedButton(
                onClick = onClearChannelNotes,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Hapus", color = FlRed, fontSize = 11.sp)
            }
        }

        // Scrollable Piano Roll grid
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            midiRange.forEach { midi ->
                val name = FlStudioAudioEngine.midiToName(midi)
                val isBlack = name.contains('#')
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Piano key label (tap to audition without placing a note!)
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isBlack) Color(0xFF1F242B) else Color(0xFFE7ECF2))
                            .clickable { onPreviewMidi(midi) },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            name,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isBlack) Color.White else Color(0xFF14181E),
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Row(modifier = Modifier.horizontalScroll(hScroll), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (s in 0 until 16) {
                            val active = notes.any { s >= it.step && s < it.step + it.lengthSteps && it.midiNote == midi }
                            val isHead = notes.any { it.step == s && it.midiNote == midi }
                            val isPlay = s == playheadStep
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        when {
                                            isHead -> chColor
                                            active -> chColor.copy(alpha = 0.65f)
                                            isBlack -> Color(0xFF1B2028)
                                            (s / 4) % 2 == 1 -> Color(0xFF28303B)
                                            else -> Color(0xFF232A34)
                                        }
                                    )
                                    .border(if (isPlay) 1.dp else 0.dp, if (isPlay) Color.White else Color.Transparent, RoundedCornerShape(3.dp))
                                    .clickable { onToggleNote(s, midi) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlMixerView(
    project: FlStudioProject,
    vuLevels: FloatArray,
    onUpdateChannel: (Int, (FlChannelMix) -> FlChannelMix) -> Unit,
    onUpdateMaster: ((FlStudioProject) -> FlStudioProject) -> Unit,
    onResetMixer: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Master Bus Strip
        Surface(color = FlToolbar, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("MASTER BUS • 3-BAND EQ & SWING", color = FlOrange, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    TextButton(onClick = onResetMixer) {
                        Text("Reset", color = FlGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CompactKnobSlider("VOL", "${(project.masterVolume * 100).roundToInt()}%", project.masterVolume, 0.2f..1.25f, FlOrange, Modifier.weight(1f)) {
                        v -> onUpdateMaster { it.copy(masterVolume = v) }
                    }
                    CompactKnobSlider("SWING", "${(project.swing * 100).roundToInt()}%", project.swing, 0f..0.55f, FlGreen, Modifier.weight(1f)) {
                        v -> onUpdateMaster { it.copy(swing = v) }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CompactKnobSlider("LOW", "${project.masterEqLow.roundToInt()}dB", project.masterEqLow, -6f..6f, Color(0xFF56D4DD), Modifier.weight(1f)) {
                        v -> onUpdateMaster { it.copy(masterEqLow = v) }
                    }
                    CompactKnobSlider("MID", "${project.masterEqMid.roundToInt()}dB", project.masterEqMid, -6f..6f, Color(0xFFA371F7), Modifier.weight(1f)) {
                        v -> onUpdateMaster { it.copy(masterEqMid = v) }
                    }
                    CompactKnobSlider("HIGH", "${project.masterEqHigh.roundToInt()}dB", project.masterEqHigh, -6f..6f, Color(0xFFE3B341), Modifier.weight(1f)) {
                        v -> onUpdateMaster { it.copy(masterEqHigh = v) }
                    }
                }
            }
        }

        // Per-channel Mixer Strips
        Text("CHANNEL MIXER (Volume, Pan, Reverb, Delay, Drive)", color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        FlChannelType.entries.forEachIndexed { ch, chType ->
            val mix = project.mixer.getOrElse(ch) { FlChannelMix() }
            val color = Color(chType.colorHex)
            val vu = vuLevels.getOrElse(ch) { 0f }

            Surface(color = FlPanel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
                        Text(chType.label, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        // VU meter
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(vu.coerceIn(0f, 1f))
                                    .background(if (vu > 0.85f) FlRed else FlGreen)
                            )
                        }
                        Surface(
                            onClick = { onUpdateChannel(ch) { it.copy(muted = !it.muted) } },
                            color = if (mix.muted) FlRed else FlSlotDark,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.height(48.dp).width(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("M", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        }
                        Surface(
                            onClick = { onUpdateChannel(ch) { it.copy(solo = !it.solo) } },
                            color = if (mix.solo) FlOrange else FlSlotDark,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.height(48.dp).width(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("S", color = if (mix.solo) Color(0xFF1A0D02) else Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactKnobSlider("VOL", "${(mix.volume * 100).roundToInt()}%", mix.volume, 0f..1.2f, color, Modifier.weight(1f)) {
                            v -> onUpdateChannel(ch) { it.copy(volume = v) }
                        }
                        CompactKnobSlider("PAN", "${(mix.pan * 100).roundToInt()}", mix.pan, -1f..1f, Color.White, Modifier.weight(1f)) {
                            v -> onUpdateChannel(ch) { it.copy(pan = v) }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactKnobSlider("REV", "${(mix.reverbSend * 100).roundToInt()}%", mix.reverbSend, 0f..1f, Color(0xFFA371F7), Modifier.weight(1f)) {
                            v -> onUpdateChannel(ch) { it.copy(reverbSend = v) }
                        }
                        CompactKnobSlider("DLY", "${(mix.delaySend * 100).roundToInt()}%", mix.delaySend, 0f..1f, Color(0xFF56D4DD), Modifier.weight(1f)) {
                            v -> onUpdateChannel(ch) { it.copy(delaySend = v) }
                        }
                        CompactKnobSlider("DRV", "${(mix.drive * 100).roundToInt()}%", mix.drive, 0f..1f, FlOrange, Modifier.weight(1f)) {
                            v -> onUpdateChannel(ch) { it.copy(drive = v) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactKnobSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    color: Color,
    modifier: Modifier = Modifier,
    onChange: (Float) -> Unit
) {
    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 10.sp, color = Color.White.copy(alpha = 0.65f), fontWeight = FontWeight.Bold)
            Text(valueText, fontSize = 10.sp, color = color, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color)
        )
    }
}

@Composable
private fun FlPlaylistView(
    project: FlStudioProject,
    activePatternIdx: Int,
    playheadBar: Int,
    isPlaying: Boolean,
    onToggleCell: (bar: Int, patIdx: Int) -> Unit,
    onSelectPattern: (Int) -> Unit,
    onExportClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "PLAYLIST ARRANGEMENT • 8 BAR SONG MODE",
            color = FlOrange,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp
        )
        Text(
            "Susun urutan pattern untuk menjadi lagu penuh, lalu tekan tombol Ekspor WAV.",
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 12.sp
        )

        val hScroll = rememberScrollState()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(96.dp))
                Row(modifier = Modifier.horizontalScroll(hScroll), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (b in 0 until 8) {
                        val isNow = isPlaying && project.songMode && playheadBar == b
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .height(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isNow) FlGreen else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "BAR ${b + 1}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isNow) Color(0xFF041410) else Color.White.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }

            project.patterns.forEachIndexed { pIdx, pat ->
                val pColor = when (pIdx) {
                    0 -> FlOrange
                    1 -> Color(0xFF56D4DD)
                    2 -> Color(0xFFA371F7)
                    else -> FlGreen
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = { onSelectPattern(pIdx) },
                        color = if (activePatternIdx == pIdx) pColor.copy(alpha = 0.25f) else FlPanel,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.width(90.dp).height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text(
                                pat.name,
                                color = pColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Row(modifier = Modifier.horizontalScroll(hScroll), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (b in 0 until 8) {
                            val assigned = project.playlist.getOrNull(b) == pIdx
                            Box(
                                modifier = Modifier
                                    .width(52.dp)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (assigned) pColor else FlSlotDark)
                                    .border(
                                        if (isPlaying && project.songMode && playheadBar == b) 2.dp else 0.dp,
                                        Color.White,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onToggleCell(b, pIdx) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (assigned) {
                                    Text("P${pIdx + 1}", color = Color(0xFF140D05), fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onExportClick,
            colors = ButtonDefaults.buttonColors(containerColor = FlGreen, contentColor = Color(0xFF041410)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Icon(Icons.Default.FileDownload, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Render Full Song ke WAV (Music/LEMBATA_STUDIO/)", fontWeight = FontWeight.Bold)
        }
    }
}
