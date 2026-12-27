#!/usr/bin/env bash
set -euo pipefail
./gradlew connectedDebugAndroidTest
mkdir -p app/build/reports/fixtures
adb exec-out run-as np.kharcha tar -cf - -C files/fixtures . | tar -xf - -C app/build/reports/fixtures
test -s app/build/reports/fixtures/tracking.png
