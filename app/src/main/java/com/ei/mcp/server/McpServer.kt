package com.ei.mcp.server

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.response.respond
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.sse.SSE
import io.ktor.server.sse.sse
import io.ktor.util.collections.ConcurrentMap
import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions
import io.modelcontextprotocol.kotlin.sdk.server.ServerSession
import io.modelcontextprotocol.kotlin.sdk.server.SseServerTransport
import io.modelcontextprotocol.kotlin.sdk.server.mcp
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ServerCapabilities
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import kotlinx.coroutines.awaitCancellation
import org.json.JSONArray
import org.json.JSONObject

/**
 * 配置 MCP 服务器
 */
fun configureServer(context: Context): Server {
    val server = Server(
        Implementation(
            name = "Android MCP Server",
            version = "1.0.0",
        ),
        ServerOptions(
            capabilities = ServerCapabilities(
                tools = ServerCapabilities.Tools(listChanged = true),
            ),
        ),
    )

    // 添加获取已安装应用的工具
    server.addTool(
        name = "get_installed_apps",
        description = "获取设备上安装的应用程序列表（不包含系统应用）",
    ) { _ ->
        val apps = getInstalledApps(context)
        CallToolResult(
            content = listOf(TextContent(apps)),
        )
    }

    return server
}

/**
 * 获取已安装的用户应用列表（排除系统应用）
 */
private fun getInstalledApps(context: Context): String {
    val pm = context.packageManager
    val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)

    val userApps = packages.filter { appInfo ->
        // 过滤系统应用
        // ApplicationInfo.FLAG_SYSTEM 表示系统应用
        // 但有些预装应用可以通过 FLAG_UPDATED_SYSTEM_APP 标记为用户应用
        val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdatedSystemApp = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

        // 返回非系统应用，或者是更新后的系统应用
        !isSystemApp || isUpdatedSystemApp
    }.map { appInfo ->
        JSONObject().apply {
            put("packageName", appInfo.packageName)
            put("appName", pm.getApplicationLabel(appInfo).toString())
            put("versionName", try {
                pm.getPackageInfo(appInfo.packageName, 0).versionName ?: "Unknown"
            } catch (e: Exception) {
                "Unknown"
            })
            put("versionCode", try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pm.getPackageInfo(appInfo.packageName, 0).longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(appInfo.packageName, 0).versionCode.toLong()
                }
            } catch (e: Exception) {
                0L
            })
        }
    }

    val result = JSONObject().apply {
        put("count", userApps.size)
        put("apps", JSONArray(userApps))
    }

    return result.toString()
}

/**
 * 运行 SSE MCP 服务器
 */
fun runSseMcpServer(context: Context, port: Int): EmbeddedServer<*, *> {
    val serverSessions = ConcurrentMap<String, ServerSession>()

    val server = configureServer(context)

    return embeddedServer(CIO, host = "0.0.0.0", port = port) {
        installCors()
        install(SSE)
        routing {
            sse("/sse") {
                val transport = SseServerTransport("/message", this)
                val serverSession = server.createSession(transport)
                serverSessions[transport.sessionId] = serverSession

                serverSession.onClose {
                    serverSessions.remove(transport.sessionId)
                }
                awaitCancellation()
            }
            post("/message") {
                val sessionId: String? = call.request.queryParameters["sessionId"]
                if (sessionId == null) {
                    call.respond(HttpStatusCode.BadRequest, "Missing sessionId parameter")
                    return@post
                }

                val transport = serverSessions[sessionId]?.transport as? SseServerTransport
                if (transport == null) {
                    call.respond(HttpStatusCode.NotFound, "Session not found")
                    return@post
                }

                transport.handlePostMessage(call)
            }
        }
    }.start(wait = false)
}

/**
 * 使用 Ktor 插件运行 SSE MCP 服务器
 */
fun runSseMcpServerWithPlugin(context: Context, port: Int): EmbeddedServer<*, *> {
    val server = embeddedServer(CIO, host = "0.0.0.0", port = port) {
        installCors()
        mcp {
            return@mcp configureServer(context)
        }
    }.start(wait = false)
    return server
}

private fun Application.installCors() {
    install(CORS) {
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Delete)
        allowNonSimpleContentTypes = true
        anyHost()
    }
}