cmake_minimum_required(VERSION 3.22.1)
project(recorderx_guard LANGUAGES CXX)
add_library(recorderx_guard SHARED guard.cpp)
target_compile_features(recorderx_guard PRIVATE cxx_std_17)
target_compile_options(recorderx_guard PRIVATE
    -O2 -fvisibility=hidden -fvisibility-inlines-hidden
    -ffunction-sections -fdata-sections -fstack-protector-strong
    -D_FORTIFY_SOURCE=2 -Wall -Wextra -Werror)
target_link_options(recorderx_guard PRIVATE -Wl,--gc-sections -Wl,--exclude-libs,ALL)
