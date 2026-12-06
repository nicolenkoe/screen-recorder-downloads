#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
GRADLE_DIR="$PWD/build/gradle"
if [[ ! -x "$GRADLE_DIR/gradle-8.9/bin/gradle" ]]; then
 mkdir -p "$GRADLE_DIR"
 curl -fL --retry 3 https://services.gradle.org/distributions/gradle-8.9-bin.zip -o "$GRADLE_DIR/gradle.zip"
 printf '%s  %s\n' d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab "$GRADLE_DIR/gradle.zip" | sha256sum -c -
 unzip -q -o "$GRADLE_DIR/gradle.zip" -d "$GRADLE_DIR"
fi
exec "$GRADLE_DIR/gradle-8.9/bin/gradle" --no-daemon "$@"
