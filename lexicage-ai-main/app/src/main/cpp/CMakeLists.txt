cmake_minimum_required(VERSION 3.22.1)
project("llama_android")

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)

# Força otimização máxima (-O3 -DNDEBUG) mesmo em builds debug para evitar
# queda de 5x-8x na velocidade de inferência GGUF on-device (E30 / v2.1.0)
add_compile_options(-O3 -DNDEBUG)

# Desativa binários, ferramentas e backends desnecessários para a biblioteca JNI Android
set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_APP OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_MTMD OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_BACKEND_DL OFF CACHE BOOL "" FORCE)

if(ANDROID_ABI STREQUAL "arm64-v8a")
    set(GGML_CPU_ARM_ARCH "armv8-a" CACHE STRING "" FORCE)
endif()

# Inclui os fontes do llama.cpp v1.0.0 (com suporte a Qwen3, Gemma3, Llama3, etc.)
add_subdirectory(llama.cpp)

# Biblioteca compartilhada JNI para o Android
add_library(llama_android SHARED
    llama_android_jni.cpp
)

target_include_directories(llama_android PRIVATE
    llama.cpp/include
    llama.cpp/ggml/include
)

target_link_libraries(llama_android
    llama
    ggml
    android
    log
)
