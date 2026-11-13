package com.gathin.tvhome;

import android.service.dreams.DreamService;
import android.view.View;

/** Personal screensaver; key presses wake the TV without triggering controls. */
public class ClockDream extends DreamService {
    private ClockScene scene;
    private WeatherView weather;
    private DreamSpotify spotify;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }
    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        setContentView(R.layout.personal_dream);
        View root = getWindow().getDecorView();
        ClockFormat.apply(root, Config.load(this).clockFormat);
        scene = new ClockScene(root);
        scene.useStaticBackdrop();
        weather = new WeatherView(this, root);
        spotify = new DreamSpotify(this, root);
    }
    @Override public void onDreamingStarted() {
        super.onDreamingStarted();
        scene.start(); weather.start(); spotify.start();
    }
    @Override public void onDreamingStopped() {
        if (scene != null) scene.stop();
        if (weather != null) weather.stop();
        if (spotify != null) spotify.stop();
        super.onDreamingStopped();
    }
    @Override public void onDetachedFromWindow() {
        if (scene != null) scene.stop();
        if (weather != null) weather.close();
        if (spotify != null) spotify.stop();
        super.onDetachedFromWindow();
    }
}
