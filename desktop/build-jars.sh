#!/usr/bin/env bash
# Usage: build-jars.sh SmartTube.apk output-folder
# Makes the platform independent part: SmartTube's YouTube code from its APK and the desktop app on top of it.
# Needs JDK 21 and, from Ubuntu's packages, enjarify, libsmali-java, libguava-java and libasm-java.
set -euo pipefail
APK=$(realpath "$1"); mkdir -p "$2"; OUT=$(realpath "$2")
cd "$(dirname "$0")"
J=/usr/share/java
TOOLS=$J/dexlib2.jar:$J/smali-util.jar:$J/guava.jar:$J/asm.jar
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT

# JNA: native calls for the gamepad
if [ ! -f "$OUT/jna.jar" ]; then
  curl -fsSL --retry 5 -o "$WORK/jna.jar" https://raw.githubusercontent.com/java-native-access/jna/5.14.0/dist/jna.jar
  echo "34ed1e1f27fa896bca50dbc4e99cf3732967cec387a7a0d5e3486c09673fe8c6  $WORK/jna.jar" | sha256sum -c -
  mv "$WORK/jna.jar" "$OUT/jna.jar"
fi

enjarify "$APK" -f -o "$WORK/apk.jar"
mkdir "$WORK/tools" "$WORK/shims" "$WORK/app"
javac -nowarn -cp "$TOOLS" -d "$WORK/tools" tools/*.java
java -cp "$WORK/tools:$TOOLS" Merge "$APK" "$WORK/apk.jar" "$OUT/core.jar"

# Stand-ins for Android's classes
mkdir "$WORK/empty"
grep -v '^#' shims/empty.txt | while read -r PACKAGE _ TEXT; do
  NAME=$(echo "$TEXT" | grep -oE '(class|interface|enum|@interface) [A-Za-z0-9_]+' | head -1 | sed 's/.* //')
  mkdir -p "$WORK/empty/${PACKAGE//.//}"
  echo "package $PACKAGE; $TEXT" > "$WORK/empty/${PACKAGE//.//}/$NAME.java"
done
find shims "$WORK/empty" -name '*.java' > "$WORK/shims.txt"
javac -nowarn -encoding UTF-8 -d "$WORK/shims" "@$WORK/shims.txt"
jar cf "$OUT/android.jar" -C "$WORK/shims" .

# Android calls that are new in this SmartTube version may need another stand-in
java -cp "$WORK/tools:$TOOLS" Check "$OUT/core.jar" "$WORK/shims" 2>/dev/null | sed 's/  <- .*//' | LC_ALL=C sort > "$WORK/missing.txt"
if [ "${UPDATE_KNOWN:-}" = 1 ]; then cp "$WORK/missing.txt" tools/known-missing.txt; fi
LC_ALL=C comm -13 tools/known-missing.txt "$WORK/missing.txt" | while read -r CALL; do echo "::warning::New Android call without a stand-in: $CALL"; done

find src -name '*.java' > "$WORK/src.txt"
javac -nowarn -encoding UTF-8 --release 21 -cp "$OUT/core.jar:$OUT/android.jar:$OUT/jna.jar" -d "$WORK/app" "@$WORK/src.txt"
cp res/* "$WORK/app/"
jar cf "$OUT/smarttube-desktop.jar" -C "$WORK/app" .
ls -l "$OUT"
