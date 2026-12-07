cmake_minimum_required(VERSION 3.22.1)
project(piano_engine CXX)

find_package(oboe REQUIRED CONFIG)

add_library(piano_engine SHARED piano_engine.cpp)
target_compile_options(piano_engine PRIVATE -O2 -ffast-math -Wall)
target_link_libraries(piano_engine oboe::oboe log)
