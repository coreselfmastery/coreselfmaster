package com.core.selfmastery.core.sync

import com.core.selfmastery.core.backup.BackupManager
import com.core.selfmastery.core.data.SettingsRepository
import com.core.selfmastery.core.security.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.crypto.spec.SecretKeySpec

/** Result of one sync operation, for the red/green indicator in Settings. */
sealed interface SyncResult {
    /** Green: success. */
    data class Up(val at: Long, val bytes: Int) : SyncResult
    data class Down(val at: Long, val restored: Int) : SyncResult
    /** Red: failure with a plain reason. */
    data class Fail(val at: Long, val reason: String) : SyncResult
}

/**
 * v1.0 — Encrypted cloud sync to the owner's OWN storage.
 *
 * Two providers, both configured by the owner with their own credentials:
 *  - WEBDAV: any WebDAV-compatible service (Nextcloud, Synology, Box,
 *    Koofr, Infomaniak…). The app PUTs one encrypted file and GETs it back.
 *  - GIST: a GitHub Gist (private by default). The app PATCHes the file
 *    content through the GitHub API with a classic PAT or fine-grained token.
 *
 * Design contract:
 *  - The backup payload is encrypted with AES-256-GCM using a key derived
 *    from a sync passphrase chosen by the owner (PBKDF2, 150k iterations).
 *    The passphrase is never stored; the cloud only ever holds ciphertext.
 *  - Nothing is sent anywhere until the owner configures it in Settings.
 *  - After a reinstall: set the same provider + passphrase, tap Restore —
 *    all data comes back in one tap.
 */
