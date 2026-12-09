cmake_minimum_required(VERSION 3.22.1)
project(BongoCatAndroid VERSION 0.1.0 LANGUAGES C CXX)

include(FetchContent)

option(BONGO_CAT_FETCH_DEPS "Download pinned open-source dependencies" ON)
option(BONGO_CAT_REQUIRE_CUBISM "Fail configuration when Cubism SDK is absent" OFF)
set(BONGO_CAT_ANDROID_CUBISM_SDK "${CMAKE_CURRENT_SOURCE_DIR}/../../../../vendor/CubismSdkForNative"
  CACHE PATH "Path to Cubism SDK for Native (Android)")

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_C_EXTENSIONS OFF)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

list(APPEND CMAKE_MODULE_PATH "${CMAKE_CURRENT_SOURCE_DIR}")
include(cmake/DependenciesAndroid.cmake)

set(BONGO_CAT_LIVE2D_SOURCES live2d/live2d_stub.c)
set(BONGO_CAT_CUBISM_ENABLED OFF)
set(CUBISM_CORE_HEADER "${BONGO_CAT_ANDROID_CUBISM_SDK}/Core/include/Live2DCubismCore.h")
set(CUBISM_CORE_LIB "${BONGO_CAT_ANDROID_CUBISM_SDK}/Core/lib/android/${ANDROID_ABI}/libLive2DCubismCore.a")

if(EXISTS "${CUBISM_CORE_HEADER}" AND EXISTS "${CUBISM_CORE_LIB}")
  include(cmake/CubismAndroid.cmake)
  set(BONGO_CAT_LIVE2D_SOURCES
    live2d/cubism_bridge.cpp
    live2d/cubism_model_load.cpp
    live2d/cubism_model_update.cpp
    live2d/cubism_viewer_look.cpp
    live2d/cubism_model_bounds.cpp
    live2d/cubism_model_validate.cpp
  )
  set(BONGO_CAT_CUBISM_ENABLED ON)
elseif(BONGO_CAT_REQUIRE_CUBISM)
  message(FATAL_ERROR "Cubism Android SDK missing at ${BONGO_CAT_ANDROID_CUBISM_SDK}")
else()
  message(STATUS "Cubism SDK not found for ABI ${ANDROID_ABI}; building built-in GPU paw renderer.")
endif()

add_library(bongo_cat_warnings INTERFACE)
target_compile_options(bongo_cat_warnings INTERFACE -Wall -Wextra -Wno-unused-parameter)

add_library(bongo_cat_core STATIC
  core/config_defaults.c
  core/config_io.c
  core/config_file.c
  core/config_session_io.c
  core/error.c
  core/file.c
  core/i18n.c
  core/input_state.c
  core/mver_pointer.c
  core/mouse_tracking.c
  core/sha256.c
  core/shortcut.c
  core/utf8.c
  core/model_catalog.c
  core/model_behavior.c
  core/path.c
  core/path_io.c
  core/json.c
)
target_include_directories(bongo_cat_core PUBLIC include)
target_link_libraries(bongo_cat_core PUBLIC yyjson m PRIVATE bongo_cat_warnings)

add_library(bongocat_android SHARED
  media/audio.c
  media/image.c
  media/image_alpha.c
  media/image_resize.c
  media/stb_image_impl.c
  render/gl_api.c
  render/overlay.c
  render/mver_pointer_overlay.c
  render/mver_pointer_overlay_draw.c
  import/model_storage.c
  import/model_import.c
  import/model_import_discovery.c
  import/model_import_format.c
  import/model_import_metadata.c
  import/model_import_mver.c
  import/model_import_mver_effect.c
  import/model_import_mver_image.c
  import/model_import_mver_labels.c
  import/model_import_mver_metadata.c
  import/model_import_mver_motion.c
  import/model_import_mver_patch.c
  import/model_import_mver_shortcut.c
  import/model_import_package.c
  import/model_import_portable_scan.c
  import/model_import_report.c
  android/bongo_android_platform.c
  android/bongo_android_engine.c
  android/bongo_android_jni.c
  ${BONGO_CAT_LIVE2D_SOURCES}
)

target_include_directories(bongocat_android
  PUBLIC include
  PRIVATE import android
)
target_include_directories(bongocat_android SYSTEM PRIVATE "${BONGO_CAT_STB_INCLUDE_DIR}")

set_source_files_properties(
  media/stb_image_impl.c
  media/image_resize.c
  PROPERTIES COMPILE_OPTIONS "-w"
)

target_link_libraries(bongocat_android
  PRIVATE
    bongo_cat_core
    bongo_cat_warnings
    ${BONGO_CAT_MINIAUDIO_TARGET}
    GLESv3
    EGL
    android
    log
    m
    dl
)

if(BONGO_CAT_CUBISM_ENABLED)
  target_link_libraries(bongocat_android PRIVATE Framework Live2DCubismCore)
  target_compile_definitions(bongocat_android PRIVATE BONGO_CAT_HAS_CUBISM=1)
endif()
