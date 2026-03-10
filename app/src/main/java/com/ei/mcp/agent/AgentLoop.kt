package com.ei.mcp.agent

import com.ei.mcp.agent.models.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json

/**
 * Agent 循环引擎
 *
 * 核心理念：Agent 的本质是模型本身，代码只是运行循环
 */
class AgentLoop(
    private val claudeClient: ClaudeClient,
    private val mcpClient: LocalMcpClient?,
    private val systemPrompt: String = DEFAULT_SYSTEM_PROMPT
) {
    private val conversationHistory = mutableListOf<MessageData>()

    /**
     * 执行用户消息
     */
    fun execute(userMessage: String): Flow<AgentStep> = flow {
        // 添加用户消息到历史
        conversationHistory.add(MessageData("user", userMessage))

        // 最大迭代次数
        var iterations = 0
        val maxIterations = 20

        while (iterations < maxIterations) {
            iterations++

            // 1. 调用 API
            emit(AgentStep.Response("思考中...", isThinking = true))

            val tools = mcpClient?.getToolsForClaude() ?: emptyList()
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
            conversationHistory.add(MessageData("assistant", textContent))

            // 4. 检查是否需要执行工具
            if (!claudeResponse.needsToolUse()) {
                emit(AgentStep.Complete)
                return@flow
            }

            // 5. 执行工具调用
            val toolCalls = claudeResponse.getToolCalls()
            val toolResultsText = StringBuilder()

            val client = mcpClient
            if (client == null) {
                for (toolCall in toolCalls) {
                    emit(AgentStep.ToolResult(toolCall.name, "Error: MCP 工具不可用"))
                    toolResultsText.append("Error: MCP 工具不可用\n")
                }
            } else {
                for (toolCall in toolCalls) {
                    emit(AgentStep.ToolExecution(toolCall.name, "执行中..."))

                    val result = client.executeTool(toolCall.name, toolCall.input)

                    if (result.isSuccess) {
                        val resultText = result.getOrThrow()
                        emit(AgentStep.ToolResult(toolCall.name, resultText))
                        toolResultsText.append("$resultText\n")
                    } else {
                        val errorMessage = result.exceptionOrNull()?.message ?: "Tool execution failed"
                        emit(AgentStep.ToolResult(toolCall.name, "Error: $errorMessage"))
                        toolResultsText.append("Error: $errorMessage\n")
                    }
                }
            }

            // 6. 添加工具结果到历史
            if (toolResultsText.isNotEmpty()) {
                conversationHistory.add(MessageData("user", "工具执行结果:\n$toolResultsText"))
            }
        }

        if (iterations >= maxIterations) {
            emit(AgentStep.Error("达到最大迭代次数"))
        }
    }.flowOn(Dispatchers.IO)

    /**
     * 清空对话历史
     */
    fun clearHistory() {
        conversationHistory.clear()
    }

    companion object {
        const val DEFAULT_SYSTEM_PROMPT = """你是一个有用的 Android 助手。

你可以使用以下工具来帮助用户:
- get_installed_apps: 获取设备上安装的应用列表
- write_file: 将内容写入到设备的文件中（用于创建 HTML 文件等）
- open_webview: 打开 WebView 加载 HTML 页面或 URL

## 重要提示：
- 当用户想要创建网页游戏时，使用 write_file 工具生成 HTML 文件，然后使用 open_webview 工具打开
- write_file 的 filename 参数使用相对路径如 "game.html"，文件会保存到应用的内部存储
- open_webview 的 url 参数可以使用 file:///android_asset/xxx.html 或 http/https URL，也可以使用 write_file 创建的文件的绝对路径

请根据用户的需求，选择合适的工具来完成任务。
在返回结果时，请用清晰、友好的方式展示信息。"""
    }
}