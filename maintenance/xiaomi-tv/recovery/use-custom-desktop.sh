#!/bin/sh
set -eu
HERE=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
exec python3 "$HERE/restore-stock-20261117-224632/switch-desktop.py" custom "${1:-192.168.2.120:5555}"
