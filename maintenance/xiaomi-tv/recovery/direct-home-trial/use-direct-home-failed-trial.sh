#!/bin/sh
set -eu
HERE=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
adb connect 192.168.2.120:5555
python3 "$HERE/direct-home-trial/try-direct.py"
printf '%s\n' '已启用系统 Home 直接接管；三连 Home 不启用。'
