package com.gathin.tvhome;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.ProgressBar;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.List;

/** Read-only Spotify metadata while the screensaver is showing. */
final class DreamSpotify {
    private final Context context;
    private final View root, panel;
    private final MediaSessionManager manager;
    private MediaController controller;
    private boolean registered;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (panel.getVisibility() != View.VISIBLE || controller == null) return;
            updateProgress();
            handler.postDelayed(this, 1000);
        }
    };
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = this::choose;
    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata metadata) { render(); }
        @Override public void onPlaybackStateChanged(PlaybackState state) { render(); }
        @Override public void onSessionDestroyed() { choose(null); }
    };
    DreamSpotify(Context context, View root) {
        this.context = context; this.root = root;
        panel = root.findViewById(R.id.dreamSpotify);
        manager = (MediaSessionManager) context.getSystemService(Context.MEDIA_SESSION_SERVICE);
    }
    void start() {
        try {
            ComponentName listener = new ComponentName(context, SpotifyListener.class);
            manager.addOnActiveSessionsChangedListener(sessions, listener);
            registered = true;
            choose(manager.getActiveSessions(listener));
        } catch (SecurityException e) { panel.setVisibility(View.GONE); }
    }
    void stop() {
        handler.removeCallbacks(tick);
        if (registered) manager.removeOnActiveSessionsChangedListener(sessions);
        registered = false;
        if (controller != null) controller.unregisterCallback(callback);
        controller = null; panel.setVisibility(View.GONE);
    }
    private void choose(List<MediaController> active) {
        if (controller != null) controller.unregisterCallback(callback);
        controller = null;
        if (active != null) for (MediaController candidate : active) {
            if ("com.spotify.tv.android".equals(candidate.getPackageName())) { controller = candidate; break; }
        }
        if (controller != null) controller.registerCallback(callback);
        render();
    }
    private void render() {
        PlaybackState state = controller == null ? null : controller.getPlaybackState();
        if (state == null || state.getState() != PlaybackState.STATE_PLAYING) {
            handler.removeCallbacks(tick);
            panel.setVisibility(View.GONE); return;
        }
        MediaMetadata metadata = controller.getMetadata();
        CharSequence track = metadata == null ? null : metadata.getText(MediaMetadata.METADATA_KEY_TITLE);
        CharSequence artist = metadata == null ? null : metadata.getText(MediaMetadata.METADATA_KEY_ARTIST);
        ((TextView) root.findViewById(R.id.dreamTrack)).setText(track == null ? "Spotify" : track);
        ((TextView) root.findViewById(R.id.dreamArtist)).setText(artist == null ? "" : artist);
        Bitmap image = metadata == null ? null : metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (image == null && metadata != null) image = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART);
        ImageView art = root.findViewById(R.id.dreamArtwork);
        if (image == null) { art.setImageDrawable(null); art.setBackgroundColor(0xFF203D48); }
        else {
            int size = Math.max(1, Math.round(96 * context.getResources().getDisplayMetrics().density));
            art.setImageBitmap(Bitmap.createScaledBitmap(image, size, size, true));
            art.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        }
        panel.setVisibility(View.VISIBLE);
        handler.removeCallbacks(tick);
        updateProgress();
        handler.postDelayed(tick, 1000);
    }
    private void updateProgress() {
        if (controller == null) return;
        MediaMetadata metadata = controller.getMetadata();
        PlaybackState state = controller.getPlaybackState();
        ProgressBar progress = root.findViewById(R.id.dreamProgress);
        long duration = metadata == null ? 0 : metadata.getLong(MediaMetadata.METADATA_KEY_DURATION);
        if (state == null || duration <= 0 || state.getPosition() < 0) {
            progress.setVisibility(View.INVISIBLE); return;
        }
        long position = state.getPosition();
        if (state.getState() == PlaybackState.STATE_PLAYING && state.getLastPositionUpdateTime() > 0)
            position += (long) ((SystemClock.elapsedRealtime() - state.getLastPositionUpdateTime()) * state.getPlaybackSpeed());
        progress.setVisibility(View.VISIBLE);
        progress.setProgress((int) Math.max(0, Math.min(1000, position * 1000.0 / duration)));
    }
}
