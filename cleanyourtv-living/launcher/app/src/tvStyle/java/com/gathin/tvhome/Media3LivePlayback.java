/* Playback adaptation from 天光云影 Media3VideoPlayer, commit 00893f81017efca8b1c1da6a842b5e4d432597f5.
 * Copyright (c) 2020-PRESENT yaoxieyoulei. MIT; see licenses/MYTV-ANDROID.txt. */
package com.gathin.tvhome;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.AspectRatioFrameLayout;
import java.util.HashMap;
import java.util.Map;

/**
 * Adapted from 天光云影's Media3VideoPlayer: source-specific HTTP headers, decoder fallback,
 * surface binding and explicit release. Copyright (c) 2020-PRESENT yaoxieyoulei, MIT.
 * See licenses/MYTV-ANDROID.txt; upstream commit 00893f81017efca8b1c1da6a842b5e4d432597f5.
 */
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
final class Media3LivePlayback implements LiveTvPlayback {
    private final Context context;
    private final PlayerView view;
    private ExoPlayer player;
    Media3LivePlayback(Context context) {
        this.context = context;
        view = new PlayerView(context); view.setUseController(false);
        view.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        view.setFocusable(false); view.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
    }
    @Override public View view() { return view; }
    @Override public void play(LivePlaylist.Line line, Events events) {
        close();
        Map<String, String> headers = new HashMap<>();
        if (!line.referer.isEmpty()) headers.put("Referer", line.referer);
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(line.userAgent.isEmpty() ? "CleanYourTV-Live/1.0" : line.userAgent)
                .setDefaultRequestProperties(headers).setConnectTimeoutMs(6000).setReadTimeoutMs(8000)
                .setAllowCrossProtocolRedirects(true);
        ExoPlayer created = new ExoPlayer.Builder(context)
                .setRenderersFactory(new DefaultRenderersFactory(context).setEnableDecoderFallback(true))
                .setMediaSourceFactory(new DefaultMediaSourceFactory(new DefaultDataSource.Factory(context, http)))
                .setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(3000, 15000, 1000, 2000).build())
                .build();
        player = created;
        created.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true);
        created.setHandleAudioBecomingNoisy(true);
        boolean[] retriedAsHls = {false};
        created.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                if (player != created) return;
                if (state == Player.STATE_BUFFERING) events.state(BUFFERING);
                else if (state == Player.STATE_READY) events.state(READY);
                else if (state == Player.STATE_ENDED) events.state(FAILED);
            }
            @Override public void onPlayerError(PlaybackException error) {
                if (player != created) return;
                if (!retriedAsHls[0] && shouldRetryAsHls(line, error)) {
                    retriedAsHls[0] = true;
                    events.state(BUFFERING);
                    created.setMediaItem(item(line, true)); created.prepare(); created.play();
                } else events.state(FAILED);
            }
        });
        view.setPlayer(created);
        created.setMediaItem(item(line, false)); created.prepare(); created.play();
    }
    static MediaItem item(LivePlaylist.Line line, boolean hls) {
        MediaItem.Builder item = new MediaItem.Builder().setUri(line.url);
        if (hls || "hls".equalsIgnoreCase(line.type)) item.setMimeType(MimeTypes.APPLICATION_M3U8);
        else if ("mpd".equalsIgnoreCase(line.type) || "dash".equalsIgnoreCase(line.type)) item.setMimeType(MimeTypes.APPLICATION_MPD);
        return item.build();
    }
    static boolean shouldRetryAsHls(LivePlaylist.Line line, PlaybackException failure) {
        if (!line.type.isEmpty() || !(line.url.startsWith("http://") || line.url.startsWith("https://"))) return false;
        String path = android.net.Uri.parse(line.url).getPath();
        if (path != null && (path.endsWith(".m3u8") || path.endsWith(".mpd"))) return false;
        return failure.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
                || failure.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED;
    }
    @Override public void close() {
        ExoPlayer previous = player; player = null;
        view.setPlayer(null);
        if (previous != null) previous.release();
    }
}
