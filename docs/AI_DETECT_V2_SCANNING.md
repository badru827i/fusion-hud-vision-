# AI DETECT v2.0 — Scanning Upgrade

## Implemented in this branch
- CameraX live frame analysis with latest-frame backpressure.
- On-device ML Kit Object Detection in stream mode.
- Multiple object detections, category labels, confidence where the model supplies it, and tracking IDs where available.
- Live bounding boxes over the camera preview.
- Radar contacts derived from detected object positions in the image plane.
- Selected-object panel reports category, tracker ID, and a coarse 2D bounding-box shape descriptor.
- Honest capability labels: no metric distance, depth, material classification, or true 3D reconstruction is claimed.

## Architecture
CameraX Preview + ImageAnalysis -> ML Kit ObjectDetector (STREAM_MODE) -> DetectionItem -> HUD overlay + relative image-plane radar.

## Known limitations / next engineering stages
1. Add a validated monocular depth model (or supported stereo/depth sensor input) before displaying metric distance or depth.
2. Add segmentation and image-region analysis before describing texture or material.
3. Add a real 3D renderer and calibrated camera intrinsics before claiming 3D geometry.
4. Add OCR with ML Kit Text Recognition as a separately toggleable analyzer.
5. Validate preview crop/rotation mapping on physical devices and profile thermal load/FPS.
6. Add instrumentation tests and run Android CI on the branch.

## Device and privacy
- Inference runs on-device using ML Kit's bundled object detector dependency.
- Camera frames are not uploaded by this implementation.
- The detector is stream-oriented; it is not a general visual reasoning model.
