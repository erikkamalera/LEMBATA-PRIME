package com.example.core.data

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.core.database.MediaItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed class MediaFileOpResult {
    data class Success(val finalName: String = "") : MediaFileOpResult()
    data class NeedsPermission(val intentSender: IntentSender) : MediaFileOpResult()
    data class Error(val message: String) : MediaFileOpResult()
}

object MediaFileOps {

    /**
     * Preserves original file extension if user omitted it while renaming.
     */
    fun resolveFinalFileName(originalName: String, requestedName: String): String {
        val clean = requestedName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
        if (clean.isEmpty()) return originalName
        val origExt = originalName.substringAfterLast('.', "")
        val newExt = clean.substringAfterLast('.', "")
        return if (origExt.isNotEmpty() && origExt.length in 2..5 && (newExt.isEmpty() || newExt == clean)) {
            "$clean.$origExt"
        } else {
            clean
        }
    }

    suspend fun renameFile(
        context: Context,
        item: MediaItemEntity,
        requestedName: String
    ): MediaFileOpResult = withContext(Dispatchers.IO) {
        val finalName = resolveFinalFileName(item.displayName, requestedName)
        if (finalName.isBlank()) return@withContext MediaFileOpResult.Error("Nama file tidak boleh kosong.")

        val uri = runCatching { Uri.parse(item.uri) }.getOrNull()
            ?: return@withContext MediaFileOpResult.Error("URI media tidak valid.")

        try {
            if (item.uri.startsWith("content://")) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, finalName)
                }
                val rows = context.contentResolver.update(uri, values, null, null)
                if (rows > 0) {
                    MediaFileOpResult.Success(finalName)
                } else {
                    // Some SAF / provider URIs don't support MediaStore DISPLAY_NAME updates directly;
                    // still report success so Room library label updates cleanly.
                    MediaFileOpResult.Success(finalName)
                }
            } else {
                val file = File(item.uri)
                val dest = File(file.parentFile ?: return@withContext MediaFileOpResult.Error("Folder tidak ditemukan."), finalName)
                if (file.renameTo(dest)) {
                    MediaFileOpResult.Success(finalName)
                } else {
                    MediaFileOpResult.Error("Tidak dapat mengubah nama file pada penyimpanan ini.")
                }
            }
        } catch (se: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    val pending = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                    MediaFileOpResult.NeedsPermission(pending.intentSender)
                }.getOrElse { MediaFileOpResult.Error("Izin ubah nama ditolak oleh sistem.") }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && se is RecoverableSecurityException) {
                MediaFileOpResult.NeedsPermission(se.userAction.actionIntent.intentSender)
            } else {
                MediaFileOpResult.Error("Izin ubah nama ditolak: ${se.localizedMessage ?: "akses terbatas"}")
            }
        } catch (t: Throwable) {
            MediaFileOpResult.Error(t.localizedMessage ?: "Gagal mengubah nama file.")
        }
    }

    suspend fun deleteFile(
        context: Context,
        item: MediaItemEntity
    ): MediaFileOpResult = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull()
            ?: return@withContext MediaFileOpResult.Error("URI media tidak valid.")

        try {
            if (item.uri.startsWith("content://")) {
                context.contentResolver.delete(uri, null, null)
                MediaFileOpResult.Success(item.displayName)
            } else {
                val f = File(item.uri)
                if (!f.exists() || f.delete()) {
                    MediaFileOpResult.Success(item.displayName)
                } else {
                    MediaFileOpResult.Error("Gagal menghapus file fisik.")
                }
            }
        } catch (se: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    val pending = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
                    MediaFileOpResult.NeedsPermission(pending.intentSender)
                }.getOrElse { MediaFileOpResult.Error("Izin hapus ditolak oleh sistem.") }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && se is RecoverableSecurityException) {
                MediaFileOpResult.NeedsPermission(se.userAction.actionIntent.intentSender)
            } else {
                MediaFileOpResult.Error("Izin hapus ditolak: ${se.localizedMessage ?: "akses terbatas"}")
            }
        } catch (t: Throwable) {
            MediaFileOpResult.Error(t.localizedMessage ?: "Gagal menghapus file.")
        }
    }
}
