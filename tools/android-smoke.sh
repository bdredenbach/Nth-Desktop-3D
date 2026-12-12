#!/bin/sh
# Each CI suite uses a fresh emulator. Preserve diagnostics before the next suite.
# Leave memory for the emulator and its software GPU during rotation.
nth_gradle() { ./gradlew --no-daemon --max-workers=2 -Dorg.gradle.jvmargs=-Xmx1024m "$@"; }
nth_suite=${1:-full}
case "$nth_suite" in workspace|polish|core|settings|widgets|crystal|interaction|anchors|realism|scene_saver|folders|presets|cards|placement|packs|drawer|adaptive|live|nota|nota_device|nota_offline|nota_novice|nota_intermediate|nota_threads_novice|nota_threads_intermediate|setup_consent|full) ;; *) exit 2 ;; esac
nth_output="app/build/native-verification/$nth_suite"
nth_capture_dir=
case "$nth_suite" in
    nota|crystal|cards|folders|adaptive|drawer|widgets) nth_capture_dir="files/$nth_suite-ui-captures" ;;
esac
mkdir -p "$nth_output"
adb shell wm size 540x1200
adb shell wm density 210
if [ "${NTH_PREBUILT_SMOKE:-0}" != 1 ]; then
    nth_gradle :widgetfixture:assembleDebug :app:assembleDebug :app:assembleRelease :app:assembleDiscoverTest :app:assembleGoogle :app:assembleDebugAndroidTest -PnthCompatibilitySigning=true || exit $?
fi
adb install -r widgetfixture/build/outputs/apk/debug/widgetfixture-debug.apk || exit $?
if [ "$nth_suite" = workspace ]; then
    adb install -r app/build/outputs/apk/release/app-release.apk || exit $?
else
    adb install -r -t app/build/outputs/apk/debug/app-debug.apk || exit $?
fi
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk || exit $?
# Package installs can finish while a cold image is still delivering boot and replacement
# broadcasts to System UI, Settings and the fixture. Let Android finish that work before input.
timeout 55s adb shell am wait-for-broadcast-idle > "$nth_output/boot-readiness.txt" 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
nth_smoke_status=0
if [ "$nth_suite" = workspace ]; then
    for nth_phase in compat_seed compat_normal compat_discover compat_google compat_normal; do
        case "$nth_phase" in
            compat_normal) adb install -r app/build/outputs/apk/release/app-release.apk || { nth_smoke_status=1; break; } ;;
            compat_google) adb install -r app/build/outputs/apk/google/app-google.apk || { nth_smoke_status=1; break; } ;;
            compat_discover) adb install -r app/build/outputs/apk/discoverTest/app-discoverTest.apk || { nth_smoke_status=1; break; } ;;
        esac
        timeout 30s adb shell am instrument -w -e phase "$nth_phase" com.nth.desktop3d.test/com.nth.desktop3d.test.SmokeInstrumentation > app/build/replacement-check.log 2>&1
        nth_instrument_status=$?
        cat app/build/replacement-check.log
        if [ "$nth_instrument_status" -ne 0 ] || ! grep -Fq 'OK (in-place replacement' app/build/replacement-check.log; then nth_smoke_status=1; break; fi
    done
fi
if [ "$nth_smoke_status" -eq 0 ]; then
    # Reset only this disposable emulator's installed application data.
    adb shell pm clear com.nth.desktop3d || exit $?
    # Preserve the last messages even if the emulator disconnects before cleanup.
    adb logcat -c
    adb logcat -v threadtime > "$nth_output/logcat.txt" 2>&1 &
    nth_logcat_pid=$!
    trap 'kill "$nth_logcat_pid" 2>/dev/null || true' EXIT INT TERM
    if [ "$nth_suite" = workspace ]; then adb install -r -t app/build/outputs/apk/debug/app-debug.apk || exit $?; fi
    nth_phase="$nth_suite"
    nth_timeout=8m
    if [ "$nth_suite" = full ]; then nth_timeout=14m; fi
    # Run the same test component against the debug target. Keep Gradle and UTP out of the running AVD.
    set -- -e phase "$nth_phase"
    if [ -n "$nth_capture_dir" ]; then
        # Keep UI evidence accessible even on images with restricted shared storage.
        set -- "$@" -e additionalTestOutputDir "/data/user/0/com.nth.desktop3d/$nth_capture_dir"
    fi
    if [ "$nth_suite" = scene_saver ]; then
        adb shell dumpsys battery unplug && adb shell cmd power set-mode 1 || exit 1
    fi
    timeout "$nth_timeout" adb shell am instrument -w -r "$@" com.nth.desktop3d.test/com.nth.desktop3d.test.SmokeInstrumentation > "$nth_output/instrumentation.log" 2>&1
    nth_smoke_status=$?
    echo "Instrumentation $nth_phase process exit $nth_smoke_status"
    if [ "$nth_suite" = scene_saver ]; then
        adb shell cmd power set-mode 0
        adb shell dumpsys battery reset
    fi
    cat "$nth_output/instrumentation.log"
    if ! grep -Fq 'OK (' "$nth_output/instrumentation.log" || ! grep -Eq '^INSTRUMENTATION_CODE: -1' "$nth_output/instrumentation.log"; then nth_smoke_status=1; fi
