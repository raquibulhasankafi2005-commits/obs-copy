# OBS Mobile Studio v5 (Android — Kotlin + Jetpack Compose)

Fixes & features:
- **Screen Capture permission triggers immediately** when you select **Screen Capture** from the `+` Sources dialog (stores the `MediaProjection` token so you don't get nagged again until needed).
- **No Screen Capture required for Media Live:** If you only have **Picture / Video / Text** sources in the active scene, tapping **Start Stream → Go Live** streams directly in **Media/Canvas Live mode** without asking for Screen Capture permission!
- **Auto-routed Go Live:** If the active scene has a visible **Display Capture** source, Go Live uses your saved Screen Capture permission (or requests it if missing).
- **Separate Recording:** `Start Rec` only records locally to `Movies/OBSMobile/OBS_REC_*.mp4`.
- **Full OBS-style Settings sheet** (Stream URL, Stream Key, Video Bitrate, FPS 30/60, Output Format MP4/MKV, Audio Sample Rate, Keyframe Interval).
- **Subscribe `@rhk_tech`** YouTube button in the top bar.