class CloudSync(
    private val backup: BackupManager,
    private val settingsRepo: SettingsRepository,
) {
    companion object {
        const val FILE_NAME = "core-selfmastery-backup.enc"
        const val GIST_API = "https://api.github.com"
    }

    // ------------------------------------------------------------------
    // Passphrase handling (derived once per session, never stored)
    // ------------------------------------------------------------------

    @Volatile
    private var sessionKey: SecretKeySpec? = null

    /** True when a sync passphrase has been derived this session. */
    val hasPassphrase: Boolean get() = sessionKey != null

    suspend fun setPassphrase(passphrase: String) {
        val s = settingsRepo.settingsFlow.first()
        sessionKey = VaultCrypto.deriveKey(passphrase, stableSalt(s.syncUrl, s.syncToken))
    }

    fun clearPassphrase() {
        sessionKey = null
    }

    /**
     * Salt derived from the account identity (URL + token) so the same
     * account + passphrase always reproduces the key after a reinstall,
     * while the stored material alone cannot derive it without the passphrase.
     */
    private fun stableSalt(url: String, token: String): String {
        var h = 1125899906842597L
        for (c in "$url|$token".toCharArray()) h = 31 * h + c.code
        return java.util.Base64.getEncoder().encodeToString(
            byteArrayOf(
                (h ushr 56).toByte(), (h ushr 48).toByte(), (h ushr 40).toByte(), (h ushr 32).toByte(),
                (h ushr 24).toByte(), (h ushr 16).toByte(), (h ushr 8).toByte(), h.toByte(),
                0x5A, 0x43, 0x6F, 0x72, 0x65, 0x2D, 0x76, 0x31,
            )
        )
    }

    // ------------------------------------------------------------------
    // Public operations
    // ------------------------------------------------------------------

    /** Green/red up-sync: export → encrypt → upload. */
    suspend fun push(): SyncResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        try {
            val key = sessionKey ?: return@withContext SyncResult.Fail(now, "Set your sync passphrase first")
            val json = backup.export()
            val encrypted = VaultCrypto.encrypt(key, json)
            val bytes = encrypted.toByteArray(Charsets.UTF_8)
            upload(bytes)
            settingsRepo.setSyncLastAt(now)
            SyncResult.Up(now, bytes.size)
        } catch (e: IOException) {
            SyncResult.Fail(now, e.message ?: "network error")
        } catch (e: Exception) {
            SyncResult.Fail(now, e.message ?: "sync failed")
        }
    }

    /** Green/red down-sync: download → decrypt → restore (one-tap full restore). */
    suspend fun pull(): SyncResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        try {
            val key = sessionKey ?: return@withContext SyncResult.Fail(now, "Set your sync passphrase first")
            val encrypted = download()
            if (encrypted.isBlank()) return@withContext SyncResult.Fail(now, "No backup found in the cloud")
            val json = runCatching { VaultCrypto.decrypt(key, encrypted) }
                .getOrElse {
                    return@withContext SyncResult.Fail(now, "Wrong passphrase — the cloud backup could not be decrypted")
                }
            val result = backup.import(json)
            settingsRepo.setSyncLastAt(now)
            SyncResult.Down(now, result.total)
        } catch (e: IOException) {
            SyncResult.Fail(now, e.message ?: "network error")
        } catch (e: Exception) {
            SyncResult.Fail(now, e.message ?: "restore failed")
        }
    }

    /** When the last successful sync happened (0 = never), for the UI. */
    suspend fun lastSyncAt(): Long = settingsRepo.settingsFlow.first().syncLastAt

    // ------------------------------------------------------------------
    // Providers
    // ------------------------------------------------------------------

    private enum class Provider { WEBDAV, GIST }

    private suspend fun config(): Triple<Provider, String, String>? {
        val s = settingsRepo.settingsFlow.first()
        val url = s.syncUrl.trim()
        val token = s.syncToken.trim()
        if (url.isBlank() || token.isBlank()) return null
        val provider = if (url.contains("gist.github.com", ignoreCase = true) || url.equals("gist", ignoreCase = true)) {
            Provider.GIST
        } else {
            Provider.WEBDAV
        }
        return Triple(provider, url, token)
    }

    private suspend fun upload(bytes: ByteArray) {
        val (provider, url, token) = config() ?: throw IOException("Cloud sync is not configured")
        when (provider) {
            Provider.GIST -> {
                val gistId = url.substringAfter("gist.github.com/", "").trimEnd('/')
                if (gistId.isBlank()) throw IOException("Paste the full link to your private Gist")
                val body = JSONObject()
                    .put(
                        "files",
                        JSONObject().put(
                            FILE_NAME,
                            JSONObject().put("content", String(bytes, Charsets.UTF_8)),
                        ),
                    )
                    .toString()
                http(
                    method = "POST",
                    override = "PATCH",
                    url = "$GIST_API/gists/$gistId",
                    token = token,
                    body = body.toByteArray(Charsets.UTF_8),
                    contentType = "application/json",
                ) { code -> code in 200..299 }
            }
            Provider.WEBDAV -> {
                val target = url.trimEnd('/') + "/" + FILE_NAME
                http("PUT", null, target, token, bytes, "application/octet-stream") { code -> code in 200..299 }
            }
        }
    }

    private suspend fun download(): String {
        val (provider, url, token) = config() ?: throw IOException("Cloud sync is not configured")
        return when (provider) {
            Provider.GIST -> {
                val gistId = url.substringAfter("gist.github.com/", "").trimEnd('/')
                if (gistId.isBlank()) throw IOException("Paste the full link to your private Gist")
                val raw = http("GET", null, "$GIST_API/gists/$gistId", token, null, null) { code -> code == 200 }
                val gist = JSONObject(raw)
                gist.optJSONObject("files")?.optJSONObject(FILE_NAME)?.optString("content") ?: ""
            }
            Provider.WEBDAV -> {
                val target = url.trimEnd('/') + "/" + FILE_NAME
                http("GET", null, target, token, null, null) { code -> code == 200 }
            }
        }
    }

    private fun http(
        method: String,
        override: String?,
        url: String,
        token: String,
        body: ByteArray?,
        contentType: String?,
        ok: (Int) -> Boolean,
    ): String {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "CoreSelfMastery/1.0 (Android)")
                if (contentType != null) setRequestProperty("Content-Type", contentType)
                if (url.contains("api.github.com")) {
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/vnd.github+json")
                    override?.let { setRequestProperty("X-HTTP-Method-Override", it) }
                } else {
                    // WebDAV basic auth: the token doubles as the password.
                    val basic = java.util.Base64.getEncoder()
                        .encodeToString(("$token:").toByteArray(Charsets.UTF_8))
                    setRequestProperty("Authorization", "Basic $basic")
                }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Length", body.size.toString())
                }
            }
            if (body != null) conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            val stream = if (ok(code)) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (!ok(code)) throw IOException("HTTP $code: ${text.take(160)}")
            return text
        } finally {
            conn?.disconnect()
        }
    }
}