fi
# Exercise the launcher without any usable network on the disposable device-help AVD.
if [ "$nth_suite" = nota_device ] && [ "$nth_smoke_status" -eq 0 ]; then
    adb shell cmd connectivity airplane-mode enable && adb shell svc wifi disable && adb shell svc data disable || exit 1
    for nth_phase in nota_disconnected nota_restart; do
        adb shell am force-stop com.nth.desktop3d || exit 1
        nth_phase_log="$nth_output/$nth_phase.log"
        if ! timeout 4m adb shell am instrument -w -r -e phase "$nth_phase" com.nth.desktop3d.test/com.nth.desktop3d.test.SmokeInstrumentation > "$nth_phase_log" 2>&1 ||
            ! grep -Fq 'OK (' "$nth_phase_log" || ! grep -Eq '^INSTRUMENTATION_CODE: -1' "$nth_phase_log"; then
            cat "$nth_phase_log"
            nth_smoke_status=1
            break
        fi
    done
fi
for nth_directory in app/build/reports/androidTests app/build/outputs/androidTest-results app/build/outputs/connected_android_test_additional_output; do
    if [ -d "$nth_directory" ]; then cp -R "$nth_directory" "$nth_output/"; fi
done
mkdir -p "$nth_output/screenshots"
if [ -n "$nth_capture_dir" ]; then
    adb exec-out run-as com.nth.desktop3d tar -C "$nth_capture_dir" -cf - . |
        tar -C "$nth_output/screenshots" -xf - || true
fi
timeout 15s adb pull /sdcard/Android/data/com.nth.desktop3d/files/verification "$nth_output/screenshots" 2>/dev/null || true
timeout 15s adb pull /sdcard/Android/media/com.nth.desktop3d/additional_test_output "$nth_output/screenshots" 2>/dev/null || true
if [ "$nth_smoke_status" -ne 0 ]; then
    timeout 8s adb shell dumpsys activity lastanr > "$nth_output/last-anr.txt" 2>&1 || true
    timeout 15s adb shell dumpsys activity exit-info com.nth.desktop3d > "$nth_output/exit-info.txt" 2>&1 || true
    timeout 15s adb shell dumpsys dropbox --print data_app_anr > "$nth_output/app-anr-traces.txt" 2>&1 || true
fi
if [ "$nth_smoke_status" -ne 0 ]; then timeout 10s adb exec-out screencap -p > "$nth_output/screenshots/timeout-or-failure.png" || true; fi
timeout 15s adb logcat -d > "$nth_output/logcat-tail.txt" || true
if [ "$nth_smoke_status" -ne 0 ]; then
    for nth_report in app/build/outputs/androidTest-results/connected/debug/*.xml app/build/outputs/androidTest-results/connected/debug/*/*.xml; do
        if [ -f "$nth_report" ]; then cat "$nth_report"; fi
    done
    tail -n 160 "$nth_output/logcat-tail.txt"
    free -m > "$nth_output/host-memory.txt"
    ps -eo pid,rss,comm --sort=-rss | head -20 > "$nth_output/host-processes.txt"
    sudo dmesg | tail -80 > "$nth_output/host-kernel.txt" 2>/dev/null || true
fi
exit "$nth_smoke_status"
