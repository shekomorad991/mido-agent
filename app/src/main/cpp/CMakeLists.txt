# ميدو — جسر llama.cpp النيتف (المرحلة 2، الخطوة 1: البناء النيتف أخضر).
# حكم كلود (28 نوفمبر 2026) على استشارتي Gemini وQwen:
# - ابنِ llama.cpp من المصدر عبر add_subdirectory (المصدر بييجي وقت البناء
#   من الوسم المثبّت b12826 — شوف خطوة Clone في .github/workflows/android.yml).
# - اجبر Release حتى مع assembleDebug: AGP بيمرر CMAKE_BUILD_TYPE=Debug
#   وده بيبني ggml على -O0 ويدمّر القياس.
# - ثبّت GGML_CPU_ARM_ARCH=armv8-a: معالج Exynos 7904 هو ARMv8.0 بلا
#   dotprod أو i8mm، ومن غير التثبيت ممكن SIGILL.
cmake_minimum_required(VERSION 3.22.1)
project(llama_jni LANGUAGES C CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_BUILD_TYPE Release)            # even for assembleDebug
set(CMAKE_C_FLAGS_RELEASE   "-O3 -DNDEBUG")
set(CMAKE_CXX_FLAGS_RELEASE "-O3 -DNDEBUG")

set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_COMMON   OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS    OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER   OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS    OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL           OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP          OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE          OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE       OFF CACHE BOOL "" FORCE)
set(GGML_CPU_ARM_ARCH "armv8-a" CACHE STRING "" FORCE)

add_subdirectory(llama.cpp ${CMAKE_BINARY_DIR}/llama_build)
add_library(llamabridge SHARED llama_bridge.cpp)
target_include_directories(llamabridge PRIVATE llama.cpp/include llama.cpp/ggml/include)
target_link_libraries(llamabridge llama ggml android log)
