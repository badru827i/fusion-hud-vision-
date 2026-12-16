# AI DETECT — Android JARVIS HUD

Native Android landscape application based on the supplied 16:9 JARVIS-style HUD reference.

## Implemented foundation
- Full-screen landscape Android activity.
- CameraX rear-camera preview with runtime permission handling.
- Responsive HUD composition: system status, central radar, camera preview area, detection-results panel, depth-map panel, 3D hologram visualization, telemetry and system logs.
- Scan control toggles the radar target-lock display.

## Not implemented yet
Object labels, confidence percentages, distances, depth visualization and tracking are currently interface placeholders. A real on-device object-detection model, inference pipeline, object tracker and depth model still need to be integrated and tested. The current code is a UI/camera foundation, not a completed AI scanner.

## Build
Open in Android Studio with JDK 17 and Android Gradle Plugin 8.7.3. Run the app configuration.