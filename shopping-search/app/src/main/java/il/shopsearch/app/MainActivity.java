package il.shopsearch.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final List<Item> items = new ArrayList<>();
    private final Map<String, List<String>> galleries = new HashMap<>();
    private SharedPreferences prefs;
    private EditText field;
    private FrameLayout body;
    private RecyclerView.Adapter<?> adapter;
    private int run;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        if (prefs.getString("key", "").isEmpty()) showKey(null); else showSearch();
        String q = BuildConfig.DEBUG ? getIntent().getStringExtra("q") : null; // emulator test only
        if (q != null && field != null) { field.setText(q); search(); }
    }

    private int dp(float v) { return Ui.dp(this, v); }

    private LinearLayout.LayoutParams row(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        return p;
    }

    private EditText input(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setTextSize(18); e.setSingleLine(true);
        e.setTextColor(Ui.TEXT); e.setHintTextColor(Ui.TEXT2);
        e.setPadding(dp(20), 0, dp(20), 0); e.setMinHeight(dp(56));
        GradientDrawable g = Ui.shape(this, Ui.WHITE, 16);
        g.setStroke(dp(1.5f), Ui.LINE);
        e.setBackground(g);
        e.setOnFocusChangeListener((v, on) -> g.setStroke(dp(on ? 2 : 1.5f), on ? Ui.BLUE : Ui.LINE));
        return e;
    }

    // ---- first launch

    private void showKey(String error) {
        run++;
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(24), dp(40), dp(24), dp(24));
        ImageView i = new ImageView(this); i.setImageResource(R.drawable.bag);
        l.addView(i, new LinearLayout.LayoutParams(dp(88), dp(88)));
        l.addView(Ui.text(this, "עוד צעד אחד ומתחילים", 28, Ui.TEXT, true), row(20));
        l.addView(Ui.text(this, "החיפוש באיביי ובאמזון עובד דרך שירות בשם SerpApi. נרשמים אליו פעם אחת במסלול החינמי, ומדביקים כאן את המפתח.", 17, Ui.TEXT2, false), row(8));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.shape(this, Ui.WHITE, 20));
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        card.addView(Ui.text(this, "המפתח שלך", 16, Ui.TEXT, true));
        EditText key = input("הדבק כאן את המפתח");
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        key.setTextSize(16);
        card.addView(key, row(10));
        TextView err = Ui.text(this, error == null ? "" : error, 15, Ui.RED, false);
        err.setVisibility(error == null ? View.GONE : View.VISIBLE);
        card.addView(err, row(8));
        card.addView(Ui.button(this, "שמור והתחל לחפש", true, v -> {
            String k = key.getText().toString().replaceAll("\\s", "");
            if (k.length() < 20) { err.setText("המפתח קצר מדי. בדוק שהעתקת את כולו."); err.setVisibility(View.VISIBLE); return; }
            prefs.edit().putString("key", k).apply();
            hideKeyboard(key);
            showSearch();
        }), row(16));
        l.addView(card, row(24));
        l.addView(Ui.button(this, "אין לי מפתח, להרשמה", false, v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://serpapi.com/users/sign_up"))); }
            catch (ActivityNotFoundException e) { err.setText("לא נמצא דפדפן בטלפון"); err.setVisibility(View.VISIBLE); }
        }), row(16));
        TextView n = Ui.text(this, "המפתח נשמר רק בטלפון הזה.", 14, Ui.TEXT2, false);
        n.setGravity(Gravity.CENTER);
        l.addView(n, row(16));
        ScrollView s = new ScrollView(this);
        s.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        s.addView(l);
        setContentView(s);
    }

    // ---- search

    private void showSearch() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setBackgroundColor(Ui.WHITE);
        head.setElevation(dp(3));
        head.setPadding(dp(16), dp(16), dp(16), dp(16));
        head.addView(Ui.text(this, "חיפוש מוצרים", 24, Ui.TEXT, true));
        field = input("מה לחפש?");
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.setOnEditorActionListener((v, a, e) -> {
            // A physical Enter key reports both press and release; search only once.
            if (e == null || e.getAction() == android.view.KeyEvent.ACTION_DOWN) search();
            return true;
        });
        head.addView(field, row(12));
        head.addView(Ui.button(this, "חפש", true, v -> search()), row(12));
        root.addView(head, new LinearLayout.LayoutParams(-1, -2));
        body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        message("מחפשים באיביי ובאמזון", "כתוב מוצר בעברית או באנגלית, והתוצאות יופיעו כאן עם תמונה ומחיר.", "החלפת מפתח", v -> showKey(null));
    }

    private void message(String title, String text, String action, View.OnClickListener l) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(32), dp(24), dp(32), dp(24));
        ImageView i = new ImageView(this); i.setImageResource(R.drawable.bag);
        c.addView(i, new LinearLayout.LayoutParams(dp(96), dp(96)));
        TextView t = Ui.text(this, title, 21, Ui.TEXT, true), s = Ui.text(this, text, 16, Ui.TEXT2, false);
        t.setGravity(Gravity.CENTER); s.setGravity(Gravity.CENTER);
        c.addView(t, row(20)); c.addView(s, row(8));
        if (action != null) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.topMargin = dp(20);
            c.addView(Ui.button(this, action, false, l), p);
        }
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(false); sv.addView(c);
        body.removeAllViews();
        body.addView(sv, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
    }

    private void loading(String text) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER);
        c.addView(new ProgressBar(this), new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView t = Ui.text(this, text, 17, Ui.TEXT2, false); t.setGravity(Gravity.CENTER);
        c.addView(t, row(16));
        body.removeAllViews();
        body.addView(c, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
    }

    private void hideKeyboard(View v) {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(v.getWindowToken(), 0);
        v.clearFocus();
    }

    private void ui(int id, Runnable r) { runOnUiThread(() -> { if (id == run && !isDestroyed()) r.run(); }); }

    private static Exception failure(Future<List<Item>> f, List<Item> into) {
        try { into.addAll(f.get()); return null; }
        catch (ExecutionException e) { return e.getCause() instanceof Exception ? (Exception) e.getCause() : e; }
        catch (InterruptedException e) { return e; }
    }

    private void search() {
        String q = field.getText().toString().trim();
        if (q.isEmpty()) { field.requestFocus(); return; }
        hideKeyboard(field);
        int id = ++run;
        String key = prefs.getString("key", "");
        boolean first = !prefs.getBoolean("model", false);
        loading(first ? "מוריד את התרגום לעברית.\nזה קורה רק בפעם הראשונה." : "מחפש באיביי ובאמזון…");
        pool.execute(() -> {
            boolean he = Hebrew.prepare();
            if (he) prefs.edit().putBoolean("model", true).apply();
            String query = q;
            if (Hebrew.isHebrew(q)) {
                try { if (!he) throw new Exception(); query = Hebrew.toEnglish(q); }
                catch (Exception e) {
                    ui(id, () -> message("התרגום עוד לא ירד", "בדוק את החיבור לאינטרנט ונסה שוב. אפשר גם לחפש בינתיים באנגלית.", "נסה שוב", v -> search()));
                    return;
                }
            }
            String en = query;
            if (first) ui(id, () -> loading("מחפש באיביי ובאמזון…"));
            Callable<List<Item>> ce = () -> Search.ebay(en, key), ca = () -> Search.amazon(en, key);
            Future<List<Item>> fe = pool.submit(ce), fa = pool.submit(ca);
            List<Item> e = new ArrayList<>(), a = new ArrayList<>(), all = new ArrayList<>();
            Exception xe = failure(fe, e), xa = failure(fa, a);
            for (int i = 0; i < Math.max(e.size(), a.size()); i++) {
                if (i < e.size()) all.add(e.get(i));
                if (i < a.size()) all.add(a.get(i));
            }
            if (all.isEmpty()) {
                Exception x = xe != null ? xe : xa;
                ui(id, () -> {
                    if (x instanceof Search.KeyException) showKey("SerpApi לא קיבל את המפתח. העתק אותו שוב והדבק כאן.");
                    else if (x instanceof Search.QuotaException) message("נגמרו החיפושים", "המכסה של SerpApi נוצלה. היא תתחדש לפי המסלול שלך.", null, null);
                    else if (x != null) message("החיפוש לא הצליח", "בדוק את החיבור לאינטרנט ונסה שוב. אם זה חוזר, ייתכן שהסינון בטלפון חוסם את serpapi.com.", "נסה שוב", v -> search());
                    else message("לא נמצאו מוצרים", "נסה מילה אחרת או תיאור קצר יותר.", null, null);
                });
                return;
            }
            String missing = xe != null ? "איביי לא ענה, מוצגות תוצאות מאמזון" : xa != null ? "אמזון לא ענה, מוצגות תוצאות מאיביי" : null;
            ui(id, () -> results(all, missing));
            if (!he) return;
            for (int i = 0; i < all.size() && id == run; i++) {
                try {
                    String t = Hebrew.toHebrew(all.get(i).title);
                    int at = i;
                    ui(id, () -> { all.get(at).title = t; adapter.notifyItemChanged(at, "title"); });
                } catch (Exception ignored) { }
            }
        });
    }

    private void results(List<Item> list, String note) {
        items.clear(); items.addAll(list);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        TextView n = Ui.text(this, items.size() + " מוצרים" + (note == null ? "" : ". " + note), 15, Ui.TEXT2, false);
        n.setPadding(dp(20), dp(14), dp(20), dp(6));
        c.addView(n);
        RecyclerView r = new RecyclerView(this);
        r.setLayoutManager(new GridLayoutManager(this, 2));
        r.setPadding(dp(10), 0, dp(10), dp(16)); r.setClipToPadding(false);
        r.setItemAnimator(null);
        adapter = new Cards();
        r.setAdapter(adapter);
        c.addView(r, new LinearLayout.LayoutParams(-1, 0, 1));
        body.removeAllViews();
        body.addView(c, new FrameLayout.LayoutParams(-1, -1));
    }

    private void picture(Item t) {
        Dialog d = new Dialog(this, android.R.style.Theme_Material_Light_NoActionBar);
        FrameLayout f = new FrameLayout(this);
        f.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        f.setBackgroundColor(Ui.WHITE);
        List<String> urls = new ArrayList<>();
        urls.add(t.image);
        RecyclerView pages = new RecyclerView(this);
        LinearLayoutManager lm = new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false);
        pages.setLayoutManager(lm);
        pages.setItemAnimator(null);
        new PagerSnapHelper().attachToRecyclerView(pages);
        Pictures pa = new Pictures(urls, t.title);
        pages.setAdapter(pa);
        f.addView(pages, new FrameLayout.LayoutParams(-1, -1));
        TextView count = Ui.text(this, "", 16, Ui.TEXT, true);
        count.setPadding(dp(18), dp(8), dp(18), dp(8));
        GradientDrawable cg = Ui.shape(this, 0xFFF1F3F4, 22);
        cg.setStroke(dp(1), Ui.LINE);
        count.setBackground(cg);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        cp.bottomMargin = dp(28);
        f.addView(count, cp);
        Runnable number = () -> {
            int at = lm.findFirstCompletelyVisibleItemPosition();
            if (at >= 0) count.setText(urls.size() == 1 ? "תמונה אחת" : (at + 1) + " מתוך " + urls.size());
        };
        pages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(RecyclerView r, int state) { if (state == RecyclerView.SCROLL_STATE_IDLE && urls.size() > 1) number.run(); }
        });
        Consumer<List<String>> fill = all -> {
            Set<String> seen = new HashSet<>();
            seen.add(Images.identity(t.image));
            for (String u : all) if (seen.add(Images.identity(u))) urls.add(u);
            if (urls.size() > 1) pa.notifyItemRangeInserted(1, urls.size() - 1);
            pages.post(number);
        };
        String gid = t.shop + t.id;
        if (galleries.containsKey(gid)) fill.accept(galleries.get(gid));
        else if (t.id.isEmpty()) count.setText("תמונה אחת");
        else {
            count.setText("טוען עוד תמונות…");
            String key = prefs.getString("key", "");
            pool.execute(() -> {
                try {
                    List<String> all = Search.gallery(t, key);
                    runOnUiThread(() -> { galleries.put(gid, all); if (d.isShowing()) fill.accept(all); });
                } catch (Exception e) {
                    runOnUiThread(() -> count.setText(e instanceof Search.QuotaException ? "נגמרה המכסה, אין עוד תמונות" : "שאר התמונות לא נטענו"));
                }
            });
        }
        ImageView x = new ImageView(this);
        x.setImageResource(R.drawable.close);
        x.setScaleType(ImageView.ScaleType.CENTER);
        x.setContentDescription("סגור");
        GradientDrawable g = Ui.shape(this, 0xFFF1F3F4, 26);
        g.setStroke(dp(1), Ui.LINE);
        x.setBackground(g);
        x.setOnClickListener(v -> d.dismiss());
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.TOP | Gravity.START);
        p.setMargins(dp(16), dp(16), dp(16), dp(16));
        f.addView(x, p);
        d.setContentView(f);
        d.getWindow().setStatusBarColor(Ui.WHITE);
        d.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        d.show();
    }

    private final class Pictures extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        final List<String> urls; final String title;
        Pictures(List<String> u, String t) { urls = u; title = t; }
        @Override public int getItemCount() { return urls.size(); }
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup p, int type) {
            ZoomView z = new ZoomView(MainActivity.this);
            z.setLayoutParams(new RecyclerView.LayoutParams(-1, -1));
            return new RecyclerView.ViewHolder(z) { };
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder h, int i) {
            h.itemView.setContentDescription(title);
            Images.open((ZoomView) h.itemView, urls.get(i));
        }
    }

    private static final class Card extends RecyclerView.ViewHolder {
        ImageView image; TextView title, price, shop;
        Card(View v) { super(v); }
    }

    private final class Cards extends RecyclerView.Adapter<Card> {
        @Override public int getItemCount() { return items.size(); }

        @Override public Card onCreateViewHolder(ViewGroup p, int type) {
            LinearLayout l = new LinearLayout(MainActivity.this);
            l.setOrientation(LinearLayout.VERTICAL);
            l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            GradientDrawable g = Ui.shape(MainActivity.this, Ui.WHITE, 18);
            g.setStroke(dp(1), Ui.LINE);
            l.setBackground(g); l.setClipToOutline(true);
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(-1, -2);
            lp.setMargins(dp(6), dp(6), dp(6), dp(6));
            l.setLayoutParams(lp);
            Card c = new Card(l);
            c.image = new ImageView(MainActivity.this);
            c.image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            c.image.setPadding(dp(10), dp(10), dp(10), dp(10));
            l.addView(c.image, new LinearLayout.LayoutParams(-1, dp(160)));
            View line = new View(MainActivity.this); line.setBackgroundColor(Ui.LINE);
            l.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
            LinearLayout t = new LinearLayout(MainActivity.this);
            t.setOrientation(LinearLayout.VERTICAL);
            t.setPadding(dp(12), dp(10), dp(12), dp(12));
            c.price = Ui.text(MainActivity.this, "", 19, Ui.BLUE, true);
            c.price.setSingleLine(true); c.price.setEllipsize(TextUtils.TruncateAt.END);
            c.title = Ui.text(MainActivity.this, "", 15, Ui.TEXT, false);
            c.title.setLines(3); c.title.setEllipsize(TextUtils.TruncateAt.END);
            c.title.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
            c.shop = Ui.text(MainActivity.this, "", 14, Ui.TEXT2, false);
            c.shop.setSingleLine(true);
            t.addView(c.price); t.addView(c.title, row(4)); t.addView(c.shop, row(8));
            l.addView(t);
            return c;
        }

        @Override public void onBindViewHolder(Card c, int i, List<Object> payloads) {
            if (payloads.isEmpty()) onBindViewHolder(c, i); else c.title.setText(items.get(i).title);
        }

        @Override public void onBindViewHolder(Card c, int i) {
            Item t = items.get(i);
            c.title.setText(t.title);
            c.price.setText(t.price.isEmpty() ? "מחיר לא מוצג" : "\u2066" + t.price + "\u2069");
            c.shop.setText(("eBay".equals(t.shop) ? "איביי" : "אמזון") + (t.note.isEmpty() ? "" : " · " + t.note));
            c.image.setContentDescription(t.title);
            c.image.setOnClickListener(v -> picture(t));
            Images.load(c.image, t.image);
        }
    }
}
