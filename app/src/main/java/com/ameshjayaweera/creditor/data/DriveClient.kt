package com.ameshjayaweera.creditor.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.ameshjayaweera.creditor.domain.RemoteBackup
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

/** The user has to approve access again on screen; a background job can't do that. */
class DriveSignInNeeded : IOException("Google Drive access needs approval")

/**
 * Talks to the app's own hidden Drive folder over plain HTTPS. The drive.appdata permission lets the app
 * see only files it created, never anything else in the user's Drive.
 */
class DriveClient(private val context: Context) {
    sealed interface LinkResult {
        data object Linked : LinkResult
        data class NeedsApproval(val intent: PendingIntent) : LinkResult
    }

    private val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

    suspend fun link(): LinkResult = withContext(Dispatchers.IO) {
        val result = authorize()
        val intent = result.pendingIntent
        if (result.hasResolution() && intent != null) LinkResult.NeedsApproval(intent) else LinkResult.Linked
    }

    /** True if the user approved access on Google's screen. */
    fun approved(data: Intent?): Boolean = runCatching {
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data).accessToken != null
    }.getOrDefault(false)

    suspend fun list(): List<RemoteBackup> = withToken { token ->
        val fields = enc("files(id,name,createdTime,size)")
        val url = "$API/files?spaces=appDataFolder&pageSize=1000&orderBy=${enc("createdTime desc")}&fields=$fields"
        val files = JSONObject(String(call("GET", url, token))).getJSONArray("files")
        (0 until files.length()).map { files.getJSONObject(it) }
            .filter { it.getString("name").startsWith(PREFIX) }
            .map {
                RemoteBackup(
                    it.getString("id"), it.getString("name"),
                    Instant.parse(it.getString("createdTime")).toEpochMilli(), it.optLong("size"),
                )
            }
    }

    /** Uploads and checks Drive's own checksum against ours, so a cut-off upload never counts as a backup. */
    suspend fun upload(name: String, bytes: ByteArray) = withToken { token ->
        val boundary = "creditor-" + UUID.randomUUID()
        val meta = JSONObject().put("name", name).put("parents", org.json.JSONArray().put("appDataFolder"))
        val body = ("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/json\r\n\r\n").toByteArray() + bytes + "\r\n--$boundary--".toByteArray()
        val url = "$UPLOAD/files?uploadType=multipart&fields=${enc("id,md5Checksum")}"
        val reply = JSONObject(String(call("POST", url, token, body, "multipart/related; boundary=$boundary")))
        val expected = MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }
        if (reply.optString("md5Checksum") != expected) {
            runCatching { call("DELETE", "$API/files/${reply.getString("id")}", token) }
            throw IOException("Upload check failed")
        }
    }

    suspend fun download(id: String): ByteArray = withToken { call("GET", "$API/files/${enc(id)}?alt=media", it) }

    suspend fun delete(id: String) {
        withToken { call("DELETE", "$API/files/${enc(id)}", it) }
    }

    private fun authorize(): AuthorizationResult =
        Tasks.await(Identity.getAuthorizationClient(context).authorize(request))

    private suspend fun <T> withToken(block: (String) -> T): T = withContext(Dispatchers.IO) {
        try {
            block(token())
        } catch (e: HttpException) {
            if (e.code != 401) throw e
            // Google caches tokens for us; an expired one has to be dropped before asking for a new one.
            Tasks.await(Identity.getAuthorizationClient(context).clearToken(ClearTokenRequest.builder().setToken(e.token).build()))
            block(token())
        }
    }

    private fun token(): String {
        val result = authorize()
        if (result.hasResolution()) throw DriveSignInNeeded()
        return result.accessToken ?: throw DriveSignInNeeded()
    }

    private class HttpException(val code: Int, val token: String) : IOException("Drive answered $code")

    private fun call(method: String, url: String, token: String, body: ByteArray? = null, type: String? = null): ByteArray {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 20_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", type)
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val code = connection.responseCode
            if (code !in 200..299) throw HttpException(code, token)
            return if (code == 204) ByteArray(0) else connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }

    private fun enc(text: String) = URLEncoder.encode(text, "UTF-8")

    companion object {
        const val PREFIX = "creditor-"
        private const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        private const val API = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
    }
}
