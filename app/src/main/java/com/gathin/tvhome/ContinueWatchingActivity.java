package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.tv.TvContract.WatchNextPrograms;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.util.LruCache;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A shared snapshot from TV Provider, loaded only while the viewer has opted in. */
public class ContinueWatchingActivity extends Activity {
    private static final String TV_LISTINGS = "android.permission.READ_TV_LISTINGS";
    private static final String NETFLIX = "com.netflix.ninja";
    private static final String DISNEY = "com.disney.disneyplus";
    private static final String ENABLED = "enabled";
    private static final int REQUEST_LISTINGS = 1;
    private static final int MAX_ITEMS = 24;
    private static final String[] COLUMNS = {
            WatchNextPrograms.COLUMN_PACKAGE_NAME, WatchNextPrograms.COLUMN_TITLE,
            WatchNextPrograms.COLUMN_TYPE, WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE,
            WatchNextPrograms.COLUMN_INTENT_URI, WatchNextPrograms.COLUMN_THUMBNAIL_URI,
            WatchNextPrograms.COLUMN_POSTER_ART_URI, WatchNextPrograms.COLUMN_EPISODE_TITLE
    };

    private final ExecutorService artwork = Executors.newFixedThreadPool(2);
    private final LruCache<Entry, Bitmap> previewCache = new LruCache<Entry, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(Entry entry, Bitmap bitmap) {
            return bitmap.getAllocationByteCount();
        }
    };
    private SharedPreferences preferences;
    private LinearLayout rows;
    private TextView status;
    private TextView access;
    private String selectedService = NETFLIX;
    private final Map<String, Uri> focusedLinks = new HashMap<>();
    private final Map<String, Integer> scrollPositions = new HashMap<>();
    private View picker;
    private ScrollView titleScroll;
    private View netflixTab;
    private View disneyTab;
    private ImageView preview;
    private TextView previewStatus;
    private CancellationSignal previewLoading;
    private Runnable pendingPreview;
    private TextView close;
    private CancellationSignal loading;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("continue_watching", MODE_PRIVATE);
        if (preferences.contains("tmdb_token")) preferences.edit().remove("tmdb_token").apply();
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24), dp(24), dp(24), dp(16));
        panel.setBackgroundResource(R.drawable.home_panel_bg);

        TextView title = new TextView(this);
        title.setText(R.string.continue_watching);
        title.setTextColor(Color.WHITE);
        title.setTextSize(25);
        panel.addView(title);

        status = new TextView(this);
        status.setTextColor(0xFFD4E3F2);
        status.setTextSize(15);
        status.setPadding(0, dp(12), 0, dp(12));
        panel.addView(status);

        picker = createPicker();
        LinearLayout.LayoutParams pickerSize = new LinearLayout.LayoutParams(-1, 0, 1);
        pickerSize.topMargin = dp(14);
        panel.addView(picker, pickerSize);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        access = button();
        access.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams accessSize = new LinearLayout.LayoutParams(-2, dp(46));
        accessSize.setMarginEnd(dp(12));
        actions.addView(access, accessSize);
        close = button();
        close.setText(R.string.continue_close);
        close.setOnClickListener(v -> finish());
        close.setGravity(Gravity.CENTER);
        actions.addView(close, new LinearLayout.LayoutParams(dp(144), dp(46)));
        LinearLayout.LayoutParams footer = new LinearLayout.LayoutParams(-1, -2);
        footer.topMargin = dp(10);
        panel.addView(actions, footer);
        setContentView(panel);
        picker.setVisibility(View.INVISIBLE);

        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND
                | WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setDimAmount(0.45f);
        getWindow().setGravity(Gravity.TOP | Gravity.END);
        getWindow().setLayout(Math.min(dp(730), getResources().getDisplayMetrics().widthPixels), -1);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override protected void onPause() {
        rememberScroll();
        cancelLoad();
        rows.removeAllViews();
        super.onPause();
    }

    @Override protected void onDestroy() {
        artwork.shutdownNow();
        super.onDestroy();
    }

    private void refresh() {
        cancelLoad();
        rows.removeAllViews();
        boolean enabled = preferences.getBoolean(ENABLED, false);
        boolean canRead = enabled && checkSelfPermission(TV_LISTINGS) == PackageManager.PERMISSION_GRANTED;
        picker.setVisibility(View.INVISIBLE);
        status.setVisibility(View.VISIBLE);
        access.setVisibility(View.GONE);
        if (!canRead) {
            status.setText(enabled ? R.string.continue_permission_denied : R.string.continue_shared_notice);
            showAccessAction(R.string.continue_enable, false, () -> {
                if (checkSelfPermission(TV_LISTINGS) == PackageManager.PERMISSION_GRANTED) {
                    enable();
                } else {
                    requestPermissions(new String[]{TV_LISTINGS}, REQUEST_LISTINGS);
                }
            });
            access.requestFocus();
            return;
        }
        status.setText(R.string.continue_loading);
        close.requestFocus();

        String token = TmdbCredential.read(this);
        TmdbPosters posters = token == null ? null : new TmdbPosters(token);
        CancellationSignal signal = new CancellationSignal();
        loading = signal;
        new Thread(() -> {
            try {
                List<Entry> result = loadEntries(signal);
                runOnUiThread(() -> {
                    if (loading != signal) return;
                    showEntries(result, signal, posters);
                });
            } catch (OperationCanceledException ignored) {
                // This panel was closed or reopened before the query completed.
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (loading != signal) return;
                    loading = null;
                    status.setText(R.string.continue_unavailable);
                    showAccessAction(R.string.continue_retry, false, this::refresh);
                    if (close.hasFocus()) access.requestFocus();
                });
            }
        }, "continue-watching").start();
    }

    private void showAccessAction(int label, boolean secondary, Runnable action) {
        access.setText(secondary ? "" : getText(label));
        access.setContentDescription(secondary ? getText(label) : null);
        access.setCompoundDrawablesRelativeWithIntrinsicBounds(
                secondary ? R.drawable.ic_settings : 0, 0, 0, 0);
        access.setVisibility(View.VISIBLE);
        access.setOnClickListener(view -> action.run());
        if (!secondary) {
            access.setBackgroundResource(R.drawable.settings_choice_bg);
            return;
        }
        StateListDrawable background = new StateListDrawable();
        GradientDrawable focused = roundedTile(0xFF25384A);
        focused.setStroke(dp(2), 0xFFB9E7C7);
        background.addState(new int[]{android.R.attr.state_focused}, focused);
        background.addState(new int[0], new ColorDrawable(Color.TRANSPARENT));
        access.setBackground(background);
    }

    private void confirmDisable() {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.continue_disable)
                .setMessage(R.string.continue_disable_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.continue_turn_off, (d, which) -> {
                    preferences.edit().remove(ENABLED).apply();
                    focusedLinks.clear();
                    scrollPositions.clear();
                    refresh();
                })
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void enable() {
        preferences.edit().putBoolean(ENABLED, true).apply();
        refresh();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != REQUEST_LISTINGS) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            enable();
        } else {
            new android.app.AlertDialog.Builder(this)
                    .setMessage(R.string.continue_permission_denied)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        }
    }

    private List<Entry> loadEntries(CancellationSignal signal) {
        List<Entry> entries = new ArrayList<>();
        Set<Uri> seen = new HashSet<>();
        try (Cursor cursor = getContentResolver().query(WatchNextPrograms.CONTENT_URI, COLUMNS,
                null, null, WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS + " DESC", signal)) {
            if (cursor == null) throw new IllegalStateException("Watch Next returned no cursor");
            while (entries.size() < MAX_ITEMS && cursor.moveToNext()) {
                String pkg = cursor.getString(0);
                if (!NETFLIX.equals(pkg) && !DISNEY.equals(pkg)) continue;
                String title = cursor.getString(1);
                int type = cursor.getInt(2);
                int next = cursor.getInt(3);
                if (TextUtils.isEmpty(title) || cursor.isNull(2) || cursor.isNull(3)
                        || (type != WatchNextPrograms.TYPE_MOVIE && type != WatchNextPrograms.TYPE_TV_EPISODE)
                        || (next != WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE
                            && next != WatchNextPrograms.WATCH_NEXT_TYPE_NEXT)) continue;
                Uri link = playbackLink(pkg, cursor.getString(4));
                if (link != null && seen.add(link)) {
                    boolean movie = type == WatchNextPrograms.TYPE_MOVIE;
                    String posterTitle = movie ? title : seriesTitle(title, cursor.getString(7));
                    entries.add(new Entry(title, pkg, link, cursor.getString(5), cursor.getString(6),
                            posterTitle, movie));
                }
            }
        }
        return entries;
    }

    private static String seriesTitle(String title, String episodeTitle) {
        if (TextUtils.isEmpty(episodeTitle)) return title;
        if (title.equalsIgnoreCase(episodeTitle)) return "";
        for (String separator : new String[]{" - ", " – ", " · ", ": "}) {
            String suffix = separator + episodeTitle;
            if (title.endsWith(suffix)) return title.substring(0, title.length() - suffix.length());
        }
        return title;
    }

    /** Rebuild a package-scoped VIEW intent from the publisher's HTTPS link. */
    private static Uri playbackLink(String pkg, String encoded) {
        if (TextUtils.isEmpty(encoded)) return null;
        try {
            Intent source = Intent.parseUri(encoded, Intent.URI_INTENT_SCHEME);
            Uri data = source.getData();
            if (!Intent.ACTION_VIEW.equals(source.getAction()) || data == null
                    || !"https".equals(data.getScheme()) || data.getUserInfo() != null
                    || (data.getPort() != -1 && data.getPort() != 443)) return null;
            String host = data.getHost();
            String domain = NETFLIX.equals(pkg) ? "netflix.com" : "disneyplus.com";
            return host != null && (host.equals(domain) || host.endsWith("." + domain))
                    ? data : null;
        } catch (URISyntaxException | IllegalArgumentException invalid) {
            return null;
        }
    }

    private View createPicker() {
        LinearLayout pickerLayout = new LinearLayout(this);
        pickerLayout.setOrientation(LinearLayout.VERTICAL);
        LinearLayout services = new LinearLayout(this);
        netflixTab = serviceTab(NETFLIX, R.string.continue_netflix);
        disneyTab = serviceTab(DISNEY, R.string.continue_disney);
        LinearLayout.LayoutParams firstTab = new LinearLayout.LayoutParams(dp(96), dp(54));
        firstTab.setMarginEnd(dp(8));
        services.addView(netflixTab, firstTab);
        services.addView(disneyTab, new LinearLayout.LayoutParams(dp(96), dp(54)));
        pickerLayout.addView(services);

        LinearLayout content = new LinearLayout(this);
        LinearLayout.LayoutParams contentSize = new LinearLayout.LayoutParams(-1, 0, 1);
        contentSize.topMargin = dp(12);
        contentSize.bottomMargin = dp(12);
        pickerLayout.addView(content, contentSize);

        titleScroll = new ScrollView(this);
        titleScroll.setFocusable(false);
        titleScroll.setVerticalScrollBarEnabled(false);
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        titleScroll.addView(rows);
        LinearLayout.LayoutParams listSize = new LinearLayout.LayoutParams(0, -1, 2);
        listSize.setMarginEnd(dp(18));
        content.addView(titleScroll, listSize);

        LinearLayout stage = new LinearLayout(this);
        stage.setOrientation(LinearLayout.VERTICAL);
        stage.setPadding(dp(12), dp(12), dp(12), dp(8));
        stage.setBackground(roundedTile(0xFF0D1929));
        content.addView(stage, new LinearLayout.LayoutParams(0, -1, 3));

        preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout artworkWell = new FrameLayout(this);
        artworkWell.setBackground(roundedTile(0xFF0A1423));
        artworkWell.setClipToOutline(true);
        stage.addView(artworkWell, new LinearLayout.LayoutParams(-1, 0, 1));
        artworkWell.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        previewStatus = new TextView(this);
        previewStatus.setGravity(Gravity.CENTER);
        previewStatus.setPadding(dp(16), dp(8), dp(16), dp(8));
        previewStatus.setTextColor(0xFFD4E3F2);
        previewStatus.setTextSize(16);
        previewStatus.setVisibility(View.GONE);
        artworkWell.addView(previewStatus, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));

        return pickerLayout;
    }

    private View serviceTab(String pkg, int label) {
        Drawable logo = serviceArtwork(pkg);
        View tab;
        if (logo == null) {
            TextView fallback = button();
            fallback.setText(label);
            fallback.setGravity(Gravity.CENTER);
            tab = fallback;
        } else {
            FrameLayout frame = new FrameLayout(this);
            frame.setBackground(roundedTile(0xFF242B34));
            frame.setClipToOutline(true);
            StateListDrawable outline = new StateListDrawable();
            GradientDrawable focused = roundedTile(Color.TRANSPARENT);
            focused.setStroke(dp(2), 0xFFB9E7C7);
            GradientDrawable selected = roundedTile(Color.TRANSPARENT);
            selected.setStroke(dp(2), 0xFF4DAE6D);
            outline.addState(new int[]{android.R.attr.state_focused}, focused);
            outline.addState(new int[]{android.R.attr.state_selected}, selected);
            outline.addState(new int[0], new ColorDrawable(Color.TRANSPARENT));
            frame.setForeground(outline);
            ImageView image = new ImageView(this);
            boolean banner = AppAdapter.isBannerShaped(logo.getIntrinsicWidth(), logo.getIntrinsicHeight());
            image.setScaleType(banner ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
            image.setImageDrawable(logo);
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            frame.addView(image, new FrameLayout.LayoutParams(-1, -1));
            frame.setFocusable(true);
            frame.setClickable(true);
            frame.setContentDescription(getText(label));
            tab = frame;
        }
        tab.setId(View.generateViewId());
        return tab;
    }

    private Drawable serviceArtwork(String pkg) {
        PackageManager manager = getPackageManager();
        Intent leanback = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg);
        ResolveInfo launcher = manager.resolveActivity(leanback, 0);
        if (launcher != null && launcher.activityInfo != null) {
            Drawable banner = launcher.activityInfo.loadBanner(manager);
            if (banner != null) return banner;
        }
        try {
            return manager.getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException missing) {
            return null;
        }
    }

    private void showEntries(List<Entry> entries, CancellationSignal signal, TmdbPosters posters) {
        status.setText(R.string.continue_empty);
        status.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        showAccessAction(R.string.continue_disable, true, this::confirmDisable);
        if (entries.isEmpty()) return;
        picker.setVisibility(View.VISIBLE);
        netflixTab.setOnClickListener(v -> showService(entries, NETFLIX, signal, posters));
        disneyTab.setOnClickListener(v -> showService(entries, DISNEY, signal, posters));
        if (entries.stream().noneMatch(entry -> selectedService.equals(entry.pkg))) {
            selectedService = entries.get(0).pkg;
        }
        showService(entries, selectedService, signal, posters);
    }

    private void showService(List<Entry> entries, String service, CancellationSignal signal, TmdbPosters posters) {
        rememberScroll();
        selectedService = service;
        netflixTab.setSelected(NETFLIX.equals(service));
        disneyTab.setSelected(DISNEY.equals(service));
        int tabId = NETFLIX.equals(service) ? netflixTab.getId() : disneyTab.getId();
        cancelPreview();
        rows.removeAllViews();
        Uri remembered = focusedLinks.get(service);
        View restored = null;
        for (Entry entry : entries) {
            if (!service.equals(entry.pkg)) continue;
            TextView row = button();
            row.setId(View.generateViewId());
            row.setNextFocusLeftId(tabId);
            row.setText(entry.title);
            row.setTag(entry);
            row.setMinHeight(dp(48));
            row.setPadding(dp(18), dp(5), dp(18), dp(5));
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
            size.bottomMargin = dp(6);
            if (entry.link.equals(remembered)) restored = row;
            row.setOnClickListener(v -> {
                focusedLinks.put(service, entry.link);
                openEntry(entry);
            });
            row.setOnFocusChangeListener((view, focused) -> {
                if (focused) {
                    focusedLinks.put(service, entry.link);
                    showPreview(entry, signal, DISNEY.equals(service) ? posters : null);
                }
            });
            rows.addView(row, size);
        }

        if (rows.getChildCount() == 0) {
            netflixTab.setNextFocusDownId(View.NO_ID);
            disneyTab.setNextFocusDownId(View.NO_ID);
            showPreviewStatus(R.string.continue_service_empty);
            return;
        }
        View first = rows.getChildAt(0);
        View target = restored == null ? first : restored;
        int scroll = restored == null ? 0 : scrollPositions.getOrDefault(service, 0);
        netflixTab.setNextFocusDownId(target.getId());
        disneyTab.setNextFocusDownId(target.getId());
        first.setNextFocusUpId(tabId);
        if (!target.requestFocus()) {
            showPreview((Entry) target.getTag(), signal, DISNEY.equals(service) ? posters : null);
        }
        titleScroll.post(() -> {
            if (loading == signal && target.getParent() == rows && target.hasFocus()) {
                int visibleScroll = Math.max(target.getBottom() - titleScroll.getHeight(),
                        Math.min(scroll, target.getTop()));
                titleScroll.scrollTo(0, visibleScroll);
            }
        });
    }

    private void rememberScroll() {
        if (rows.getChildCount() > 0) scrollPositions.put(selectedService, titleScroll.getScrollY());
    }

    private void openEntry(Entry entry) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, entry.link).setPackage(entry.pkg));
        } catch (ActivityNotFoundException | SecurityException failure) {
            Toast.makeText(this, R.string.continue_open_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void showPreview(Entry entry, CancellationSignal signal, TmdbPosters posters) {
        cancelPreview();
        Bitmap existing = previewCache.get(entry);
        if (existing != null) {
            preview.setImageBitmap(existing);
            return;
        }

        showPreviewStatus(R.string.continue_artwork_loading);
        CancellationSignal request = new CancellationSignal();
        previewLoading = request;
        pendingPreview = () -> artwork.execute(() -> {
            Bitmap result = loadPreview(entry, posters, request);
            runOnUiThread(() -> {
                if (loading != signal || previewLoading != request) return;
                if (result == null) {
                    showPreviewStatus(R.string.continue_artwork_unavailable);
                    return;
                }
                previewStatus.setVisibility(View.GONE);
                previewCache.put(entry, result);
                preview.setImageBitmap(result);
            });
        });
        preview.postDelayed(pendingPreview, 125);
    }

    private Bitmap loadPreview(Entry entry, TmdbPosters posters, CancellationSignal request) {
        String domain = NETFLIX.equals(entry.pkg) ? "nflxso.net" : "disney.images.edge.bamgrid.com";
        Bitmap result = posters == null ? null : ContinueWatchingArtwork.load(
                TmdbPosters.IMAGE_HOST, posters.find(entry.posterTitle, entry.movie, request), request);
        if (result == null) result = ContinueWatchingArtwork.load(domain, entry.poster, request);
        if (result == null && !TextUtils.equals(entry.poster, entry.thumbnail)) {
            result = ContinueWatchingArtwork.load(domain, entry.thumbnail, request);
        }
        return result;
    }

    private void showPreviewStatus(int message) {
        previewStatus.setText(message);
        previewStatus.setVisibility(View.VISIBLE);
    }

    private void cancelPreview() {
        if (pendingPreview != null) preview.removeCallbacks(pendingPreview);
        pendingPreview = null;
        if (previewLoading != null) previewLoading.cancel();
        previewLoading = null;
        preview.setImageDrawable(null);
        previewStatus.setVisibility(View.GONE);
    }

    private GradientDrawable roundedTile(int color) {
        GradientDrawable edge = new GradientDrawable();
        edge.setColor(color);
        edge.setCornerRadius(dp(8));
        return edge;
    }

    private void cancelLoad() {
        cancelPreview();
        previewCache.evictAll();
        netflixTab.setOnClickListener(null);
        disneyTab.setOnClickListener(null);
        if (loading != null) {
            loading.cancel();
            loading = null;
        }
    }

    private TextView button() {
        TextView view = new TextView(this, null, 0, R.style.SettingsRow);
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(50)));
        view.setMaxLines(2);
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class Entry {
        final String title;
        final String pkg;
        final Uri link;

        final String thumbnail;
        final String poster;

        final String posterTitle;
        final boolean movie;

        Entry(String title, String pkg, Uri link, String thumbnail, String poster,
                String posterTitle, boolean movie) {
            this.title = title;
            this.pkg = pkg;
            this.link = link;
            this.thumbnail = thumbnail;
            this.poster = poster;
            this.posterTitle = posterTitle;
            this.movie = movie;
        }
    }
}
