package com.ei.mcp.agent.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ei.mcp.agent.AgentLoop
import com.ei.mcp.agent.ClaudeClient
import com.ei.mcp.agent.LocalMcpClient
import com.ei.mcp.agent.models.AgentState
import com.ei.mcp.agent.models.AgentStep
import com.ei.mcp.agent.models.ChatMessage
import com.ei.mcp.agent.models.ChatRole
import com.ei.mcp.agent.models.ToolCallInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "AgentViewModel"

/**
 * Agent ViewModel
 *
 * 管理 Agent 状态和聊天消息
 */
class AgentViewModel(
    private val apiKey: String
) : ViewModel() {

    private val _state = MutableStateFlow(AgentState.IDLE)
    val state: StateFlow<AgentState> = _state.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private lateinit var claudeClient: ClaudeClient
    private var mcpClient: LocalMcpClient? = null
    private var agentLoop: AgentLoop? = null

    /**
     * 初始化 Agent
     */
    fun initialize(context: android.content.Context) {
        Log.d(TAG, "initialize: starting")
        viewModelScope.launch {
            try {
                Log.d(TAG, "initialize: creating ClaudeClient")
                claudeClient = ClaudeClient(apiKey)

                // 尝试连接 MCP Server
                Log.d(TAG, "initialize: connecting to MCP server")
                try {
                    mcpClient = LocalMcpClient(context)
                    mcpClient?.connect()?.getOrThrow()
                    Log.d(TAG, "initialize: MCP connected successfully")
                } catch (e: Exception) {
                    Log.w(TAG, "initialize: MCP connection failed: ${e.message}")
                    mcpClient = null
                }

                // 始终允许聊天，即使 MCP 不可用
                _isConnected.value = true

                agentLoop = AgentLoop(claudeClient, mcpClient)

                // 添加欢迎消息
                val welcomeMsg = if (mcpClient?.isConnected() == true) {
                    "你好！我是 Android 助手。你可以问我关于设备上安装的应用的问题。"
                } else {
                    "你好！我是 Android 助手。我可以和你聊天。（MCP 工具暂时不可用）"
                }

                _messages.update { msgs ->
                    msgs + ChatMessage(role = ChatRole.SYSTEM, content = welcomeMsg)
                }

                Log.d(TAG, "initialize: completed")
            } catch (e: Exception) {
                Log.e(TAG, "initialize: failed", e)
                _error.value = "初始化失败: ${e.message}"
                _isConnected.value = false
            }
        }
    }

    /**
     * 发送消息
     */
    fun sendMessage(text: String) {
        if (text.isBlank()) return
        if (_state.value == AgentState.THINKING || _state.value == AgentState.EXECUTING) return

        val loop = agentLoop ?: run {
            _error.value = "Agent 未初始化"
            return
        }

        // 添加用户消息
        _messages.update { msgs ->
            msgs + ChatMessage(role = ChatRole.USER, content = text)
        }

        viewModelScope.launch {
            _state.value = AgentState.THINKING
            _error.value = null

            // 用于累积 Assistant 的响应
            val assistantMessageId = java.util.UUID.randomUUID().toString()
            var currentToolCalls = mutableListOf<ToolCallInfo>()
            var accumulatedText = StringBuilder()

            loop.execute(text).collect { step ->
                when (step) {
                    is AgentStep.Response -> {
                        if (step.isThinking) {
                            // 显示思考状态
                            _messages.update { msgs ->
                                msgs.map { msg ->
                                    if (msg.id == assistantMessageId) {
                                        msg.copy(content = "思考中...")
                                    } else msg
                                }.let { if (msgs.none { it.id == assistantMessageId }) it + ChatMessage(
                                    id = assistantMessageId,
                                    role = ChatRole.ASSISTANT,
                                    content = "思考中..."
                                ) else it }
                            }
                        } else {
                            // 累积文本
                            if (accumulatedText.isNotEmpty()) {
                                accumulatedText.append("\n")
                            }
                            accumulatedText.append(step.text)

                            _messages.update { msgs ->
                                msgs.map { msg ->
                                    if (msg.id == assistantMessageId) {
                                        msg.copy(
                                            content = accumulatedText.toString(),
                                            toolCalls = currentToolCalls.toList()
                                        )
                                    } else msg
                                }
                            }
                        }
                    }

                    is AgentStep.ToolExecution -> {
                        _state.value = AgentState.EXECUTING

                        // 添加或更新工具调用状态
                        val toolCall = ToolCallInfo(
                            id = java.util.UUID.randomUUID().toString(),
                            name = step.toolName,
                            arguments = "",
                            isExecuting = true
                        )

                        val existingIndex = currentToolCalls.indexOfFirst { it.name == step.toolName }
                        if (existingIndex >= 0) {
                            currentToolCalls[existingIndex] = toolCall
                        } else {
                            currentToolCalls.add(toolCall)
                        }

                        _messages.update { msgs ->
                            msgs.map { msg ->
                                if (msg.id == assistantMessageId) {
                                    msg.copy(toolCalls = currentToolCalls.toList())
                                } else msg
                            }
                        }
                    }

                    is AgentStep.ToolResult -> {
                        // 更新工具调用结果
                        val existingIndex = currentToolCalls.indexOfFirst { it.name == step.toolName }
                        if (existingIndex >= 0) {
                            currentToolCalls[existingIndex] = currentToolCalls[existingIndex].copy(
                                result = step.result,
                                isExecuting = false
                            )
                        }

                        _messages.update { msgs ->
                            msgs.map { msg ->
                                if (msg.id == assistantMessageId) {
                                    msg.copy(toolCalls = currentToolCalls.toList())
                                } else msg
                            }
                        }

                        _state.value = AgentState.THINKING
                    }

                    is AgentStep.Complete -> {
                        _state.value = AgentState.IDLE

                        // 如果没有任何响应，显示完成消息
                        if (accumulatedText.isEmpty() && currentToolCalls.isEmpty()) {
                            _messages.update { msgs ->
                                msgs.map { msg ->
                                    if (msg.id == assistantMessageId) {
                                        msg.copy(content = "任务完成！")
                                    } else msg
                                }
                            }
                        }
                    }

                    is AgentStep.Error -> {
                        _state.value = AgentState.ERROR
                        _error.value = step.message

                        _messages.update { msgs ->
                            msgs.map { msg ->
                                if (msg.id == assistantMessageId) {
                                    msg.copy(
                                        content = "错误: ${step.message}",
                                        isError = true
                                    )
                                } else msg
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * 清空对话
     */
    fun clearConversation() {
        agentLoop?.clearHistory()
        _messages.value = emptyList()
        _state.value = AgentState.IDLE
        _error.value = null
    }

    /**
     * 重试
     */
    fun retry() {
        _state.value = AgentState.IDLE
        _error.value = null
    }

    override fun onCleared() {
        super.onCleared()
        if (::claudeClient.isInitialized) {
            claudeClient.close()
        }
        // MCP client 使用 runBlocking 清理（最后手段）
        try {
            mcpClient?.let {
                kotlinx.coroutines.runBlocking { it.disconnect() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to disconnect MCP client", e)
        }
    }
}