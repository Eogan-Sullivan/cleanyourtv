package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.CancellationSignal;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;

import javax.net.ssl.HttpsURLConnection;

/** Loads only publisher-supplied artwork from the streaming services' HTTPS image hosts. */
final class ContinueWatchingArtwork {
    private static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final int MAX_IMAGE_EDGE = 1200;

    private ContinueWatchingArtwork() { }

    static Bitmap load(String domain, String url, CancellationSignal signal) {
        if (url == null || signal.isCanceled()) return null;
        HttpsURLConnection connection = null;
        try {
            URL image = new URL(url);
            String host = image.getHost();
            if (!"https".equals(image.getProtocol())
                    || !(host.equals(domain) || host.endsWith("." + domain))
                    || image.getUserInfo() != null || (image.getPort() != -1 && image.getPort() != 443)) {
                return null;
            }
            connection = (HttpsURLConnection) image.openConnection();
            connection.setConnectTimeout(4000);
            connection.setReadTimeout(4000);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            if (connection.getResponseCode() != HttpsURLConnection.HTTP_OK) return null;
            String type = connection.getContentType();
            if (type == null || !type.startsWith("image/") || connection.getContentLength() > MAX_BYTES) {
                return null;
            }
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream body = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while (!signal.isCanceled() && (read = input.read(buffer)) != -1) {
                    if (body.size() + read > MAX_BYTES) return null;
                    body.write(buffer, 0, read);
                }
                return signal.isCanceled() ? null : decode(body.toByteArray());
            }
        } catch (IOException | IllegalArgumentException unavailable) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static Bitmap decode(byte[] data) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, options);
        if (options.outWidth <= 0 || options.outHeight <= 0) return null;

        options.inSampleSize = 1;
        int edge = Math.max(options.outWidth, options.outHeight);
        while (edge / options.inSampleSize > MAX_IMAGE_EDGE) options.inSampleSize *= 2;
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeByteArray(data, 0, data.length, options);
    }
}
