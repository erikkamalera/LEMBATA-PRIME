package com.example.core.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.example.core.database.AppNotificationEntity
import com.example.core.database.MediaDao
import com.example.core.database.MediaItemEntity
import com.example.core.database.MediaType
import com.example.core.database.NotificationDao
import com.example.core.database.ScanLogDao
import com.example.core.database.ScanLogEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ScanResult(
    val imagesFound: Int,
    val videosFound: Int,
    val audioFound: Int,
    val newFiles: Int,
    val removedFiles: Int,
    val durationMs: Long
)

class SmartMediaScanner(
    private val context: Context,
    private val mediaDao: MediaDao,
    private val scanLogDao: ScanLogDao,
    private val notificationDao: NotificationDao
) {
    suspend fun scanMediaStore(
        excludedFolders: Set<String> = emptySet(),
        incremental: Boolean = true
    ): ScanResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val discovered = mutableListOf<MediaItemEntity>()

        discovered.addAll(queryImages(excludedFolders))
        discovered.addAll(queryVideos(excludedFolders))
        discovered.addAll(queryAudio(excludedFolders))

        val existing = mediaDao.getAllSnapshot()
        val existingByUri = existing.associateBy { it.uri }
        val discoveredUris = discovered.map { it.uri }.toSet()

        // Preserve favorites and playback state while inserting new media
        val toInsert = mutableListOf<MediaItemEntity>()
        for (item in discovered) {
            val prev = existingByUri[item.uri]
            if (prev == null) {
                toInsert.add(item)
            } else if (!incremental || prev.dateModified != item.dateModified || prev.sizeBytes != item.sizeBytes) {
                mediaDao.upsert(
                    item.copy(
                        isFavorite = prev.isFavorite,
                        lastPositionMs = prev.lastPositionMs,
                        lastPlayedAt = prev.lastPlayedAt,
                        playCount = prev.playCount
                    )
                )
            }
        }
        if (toInsert.isNotEmpty()) {
            mediaDao.insertAllIgnore(toInsert)
        }

        // Remove stale MediaStore items that no longer exist on disk (keep SAF entries)
        // Chunked to avoid SQLite's 999 bind-parameter limit on API 24-29.
        val removed = existing
            .filter { !it.isSafDocument && it.uri !in discoveredUris }
            .map { it.uri }
        if (removed.isNotEmpty()) {
            removed.chunked(500).forEach { batch ->
                mediaDao.deleteByUris(batch)
            }
        }

        val imagesCount = discovered.count { it.type == MediaType.IMAGE }
        val videosCount = discovered.count { it.type == MediaType.VIDEO }
        val audioCount = discovered.count { it.type == MediaType.AUDIO }
        val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

        scanLogDao.insert(
            ScanLogEntity(
                scanType = if (incremental) "INCREMENTAL" else "FULL",
                imagesFound = imagesCount,
                videosFound = videosCount,
                audioFound = audioCount,
                newFiles = toInsert.size,
                removedFiles = removed.size,
                durationMs = duration
            )
        )

        if (toInsert.isNotEmpty()) {
            notificationDao.insert(
                AppNotificationEntity(
                    title = "Smart Media Scanner",
                    message = "${toInsert.size} media baru ditemukan ($imagesCount foto, $videosCount video, $audioCount audio).",
                    category = "SCAN"
                )
            )
        }

        ScanResult(imagesCount, videosCount, audioCount, toInsert.size, removed.size, duration)
    }

    suspend fun scanSafTree(treeUri: Uri): ScanResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val found = mutableListOf<MediaItemEntity>()
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext ScanResult(0, 0, 0, 0, 0, 0L)
        traverseSaf(treeUri, rootDocId, found, depth = 0)
        if (found.isNotEmpty()) {
            mediaDao.insertAllIgnore(found)
        }
        val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        val img = found.count { it.type == MediaType.IMAGE }
        val vid = found.count { it.type == MediaType.VIDEO }
        val aud = found.count { it.type == MediaType.AUDIO }
        scanLogDao.insert(
            ScanLogEntity(
                scanType = "SAF",
                imagesFound = img,
                videosFound = vid,
                audioFound = aud,
                newFiles = found.size,
                removedFiles = 0,
                durationMs = duration
            )
        )
        ScanResult(img, vid, aud, found.size, 0, duration)
    }

    private fun traverseSaf(treeUri: Uri, parentDocId: String, out: MutableList<MediaItemEntity>, depth: Int) {
        if (depth > 4) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                while (c.moveToNext()) {
                    val docId = c.getString(idIdx)
                    val name = c.getString(nameIdx) ?: continue
                    val mime = c.getString(mimeIdx) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        traverseSaf(treeUri, docId, out, depth + 1)
                    } else {
                        val type = when {
                            mime.startsWith("image/") -> MediaType.IMAGE
                            mime.startsWith("video/") -> MediaType.VIDEO
                            mime.startsWith("audio/") -> MediaType.AUDIO
                            else -> null
                        } ?: continue
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val mod = c.getLong(modIdx)
                        out.add(
                            MediaItemEntity(
                                uri = docUri.toString(),
                                displayName = name,
                                mimeType = mime,
                                type = type,
                                sizeBytes = c.getLong(sizeIdx),
                                bucketName = "SAF Folder",
                                folderPath = treeUri.lastPathSegment ?: "SAF",
                                dateAdded = mod,
                                dateModified = mod,
                                isSafDocument = true
                            )
                        )
                    }
                }
            }
        }
    }

    private fun queryImages(excludedFolders: Set<String>): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_MODIFIED
        )
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)

                while (cursor.moveToNext()) {
                    val bucket = cursor.getString(bucketCol) ?: "Pictures"
                    if (bucket in excludedFolders) continue
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    result.add(
                        MediaItemEntity(
                            uri = contentUri.toString(),
                            mediaStoreId = id,
                            displayName = cursor.getString(nameCol) ?: "Image_$id",
                            mimeType = cursor.getString(mimeCol) ?: "image/*",
                            type = MediaType.IMAGE,
                            sizeBytes = cursor.getLong(sizeCol),
                            width = cursor.getInt(wCol),
                            height = cursor.getInt(hCol),
                            bucketName = bucket,
                            folderPath = bucket,
                            dateAdded = cursor.getLong(addedCol) * 1000L,
                            dateModified = cursor.getLong(modCol) * 1000L
                        )
                    )
                }
            }
        }
        return result
    }

    private fun queryVideos(excludedFolders: Set<String>): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATE_MODIFIED
        )
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)

                while (cursor.moveToNext()) {
                    val bucket = cursor.getString(bucketCol) ?: "Videos"
                    if (bucket in excludedFolders) continue
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    result.add(
                        MediaItemEntity(
                            uri = contentUri.toString(),
                            mediaStoreId = id,
                            displayName = cursor.getString(nameCol) ?: "Video_$id",
                            mimeType = cursor.getString(mimeCol) ?: "video/*",
                            type = MediaType.VIDEO,
                            sizeBytes = cursor.getLong(sizeCol),
                            durationMs = cursor.getLong(durCol),
                            width = cursor.getInt(wCol),
                            height = cursor.getInt(hCol),
                            bucketName = bucket,
                            folderPath = bucket,
                            dateAdded = cursor.getLong(addedCol) * 1000L,
                            dateModified = cursor.getLong(modCol) * 1000L
                        )
                    )
                }
            }
        }
        return result
    }

    private fun queryAudio(excludedFolders: Set<String>): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED
        )
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)

                while (cursor.moveToNext()) {
                    val album = cursor.getString(albumCol) ?: "Unknown Album"
                    if (album in excludedFolders) continue
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    result.add(
                        MediaItemEntity(
                            uri = contentUri.toString(),
                            mediaStoreId = id,
                            displayName = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                                ?: cursor.getString(nameCol) ?: "Audio_$id",
                            mimeType = cursor.getString(mimeCol) ?: "audio/*",
                            type = MediaType.AUDIO,
                            sizeBytes = cursor.getLong(sizeCol),
                            durationMs = cursor.getLong(durCol),
                            bucketName = album,
                            folderPath = album,
                            artist = cursor.getString(artistCol)?.takeIf { it != "<unknown>" } ?: "Unknown Artist",
                            album = album,
                            dateAdded = cursor.getLong(addedCol) * 1000L,
                            dateModified = cursor.getLong(modCol) * 1000L
                        )
                    )
                }
            }
        }
        return result
    }
}
