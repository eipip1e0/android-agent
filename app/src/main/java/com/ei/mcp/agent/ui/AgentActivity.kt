package com.ei.mcp.agent.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ei.mcp.server.ui.theme.McpServerTheme

/**
 * Agent Activity
 *
 * 提供 Agent 聊天界面
 */
class AgentActivity : ComponentActivity() {

    private val apiKey: String by lazy {
        // 从 BuildConfig 或 intent extra 获取 API Key
        // 开发时可以使用 intent extra: intent.getStringExtra("api_key") ?: ""
        intent.getStringExtra("api_key") ?: "sk-sp-b92f9523a4bf4ef8bac33751c39bc97e"
    }

    private val viewModel: AgentViewModel by viewModels {
        AgentViewModelFactory(apiKey)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 初始化 ViewModel
        viewModel.initialize(applicationContext)

        setContent {
            McpServerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ChatScreen(
                        messages = viewModel.messages.value,
                        state = viewModel.state.value,
                        isConnected = viewModel.isConnected.value,
                        error = viewModel.error.value,
                        onSendMessage = { viewModel.sendMessage(it) },
                        onClearConversation = { viewModel.clearConversation() },
                        onRetry = { viewModel.retry() }
                    )
                }
            }
        }
    }
}

/**
 * Agent ViewModel Factory
 */
class AgentViewModelFactory(
    private val apiKey: String
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AgentViewModel::class.java)) {
            return AgentViewModel(apiKey) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}