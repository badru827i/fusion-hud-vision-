# AI DETECT — Android JARVIS HUD

Native Android landscape application based on the supplied 16:9 JARVIS-style HUD reference.

## Implemented foundation
- Full-screen landscape Android activity.
- CameraX rear-camera preview with runtime permission handling.
- Responsive HUD composition: system status, central radar, camera preview, detection-results panel, depth-map panel, 3D hologram visualization, telemetry and system logs.
- Offline Continuous Knowledge Engine foundation: SQLite facts, object relationships, user-correction feedback, text retrieval and optional embedding-vector similarity search.

## Not implemented yet
Object labels, confidence percentages, distances, depth visualization and tracking remain interface placeholders until a real on-device detector, inference pipeline, object tracker and depth model are integrated and tested. The knowledge module stores and retrieves facts; it does not train neural-network weights by itself. Google Search enrichment and model fine-tuning are not connected yet.

## Build
Open in Android Studio with JDK 17 and Android Gradle Plugin 8.7.3.

See docs/CONTINUOUS_KNOWLEDGE_ENGINE.md for architecture and integration notes.
