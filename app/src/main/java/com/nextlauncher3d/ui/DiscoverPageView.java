package com.nextlauncher3d.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.text.TextUtils;
import android.util.LruCache;
import android.util.Xml;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minus-One (-1) Live Hindi Discover Feed Page:
 * - Default ("डिस्कवर हिंदी"): Rich native Google Discover-style card feed in Hindi with real HD hero
 *   images from NDTV India, Amar Ujala, BBC Hindi, and Google News Hindi fallback.
 * - Optional ("गूगल न्यूज़"): Live Google News Hindi web feed (https://news.google.com/?hl=hi&gl=IN&ceid=IN:hi).
 */
public class DiscoverPageView extends FrameLayout {
    private static final String GOOGLE_NEWS_WEB_URL = "https://news.google.com/?hl=hi&gl=IN&ceid=IN:hi";
    private static final String GOOGLE_SEARCH_WEB_URL = "https://www.google.com/?hl=hi";
    private static final Pattern IMG_SRC_PATTERN = Pattern.compile("<img[^>]+src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]*>");

    private static final String[] CATEGORIES = {
            "आपके लिए", "भारत", "टेक", "खेल", "बिज़नेस", "मनोरंजन", "दुनिया"
    };

    // Live verified Hindi feeds whose IMAGE CDNs ALL return HTTP/2 200 (ABP Live, Dainik Bhaskar, OneIndia, BBC Hindi)
    private static final String[][] CATEGORY_FEEDS = {
            {"https://www.abplive.com/home/feed", "https://www.bhaskar.com/rss-v1--category-1061.xml", "https://hindi.oneindia.com/rss/feeds/hindi-news-fb.xml"},
            {"https://www.abplive.com/news/india/feed", "https://hindi.oneindia.com/rss/feeds/hindi-india-fb.xml", "https://feeds.bbci.co.uk/hindi/india/rss.xml"},
            {"https://www.abplive.com/technology/feed", "https://www.amarujala.com/rss/technology.xml", "https://news.google.com/rss/headlines/section/topic/TECHNOLOGY?hl=hi&gl=IN&ceid=IN:hi"},
            {"https://www.abplive.com/sports/feed", "https://hindi.oneindia.com/rss/feeds/hindi-sports-fb.xml"},
            {"https://www.abplive.com/business/feed", "https://hindi.oneindia.com/rss/feeds/hindi-business-fb.xml"},
            {"https://www.abplive.com/entertainment/feed", "https://hindi.oneindia.com/rss/feeds/hindi-entertainment-fb.xml"},
            {"https://feeds.bbci.co.uk/hindi/rss.xml", "https://www.abplive.com/news/world/feed"}
    };

    private static final class Article {
        final String title;
        final String summary;
        final String source;
        final String link;
        final String imageUrl;
        final String timeLabel;

        Article(String title, String summary, String source, String link, String imageUrl, String timeLabel) {
            this.title = title;
            this.summary = summary;
            this.source = source;
            this.link = link;
            this.imageUrl = imageUrl;
            this.timeLabel = timeLabel;
        }
    }

    private final TextView feedTabBtn;
    private final TextView webTabBtn;
    private final TextView backBtn;
    private final TextView reloadBtn;
    private final ProgressBar progressBar;
    private final TextView pullBanner;

    private final LinearLayout nativeContainer;
    private final ScrollView nativeScroll;
    private final TextView[] chipViews = new TextView[CATEGORIES.length];
    private final TextView statusLabel;
    private final LinearLayout feedBox;
    private final ProgressBar nativeSpinner;

    private final FrameLayout webContainer;
    private WebView webView;

    private final ExecutorService feedExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService imageExecutor = Executors.newFixedThreadPool(3);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<Integer, List<Article>> cache = new HashMap<>();
    private final LruCache<String, Bitmap> imageCache = new LruCache<String, Bitmap>(6 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap bmp) {
            return bmp.getByteCount();
        }
    };

    private boolean showWebMode = false; // Default = rich native Discover card feed!
    private boolean nativeLoaded = false;
    private boolean webLoaded = false;
    private int activeCategory = 0;
    private int accent = Color.parseColor("#00E5FF");
    private float pullStartX = 0f, pullStartY = 0f;
    private boolean isPullTracking = false;
    private boolean pullReady = false;

    public DiscoverPageView(Context context) {
        super(context);
        setBackgroundColor(Color.parseColor("#F0060B15"));

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        // Clean Google Discover-style header with G button + Search pill
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(10), dp(12), dp(6));

        TextView gBtn = new TextView(context);
        gBtn.setText("G");
        gBtn.setTextColor(Color.WHITE);
        gBtn.setTextSize(17f);
        gBtn.setTypeface(null, Typeface.BOLD);
        gBtn.setGravity(Gravity.CENTER);
        GradientDrawable gBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#4285F4"), Color.parseColor("#EA4335")});
        gBg.setShape(GradientDrawable.OVAL);
        gBtn.setBackground(gBg);
        gBtn.setClickable(true);
        gBtn.setOnClickListener(v -> openGoogleAppDiscover());
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(dp(38), dp(38));
        gLp.rightMargin = dp(8);
        header.addView(gBtn, gLp);

        LinearLayout searchPill = new LinearLayout(context);
        searchPill.setOrientation(LinearLayout.HORIZONTAL);
        searchPill.setGravity(Gravity.CENTER_VERTICAL);
        searchPill.setPadding(dp(14), dp(9), dp(14), dp(9));
        GradientDrawable spBg = new GradientDrawable();
        spBg.setColor(Color.parseColor("#CC141F33"));
        spBg.setCornerRadius(dp(20));
        spBg.setStroke(dp(1), Color.parseColor("#35FFFFFF"));
        searchPill.setBackground(spBg);
        searchPill.setClickable(true);
        searchPill.setOnClickListener(v -> openGoogleSearch());

        TextView searchText = new TextView(context);
        searchText.setText("गूगल खोजें  •  ऐप के लिए G दबाएं");
        searchText.setTextColor(Color.parseColor("#AFC6E2"));
        searchText.setTextSize(12.6f);
        searchText.setSingleLine(true);
        searchText.setEllipsize(TextUtils.TruncateAt.END);
        searchPill.addView(searchText, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView searchIcon = new TextView(context);
        searchIcon.setText("⌕");
        searchIcon.setTextColor(Color.WHITE);
        searchIcon.setTextSize(15f);
        searchPill.addView(searchIcon);

        header.addView(searchPill, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        reloadBtn = makePill("↻ रिफ्रेश", false);
        reloadBtn.setOnClickListener(v -> triggerRefresh());
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        rLp.leftMargin = dp(6);
        header.addView(reloadBtn, rLp);

        root.addView(header);

        // Compact mode switcher bar
        LinearLayout modeRow = new LinearLayout(context);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setGravity(Gravity.CENTER_VERTICAL);
        modeRow.setPadding(dp(12), dp(2), dp(12), dp(6));

        feedTabBtn = makePill("◆ डिस्कवर हिंदी", true);
        feedTabBtn.setOnClickListener(v -> switchMode(false));
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        fLp.rightMargin = dp(6);
        modeRow.addView(feedTabBtn, fLp);

        webTabBtn = makePill("🌐 गूगल न्यूज़", false);
        webTabBtn.setOnClickListener(v -> switchMode(true));
        modeRow.addView(webTabBtn);

        modeRow.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));

        backBtn = makeIconBtn("←");
        backBtn.setVisibility(GONE);
        backBtn.setOnClickListener(v -> {
            if (showWebMode && webView != null && webView.canGoBack()) webView.goBack();
        });
        modeRow.addView(backBtn);

        TextView openAppBtn = new TextView(context);
        openAppBtn.setText("Google ऐप ↗");
        openAppBtn.setTextColor(Color.parseColor("#8AB4F8"));
        openAppBtn.setTextSize(11f);
        openAppBtn.setTypeface(null, Typeface.BOLD);
        openAppBtn.setPadding(dp(8), dp(6), dp(4), dp(6));
        openAppBtn.setClickable(true);
        openAppBtn.setOnClickListener(v -> openGoogleAppDiscover());
        modeRow.addView(openAppBtn);

        root.addView(modeRow);

        progressBar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(GONE);
        root.addView(progressBar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(3)));

        pullBanner = new TextView(context);
        pullBanner.setText("↓ रिफ्रेश करने के लिए नीचे खींचें");
        pullBanner.setTextColor(Color.WHITE);
        pullBanner.setTextSize(11f);
        pullBanner.setTypeface(null, Typeface.BOLD);
        pullBanner.setGravity(Gravity.CENTER);
        pullBanner.setPadding(dp(10), dp(6), dp(10), dp(6));
        pullBanner.setBackgroundColor(Color.parseColor("#E60D1E38"));
        pullBanner.setVisibility(GONE);
        root.addView(pullBanner, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        FrameLayout body = new FrameLayout(context);

        // 1. Native Live Discover Card Feed
        nativeContainer = new LinearLayout(context);
        nativeContainer.setOrientation(LinearLayout.VERTICAL);

        nativeScroll = new ScrollView(context);
        nativeScroll.setVerticalScrollBarEnabled(false);
        nativeScroll.setOnTouchListener((v, ev) -> handlePullToRefresh(ev, false));
        ScrollView scroll = nativeScroll;
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(4), dp(12), dp(22));

        // Scrollable category chips
        HorizontalScrollView chipScroll = new HorizontalScrollView(context);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipsRow = new LinearLayout(context);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < CATEGORIES.length; i++) {
            final int idx = i;
            TextView chip = new TextView(context);
            chip.setText(CATEGORIES[i]);
            chip.setTextSize(11.6f);
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(true);
            chip.setPadding(dp(13), dp(7), dp(13), dp(7));
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                activeCategory = idx;
                styleChips();
                loadFeed(idx, false);
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            if (i < CATEGORIES.length - 1) clp.rightMargin = dp(6);
            chipsRow.addView(chip, clp);
            chipViews[i] = chip;
        }
        chipScroll.addView(chipsRow);
        content.addView(chipScroll);

        // Compact honest status strip explaining native G-App Discover
        LinearLayout statusRow = new LinearLayout(context);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setPadding(dp(2), dp(8), dp(2), dp(8));

        nativeSpinner = new ProgressBar(context);
        nativeSpinner.setVisibility(GONE);
        LinearLayout.LayoutParams nsLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        nsLp.rightMargin = dp(8);
        statusRow.addView(nativeSpinner, nsLp);

        statusLabel = new TextView(context);
        statusLabel.setText("होम के लिए दाएँ स्वाइप करें  •  Google ऐप के लिए G दबाएं");
        statusLabel.setTextColor(Color.parseColor("#8FB0D2"));
        statusLabel.setTextSize(11f);
        statusRow.addView(statusLabel, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        content.addView(statusRow);

        feedBox = new LinearLayout(context);
        feedBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(feedBox);

        scroll.addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nativeContainer.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        body.addView(nativeContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // 2. Live Google News WebView container (https://news.google.com)
        webContainer = new FrameLayout(context);
        webContainer.setVisibility(GONE);
        body.addView(webContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        root.addView(body, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(root, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        applyTheme(accent);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void ensureWebView() {
        if (webView != null) return;
        try {
            webView = new WebView(getContext());
            webView.setBackgroundColor(Color.WHITE);
            WebSettings ws = webView.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setDomStorageEnabled(true);
            ws.setDatabaseEnabled(true);
            ws.setLoadWithOverviewMode(true);
            ws.setUseWideViewPort(true);
            ws.setSupportZoom(false);
            ws.setBuiltInZoomControls(false);
            ws.setCacheMode(WebSettings.LOAD_DEFAULT);
            CookieManager.getInstance().setAcceptCookie(true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
            }
            webView.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    String url = request.getUrl() != null ? request.getUrl().toString() : "";
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        return false;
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
                        hidePullBanner();
                    } else {
                        progressBar.setVisibility(VISIBLE);
                        progressBar.setProgress(newProgress);
                    }
                }
            });
            webView.setOnTouchListener((v, ev) -> handlePullToRefresh(ev, true));
            webContainer.addView(webView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } catch (Throwable t) {
            Toast.makeText(getContext(), "WebView unavailable on this device", Toast.LENGTH_SHORT).show();
            showWebMode = false;
            switchMode(false);
        }
    }

    private void switchMode(boolean webMode) {
        this.showWebMode = webMode;
        styleModePills();
        if (webMode) {
            nativeContainer.setVisibility(GONE);
            webContainer.setVisibility(VISIBLE);
            backBtn.setVisibility(VISIBLE);
            ensureWebView();
            if (webView != null && !webLoaded) {
                webLoaded = true;
                webView.loadUrl(GOOGLE_NEWS_WEB_URL);
            }
        } else {
            webContainer.setVisibility(GONE);
            nativeContainer.setVisibility(VISIBLE);
            backBtn.setVisibility(GONE);
            progressBar.setVisibility(GONE);
            if (!nativeLoaded) {
                nativeLoaded = true;
                loadFeed(activeCategory, false);
            }
        }
    }

    public void ensureLoaded() {
        switchMode(showWebMode);
    }

    private void triggerRefresh() {
        if (showWebMode) {
            ensureWebView();
            if (webView != null) {
                webLoaded = true;
                pullBanner.setText("↻ गूगल न्यूज़ रिफ्रेश हो रहा है…");
                pullBanner.setTextColor(accent);
                pullBanner.setVisibility(VISIBLE);
                String cur = webView.getUrl();
                if (cur == null || cur.isEmpty() || "about:blank".equals(cur)) {
                    webView.loadUrl(GOOGLE_NEWS_WEB_URL);
                } else {
                    webView.reload();
                }
                Toast.makeText(getContext(), "गूगल न्यूज़ हिंदी रिफ्रेश हो रहा है…", Toast.LENGTH_SHORT).show();
            }
        } else {
            pullBanner.setText("↻ " + CATEGORIES[activeCategory] + " रिफ्रेश हो रहा है…");
            pullBanner.setTextColor(accent);
            pullBanner.setVisibility(VISIBLE);
            loadFeed(activeCategory, true);
        }
    }

    private boolean handlePullToRefresh(MotionEvent ev, boolean isWeb) {
        int scrollY = isWeb ? (webView != null ? webView.getScrollY() : 1) : nativeScroll.getScrollY();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pullStartX = ev.getRawX();
                pullStartY = ev.getRawY();
                isPullTracking = (scrollY <= 2);
                pullReady = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (isPullTracking) {
                    if (scrollY > 4) {
                        isPullTracking = false;
                        pullReady = false;
                        if (pullBanner.getVisibility() == VISIBLE && !pullBanner.getText().toString().contains("रिफ्रेश हो रहा")) {
                            pullBanner.setVisibility(GONE);
                        }
                        break;
                    }
                    float dy = ev.getRawY() - pullStartY;
                    float dx = Math.abs(ev.getRawX() - pullStartX);
                    if (dy > dp(22) && dy > dx * 1.35f) {
                        pullBanner.setVisibility(VISIBLE);
                        if (dy >= dp(76)) {
                            pullReady = true;
                            pullBanner.setText("↻ छोड़ें और रिफ्रेश करें");
                            pullBanner.setTextColor(accent);
                        } else {
                            pullReady = false;
                            pullBanner.setText("↓ रिफ्रेश करने के लिए नीचे खींचें");
                            pullBanner.setTextColor(Color.WHITE);
                        }
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (pullReady && ev.getActionMasked() == MotionEvent.ACTION_UP) {
                    pullReady = false;
                    isPullTracking = false;
                    triggerRefresh();
                } else {
                    pullReady = false;
                    isPullTracking = false;
                    if (pullBanner.getVisibility() == VISIBLE && !pullBanner.getText().toString().contains("रिफ्रेश हो रहा")) {
                        pullBanner.setVisibility(GONE);
                    }
                }
                break;
        }
        return false; // Never block normal scrolling or page swipes!
    }

    private void hidePullBanner() {
        mainHandler.postDelayed(() -> {
            if (pullBanner != null && pullBanner.getVisibility() == VISIBLE) {
                pullBanner.setVisibility(GONE);
            }
        }, 260L);
    }

    public boolean handleBackInsideDiscover() {
        if (showWebMode && webView != null && webView.canGoBack()) {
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
        styleOnePill(feedTabBtn, !showWebMode);
        styleOnePill(webTabBtn, showWebMode);
        styleOnePill(reloadBtn, false);
    }

    private void styleOnePill(TextView tv, boolean active) {
        tv.setTextColor(active ? Color.parseColor("#040B16") : Color.WHITE);
        tv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(14));
        gd.setColor(active ? accent : Color.parseColor("#24FFFFFF"));
        gd.setStroke(dp(1), active ? accent : Color.parseColor("#3AFFFFFF"));
        tv.setBackground(gd);
    }

    private void styleChips() {
        for (int i = 0; i < chipViews.length; i++) {
            boolean sel = (i == activeCategory);
            TextView tv = chipViews[i];
            tv.setTextColor(sel ? Color.parseColor("#040B16") : Color.WHITE);
            tv.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(16));
            gd.setColor(sel ? accent : Color.parseColor("#22FFFFFF"));
            gd.setStroke(dp(1), sel ? accent : Color.parseColor("#33FFFFFF"));
            tv.setBackground(gd);
        }
    }

    private void loadFeed(int categoryIdx, boolean forceRefresh) {
        if (!forceRefresh && cache.containsKey(categoryIdx)) {
            renderArticles(cache.get(categoryIdx), "लाइव हिंदी • " + CATEGORIES[categoryIdx]);
            hidePullBanner();
            return;
        }
        nativeSpinner.setVisibility(VISIBLE);
        statusLabel.setText(CATEGORIES[categoryIdx] + " की ताज़ा ख़बरें लोड हो रही हैं…");
        feedBox.removeAllViews();

        final int safeIdx = Math.max(0, Math.min(CATEGORY_FEEDS.length - 1, categoryIdx));
        final String[] urls = CATEGORY_FEEDS[safeIdx];
        feedExecutor.execute(() -> {
            List<Article> parsed = new ArrayList<>();
            for (String u : urls) {
                parsed = fetchRss(u);
                if (!parsed.isEmpty()) break;
            }
            final List<Article> finalArticles = parsed;
            mainHandler.post(() -> {
                nativeSpinner.setVisibility(GONE);
                hidePullBanner();
                if (!finalArticles.isEmpty()) {
                    cache.put(categoryIdx, finalArticles);
                    renderArticles(finalArticles, "लाइव हिंदी • " + CATEGORIES[categoryIdx] + "  (" + finalArticles.size() + " ख़बरें)");
                } else {
                    statusLabel.setText("फ़ीड लोड नहीं हुई • ↻ रिफ्रेश दबाएं या नीचे खींचें");
                    addFallbackCard();
                }
            });
        });
    }

    private void addFallbackCard() {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#CC101A2C"));
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), Color.parseColor("#33FFFFFF"));
        card.setBackground(bg);

        TextView t = new TextView(getContext());
        t.setText("गूगल डिस्कवर सीधे खोलें");
        t.setTextColor(Color.WHITE);
        t.setTextSize(14.5f);
        t.setTypeface(null, Typeface.BOLD);
        card.addView(t);

        TextView sub = new TextView(getContext());
        sub.setText("अपने Google ऐप में हिंदी डिस्कवर फ़ीड देखने के लिए नीचे दबाएं, या ऊपर 'गूगल न्यूज़' टैब पर जाएं।");
        sub.setTextColor(Color.parseColor("#A5C0DE"));
        sub.setTextSize(12.2f);
        sub.setPadding(0, dp(6), 0, dp(10));
        card.addView(sub);

        TextView btn = makePill("Google डिस्कवर खोलें ↗", true);
        btn.setOnClickListener(v -> openGoogleAppDiscover());
        card.addView(btn, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        feedBox.addView(card);
    }

    private List<Article> fetchRss(String urlStr) {
        List<Article> list = new ArrayList<>();
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(7000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) NextLauncher3D");
            if (conn.getResponseCode() != 200) return list;

            InputStream in = conn.getInputStream();
            XmlPullParser p = Xml.newPullParser();
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
            p.setInput(in, "UTF-8");

            boolean inItem = false;
            String title = "", desc = "", link = "", source = "", pubDate = "", imageUrl = "";
            String hostSource = extractSourceFromHost(url.getHost());

            int ev = p.getEventType();
            while (ev != XmlPullParser.END_DOCUMENT && list.size() < 20) {
                String tag = p.getName();
                if (ev == XmlPullParser.START_TAG && tag != null) {
                    String lower = tag.toLowerCase(Locale.US);
                    if ("item".equals(lower) || "entry".equals(lower)) {
                        inItem = true;
                        title = ""; desc = ""; link = ""; source = ""; pubDate = ""; imageUrl = "";
                    } else if (inItem) {
                        if ("enclosure".equals(lower) || "media:content".equals(lower) || "media:thumbnail".equals(lower)) {
                            String u = p.getAttributeValue(null, "url");
                            String type = p.getAttributeValue(null, "type");
                            if (!TextUtils.isEmpty(u) && (type == null || type.startsWith("image") || lower.contains("thumbnail"))) {
                                if (imageUrl.isEmpty()) imageUrl = u.trim();
                            }
                        } else if ("link".equals(lower)) {
                            String href = p.getAttributeValue(null, "href");
                            if (!TextUtils.isEmpty(href)) {
                                if (link.isEmpty()) link = href.trim();
                            } else {
                                String text = safeNextText(p);
                                if (!text.isEmpty()) link = text;
                            }
                        } else if ("title".equals(lower)) {
                            title = cleanHtml(safeNextText(p));
                        } else if ("description".equals(lower) || "summary".equals(lower) || "content:encoded".equals(lower)) {
                            String raw = safeNextText(p);
                            if (imageUrl.isEmpty()) imageUrl = extractImgSrc(raw);
                            String cleaned = cleanHtml(raw);
                            if (desc.isEmpty() && !cleaned.isEmpty()) desc = cleaned;
                        } else if ("source".equals(lower) || "dc:creator".equals(lower)) {
                            String s = cleanHtml(safeNextText(p));
                            if (!s.isEmpty()) source = s;
                        } else if ("pubdate".equals(lower) || "updated".equals(lower) || "published".equals(lower)) {
                            pubDate = safeNextText(p);
                        }
                    }
                } else if (ev == XmlPullParser.END_TAG && tag != null && inItem) {
                    String lower = tag.toLowerCase(Locale.US);
                    if ("item".equals(lower) || "entry".equals(lower)) {
                        inItem = false;
                        if (!title.isEmpty() && !link.isEmpty()) {
                            if (source.isEmpty() && title.contains(" - ")) {
                                int idx = title.lastIndexOf(" - ");
                                source = title.substring(idx + 3).trim();
                                title = title.substring(0, idx).trim();
                            }
                            if (source.isEmpty()) source = hostSource;
                            if (desc.equalsIgnoreCase(title)) desc = "";
                            list.add(new Article(title, desc, source, link, imageUrl, formatRelativeTime(pubDate)));
                        }
                    }
                }
                ev = p.next();
            }
            in.close();
        } catch (Throwable ignored) {} finally {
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
            card.setClickable(true);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor("#E00E1728"));
            bg.setCornerRadius(dp(18));
            bg.setStroke(dp(1), Color.parseColor("#2BFFFFFF"));
            card.setBackground(bg);
            card.setClipToOutline(true);

            // Hero photo banner (loaded asynchronously with LRU cache)
            if (!TextUtils.isEmpty(a.imageUrl)) {
                ImageView hero = new ImageView(getContext());
                hero.setScaleType(ImageView.ScaleType.CENTER_CROP);
                hero.setBackgroundColor(Color.parseColor("#18243A"));
                hero.setVisibility(GONE);
                card.addView(hero, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(172)));
                loadImageAsync(a.imageUrl, hero);
            }

            LinearLayout body = new LinearLayout(getContext());
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(14), dp(12), dp(14), dp(12));

            // Publisher row
            LinearLayout metaRow = new LinearLayout(getContext());
            metaRow.setOrientation(LinearLayout.HORIZONTAL);
            metaRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView badge = new TextView(getContext());
            String initial = a.source.isEmpty() ? "N" : a.source.substring(0, 1).toUpperCase(Locale.US);
            badge.setText(initial);
            badge.setTextColor(Color.parseColor("#040B16"));
            badge.setTextSize(10f);
            badge.setTypeface(null, Typeface.BOLD);
            badge.setGravity(Gravity.CENTER);
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setShape(GradientDrawable.OVAL);
            badgeBg.setColor(accent);
            badge.setBackground(badgeBg);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(18), dp(18));
            bLp.rightMargin = dp(7);
            metaRow.addView(badge, bLp);

            TextView meta = new TextView(getContext());
            meta.setText(a.source + (a.timeLabel.isEmpty() ? "" : "  •  " + a.timeLabel));
            meta.setTextColor(Color.parseColor("#9EBCE0"));
            meta.setTextSize(11f);
            meta.setTypeface(null, Typeface.BOLD);
            meta.setSingleLine(true);
            meta.setEllipsize(TextUtils.TruncateAt.END);
            metaRow.addView(meta, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            body.addView(metaRow);

            // Headline
            TextView t = new TextView(getContext());
            t.setText(a.title);
            t.setTextColor(Color.WHITE);
            t.setTextSize(15f);
            t.setTypeface(null, Typeface.BOLD);
            t.setLineSpacing(dp(2), 1f);
            t.setPadding(0, dp(7), 0, dp(4));
            body.addView(t);

            // Summary snippet
            if (!a.summary.isEmpty()) {
                TextView sum = new TextView(getContext());
                sum.setText(a.summary);
                sum.setTextColor(Color.parseColor("#B4C8DF"));
                sum.setTextSize(12.2f);
                sum.setMaxLines(2);
                sum.setEllipsize(TextUtils.TruncateAt.END);
                sum.setPadding(0, 0, 0, dp(8));
                body.addView(sum);
            }

            // Action row (Open / Share)
            LinearLayout actRow = new LinearLayout(getContext());
            actRow.setOrientation(LinearLayout.HORIZONTAL);
            actRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView readTxt = new TextView(getContext());
            readTxt.setText("पूरी खबर पढ़ें ↗");
            readTxt.setTextColor(accent);
            readTxt.setTextSize(11f);
            readTxt.setTypeface(null, Typeface.BOLD);
            actRow.addView(readTxt, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            TextView shareBtn = new TextView(getContext());
            shareBtn.setText("शेयर");
            shareBtn.setTextColor(Color.parseColor("#9EBCE0"));
            shareBtn.setTextSize(11f);
            shareBtn.setPadding(dp(10), dp(4), dp(4), dp(4));
            shareBtn.setClickable(true);
            shareBtn.setOnClickListener(v -> shareArticle(a));
            actRow.addView(shareBtn);

            body.addView(actRow);
            card.addView(body);

            card.setOnClickListener(v -> openUrl(a.link));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(12);
            feedBox.addView(card, lp);
        }
    }

    private void loadImageAsync(String urlStr, ImageView target) {
        if (TextUtils.isEmpty(urlStr)) return;
        String cleanUrl = urlStr.replace("&amp;", "&");
        // Upgrade BBC Hindi 240px thumbnails to crisp 640px HD images
        if (cleanUrl.contains("ichef.bbci.co.uk") && cleanUrl.contains("/240/")) {
            cleanUrl = cleanUrl.replace("/240/", "/640/");
        }
        Bitmap cached = imageCache.get(cleanUrl);
        if (cached != null && !cached.isRecycled()) {
            target.setImageBitmap(cached);
            target.setVisibility(VISIBLE);
            return;
        }
        final String finalUrl = cleanUrl;
        target.setTag(finalUrl);
        imageExecutor.execute(() -> {
            Bitmap bmp = downloadScaledBitmap(finalUrl, 720, 420);
            if (bmp == null) return;
            imageCache.put(finalUrl, bmp);
            mainHandler.post(() -> {
                if (finalUrl.equals(target.getTag())) {
                    target.setImageBitmap(bmp);
                    target.setAlpha(0f);
                    target.setVisibility(VISIBLE);
                    target.animate().alpha(1f).setDuration(220L).start();
                }
            });
        });
    }

    private static Bitmap downloadScaledBitmap(String urlStr, int maxW, int maxH) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(7500);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36");
            conn.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8");
            if (conn.getResponseCode() != 200) return null;
            byte[] data;
            try (InputStream in = conn.getInputStream();
                 java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int n;
                int total = 0;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > 4 * 1024 * 1024) return null; // skip giant images >4 MB
                    bos.write(buf, 0, n);
                }
                data = bos.toByteArray();
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            while (bounds.outWidth / sample > maxW * 2 || bounds.outHeight / sample > maxH * 2) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void shareArticle(Article a) {
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, a.title + "\n" + a.link);
            send.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(Intent.createChooser(send, "खबर शेयर करें").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable ignored) {}
    }

    private void openUrl(String url) {
        try {
            getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable e) {
            Toast.makeText(getContext(), "खबर नहीं खुल सकी", Toast.LENGTH_SHORT).show();
        }
    }

    private void openGoogleSearch() {
        try {
            Intent i = new Intent(Intent.ACTION_WEB_SEARCH);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            return;
        } catch (Throwable ignored) {}
        openUrl(GOOGLE_SEARCH_WEB_URL);
    }

    private void openGoogleAppDiscover() {
        try {
            Intent i = getContext().getPackageManager().getLaunchIntentForPackage("com.google.android.googlequicksearchbox");
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(i);
                return;
            }
        } catch (Throwable ignored) {}
        openUrl(GOOGLE_NEWS_WEB_URL);
    }

    private static String safeNextText(XmlPullParser p) {
        try {
            String t = p.nextText();
            return t == null ? "" : t.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String extractImgSrc(String html) {
        if (TextUtils.isEmpty(html)) return "";
        Matcher m = IMG_SRC_PATTERN.matcher(html);
        if (m.find()) {
            String u = m.group(1);
            if (u != null && u.startsWith("http")) return u.trim();
        }
        return "";
    }

    private static String cleanHtml(String raw) {
        if (TextUtils.isEmpty(raw)) return "";
        try {
            String noTags = HTML_TAG_PATTERN.matcher(raw).replaceAll(" ");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                return Html.fromHtml(noTags, Html.FROM_HTML_MODE_LEGACY).toString().replaceAll("\\s+", " ").trim();
            }
            return noTags.replace("&amp;", "&").replace("&quot;", "\"")
                    .replace("&#39;", "'").replace("&nbsp;", " ")
                    .replaceAll("\\s+", " ").trim();
        } catch (Throwable t) {
            return raw.trim();
        }
    }

    private static String extractSourceFromHost(String host) {
        if (TextUtils.isEmpty(host)) return "डिस्कवर हिंदी";
        if (host.contains("abplive")) return "ABP न्यूज़";
        if (host.contains("bhaskar")) return "दैनिक भास्कर";
        if (host.contains("oneindia")) return "वनइंडिया हिंदी";
        if (host.contains("feedburner") || host.contains("ndtv")) return "NDTV इंडिया";
        if (host.contains("amarujala")) return "अमर उजाला";
        if (host.contains("bbci") || host.contains("bbc")) return "BBC हिंदी";
        if (host.contains("aajtak")) return "आज तक";
        if (host.contains("timesofindia")) return "Times of India";
        if (host.contains("thehindu")) return "The Hindu";
        if (host.contains("google")) return "गूगल न्यूज़";
        return host.replace("www.", "");
    }

    private static String formatRelativeTime(String rawDate) {
        if (TextUtils.isEmpty(rawDate)) return "";
        String[] patterns = {
                "EEE, dd MMM yyyy HH:mm:ss Z",
                "EEE, dd MMM yyyy HH:mm:ss zzz",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ssZ"
        };
        for (String pat : patterns) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(pat, Locale.US);
                Date d = sdf.parse(rawDate);
                if (d != null) {
                    long diffMin = Math.max(1, (System.currentTimeMillis() - d.getTime()) / 60000L);
                    if (diffMin < 60) return diffMin + " मि. पहले";
                    long hrs = diffMin / 60;
                    if (hrs < 24) return hrs + " घं. पहले";
                    return (hrs / 24) + " दिन पहले";
                }
            } catch (Throwable ignored) {}
        }
        return rawDate.length() > 16 ? rawDate.substring(0, 16) : rawDate;
    }

    private TextView makePill(String text, boolean active) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextSize(11.4f);
        tv.setPadding(dp(12), dp(7), dp(12), dp(7));
        tv.setClickable(true);
        styleOnePill(tv, active);
        return tv;
    }

    private TextView makeIconBtn(String glyph) {
        TextView tv = new TextView(getContext());
        tv.setText(glyph);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(16f);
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
        feedExecutor.shutdownNow();
        imageExecutor.shutdownNow();
        if (webView != null) {
            try {
                webContainer.removeView(webView);
                webView.destroy();
            } catch (Exception ignored) {}
            webView = null;
        }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
