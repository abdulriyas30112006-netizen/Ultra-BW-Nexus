#!/usr/bin/env sh
set -eu

GRADLE_VERSION="8.11.1"
GRADLE_ZIP_URL="https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip"
DIST_DIR="${HOME}/.gradle/wrapper/dists/gradle-${GRADLE_VERSION}-bin/ultra_bw"
GRADLE_BIN="${DIST_DIR}/gradle-${GRADLE_VERSION}/bin/gradle"

if [ ! -x "$GRADLE_BIN" ]; then
  mkdir -p "$DIST_DIR"
  TMP_ZIP="${DIST_DIR}/gradle.zip"
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL "$GRADLE_ZIP_URL" -o "$TMP_ZIP"
  else
    wget -q "$GRADLE_ZIP_URL" -O "$TMP_ZIP"
  fi
  unzip -qo "$TMP_ZIP" -d "$DIST_DIR"
  rm -f "$TMP_ZIP"
  chmod +x "$GRADLE_BIN"
fi

exec "$GRADLE_BIN" "$@"
