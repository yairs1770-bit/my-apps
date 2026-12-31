package il.shopsearch.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Plays one video. A bare player where the site offers one, otherwise the video's own page. */
public class VideoActivity extends Activity {
    private WebView web;
    private FrameLayout root;
    private View full;
    private WebChromeClient.CustomViewCallback leave;
    private boolean bare;

    static void open(Context c, Video v) {
        c.startActivity(new Intent(c, VideoActivity.class).putExtra("link", v.link).putExtra("title", v.title));
    }

    private int dp(float v) { return Ui.dp(this, v); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String link = getIntent().getStringExtra("link"), player = Video.player(link);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root = new FrameLayout(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Ui.WHITE);
        bar.setPadding(dp(8), dp(6), dp(16), dp(6));
        ImageView x = new ImageView(this);
        x.setImageResource(R.drawable.close); x.setScaleType(ImageView.ScaleType.CENTER);
        x.setContentDescription("סגור");
        x.setOnClickListener(v -> finish());
        bar.addView(x, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView t = Ui.text(this, getIntent().getStringExtra("title"), 16, Ui.TEXT, true);
        t.setMaxLines(2); t.setEllipsize(TextUtils.TruncateAt.END);
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        l.addView(bar);

        FrameLayout area = new FrameLayout(this);
        web = new WebView(this);
        ProgressBar p = new ProgressBar(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true); s.setUseWideViewPort(true);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String scheme = r.getUrl().getScheme();
                if (!"http".equals(scheme) && !"https".equals(scheme)) return true;
                if (!r.isForMainFrame()) return false;
                if (bare) return true;
                // Taps may move within the video's site, not wander to other sites.
                return r.hasGesture() && !same(Uri.parse(link).getHost(), r.getUrl().getHost());
            }
            @Override public void onPageFinished(WebView v, String u) { p.setVisibility(View.GONE); }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View v, CustomViewCallback cb) {
                if (full != null) { cb.onCustomViewHidden(); return; }
                full = v; leave = cb;
                v.setBackgroundColor(0xFF000000);
                root.addView(v, new FrameLayout.LayoutParams(-1, -1));
                root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR);
            }
            @Override public void onHideCustomView() { exitFull(); }
        });
        area.addView(web, new FrameLayout.LayoutParams(-1, -1));
        area.addView(p, new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.CENTER));
        l.addView(area, new LinearLayout.LayoutParams(-1, 0, 1));
        if (player != null) {
            LinearLayout foot = new LinearLayout(this);
            foot.setBackgroundColor(Ui.WHITE);
            foot.setPadding(dp(16), dp(10), dp(16), dp(14));
            foot.addView(Ui.button(this, "לא מתנגן? פתח את דף הסרטון", false, v -> { bare = false; foot.setVisibility(View.GONE); p.setVisibility(View.VISIBLE); web.loadUrl(link); }),
                new LinearLayout.LayoutParams(-1, -2));
            l.addView(foot);
        }
        root.addView(l, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        bare = player != null;
        if (bare) {
            // YouTube refuses to play without a referrer, hence the base address and the policy.
            web.setBackgroundColor(0xFF000000);
            web.loadDataWithBaseURL("https://il.shopsearch.app/", "<!DOCTYPE html><html><head><meta name=viewport content='width=device-width,initial-scale=1'>"
                + "<style>html,body{margin:0;height:100%;background:#000}body{display:flex;align-items:center}iframe{border:0;width:100%;aspect-ratio:16/9;max-height:100%}</style></head><body><iframe referrerpolicy='strict-origin' allow='autoplay;fullscreen;encrypted-media;picture-in-picture' allowfullscreen src='"
                + player.replace("&", "&amp;") + "'></iframe></body></html>", "text/html", "utf-8", null);
        } else web.loadUrl(link);
    }

    private static boolean same(String a, String b) {
        if (a == null || b == null) return false;
        a = a.replaceFirst("^(www|m)\\.", ""); b = b.replaceFirst("^(www|m)\\.", "");
        return a.equals(b) || a.endsWith("." + b) || b.endsWith("." + a);
    }

    private void exitFull() {
        if (full == null) return;
        root.removeView(full); full = null;
        root.setSystemUiVisibility(0);
        setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        if (leave != null) leave.onCustomViewHidden();
        leave = null;
    }

    @Override public void onBackPressed() { if (full != null) exitFull(); else finish(); }
    @Override protected void onPause() { super.onPause(); web.onPause(); }
    @Override protected void onResume() { super.onResume(); web.onResume(); }
    @Override protected void onDestroy() { root.removeAllViews(); web.destroy(); super.onDestroy(); }
}
