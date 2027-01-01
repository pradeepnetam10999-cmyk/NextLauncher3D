package com.nextlauncher3d.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Xml;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Minus-One (-1) Live Google Discover Feed Page:
 * - Default mode ("🌐 Live Google"): Embedded hardware-accelerated WebView loading Google's
 *   real live mobile Discover / Search feed (https://www.google.com/?igu=1) with cookies,
 *   JavaScript, dark-friendly background, Back/Reload/Open-Google-App controls!
 * - Fast mode ("⚡ Fast Feed"): Ultra-light native Google News India RSS card reader!
 */
public class DiscoverPageView extends FrameLayout {
    private static final String LIVE_GOOGLE_URL = "https://www.google.com/?igu=1";
    private static final String[] CATEGORIES = {"Top", "India", "Tech", "Sports", "Biz"};
    private static final String[] FEED_URLS = {
            "https://news.google.com/rss?hl=en-IN&gl=IN&ceid=IN:en",
            "https://news.google.com/rss/headlines/section/topic/NATION?hl=en-IN&gl=IN&ceid=IN:en",
            "https://news.google.com/rss/headlines/section/topic/TECHNOLOGY?hl=en-IN&gl=IN&ceid=IN:en",
            "https://news.google.com/rss/headlines/section/topic/SPORTS?hl=en-IN&gl=IN&ceid=IN:en",
            "https://news.google.com/rss/headlines/section/topic/BUSINESS?hl=en-IN&gl=IN&ceid=IN:en"
    };

    private static final class Article {
        final String title, source, link, pubDate;
        Article(String title, String source, String link, String pubDate) {
            this.title = title; this.source = source; this.link = link; this.pubDate = pubDate;
        }
    }

    private final TextView liveTabBtn;
    private final TextView fastTabBtn;
    private final TextView backBtn;
    private final TextView reloadBtn;
    private final TextView appBtn;
    private final ProgressBar progressBar;
    private final FrameLayout webContainer;
    private WebView webView;
    private final LinearLayout fastFeedContainer;
    private final TextView[] chipViews = new TextView[CATEGORIES.length];
    private final TextView statusLabel;
    private final LinearLayout feedBox;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<Integer, List<Article>> cache = new HashMap<>();

    private boolean showLiveWeb = true;
    private boolean webLoaded = false;
    private boolean rssLoaded = false;
    private int activeCategory = 0;
    private int accent = Color.parseColor("#00E5FF");

    public DiscoverPageView(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#E6060C18"));

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        // Sleek compact top control bar (swipe right on this bar ALWAYS returns to Page 1!)
        LinearLayout topBar = new LinearLayout(context);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(10), dp(6), dp(10), dp(6));
        topBar.setBackgroundColor(Color.parseColor("#CC0A1426"));

        liveTabBtn = makePill("🌐 Live Google", true);
        liveTabBtn.setOnClickListener(v -> switchMode(true));
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lLp.rightMargin = dp(6);
        topBar.addView(liveTabBtn, lLp);

        fastTabBtn = makePill("⚡ Fast Feed", false);
        fastTabBtn.setOnClickListener(v -> switchMode(false));
        topBar.addView(fastTabBtn);

        topBar.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));

        backBtn = makeIconBtn("←");
        backBtn.setOnClickListener(v -> {
            if (showLiveWeb && webView != null && webView.canGoBack()) webView.goBack();
        });
        topBar.addView(backBtn);

        reloadBtn = makeIconBtn("↻");
        reloadBtn.setOnClickListener(v -> {
            if (showLiveWeb) {
                ensureWebView();
                webView.reload();
            } else {
                loadFeed(activeCategory, true);
            }
        });
        topBar.addView(reloadBtn);

        appBtn = makeIconBtn("↗");
        appBtn.setOnClickListener(v -> openGoogleAppDiscover());
        topBar.addView(appBtn);

        root.addView(topBar);

        progressBar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(GONE);
        root.addView(progressBar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(3)));

        FrameLayout body = new FrameLayout(context);

        // 1. Live Google Discover WebView Container
        webContainer = new FrameLayout(context);
        body.addView(webContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // 2. Fast RSS Feed Container (optional lightweight mode)
        fastFeedContainer = new LinearLayout(context);
        fastFeedContainer.setOrientation(LinearLayout.VERTICAL);
        fastFeedContainer.setVisibility(GONE);

        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(10), dp(12), dp(18));

        LinearLayout chipsRow = new LinearLayout(context);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < CATEGORIES.length; i++) {
            final int idx = i;
            TextView chip = new TextView(context);
            chip.setText(CATEGORIES[i]);
            chip.setTextSize(11f);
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
        content.addView(chipsRow);

        statusLabel = new TextView(context);
        statusLabel.setText("Swipe right for Home Page 1");
        statusLabel.setTextColor(Color.parseColor("#8EB0D2"));
        statusLabel.setTextSize(10.8f);
        statusLabel.setPadding(dp(4), dp(8), dp(4), dp(8));
        content.addView(statusLabel);

        feedBox = new LinearLayout(context);
        feedBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(feedBox);

        scroll.addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        fastFeedContainer.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        body.addView(fastFeedContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        root.addView(body, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(root, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        applyTheme(accent);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void ensureWebView() {
        if (webView != null) return;
        try {
            webView = new WebView(getContext());
            webView.setBackgroundColor(Color.parseColor("#111622"));
            WebSettings ws = webView.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setDomStorageEnabled(true);
            ws.setDatabaseEnabled(true);
            ws.setLoadWithOverviewMode(true);
            ws.setUseWideViewPort(true);
            ws.setSupportZoom(false);
            ws.setBuiltInZoomControls(false);
            ws.setCacheMode(WebSettings.LOAD_DEFAULT);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ws.setForceDark(WebSettings.FORCE_DARK_AUTO);
            }
            CookieManager.getInstance().setAcceptCookie(true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
            }
            webView.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    String url = request.getUrl() != null ? request.getUrl().toString() : "";
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        return false; // Keep browsing smoothly inside Discover page!
                    }
                    try {
                        getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (Exception ignored) {}
                    return true;
                }
            });
            webView.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onProgressChanged(WebView view, int newProgress) {
                    if (newProgress >= 100) {
                        progressBar.setVisibility(GONE);
                    } else {
                        progressBar.setVisibility(VISIBLE);
                        progressBar.setProgress(newProgress);
                    }
                }
            });
            webContainer.addView(webView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } catch (Throwable t) {
            // Fallback cleanly to Fast Feed if WebView component is missing on device
            showLiveWeb = false;
            switchMode(false);
        }
    }

    private void switchMode(boolean liveGoogle) {
        this.showLiveWeb = liveGoogle;
        styleModePills();
        if (liveGoogle) {
            fastFeedContainer.setVisibility(GONE);
            webContainer.setVisibility(VISIBLE);
            backBtn.setVisibility(VISIBLE);
            ensureWebView();
            if (webView != null && !webLoaded) {
                webLoaded = true;
                webView.loadUrl(LIVE_GOOGLE_URL);
            }
        } else {
            webContainer.setVisibility(GONE);
            fastFeedContainer.setVisibility(VISIBLE);
            backBtn.setVisibility(GONE);
            progressBar.setVisibility(GONE);
            if (!rssLoaded) {
                rssLoaded = true;
                loadFeed(activeCategory, false);
            }
        }
    }

    public void ensureLoaded() {
        switchMode(showLiveWeb);
    }

    public boolean handleBackInsideDiscover() {
        if (showLiveWeb && webView != null && webView.canGoBack()) {
            webView.goBack();
            return true;
        }
        return false;
    }

    public void applyTheme(int accentColor) {
        this.accent = accentColor;
        styleModePills();
        styleChips();
    }

    private void styleModePills() {
        styleOnePill(liveTabBtn, showLiveWeb);
        styleOnePill(fastTabBtn, !showLiveWeb);
    }

    private void styleOnePill(TextView tv, boolean active) {
        tv.setTextColor(active ? Color.parseColor("#040B16") : Color.WHITE);
        tv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(14));
        gd.setColor(active ? accent : Color.parseColor("#28FFFFFF"));
        gd.setStroke(dp(1), active ? accent : Color.parseColor("#44FFFFFF"));
        tv.setBackground(gd);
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
                    statusLabel.setText("Offline • Tap ↻ to retry or ↗ to open Google App");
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
                        inItem = true; title = ""; link = ""; source = ""; pubDate = "";
                    } else if (inItem && "title".equalsIgnoreCase(name)) title = safe(p.nextText());
                    else if (inItem && "link".equalsIgnoreCase(name)) link = safe(p.nextText());
                    else if (inItem && "source".equalsIgnoreCase(name)) source = safe(p.nextText());
                    else if (inItem && "pubDate".equalsIgnoreCase(name)) pubDate = safe(p.nextText());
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
        } catch (Exception ignored) {} finally {
            if (conn != null) conn.disconnect();
        }
        return list;
    }

    private void renderArticles(List<Article> articles, String status) {
        statusLabel.setText(status);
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
            t.setPadding(0, dp(4), 0, dp(2));
            card.addView(t);

            card.setOnClickListener(v -> {
                try {
                    getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(a.link))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception ignored) {}
            });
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
        try {
            getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(LIVE_GOOGLE_URL))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(getContext(), "Google App / Browser unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private TextView makePill(String text, boolean active) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextSize(11f);
        tv.setPadding(dp(11), dp(7), dp(11), dp(7));
        tv.setClickable(true);
        styleOnePill(tv, active);
        return tv;
    }

    private TextView makeIconBtn(String glyph) {
        TextView tv = new TextView(getContext());
        tv.setText(glyph);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(15f);
        tv.setPadding(dp(9), dp(5), dp(9), dp(5));
        tv.setClickable(true);
        return tv;
    }

    public void onPause() {
        if (webView != null) webView.onPause();
    }

    public void onResume() {
        if (webView != null) webView.onResume();
    }

    public void shutdown() {
        executor.shutdownNow();
        if (webView != null) {
            try {
                webContainer.removeView(webView);
                webView.destroy();
            } catch (Exception ignored) {}
            webView = null;
        }
    }

    private String safe(String s) { return s == null ? "" : s.trim(); }
    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
