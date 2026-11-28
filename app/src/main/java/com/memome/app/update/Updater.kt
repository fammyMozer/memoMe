package com.memome.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Checks GitHub for a newer build, downloads it and opens the Android installer. */
object Updater {
    private const val LATEST_API = "https://api.github.com/repos/fammyMozer/memoMe/releases/latest"
    private const val APK_URL = "https://github.com/fammyMozer/memoMe/releases/latest/download/memoMe.apk"

    fun currentVersion(ctx: Context): Long =
        try {
            PackageInfoCompat.getLongVersionCode(ctx.packageManager.getPackageInfo(ctx.packageName, 0))
        } catch (e: Exception) {
            0L
        }

    fun versionName(ctx: Context): String =
        try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }

    /** A release on GitHub: build number and the version people see (for example 0.4.0). */
    data class Release(val build: Long, val name: String)

    /** Reads tags like "v0.4.0-build12" (and older ones like "build-5"). */
    fun parseTag(tag: String): Release? {
        val build = tag.substringAfterLast("build").trimStart('-').toLongOrNull() ?: return null
        val name = if (tag.startsWith("v")) tag.removePrefix("v").substringBefore("-build") else build.toString()
        return Release(build, name)
    }

    /** The newest release on GitHub, or null if it could not be checked. */
    suspend fun latestVersion(): Release? = withContext(Dispatchers.IO) {
        try {
            val conn = URL(LATEST_API).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            try {
                if (conn.responseCode != 200) {
                    null
                } else {
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    parseTag(JSONObject(text).optString("tag_name"))
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Downloads the newest APK. Returns the file, or null on failure. */
    suspend fun download(ctx: Context, onProgress: (Float) -> Unit): File? = withContext(Dispatchers.IO) {
        try {
            val dir = File(ctx.cacheDir, "updates")
            dir.mkdirs()
            val file = File(dir, "memoMe-update.apk")

            var url = URL(APK_URL)
            var conn: HttpURLConnection? = null
            for (attempt in 0..5) {
                val c = url.openConnection() as HttpURLConnection
                c.instanceFollowRedirects = false
                c.connectTimeout = 15_000
                c.readTimeout = 30_000
                val code = c.responseCode
                if (code in 300..399) {
                    val location = c.getHeaderField("Location")
                    c.disconnect()
                    if (location == null) break
                    url = URL(url, location)
                } else if (code == 200) {
                    conn = c
                    break
                } else {
                    c.disconnect()
                    break
                }
            }
            val connection = conn ?: return@withContext null

            try {
                val total = connection.contentLengthLong
                var done = 0L
                connection.inputStream.use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            if (total > 0) onProgress(done.toFloat() / total)
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
            file
        } catch (e: Exception) {
            null
        }
    }

    /** Whether Android lets memoMe open the installer (asked once per phone). */
    fun canInstall(ctx: Context): Boolean = ctx.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(ctx: Context) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: Exception) {
            // Settings screen not available.
        }
    }

    fun install(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }
}
