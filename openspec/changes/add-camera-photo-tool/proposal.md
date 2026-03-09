## Why

The MCP server currently only exposes device information like installed apps. To expand its capabilities and enable AI assistants to interact with the device camera, we need to add a photo capture tool. This allows AI clients to request photos from the Android device, enabling use cases like visual analysis, barcode scanning, and document capture.

## What Changes

- Add new MCP tool `capture_photo` that opens the camera and returns the captured image
- Create Camera activity for handling photo capture with user confirmation
- Store captured photos temporarily and return them as base64 or file path
- Add required Android permissions (`CAMERA`, `WRITE_EXTERNAL_STORAGE` if needed)
- Handle camera intent results and convert to MCP-compatible response format

## Capabilities

### New Capabilities
- `camera-photo-capture`: Photo capture from device camera via MCP tool

### Modified Capabilities
- (none)

## Impact

- **AndroidManifest.xml**: Add CAMERA permission
- **McpServer.kt**: Register new `capture_photo` tool
- **New Files**: CameraActivity.kt for handling camera intent
- **MainActivity.kt**: Add activity result handling for camera
- **Dependencies**: No new dependencies required (uses Android standard Camera APIs)
