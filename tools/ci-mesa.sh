#!/bin/bash
set -eu
Xvfb :99 -screen 0 1280x800x24 -nolisten tcp > "$RUNNER_TEMP/nth-xvfb.log" 2>&1 &
nth_xvfb_pid=$!
for attempt in {1..20}; do
  if [ -S /tmp/.X11-unix/X99 ]; then break; fi
  kill -0 "$nth_xvfb_pid" || { cat "$RUNNER_TEMP/nth-xvfb.log"; exit 1; }
  sleep 1
done
test -S /tmp/.X11-unix/X99
echo "DISPLAY=:99" >> "$GITHUB_ENV"
echo "LIBGL_ALWAYS_SOFTWARE=1" >> "$GITHUB_ENV"
echo "NTH_AVD_GPU=host" >> "$GITHUB_ENV"
