## ADDED Requirements

### Requirement: MCP tool captures photo from device camera
The system SHALL expose an MCP tool named `capture_photo` that opens the device camera, allows the user to take a photo, and returns the captured image as base64-encoded data.

#### Scenario: Successfully capture photo with back camera
- **WHEN** an MCP client calls the `capture_photo` tool without specifying a camera
- **THEN** the system opens the default (back) camera
- **AND** the user takes a photo and confirms
- **AND** the system returns a JSON response with `success: true`, base64-encoded image data, `mimeType: "image/jpeg"`, and a timestamp

#### Scenario: Successfully capture photo with front camera
- **WHEN** an MCP client calls the `capture_photo` tool with parameter `camera: "front"`
- **THEN** the system opens the front-facing camera if available
- **AND** the user takes a photo and confirms
- **AND** the system returns a JSON response with `success: true` and base64-encoded image data

#### Scenario: User cancels photo capture
- **WHEN** an MCP client calls the `capture_photo` tool
- **AND** the user cancels the camera operation
- **THEN** the system returns a JSON response with `success: false` and `error: "user_cancelled"`

#### Scenario: Camera permission denied
- **WHEN** an MCP client calls the `capture_photo` tool
- **AND** the camera permission has been denied by the user
- **THEN** the system returns a JSON response with `success: false` and `error: "permission_denied"`

#### Scenario: Camera is busy with another request
- **WHEN** an MCP client calls the `capture_photo` tool
- **AND** another photo capture is already in progress
- **THEN** the system returns a JSON response with `success: false` and `error: "camera_busy"`

#### Scenario: Camera intent times out
- **WHEN** an MCP client calls the `capture_photo` tool
- **AND** the camera app does not return a result within 30 seconds
- **THEN** the system returns a JSON response with `success: false` and `error: "timeout"`

### Requirement: Image size is limited for transmission
The system SHALL resize captured images to a maximum of 1920x1080 pixels and compress them as JPEG with quality 85% to ensure the base64-encoded response fits within MCP message size limits.

#### Scenario: Large photo is resized before transmission
- **WHEN** the device camera captures a photo larger than 1920x1080
- **THEN** the system resizes the image to fit within 1920x1080 while maintaining aspect ratio
- **AND** compresses it as JPEG with 85% quality
- **AND** the resulting base64 string is under 2MB

### Requirement: Temporary photo files are cleaned up
The system SHALL store captured photos in the app's external files directory and delete them after successful transmission to the MCP client.

#### Scenario: Photo file is deleted after successful capture
- **WHEN** a photo is successfully captured and returned to the client
- **THEN** the temporary photo file is deleted from the device storage

### Requirement: Tool input schema validation
The system SHALL accept only valid input parameters for the `capture_photo` tool, rejecting invalid camera values.

#### Scenario: Invalid camera parameter is rejected
- **WHEN** an MCP client calls the `capture_photo` tool with `camera: "invalid"`
- **THEN** the system returns a JSON response with `success: false` and `error: "invalid_parameter"`
