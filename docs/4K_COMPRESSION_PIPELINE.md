# FUSION HUD — 4K Camera and Compression Specification

## Goal
Capture with the highest supported rear-camera resolution (target 3840x2160) while keeping live object detection responsive and preserving original-quality still images when the user chooses to save them.

## Camera capability rules
- Query CameraX/Camera2 supported output sizes at runtime; never assume every device exposes 4K.
- Prefer 3840x2160 only when the selected camera advertises that exact or higher supported size.
- Fall back to the largest supported 16:9 mode, then 1920x1080.
- Keep preview resolution independent from still-capture resolution.
- Show the active capture resolution in diagnostics so users can verify the actual mode.

## Processing pipeline
1. Camera capture: retain the original YUV frame for the capture path; do not JPEG-compress every live frame.
2. AI inference: downscale a copy to a model-supported input size (for example 640x640 or the model's declared input); preserve aspect ratio with letterboxing and map detections back to source coordinates.
3. Frame pacing: analyze only the newest available frame using STRATEGY_KEEP_ONLY_LATEST; close every ImageProxy in a finally block.
4. Memory: reuse bounded buffers where practical, avoid repeated Bitmap allocations, and release ImageProxy/temporary buffers promptly.
5. Save stills: preserve original capture as an opt-in Original mode. Offer JPEG quality settings or WebP only as an explicit compressed-copy option; never silently replace the original.
6. Video: use device-supported MediaCodec hardware encoding; prefer HEVC/H.265 when supported and user/device compatibility allows, otherwise AVC/H.264. Keep bitrate and frame rate adaptive to thermal/storage conditions.
7. Cache: use a bounded LRU cache for thumbnails and temporary inference assets; never cache full-resolution frames indefinitely.
8. Duplicate control: use content hashes or perceptual hashes only for saved-media deduplication, with user-visible review before deleting anything.
9. Storage: provide retention/cleanup controls for generated thumbnails and temporary files; never auto-delete original captures.

## Important distinctions
- Resizing an inference copy is not compression of the original camera photo.
- JPEG/WebP are lossy image encodings; quality 100 is still not guaranteed to be bit-identical to the camera source.
- Lossless formats may use more storage and are not universally supported by camera pipelines.
- HEVC hardware encoding availability varies by device and may require fallback.
- 4K capture, 4K preview, 4K video recording and 4K AI inference are separate capabilities; validate each independently.

## Suggested profiles
| Profile | Capture | AI input | Save behavior |
|---|---|---|---|
| Quality | Highest supported, target 4K | Model-native input | Keep original; optional compressed copy |
| Balanced | Highest supported still capture | Model-native input, adaptive frame rate | Keep original; compressed thumbnails |
| Efficient | 1080p or device-selected mode | Model-native input | Compressed copy only when user selects it |

## Acceptance tests
- Device capability test reports actual supported camera sizes and selects 4K only when present.
- Fallback test selects a supported resolution when 4K is unavailable.
- AI test verifies inference resize does not mutate saved original pixels/dimensions.
- Stress test verifies ImageProxy is always closed and memory remains bounded during a long scan.
- Save test verifies Original mode retains the full-resolution image and compressed-copy mode writes a separate file.
- Video test verifies HEVC fallback to AVC on unsupported devices.
- Thermal/storage adaptation never changes or deletes an already-saved original.

## Implementation status
This document is the implementation specification. The pipeline is not considered implemented until the Android camera, inference, storage and encoder code passes the acceptance tests on emulator and physical devices.
