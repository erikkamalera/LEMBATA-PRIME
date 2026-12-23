package com.example.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Local JSON-backed persistence for AI Music Studio projects, custom backing presets,
 * practice timer logs, setlists, and timestamped lyrics.
 */
object AiMusicStudioStore {
    private const val PREF_NAME = "lembata_ai_music_studio"
    private const val KEY_PROJECTS = "projects_v1"
    private const val KEY_PRESETS = "backing_presets_v1"
    private const val KEY_PRACTICE = "practice_logs_v1"
    private const val KEY_SETLIST = "setlist_v1"
    private const val KEY_LYRICS_PREFIX = "lyrics_"

    private fun prefs(context: Context) = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // --- Projects ---
    fun loadProjects(context: Context): List<AiStudioProject> =
        parseProjectsJson(prefs(context).getString(KEY_PROJECTS, "[]").orEmpty())

    fun saveProjects(context: Context, list: List<AiStudioProject>) {
        prefs(context).edit().putString(KEY_PROJECTS, encodeProjectsJson(list)).apply()
    }

    fun upsertProject(context: Context, project: AiStudioProject): List<AiStudioProject> {
        val current = loadProjects(context).toMutableList()
        val idx = current.indexOfFirst { it.id == project.id }
        val updated = project.copy(updatedAt = System.currentTimeMillis())
        if (idx >= 0) current[idx] = updated else current.add(0, updated)
        val sorted = current.sortedByDescending { it.updatedAt }
        saveProjects(context, sorted)
        return sorted
    }

    fun duplicateProject(context: Context, projectId: String): List<AiStudioProject> {
        val current = loadProjects(context)
        val target = current.find { it.id == projectId } ?: return current
        val copy = target.copy(
            id = UUID.randomUUID().toString(),
            title = "${target.title} (Salinan)",
            updatedAt = System.currentTimeMillis()
        )
        return upsertProject(context, copy)
    }

    fun deleteProject(context: Context, projectId: String): List<AiStudioProject> {
        val updated = loadProjects(context).filterNot { it.id == projectId }
        saveProjects(context, updated)
        return updated
    }

