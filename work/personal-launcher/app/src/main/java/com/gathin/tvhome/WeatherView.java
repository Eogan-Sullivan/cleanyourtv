package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Displays weather provided by the separately installed, network-scoped component. */
final class WeatherView {
    private final Context context;
    private final View root;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private boolean active;
    private int generation;
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            if (!active) return;
            final int run = generation;
            executor.execute(() -> {
                Result ireland = load("whitechurch"), chicago = load("chicago");
                handler.post(() -> {
                    if (!active || generation != run) return;
                    show(R.id.weatherIreland, R.id.weatherIconIreland, ireland);
                    show(R.id.weatherChicago, R.id.weatherIconChicago, chicago);
                });
            });
            handler.postDelayed(this, 30 * 60_000L);
        }
    };
    WeatherView(Activity activity) { this(activity, activity.getWindow().getDecorView()); }
    WeatherView(Context context, View root) { this.context = context; this.root = root; }
    void start() { active = true; generation++; refresh.run(); }
    void stop() { active = false; generation++; handler.removeCallbacks(refresh); }
    void close() { stop(); executor.shutdownNow(); }
    private Result load(String location) {
        try (Cursor c = context.getContentResolver().query(Uri.parse("content://tv.cleanyour.weather/" + location), null, null, null, null)) {
            if (c == null || !c.moveToFirst()) return null;
            return new Result(c.getDouble(0), c.getDouble(1), c.getDouble(2), c.getInt(3), c.getInt(4) == 1, c.getInt(5) == 1);
        } catch (Exception ignored) { return null; }
    }
    private void show(int textId, int iconId, Result r) {
        TextView text = root.findViewById(textId), icon = root.findViewById(iconId);
        if (r == null) { text.setText("Weather unavailable"); icon.setText(""); return; }
        String description; String symbol;
        if (r.code <= 1) { description = "Clear"; symbol = r.day ? "☀️ " : "🌙 "; }
        else if (r.code == 2) { description = "Partly cloudy"; symbol = r.day ? "🌤️ " : "☁️ "; }
        else if (r.code == 3) { description = "Cloudy"; symbol = "☁️ "; }
        else if (r.code == 45 || r.code == 48) { description = "Fog"; symbol = "🌫️ "; }
        else if (r.code >= 95) { description = "Thunderstorms"; symbol = "⛈️ "; }
        else if ((r.code >= 71 && r.code <= 77) || r.code == 85 || r.code == 86) { description = "Snow"; symbol = "🌨️ "; }
        else if (r.code >= 51 && r.code <= 82) { description = "Rain"; symbol = "🌧️ "; }
        else { description = "Conditions unavailable"; symbol = ""; }
        icon.setText(symbol);
        text.setText(String.format(Locale.getDefault(), "%d° · %s%s\nFeels %d° · Wind %d km/h", Math.round(r.temp), description,
                r.stale ? " · cached" : "", Math.round(r.feels), Math.round(r.wind)));
    }
    private static final class Result {
        final double temp, feels, wind; final int code; final boolean day, stale;
        Result(double temp, double feels, double wind, int code, boolean day, boolean stale) {
            this.temp = temp; this.feels = feels; this.wind = wind; this.code = code; this.day = day; this.stale = stale;
        }
    }
}
