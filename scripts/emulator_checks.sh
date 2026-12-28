#!/usr/bin/env bash
set -euo pipefail
mkdir -p app/build/reports
# Preserve synthetic screenshots for diagnosis even when an assertion fails.
status=0
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.captureFixtures=true || status=$?
adb pull /sdcard/Pictures/KharchaFixtures app/build/reports/fixtures
for fixture in tracking bank-alerts bank-alerts-night messaging-default messaging-default-night bank-alerts-retry-large; do
  test -s "app/build/reports/fixtures/$fixture.png"
done
exit "$status"
