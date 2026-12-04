#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Prepare the pinned GPL Clash Meta tree for the separate television client.

The upstream APK is a verified build input only. No private configuration is read.
"""
from __future__ import annotations

import argparse
import hashlib
import re
from pathlib import Path
import shutil
import subprocess
import zipfile

COMMIT = "043a6072225405b285a73e3d7b7e53431ccfc04c"
APK_SHA256 = "bd500e3d04e619e8d85e8ca196c8fd42de285fc5d3811e4cd3ee5dc355cd7dea"
PACKAGE = "org.cleantv.clash"


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", type=Path, required=True)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--sdk", type=Path, required=True)
    args = parser.parse_args()
    source = args.source.resolve()
    actual = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=source, text=True).strip()
    if actual != COMMIT:
        raise SystemExit("Clash Meta source does not match the pinned commit")
    if hashlib.sha256(args.apk.read_bytes()).hexdigest() != APK_SHA256:
        raise SystemExit("Official Clash Meta APK checksum mismatch")

    def original(name: str) -> str:
        return subprocess.check_output(["git", "show", "HEAD:" + name], cwd=source, text=True)

    root = original("build.gradle.kts")
    root = root.replace("        classpath(libs.build.golang)\n", "")
    root = root.replace("JavaVersion.VERSION_21", "JavaVersion.VERSION_17")
    root = root.replace("minSdk = 21", "minSdk = 26")
    root = root.replace('versionName = "2.11.35"', 'versionName = "2.11.36-tv.1"')
    root = root.replace('versionCode = 211035', 'versionCode = 21103601')
    root = root.replace("compileSdkVersion(defaultConfig.targetSdk!!)", "compileSdkVersion(36)")
    root = root.replace('ndkVersion = "29.0.14206865"', '// Native libraries come from the checksum-verified upstream release.')
    root = root.replace('listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")', 'listOf("armeabi-v7a")')
    root = root.replace('include("arm64-v8a", "armeabi-v7a", "x86", "x86_64")', 'include("armeabi-v7a")')
    root = root.replace('isEnable = true', 'isEnable = false')
    (source / "build.gradle.kts").write_text(root)
    (source / "local.properties").write_text(
        f"sdk.dir={args.sdk.resolve()}\ncustom.application.id={PACKAGE}\nremove.suffix=true\n"
    )
    (source / "core/build.gradle.kts").write_text('''plugins {
    kotlin("android")
    id("com.android.library")
    id("kotlinx-serialization")
}
dependencies {
    implementation(project(":common"))
    implementation(libs.androidx.core)
    implementation(libs.kotlin.coroutine)
    implementation(libs.kotlin.serialization.json)
}
''')
    app_build = original("app/build.gradle.kts")
    app_build = app_build[:app_build.index('tasks.getByName("clean"')]
    app_build += '\ndependencies { testImplementation("junit:junit:4.13.2") }\n'
    (source / "app/build.gradle.kts").write_text(app_build)

    with zipfile.ZipFile(args.apk) as archive:
        for name in ("libbridge.so", "libclash.so"):
            dest = source / "core/src/main/jniLibs/armeabi-v7a" / name
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_bytes(archive.read("lib/armeabi-v7a/" + name))
        for name in ("ASN.mmdb", "BundleMRS.7z", "geoip.metadb", "geosite.dat"):
            dest = source / "app/src/main/assets" / name
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_bytes(archive.read("assets/" + name))

    overlay = Path(__file__).resolve().parent / "src"
    if overlay.exists():
        shutil.copytree(overlay, source / "app/src/main", dirs_exist_ok=True)
        manifest = original("app/src/main/AndroidManifest.xml")
        manifest = manifest.replace('android:allowBackup="true"', 'android:allowBackup="false"')
        manifest = manifest.replace('android:label="@string/application_name"', 'android:label="@string/tv_network_app_name"', 1)
        manifest = manifest.replace('android:targetActivity=".MainActivity"', 'android:targetActivity=".TvNetworkActivity"')
        manifest = manifest.replace('android:label="@string/launch_name"', 'android:label="@string/tv_network_app_name"')
        manifest = manifest.replace('android:name=".ExternalControlActivity"\n            android:excludeFromRecents="true"\n            android:exported="true"', 'android:name=".ExternalControlActivity"\n            android:excludeFromRecents="true"\n            android:exported="false"')
        manifest = re.sub(r'(<activity\s+android:name="\.ExternalControlActivity"[\s\S]*?</activity>)',
                          lambda match: re.sub(r'\s*<intent-filter>[\s\S]*?</intent-filter>', '', match.group(0)), manifest)
        manifest = manifest.replace('android:name=".MainActivity"\n            android:configChanges="uiMode"\n            android:exported="true"', 'android:name=".MainActivity"\n            android:configChanges="uiMode"\n            android:exported="false"')
        manifest = manifest.replace('        <activity\n            android:name=".MainActivity"', '''        <activity android:name=".TvNetworkActivity" android:exported="true"
            android:screenOrientation="landscape" android:theme="@style/TvNetworkTheme"
            android:configChanges="keyboard|keyboardHidden|navigation|orientation|screenSize"
            android:label="@string/tv_network_app_name" />
        <activity android:name=".TvQuickActivity" android:exported="true"
            android:excludeFromRecents="true" android:theme="@style/TvNetworkQuickTheme"
            android:configChanges="keyboard|keyboardHidden|navigation|orientation|screenSize" />
        <provider android:name=".TvImportProvider" android:authorities="${applicationId}.tvimport"
            android:exported="true" android:permission="android.permission.DUMP" />
        <receiver android:name=".TvWakeReceiver" android:exported="true"
            android:permission="org.cleantv.clash.permission.TV_WAKE" />
        <activity
            android:name=".MainActivity"''', 1)
        (source / "app/src/main/AndroidManifest.xml").write_text(manifest)
        service_manifest = original("service/src/main/AndroidManifest.xml")
        service_manifest = service_manifest.replace('android:label="@string/clash_meta_for_android"', 'android:label="电视网络"')
        (source / "service/src/main/AndroidManifest.xml").write_text(service_manifest)
        files_activity = original("app/src/main/java/com/github/kr328/clash/FilesActivity.kt")
        files_activity = files_activity.replace('        design?.requests?.trySend(FilesDesign.Request.PopStack)',
            '        if (design?.requests?.trySend(FilesDesign.Request.PopStack)?.isSuccess != true) super.onBackPressed()')
        (source / "app/src/main/java/com/github/kr328/clash/FilesActivity.kt").write_text(files_activity)
        manifest = manifest.replace('    <application', '''    <permission android:name="org.cleantv.clash.permission.TV_WAKE" android:protectionLevel="signature" />
    <application''', 1)
        (source / "app/src/main/AndroidManifest.xml").write_text(manifest)
        app = original("app/src/main/java/com/github/kr328/clash/MainApplication.kt")
        app = app.replace('        extractGeoFiles()', '        extractGeoFiles()\n        if (processName.endsWith(":background")) TvWakeSupport.install(this)')
        (source / "app/src/main/java/com/github/kr328/clash/MainApplication.kt").write_text(app)
        observer = "app/src/main/java/com/github/kr328/clash/util/Application.kt"
        (source / observer).write_text(original(observer))
        components = original("common/src/main/java/com/github/kr328/clash/common/constants/Components.kt")
        components = components.replace('$componentsPackageName.MainActivity', '$componentsPackageName.TvNetworkActivity')
        (source / "common/src/main/java/com/github/kr328/clash/common/constants/Components.kt").write_text(components)
        interface = original("service/src/main/java/com/github/kr328/clash/service/remote/IClashManager.kt")
        interface = interface.replace('    fun queryTrafficTotal(): Long', '    fun queryTrafficTotal(): Long\n    fun queryTrafficNow(): Long')
        (source / "service/src/main/java/com/github/kr328/clash/service/remote/IClashManager.kt").write_text(interface)
        manager = original("service/src/main/java/com/github/kr328/clash/service/ClashManager.kt")
        manager = manager.replace('    override fun queryTrafficTotal(): Long {', '    override fun queryTrafficNow(): Long = Clash.queryTrafficNow()\n\n    override fun queryTrafficTotal(): Long {')
        (source / "service/src/main/java/com/github/kr328/clash/service/ClashManager.kt").write_text(manager)
        tests = Path(__file__).resolve().parent / "tests"
        if tests.exists():
            shutil.copytree(tests, source / "app/src/test/java", dirs_exist_ok=True)
        # The approved television UI deliberately has no boot-connect feature.
        (source / "app/src/main/java/com/github/kr328/clash/RestartReceiver.kt").write_text('''package com.github.kr328.clash
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
/** The TV client never reconnects merely because Android booted or updated it. */
class RestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Unit
}
''')
    print("Prepared pinned Clash Meta television source (ARMv7, separate package).")


if __name__ == "__main__":
    main()
