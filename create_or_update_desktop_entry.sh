#!/bin/bash

# Builds AudioClipper and installs it for the current user only: no sudo, no
# package installation, nothing outside the home directory.
#
#   jar     ~/.local/share/audio-clipper/
#   icon    ~/.local/share/icons/hicolor/scalable/apps/AudioClipper.svg
#   menu    ~/.local/share/applications/AudioClipper.desktop
#
# The application needs ffmpeg on the PATH; the script only warns when it is
# missing.
#
# Author: Claude/bentzn

set -e

APP_NAME="AudioClipper"
JAR_VERSION="0.1.0"
JAR_NAME="audio-clipper-$JAR_VERSION.jar"
APP_COMMENT="Clip MP3 and MP4 audio to length, save as MP3"
APP_CATEGORIES="AudioVideo;Audio;"

INSTALL_DIR="$HOME/.local/share/audio-clipper"
ICON_BASE="$HOME/.local/share/icons/hicolor"
ICON_DIR="$ICON_BASE/scalable/apps"
DESKTOP_DIR="$HOME/.local/share/applications"
DESKTOP_FILE="$DESKTOP_DIR/$APP_NAME.desktop"

if [ "$(id -u)" -eq 0 ]; then
    echo "Error: run this script as your own user, not as root."
    exit 1
fi

cd "$(dirname "$0")"
mvn clean package

JAR_SOURCE="target/$JAR_NAME"
ICON_SOURCE="resources/icon.svg"

if [ ! -f "$JAR_SOURCE" ]; then
    echo "Error: $JAR_SOURCE not found."
    exit 1
fi

mkdir -p "$INSTALL_DIR" "$ICON_DIR" "$DESKTOP_DIR"

install -m 644 "$JAR_SOURCE" "$INSTALL_DIR/$JAR_NAME"
(cd "$INSTALL_DIR" && sha256sum "$JAR_NAME" > "$JAR_NAME.sha256")
install -m 644 "$ICON_SOURCE" "$ICON_DIR/$APP_NAME.svg"

cat > "$DESKTOP_FILE" << EOF
[Desktop Entry]
Version=1.0
Type=Application
Name=$APP_NAME
Comment=$APP_COMMENT
Exec=java -jar "$INSTALL_DIR/$JAR_NAME" %f
Icon=$APP_NAME
Terminal=false
Categories=$APP_CATEGORIES
MimeType=audio/mpeg;video/mp4;
StartupWMClass=$APP_NAME
EOF
chmod 644 "$DESKTOP_FILE"

command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database "$DESKTOP_DIR" || true
command -v gtk-update-icon-cache >/dev/null 2>&1 && gtk-update-icon-cache -f -t "$ICON_BASE" >/dev/null 2>&1 || true

echo "Installed $INSTALL_DIR/$JAR_NAME"
cat "$INSTALL_DIR/$JAR_NAME.sha256"
echo "Desktop entry: $DESKTOP_FILE"

if ! command -v ffmpeg >/dev/null 2>&1; then
    echo "Warning: ffmpeg is not on the PATH. AudioClipper cannot open files without it: sudo apt install ffmpeg"
fi
