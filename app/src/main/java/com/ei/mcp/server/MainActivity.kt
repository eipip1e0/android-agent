package com.ei.mcp.server

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.ei.mcp.server.ui.theme.McpServerTheme
import io.ktor.server.engine.EmbeddedServer

class MainActivity : ComponentActivity() {
    private var mcpServer: EmbeddedServer<*, *>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 启动 MCP 服务器
        val port = 8080
        mcpServer = runSseMcpServerWithPlugin(this, port)

        enableEdgeToEdge()
        setContent {
            McpServerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                        ServerStatus(
                            port = port,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mcpServer?.stop(1000, 2000)
    }
}

@Composable
fun ServerStatus(port: Int, modifier: Modifier = Modifier) {
    Text(
        text = "MCP Server running on port $port\n\nURL: http://localhost:$port/sse",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun ServerStatusPreview() {
    McpServerTheme {
        ServerStatus(port = 8080)
    }
}