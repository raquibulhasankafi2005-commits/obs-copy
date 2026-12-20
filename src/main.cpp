#include <QApplication>
#include "MainWindow.h"

int main(int argc, char *argv[]) {
    QApplication app(argc, argv);
    app.setApplicationName("OBS Clone Studio");
    app.setOrganizationName("RHKTech");

    MainWindow window;
    window.show();
    return app.exec();
}
