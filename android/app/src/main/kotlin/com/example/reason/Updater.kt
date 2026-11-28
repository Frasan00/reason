package com.example.reason

import android.content.Context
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

    /** Downloads the APK into the cache and checks it against the published hash. */
    fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "reason-${info.versionName}.apk")
        copy(info.apkUrl, target, onProgress)
        val expected = info.checksumUrl
            ?.let { read(it) }
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.firstOrNull()
        if (!expected.isNullOrEmpty()) {
            val actual = sha256(target)
            if (!expected.equals(actual, ignoreCase = true)) {
                target.delete()
                throw IllegalStateException("The APK does not match its checksum")
            }
        }
        return target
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

    private fun copy(url: String, target: File, onProgress: (Long, Long) -> Unit) {
        val connection = open(url)
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Download failed (${connection.responseCode})")
            }
            val total = connection.contentLengthLong.coerceAtLeast(0L)
            var done = 0L
            var lastEmit = 0L
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        done += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit > 250) {
                            lastEmit = now
                            onProgress(done, total)
                        }
                    }
                }
            }
            onProgress(done, total.coerceAtLeast(done))
        } finally {
            connection.disconnect()
        }
    }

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
