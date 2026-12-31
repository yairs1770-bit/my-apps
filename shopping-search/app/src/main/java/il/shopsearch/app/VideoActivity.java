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

/** Plays one video. A bare player where the site offers one; elsewhere only the video itself is shown, never the page around it. */
public class VideoActivity extends Activity {
    private WebView web;
    private FrameLayout root;
    private View full;
    private WebChromeClient.CustomViewCallback leave;
    private boolean bare, failed;
    private LinearLayout cover;
    private ProgressBar wait;
    private TextView say, back;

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
        cover = new LinearLayout(this);
        cover.setOrientation(LinearLayout.VERTICAL); cover.setGravity(Gravity.CENTER);
        cover.setBackgroundColor(Ui.NIGHT); cover.setClickable(true);
        cover.setPadding(dp(32), dp(24), dp(32), dp(24));
        wait = new ProgressBar(this);
        say = Ui.text(this, "טוען את הסרטון…", 18, Ui.WHITE, false); say.setGravity(Gravity.CENTER);
        back = Ui.button(this, "חזרה לסרטונים", true, v -> finish()); back.setVisibility(View.GONE);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2); sp.topMargin = dp(16);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2); bp.topMargin = dp(24);
        cover.addView(wait, new LinearLayout.LayoutParams(dp(52), dp(52))); cover.addView(say, sp); cover.addView(back, bp);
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
                return bare || r.hasGesture(); // redirects are fine, wandering off is not
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, android.webkit.WebResourceError e) {
                if (r.isForMainFrame() || player != null && r.getUrl().toString().equals(player)) fail("הסרטון לא נטען. ייתכן שהסינון בטלפון או האתר חוסמים אותו.", "קוד " + e.getErrorCode());
            }
            @Override public void onReceivedHttpError(WebView v, WebResourceRequest r, android.webkit.WebResourceResponse e) {
                if (r.isForMainFrame() || player != null && r.getUrl().toString().equals(player)) fail("האתר לא נתן לטעון את הסרטון.", "קוד " + e.getStatusCode());
            }
            @Override public void onReceivedSslError(WebView v, android.webkit.SslErrorHandler h, android.net.http.SslError e) {
                h.cancel();
                fail("החיבור לאתר לא אושר. ייתכן שזה קשור לסינון בטלפון.", "קוד אבטחה " + e.getPrimaryError());
            }
            @Override public void onPageFinished(WebView v, String u) { if (bare && !failed) cover.setVisibility(View.GONE); }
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
        area.addView(cover, new FrameLayout.LayoutParams(-1, -1));
        l.addView(area, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(l, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        bare = player != null;
        if (bare) {
            // YouTube refuses to play without a referrer, hence the base address and the policy.
            web.setBackgroundColor(0xFF000000);
            web.loadDataWithBaseURL("https://il.shopsearch.app/", "<!DOCTYPE html><html><head><meta name=viewport content='width=device-width,initial-scale=1'>"
                + "<style>html,body{margin:0;height:100%;background:#000}body{display:flex;align-items:center}iframe{border:0;width:100%;aspect-ratio:16/9;max-height:100%}</style></head><body><iframe referrerpolicy='strict-origin' allow='autoplay;fullscreen;encrypted-media;picture-in-picture' allowfullscreen src='"
                + player.replace("&", "&amp;") + "'></iframe></body></html>", "text/html", "utf-8", null);
        } else { web.setBackgroundColor(0xFF000000); web.loadUrl(link); web.postDelayed(() -> focus(40), 800); }
    }

    // Finds the page's main video (or its embedded player), stretches it over the window and hides everything else.
    private static final String FOCUS = "(function(){"
        + "var area=function(e){var r=e.getBoundingClientRect();return r.width*r.height};"
        + "var top=function(l){return l.sort(function(a,b){return area(b)-area(a)})[0]};"
        + "var v=[].slice.call(document.querySelectorAll('video')).filter(function(e){return e.currentSrc||e.src||e.srcObject||e.querySelector('source')});"
        + "var live=v.filter(function(e){return !e.paused&&!e.muted});"
        + "var e=top(live.length?live:v);"
        + "if(!e)e=top([].slice.call(document.querySelectorAll('iframe')).filter(function(f){return /player|embed|video|youtu|vimeo|brightcove|kaltura|jwp/i.test(f.src)&&area(f)>20000}));"
        + "if(!e){if(!window.__t)window.__t=0;if(++window.__t==6){var b=document.querySelector('[class*=play i][role=button],button[class*=play i],[aria-label*=play i],[aria-label*=\"הפעל\"]');if(b)b.click()}return 0}"
        + "if(window.__e===e)return 1;"
        + "if(window.__e)window.__e.classList.remove('__v');window.__e=e;"
        + "if(!document.getElementById('__s')){var s=document.createElement('style');s.id='__s';s.textContent="
        + "'html,body{background:#000!important;overflow:hidden!important}body *{visibility:hidden!important}.__a{transform:none!important;filter:none!important;contain:none!important;perspective:none!important;will-change:auto!important;overflow:visible!important;z-index:auto!important;opacity:1!important}"
        + ".__v{visibility:visible!important;opacity:1!important;position:fixed!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;margin:0!important;transform:none!important;object-fit:contain!important;z-index:2147483647!important;background:#000!important}';document.documentElement.appendChild(s)}"
        + "for(var p=e.parentElement;p&&p!==document.documentElement;p=p.parentElement)p.classList.add('__a');"
        + "e.classList.add('__v');if(e.tagName=='VIDEO'){e.controls=true;var q=e.play();if(q&&q.catch)q.catch(function(){})}return 1})()";

    private void focus(int tries) {
        if (isDestroyed() || web == null || failed) return;
        web.evaluateJavascript(FOCUS, r -> {
            if (isDestroyed() || failed) return;
            if ("1".equals(r)) { cover.setVisibility(View.GONE); if (tries > 0) web.postDelayed(() -> focus(tries - 1), 1500); return; }
            if (tries > 0) { web.postDelayed(() -> focus(tries - 1), 700); return; }
            if (cover.getVisibility() != View.VISIBLE) return;
            fail("לא נמצא בדף הזה סרטון שאפשר לנגן כאן.", "קוד 0");
        });
    }

    private void fail(String text, String code) {
        if (failed || isDestroyed()) return;
        failed = true;
        web.stopLoading();
        web.setVisibility(View.GONE);
        cover.setVisibility(View.VISIBLE);
        wait.setVisibility(View.GONE);
        say.setText(text + "\nנסה סרטון אחר מהרשימה.\n\n" + Video.site(getIntent().getStringExtra("link")) + ", " + code);
        back.setVisibility(View.VISIBLE);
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
    @Override protected void onDestroy() { root.removeAllViews(); web.destroy(); web = null; super.onDestroy(); }
}
