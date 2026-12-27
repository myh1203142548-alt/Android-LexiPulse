package com.lexipulse.vocab.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BackupStorageManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val isAutoBackupSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    fun isAutoBackupEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_BACKUP_ENABLED, true)

    fun setAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_BACKUP_ENABLED, enabled).apply()
    }

    fun getLastBackupMs(): Long = prefs.getLong(KEY_LAST_BACKUP_MS, 0L)

    fun getLastBackupLocation(): String = prefs.getString(KEY_LAST_BACKUP_LOCATION, "") ?: ""

    private fun recordBackupSuccess(locationLabel: String, nowMs: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putLong(KEY_LAST_BACKUP_MS, nowMs)
            .putString(KEY_LAST_BACKUP_LOCATION, locationLabel)
            .apply()
    }

    fun defaultBackupFileName(nowMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
        return "LexiPulse_Backup_${fmt.format(Date(nowMs))}.json"
    }

    fun writeToUri(uri: Uri, jsonContent: String): Result<Unit> = runCatching {
        val bytes = jsonContent.toByteArray(Charsets.UTF_8)
        val out = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IllegalStateException("无法打开目标文件进行写入")
        out.use {
            it.write(bytes)
            it.flush()
        }
        recordBackupSuccess("已导出至自选位置")
    }

    fun readFromUri(uri: Uri): Result<String> = runCatching {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("无法读取所选备份文件")
        val bytes = input.use { stream ->
            val buf = ByteArray(16 * 1024)
            val baos = ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                total += read
                if (total > MAX_BACKUP_BYTES) {
                    throw IllegalArgumentException("备份文件超过 20 MB 上限，无法导入")
                }
                baos.write(buf, 0, read)
            }
            baos.toByteArray()
        }
        bytes.toString(Charsets.UTF_8)
    }

    fun createShareableBackupUri(jsonContent: String): Result<Uri> = runCatching {
        val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
        // Clean older cached backup files
        backupDir.listFiles()?.forEach { file ->
            if (file.isFile) runCatching { file.delete() }
        }
        val file = File(backupDir, defaultBackupFileName())
        file.writeText(jsonContent, Charsets.UTF_8)
        recordBackupSuccess("已生成跨机分享文件")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Writes/updates Download/LexiPulse/LexiPulse_AutoBackup.json on Android 10+ (API 29+)
     * via MediaStore.Downloads with zero runtime permissions. Survives app uninstall!
     */
    fun saveAutoBackupToDownloads(jsonContent: String): Result<String> = runCatching {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@runCatching "当前系统版本低于 Android 10，请使用「导出备份文件」手动保存"
        }
        val resolver = context.contentResolver
        val bytes = jsonContent.toByteArray(Charsets.UTF_8)

        // 1. Try updating previously owned MediaStore entry in-place
        val cachedUriStr = prefs.getString(KEY_AUTO_BACKUP_MEDIA_URI, null)
        if (!cachedUriStr.isNullOrBlank()) {
            val cachedUri = Uri.parse(cachedUriStr)
            val updated = runCatching {
                resolver.openOutputStream(cachedUri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                    true
                } ?: false
            }.getOrDefault(false)
            if (updated) {
                val label = "下载/LexiPulse/$AUTO_BACKUP_FILE_NAME"
                recordBackupSuccess(label)
                return@runCatching label
            }
        }

        // 2. Otherwise insert a fresh entry (e.g. first run or after reinstall with new UID)
        val relPath = "${Environment.DIRECTORY_DOWNLOADS}/LexiPulse"
        val cv = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, AUTO_BACKUP_FILE_NAME)
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
            put(MediaStore.Downloads.RELATIVE_PATH, relPath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val newUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
            ?: throw IllegalStateException("系统媒体库无法创建自动备份文件")
        try {
            val out = resolver.openOutputStream(newUri, "wt")
                ?: throw IllegalStateException("无法写入自动备份文件")
            out.use {
                it.write(bytes)
                it.flush()
            }
            val publishCv = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(newUri, publishCv, null, null)
        } catch (t: Throwable) {
            runCatching { resolver.delete(newUri, null, null) }
            throw t
        }

        prefs.edit().putString(KEY_AUTO_BACKUP_MEDIA_URI, newUri.toString()).apply()
        val label = "下载/LexiPulse/$AUTO_BACKUP_FILE_NAME"
        recordBackupSuccess(label)
        label
    }

    companion object {
        const val PREFS_NAME = "lexipulse_backup_prefs"
        const val AUTO_BACKUP_FILE_NAME = "LexiPulse_AutoBackup.json"
        private const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
        private const val KEY_LAST_BACKUP_MS = "last_backup_ms"
        private const val KEY_LAST_BACKUP_LOCATION = "last_backup_location"
        private const val KEY_AUTO_BACKUP_MEDIA_URI = "auto_backup_media_uri"
        private const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    }
}
