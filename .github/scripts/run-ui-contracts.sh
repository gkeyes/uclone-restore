#!/usr/bin/env bash
set -euo pipefail

capture=${CAPTURE_UI_PREVIEW:-false}
gradle_args=(--no-daemon :app:connectedMinifiedTestAndroidTest)
if [[ "$capture" == true ]]; then
  # The capture suite is restricted to the one disposable CI emulator.
  [[ "${GITHUB_ACTIONS:-false}" == true ]]
  serial=$(adb devices | awk '$2 == "device" {print $1}')
  [[ "$serial" =~ ^emulator-[0-9]+$ ]]
  [[ "$(adb -e shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
  export ANDROID_SERIAL="$serial"
  gradle_args+=(-Pandroid.testInstrumentationRunnerArguments.ucloneCapturePreview=true)
fi

status=0
gradle "${gradle_args[@]}" || status=$?
if ((status != 0)); then
  adb -e logcat -d -b crash -t 250 || true
fi

if [[ "$capture" == true ]]; then
  # Pull while emulator-runner is still alive. Public Pictures on the disposable emulator
  # survives the test APK cleanup; nothing is read from the app's actual workspace.
  output="$GITHUB_WORKSPACE/app/build/outputs/ui-parity-preview"
  mkdir -p "$output"
  adb -e pull /sdcard/Pictures/UClonePreview/. "$output/" || {
    if ((status == 0)); then status=1; fi
  }
  {
    printf 'commit=%s\n' "$GITHUB_SHA"
    adb -e shell wm size
    adb -e shell wm density
    adb -e shell getprop ro.build.version.sdk
    adb -e shell settings get system font_scale
  } > "$output/EMULATOR.txt"
  for shot in 01-home 02-apps 03-app-detail 04-data-empty 05-data-list 06-backup-detail \
    07-restore-review 08-history 09-settings 10-diagnostics 11-dark-solid \
    12-home-not-started 13-apps-scrolled; do
    if [[ ! -s "$output/$shot.png" ]]; then
      printf 'Missing preview screenshot: %s\n' "$shot" >&2
      if ((status == 0)); then status=1; fi
    fi
  done
fi

exit "$status"
