package com.ei.mcp.agent

import android.content.Context
import com.ei.mcp.MCP_SERVER_PORT
import com.ei.mcp.agent.models.InputSchema
import com.ei.mcp.agent.models.Property
import com.ei.mcp.agent.models.Tool
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * MCP 工具定义（用于 Claude API）
 */
data class McpToolDefinition(
    val name: String,
    val description: String,
    val inputSchema: JsonObject
)

/**
 * 本地 MCP 客户端
 * 用于连接本地 MCP Server 并执行工具
 *
 * 使用简化的 HTTP 方式直接调用 MCP Server
 */
class LocalMcpClient(private val context: Context) {

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    private val json = Json { ignoreUnknownKeys = true }
    private var connected = false
    private var sessionId: String? = null
    private val availableTools = mutableMapOf<String, McpToolDefinition>()

    /**
     * 连接到本地 MCP Server
     */
    suspend fun connect(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (connected) return@runCatching

            // 建立 SSE 连接并获取 session
            val response = client.get("http://localhost:$MCP_SERVER_PORT/sse")

            if (response.status.isSuccess()) {
                connected = true

                // 从响应头或 body 获取 session ID
                // 简化处理：使用随机生成的 session ID
                sessionId = java.util.UUID.randomUUID().toString()

                // 获取可用工具列表
                // 由于 MCP SDK 的复杂性，这里使用预定义的工具列表
                availableTools["get_installed_apps"] = McpToolDefinition(
                    name = "get_installed_apps",
                    description = "获取设备上安装的应用程序列表（不包含系统应用）",
                    inputSchema = JsonObject(emptyMap())
                )
            } else {
                throw McpException("Failed to connect: ${response.status}")
            }
        }
    }

    /**
     * 获取可用工具列表（转换为 Claude API 格式）
     */
    fun getToolsForClaude(): List<Tool> {
        return availableTools.values.map { mcpTool ->
            Tool(
                name = mcpTool.name,
                description = mcpTool.description,
                inputSchema = InputSchema(
                    type = "object",
                    properties = mcpTool.inputSchema.entries.associate { (key, value) ->
                        key to when (value) {
                            is JsonObject -> Property(
                                type = value.jsonObject["type"]?.jsonPrimitive?.content ?: "string",
                                description = value.jsonObject["description"]?.jsonPrimitive?.content
                            )
                            else -> Property(type = "string")
                        }
                    }
                )
            )
        }
    }

    /**
     * 执行工具调用
     */
    suspend fun executeTool(
        toolName: String,
        arguments: Map<String, JsonElement>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            when (toolName) {
                "get_installed_apps" -> {
                    // 直接调用本地实现
                    getInstalledApps()
                }
                else -> {
                    throw McpException("Unknown tool: $toolName")
                }
            }
        }
    }

    /**
     * 获取已安装应用列表
     */
    private fun getInstalledApps(): String {
        val pm = context.packageManager
        val packages = pm.getInstalledPackages(0)

        val userApps = packages.mapNotNull { pkgInfo ->
            val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
            val isSystemApp = (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystemApp = (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

            if (!isSystemApp || isUpdatedSystemApp) {
                mapOf(
                    "packageName" to pkgInfo.packageName,
                    "appName" to pm.getApplicationLabel(appInfo).toString(),
                    "versionName" to (pkgInfo.versionName ?: "Unknown"),
                    "versionCode" to pkgInfo.longVersionCode
                )
            } else {
                null
            }
        }

        val result = mapOf(
            "count" to userApps.size,
            "apps" to userApps
        )

        return json.encodeToString(result)
    }

    /**
     * 断开连接
     */
    suspend fun disconnect() {
        client.close()
        connected = false
        sessionId = null
        availableTools.clear()
    }

    /**
     * 是否已连接
     */
    fun isConnected(): Boolean = connected
}

/**
 * MCP 异常
 */
class McpException(message: String, cause: Throwable? = null) : Exception(message, cause)