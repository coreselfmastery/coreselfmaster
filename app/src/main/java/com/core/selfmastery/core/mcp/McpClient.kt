package com.core.selfmastery.core.mcp

import com.core.selfmastery.core.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * v1.0 — Minimal MCP (Model Context Protocol) client over streamable HTTP.
 *
 * The owner configures an MCP server endpoint in Settings (any server that
 * speaks MCP over HTTP POST, e.g. mcp-proxy, FastMCP streamable-http). The
 * app then supports the three core calls:
 *  - initialize / tools/list
 *  - tools/call
 *
 * Security: MCP is opt-in and off by default. The AI console only calls a
 * tool when the owner explicitly types a request that names it. Tool results
 * are returned as text for the AI and the owner to read; the MCP server
 * never gets access to the app's data, and this client only sends the
 * arguments the owner approved.
 */

/** A tool exposed by the configured MCP server. */
data class McpTool(
    val name: String,
    val description: String,
)

data class McpToolResult(
    val content: String,
    val isError: Boolean,
)

/** MCP call failures surfaced plainly in the console. */
class McpException(message: String) : IOException(message)

class McpClient(private val repo: SettingsRepository) {

    private var nextId = 1

    private suspend fun endpoint(): Pair<String, String> {
        val s = repo.settingsFlow.first()
        val url = s.mcpUrl.trim()
        if (url.isBlank()) throw McpException("No MCP server set — Settings → AI Providers → MCP")
        return url to s.mcpToken.trim()
    }

    /** Lists the tools the configured server exposes. */
    suspend fun listTools(): List<McpTool> = withContext(Dispatchers.IO) {
        val (url, token) = endpoint()
        val response = rpc(url, token, "tools/list", JSONObject())
        val tools = response.optJSONArray("tools") ?: JSONArray()
        (0 until tools.length()).mapNotNull { i ->
            tools.optJSONObject(i)?.let {
                McpTool(
                    name = it.optString("name"),
                    description = it.optString("description"),
                )
            }
        }.filter { it.name.isNotBlank() }
    }

    /** Calls one tool by name with JSON-string arguments. */
    suspend fun callTool(name: String, argsJson: String): McpToolResult = withContext(Dispatchers.IO) {
        val (url, token) = endpoint()
        val args = runCatching {
            if (argsJson.isBlank()) JSONObject() else JSONObject(argsJson)
        }.getOrElse { throw McpException("Arguments must be JSON, e.g. {\"query\":\"...\"}") }
        val response = rpc(url, token, "tools/call", JSONObject().put("name", name).put("arguments", args))
        val content = response.optJSONArray("content")
        val text = if (content != null) {
            buildString {
                for (i in 0 until content.length()) {
                    val item = content.optJSONObject(i)
                    if (item?.optString("type") == "text") append(item.optString("text"))
                }
            }
        } else {
            response.toString()
        }
        McpToolResult(text.trim(), response.optBoolean("isError", false))
    }

    // ------------------------------------------------------------------
    // JSON-RPC plumbing
    // ------------------------------------------------------------------

    private fun rpc(baseUrl: String, token: String, method: String, params: JSONObject): JSONObject {
        val url = baseUrl.trimEnd('/') + "/mcp"
        val body = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", nextId++)
            .put("method", method)
            .put("params", params)
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json, text/event-stream")
                setRequestProperty("User-Agent", "CoreSelfMastery/1.0 (Android)")
                if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw McpException("MCP server error $code: ${raw.take(160)}")
            return parseMaybeSse(raw)
        } catch (e: McpException) {
            throw e
        } catch (e: IOException) {
            throw McpException("Could not reach the MCP server", )
        } catch (e: Exception) {
            throw McpException("Bad MCP response")
        } finally {
            conn?.disconnect()
        }
    }

    /** Streamable HTTP may answer with SSE frames; take the first data line. */
    private fun parseMaybeSse(raw: String): JSONObject {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) return JSONObject(trimmed)
        val dataLine = trimmed.lineSequence().firstOrNull { it.startsWith("data:") }
        return JSONObject(dataLine?.removePrefix("data:")?.trim() ?: "{}")
    }
}
