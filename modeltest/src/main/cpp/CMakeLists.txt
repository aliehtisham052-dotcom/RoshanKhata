# The model test app's native part: llama.cpp (a checked-out source tree named by LLAMA_DIR, pinned by the workflow) and the thin
# layer over it. Also configured on a computer by modeltest/native-test, so nothing Android-only stands outside the ANDROID blocks.
cmake_minimum_required(VERSION 3.22)
project(modeltest C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

if (NOT EXISTS "${LLAMA_DIR}/include/llama.h")
    message(FATAL_ERROR "LLAMA_DIR must name a llama.cpp source tree (got '${LLAMA_DIR}')")
endif ()

# docs/android.md of llama.cpp: no build-machine CPU flags, no OpenMP, no llamafile, no OpenSSL. One CPU library per kind of ARM core,
# the right one picked on the phone (GGML_BACKEND_DL + GGML_CPU_ALL_VARIANTS), as upstream's own Android example does.
set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)
foreach (off LLAMA_BUILD_COMMON LLAMA_BUILD_TESTS LLAMA_BUILD_TOOLS LLAMA_BUILD_EXAMPLES LLAMA_BUILD_SERVER LLAMA_BUILD_APP LLAMA_OPENSSL
        GGML_NATIVE GGML_OPENMP GGML_LLAMAFILE GGML_CPU_KLEIDIAI)
    set(${off} OFF CACHE BOOL "" FORCE)
endforeach ()
set(GGML_BACKEND_DL ON CACHE BOOL "" FORCE)
set(GGML_CPU_ALL_VARIANTS ON CACHE BOOL "" FORCE)

if (ANDROID)
    # 16 KB pages: the default from NDK r28 on; said here too so an older NDK cannot undo it (scripts/check_16kb.py reads the APK).
    add_link_options("-Wl,-z,max-page-size=16384" "-Wl,-z,common-page-size=16384")
endif ()

add_subdirectory("${LLAMA_DIR}" llama-build)

add_library(modeltest SHARED engine.cpp jni.cpp)
target_link_libraries(modeltest PRIVATE llama ggml ggml-base)
