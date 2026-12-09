set(CUBISM_CORE_PATH "${BONGO_CAT_ANDROID_CUBISM_SDK}/Core")
set(CUBISM_FRAMEWORK_PATH "${BONGO_CAT_ANDROID_CUBISM_SDK}/Framework")
set(CUBISM_CORE_LIBRARY "${CUBISM_CORE_PATH}/lib/android/${ANDROID_ABI}/libLive2DCubismCore.a")

if(NOT EXISTS "${CUBISM_FRAMEWORK_PATH}")
  message(FATAL_ERROR "Incomplete Cubism SDK: ${CUBISM_FRAMEWORK_PATH} is missing")
endif()
if(NOT EXISTS "${CUBISM_CORE_LIBRARY}")
  message(FATAL_ERROR "Cubism Android Core library missing: ${CUBISM_CORE_LIBRARY}")
endif()

set(CMAKE_POLICY_VERSION_MINIMUM 3.5)

add_library(Live2DCubismCore STATIC IMPORTED GLOBAL)
set_target_properties(Live2DCubismCore PROPERTIES
  IMPORTED_LOCATION "${CUBISM_CORE_LIBRARY}"
  INTERFACE_INCLUDE_DIRECTORIES "${CUBISM_CORE_PATH}/include"
)

set(FRAMEWORK_SOURCE OpenGL)
add_subdirectory("${CUBISM_FRAMEWORK_PATH}" "${CMAKE_CURRENT_BINARY_DIR}/cubism-framework")
include(cmake/CubismShaderOptimize.cmake)
bongo_cat_optimize_cubism_shaders(Framework)

target_compile_definitions(Framework PUBLIC CSM_TARGET_ANDROID_ES2)
target_link_libraries(Framework PUBLIC Live2DCubismCore GLESv3 EGL log)
