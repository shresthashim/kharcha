#!/usr/bin/env bash
set -euo pipefail
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.captureFixtures=true
mkdir -p app/build/reports
adb pull /sdcard/Pictures/KharchaFixtures app/build/reports/fixtures
test -s app/build/reports/fixtures/tracking.png
