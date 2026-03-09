package com.ei.mcp.agent.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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