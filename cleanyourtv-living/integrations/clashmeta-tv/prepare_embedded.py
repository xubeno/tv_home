#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Prepare the verified VPN tree for the single-package launcher variant."""
from pathlib import Path
import argparse
import subprocess
import sys


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--source', type=Path, required=True)
    parser.add_argument('--apk', type=Path, required=True)
    parser.add_argument('--sdk', type=Path, required=True)
    args = parser.parse_args()
    subprocess.run([sys.executable, str(Path(__file__).with_name('prepare.py')),
                    '--source', str(args.source), '--apk', str(args.apk), '--sdk', str(args.sdk)], check=True)
    source = args.source.resolve()
    app = source / 'app/src/main/java/com/github/kr328/clash/MainApplication.kt'
    text = app.read_text().replace('        extractGeoFiles()', '        if (processName.endsWith(":background")) extractGeoFiles()')
    app.write_text(text)
    observer = 'app/src/main/java/com/github/kr328/clash/util/Application.kt'
    text = subprocess.check_output(['git', 'show', 'HEAD:' + observer], cwd=source, text=True)
    for signature in ['override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {',
                      'override fun onActivityStarted(activity: Activity) {']:
        text = text.replace(signature, signature + '\n            if (activity !is com.github.kr328.clash.TvNetworkActivity) return')
    (source / observer).write_text(text)
    components = source / 'common/src/main/java/com/github/kr328/clash/common/constants/Components.kt'
    components.write_text(components.read_text().replace('$componentsPackageName.PropertiesActivity', '$componentsPackageName.TvNetworkActivity'))
    print('Prepared single-APK VPN source; Home startup does not extract geo assets or bind the VPN service.')


if __name__ == '__main__':
    main()
