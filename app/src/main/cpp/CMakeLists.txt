cmake_minimum_required(VERSION 3.22.1)
project(galaxytiff)

include(FetchContent)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(tiff-tools OFF CACHE BOOL "" FORCE)
set(tiff-tests OFF CACHE BOOL "" FORCE)
set(tiff-contrib OFF CACHE BOOL "" FORCE)
set(tiff-docs OFF CACHE BOOL "" FORCE)
set(tiff-deprecated OFF CACHE BOOL "" FORCE)
set(tiff-tools-unsupported OFF CACHE BOOL "" FORCE)
set(tiff-install OFF CACHE BOOL "" FORCE)
set(tiff-tests OFF CACHE BOOL "" FORCE)
set(ZLIB_ROOT "${ANDROID_NDK}")
find_package(ZLIB REQUIRED)

FetchContent_Declare(libtiff
  GIT_REPOSITORY https://gitlab.com/libtiff/libtiff.git
  GIT_TAG v4.7.1
  GIT_SHALLOW TRUE)
FetchContent_MakeAvailable(libtiff)

add_library(galaxytiff SHARED tiff_jni.cpp)
find_library(android-lib android)
find_library(jnigraphics-lib jnigraphics)
target_include_directories(galaxytiff PRIVATE ${libtiff_SOURCE_DIR}/libtiff)
target_link_libraries(galaxytiff PRIVATE tiff ZLIB::ZLIB ${android-lib} ${jnigraphics-lib})
target_compile_features(galaxytiff PRIVATE cxx_std_17)
