## 1. Permissions and Manifest Setup

- [ ] 1.1 Add `CAMERA` permission to AndroidManifest.xml
- [ ] 1.2 Create `CameraCaptureActivity` registration in AndroidManifest.xml
- [ ] 1.3 Set activity theme as transparent/NoDisplay (no UI needed)

## 2. FileProvider Configuration

- [ ] 2.1 Create `file_paths.xml` XML resource for FileProvider paths configuration
- [ ] 2.2 Add `<provider>` tag for FileProvider in AndroidManifest.xml
- [ ] 2.3 Configure provider authority using application package name

## 3. Camera Capture Activity

- [ ] 3.1 Create `CameraCaptureActivity.kt` class extending ComponentActivity
- [ ] 3.2 Implement `onCreate()` to handle incoming intent with camera parameter
- [ ] 3.3 Add camera permission check before launching camera intent
- [ ] 3.4 Implement `launchCamera()` method to create temp file and build camera intent
- [ ] 3.5 Add `MediaStore.EXTRA_OUTPUT` to camera intent with FileProvider URI
- [ ] 3.6 Support front camera selection via `Intent.EXTRA_LENS_FACING` extra
- [ ] 3.7 Register ActivityResultLauncher for camera result handling
- [ ] 3.8 Implement 30-second timeout handler for camera intent
- [ ] 3.9 Add image processing in result handler (resize to 1920x1080, compress JPEG 85%)
- [ ] 3.10 Implement base64 encoding of processed image
- [ ] 3.11 Delete temporary photo file after processing
- [ ] 3.12 Return result via `setResult()` with JSON payload (success, imageBase64, mimeType, timestamp, or error)
- [ ] 3.13 Call `finish()` after setting result

## 4. Image Processing Utilities

- [ ] 4.1 Create `ImageUtils.kt` object with resize function
- [ ] 4.2 Implement `resizeImage()` to scale to max 1920x1080 maintaining aspect ratio
- [ ] 4.3 Add `compressToJpeg()` function with quality parameter (85%)
- [ ] 4.4 Implement `encodeBase64()` function for image byte array

## 5. MCP Server Integration

- [ ] 5.1 Create `CameraPhotoTool.kt` class for MCP tool definition
- [ ] 5.2 Define tool input schema with optional `camera` parameter (enum: "back" | "front")
- [ ] 5.3 Implement tool handler that launches `CameraCaptureActivity` with intent
- [ ] 5.4 Add activity result callback handling to receive photo data
- [ ] 5.5 Implement concurrent request guard (check if capture in progress, return "camera_busy")
- [ ] 5.6 Parse JSON result from activity and format as MCP tool response
- [ ] 5.7 Handle all error cases (permission_denied, user_cancelled, timeout, invalid_parameter)
- [ ] 5.8 Register `capture_photo` tool in `McpServer.kt` tool registry

## 6. Error Handling and Edge Cases

- [ ] 6.1 Add validation for camera parameter values in tool handler
- [ ] 6.2 Implement graceful fallback when front camera is not available
- [ ] 6.3 Add try-catch for file I/O operations (create temp file, delete)
- [ ] 6.4 Handle out of memory errors during image processing
- [ ] 6.5 Add logging for debugging camera capture flow

## 7. Testing

- [ ] 7.1 Build and install app on device/emulator with camera
- [ ] 7.2 Test capture with back camera (default)
- [ ] 7.3 Test capture with front camera parameter
- [ ] 7.4 Test user cancellation flow
- [ ] 7.5 Test permission denied scenario
- [ ] 7.6 Test concurrent request rejection
- [ ] 7.7 Test timeout scenario
- [ ] 7.8 Test invalid parameter handling
- [ ] 7.9 Verify temporary files are cleaned up after capture
- [ ] 7.10 Test with high-resolution camera photos (> 1920x1080)