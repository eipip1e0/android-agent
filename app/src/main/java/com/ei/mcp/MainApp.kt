package com.ei.mcp

import android.app.Application
import com.ei.mcp.server.runSseMcpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

const val MCP_SERVER_PORT = 10086

class MainApp : Application() {
    private val mAsyncScope = CoroutineScope(Dispatchers.IO)
    override fun onCreate() {
        super.onCreate()

        mAsyncScope.launch {
            runSseMcpServer(this@MainApp, MCP_SERVER_PORT)
        }
    }
}