package com.example.reason

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateInfo(
    val versionName: String,
    val versionCode: Long,
    val apkUrl: String,
    val checksumUrl: String?,
)

/** Reads the latest GitHub release and fetches its APK. */
object Updater {
    const val API = "https://api.github.com/repos/Frasan00/reason/releases/latest"
    private const val TIMEOUT_MS = 15_000

    /** "v0.1.4" becomes 104, the same scheme the release workflow gives the APK. */
    fun versionCode(tag: String): Long {
        val name = tag.removePrefix("v").substringBefore('-')
        val parts = name.split('.').map { it.toIntOrNull() ?: 0 }
        if (parts.isEmpty()) return 0
        return parts.getOrElse(0) { 0 } * 10_000L +
            parts.getOrElse(1) { 0 } * 100L +
            parts.getOrElse(2) { 0 }
    }

    fun latest(): UpdateInfo? {
        val body = read(API) ?: return null
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        if (json.optBoolean("prerelease", false)) return null
        if (json.optBoolean("draft", false)) return null
        val tag = json.optString("tag_name")
        if (tag.isEmpty()) return null
        val assets = json.optJSONArray("assets") ?: return null
        var apk: String? = null
        var checksum: String? = null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            if (name.endsWith(".apk")) apk = url
            if (name.endsWith(".apk.sha256")) checksum = url
        }
        val apkUrl = apk ?: return null
        return UpdateInfo(
            versionName = tag.removePrefix("v"),
            versionCode = versionCode(tag),
            apkUrl = apkUrl,
            checksumUrl = checksum,
        )
    }

    /**
     * Downloads the APK through the system download manager, which follows the
     * release redirect, survives a VPN and shows its own progress notification.
     */
    fun download(
        context: Context,
        info: UpdateInfo,
        title: String,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): File {
        val manager = context.getSystemService(DownloadManager::class.java)
            ?: throw IllegalStateException("No download manager")
        val dir = File(context.getExternalFilesDir(null), "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val name = "reason-${info.versionName}.apk"
        File(dir, name).delete()

        val request = DownloadManager.Request(Uri.parse(info.apkUrl))
            .setTitle(title)
            .setDescription(title)
            .setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE,
            )
            .setDestinationInExternalFilesDir(context, null, "updates/$name")
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
        val id = manager.enqueue(request)

        while (true) {
            Thread.sleep(400)
            val cursor = manager.query(
                DownloadManager.Query().setFilterById(id),
            ) ?: continue
            cursor.use {
                if (!it.moveToFirst()) continue
                val status = it.getInt(
                    it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS),
                )
                val done = it.getLong(
                    it.getColumnIndexOrThrow(
                        DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR,
                    ),
                )
                val total = it.getLong(
                    it.getColumnIndexOrThrow(
                        DownloadManager.COLUMN_TOTAL_SIZE_BYTES,
                    ),
                )
                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        val file = File(dir, name)
                        verify(file, info)
                        return file
                    }

                    DownloadManager.STATUS_FAILED -> {
                        val reason = it.getInt(
                            it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON),
                        )
                        throw IllegalStateException("Download failed, reason $reason")
                    }

                    else -> onProgress(done, total)
                }
            }
        }
    }

    private fun verify(file: File, info: UpdateInfo) {
        if (!file.exists() || file.length() == 0L) {
            throw IllegalStateException("The downloaded file is empty")
        }
        val expected = info.checksumUrl
            ?.let { read(it) }
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.firstOrNull()
        if (!expected.isNullOrEmpty() && !expected.equals(sha256(file), ignoreCase = true)) {
            file.delete()
            throw IllegalStateException("The APK does not match its checksum")
        }
    }

    private fun read(url: String): String? = runCatching {
        val connection = open(url)
        try {
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private fun open(url: String): HttpURLConnection {
        return (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "reason-android")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
