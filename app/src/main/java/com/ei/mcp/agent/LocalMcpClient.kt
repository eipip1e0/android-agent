package com.ei.mcp.agent

import android.content.Context
import android.content.pm.ApplicationInfo
import com.ei.mcp.agent.models.InputSchema
import com.ei.mcp.agent.models.Tool
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

/**
 * MCP 工具定义（用于 Claude API）
 */
data class McpToolDefinition(
    val name: String,
    val description: String,
    val inputSchema: Map<String, JsonElement> = emptyMap()
)

/**
 * 本地 MCP 客户端
 * 用于执行本地工具（直接调用，无需 HTTP）
 */
open class LocalMcpClient(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private var connected = true  // 始终连接，因为使用本地调用

    private val availableTools = mapOf(
        "get_installed_apps" to McpToolDefinition(
            name = "get_installed_apps",
            description = "获取设备上安装的应用程序列表（不包含系统应用）"
        )
    )

    /**
     * 连接到本地 MCP Server（简化为直接返回成功）
     */
    suspend fun connect(): Result<Unit> = Result.success(Unit)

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
                    properties = emptyMap()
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
    ): Result<String> = runCatching {
        when (toolName) {
            "get_installed_apps" -> getInstalledApps()
            else -> throw McpException("Unknown tool: $toolName")
        }
    }

    /**
     * 获取已安装应用列表
     */
    private fun getInstalledApps(): String {
        val pm = context.packageManager
        val packages = pm.getInstalledPackages(0)

        val userAppsArray = buildJsonArray {
            packages.forEach { pkgInfo ->
                val appInfo = pkgInfo.applicationInfo ?: return@forEach
                val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSystemApp = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

                if (!isSystemApp || isUpdatedSystemApp) {
                    add(buildJsonObject {
                        put("packageName", JsonPrimitive(pkgInfo.packageName))
                        put("appName", JsonPrimitive(pm.getApplicationLabel(appInfo).toString()))
                        put("versionName", JsonPrimitive(pkgInfo.versionName ?: "Unknown"))
                        put("versionCode", JsonPrimitive(pkgInfo.longVersionCode.toString()))
                    })
                }
            }
        }

        val result = buildJsonObject {
            put("count", JsonPrimitive(userAppsArray.size))
            put("apps", userAppsArray)
        }

        return result.toString()
    }

    /**
     * 断开连接
     */
    suspend fun disconnect() {
        // 无需操作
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