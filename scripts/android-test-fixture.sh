#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if ! command -v ffmpeg >/dev/null; then sudo apt-get update -qq; sudo apt-get install -y -qq ffmpeg; fi
mkdir -p android/test-assets
ffmpeg -v error -y -f lavfi -i testsrc2=size=640x480:rate=15 -f lavfi -i sine=sample_rate=48000 -t 6 -c:v libx264 -preset ultrafast -g 15 -pix_fmt yuv420p -c:a aac -threads 2 android/test-assets/fixture.mp4

ffmpeg -v error -y -f lavfi -i testsrc2=size=480x640:rate=15 -t 3 -c:v libx264 -preset ultrafast -g 15 -pix_fmt yuv420p -threads 2 android/test-assets/portrait.mp4
