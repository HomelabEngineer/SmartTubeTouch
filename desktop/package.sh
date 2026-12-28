#!/usr/bin/env bash
# Usage: package.sh windows|linux version jars-folder output-folder
# Adds Java, mpv, yt-dlp and deno to the jars. Run it on the system it's for (Git Bash on Windows). Needs JDK 21, on Windows also Inno Setup.
# MPV, YTDLP, DENO: the release tags to take, the newest ones by default.
set -euo pipefail
OS=$1; VERSION=$2; JARS=$(realpath "$3"); mkdir -p "$4"; OUT=$(realpath "$4")
cd "$(dirname "$0")"
HERE=$PWD
WORK=$(mktemp -d)
NAME="SmartTube Desktop"

latest() { gh api "repos/$1/releases/latest" --jq .tag_name; }
get() { echo "Downloading $2"; curl -fsSL --retry 5 -o "$1" "$2"; }
checked() { # file, sha256
  echo "$2 *$1" | sha256sum -c -
}
# file, repository, tag, file with the sums
published() {
  local base; base=$(basename "$1")
  get "$WORK/sums.txt" "https://github.com/$2/releases/download/$3/$4"
  checked "$1" "$(tr -d '\r' < "$WORK/sums.txt" | awk -v n="$base" '$2 == n || $2 == "*" n || (tolower($1) == "hash" && $3 != "") { print tolower($2 == n || $2 == "*" n ? $1 : $3); exit }')"
}

mkdir "$WORK/tools"
YTDLP=${YTDLP:-$(latest yt-dlp/yt-dlp)}
DENO=${DENO:-$(latest denoland/deno)}

if [ "$OS" = windows ]; then
  MPV=${MPV:-$(latest shinchiro/mpv-winbuild-cmake)}
  MPV_FILE=${MPV_FILE:-$(gh api "repos/shinchiro/mpv-winbuild-cmake/releases/tags/$MPV" --jq '.assets[].name' | grep -E '^mpv-x86_64-[0-9]+-git-[0-9a-f]+[.]7z$' | head -1)}
  get "$WORK/mpv.7z" "https://github.com/shinchiro/mpv-winbuild-cmake/releases/download/$MPV/$MPV_FILE"
  7z x -y -o"$WORK/mpv" "$WORK/mpv.7z" > /dev/null
  mkdir "$WORK/tools/mpv"
  cp "$WORK/mpv/mpv.exe" "$WORK/tools/mpv/"
  find "$WORK/mpv" -maxdepth 1 -name '*.dll' -exec cp {} "$WORK/tools/mpv/" \;
  get "$WORK/sdl.zip" https://github.com/libsdl-org/SDL/releases/download/release-2.30.9/SDL2-2.30.9-win32-x64.zip
  checked "$WORK/sdl.zip" 42405cc9ca65d520f23bc62d99edcf836738426917cd1aa7a3c5f17bcaa95cbd
  7z e -y -o"$WORK/tools" "$WORK/sdl.zip" SDL2.dll > /dev/null
  YTDLP_FILE=yt-dlp.exe; DENO_FILE=deno-x86_64-pc-windows-msvc.zip; ICON=icon.ico
  MODULES=,jdk.crypto.mscapi # random numbers of Windows
else
  if [ -z "${MPV:-}" ]; then MPV=$(latest pkgforge-dev/mpv-AppImage); fi
  MPV_FILE=${MPV_FILE:-$(gh api "repos/pkgforge-dev/mpv-AppImage/releases/tags/${MPV//@/%40}" --jq '.assets[].name' | grep -E 'x86_64[.]AppImage$' | head -1)}
  get "$WORK/mpv.AppImage" "https://github.com/pkgforge-dev/mpv-AppImage/releases/download/${MPV//@/%40}/$MPV_FILE"
  chmod +x "$WORK/mpv.AppImage"
  (cd "$WORK" && ./mpv.AppImage --appimage-extract > /dev/null)
  mv "$(dirname "$(find "$WORK" -maxdepth 2 -name AppRun | head -1)")" "$WORK/tools/mpv"
  YTDLP_FILE=yt-dlp_linux; DENO_FILE=deno-x86_64-unknown-linux-gnu.zip; ICON=icon.png
  MODULES=
