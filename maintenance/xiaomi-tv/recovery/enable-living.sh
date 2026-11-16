#!/bin/sh
set -eu
HERE=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
ROOT=$(CDPATH= cd -- "$HERE/../../.." && pwd)
TV="${1:-192.168.2.120:5555}"
adb connect "$TV"
adb -s "$TV" shell pm enable --user 0 com.gathin.tvhome
python3 "$HERE/full-native-home-trial/restore.py" "$TV" --if-active
adb -s "$TV" shell am start -W -n com.gathin.tvhome/.MainActivity
python3 "$ROOT/cleanyourtv-living/custom-tools/clean_install.py" setup-home --serial "$TV" --profile xiaomi-mftr0-os3.0.28-local --state-dir "$HERE/backups"
printf '%s\n' '已启用客厅版。约两秒内连按三次实体 Home 可切换新旧桌面。'
