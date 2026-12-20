#pragma once
#include <string>
#include <vector>

struct SourceItem {
    std::string name;
    std::string type;
    bool visible = true;
    bool locked = false;
};

struct SceneItem {
    std::string name;
    std::vector<SourceItem> sources;
};

class Engine {
public:
    Engine();

    bool startRecording(const std::string& outputPath);
    void stopRecording();
    bool isRecording() const { return m_recording; }

    bool startStreaming(const std::string& rtmpUrl, const std::string& streamKey);
    void stopStreaming();
    bool isStreaming() const { return m_streaming; }

    const std::vector<SceneItem>& scenes() const { return m_scenes; }
    void addScene(const std::string& name);
    void addSourceToScene(size_t sceneIndex, const std::string& name, const std::string& type);

private:
    bool m_recording = false;
    bool m_streaming = false;
    std::vector<SceneItem> m_scenes;
};
