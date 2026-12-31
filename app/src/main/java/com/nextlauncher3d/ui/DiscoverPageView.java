package com.nextlauncher3d.ui;

import android.app.SearchManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Xml;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Minus-One (-1) Google Discover Page:
 * - Official Google Search / Voice / Lens shortcuts + 1-tap "Open Live Google Discover" launcher
 * - Quick Google Ecosystem row (Search, YouTube, Maps, Weather, News, Translate)
 * - Live RSS headlines feed (Google News India) with category tabs & offline-safe fallback
 * - Toggle ON/OFF anytime inside Launcher Settings → Home Pages & Discover
 */
public class DiscoverPageView extends FrameLayout {
    private static final String[] CATEGORIES = {"Top Stories", "India", "Tech", "Sports", "Business"};
    private static final String[] FEED_URLS = {
            "https://news.google.com/rss?hl=en-IN&gl=IN&ceid=IN:en",
            "https://news.google.com/rss/headlines/section/topic/NATION?hl=en-IN&gl=IN&ceid=IN:en",
            "https://news.google.com/rss/headlines/section/topic/TECHNOLOGY?hl=en-IN&gl=IN&ceid=IN:en",
            "https://news.google.com/rss/headlines/section/topic/SPORTS?hl=en-IN&gl=IN:en",
            "https://news.google.com/rss/headlines/section/topic/BUSINESS?hl=en-IN&gl=IN&ceid=IN:en"
    };

    private static final class Article {
        final String title;
        final String source;
        final String link;
        final String pubDate;
        Article(String title, String source, String link, String pubDate) {
            this.title = title;
            this.source = source;
            this.link = link;
            this.pubDate = pubDate;
        }
    }

    private final LinearLayout chipsRow;
    private final TextView[] chipViews = new TextView[CATEGORIES.length];
    private final LinearLayout feedBox;
    private final TextView statusLabel;
    private final TextView refreshBtn;
    private final TextView openDiscoverHero;
    private final TextView headerTitle;
    private final LinearLayout searchBar;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<Integer, List<Article>> cache = new HashMap<>();

    private int activeCategory = 0;
    private int accent = Color.parseColor("#00E5FF");
    private boolean hasLoadedOnce = false;

    public DiscoverPageView(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#C6050B16"));

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(8), dp(14), dp(22));

        // Header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(2), dp(2), dp(2), dp(10));

        LinearLayout titleCol = new LinearLayout(context);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        headerTitle = new TextView(context);
        headerTitle.setText("Discover");
        headerTitle.setTextColor(Color.WHITE);
        headerTitle.setTextSize(24f);
        headerTitle.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        titleCol.addView(headerTitle);

