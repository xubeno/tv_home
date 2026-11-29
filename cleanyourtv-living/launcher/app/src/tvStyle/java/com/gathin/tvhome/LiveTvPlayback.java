package com.gathin.tvhome;

import android.content.Context;
import android.view.View;

/** Player boundary also lets lifecycle and stale-callback tests run without a device decoder. */
interface LiveTvPlayback {
    int BUFFERING = 0, READY = 1, FAILED = 2;
    interface Events { void state(int state); }
    interface Factory { LiveTvPlayback create(Context context); }
    View view();
    void play(LivePlaylist.Line line, Events events);
    void close();
}
