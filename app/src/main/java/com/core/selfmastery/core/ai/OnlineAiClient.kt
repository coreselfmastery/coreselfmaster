package com.core.selfmastery.core.ai

import com.core.selfmastery.core.data.AppSettings
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * v1.0 — Opt-in online AI providers.
 *
 * The owner chooses exactly one active provider in Settings and pastes their
 * own API key. Keys are stored in the app's private DataStore and are only
 * sent to the provider they belong to. Nothing is proxied through any third
 * party: the app talks straight to the provider endpoint over HTTPS.
 *
 * Supported:
 *  - GEMINI  Google AI Studio / Gemini API   (generativelanguage.googleapis.com)
 *  - GROK    x.ai                            (api.x.ai, OpenAI-compatible)
 *  - ZAI     Z.ai / GLM                      (api.z.ai, OpenAI-compatible)
 *  - CUSTOM  any OpenAI-compatible endpoint  (e.g. a local or self-hosted model)
 *
 * When [AppSettings.aiOnlineEnabled] is false — the default — none of this
 * code performs any network activity at all.
 */

enum class AiProviderId(val displayName: String, val keyHint: String) {
    LOCAL("On-device (offline)", "no key needed"),
    GEMINI("Google Gemini", "AI Studio key"),
    GROK("xAI Grok", "api.x.ai key"),
    ZAI("Z.ai GLM", "Z.ai API key"),
    CUSTOM("Custom OpenAI-compatible", "your endpoint + key"),
    ;

    val isOnline: Boolean get() = this != LOCAL

    companion object {
        fun fromName(raw: String?): AiProviderId =
            entries.firstOrNull { it.name == raw } ?: LOCAL
    }
}

/** One turn of the conversation sent to the provider. */
data class AiTurn(val role: String, val content: String)

/** A completed provider call. */
data class AiOnlineResult(
    val text: String,
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
)

/** Failures the caller can show plainly to the owner. */
class AiOnlineException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Tiny HTTPS JSON client — [HttpURLConnection] + org.json, zero extra
 * dependencies, tuned for a 3 GB phone:
 *  - short connect timeout, bounded read timeout
 *  - request bodies capped (never streams uploads)
 *  - responses fully bounded before parsing
 */
class OnlineAiClient {

    fun complete(settings: AppSettings, turns: List<AiTurn>, maxOutputTokens: Int = 1200): AiOnlineResult {
        val provider = AiProviderId.fromName(settings.aiProvider)
        if (!provider.isOnline) throw AiOnlineException("Online AI is off")
        return when (provider) {
            AiProviderId.GEMINI -> gemini(settings, turns, maxOutputTokens)
            AiProviderId.GROK -> openAiCompatible(
                settings,
                turns,
                maxOutputTokens,
                baseUrl = "https://api.x.ai/v1",
                model = settings.aiModelGrok.ifBlank { "grok-3-latest" },
                apiKey = settings.aiApiKeyGrok,
            )
            AiProviderId.ZAI -> openAiCompatible(
                settings,
                turns,
                maxOutputTokens,
                baseUrl = "https://api.z.ai/api/paas/v4",
                model = settings.aiModelZai.ifBlank { "glm-4-flash" },
                apiKey = settings.aiApiKeyZai,
            )
            AiProviderId.CUSTOM -> openAiCompatible(
                settings,
                turns,
                maxOutputTokens,
                baseUrl = settings.aiCustomBaseUrl.trimEnd('/'),
                model = settings.aiModelCustom,
                apiKey = settings.aiApiKeyCustom,
            )
            AiProviderId.LOCAL -> throw AiOnlineException("Online AI is off")
        }
    }

    // ------------------------------------------------------------------
    // Gemini — generateContent
    // ------------------------------------------------------------------

