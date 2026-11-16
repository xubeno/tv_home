#!/bin/sh
set -eu
HERE=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
TV="${1:-192.168.2.120:5555}"
adb connect "$TV"
python3 "$HERE/direct-home-trial/restore-current.py" "$TV"
printf '%s\n' '已恢复之前的守护桌面方案，三连 Home 可重新使用。'
