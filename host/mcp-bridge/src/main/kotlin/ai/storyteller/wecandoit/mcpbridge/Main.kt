package ai.storyteller.wecandoit.mcpbridge

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.sse.SSE
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.client.request.headers
import io.modelcontextprotocol.kotlin.sdk.client.Client
import io.modelcontextprotocol.kotlin.sdk.client.StreamableHttpClientTransport
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.net.URI
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val json = Json { ignoreUnknownKeys = true }

private data class Config(
    val apiToken: String,
    val mcpUrl: String,
    val mcpToken: String,
    val port: Int,
    val policy: ToolPolicy
) {
    companion object {
        fun fromEnvironment(env: Map<String, String>): Config {
            val apiToken = env["WECANDOIT_API_TOKEN"].orEmpty()
            require(apiToken.length >= 24) { "WECANDOIT_API_TOKEN must contain at least 24 characters" }
            val mcpUrl = env["MCP_SERVER_URL"].orEmpty()
            if (mcpUrl.isNotBlank()) {
                val uri = runCatching { URI(mcpUrl) }.getOrElse {
                    throw IllegalArgumentException("MCP_SERVER_URL is not a valid URI", it)
                }
                val loopback = uri.host in setOf("localhost", "127.0.0.1", "::1")
                require(uri.scheme == "https" || (uri.scheme == "http" && loopback)) {
                    "MCP_SERVER_URL must use HTTPS (HTTP is allowed only for loopback)"
                }
                require(uri.userInfo == null && uri.fragment == null) {
                    "MCP_SERVER_URL must not contain user-info or a fragment"
                }
            }
            return Config(
                apiToken = apiToken,
                mcpUrl = mcpUrl,
                mcpToken = env["MCP_SERVER_TOKEN"].orEmpty(),
                port = env["PORT"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: 8787,
                policy = ToolPolicy.fromEnvironment(env)
            )
        }
    }
}

private class McpGateway(private val config: Config) {
    suspend fun listTools(): JsonArray = withSession { client ->
        val result = client.listTools()
        buildJsonArray {
            result.tools.filter { config.policy.isAllowed(it.name) }.forEach { tool ->
                add(buildJsonObject {
                    put("name", tool.name)
                    put("description", tool.description.orEmpty())
                    put("inputSchema", tool.inputSchema.toString())
                    put("requiresApproval", config.policy.requiresApproval(tool.name))
                })
            }
        }
    }

    suspend fun callTool(name: String, arguments: JsonObject, approval: String?): JsonObject {
        if (!config.policy.mayInvoke(name, approval)) {
            throw SecurityException("Tool is not allowlisted or requires a valid user approval token.")
        }
        return withSession { client ->
            val nativeArgs = arguments.mapValues { (_, value) -> value.toNativeValue() }
            val result = client.callTool(name = name, arguments = nativeArgs)
            buildJsonObject {
                put("isError", result.isError == true)
                put("content", buildJsonArray {
                    result.content.forEach { item ->
                        add(JsonPrimitive((item as? TextContent)?.text ?: item.toString()))
                    }
                })
            }
        }
    }

    private suspend fun <T> withSession(block: suspend (Client) -> T): T {
        check(config.mcpUrl.isNotBlank()) { "MCP_SERVER_URL is not configured." }
        val http = HttpClient(CIO) { install(SSE) }
        val client = Client(
            clientInfo = Implementation(name = "wecandoit-android-bridge", version = "0.1.0")
        )
        try {
            val transport = StreamableHttpClientTransport(
                client = http,
                url = config.mcpUrl,
                requestBuilder = {
                    if (config.mcpToken.isNotBlank()) {
                        headers { append(HttpHeaders.Authorization, "Bearer ${config.mcpToken}") }
                    }
                }
            )
            client.connect(transport)
            return block(client)
        } finally {
            runCatching { client.close() }
            http.close()
        }
    }
}

private fun JsonElement.toNativeValue(): Any? = when (this) {
    is JsonObject -> entries.associate { (key, value) -> key to value.toNativeValue() }
    is JsonArray -> map { it.toNativeValue() }
    JsonNull -> null
    is JsonPrimitive -> when {
        isString -> content
        content == "true" -> true
        content == "false" -> false
        content.toLongOrNull() != null -> content.toLong()
        content.toDoubleOrNull() != null -> content.toDouble()
        else -> content
    }
}

private fun String.constantTimeEquals(other: String): Boolean =
    java.security.MessageDigest.isEqual(toByteArray(Charsets.UTF_8), other.toByteArray(Charsets.UTF_8))

private fun Application.mcpRoutes(config: Config, gateway: McpGateway) {
    routing {
        get("/health") {
            call.respondText(
                buildJsonObject {
                    put("ok", true)
                    put("mcpConfigured", config.mcpUrl.isNotBlank())
                }.toString(),
                ContentType.Application.Json
            )
        }
        route("/v1") {
            get("/tools") {
                if (!call.authorized(config)) return@get
                try {
                    call.respondText(gateway.listTools().toString(), ContentType.Application.Json)
                } catch (error: Exception) {
                    call.respondText(
                        buildJsonObject { put("error", error.message ?: "MCP connection failed") }.toString(),
                        ContentType.Application.Json,
                        HttpStatusCode.BadGateway
                    )
                }
            }
            post("/tools/{name}/call") {
                if (!call.authorized(config)) return@post
                val name = call.parameters["name"].orEmpty()
                try {
                    val args = json.parseToJsonElement(call.receiveText()) as? JsonObject
                        ?: throw IllegalArgumentException("Tool arguments must be a JSON object.")
                    val approval = call.request.headers["X-Wecandoit-Approval"]
                    val result = gateway.callTool(name, args, approval)
                    call.respondText(result.toString(), ContentType.Application.Json)
                } catch (error: SecurityException) {
                    call.respondText(
                        buildJsonObject { put("error", error.message ?: "Forbidden") }.toString(),
                        ContentType.Application.Json,
                        HttpStatusCode.Forbidden
                    )
                } catch (error: Exception) {
                    call.respondText(
                        buildJsonObject { put("error", error.message ?: "MCP tool call failed") }.toString(),
                        ContentType.Application.Json,
                        HttpStatusCode.BadGateway
                    )
                }
            }
        }
    }
}

private suspend fun ApplicationCall.authorized(config: Config): Boolean {
    val supplied = request.headers[HttpHeaders.Authorization].orEmpty()
    val expected = "Bearer ${config.apiToken}"
    if (supplied.constantTimeEquals(expected)) return true
    respondText(
        """{"error":"unauthorized"}""",
        ContentType.Application.Json,
        HttpStatusCode.Unauthorized
    )
    return false
}

fun main() {
    val config = Config.fromEnvironment(System.getenv())
    val gateway = McpGateway(config)
    embeddedServer(Netty, host = "0.0.0.0", port = config.port) {
        mcpRoutes(config, gateway)
    }.start(wait = true)
}
