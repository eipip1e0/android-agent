package com.ei.mcp.agent

import com.ei.mcp.agent.models.ClaudeResponse
import com.ei.mcp.agent.models.Tool
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Claude API 客户端
 */
class ClaudeClient(
    private val apiKey: String,
    private val model: String = "glm-5"
) {
    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
                isLenient = true
            })
        }
        engine {
            requestTimeout = 120_000 // 2 minutes
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        prettyPrint = true
    }

    /**
     * 发送消息到 Claude API
     */
    suspend fun chat(
        messages: List<MessageData>,
        tools: List<Tool>? = null,
        systemPrompt: String? = null
    ): Result<ClaudeResponse> = runCatching {
        // 直接构造 JSON 请求体
        val requestBody = buildJsonObject {
            put("model", model)
            put("max_tokens", 4096)

            // 添加 system prompt
            if (systemPrompt != null) {
                put("system", systemPrompt)
            }

            // 构造 messages 数组
            put("messages", buildJsonArray {
                messages.forEach { msg ->
                    add(buildJsonObject {
                        put("role", msg.role)
                        put("content", msg.content)
                    })
                }
            })

            // 添加 tools
            if (tools != null && tools.isNotEmpty()) {
                put("tools", buildJsonArray {
                    tools.forEach { tool ->
                        add(buildJsonObject {
                            put("name", tool.name)
                            put("description", tool.description)
                            put("input_schema", buildJsonObject {
                                put("type", tool.inputSchema.type)
                                if (tool.inputSchema.properties.isNotEmpty()) {
                                    put("properties", buildJsonObject {
                                        tool.inputSchema.properties.forEach { (key, prop) ->
                                            put(key, buildJsonObject {
                                                put("type", prop.type)
                                                if (prop.description != null) {
                                                    put("description", prop.description)
                                                }
                                            })
                                        }
                                    })
                                }
                            })
                        })
                    }
                })
            }
        }

        val response: HttpResponse = client.post("https://coding.dashscope.aliyuncs.com/apps/anthropic/v1/messages") {
            header("x-api-key", apiKey)
            header("anthropic-version", "2023-06-01")
            contentType(ContentType.Application.Json)
            setBody(requestBody.toString())
            timeout {
                requestTimeoutMillis = 120_000
                connectTimeoutMillis = 30_000
                socketTimeoutMillis = 120_000
            }
        }

        if (response.status.isSuccess()) {
            json.decodeFromString<ClaudeResponse>(response.bodyAsText())
        } else {
            val errorBody = response.bodyAsText()
            throw ClaudeApiException("API request failed: ${response.status} - $errorBody")
        }
    }

    /**
     * 关闭客户端
     */
    fun close() {
        client.close()
    }
}

/**
 * 消息数据
 */
data class MessageData(
    val role: String,
    val content: String
)

/**
 * Claude API 异常
 */
class ClaudeApiException(message: String, cause: Throwable? = null) : Exception(message, cause)