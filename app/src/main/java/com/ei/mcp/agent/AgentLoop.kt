package com.ei.mcp.agent

import com.ei.mcp.agent.models.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Agent 循环引擎
 *
 * 核心理念：Agent 的本质是模型本身，代码只是运行循环
 */
class AgentLoop(
    private val claudeClient: ClaudeClient,
    private val mcpClient: LocalMcpClient,
    private val systemPrompt: String = DEFAULT_SYSTEM_PROMPT
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val conversationHistory = mutableListOf<Message>()

    /**
     * 执行用户消息
     *
     * @param userMessage 用户输入的消息
     * @return 返回 Agent 执行步骤的 Flow
     */
    fun execute(userMessage: String): Flow<AgentStep> = flow {
        // 添加用户消息到历史
        conversationHistory.add(Message.User(userMessage))

        // 最大迭代次数，防止无限循环
        var iterations = 0
        val maxIterations = 20

        while (iterations < maxIterations) {
            iterations++

            // 1. 调用 Claude API
            emit(AgentStep.Response("思考中...", isThinking = true))

            val tools = mcpClient.getToolsForClaude()
            val response = claudeClient.chat(
                messages = conversationHistory.toList(),
                tools = tools.ifEmpty { null },
                systemPrompt = systemPrompt
            )

            if (response.isFailure) {
                emit(AgentStep.Error(response.exceptionOrNull()?.message ?: "Unknown error"))
                return@flow
            }

            val claudeResponse = response.getOrThrow()

            // 2. 获取文本响应
            val textContent = claudeResponse.getTextContent()
            if (textContent.isNotEmpty()) {
                emit(AgentStep.Response(textContent))
            }

            // 3. 添加 Assistant 消息到历史
            conversationHistory.add(createAssistantMessage(claudeResponse))

            // 4. 检查是否需要执行工具
            if (!claudeResponse.needsToolUse()) {
                emit(AgentStep.Complete)
                return@flow
            }

            // 5. 执行工具调用
            val toolCalls = claudeResponse.getToolCalls()
            val toolResults = mutableListOf<Message.ToolResult.ToolResultContent>()

            for (toolCall in toolCalls) {
                emit(AgentStep.ToolExecution(toolCall.name, "执行中..."))

                val result = mcpClient.executeTool(toolCall.name, toolCall.input)

                if (result.isSuccess) {
                    val resultText = result.getOrThrow()
                    emit(AgentStep.ToolResult(toolCall.name, resultText))
                    toolResults.add(
                        Message.ToolResult.ToolResultContent(
                            toolUseId = toolCall.id,
                            content = resultText
                        )
                    )
                } else {
                    val errorMessage = result.exceptionOrNull()?.message ?: "Tool execution failed"
                    emit(AgentStep.ToolResult(toolCall.name, "Error: $errorMessage"))
                    toolResults.add(
                        Message.ToolResult.ToolResultContent(
                            toolUseId = toolCall.id,
                            content = "Error: $errorMessage"
                        )
                    )
                }
            }

            // 6. 添加工具结果到历史
            if (toolResults.isNotEmpty()) {
                conversationHistory.add(Message.ToolResult(content = toolResults))
            }
        }

        // 达到最大迭代次数
        if (iterations >= maxIterations) {
            emit(AgentStep.Error("达到最大迭代次数，请简化请求或稍后重试"))
        }
    }.flowOn(Dispatchers.IO)

    /**
     * 清空对话历史
     */
    fun clearHistory() {
        conversationHistory.clear()
    }

    /**
     * 获取对话历史
     */
    fun getHistory(): List<Message> = conversationHistory.toList()

    /**
     * 创建 Assistant 消息
     */
    private fun createAssistantMessage(response: ClaudeResponse): Message.Assistant {
        val contents = response.content.map { content ->
            AssistantContent(
                type = content.type,
                text = content.text,
                id = content.id,
                name = content.name,
                input = content.input
            )
        }
        return Message.Assistant(content = contents)
    }

    companion object {
        const val DEFAULT_SYSTEM_PROMPT = """你是一个有用的 Android 助手。

你可以使用以下工具来帮助用户:
- get_installed_apps: 获取设备上安装的应用列表

请根据用户的需求，选择合适的工具来完成任务。
在返回结果时，请用清晰、友好的方式展示信息。"""
    }
}