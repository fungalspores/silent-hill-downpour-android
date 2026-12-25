#!/bin/sh
# JVM tests of the launcher's pure logic (no device, no JUnit): GdfxExtractor, TomlEditor, Io,
# XdbfAchievements (with -Dshd.xdbf=/path/to/exported/title.xdbf), DriverRepository helpers.
# Usage: sh tools/test.sh   (env: SHD_ROOT, ANDROID_TOOLS, JAVA_TOOL_OPTIONS=-Dshd.xdbf=...)
set -e
ROOT=${SHD_ROOT:-/root/shd}
PLATFORM=${SHD_PLATFORM:-/root/android-tools/platforms/android-35/android.jar}
SRC=$ROOT/launcher-src
OUT=$(mktemp -d)
# DriverRepository shows localized hints -> needs the generated R (build.py apk step 1)
R_JAVA=$(find $ROOT/apk-build/gen -name 'R.java' 2>/dev/null | head -1)
if [ -n "$R_JAVA" ]; then EXTRA="$R_JAVA $SRC/com/fspores/downpour/drivers/DriverRepository.java $SRC/tests/com/fspores/downpour/drivers/DriverRepositoryPureTest.java";
else echo "note: no apk-build/gen/R.java, DriverRepository helpers not tested"; EXTRA=""; fi
javac -source 17 -target 17 -nowarn \
  -classpath "$SRC/tests/stubs:$PLATFORM" -d "$OUT" \
  $SRC/com/fspores/downpour/core/Io.java \
  $SRC/com/fspores/downpour/core/Log.java \
  $SRC/com/fspores/downpour/core/TomlEditor.java \
  $SRC/com/fspores/downpour/core/GdfxExtractor.java \
  $SRC/com/fspores/downpour/core/NotAnIsoException.java \
  $SRC/com/fspores/downpour/core/NoSpaceException.java \
  $SRC/com/fspores/downpour/achievements/XdbfAchievements.java \
  $(find $SRC/tests -name '*.java' 2>/dev/null) $EXTRA
java -cp "$OUT:$SRC/tests/stubs:$PLATFORM" com.fspores.downpour.tests.All
rm -rf "$OUT"