fi

get "$WORK/$YTDLP_FILE" "https://github.com/yt-dlp/yt-dlp/releases/download/$YTDLP/$YTDLP_FILE"
published "$WORK/$YTDLP_FILE" yt-dlp/yt-dlp "$YTDLP" SHA2-256SUMS
get "$WORK/$DENO_FILE" "https://github.com/denoland/deno/releases/download/$DENO/$DENO_FILE"
published "$WORK/$DENO_FILE" denoland/deno "$DENO" "$DENO_FILE.sha256sum"
if [ "$OS" = windows ]; then
  mv "$WORK/$YTDLP_FILE" "$WORK/tools/yt-dlp.exe"
  7z e -y -o"$WORK/tools" "$WORK/$DENO_FILE" > /dev/null
else
  mv "$WORK/$YTDLP_FILE" "$WORK/tools/yt-dlp"
  unzip -q "$WORK/$DENO_FILE" -d "$WORK/tools"
  chmod +x "$WORK/tools/yt-dlp" "$WORK/tools/deno"
fi

# The app with its own Java
NUMBER=$(echo "$VERSION" | sed -E 's/^([0-9]+)[.]([0-9]+)-desktop([0-9]+)$/\1.\2.\3/')
jpackage --type app-image --name "$NAME" --app-version "$NUMBER" --vendor "SmartTube Desktop" --description "SmartTube for Windows and Linux (unofficial)" \
  --icon "package/$ICON" \
  --input "$JARS" --main-jar smarttube-desktop.jar --main-class app.smarttube.desktop.Main \
  --add-modules java.base,java.desktop,java.logging,java.management,java.naming,java.net.http,java.sql,java.xml,jdk.crypto.ec,jdk.unsupported,jdk.localedata$MODULES \
  --jlink-options "--strip-debug --no-header-files --no-man-pages" \
  --java-options "-Dsmarttube.version=$VERSION" --java-options '-Dsmarttube.bundled=$ROOTDIR/tools' \
  --java-options -Xmx768m --java-options -XX:+UseSerialGC --java-options -Dfile.encoding=UTF-8 \
  --dest "$WORK/image"
APP="$WORK/image/$NAME"
mv "$WORK/tools" "$APP/tools"
cp ../LICENSE "$APP/LICENSE.txt"
cp THIRD-PARTY.md "$APP/THIRD-PARTY.txt"

if [ "$OS" = windows ]; then
  (cd "$WORK/image" && 7z a -bd -mx=5 "$OUT/SmartTubeDesktop_${VERSION}_windows-portable.zip" "$NAME" > /dev/null)
  ISCC=${ISCC:-$(command -v iscc || echo "/c/Program Files (x86)/Inno Setup 6/ISCC.exe")}
  MSYS_NO_PATHCONV=1 "$ISCC" /Qp "/DAppVersion=$VERSION" "/DNumber=$NUMBER" "/DSource=$(cygpath -w "$APP")" "/DOut=$(cygpath -w "$OUT")" "$(cygpath -w "$HERE/package/installer.iss")"
else
  cp package/AppRun package/smarttube-desktop.desktop "$APP/"
  cp package/icon.png "$APP/smarttube-desktop.png"
  chmod +x "$APP/AppRun"
  get "$WORK/appimagetool" https://github.com/AppImage/appimagetool/releases/download/1.9.1/appimagetool-x86_64.AppImage
  chmod +x "$WORK/appimagetool"
  ARCH=x86_64 APPIMAGE_EXTRACT_AND_RUN=1 "$WORK/appimagetool" --no-appstream "$APP" "$OUT/SmartTubeDesktop_${VERSION}_linux-x86_64.AppImage"
fi

# For the self test
rm -rf "$OUT/app"
mv "$APP" "$OUT/app"
{ echo "mpv $MPV"; echo "yt-dlp $YTDLP"; echo "deno $DENO"; } > "$OUT/tools-$OS.txt"
rm -rf "$WORK"
ls -l "$OUT"
