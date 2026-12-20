#!/bin/sh
# SHD (Silent Hill: Downpour) game library — Android arm64 API 30 compile driver.
# Resumable: skips .o newer than its .cpp. Objects: /root/shd/android-game-obj/
# Log: /root/shd/compile_android.log
# Usage: compile_android.sh [jobs]   (default 4; drop to 2 on OOM)
set -u

JOBS=${1:-4}
GEN=/root/shd/codegen/generated/default
SDK=/root/shd/rexglue-sdk
OBJ=/root/shd/android-game-obj
LOG=/root/shd/compile_android.log
LIST=$(mktemp)

mkdir -p "$OBJ"
: > "$LIST"

for src in "$GEN"/shd_recomp.*.cpp "$GEN"/shd_init.cpp "$GEN"/shd_register.cpp \
           /root/shd/app-src/main.cpp \
           "$SDK"/src/ui/windowed_app_main_sdl.cpp \
           "$SDK"/src/ui/rex_app.cpp; do
  base=$(basename "$src" .cpp)
  case "$base" in
    main) obj="$OBJ/shd_main.o" ;;
    windowed_app_main_sdl|rex_app) obj="$OBJ/ui_$base.o" ;;
    *) obj="$OBJ/$base.o" ;;
  esac
  if [ -f "$obj" ] && [ "$obj" -nt "$src" ]; then continue; fi
  printf '%s %s\n' "$src" "$obj" >> "$LIST"
done

total=$(wc -l < "$LIST")
echo "=== compile_android.sh: $total TUs to build, -j$JOBS, start $(date)" >> "$LOG"

rc=0
if [ "$total" -gt 0 ]; then
  xargs -P "$JOBS" -n 2 /bin/sh /root/shd/compile_one_android.sh < "$LIST"
  rc=$?
fi

rm -f "$LIST"
n_obj=$(ls "$OBJ" 2>/dev/null | wc -l)
echo "=== compile_android.sh: objects present: $n_obj (expect 328), end $(date), rc=$rc" >> "$LOG"
echo "objects: $n_obj/328, rc=$rc"
exit $rc
