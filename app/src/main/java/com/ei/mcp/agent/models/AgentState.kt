package com.ei.mcp.agent.models

/**
 * Agent 状态
 */
enum class AgentState {
    IDLE,       // 空闲状态，等待用户输入
    THINKING,   // 正在调用 Claude API
    EXECUTING,  // 正在执行工具
    ERROR       // 发生错误
}

/**
 * Agent 执行步骤
 */
sealed class AgentStep {
    /**
     * 收到 Claude 响应
     */
    data class Response(val text: String, val isThinking: Boolean = false) : AgentStep()

    /**
     * 工具执行中
     */
    data class ToolExecution(val toolName: String, val status: String) : AgentStep()

    /**
     * 工具执行完成
     */
    data class ToolResult(val toolName: String, val result: String) : AgentStep()

    /**
     * 执行完成
     */
    data object Complete : AgentStep()

    /**
     * 发生错误
     */
    data class Error(val message: String) : AgentStep()
}

/**
 * 聊天消息（用于 UI 显示）
 */
data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val role: ChatRole,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val toolCalls: List<ToolCallInfo> = emptyList(),
    val isError: Boolean = false
)

enum class ChatRole {
    USER, ASSISTANT, SYSTEM
}

/**
 * 工具调用信息（用于 UI 显示）
 */
data class ToolCallInfo(
    val id: String,
    val name: String,
    val arguments: String,
    val result: String? = null,
    val isExecuting: Boolean = false
)