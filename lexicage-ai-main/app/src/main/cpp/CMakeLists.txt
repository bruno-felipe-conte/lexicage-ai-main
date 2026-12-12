cmake_minimum_required(VERSION 3.22.1)
project("llama_android")

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)

# Diretório de saída das .so definido pelo AGP (obj/<abi>). O llama.cpp sobrescreve
# CMAKE_LIBRARY_OUTPUT_DIRECTORY no escopo dele, então guardamos o valor original para
# garantir que libllama.so / libggml*.so / libggml-cpu-*.so sejam empacotadas no APK.
set(LEXICAGE_JNI_OUTPUT_DIR "${CMAKE_LIBRARY_OUTPUT_DIRECTORY}")

# Builds Release (app release: -DCMAKE_BUILD_TYPE=Release via build.gradle.kts) já usam
# -O3 -DNDEBUG do CMAKE_<LANG>_FLAGS_RELEASE. Para os demais (Debug), força otimização máxima
# para evitar queda de 5x-8x na velocidade de inferência GGUF on-device (E30 / v2.1.0).
if(NOT CMAKE_BUILD_TYPE STREQUAL "Release")
    add_compile_options(-O3 -DNDEBUG)
endif()

# Desativa binários, ferramentas e backends desnecessários para a biblioteca JNI Android
set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_APP OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_MTMD OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)

# P1 (variante segura): backends ggml como bibliotecas dinâmicas + todas as variantes de CPU.
# Em runtime ggml_backend_load_all_from_path(nativeLibraryDir) escolhe a melhor variante
# suportada pelo SoC (armv8.0 / dotprod / fp16 / i8mm / sve2 / sme), sem SIGILL em A53/A73.
# GGML_CPU_REPACK permanece no padrão (ON).
set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)
set(GGML_BACKEND_DL ON CACHE BOOL "" FORCE)

if(ANDROID_ABI STREQUAL "arm64-v8a")
    # GGML_CPU_ARM_ARCH é incompatível com GGML_CPU_ALL_VARIANTS (limpa valor antigo do cache).
    set(GGML_CPU_ARM_ARCH "" CACHE STRING "" FORCE)
    set(GGML_CPU_ALL_VARIANTS ON CACHE BOOL "" FORCE)
else()
    # x86_64 (emulador): uma única libggml-cpu.so baseline, como antes.
    set(GGML_CPU_ALL_VARIANTS OFF CACHE BOOL "" FORCE)
endif()

# P16(b): backend OpenCL (Adreno) opt-in via -Plexicage.opencl=true (passa -DGGML_OPENCL=ON).
# Requer cabeçalhos OpenCL + libOpenCL.so (ICD loader) no sysroot do NDK e Python3.
# Somente arm64-v8a; demais ABIs permanecem CPU-only.
if(GGML_OPENCL AND NOT ANDROID_ABI STREQUAL "arm64-v8a")
    message(STATUS "LexiCage: GGML_OPENCL desativado para ${ANDROID_ABI} (somente arm64-v8a).")
    set(GGML_OPENCL OFF CACHE BOOL "" FORCE)
endif()

# Inclui os fontes do llama.cpp (com suporte a Qwen3, Gemma3, Llama3, etc.)
add_subdirectory(llama.cpp)

# Garante que todas as bibliotecas compartilhadas/módulos do ggml/llama sejam gravados no
# diretório que o AGP empacota (jniLibs do APK).
if(LEXICAGE_JNI_OUTPUT_DIR)
    set(_lexicage_native_targets llama ggml ggml-base ${GGML_AVAILABLE_BACKENDS})
    list(REMOVE_DUPLICATES _lexicage_native_targets)
    foreach(_lexicage_target IN LISTS _lexicage_native_targets)
        if(TARGET ${_lexicage_target})
            set_target_properties(${_lexicage_target} PROPERTIES
                LIBRARY_OUTPUT_DIRECTORY "${LEXICAGE_JNI_OUTPUT_DIR}"
            )
        endif()
    endforeach()
endif()

# Biblioteca compartilhada JNI para o Android
add_library(llama_android SHARED
    llama_android_jni.cpp
)

target_include_directories(llama_android PRIVATE
    llama.cpp/include
    llama.cpp/ggml/include
)

if(GGML_OPENCL)
    target_compile_definitions(llama_android PRIVATE LEXICAGE_HAS_OPENCL=1)
endif()

# #18: higiene de build somente no wrapper JNI. Os símbolos JNIEXPORT continuam visíveis
# (JNIEXPORT = __attribute__((visibility("default")))).
target_compile_options(llama_android PRIVATE
    -fvisibility=hidden
    -fvisibility-inlines-hidden
    -ffunction-sections
    -fdata-sections
)
target_link_options(llama_android PRIVATE
    -Wl,--gc-sections
    # Alinhamento de página de 16 KB (Play Store, targetSdk 35+). Redundante no NDK r28+, explícito por segurança.
    -Wl,-z,max-page-size=16384
)

target_link_libraries(llama_android
    llama
    ggml
    ggml-base
    android
    log
    dl
)
