# Xiaomi native wallpaper integration: cancelled

The user chose the five original Xiaomi presets, then explicitly requested cancellation if integration failed, with no further questions.

The original action opens Gallery wallpaper selection and preview. Confirming writes /storage/emulated/0/gallery_wallpaper/wallpaper.jpg and returns to the native selection grid; it does not return image data to the launcher. Reading that exact file from the unprivileged launcher failed with EACCES. No media/storage permissions were added or granted.

Cancelled and restored the exact original APK (verified by pulling it back and comparing SHA-256), original WallpaperActivity source and manifest. Mist preset and 15% dim verified in the real UI. Original external theme and wallpaper bytes verified unchanged. The native test output, whose directory was created by the test, was backed up here and removed from the TV. No MediaStore row existed for it. No root, security changes, data clearing, uninstall or reboot.

Current installation remains the previously delivered wallpaper-style version; native-probe and native-read-probe APKs are diagnostics only and must not be installed for daily use.