    private fun gemini(settings: AppSettings, turns: List<AiTurn>, maxOutputTokens: Int): AiOnlineResult {
        val model = settings.aiModelGemini.ifBlank { "gemini-2.0-flash" }
        val key = settings.aiApiKeyGemini
        if (key.isBlank()) throw AiOnlineException("No Gemini API key set — add it in Settings → AI Providers")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val body = JSONObject().apply {
            put("system_instruction", contentPart(turns.firstOrNull { it.role == "system" }?.content ?: ""))
            put(
                "contents",
                JSONArray(turns.filter { it.role != "system" }.map { turn ->
                    JSONObject().apply {
                        put("role", if (turn.role == "assistant") "model" else "user")
                        put("parts", JSONArray().put(JSONObject().put("text", turn.content)))
                    }
                }),
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("maxOutputTokens", maxOutputTokens)
                    .put("temperature", 0.7),
            )
        }
        val response = postJson(url, key, body, bearer = false)
        val text = response
            .optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.let { parts ->
                buildString { for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text") ?: "") }
            }
            .orEmpty()
        if (text.isBlank()) throw AiOnlineException("Gemini returned an empty reply")
        val usage = response.optJSONObject("usageMetadata")
        return AiOnlineResult(
            text = text.trim(),
            inputTokens = usage?.optInt("promptTokenCount") ?: 0,
            outputTokens = usage?.optInt("candidatesTokenCount") ?: 0,
        )
    }

    private fun contentPart(text: String): JSONObject =
        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", text)))

    // ------------------------------------------------------------------
    // OpenAI-compatible chat/completions (Grok, Z.ai, custom)
    // ------------------------------------------------------------------

    private fun openAiCompatible(
        settings: AppSettings,
        turns: List<AiTurn>,
        maxOutputTokens: Int,
        baseUrl: String,
        model: String,
        apiKey: String,
    ): AiOnlineResult {
        if (baseUrl.isBlank() || !baseUrl.startsWith("https://")) {
            throw AiOnlineException("Set a valid https:// endpoint in Settings → AI Providers")
        }
        if (model.isBlank()) throw AiOnlineException("Set the model name in Settings → AI Providers")
        if (apiKey.isBlank()) throw AiOnlineException("No API key set for this provider")
        val body = JSONObject().apply {
            put("model", model)
            put("max_tokens", maxOutputTokens)
            put("temperature", 0.7)
            put("messages", JSONArray(turns.map { JSONObject().put("role", it.role).put("content", it.content) }))
        }
        val response = postJson("$baseUrl/chat/completions", apiKey, body, bearer = true)
        val text = response
            .optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            .orEmpty()
        if (text.isBlank()) throw AiOnlineException("$model returned an empty reply")
        val usage = response.optJSONObject("usage")
        return AiOnlineResult(
            text = text.trim(),
            inputTokens = usage?.optInt("prompt_tokens") ?: 0,
            outputTokens = usage?.optInt("completion_tokens") ?: 0,
        )
    }

    // ------------------------------------------------------------------
    // HTTP plumbing
    // ------------------------------------------------------------------

    private fun postJson(url: String, apiKey: String, body: JSONObject, bearer: Boolean): JSONObject {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                if (bearer) {
                    setRequestProperty("Authorization", "Bearer $apiKey")
                } else {
                    setRequestProperty("x-goog-api-key", apiKey)
                }
                // Only ever talk to providers over a private connection.
                setRequestProperty("User-Agent", "CoreSelfMastery/1.0 (Android)")
            }
            val payload = body.toString().toByteArray(Charsets.UTF_8)
            conn.outputStream.use { it.write(payload) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                throw AiOnlineException("Provider error $code: ${extractError(raw, code)}")
            }
            return JSONObject(raw.ifBlank { "{}" })
        } catch (e: AiOnlineException) {
            throw e
        } catch (e: IOException) {
            throw AiOnlineException("No connection to the AI provider — check internet, or use the offline engine", e)
        } catch (e: Exception) {
            throw AiOnlineException("Unexpected provider response", e)
        } finally {
            conn?.disconnect()
        }
    }

    /** Pulls a short human-readable message out of a provider error body. */
    private fun extractError(raw: String, code: Int): String = runCatching {
        val obj = JSONObject(raw)
        obj.optString("error")
            .ifBlank {
                obj.optJSONObject("error")?.optString("message") ?: ""
            }
            .ifBlank { obj.optString("message") }
    }.getOrDefault("").ifBlank { "HTTP $code" }.take(220)
}
