package com.example.core.data

import com.example.core.database.StemProjectDao
import com.example.core.database.StemProjectEntity
import com.example.core.database.TempoProfileDao
import com.example.core.database.TempoProfileEntity
import kotlinx.coroutines.flow.Flow

/**
 * Local Room repository for saving & restoring Tempo Detector profiles
 * and Vocal Separator stem export history on-device.
 */
class StudioHistoryRepository(
    private val tempoProfileDao: TempoProfileDao,
    private val stemProjectDao: StemProjectDao
) {
    val tempoProfiles: Flow<List<TempoProfileEntity>> = tempoProfileDao.observeAll()
    val stemProjects: Flow<List<StemProjectEntity>> = stemProjectDao.observeAll()

    suspend fun saveTempoProfile(
        mediaUri: String,
        title: String,
        bpm: Float,
        timeSignature: String,
        confidence: Float,
        tempoStability: Float,
        isVariableTempo: Boolean,
        genreHint: String,
        durationMs: Long,
        beatOffsetShift: Float
    ): Long {
        val existing = tempoProfileDao.findByUri(mediaUri)
        return tempoProfileDao.insert(
            TempoProfileEntity(
                id = existing?.id ?: 0L,
                mediaUri = mediaUri,
                title = title,
                bpm = bpm,
                timeSignature = timeSignature,
                confidence = confidence,
                tempoStability = tempoStability,
                isVariableTempo = isVariableTempo,
                genreHint = genreHint,
                durationMs = durationMs,
                beatOffsetShift = beatOffsetShift,
                savedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteTempoProfile(id: Long) = tempoProfileDao.deleteById(id)

    suspend fun clearTempoProfiles() = tempoProfileDao.clearAll()

    suspend fun saveStemExport(
        sourceUri: String,
        sourceTitle: String,
        modeLabel: String,
        stemLabel: String,
        outputUri: String,
        outputFileName: String,
        durationMs: Long,
        processingTimeMs: Long
    ): Long = stemProjectDao.insert(
        StemProjectEntity(
            sourceUri = sourceUri,
            sourceTitle = sourceTitle,
            modeLabel = modeLabel,
            stemLabel = stemLabel,
            outputUri = outputUri,
            outputFileName = outputFileName,
            durationMs = durationMs,
            processingTimeMs = processingTimeMs,
            createdAt = System.currentTimeMillis()
        )
    )

    suspend fun deleteStemProject(id: Long) = stemProjectDao.deleteById(id)

    suspend fun clearStemProjects() = stemProjectDao.clearAll()
}
