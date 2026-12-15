cmake_minimum_required(VERSION 3.22.1)
project(quick3d_importer LANGUAGES C CXX)

# Keep native code compact even in the debug APK distributed by Actions.
# --strip-all removes non-runtime symbols; JNI exports remain available.
if(ANDROID)
    add_compile_options(-Os -g0 -ffunction-sections -fdata-sections)
    add_link_options(-Wl,--gc-sections -Wl,--strip-all)
endif()

include(FetchContent)

# Android's bionic libc does not expose the glibc *64 stdio functions used by
# Assimp's bundled minizip ioapi.c. Use the portable stdio API instead.
add_compile_definitions(USE_FILE32API)

set(ASSIMP_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_ASSIMP_TOOLS OFF CACHE BOOL "" FORCE)
set(ASSIMP_INSTALL OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_ZLIB ON CACHE BOOL "" FORCE)

# Build only the importers used by Quick 3D. This avoids compiling Assimp's
# unrelated format handlers and is intended to reduce native APK size.
set(ASSIMP_BUILD_ALL_IMPORTERS_BY_DEFAULT OFF CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_GLTF_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_FBX_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_OBJ_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_COLLADA_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_STL_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_PLY_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_3DS_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_BLEND_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_OFF_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_X_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_X3D_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_MD2_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_MD3_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_MD5_IMPORTER ON CACHE BOOL "" FORCE)
set(ASSIMP_BUILD_BVH_IMPORTER ON CACHE BOOL "" FORCE)

FetchContent_Declare(assimp GIT_REPOSITORY https://github.com/assimp/assimp.git GIT_TAG v5.4.3 GIT_SHALLOW TRUE)
FetchContent_MakeAvailable(assimp)
add_library(quick3d_importer SHARED importer.cpp)
target_compile_features(quick3d_importer PRIVATE cxx_std_17)
target_link_libraries(quick3d_importer PRIVATE assimp)
