package com.memome.app.backup

import android.content.Context
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One backup file in the user's Google Drive (hidden app folder). */
data class BackupFile(val id: String, val name: String, val createdTime: String)

/**
 * Backs up the user's memos to a hidden memoMe folder in their own Google Drive
 * (like WhatsApp), and restores them.
 */
object DriveBackup {
    private const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val KEEP = 10

    private const val PREFS = "memome_backup"
    const val FREQ_DAILY = "daily"
    const val FREQ_WEEKLY = "weekly"
    const val FREQ_OFF = "off"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun frequency(ctx: Context): String = prefs(ctx).getString("freq", FREQ_DAILY) ?: FREQ_DAILY

    fun setFrequency(ctx: Context, value: String) {
        prefs(ctx).edit().putString("freq", value).commit()
    }

    fun lastBackup(ctx: Context): Long = prefs(ctx).getLong("last", 0L)

    private fun setLastBackup(ctx: Context, at: Long) {
        prefs(ctx).edit().putLong("last", at).commit()
    }

    fun isDue(ctx: Context): Boolean {
        val gap = when (frequency(ctx)) {
            FREQ_DAILY -> 20 * 60 * 60 * 1000L
            FREQ_WEEKLY -> 6 * 24 * 60 * 60 * 1000L
            else -> return false
        }
        return System.currentTimeMillis() - lastBackup(ctx) >= gap
    }

    private fun request(): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(SCOPE)))
            .build()

    /** Asks Google for access to the hidden Drive folder. May need the user's approval (hasResolution). */
    suspend fun authorize(ctx: Context): AuthorizationResult =
        Identity.getAuthorizationClient(ctx).authorize(request()).await()

    /** A Drive access token if the user already approved; null if approval is needed. */
    suspend fun tokenSilently(ctx: Context): String? =
        try {
            val result = authorize(ctx)
            if (result.hasResolution()) null else result.accessToken
        } catch (e: Exception) {
            null
        }

    // ---------- Backup ----------

    /** Creates a backup now. Returns true on success. */
    suspend fun backupNow(ctx: Context, token: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val user = FirebaseAuth.getInstance().currentUser ?: return@withContext false
            val email = user.email ?: return@withContext false
            val db = FirebaseFirestore.getInstance()

            val memos = db.collection("memos").whereArrayContains("members", email).get().await()
            val settings = db.collection("users").document(user.uid).get().await()

            val root = JSONObject()
            root.put("app", "memoMe")
            root.put("version", 1)
            root.put("createdAt", System.currentTimeMillis())
            root.put("email", email)
            val list = JSONArray()
            for (doc in memos.documents) {
                val item = JSONObject()
                item.put("id", doc.id)
                item.put("data", toJson(doc.data ?: emptyMap<String, Any?>()))
                list.put(item)
            }
            root.put("memos", list)
            root.put("settings", toJson(settings.data ?: emptyMap<String, Any?>()))

            val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
            upload(token, "memome-backup-$stamp.json", root.toString())
            setLastBackup(ctx, System.currentTimeMillis())
            prune(token)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun upload(token: String, name: String, content: String) {
        val boundary = "memomeboundary" + System.currentTimeMillis()
        val meta = JSONObject()
        meta.put("name", name)
        meta.put("parents", JSONArray().put("appDataFolder"))
        val body = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(meta.toString()).append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(content).append("\r\n")
            append("--").append(boundary).append("--")
        }
        val conn = URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
            .openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("Upload failed: $code")
        } finally {
            conn.disconnect()
        }
    }

    /** Keeps only the newest backups. */
    private fun prune(token: String) {
        val files = listSync(token)
        for (file in files.drop(KEEP)) {
            try {
                val conn = URL("https://www.googleapis.com/drive/v3/files/${file.id}").openConnection() as HttpURLConnection
                conn.requestMethod = "DELETE"
                conn.setRequestProperty("Authorization", "Bearer $token")
                conn.responseCode
                conn.disconnect()
            } catch (e: Exception) {
                // Try again next time.
            }
        }
    }

    // ---------- List and restore ----------

    suspend fun list(token: String): List<BackupFile> = withContext(Dispatchers.IO) {
        try {
            listSync(token)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun listSync(token: String): List<BackupFile> {
        val url = "https://www.googleapis.com/drive/v3/files" +
            "?spaces=appDataFolder" +
            "&fields=files(id%2Cname%2CcreatedTime)" +
            "&orderBy=createdTime%20desc" +
            "&pageSize=50"
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.setRequestProperty("Authorization", "Bearer $token")
            if (conn.responseCode != 200) return emptyList()
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val files = JSONObject(text).optJSONArray("files") ?: return emptyList()
            val result = ArrayList<BackupFile>()
            for (i in 0 until files.length()) {
                val f = files.getJSONObject(i)
                result.add(BackupFile(f.getString("id"), f.optString("name"), f.optString("createdTime")))
            }
            return result
        } finally {
            conn.disconnect()
        }
    }

    /** Restores memos from a backup file. Returns how many memos were restored, or -1 on failure. */
    suspend fun restore(token: String, fileId: String): Int = withContext(Dispatchers.IO) {
        try {
            val conn = URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media").openConnection() as HttpURLConnection
            val text = try {
                conn.setRequestProperty("Authorization", "Bearer $token")
                if (conn.responseCode != 200) return@withContext -1
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
            val root = JSONObject(text)
            val memos = root.optJSONArray("memos") ?: return@withContext 0
            val db = FirebaseFirestore.getInstance()
            var restored = 0
            for (i in 0 until memos.length()) {
                val item = memos.getJSONObject(i)
                val id = item.optString("id")
                val data = item.optJSONObject("data") ?: continue
                if (id.isBlank()) continue
                try {
                    @Suppress("UNCHECKED_CAST")
                    val map = fromJson(data) as Map<String, Any?>
                    db.collection("memos").document(id).set(map).await()
                    restored++
                } catch (e: Exception) {
                    // A memo someone else owns and deleted cannot be brought back by us; skip it.
                }
            }
            restored
        } catch (e: Exception) {
            -1
        }
    }

    // ---------- JSON helpers ----------

    private fun toJson(value: Any?): Any? = when (value) {
        null -> JSONObject.NULL
        is Map<*, *> -> {
            val o = JSONObject()
            for ((k, v) in value) {
                if (k is String) o.put(k, toJson(v))
            }
            o
        }
        is List<*> -> {
            val a = JSONArray()
            for (v in value) a.put(toJson(v))
            a
        }
        is Number, is String, is Boolean -> value
        else -> value.toString()
    }

    private fun fromJson(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> {
            val map = HashMap<String, Any?>()
            val keys = value.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = fromJson(value.get(k))
            }
            map
        }
        is JSONArray -> {
            val list = ArrayList<Any?>()
            for (i in 0 until value.length()) list.add(fromJson(value.get(i)))
            list
        }
        is Int -> value.toLong()
        else -> value
    }
}
