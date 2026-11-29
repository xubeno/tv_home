# Shrink and optimise, but keep class and method names: the size win comes from dropping unused
# AndroidX code, not from renaming, and readable stack traces matter more in a sideloaded app
# where crash reports arrive as screenshots.
-dontobfuscate
# Optional TV-style module, created without linking Media3 into the offline desktop.
-keep class com.gathin.tvhome.NativeLiveTvPage {
    public <init>(android.app.Activity, android.widget.FrameLayout, java.lang.Runnable);
}
