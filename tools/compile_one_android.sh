#!/bin/sh
# One TU: compile_one_android.sh <src> <obj>
set -u
CXX=/root/shd/android-standalone/bin/clang++
SDK=/root/shd/rexglue-sdk
GEN=/root/shd/codegen/generated/default
LOG=/root/shd/compile_android.log

CXXFLAGS="-std=c++23 -O2 -DNDEBUG -fPIC -fvisibility=hidden -ffp-contract=off -fno-strict-aliasing -march=armv8-a -gline-tables-only -DREX_HAS_VULKAN=1 -DREXGLUE_BUILD_CONFIG=\"Release\""

INCLUDES="-I$SDK/include -I$SDK/out/build/android/rexglue-sdk/include -I$GEN -I/root/shd/app-src -I$SDK/src -I$SDK/thirdparty/spdlog/include -I$SDK/thirdparty/fmt/include -I$SDK/thirdparty/simde -I$SDK/thirdparty/simde/simde -I$SDK/thirdparty/tomlplusplus/include -I$SDK/thirdparty/utfcpp/source -I$SDK/thirdparty/xxHash -I$SDK/thirdparty/imgui -I$SDK/thirdparty/sdl3/include"

# shellcheck disable=SC2086
if $CXX $CXXFLAGS $INCLUDES -c "$1" -o "$2" 2>>"$LOG"; then
  exit 0
else
  echo "FAIL: $1" >>"$LOG"
  echo "FAILED: $1" >&2
  exit 1
fi
