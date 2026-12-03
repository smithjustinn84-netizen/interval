#!/usr/bin/env bash
# Measures the frames the app draws over one stretch: clears the device's frame statistics, waits while the
# stretch is driven (by hand, by an agent, or by the command given), then prints how many frames were drawn,
# the janky share, and the 50th, 90th and 99th percentile frame times. Put the app on the screen to measure first.
#
#   tools/perf_frames.sh                      # 60 seconds on the one phone on USB, else the one device attached
#   tools/perf_frames.sh -t 30 -l "Paused"    # 30 seconds, the row labelled
#   tools/perf_frames.sh -s emulator-5554     # a device by its serial (or ANDROID_SERIAL)
#   tools/perf_frames.sh -t 60 -- adb shell input swipe 540 1800 540 600 400
#                                             # the command run over and over until the time is up
#
# One line a run, tab-separated: label, frames, janky %, p50, p90, p99 (ms). An emulator's times mean little on
# their own; compare a before and an after on the same device and build (docs/archive/sprint-performance.md).
set -euo pipefail

PACKAGE=dev.justinsmith.interval
serial="${ANDROID_SERIAL:-}"
seconds=60
label=stretch

while [[ $# -gt 0 ]]; do
  case "$1" in
    -s) serial=$2; shift 2 ;;
    -t) seconds=$2; shift 2 ;;
    -l) label=$2; shift 2 ;;
    --) shift; break ;;
    *) echo "Unknown option: $1" >&2; exit 1 ;;
  esac
done

if [[ -z "$serial" ]]; then
  devices=$(adb devices | awk 'NR > 1 && $2 == "device" { print $1 }')
  phones=$(grep -v '^emulator-' <<<"$devices" || true)
  if [[ $(grep -c . <<<"$phones") -eq 1 ]]; then
    serial=$phones
  elif [[ $(grep -c . <<<"$devices") -eq 1 ]]; then
    serial=$devices
  else
    echo "Pick a device: tools/perf_frames.sh -s <serial>" >&2
    adb devices -l >&2
    exit 1
  fi
fi

adb -s "$serial" shell dumpsys gfxinfo "$PACKAGE" reset >/dev/null

end=$((SECONDS + seconds))
if [[ $# -gt 0 ]]; then
  while [[ $SECONDS -lt $end ]]; do "$@" >/dev/null 2>&1 || true; done
else
  sleep "$seconds"
fi

adb -s "$serial" shell dumpsys gfxinfo "$PACKAGE" | awk -v label="$label" '
  /^Total frames rendered:/ { frames = $4 }
  /^Janky frames:/          { janky = $4; gsub(/[()%]/, "", janky) }
  /^50th percentile:/       { p50 = $3; sub(/ms/, "", p50) }
  /^90th percentile:/       { p90 = $3; sub(/ms/, "", p90) }
  /^99th percentile:/       { p99 = $3; sub(/ms/, "", p99) }
  END {
    if (frames == "") { print "No frame statistics: is the app running?" > "/dev/stderr"; exit 1 }
    # With no frame drawn the percentiles read as the last bucket of the histogram, which says nothing.
    if (frames == 0) { p50 = p90 = p99 = "-" }
    printf "%s\t%s\t%s\t%s\t%s\t%s\n", label, frames, janky, p50, p90, p99
  }'
