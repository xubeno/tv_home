#!/bin/sh
set -eu
HERE=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
ROOT=$(CDPATH= cd -- "$HERE/../.." && pwd)
TV="${1:-192.168.2.120:5555}"
adb connect "$TV"
# 先撤销系统 Home 试验，再执行原来的完整恢复。
python3 "$HERE/direct-home-trial/restore-current.py" "$TV" --if-active
python3 "$ROOT/cleanyourtv-living/custom-tools/clean_install.py" restore-home --serial "$TV" --state-dir "$HERE/backups"
# 恢复只撤销本次快照的增量；停用试用桌面防止开机接收器再次启动。
adb -s "$TV" shell pm disable-user --user 0 com.gathin.tvhome
adb -s "$TV" shell input keyevent KEYCODE_HOME
printf '%s\n' '已恢复小米原桌面，客厅版停用但保留数据。'
