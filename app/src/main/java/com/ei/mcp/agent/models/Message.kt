package com.ei.mcp.agent.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 消息类型密封类
 */
@Serializable
sealed class Message {
    @Serializable
    @SerialName("user")
    data class User(
        val role: String = "user",
        val content: List<Content>
    ) : Message() {
        @Serializable
        data class Content(
            val type: String = "text",
            val text: String
        )

        constructor(text: String) : this(content = listOf(Content(text = text)))
    }

    @Serializable
    @SerialName("assistant")
    data class Assistant(
        val role: String = "assistant",
        val content: List<AssistantContent>
    ) : Message()

    @Serializable
    @SerialName("tool_result")
    data class ToolResult(
        val role: String = "user",
        val content: List<ToolResultContent>
    ) : Message() {
        @Serializable
        data class ToolResultContent(
            val type: String = "tool_result",
            @SerialName("tool_use_id")
            val toolUseId: String,
            val content: String
        )
    }
}

/**
 * Assistant 消息内容
 */
@Serializable
data class AssistantContent(
    val type: String,
    val text: String? = null,
    val id: String? = null,
    val name: String? = null,
    val input: Map<String, kotlinx.serialization.json.JsonElement>? = null
)

/**
 * 工具定义
 */
@Serializable
data class Tool(
    val name: String,
    val description: String,
    @SerialName("input_schema")
    val inputSchema: InputSchema
)

@Serializable
data class InputSchema(
    val type: String = "object",
    val properties: Map<String, Property> = emptyMap(),
    val required: List<String> = emptyList()
)

@Serializable
data class Property(
    val type: String,
    val description: String? = null
)