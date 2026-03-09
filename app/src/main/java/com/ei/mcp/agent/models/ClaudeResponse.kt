package com.ei.mcp.agent.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Claude API 响应模型
 */
@Serializable
data class ClaudeResponse(
    val id: String,
    val model: String,
    val role: String = "assistant",
    @SerialName("stop_reason")
    val stopReason: String? = null,
    val content: List<ClaudeContent>,
    val usage: Usage? = null
)

@Serializable
data class ClaudeContent(
    val type: String,
    val text: String? = null,
    val id: String? = null,
    val name: String? = null,
    val input: Map<String, JsonElement>? = null
)

@Serializable
data class Usage(
    @SerialName("input_tokens")
    val inputTokens: Int,
    @SerialName("output_tokens")
    val outputTokens: Int
)

/**
 * Claude API 请求模型
 */
@Serializable
data class ClaudeRequest(
    val model: String,
    val messages: List<Message>,
    @SerialName("max_tokens")
    val maxTokens: Int = 4096,
    val tools: List<Tool>? = null,
    val system: String? = null
)

/**
 * Claude API 错误响应
 */
@Serializable
data class ClaudeError(
    val type: String,
    val error: ClaudeErrorDetail
)

@Serializable
data class ClaudeErrorDetail(
    val type: String,
    val message: String
)

/**
 * 判断响应是否需要工具调用
 */
fun ClaudeResponse.needsToolUse(): Boolean = stopReason == "tool_use"

/**
 * 获取响应中的文本内容
 */
fun ClaudeResponse.getTextContent(): String {
    return content
        .filter { it.type == "text" }
        .mapNotNull { it.text }
        .joinToString("\n")
}

/**
 * 获取响应中的工具调用
 */
fun ClaudeResponse.getToolCalls(): List<ToolCall> {
    return content
        .filter { it.type == "tool_use" }
        .map { ToolCall(
            id = it.id ?: "",
            name = it.name ?: "",
            input = it.input ?: emptyMap()
        ) }
}

/**
 * 工具调用
 */
data class ToolCall(
    val id: String,
    val name: String,
    val input: Map<String, JsonElement>
)