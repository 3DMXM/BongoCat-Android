set(BONGO_CAT_STB_INCLUDE_DIR "" CACHE PATH "Directory containing stb_image.h and stb_image_write.h")
set(BONGO_CAT_MINIAUDIO_INCLUDE_DIR "" CACHE PATH "Directory containing miniaudio.h")

if(BONGO_CAT_FETCH_DEPS)
  set(MINIAUDIO_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
  set(MINIAUDIO_BUILD_TESTS OFF CACHE BOOL "" FORCE)
  set(MINIAUDIO_INSTALL OFF CACHE BOOL "" FORCE)
  set(MINIAUDIO_NO_EXTRA_NODES ON CACHE BOOL "" FORCE)
  set(MINIAUDIO_NO_LIBVORBIS ON CACHE BOOL "" FORCE)
  set(MINIAUDIO_NO_LIBOPUS ON CACHE BOOL "" FORCE)
  set(MINIAUDIO_NO_ENCODING ON CACHE BOOL "" FORCE)
  set(MINIAUDIO_NO_WAV OFF CACHE BOOL "" FORCE)
  set(MINIAUDIO_NO_MP3 OFF CACHE BOOL "" FORCE)
  set(MINIAUDIO_NO_FLAC OFF CACHE BOOL "" FORCE)
  set(MINIAUDIO_NO_GENERATION ON CACHE BOOL "" FORCE)

  FetchContent_Declare(
    yyjson
    URL https://github.com/ibireme/yyjson/archive/ac8f6074e1fbc43ec496aa1404b460d08b55d7a5.tar.gz
    URL_HASH SHA256=bfc16e407ddb303c98e333920d5e01386afa42a15e0a750251342e04b074e736
  )
  FetchContent_Declare(
    stb
    URL https://github.com/nothings/stb/archive/31c1ad37456438565541f4919958214b6e762fb4.tar.gz
    URL_HASH SHA256=e4e3bba9c572a4a4148373a914d88ea0f0d11de8cc2c66739926e7eca0223319
  )
  FetchContent_Declare(
    miniaudio
    URL https://github.com/mackron/miniaudio/archive/9634bedb5b5a2ca38c1ee7108a9358a4e233f14d.tar.gz
    URL_HASH SHA256=1a3a79b80fc6f0b0cc155e28b954a598e0ddfa2db64e2afa8466be88c476fa55
  )
  FetchContent_MakeAvailable(yyjson stb miniaudio)
  set(BONGO_CAT_STB_INCLUDE_DIR "${stb_SOURCE_DIR}")
  set(BONGO_CAT_MINIAUDIO_INCLUDE_DIR "${miniaudio_SOURCE_DIR}")
  set(BONGO_CAT_MINIAUDIO_TARGET miniaudio)
else()
  find_package(yyjson CONFIG REQUIRED)
  if(NOT TARGET yyjson AND TARGET yyjson::yyjson)
    add_library(yyjson ALIAS yyjson::yyjson)
  endif()
  if(NOT EXISTS "${BONGO_CAT_STB_INCLUDE_DIR}/stb_image.h")
    message(FATAL_ERROR "BONGO_CAT_STB_INCLUDE_DIR must point to stb headers")
  endif()
  if(NOT EXISTS "${BONGO_CAT_MINIAUDIO_INCLUDE_DIR}/miniaudio.h")
    message(FATAL_ERROR "BONGO_CAT_MINIAUDIO_INCLUDE_DIR must point to miniaudio.h")
  endif()
  set(miniaudio_impl "${CMAKE_CURRENT_BINARY_DIR}/generated/miniaudio_impl.c")
  file(CONFIGURE OUTPUT "${miniaudio_impl}" CONTENT [=[
#define MINIAUDIO_IMPLEMENTATION
#include <miniaudio.h>
]=] @ONLY)
  add_library(bongo_cat_miniaudio_system STATIC "${miniaudio_impl}")
  target_include_directories(bongo_cat_miniaudio_system SYSTEM PUBLIC "${BONGO_CAT_MINIAUDIO_INCLUDE_DIR}")
  target_compile_definitions(bongo_cat_miniaudio_system PRIVATE MA_NO_ENCODING MA_NO_GENERATION)
  set(BONGO_CAT_MINIAUDIO_TARGET bongo_cat_miniaudio_system)
endif()
