package com.mnml.launcher.data.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

sealed class NotesSyncApiResult<out T> {
    data class Success<T>(val data: T) : NotesSyncApiResult<T>()
    data class Error(val message: String, val code: String? = null, val httpStatus: Int = 0) :
        NotesSyncApiResult<Nothing>()
}

data class AuthResponse(
    val username: String,
    val token: String
)

data class SyncResponse(
    val snapshot: NotesSnapshot,
    val syncedAt: Long
)

/**
 * Lightweight zero-dependency HTTPS client for MNML Notes Vercel sync API.
 */
object NotesSyncClient {
    const val DEFAULT_SERVER_URL = "https://mnml.havrda.dev"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    fun normalizeServerUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return withScheme.trimEnd('/')
    }

    suspend fun register(
        serverUrl: String,
        username: String,
        password: String
    ): NotesSyncApiResult<AuthResponse> = authRequest(
        serverUrl = serverUrl,
        endpoint = "/api/auth/register",
        username = username,
        password = password
    )

    suspend fun login(
        serverUrl: String,
        username: String,
        password: String
    ): NotesSyncApiResult<AuthResponse> = authRequest(
        serverUrl = serverUrl,
        endpoint = "/api/auth/login",
        username = username,
        password = password
    )

    suspend fun logout(serverUrl: String, token: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                val base = normalizeServerUrl(serverUrl)
                if (base.isEmpty() || token.isBlank()) return@runCatching
                executeJsonRequest(
                    url = "$base/api/auth/logout",
                    method = "POST",
                    token = token,
                    body = JSONObject()
                )
            }
        }
    }

    suspend fun sync(
        serverUrl: String,
        token: String,
        snapshot: NotesSnapshot
    ): NotesSyncApiResult<SyncResponse> = withContext(Dispatchers.IO) {
        val base = normalizeServerUrl(serverUrl)
        if (base.isEmpty()) {
            return@withContext NotesSyncApiResult.Error("Missing server URL", "INVALID_URL")
        }

        val payload = JSONObject().apply {
            put("checklist", JSONArray(NotesCodec.encodeChecklist(snapshot.checklist)))
            put("notes", JSONArray(NotesCodec.encodeNotes(snapshot.notes)))
            put("deletedIds", JSONObject(NotesCodec.encodeDeletedIds(snapshot.deletedIds)))
        }

        val response = runCatching {
            executeJsonRequest(
                url = "$base/api/sync",
                method = "POST",
                token = token,
                body = payload
            )
        }.getOrElse { err ->
            return@withContext NotesSyncApiResult.Error(
                message = err.localizedMessage ?: "Network error",
                code = "NETWORK_ERROR"
            )
        }

        val (status, json) = response
        if (status in 200..299 && json?.optBoolean("ok", false) == true) {
            val checklist = NotesCodec.decodeChecklist(json.optJSONArray("checklist")?.toString())
            val notes = NotesCodec.decodeNotes(json.optJSONArray("notes")?.toString())
            val deletedIds = NotesCodec.decodeDeletedIds(json.optJSONObject("deletedIds")?.toString())
            val syncedAt = json.optLong("syncedAt", System.currentTimeMillis())
            NotesSyncApiResult.Success(
                SyncResponse(
                    snapshot = NotesSnapshot(
                        checklist = checklist,
                        notes = notes,
                        deletedIds = deletedIds
                    ),
                    syncedAt = syncedAt
                )
            )
        } else {
            NotesSyncApiResult.Error(
                message = json?.optString("error")?.takeIf { it.isNotBlank() } ?: "HTTP $status",
                code = json?.optString("code")?.takeIf { it.isNotBlank() }
                    ?: if (status == 401) "UNAUTHORIZED" else null,
                httpStatus = status
            )
        }
    }

    private suspend fun authRequest(
        serverUrl: String,
        endpoint: String,
        username: String,
        password: String
    ): NotesSyncApiResult<AuthResponse> = withContext(Dispatchers.IO) {
        val base = normalizeServerUrl(serverUrl)
        if (base.isEmpty()) {
            return@withContext NotesSyncApiResult.Error("Missing server URL", "INVALID_URL")
        }

        val payload = JSONObject().apply {
            put("username", username.trim())
            put("password", password)
        }

        val response = runCatching {
            executeJsonRequest(
                url = "$base$endpoint",
                method = "POST",
                token = null,
                body = payload
            )
        }.getOrElse { err ->
            return@withContext NotesSyncApiResult.Error(
                message = err.localizedMessage ?: "Network error",
                code = "NETWORK_ERROR"
            )
        }

        val (status, json) = response
        if (status in 200..299 && json?.optBoolean("ok", false) == true) {
            val outUser = json.optString("username", "").trim()
            val outToken = json.optString("token", "").trim()
            if (outUser.isNotEmpty() && outToken.isNotEmpty()) {
                NotesSyncApiResult.Success(AuthResponse(username = outUser, token = outToken))
            } else {
                NotesSyncApiResult.Error("Unexpected server response", "INVALID_RESPONSE", status)
            }
        } else {
            NotesSyncApiResult.Error(
                message = json?.optString("error")?.takeIf { it.isNotBlank() } ?: "HTTP $status",
                code = json?.optString("code")?.takeIf { it.isNotBlank() },
                httpStatus = status
            )
        }
    }

    private fun executeJsonRequest(
        url: String,
        method: String,
        token: String?,
        body: JSONObject?
    ): Pair<Int, JSONObject?> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "MNML-Launcher-Android")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }

        return try {
            if (body != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body.toString())
                    writer.flush()
                }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.let { s ->
                BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()
            val parsed = runCatching { if (raw.isNotBlank()) JSONObject(raw) else null }.getOrNull()
            status to parsed
        } finally {
            conn.disconnect()
        }
    }
}