        TextView dateTxt = new TextView(context);
        dateTxt.setText(new SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).format(new Date()));
        dateTxt.setTextColor(Color.parseColor("#A4C2E0"));
        dateTxt.setTextSize(11.8f);
        titleCol.addView(dateTxt);
        header.addView(titleCol, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        refreshBtn = new TextView(context);
        refreshBtn.setText("↻  Refresh");
        refreshBtn.setTextColor(accent);
        refreshBtn.setTextSize(11.5f);
        refreshBtn.setTypeface(null, Typeface.BOLD);
        refreshBtn.setPadding(dp(12), dp(8), dp(12), dp(8));
        refreshBtn.setClickable(true);
        refreshBtn.setOnClickListener(v -> loadFeed(activeCategory, true));
        header.addView(refreshBtn);
        content.addView(header);

        // Google Search Pill Bar
        searchBar = new LinearLayout(context);
        searchBar.setOrientation(LinearLayout.HORIZONTAL);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        searchBar.setPadding(dp(16), dp(12), dp(10), dp(12));
        searchBar.setClickable(true);

        TextView gLogo = new TextView(context);
        gLogo.setText("G");
        gLogo.setTextSize(19f);
        gLogo.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        gLogo.setTextColor(Color.parseColor("#4285F4"));
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        gLp.rightMargin = dp(12);
        searchBar.addView(gLogo, gLp);

        TextView searchHint = new TextView(context);
        searchHint.setText("Search Google…");
        searchHint.setTextColor(Color.parseColor("#C6DAEE"));
        searchHint.setTextSize(14.5f);
        searchBar.addView(searchHint, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView micBtn = new TextView(context);
        micBtn.setText("🎤");
        micBtn.setTextSize(16f);
        micBtn.setPadding(dp(10), dp(2), dp(8), dp(2));
        micBtn.setClickable(true);
        micBtn.setOnClickListener(v -> openVoiceSearch());
        searchBar.addView(micBtn);

        TextView lensBtn = new TextView(context);
        lensBtn.setText("📷");
        lensBtn.setTextSize(16f);
        lensBtn.setPadding(dp(8), dp(2), dp(6), dp(2));
        lensBtn.setClickable(true);
        lensBtn.setOnClickListener(v -> openGoogleLens());
        searchBar.addView(lensBtn);

        searchBar.setOnClickListener(v -> openGoogleSearch());
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        sbLp.bottomMargin = dp(10);
        content.addView(searchBar, sbLp);

        // Hero Card: Open official live Google Discover app directly
        openDiscoverHero = new TextView(context);
        openDiscoverHero.setText("✨   Open Live Google Discover Feed   →");
        openDiscoverHero.setTextColor(Color.WHITE);
        openDiscoverHero.setTextSize(13f);
        openDiscoverHero.setTypeface(null, Typeface.BOLD);
        openDiscoverHero.setGravity(Gravity.CENTER);
        openDiscoverHero.setPadding(dp(14), dp(12), dp(14), dp(12));
        openDiscoverHero.setClickable(true);
        openDiscoverHero.setOnClickListener(v -> openGoogleAppDiscover());
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hLp.bottomMargin = dp(10);
        content.addView(openDiscoverHero, hLp);

        // Quick Shortcuts Row
        LinearLayout quickRow = new LinearLayout(context);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        String[][] shortcuts = {
                {"🔍", "Search", "https://www.google.com"},
                {"▶", "YouTube", "https://m.youtube.com"},
                {"📍", "Maps", "https://maps.google.com"},
                {"🌤", "Weather", "https://www.google.com/search?q=weather"},
                {"📰", "News", "https://news.google.com"},
                {"文", "Translate", "https://translate.google.com"}
        };
        for (int i = 0; i < shortcuts.length; i++) {
            final String url = shortcuts[i][2];
            LinearLayout item = new LinearLayout(context);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(2), dp(8), dp(2), dp(8));
            item.setClickable(true);
            GradientDrawable qBg = new GradientDrawable();
            qBg.setColor(Color.parseColor("#24FFFFFF"));
            qBg.setCornerRadius(dp(12));
            item.setBackground(qBg);

            TextView ic = new TextView(context);
            ic.setText(shortcuts[i][0]);
            ic.setTextSize(15f);
            ic.setTextColor(Color.WHITE);
            ic.setGravity(Gravity.CENTER);
            item.addView(ic);

            TextView lb = new TextView(context);
            lb.setText(shortcuts[i][1]);
            lb.setTextSize(9.5f);
            lb.setTextColor(Color.parseColor("#CFE3F8"));
            lb.setSingleLine(true);
            lb.setGravity(Gravity.CENTER);
            item.addView(lb);

            item.setOnClickListener(v -> openUrl(url));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            if (i < shortcuts.length - 1) ilp.rightMargin = dp(5);
            quickRow.addView(item, ilp);
        }
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        qrLp.bottomMargin = dp(12);
        content.addView(quickRow, qrLp);

        // Category Chips
        chipsRow = new LinearLayout(context);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < CATEGORIES.length; i++) {
            final int idx = i;
            TextView chip = new TextView(context);
            chip.setText(CATEGORIES[i]);
            chip.setTextSize(10.5f);
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(true);
            chip.setEllipsize(TextUtils.TruncateAt.END);
            chip.setPadding(dp(6), dp(8), dp(6), dp(8));
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                activeCategory = idx;
                styleChips();
                loadFeed(idx, false);
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            if (i < CATEGORIES.length - 1) clp.rightMargin = dp(4);
            chipsRow.addView(chip, clp);
            chipViews[i] = chip;
        }
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        crLp.bottomMargin = dp(8);
        content.addView(chipsRow, crLp);

        statusLabel = new TextView(context);
        statusLabel.setText("Swipe right for Home Page 1  •  Live feed loads automatically");
        statusLabel.setTextColor(Color.parseColor("#8EB0D2"));
        statusLabel.setTextSize(10.8f);
        statusLabel.setPadding(dp(4), dp(2), dp(4), dp(8));
        content.addView(statusLabel);

        feedBox = new LinearLayout(context);
        feedBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(feedBox);

        scroll.addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        applyTheme(accent);
    }

    public void applyTheme(int accentColor) {
        this.accent = accentColor;
        refreshBtn.setTextColor(accentColor);
        GradientDrawable rBg = new GradientDrawable();
        rBg.setColor(Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent)));
        rBg.setCornerRadius(dp(14));
        rBg.setStroke(dp(1), Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent)));
        refreshBtn.setBackground(rBg);

        GradientDrawable sbBg = new GradientDrawable();
        sbBg.setColor(Color.parseColor("#DD0F1B2E"));
        sbBg.setCornerRadius(dp(26));
        sbBg.setStroke(dp(1), Color.argb(120, 255, 255, 255));
        searchBar.setBackground(sbBg);

        GradientDrawable hBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.argb(175, 66, 133, 244), Color.argb(175, Color.red(accent), Color.green(accent), Color.blue(accent))});
        hBg.setCornerRadius(dp(16));
        openDiscoverHero.setBackground(hBg);

        styleChips();
    }

    private void styleChips() {
        for (int i = 0; i < chipViews.length; i++) {
            boolean sel = (i == activeCategory);
            TextView tv = chipViews[i];
            tv.setTextColor(sel ? Color.parseColor("#040B16") : Color.WHITE);
            tv.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(12));
            gd.setColor(sel ? accent : Color.parseColor("#24FFFFFF"));
            gd.setStroke(dp(1), sel ? accent : Color.parseColor("#33FFFFFF"));
            tv.setBackground(gd);
        }
    }

    public void ensureLoaded() {
        if (!hasLoadedOnce) {
            hasLoadedOnce = true;
            loadFeed(activeCategory, false);
        }
    }

    private void loadFeed(int categoryIdx, boolean forceRefresh) {
        if (!forceRefresh && cache.containsKey(categoryIdx)) {
            renderArticles(cache.get(categoryIdx), CATEGORIES[categoryIdx] + " (cached)");
            return;
        }
        statusLabel.setText("Loading " + CATEGORIES[categoryIdx] + " headlines…");
        feedBox.removeAllViews();

        final String feedUrl = FEED_URLS[Math.max(0, Math.min(FEED_URLS.length - 1, categoryIdx))];
        executor.execute(() -> {
            List<Article> parsed = fetchRss(feedUrl);
            mainHandler.post(() -> {
                if (!parsed.isEmpty()) {
                    cache.put(categoryIdx, parsed);
                    renderArticles(parsed, "Live • " + CATEGORIES[categoryIdx] + " (" + parsed.size() + " stories)");
                } else {
                    renderOfflineFallback();
                }
            });
        });
    }

    private List<Article> fetchRss(String urlStr) {
        List<Article> list = new ArrayList<>();
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(7000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 NextLauncher3D");
            if (conn.getResponseCode() != 200) return list;

            InputStream in = conn.getInputStream();
            XmlPullParser p = Xml.newPullParser();
            p.setInput(in, "UTF-8");

            boolean inItem = false;
            String title = "", link = "", source = "", pubDate = "";
            int ev = p.getEventType();
            while (ev != XmlPullParser.END_DOCUMENT && list.size() < 16) {
                String name = p.getName();
                if (ev == XmlPullParser.START_TAG) {
                    if ("item".equalsIgnoreCase(name)) {
                        inItem = true;
                        title = ""; link = ""; source = ""; pubDate = "";
                    } else if (inItem && "title".equalsIgnoreCase(name)) {
                        title = safeText(p.nextText());
                    } else if (inItem && "link".equalsIgnoreCase(name)) {
                        link = safeText(p.nextText());
                    } else if (inItem && "source".equalsIgnoreCase(name)) {
                        source = safeText(p.nextText());
                    } else if (inItem && "pubDate".equalsIgnoreCase(name)) {
                        pubDate = safeText(p.nextText());
                    }
                } else if (ev == XmlPullParser.END_TAG && "item".equalsIgnoreCase(name) && inItem) {
                    inItem = false;
                    if (!title.isEmpty() && !link.isEmpty()) {
                        if (source.isEmpty() && title.contains(" - ")) {
                            int idx = title.lastIndexOf(" - ");
                            source = title.substring(idx + 3).trim();
                            title = title.substring(0, idx).trim();
                        }
                        if (pubDate.length() > 16) pubDate = pubDate.substring(0, 16);
                        list.add(new Article(title, source.isEmpty() ? "Google News" : source, link, pubDate));
                    }
                }
                ev = p.next();
            }
            in.close();
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return list;
    }

    private String safeText(String s) {
        return s == null ? "" : s.trim();
    }

    private void renderArticles(List<Article> articles, String statusText) {
        statusLabel.setText(statusText);
        feedBox.removeAllViews();
        for (Article a : articles) {
            LinearLayout card = new LinearLayout(getContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.setClickable(true);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor("#CC0E192B"));
            bg.setCornerRadius(dp(16));
            bg.setStroke(dp(1), Color.parseColor("#2AFFFFFF"));
            card.setBackground(bg);

            TextView meta = new TextView(getContext());
            meta.setText(a.source.toUpperCase(Locale.getDefault()) + (a.pubDate.isEmpty() ? "" : "  •  " + a.pubDate));
            meta.setTextColor(accent);
            meta.setTextSize(10f);
            meta.setTypeface(null, Typeface.BOLD);
            card.addView(meta);

            TextView t = new TextView(getContext());
            t.setText(a.title);
            t.setTextColor(Color.WHITE);
            t.setTextSize(13.8f);
            t.setLineSpacing(dp(2), 1f);
            t.setPadding(0, dp(5), 0, dp(2));
            card.addView(t);

            card.setOnClickListener(v -> openUrl(a.link));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            feedBox.addView(card, lp);
        }
    }

    private void renderOfflineFallback() {
        statusLabel.setText("Offline or network blocked • Tap Refresh or open Google Discover above");
        feedBox.removeAllViews();
        String[][] links = {
                {"Open Google News India", "Latest national, world & tech stories", "https://news.google.com/home?hl=en-IN&gl=IN&ceid=IN:en"},
                {"Google Weather Forecast", "Live temperature & rain radar", "https://www.google.com/search?q=weather"},
                {"Trending on YouTube", "Videos, music & live news", "https://m.youtube.com/feed/trending"}
        };
        for (String[] row : links) {
            LinearLayout card = new LinearLayout(getContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(13), dp(14), dp(13));
            card.setClickable(true);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor("#CC0E192B"));
            bg.setCornerRadius(dp(16));
            bg.setStroke(dp(1), Color.argb(100, Color.red(accent), Color.green(accent), Color.blue(accent)));
            card.setBackground(bg);

            TextView t = new TextView(getContext());
            t.setText(row[0] + "  →");
            t.setTextColor(Color.WHITE);
            t.setTextSize(14f);
            t.setTypeface(null, Typeface.BOLD);
            card.addView(t);

            TextView s = new TextView(getContext());
            s.setText(row[1]);
            s.setTextColor(Color.parseColor("#A4C2E0"));
            s.setTextSize(11.5f);
            s.setPadding(0, dp(3), 0, 0);
            card.addView(s);

            card.setOnClickListener(v -> openUrl(row[2]));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            feedBox.addView(card, lp);
        }
    }

    private void openGoogleAppDiscover() {
        try {
            Intent i = getContext().getPackageManager().getLaunchIntentForPackage("com.google.android.googlequicksearchbox");
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i);
                return;
            }
        } catch (Exception ignored) {}
        openUrl("https://www.google.com");
    }

    private void openGoogleSearch() {
        try {
            Intent i = new Intent(Intent.ACTION_WEB_SEARCH);
            i.putExtra(SearchManager.QUERY, "");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Exception e) {
            openUrl("https://www.google.com");
        }
    }

    private void openVoiceSearch() {
        try {
            Intent i = new Intent("android.intent.action.VOICE_COMMAND");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Exception e) {
            try {
                Intent i2 = new Intent(android.speech.RecognizerIntent.ACTION_WEB_SEARCH);
                i2.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i2);
            } catch (Exception ex) {
                Toast.makeText(getContext(), "Voice search unavailable", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void openGoogleLens() {
        try {
            Intent lens = getContext().getPackageManager().getLaunchIntentForPackage("com.google.ar.lens");
            if (lens != null) {
                lens.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(lens);
                return;
            }
            getContext().startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(getContext(), "Camera/Lens unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private void openUrl(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Exception e) {
            Toast.makeText(getContext(), "Browser unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
