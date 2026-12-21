#!/usr/bin/env sh
set -eu
GRADLE_VERSION="8.8"
BOOTSTRAP_ROOT="${GRADLE_USER_HOME:-$HOME/.gradle}/imperio-bootstrap"
GRADLE_HOME="$BOOTSTRAP_ROOT/gradle-$GRADLE_VERSION"
if [ ! -x "$GRADLE_HOME/bin/gradle" ]; then
  mkdir -p "$BOOTSTRAP_ROOT"
  ZIP_PATH="${TMPDIR:-/tmp}/gradle-$GRADLE_VERSION-bin.zip"
  curl -fL "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$ZIP_PATH"
  unzip -q -o "$ZIP_PATH" -d "$BOOTSTRAP_ROOT"
fi
exec "$GRADLE_HOME/bin/gradle" "$@"
