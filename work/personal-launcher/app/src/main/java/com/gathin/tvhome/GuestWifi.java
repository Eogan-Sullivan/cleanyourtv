package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.InputType;
import android.util.Base64;
import android.view.View;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Collections;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** A locally stored Wi-Fi connection code, never read from Android's saved networks. */
final class GuestWifi {
    private static final String ALIAS = "personal_guest_wifi_v1";
    private static final String PREFS = "personal_guest_wifi";
    private GuestWifi() { }

    static void show(Activity activity, View anchor) {
        JSONObject saved = load(activity);
        if (saved == null) { setup(activity, anchor); return; }
        try {
            String type = saved.getString("type"), ssid = saved.getString("ssid"), pass = saved.getString("password");
            android.net.wifi.WifiManager wifi = (android.net.wifi.WifiManager) activity.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            String current = wifi == null || wifi.getConnectionInfo() == null ? null : wifi.getConnectionInfo().getSSID();
            if (current != null && current.length() >= 2 && current.startsWith("\"") && current.endsWith("\""))
                current = current.substring(1, current.length() - 1);
            if (current == null || "<unknown ssid>".equals(current) || !ssid.equals(current)) {
                new AlertDialog.Builder(activity).setTitle("Wi-Fi QR")
                        .setMessage("The current network could not be verified against the saved code. Update the Wi-Fi sharing details before using it.")
                        .setPositiveButton("Close", (d, w) -> anchor.requestFocus()).show();
                return;
            }
            String value = "WIFI:T:" + type + ";S:" + escape(ssid) + ";P:" + escape(pass) + ";;";
            BitMatrix matrix = new MultiFormatWriter().encode(value, BarcodeFormat.QR_CODE, 420, 420,
                    Collections.singletonMap(EncodeHintType.CHARACTER_SET, "UTF-8"));
            int w = matrix.getWidth(), h = matrix.getHeight();
            int[] pixels = new int[w * h];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++)
                pixels[y * w + x] = matrix.get(x, y) ? Color.BLACK : Color.WHITE;
            Bitmap bitmap = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.RGB_565);
            ImageView code = new ImageView(activity);
            code.setImageBitmap(bitmap);
            code.setContentDescription("Wi-Fi connection code");
            float density = activity.getResources().getDisplayMetrics().density;
            int size = Math.round(250 * density);
            int padding = Math.round(24 * density);
            LinearLayout content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            content.setPadding(padding, padding, padding, padding);
            content.setBackgroundResource(R.drawable.spotify_panel);
            TextView title = new TextView(activity);
            title.setText("Connect to Wi-Fi"); title.setTextSize(24); title.setTextColor(Color.WHITE);
            title.setGravity(android.view.Gravity.CENTER);
            content.addView(title);
            TextView subtitle = new TextView(activity);
            subtitle.setText("Scan with your phone"); subtitle.setTextSize(14); subtitle.setTextColor(0xCCFFFFFF);
            subtitle.setGravity(android.view.Gravity.CENTER);
            LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-2, -2);
            subtitleParams.topMargin = Math.round(5 * density);
            content.addView(subtitle, subtitleParams);
            LinearLayout.LayoutParams codeParams = new LinearLayout.LayoutParams(size, size);
            codeParams.topMargin = Math.round(16 * density);
            content.addView(code, codeParams);
            android.app.Dialog dialog = new android.app.Dialog(activity);
            TextView close = new TextView(activity, null, 0, R.style.TopButton);
            close.setText("Close"); close.setOnClickListener(v -> dialog.dismiss());
            LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(-2, Math.round(42 * density));
            closeParams.topMargin = Math.round(16 * density);
            content.addView(close, closeParams);
            dialog.setContentView(content);
            dialog.setOnDismissListener(d -> anchor.requestFocus());
            android.view.Window window = dialog.getWindow();
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE | WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.55f);
            dialog.show();
            close.requestFocus();
        } catch (Exception e) {
            new AlertDialog.Builder(activity).setMessage("Could not display the Wi-Fi code. Check the saved details.")
                    .setPositiveButton("Edit", (d, w) -> setup(activity, anchor)).setNegativeButton("Close", null).show();
        }
    }

    private static void setup(Activity activity, View anchor) {
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout form = new LinearLayout(activity);
        form.setPadding(pad, 0, pad, 0);
        form.setOrientation(LinearLayout.VERTICAL);
        TextView explanation = new TextView(activity);
        explanation.setText("Enter the TV's current Wi-Fi details. The password is stored encrypted on this TV.");
        form.addView(explanation);
        EditText ssid = new EditText(activity);
        ssid.setSingleLine(true); ssid.setHint("Network name"); form.addView(ssid);
        Spinner security = new Spinner(activity);
        String[] labels = {"WPA / WPA2 / WPA3", "WEP", "Open network"};
        security.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item, labels));
        form.addView(security);
        EditText password = new EditText(activity);
        password.setSingleLine(true); password.setHint("Wi-Fi password");
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(password);
        JSONObject old = load(activity);
        if (old != null) {
            ssid.setText(old.optString("ssid")); password.setText(old.optString("password"));
            String t = old.optString("type"); security.setSelection("WEP".equals(t) ? 1 : "nopass".equals(t) ? 2 : 0);
        }
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Set up Wi-Fi sharing").setView(form)
                .setPositiveButton("Save", null).setNegativeButton("Cancel", (d, w) -> anchor.requestFocus()).create();
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String name = ssid.getText().toString(), pass = password.getText().toString();
                String type = new String[]{"WPA", "WEP", "nopass"}[security.getSelectedItemPosition()];
                if (name.isEmpty()) { ssid.setError("Enter the network name"); return; }
                if (!"nopass".equals(type) && pass.isEmpty()) { password.setError("Enter the password"); return; }
                try {
                    JSONObject data = new JSONObject().put("ssid", name).put("type", type)
                            .put("password", "nopass".equals(type) ? "" : pass);
                    save(activity, data); dialog.dismiss(); show(activity, anchor);
                } catch (Exception e) { password.setError("Could not save securely on this TV"); }
            });
        });
        dialog.setOnCancelListener(d -> anchor.requestFocus());
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
    }

    static String escape(String value) {
        return value.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace(":", "\\:").replace("\"", "\\\"");
    }

    private static SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore"); store.load(null);
        if (!store.containsAlias(ALIAS)) {
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            generator.generateKey();
        }
        return (SecretKey) store.getKey(ALIAS, null);
    }

    static void save(Context context, JSONObject data) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] encrypted = cipher.doFinal(data.toString().getBytes(StandardCharsets.UTF_8));
        boolean ok = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("iv", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                .putString("data", Base64.encodeToString(encrypted, Base64.NO_WRAP)).commit();
        if (!ok) throw new IllegalStateException("Could not save");
    }

    static JSONObject load(Context context) {
        try {
            android.content.SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String iv = prefs.getString("iv", null), data = prefs.getString("data", null);
            if (iv == null || data == null) return null;
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)));
            return new JSONObject(new String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), StandardCharsets.UTF_8));
        } catch (Exception e) { return null; }
    }
}
