package tv.cleanyour.weather;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Fetches only on request; this separate package alone has network access. */
public final class WeatherProvider extends ContentProvider {
    private static final long FRESH_MS = 30 * 60_000L;
    private static final long MAX_STALE_MS = 2 * 60 * 60_000L;
    private static final String[] COLUMNS = {"temperature", "feels", "wind", "code", "day", "stale"};
    @Override public boolean onCreate() { return true; }
    @Override public synchronized Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        String location = uri.getLastPathSegment();
        String latitude, longitude;
        if ("whitechurch".equals(location)) { latitude = "51.9814"; longitude = "-8.5139"; }
        else if ("chicago".equals(location)) { latitude = "41.8781"; longitude = "-87.6298"; }
        else return new MatrixCursor(COLUMNS);
        SharedPreferences prefs = getContext().getSharedPreferences("weather", 0);
        long now = System.currentTimeMillis();
        long saved = prefs.getLong(location + "_time", 0);
        String raw = prefs.getString(location, null);
        boolean stale = false;
        if (raw == null || now < saved || now - saved >= FRESH_MS) {
            try {
                raw = fetch(latitude, longitude);
                new JSONObject(raw).getJSONObject("current");
                saved = now;
                prefs.edit().putString(location, raw).putLong(location + "_time", now).apply();
            } catch (Exception e) {
                stale = true;
                if (saved == 0 || now < saved || now - saved > MAX_STALE_MS) raw = null;
            }
        }
        MatrixCursor result = new MatrixCursor(COLUMNS);
        if (raw != null) try {
            JSONObject current = new JSONObject(raw).getJSONObject("current");
            result.addRow(new Object[]{current.getDouble("temperature_2m"), current.getDouble("apparent_temperature"),
                    current.getDouble("wind_speed_10m"), current.getInt("weather_code"), current.getInt("is_day"), stale ? 1 : 0});
        } catch (Exception ignored) { }
        return result;
    }
    private static String fetch(String lat, String lon) throws Exception {
        String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                + "&current=temperature_2m,apparent_temperature,weather_code,is_day,wind_speed_10m";
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(8000); connection.setReadTimeout(8000);
        try {
            if (connection.getResponseCode() != 200) throw new IllegalStateException();
            try (InputStream in = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[2048]; int n;
                while ((n = in.read(buf)) != -1) { out.write(buf, 0, n); if (out.size() > 65536) throw new IllegalStateException(); }
                return out.toString(StandardCharsets.UTF_8.name());
            }
        } finally { connection.disconnect(); }
    }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }
}
