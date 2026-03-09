## Context

The Android MCP Server currently runs as a background service with a simple UI showing server status. It exposes one tool (`get_installed_apps`) via MCP protocol over SSE. The server uses Ktor with CIO engine and the MCP Kotlin SDK.

Adding camera photo capture requires:
1. Launching a camera intent from a non-Activity context (server runs in Application/background)
2. Handling the async result and returning it to the MCP client
3. Managing temporary file storage for captured photos

## Goals / Non-Goals

**Goals:**
- Add `capture_photo` MCP tool that opens camera and returns captured image
- Support base64-encoded image data in the tool response
- Handle camera permission requests gracefully
- Support both front and back cameras via tool parameters
- Ensure photo files are cleaned up after transmission

**Non-Goals:**
- Custom camera UI (use system Camera app via Intent)
- Image editing or filtering capabilities
- Video recording support
- Persistent photo storage (photos are temporary)
- Real-time streaming

## Decisions

### 1. Use Activity Result API with a transparent Activity
**Decision:** Create a `CameraCaptureActivity` that handles the camera intent and result.

**Rationale:**
- MCP tools run in background coroutines, not bound to an Activity lifecycle
- Need an Activity context to launch `MediaStore.ACTION_IMAGE_CAPTURE`
- A dedicated activity cleanly separates concerns and handles the async result pattern

**Alternatives considered:**
- Use `MainActivity` directly → Couples concerns, requires complex state management
- Use a Service with `startActivityForResult` → Deprecated and unreliable

### 2. Use FileProvider for photo URI
**Decision:** Store photos in `getExternalFilesDir(Environment.DIRECTORY_PICTURES)` and use FileProvider for camera intent.

**Rationale:**
- FileProvider is the secure way to share files with external apps (Camera app)
- External files dir doesn't require runtime permissions on API 19+
- Photos are app-private and auto-cleaned on uninstall

**Alternatives considered:**
- External storage with WRITE_EXTERNAL_STORAGE permission → Requires extra permission
- Cache directory → May be cleared unexpectedly during capture

### 3. Tool Response Format
**Decision:** Return base64-encoded JPEG image in a JSON response.

```json
{
  "success": true,
  "imageBase64": "/9j/4AAQSkZJRgABAQ...",
  "mimeType": "image/jpeg",
  "timestamp": 1234567890
}
```

**Rationale:**
- MCP protocol supports text content, base64 is standard for binary data
- JSON wrapper provides metadata (success, timestamp, mime type)
- Single-field response is easier for AI clients to parse

**Alternatives considered:**
- Return file path only → Requires client file access, security concerns
- MCP resource reference → More complex, requires resource implementation

### 4. Camera Selection via Tool Parameter
**Decision:** Add optional `camera` parameter with values `"back"` (default) or `"front"`.

**Rationale:**
- Android Camera Intents support `LENS_FACING` extras on some devices
- Graceful fallback if front camera not available
- Simple API for MCP clients

### 5. Error Handling Strategy
**Decision:** Return structured error in tool result on failure (permission denied, camera unavailable, user cancelled).

```json
{
  "success": false,
  "error": "user_cancelled"
}
```

**Rationale:**
- MCP tool results must be valid even on "failure"
- Structured errors allow clients to handle different failure modes
- Distinguish between retryable (camera busy) and permanent (no camera) errors

## Risks / Trade-offs

| Risk | Mitigation |
|------|------------|
| Camera intent may not return on some OEM devices | Set result timeout (30s) in the activity, return error if timeout |
| Large base64 payloads may hit MCP message size limits | Resize/compress images to max 2MB before encoding |
| Multiple concurrent photo requests | Use a request queue or return "camera_busy" error |
| User denies camera permission | Check permission before launching, return clear error message |
| Photo files may accumulate if cleanup fails | Use try-finally in activity, schedule periodic cleanup of old files |

## Migration Plan

N/A - This is a new capability addition, no migration required.

## Open Questions

1. **Image size limits:** What should be the max resolution? (Proposed: 1920x1080 to balance quality and base64 size)
2. **Concurrent requests:** Should we queue requests or reject concurrent calls? (Proposed: Reject with "camera_busy" for simplicity)
