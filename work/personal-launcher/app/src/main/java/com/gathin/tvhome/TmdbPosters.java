package com.gathin.tvhome;

import android.net.Uri;
import android.os.CancellationSignal;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

import javax.net.ssl.HttpsURLConnection;

/** One panel session's opt-in Disney+ poster lookups. */
final class TmdbPosters {
    static final String IMAGE_HOST = "image.tmdb.org";
    private static final int MAX_RESPONSE_BYTES = 256 * 1024;
    private final ConcurrentHashMap<String, String> found = new ConcurrentHashMap<>();
    private final String token;

    TmdbPosters(String token) {
        this.token = token;
    }

    String find(String title, boolean movie, CancellationSignal signal) {
        String trimmed = title.trim();
        if (trimmed.isEmpty() || trimmed.length() > 160 || signal.isCanceled()) return null;
        String key = (movie ? "movie:" : "tv:") + normalize(trimmed);
        String path = found.get(key);
        if (path == null) {
            path = search(trimmed, movie, signal);
            if (!signal.isCanceled()) found.putIfAbsent(key, path);
        }
        return path == null || path.isEmpty() ? null : "https://" + IMAGE_HOST + "/t/p/w780" + path;
    }

    private String search(String title, boolean movie, CancellationSignal signal) {
        if (signal.isCanceled()) return "";
        Uri endpoint = new Uri.Builder().scheme("https").authority("api.themoviedb.org")
                .appendPath("3").appendPath("search").appendPath(movie ? "movie" : "tv")
                .appendQueryParameter("query", title).appendQueryParameter("include_adult", "false")
                .build();
        HttpsURLConnection connection = null;
        try {
            connection = (HttpsURLConnection) new URL(endpoint.toString()).openConnection();
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Accept", "application/json");
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setConnectTimeout(3500);
            connection.setReadTimeout(3500);
            if (connection.getResponseCode() != HttpsURLConnection.HTTP_OK
                    || connection.getContentLength() > MAX_RESPONSE_BYTES) return "";
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream body = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while (!signal.isCanceled() && (read = input.read(buffer)) != -1) {
                    if (body.size() + read > MAX_RESPONSE_BYTES) return "";
                    body.write(buffer, 0, read);
                }
                if (signal.isCanceled()) return "";
                return match(new JSONObject(new String(body.toByteArray(), StandardCharsets.UTF_8)), title, movie);
            }
        } catch (IOException | JSONException | IllegalArgumentException unavailable) {
            return "";
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String match(JSONObject response, String title, boolean movie) throws JSONException {
        JSONArray results = response.getJSONArray("results");
        // Another exact match could appear on a later page.
        if (response.optInt("total_pages", 1) > 1) return "";
        String expected = normalize(title);
        if (expected.isEmpty()) return "";
        String match = null;
        for (int i = 0; i < results.length(); i++) {
            JSONObject item = results.getJSONObject(i);
            if (item.optBoolean("adult")) continue;
            String display = normalize(item.optString(movie ? "title" : "name"));
            String original = normalize(item.optString(movie ? "original_title" : "original_name"));
            if (!expected.equals(display) && !expected.equals(original)) continue;
            if (match != null) return "";
            match = item.optString("poster_path");
        }
        return match != null && match.matches("/[A-Za-z0-9_-]+\\.(jpg|jpeg|png|webp)") ? match : "";
    }

    private static String normalize(String name) {
        return Normalizer.normalize(name, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
}
