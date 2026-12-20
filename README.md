# OBS Clone Studio (C++20 + Qt 6 + FFmpeg)

A cross-platform, OBS Studio-inspired desktop live streaming and recording starter repository with an automated GitHub Actions build pipeline.

## Project Structure
- `CMakeLists.txt` — Root build configuration (C++20, Qt 6, FFmpeg)
- `src/main.cpp` — Entry point launching the dark-mode Qt 6 studio shell
- `src/MainWindow.h` / `src/MainWindow.cpp` — OBS-style dockable UI (Scenes, Sources, Audio Mixer, Controls, Preview Canvas)
- `src/core/Engine.h` / `src/core/Engine.cpp` — Core engine skeleton (start/stop recording, streaming, scene/source management)
- `.github/workflows/build.yml` — Automated Windows/Linux CI build workflow that outputs a downloadable `.zip` artifact

## How to Build on GitHub (No Local Setup Needed)
1. Create a new repository on GitHub.
2. Upload/extract all files from this ZIP into the repository root and push to `main`.
3. Go to the **Actions** tab on GitHub.
4. Once the build finishes, download the compiled artifact `.zip` from the run summary.
