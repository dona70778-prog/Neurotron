# Avvia in Developer PowerShell x64 di Visual Studio con CMake, Git e Ninja nel PATH.
param([Parameter(Mandatory)][string]$Native,[Parameter(Mandatory)][string]$Sdk)
$ErrorActionPreference='Stop'
$PSNativeCommandUseErrorActionPreference=$true
$src=Join-Path $Native 'llama'
$rev='bc098c3cf0aac93e57e9bda9d95e2456acf88894'
if(!(Test-Path $src)){
 git clone --branch b5401 --depth 1 https://github.com/ggml-org/llama.cpp.git $src
}
if((git -C $src rev-parse HEAD) -ne $rev){throw 'Revisione llama.cpp inattesa'}
$common=@('-S',$src,'-G','Ninja','-DCMAKE_BUILD_TYPE=Release','-DBUILD_SHARED_LIBS=OFF','-DGGML_NATIVE=OFF','-DLLAMA_BUILD_TESTS=OFF','-DLLAMA_CURL=OFF')
cmake @common -B "$Native/optimized" -DCMAKE_SYSTEM_NAME=Windows -DCMAKE_SYSTEM_PROCESSOR=AMD64 -DGGML_AVX=ON -DGGML_AVX2=ON -DGGML_FMA=ON -DGGML_F16C=ON -DGGML_SSE42=ON -DLLAMA_BUILD_SERVER=ON
cmake --build "$Native/optimized" --target llama-server -j 5
cmake @common -B "$Native/arm" "-DCMAKE_TOOLCHAIN_FILE=$Sdk/ndk/28.2.13676358/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DCMAKE_POSITION_INDEPENDENT_CODE=ON -DGGML_OPENMP=OFF -DLLAMA_BUILD_EXAMPLES=OFF -DLLAMA_BUILD_COMMON=OFF
cmake --build "$Native/arm" --target llama -j 5
