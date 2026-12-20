package ai.storyteller.craftanything

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal data class McpBridgeTool(
    val name: String,
    val description: String,
    val inputSchema: String,
    val requiresApproval: Boolean
)

internal class McpBridgeClient {
    suspend fun listTools(baseUrl: String, apiToken: String): List<McpBridgeTool> = withContext(Dispatchers.IO) {
        val response = request(baseUrl, apiToken, "GET", "/v1/tools")
        val array = JSONArray(response)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            McpBridgeTool(
                name = item.getString("name"),
                description = item.optString("description"),
                inputSchema = item.optString("inputSchema"),
                requiresApproval = item.optBoolean("requiresApproval")
            )
        }
    }

    suspend fun callTool(
        baseUrl: String,
        apiToken: String,
        name: String,
        argumentsJson: String,
        approvalToken: String
    ): String = withContext(Dispatchers.IO) {
        val arguments = JSONObject(argumentsJson)
        request(
            baseUrl = baseUrl,
            apiToken = apiToken,
            method = "POST",
            path = "/v1/tools/${Uri.encode(name)}/call",
            body = arguments.toString(),
            approvalToken = approvalToken
        )
    }

    private fun request(
        baseUrl: String,
        apiToken: String,
        method: String,
        path: String,
        body: String? = null,
        approvalToken: String = ""
    ): String {
        require(apiToken.length >= 24) { "MCP 브리지 API 토큰은 24자 이상이어야 합니다." }
        val base = Uri.parse(baseUrl.trim().trimEnd('/'))
        val host = base.host.orEmpty()
        val loopback = host == "localhost" || host == "127.0.0.1"
        require(base.scheme == "https" || (base.scheme == "http" && loopback)) {
            "원격 MCP 브리지는 HTTPS 주소를 사용하세요."
        }
        require(base.userInfo == null && base.query == null && base.fragment == null) {
            "브리지 주소에 사용자 정보, 쿼리 또는 fragment를 넣지 마세요."
        }
        val connection = (URL(baseUrl.trim().trimEnd('/') + path).openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = method
            connection.connectTimeout = 10_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Authorization", "Bearer $apiToken")
            if (approvalToken.isNotBlank()) connection.setRequestProperty("X-Wecandoit-Approval", approvalToken)
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = runCatching { JSONObject(response).optString("error") }.getOrDefault(response)
                error("MCP 브리지 HTTP $status: ${detail.take(1000)}")
            }
            return response
        } finally {
            connection.disconnect()
        }
    }
}
