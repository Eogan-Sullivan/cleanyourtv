package com.gathin.tvhome;

import android.app.Activity;
import android.content.ComponentName;
import android.media.MediaMetadata;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import androidx.recyclerview.widget.RecyclerView;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;
import java.util.List;

/** Home-only media controls; listeners are active only while Home is visible. */
final class SpotifyOverlay {
    private final Activity activity;
    private final MediaSessionManager manager;
    private final ComponentName listener;
    private final View panel, previous, pause, next;
    private final TextView title, artist;
    private final ImageView artwork;
    private final ProgressBar progress;
    private final RecyclerView grid;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (panel.getVisibility() != View.VISIBLE || controller == null) return;
            updateProgress(); handler.postDelayed(this, 1000);
        }
    };
    private final RecyclerView.OnScrollListener scrolling = new RecyclerView.OnScrollListener() {
        @Override public void onScrolled(RecyclerView view, int dx, int dy) { positionAboveDock(); }
    };
    private MediaController controller;
    private boolean registered;
    private boolean dockVisible = true;
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = this::choose;
    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata m) { render(); }
        @Override public void onPlaybackStateChanged(PlaybackState p) { render(); }
        @Override public void onSessionDestroyed() { choose(null); }
    };

    SpotifyOverlay(Activity activity) {
        this.activity = activity;
        manager = (MediaSessionManager) activity.getSystemService(Activity.MEDIA_SESSION_SERVICE);
        listener = new ComponentName(activity, SpotifyListener.class);
        panel = activity.findViewById(R.id.spotifyOverlay);
        title = activity.findViewById(R.id.spotifyTitle); artist = activity.findViewById(R.id.spotifyArtist);
        artwork = activity.findViewById(R.id.spotifyArtwork); progress = activity.findViewById(R.id.spotifyProgress);
        grid = activity.findViewById(R.id.grid);
        previous = activity.findViewById(R.id.spotifyPrevious); pause = activity.findViewById(R.id.spotifyPause);
        next = activity.findViewById(R.id.spotifyNext);
        previous.setOnClickListener(v -> { if (controller != null) controller.getTransportControls().skipToPrevious(); });
        pause.setOnClickListener(v -> { if (controller != null) controller.getTransportControls().pause(); });
        next.setOnClickListener(v -> { if (controller != null) controller.getTransportControls().skipToNext(); });
        View.OnKeyListener keys = (v, key, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (key == KeyEvent.KEYCODE_DPAD_UP) return activity.findViewById(R.id.btnInputs).requestFocus();
            if (key == KeyEvent.KEYCODE_DPAD_DOWN) return activity.findViewById(R.id.grid).requestFocus();
            if (key == KeyEvent.KEYCODE_DPAD_LEFT && v == previous) return true;
            return key == KeyEvent.KEYCODE_DPAD_RIGHT && v == next;
        };
        previous.setOnKeyListener(keys); pause.setOnKeyListener(keys); next.setOnKeyListener(keys);
    }
    void start() {
        try {
            grid.addOnScrollListener(scrolling);
            manager.addOnActiveSessionsChangedListener(sessions, listener);
            registered = true;
            choose(manager.getActiveSessions(listener));
        } catch (SecurityException e) { panel.setVisibility(View.GONE); }
    }
    void stop() {
        handler.removeCallbacks(tick); grid.removeOnScrollListener(scrolling);
        if (registered) manager.removeOnActiveSessionsChangedListener(sessions);
        registered = false;
        if (controller != null) controller.unregisterCallback(callback);
        controller = null; panel.setVisibility(View.GONE);
    }
    void setDockVisible(boolean visible) { dockVisible = visible; render(); }
    boolean focusControls() { return panel.getVisibility() == View.VISIBLE && pause.requestFocus(); }
    private void choose(List<MediaController> active) {
        if (controller != null) controller.unregisterCallback(callback);
        controller = null;
        if (active != null) for (MediaController c : active) {
            if ("com.spotify.tv.android".equals(c.getPackageName())) { controller = c; break; }
        }
        if (controller != null) controller.registerCallback(callback);
        render();
    }
    private void render() {
        PlaybackState state = controller == null ? null : controller.getPlaybackState();
        if (!dockVisible || state == null || state.getState() != PlaybackState.STATE_PLAYING) {
            handler.removeCallbacks(tick);
            boolean hadFocus = panel.hasFocus(); panel.setVisibility(View.GONE);
            if (hadFocus) activity.findViewById(R.id.grid).requestFocus();
            return;
        }
        MediaMetadata m = controller.getMetadata();
        CharSequence t = m == null ? null : m.getText(MediaMetadata.METADATA_KEY_TITLE);
        CharSequence a = m == null ? null : m.getText(MediaMetadata.METADATA_KEY_ARTIST);
        title.setText(t == null ? "Spotify" : t); artist.setText(a == null ? "" : a);
        Bitmap image = m == null ? null : m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (image == null && m != null) image = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (image == null) { artwork.setImageDrawable(null); artwork.setBackgroundColor(0xFF203D48); }
        else {
            int px = Math.max(1, Math.round(96 * activity.getResources().getDisplayMetrics().density));
            artwork.setImageBitmap(Bitmap.createScaledBitmap(image, px, px, true));
            artwork.setBackgroundColor(Color.TRANSPARENT);
        }
        long actions = state.getActions();
        previous.setEnabled((actions & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0);
        pause.setEnabled((actions & PlaybackState.ACTION_PAUSE) != 0);
        next.setEnabled((actions & PlaybackState.ACTION_SKIP_TO_NEXT) != 0);
        panel.setVisibility(View.VISIBLE);
        panel.post(this::positionAboveDock);
        handler.removeCallbacks(tick); updateProgress(); handler.postDelayed(tick, 1000);
    }
    private void positionAboveDock() {
        if (panel.getVisibility() != View.VISIBLE || grid.getLayoutManager() == null) return;
        View tile = grid.getLayoutManager().findViewByPosition(0);
        if (tile == null || tile.getHeight() == 0) return;
        Rect rect = new Rect(0, 0, tile.getWidth(), tile.getHeight());
        ViewGroup root = activity.findViewById(R.id.root);
        root.offsetDescendantRectToMyCoords(tile, rect);
        int gap = Math.round(12 * activity.getResources().getDisplayMetrics().density);
        panel.setY(Math.max(0, rect.top - panel.getHeight() - gap));
    }
    private void updateProgress() {
        if (controller == null) return;
        MediaMetadata metadata = controller.getMetadata();
        PlaybackState state = controller.getPlaybackState();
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
