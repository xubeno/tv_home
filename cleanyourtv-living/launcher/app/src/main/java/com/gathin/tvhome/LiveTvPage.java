package com.gathin.tvhome;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;

/** Optional in-process live TV; the offline build contains no player implementation. */
interface LiveTvPage {
    View view();
    void setActive(boolean active);
    void focus();
    boolean back();
    boolean isWatching();
    default void bindNavigation(View navigation, Runnable focusNavigation) { }
    default void navigationFocused() { }
    default boolean dispatchKey(android.view.KeyEvent event) { return false; }
    void close();

    static LiveTvPage create(Activity activity, FrameLayout root, Runnable playbackChanged) {
        try {
            return (LiveTvPage) Class.forName("com.gathin.tvhome.NativeLiveTvPage")
                    .getConstructor(Activity.class, FrameLayout.class, Runnable.class)
                    .newInstance(activity, root, playbackChanged);
        } catch (ClassNotFoundException offlineBuild) {
            return null;
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot initialize live TV", failure);
        }
    }
}
