package com.gathin.tvhome;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.nio.charset.StandardCharsets;

/** Accepts one setup payload from ADB shell, protected by WRITE_SECURE_SETTINGS. */
public final class GuestWifiProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }
    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"w".equals(mode) || !"/setup".equals(uri.getPath())) throw new FileNotFoundException();
        try {
            ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
            new Thread(() -> {
                try (FileInputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pipe[0]);
                     ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buf = new byte[1024]; int n;
                    while ((n = in.read(buf)) != -1 && out.size() <= 4096) out.write(buf, 0, n);
                    if (out.size() > 4096) return;
                    JSONObject data = new JSONObject(out.toString(StandardCharsets.UTF_8.name()));
                    String ssid = data.getString("ssid"), type = data.getString("type"), pass = data.getString("password");
                    if (ssid.isEmpty() || !("WPA".equals(type) || "WEP".equals(type) || "nopass".equals(type))) return;
                    GuestWifi.save(getContext(), new JSONObject().put("ssid", ssid).put("type", type).put("password", pass));
                } catch (Exception ignored) { }
            }, "wifi-setup").start();
            return pipe[1];
        } catch (Exception e) { throw new FileNotFoundException(); }
    }
    @Override public String getType(Uri uri) { return null; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
        android.database.MatrixCursor result = new android.database.MatrixCursor(new String[]{"configured"});
        result.addRow(new Object[]{GuestWifi.load(getContext()) == null ? 0 : 1});
        return result;
    }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
