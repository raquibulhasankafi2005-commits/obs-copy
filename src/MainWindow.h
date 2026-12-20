#pragma once
#include <QMainWindow>
#include <QListWidget>
#include <QPushButton>
#include <QSlider>
#include <QLabel>
#include "core/Engine.h"

class MainWindow : public QMainWindow {
    Q_OBJECT

public:
    explicit MainWindow(QWidget *parent = nullptr);

private slots:
    void onToggleStream();
    void onToggleRecord();
    void onAddScene();
    void onAddSource();

private:
    void setupTheme();
    void setupCanvas();
    void setupDocks();
    void refreshLists();

    Engine m_engine;
    QLabel *m_previewLabel = nullptr;
    QListWidget *m_scenesList = nullptr;
    QListWidget *m_sourcesList = nullptr;
    QPushButton *m_streamBtn = nullptr;
    QPushButton *m_recordBtn = nullptr;
    QLabel *m_statusLabel = nullptr;
};
