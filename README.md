# OBS Mobile Studio v3 (Android — Kotlin + Jetpack Compose)

OBS Studio-inspired mobile app with **completely separated Streaming and Recording engines**:
- **Start Stream** → *Only* streams live via **RTMP/RTMPS** (`RootEncoder` / `RtmpDisplay` — does NOT save a file to disk). Prompts for RTMP Server URL & Stream Key (YouTube, Facebook, Twitch, or custom).
- **Start Rec** → *Only* records screen + mic locally to **`Movies/OBSMobile/OBS_REC_*.mp4`** via `MediaProjection` + `MediaRecorder` (`ScreenRecordService`).
- **Subscribe `@rhk_tech`** YouTube button at the top bar (`https://youtube.com/@rhk_tech`).
- **Picture / Image Source** (gallery picker shown live on the 16:9 canvas).
- **Video / Media Source** (gallery picker played live on the 16:9 canvas with `VideoView`).
- **Scenes & Sources Management** (add scenes, switch scenes, toggle visibility, delete source).
- **Audio Mixer** sliders (`Mic / Aux`, `Device Audio`).
- Automated **GitHub Actions** workflow (`.github/workflows/build-apk.yml`) to build a downloadable **`.apk`**.
