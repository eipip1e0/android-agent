package com.ei.mcp.server

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ei.mcp.MCP_SERVER_PORT
import com.ei.mcp.agent.ui.AgentActivity
import com.ei.mcp.server.ui.theme.McpServerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            McpServerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                        ServerStatus(
                            port = MCP_SERVER_PORT,
                            onOpenAgent = {
                                val intent = Intent(this, AgentActivity::class.java)
                                intent.putExtra("api_key", "")
                                startActivity(intent)
                            },
                            onOpenTicTacToe = {
                                val intent = Intent(this, WebViewActivity::class.java)
                                startActivity(intent)
                            },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ServerStatus(
    port: Int,
    onOpenAgent: () -> Unit = {},
    onOpenTicTacToe: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "MCP Server running on port $port\n\nURL: http://localhost:$port/sse",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onOpenAgent) {
            Text("Open Agent")
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onOpenTicTacToe) {
            Text("井字棋")
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ServerStatusPreview() {
    McpServerTheme {
        ServerStatus(port = 8080)
    }
}