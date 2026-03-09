package com.ei.mcp.agent

import com.ei.mcp.agent.models.ClaudeRequest
import com.ei.mcp.agent.models.ClaudeResponse
import com.ei.mcp.agent.models.Message
import com.ei.mcp.agent.models.Tool
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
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

/**
 * Claude API 客户端
 */
class ClaudeClient(
    private val apiKey: String,
    private val model: String = "claude-sonnet-4-6-20250514"
) {
    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
                isLenient = true
            })
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    /**
     * 发送消息到 Claude API
     */
    suspend fun chat(
        messages: List<Message>,
        tools: List<Tool>? = null,
        systemPrompt: String? = null
    ): Result<ClaudeResponse> = runCatching {
        val request = ClaudeRequest(
            model = model,
            messages = messages,
            tools = tools,
            system = systemPrompt
        )

        val response: HttpResponse = client.post("https://coding.dashscope.aliyuncs.com/apps/anthropic") {
            header("x-api-key", apiKey)
            header("anthropic-version", "2023-06-01")
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(request))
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
 * Claude API 异常
 */
class ClaudeApiException(message: String, cause: Throwable? = null) : Exception(message, cause)