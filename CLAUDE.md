# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is an Android MCP (Model Context Protocol) server application that exposes device information via an SSE-based HTTP server. It combines a Jetpack Compose UI with a Ktor-based MCP server.

## Build Commands

```bash
# Build the project
./gradlew build

# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease

# Run tests
./gradlew test

# Run instrumented tests (requires connected device/emulator)
./gradlew connectedAndroidTest

# Clean build artifacts
./gradlew clean

# Install debug build on connected device
./gradlew installDebug
```

## Architecture

### Application Structure

- **MainApp** (`app/src/main/java/com/ei/mcp/MainApp.kt`): Application class that starts the MCP server on port 10086 in a background coroutine when the app launches.

- **MainActivity** (`app/src/main/java/com/ei/mcp/server/MainActivity.kt`): Single-activity Compose UI displaying the server status and connection URL.

- **McpServer** (`app/src/main/java/com/ei/mcp/server/McpServer.kt`): Core server implementation using Ktor CIO engine with SSE transport.

### MCP Server Details

The server runs on `0.0.0.0:10086` with two endpoints:
- `GET /sse` - SSE endpoint for MCP clients to establish a session
- `POST /message?sessionId={id}` - Message endpoint for client requests

CORS is enabled for all hosts to allow cross-origin requests.

### Available MCP Tools

The server exposes one tool:
- `get_installed_apps` - Returns a JSON list of installed user apps (excludes system apps), including package name, app name, version name, and version code.

### Key Dependencies

- **MCP Kotlin SDK** (`io.modelcontextprotocol:kotlin-sdk-server:0.9.0`): MCP protocol implementation
- **Ktor** (`3.4.1`): HTTP server with CIO engine, CORS, and SSE support
- **Jetpack Compose** (`2026.02.01 BOM`): UI toolkit
- **Kotlin** (`2.3.10`)

### Required Permissions

- `QUERY_ALL_PACKAGES` - Required to list installed applications
- `INTERNET` - Required for the HTTP server

## Development Notes

- The server starts automatically when the app launches and runs on a background IO dispatcher
- The UI displays `http://localhost:10086/sse` as the connection URL for MCP clients
- Server sessions are stored in a `ConcurrentMap` and cleaned up on disconnect
- The app targets SDK 36 (Android 16) with a minimum SDK of 24 (Android 7.0)
