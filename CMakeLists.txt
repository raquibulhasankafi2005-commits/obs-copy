cmake_minimum_required(VERSION 3.20)
project(OBSCloneStudio VERSION 0.1.0 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_AUTOMOC ON)
set(CMAKE_AUTORCC ON)
set(CMAKE_AUTOUIC ON)

find_package(Qt6 REQUIRED COMPONENTS Widgets Core Gui)

add_executable(OBSCloneStudio
    src/main.cpp
    src/MainWindow.h
    src/MainWindow.cpp
    src/core/Engine.h
    src/core/Engine.cpp
)

target_include_directories(OBSCloneStudio PRIVATE src)
target_link_libraries(OBSCloneStudio PRIVATE Qt6::Widgets Qt6::Core Qt6::Gui)

if(WIN32)
    set_target_properties(OBSCloneStudio PROPERTIES WIN32_EXECUTABLE ON)
endif()
