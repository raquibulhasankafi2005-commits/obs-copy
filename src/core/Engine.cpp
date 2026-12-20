#include "Engine.h"

Engine::Engine() {
    SceneItem defaultScene;
    defaultScene.name = "Scene 1 - Main";
    defaultScene.sources.push_back({"Display Capture", "monitor_capture", true, false});
    defaultScene.sources.push_back({"Mic / Aux", "audio_input", true, false});
    m_scenes.push_back(defaultScene);
}

bool Engine::startRecording(const std::string& outputPath) {
    (void)outputPath;
    // TODO: Wire DXGI/PipeWire capture -> GPU compositor -> FFmpeg NVENC/x264 muxer
    m_recording = true;
    return true;
}

void Engine::stopRecording() {
    m_recording = false;
}

bool Engine::startStreaming(const std::string& rtmpUrl, const std::string& streamKey) {
    (void)rtmpUrl;
    (void)streamKey;
    // TODO: Wire FFmpeg libavformat RTMP/SRT/WHIP output stream
    m_streaming = true;
    return true;
}

void Engine::stopStreaming() {
    m_streaming = false;
}

void Engine::addScene(const std::string& name) {
    m_scenes.push_back({name, {}});
}

void Engine::addSourceToScene(size_t sceneIndex, const std::string& name, const std::string& type) {
    if (sceneIndex < m_scenes.size()) {
        m_scenes[sceneIndex].sources.push_back({name, type, true, false});
    }
}
