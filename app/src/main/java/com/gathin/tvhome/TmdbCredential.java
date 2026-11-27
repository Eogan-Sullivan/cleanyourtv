package com.gathin.tvhome;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.AtomicFile;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Shell-only provisioning for the launcher's private TMDB credential file. */
public final class TmdbCredential extends ContentProvider {
    private static final int MAX_BYTES = 2048;
    private static final Object FILE_LOCK = new Object();

    private static AtomicFile file(Context context) {
        return new AtomicFile(new File(context.getFilesDir(), "tmdb-read-token"));
    }

    static String read(Context context) {
        synchronized (FILE_LOCK) {
            try {
                String token = new String(file(context).readFully(), StandardCharsets.UTF_8);
                return valid(token) ? token : null;
            } catch (IOException unavailable) {
                return null;
            }
        }
    }

    private static boolean valid(String token) {
        return token.matches("[A-Za-z0-9_.-]{30,2048}");
    }

    @Override public boolean onCreate() {
        return true;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"w".equals(mode) || !"/token".equals(uri.getPath())) throw new FileNotFoundException();
        try {
            ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
            new Thread(() -> save(pipe[0]), "tmdb-provision").start();
            return pipe[1];
        } catch (IOException unavailable) {
            throw new FileNotFoundException();
        }
    }

    private void save(ParcelFileDescriptor descriptor) {
        try (InputStream input = new ParcelFileDescriptor.AutoCloseInputStream(descriptor)) {
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            byte[] buffer = new byte[1024];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (body.size() + count > MAX_BYTES + 2) return;
                body.write(buffer, 0, count);
            }
            String token = new String(body.toByteArray(), StandardCharsets.UTF_8).trim();
            synchronized (FILE_LOCK) {
                AtomicFile file = file(getContext());
                if (token.isEmpty()) {
                    file.delete();
                } else if (valid(token)) {
                    FileOutputStream output = file.startWrite();
                    try {
                        output.write(token.getBytes(StandardCharsets.UTF_8));
                        file.finishWrite(output);
                    } catch (IOException failure) {
                        file.failWrite(output);
                    }
                }
            }
        } catch (IOException unavailable) {
            // A failed provisioning write leaves the existing credential in place.
        }
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        if (!"/status".equals(uri.getPath())) return null;
        MatrixCursor cursor = new MatrixCursor(new String[]{"configured"});
        cursor.addRow(new Object[]{read(getContext()) == null ? 0 : 1});
        return cursor;
    }

    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }
}