    internal fun encodeProjectsJson(list: List<AiStudioProject>): String {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("sourceUri", p.sourceUri)
                    put("sourceTitle", p.sourceTitle)
                    put("folder", p.folder)
                    put("isFavorite", p.isFavorite)
                    put("bpm", p.bpm.toDouble())
                    put("keyLabel", p.keyLabel)
                    put("durationMs", p.durationMs)
                    put("semitoneShift", p.semitoneShift)
                    put("centsShift", p.centsShift)
                    put("speedPercent", p.speedPercent)
                    put("updatedAt", p.updatedAt)
                    put("notes", p.notes)
                }
            )
        }
        return arr.toString()
    }

    internal fun parseProjectsJson(raw: String): List<AiStudioProject> = runCatching {
        val arr = JSONArray(raw.ifBlank { "[]" })
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    AiStudioProject(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        title = o.optString("title", "Proyek Baru"),
                        sourceUri = o.optString("sourceUri", ""),
                        sourceTitle = o.optString("sourceTitle", ""),
                        folder = o.optString("folder", "Umum"),
                        isFavorite = o.optBoolean("isFavorite", false),
                        bpm = o.optDouble("bpm", 0.0).toFloat(),
                        keyLabel = o.optString("keyLabel", "-"),
                        durationMs = o.optLong("durationMs", 0L),
                        semitoneShift = o.optInt("semitoneShift", 0),
                        centsShift = o.optInt("centsShift", 0),
                        speedPercent = o.optInt("speedPercent", 100),
                        updatedAt = o.optLong("updatedAt", 0L),
                        notes = o.optString("notes", "")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    // --- Custom Backing Presets ---
    fun loadBackingPresets(context: Context): List<CustomBackingPreset> = runCatching {
        val arr = JSONArray(prefs(context).getString(KEY_PRESETS, "[]").orEmpty())
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    CustomBackingPreset(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        vocalsGain = o.optDouble("v", 1.0).toFloat(),
                        drumsGain = o.optDouble("d", 1.0).toFloat(),
                        bassGain = o.optDouble("b", 1.0).toFloat(),
                        otherGain = o.optDouble("o", 1.0).toFloat()
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun saveBackingPreset(context: Context, preset: CustomBackingPreset): List<CustomBackingPreset> {
        val updated = (listOf(preset) + loadBackingPresets(context).filterNot { it.id == preset.id }).take(24)
        val arr = JSONArray()
        updated.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id); put("name", p.name)
                put("v", p.vocalsGain.toDouble()); put("d", p.drumsGain.toDouble())
                put("b", p.bassGain.toDouble()); put("o", p.otherGain.toDouble())
            })
        }
        prefs(context).edit().putString(KEY_PRESETS, arr.toString()).apply()
        return updated
    }

    // --- Practice History ---
    fun loadPracticeLogs(context: Context): List<PracticeLogEntry> = runCatching {
        val arr = JSONArray(prefs(context).getString(KEY_PRACTICE, "[]").orEmpty())
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    PracticeLogEntry(
                        id = o.optString("id"),
                        label = o.optString("label"),
                        durationSec = o.optLong("durationSec"),
                        bpm = o.optDouble("bpm", 0.0).toFloat(),
                        timestamp = o.optLong("timestamp")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun addPracticeLog(context: Context, entry: PracticeLogEntry): List<PracticeLogEntry> {
        val updated = (listOf(entry) + loadPracticeLogs(context)).take(60)
        val arr = JSONArray()
        updated.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id); put("label", e.label)
                put("durationSec", e.durationSec); put("bpm", e.bpm.toDouble())
                put("timestamp", e.timestamp)
            })
        }
        prefs(context).edit().putString(KEY_PRACTICE, arr.toString()).apply()
        return updated
    }

    // --- Setlist ---
    fun loadSetlist(context: Context): List<SetlistItem> = runCatching {
        val arr = JSONArray(prefs(context).getString(KEY_SETLIST, "[]").orEmpty())
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    SetlistItem(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        uri = o.optString("uri"),
                        bpm = o.optDouble("bpm", 120.0).toFloat(),
                        keyLabel = o.optString("keyLabel", "C Mayor"),
                        semitoneShift = o.optInt("semitoneShift", 0),
                        speedPercent = o.optInt("speedPercent", 100)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun saveSetlist(context: Context, list: List<SetlistItem>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id); put("title", item.title); put("uri", item.uri)
                put("bpm", item.bpm.toDouble()); put("keyLabel", item.keyLabel)
                put("semitoneShift", item.semitoneShift); put("speedPercent", item.speedPercent)
            })
        }
        prefs(context).edit().putString(KEY_SETLIST, arr.toString()).apply()
    }

    // --- Lyrics per track URI ---
    fun loadLyrics(context: Context, trackUri: String): List<LyricLine> = runCatching {
        val key = KEY_LYRICS_PREFIX + trackUri.hashCode()
        val arr = JSONArray(prefs(context).getString(key, "[]").orEmpty())
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    LyricLine(
                        id = o.optLong("id", i.toLong()),
                        startMs = o.optLong("startMs", 0L),
                        endMs = o.optLong("endMs", 3000L),
                        text = o.optString("text", ""),
                        singerTag = o.optString("singerTag", "")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun saveLyrics(context: Context, trackUri: String, lines: List<LyricLine>) {
        val key = KEY_LYRICS_PREFIX + trackUri.hashCode()
        val arr = JSONArray()
        lines.forEach { l ->
            arr.put(JSONObject().apply {
                put("id", l.id); put("startMs", l.startMs); put("endMs", l.endMs)
                put("text", l.text); put("singerTag", l.singerTag)
            })
        }
        prefs(context).edit().putString(key, arr.toString()).apply()
    }
}
