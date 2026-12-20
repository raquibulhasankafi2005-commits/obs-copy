#include "MainWindow.h"
#include <QDockWidget>
#include <QVBoxLayout>
#include <QHBoxLayout>
#include <QInputDialog>
#include <QStatusBar>

MainWindow::MainWindow(QWidget *parent) : QMainWindow(parent) {
    setWindowTitle("OBS Clone Studio — MVP Shell");
    resize(1280, 720);

    setupTheme();
    setupCanvas();
    setupDocks();
    refreshLists();

    m_statusLabel = new QLabel("Ready | 60 FPS | 0 dropped frames | CPU: 0.0%", this);
    statusBar()->addWidget(m_statusLabel);
}

void MainWindow::setupTheme() {
    setStyleSheet(R"(
        QMainWindow, QWidget { background-color: #1e1f22; color: #e6e6e6; font-family: Segoe UI, sans-serif; }
        QDockWidget::title { background-color: #2b2d31; padding: 6px; font-weight: bold; }
        QListWidget { background-color: #141517; border: 1px solid #35373c; }
        QPushButton { background-color: #35373c; border: 1px solid #4a4d55; padding: 6px 12px; border-radius: 4px; }
        QPushButton:hover { background-color: #454850; }
        QPushButton:checked { background-color: #c93434; border-color: #e04848; }
    )");
}

void MainWindow::setupCanvas() {
    auto *central = new QWidget(this);
    auto *layout = new QVBoxLayout(central);
    m_previewLabel = new QLabel("PROGRAM PREVIEW CANVAS (1920x1080 @ 60fps)", central);
    m_previewLabel->setAlignment(Qt::AlignCenter);
    m_previewLabel->setStyleSheet("background-color: #0d0e10; border: 1px solid #35373c; color: #888; font-size: 16px;");
    layout->addWidget(m_previewLabel);
    setCentralWidget(central);
}

void MainWindow::setupDocks() {
    // Scenes Dock
    auto *scenesDock = new QDockWidget("Scenes", this);
    auto *scenesWidget = new QWidget(scenesDock);
    auto *scenesLayout = new QVBoxLayout(scenesWidget);
    m_scenesList = new QListWidget(scenesWidget);
    auto *addSceneBtn = new QPushButton("+ Add Scene", scenesWidget);
    connect(addSceneBtn, &QPushButton::clicked, this, &MainWindow::onAddScene);
    scenesLayout->addWidget(m_scenesList);
    scenesLayout->addWidget(addSceneBtn);
    scenesDock->setWidget(scenesWidget);
    addDockWidget(Qt::BottomDockWidgetArea, scenesDock);

    // Sources Dock
    auto *sourcesDock = new QDockWidget("Sources", this);
    auto *sourcesWidget = new QWidget(sourcesDock);
    auto *sourcesLayout = new QVBoxLayout(sourcesWidget);
    m_sourcesList = new QListWidget(sourcesWidget);
    auto *addSourceBtn = new QPushButton("+ Add Source", sourcesWidget);
    connect(addSourceBtn, &QPushButton::clicked, this, &MainWindow::onAddSource);
    sourcesLayout->addWidget(m_sourcesList);
    sourcesLayout->addWidget(addSourceBtn);
    sourcesDock->setWidget(sourcesWidget);
    addDockWidget(Qt::BottomDockWidgetArea, sourcesDock);

    // Audio Mixer Dock
    auto *mixerDock = new QDockWidget("Audio Mixer", this);
    auto *mixerWidget = new QWidget(mixerDock);
    auto *mixerLayout = new QVBoxLayout(mixerWidget);
    auto *micLabel = new QLabel("Mic / Aux (0.0 dB)", mixerWidget);
    auto *micSlider = new QSlider(Qt::Horizontal, mixerWidget);
    micSlider->setRange(0, 100);
    micSlider->setValue(85);
    mixerLayout->addWidget(micLabel);
    mixerLayout->addWidget(micSlider);
    mixerLayout->addStretch();
    mixerDock->setWidget(mixerWidget);
    addDockWidget(Qt::BottomDockWidgetArea, mixerDock);

    // Controls Dock
    auto *controlsDock = new QDockWidget("Controls", this);
    auto *controlsWidget = new QWidget(controlsDock);
    auto *controlsLayout = new QVBoxLayout(controlsWidget);
    m_streamBtn = new QPushButton("Start Streaming", controlsWidget);
    m_streamBtn->setCheckable(true);
    m_recordBtn = new QPushButton("Start Recording", controlsWidget);
    m_recordBtn->setCheckable(true);
    connect(m_streamBtn, &QPushButton::clicked, this, &MainWindow::onToggleStream);
    connect(m_recordBtn, &QPushButton::clicked, this, &MainWindow::onToggleRecord);
    controlsLayout->addWidget(m_streamBtn);
    controlsLayout->addWidget(m_recordBtn);
    controlsLayout->addStretch();
    controlsDock->setWidget(controlsWidget);
    addDockWidget(Qt::BottomDockWidgetArea, controlsDock);
}

void MainWindow::refreshLists() {
    m_scenesList->clear();
    m_sourcesList->clear();
    for (const auto &scene : m_engine.scenes()) {
        m_scenesList->addItem(QString::fromStdString(scene.name));
    }
    if (!m_engine.scenes().empty()) {
        for (const auto &src : m_engine.scenes()[0].sources) {
            m_sourcesList->addItem(QString::fromStdString(src.name + " [" + src.type + "]"));
        }
    }
}

void MainWindow::onToggleStream() {
    if (m_streamBtn->isChecked()) {
        m_engine.startStreaming("rtmp://a.rtmp.youtube.com/live2", "STREAM_KEY");
        m_streamBtn->setText("Stop Streaming");
        m_statusLabel->setText("LIVE | 60 FPS | 0 dropped frames");
    } else {
        m_engine.stopStreaming();
        m_streamBtn->setText("Start Streaming");
        m_statusLabel->setText("Ready | 60 FPS | 0 dropped frames");
    }
}

void MainWindow::onToggleRecord() {
    if (m_recordBtn->isChecked()) {
        m_engine.startRecording("recording.mkv");
        m_recordBtn->setText("Stop Recording");
        m_statusLabel->setText("REC | 60 FPS | recording.mkv");
    } else {
        m_engine.stopRecording();
        m_recordBtn->setText("Start Recording");
        m_statusLabel->setText("Ready | 60 FPS | 0 dropped frames");
    }
}

void MainWindow::onAddScene() {
    bool ok = false;
    QString name = QInputDialog::getText(this, "New Scene", "Scene name:", QLineEdit::Normal, "Scene 2", &ok);
    if (ok && !name.isEmpty()) {
        m_engine.addScene(name.toStdString());
        refreshLists();
    }
}

void MainWindow::onAddSource() {
    bool ok = false;
    QString name = QInputDialog::getText(this, "New Source", "Source name:", QLineEdit::Normal, "Webcam", &ok);
    if (ok && !name.isEmpty()) {
        m_engine.addSourceToScene(0, name.toStdString(), "video_capture");
        refreshLists();
    }
}
