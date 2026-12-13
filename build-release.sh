#!/usr/bin/env bash
set -euo pipefail

echo "Verifying Gradle unit tests..."
./gradlew testDebugUnitTest

echo "Building release APK..."
./gradlew assembleRelease

echo "Building signed Android App Bundle (AAB)..."
./gradlew bundleRelease

echo "Done! Outputs:"
echo "  APK: app/build/outputs/apk/release/app-release.apk"
echo "  AAB: app/build/outputs/bundle/release/app-release.aab"
