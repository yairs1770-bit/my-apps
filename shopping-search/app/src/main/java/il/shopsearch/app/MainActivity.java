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
import android.widget.Switch;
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
    private final FrameLayout[] bodies = new FrameLayout[3];
    private final TextView[] tabs = new TextView[3];
    private final String[] queries = {"", "", ""};
    private final int[] runs = new int[3];
    private int mode; // 0 products, 1 videos, 2 pictures

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        if (prefs.getString("key", "").isEmpty()) showKey(null); else showSearch();
        String q = BuildConfig.DEBUG ? getIntent().getStringExtra("q") : null; // emulator test only
        if (q != null && field != null) { if (getIntent().hasExtra("video")) select(1); if (getIntent().hasExtra("photos")) select(2); field.setText(q); search(); }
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
        runs[0]++; runs[1]++; runs[2]++;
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
        LinearLayout bar = new LinearLayout(this);
        bar.setBackground(Ui.shape(this, 0xFFF1F3F4, 26));
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < 3; i++) {
            int at = i;
            tabs[i] = Ui.text(this, new String[]{"מוצרים", "סרטונים", "תמונות"}[i], 16, Ui.TEXT2, true);
            tabs[i].setGravity(Gravity.CENTER); tabs[i].setMinHeight(dp(44));
            tabs[i].setOnClickListener(v -> select(at));
            bar.addView(tabs[i], new LinearLayout.LayoutParams(0, -2, 1));
        }
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(bar, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.gear); gear.setScaleType(ImageView.ScaleType.CENTER);
        gear.setContentDescription("הגדרות");
        gear.setOnClickListener(v -> settings());
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(48), dp(48));
        gp.setMarginStart(dp(6));
        line.addView(gear, gp);
        head.addView(line, new LinearLayout.LayoutParams(-1, -2));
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
        for (int i = 0; i < 3; i++) {
            bodies[i] = new FrameLayout(this);
            root.addView(bodies[i], new LinearLayout.LayoutParams(-1, 0, 1));
        }
        setContentView(root);
        body = bodies[1];
        message("סרטונים מכל הרשת", "כתוב כל נושא, למשל נוף או חדשות, והסרטונים יופיעו כאן.", null, null);
        body = bodies[2];
        message("תמונות מכל הרשת", "כתוב מה לחפש, למשל הרי הגליל, והתמונות יופיעו כאן.", null, null);
        body = bodies[0];
        message("מחפשים באיביי ובאמזון", "כתוב מוצר בעברית או באנגלית, והתוצאות יופיעו כאן עם תמונה ומחיר.", null, null);
        select(0);
    }

    // ---- settings

    private boolean safe() { return prefs.getBoolean("safe", true); }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = Ui.shape(this, Ui.WHITE, 20);
        g.setStroke(dp(1), Ui.LINE);
        c.setBackground(g);
        c.setPadding(dp(20), dp(18), dp(20), dp(18));
        return c;
    }

    private void settings() {
        hideKeyboard(field);
        Dialog d = new Dialog(this, android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setBackgroundColor(0xFFF1F3F4);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(Ui.WHITE);
        top.setPadding(dp(8), dp(8), dp(20), dp(8));
        ImageView x = new ImageView(this);
        x.setImageResource(R.drawable.close); x.setScaleType(ImageView.ScaleType.CENTER);
        x.setContentDescription("סגור"); x.setOnClickListener(v -> d.dismiss());
        top.addView(x, new LinearLayout.LayoutParams(dp(52), dp(52)));
        top.addView(Ui.text(this, "הגדרות", 22, Ui.TEXT, true));
        l.addView(top, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout in = new LinearLayout(this);
        in.setOrientation(LinearLayout.VERTICAL);
        in.setPadding(dp(16), dp(20), dp(16), dp(24));
        LinearLayout sc = card();
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(Ui.text(this, "חיפוש בטוח", 18, Ui.TEXT, true), new LinearLayout.LayoutParams(0, -2, 1));
        Switch sw = new Switch(this);
        sw.setChecked(safe()); sw.setClickable(false); sw.setFocusable(false);
        r.addView(sw);
        sc.addView(r);
        TextView st = Ui.text(this, "", 15, Ui.TEXT2, false);
        Runnable state = () -> {
            sw.setChecked(safe());
            st.setText(safe() ? "פועל בסרטונים ובתמונות. גוגל מסנן תוכן בוטה. כדי לכבות צריך קוד." : "כבוי. התוצאות לא מסוננות. לחץ כדי להפעיל שוב, בלי קוד.");
            st.setTextColor(safe() ? Ui.TEXT2 : Ui.RED);
        };
        state.run();
        sc.addView(st, row(6));
        sc.setContentDescription("חיפוש בטוח");
        sc.setOnClickListener(v -> {
            if (safe()) askCode(() -> { prefs.edit().putBoolean("safe", false).apply(); state.run(); });
            else { prefs.edit().putBoolean("safe", true).apply(); state.run(); }
        });
        in.addView(sc, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout kc = card();
        kc.addView(Ui.text(this, "מפתח SerpApi", 18, Ui.TEXT, true));
        kc.addView(Ui.text(this, "המפתח שמור בטלפון הזה.", 15, Ui.TEXT2, false), row(4));
        kc.addView(Ui.button(this, "החלפת מפתח", false, v -> { d.dismiss(); showKey(null); }), row(14));
        in.addView(kc, row(14));
        TextView ver = Ui.text(this, "גרסה " + BuildConfig.VERSION_NAME, 14, Ui.TEXT2, false);
        ver.setGravity(Gravity.CENTER);
        in.addView(ver, row(20));
        ScrollView s = new ScrollView(this);
        s.addView(in);
        l.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        d.setContentView(l);
        d.getWindow().setStatusBarColor(Ui.WHITE);
        d.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        d.show();
    }

    private void askCode(Runnable ok) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout c = card();
        c.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        c.setPadding(dp(24), dp(24), dp(24), dp(20));
        c.addView(Ui.text(this, "כיבוי החיפוש הבטוח", 21, Ui.TEXT, true));
        c.addView(Ui.text(this, "הקלד את הקוד הסודי.", 16, Ui.TEXT2, false), row(4));
        EditText e = input("");
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setGravity(Gravity.CENTER); e.setTextSize(24);
        e.setContentDescription("קוד סודי");
        c.addView(e, row(16));
        TextView err = Ui.text(this, "", 15, Ui.RED, false);
        err.setVisibility(View.GONE);
        c.addView(err, row(8));
        TextView[] b = new TextView[1];
        b[0] = Ui.button(this, "אישור", true, v -> {
            String code = e.getText().toString();
            if (code.isEmpty()) return;
            b[0].setEnabled(false);
            pool.execute(() -> {
                boolean good = Lock.opens(code);
                runOnUiThread(() -> {
                    b[0].setEnabled(true);
                    if (!d.isShowing()) return;
                    if (good) { d.dismiss(); ok.run(); return; }
                    e.setText(""); err.setText("הקוד לא נכון"); err.setVisibility(View.VISIBLE);
                });
            });
        });
        c.addView(b[0], row(16));
        c.addView(Ui.button(this, "ביטול", false, v -> d.dismiss()), row(8));
        d.setContentView(c);
        android.view.Window w = d.getWindow();
        w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        w.setLayout(getResources().getDisplayMetrics().widthPixels - dp(40), -2);
        w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
        e.requestFocus();
    }

    /** Each tab keeps its own words and results, so going back costs no search. */
    private void select(int to) {
        queries[mode] = field.getText().toString();
        mode = to;
        body = bodies[to];
        field.setText(queries[to]); field.setSelection(field.length());
        field.setHint(new String[]{"איזה מוצר לחפש?", "איזה סרטון לחפש?", "איזו תמונה לחפש?"}[to]);
        for (int i = 0; i < 3; i++) {
            bodies[i].setVisibility(i == to ? View.VISIBLE : View.GONE);
            tabs[i].setBackground(i == to ? Ui.shape(this, Ui.SEL, 22) : null);
            tabs[i].setTextColor(i == to ? Ui.ON_SEL : Ui.TEXT2);
            tabs[i].setSelected(i == to);
        }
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

    private void ui(int m, int id, Runnable r) {
        runOnUiThread(() -> {
            if (id != runs[m] || isDestroyed()) return;
            FrameLayout shown = body;
            body = bodies[m]; r.run(); // write to the tab that asked, even if he moved to the other one
            body = shown;
        });
    }

    private static Exception failure(Future<List<Item>> f, List<Item> into) {
        try { into.addAll(f.get()); return null; }
        catch (ExecutionException e) { return e.getCause() instanceof Exception ? (Exception) e.getCause() : e; }
        catch (InterruptedException e) { return e; }
    }

    private void search() {
        String q = field.getText().toString().trim();
        if (q.isEmpty()) { field.requestFocus(); return; }
        hideKeyboard(field);
        if (mode == 1) { videos(q); return; }
        if (mode == 2) { photos(q); return; }
        int id = ++runs[0];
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
                    ui(0, id, () -> message("התרגום עוד לא ירד", "בדוק את החיבור לאינטרנט ונסה שוב. אפשר גם לחפש בינתיים באנגלית.", "נסה שוב", v -> search()));
                    return;
                }
            }
            String en = query;
            if (first) ui(0, id, () -> loading("מחפש באיביי ובאמזון…"));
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
                ui(0, id, () -> problem(x, "לא נמצאו מוצרים"));
                return;
            }
            String missing = xe != null ? "איביי לא ענה, מוצגות תוצאות מאמזון" : xa != null ? "אמזון לא ענה, מוצגות תוצאות מאיביי" : null;
            ui(0, id, () -> results(all, missing));
            if (!he) return;
            for (int i = 0; i < all.size() && id == runs[0]; i++) {
                try {
                    String t = Hebrew.toHebrew(all.get(i).title);
                    int at = i;
                    ui(0, id, () -> { all.get(at).title = t; adapter.notifyItemChanged(at, "title"); });
                } catch (Exception ignored) { }
            }
        });
    }

    private void problem(Exception x, String none) {
        if (x instanceof Search.KeyException) showKey("SerpApi לא קיבל את המפתח. העתק אותו שוב והדבק כאן.");
        else if (x instanceof Search.QuotaException) message("נגמרו החיפושים", "המכסה של SerpApi נוצלה. היא תתחדש לפי המסלול שלך.", null, null);
        else if (x != null) message("החיפוש לא הצליח", "בדוק את החיבור לאינטרנט ונסה שוב. אם זה חוזר, ייתכן שהסינון בטלפון חוסם את serpapi.com.", "נסה שוב", v -> search());
        else message(none, "נסה מילה אחרת או תיאור קצר יותר.", null, null);
    }

    // ---- videos

    private void videos(String q) {
        int id = ++runs[1];
        String key = prefs.getString("key", "");
        loading("מחפש סרטונים…");
        pool.execute(() -> {
            try {
                List<Video> found = Search.videos(q, 0, safe(), key);
                ui(1, id, () -> { if (found.isEmpty()) problem(null, "לא נמצאו סרטונים"); else new Videos(q, key, id, found).show(); });
            } catch (Exception e) { ui(1, id, () -> problem(e, null)); }
        });
    }

    private static final class Clip extends RecyclerView.ViewHolder {
        ImageView image; TextView title, site, time;
        Clip(View v) { super(v); }
    }

    private final class Videos extends RecyclerView.Adapter<Clip> {
        final List<Video> list; final String q, key; final int id;
        int next = 10; boolean busy, end; String more = "עוד סרטונים";

        Videos(String q, String key, int id, List<Video> l) { this.q = q; this.key = key; this.id = id; list = new ArrayList<>(l); }

        void show() {
            RecyclerView r = new RecyclerView(MainActivity.this);
            r.setLayoutManager(new LinearLayoutManager(MainActivity.this));
            r.setPadding(dp(16), dp(10), dp(16), dp(20)); r.setClipToPadding(false);
            r.setItemAnimator(null);
            r.setAdapter(this);
            body.removeAllViews();
            body.addView(r, new FrameLayout.LayoutParams(-1, -1));
            hebrew(0, new ArrayList<>(list));
        }

        /** Foreign titles turn to Hebrew when the language model is already on the phone. */
        void hebrew(int from, List<Video> part) {
            if (!prefs.getBoolean("model", false)) return;
            pool.execute(() -> {
                if (!Hebrew.prepare()) return;
                for (int i = 0; i < part.size(); i++) {
                    Video v = part.get(i);
                    if (Hebrew.isHebrew(v.title)) continue;
                    try { String t = Hebrew.toHebrew(v.title); int at = from + i; ui(1, id, () -> { v.title = t; notifyItemChanged(at, "title"); }); }
                    catch (Exception ignored) { }
                }
            });
        }

        void loadMore() {
            if (busy) return;
            busy = true; more = "טוען…"; notifyItemChanged(list.size());
            pool.execute(() -> {
                try {
                    List<Video> l = Search.videos(q, next, safe(), key);
                    ui(1, id, () -> {
                        int at = list.size();
                        busy = false; more = "עוד סרטונים"; next += 10;
                        if (l.isEmpty()) { end = true; notifyItemRemoved(at); return; }
                        list.addAll(l); notifyItemRangeInserted(at, l.size());
                        notifyItemChanged(list.size());
                        hebrew(at, l);
                    });
                } catch (Exception e) {
                    ui(1, id, () -> { busy = false; more = e instanceof Search.QuotaException ? "נגמרה המכסה" : "לא הצליח, נסה שוב"; notifyItemChanged(list.size()); });
                }
            });
        }

        @Override public int getItemCount() { return list.size() + (end ? 0 : 1); }
        @Override public int getItemViewType(int i) { return i == list.size() ? 1 : 0; }

        @Override public Clip onCreateViewHolder(ViewGroup p, int type) {
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(-1, -2);
            lp.setMargins(0, dp(7), 0, dp(7));
            if (type == 1) {
                TextView t = Ui.button(MainActivity.this, "", false, v -> loadMore());
                t.setLayoutParams(lp);
                Clip c = new Clip(t); c.title = t;
                return c;
            }
            LinearLayout l = new LinearLayout(MainActivity.this);
            l.setOrientation(LinearLayout.VERTICAL);
            l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            GradientDrawable g = Ui.shape(MainActivity.this, Ui.WHITE, 18);
            g.setStroke(dp(1), Ui.LINE);
            l.setBackground(g); l.setClipToOutline(true); l.setLayoutParams(lp);
            Clip c = new Clip(l);
            FrameLayout top = new FrameLayout(MainActivity.this);
            top.setBackgroundColor(0xFFE8EAED);
            c.image = new ImageView(MainActivity.this);
            c.image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            top.addView(c.image, new FrameLayout.LayoutParams(-1, -1));
            ImageView play = new ImageView(MainActivity.this);
            play.setImageResource(R.drawable.play);
            top.addView(play, new FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER));
            c.time = Ui.text(MainActivity.this, "", 14, Ui.WHITE, true);
            c.time.setBackground(Ui.shape(MainActivity.this, Ui.NIGHT, 8));
            c.time.setPadding(dp(8), dp(2), dp(8), dp(2));
            FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
            tp.setMargins(dp(10), dp(10), dp(10), dp(10));
            top.addView(c.time, tp);
            l.addView(top, new LinearLayout.LayoutParams(-1, (getResources().getDisplayMetrics().widthPixels - dp(32)) * 9 / 16));
            LinearLayout t = new LinearLayout(MainActivity.this);
            t.setOrientation(LinearLayout.VERTICAL);
            t.setPadding(dp(16), dp(12), dp(16), dp(14));
            c.title = Ui.text(MainActivity.this, "", 17, Ui.TEXT, true);
            c.title.setMaxLines(2); c.title.setEllipsize(TextUtils.TruncateAt.END);
            c.title.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
            c.site = Ui.text(MainActivity.this, "", 14, Ui.TEXT2, false);
            t.addView(c.title); t.addView(c.site, row(4));
            l.addView(t);
            return c;
        }

        @Override public void onBindViewHolder(Clip c, int i, List<Object> payloads) {
            if (payloads.isEmpty() || i == list.size()) onBindViewHolder(c, i); else c.title.setText(list.get(i).title);
        }

        @Override public void onBindViewHolder(Clip c, int i) {
            if (i == list.size()) { c.title.setText(more); return; }
            Video v = list.get(i);
            c.title.setText(v.title); c.site.setText(v.site);
            c.time.setText(v.duration); c.time.setVisibility(v.duration.isEmpty() ? View.GONE : View.VISIBLE);
            c.itemView.setOnClickListener(x -> VideoActivity.open(MainActivity.this, v));
            Images.poster(c.image, v);
        }
    }

    // ---- pictures

    private void photos(String q) {
        int id = ++runs[2];
        String key = prefs.getString("key", "");
        loading("מחפש תמונות…");
        pool.execute(() -> {
            try {
                List<Photo> found = Search.photos(q, 0, safe(), key);
                ui(2, id, () -> { if (found.isEmpty()) problem(null, "לא נמצאו תמונות"); else new Photos(q, key, id, found).show(); });
            } catch (Exception e) { ui(2, id, () -> problem(e, null)); }
        });
    }

    private final class Photos extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        final List<String> urls = new ArrayList<>(), titles = new ArrayList<>();
        final String q, key; final int id;
        int page; boolean busy, end; String more = "עוד תמונות";

        Photos(String q, String key, int id, List<Photo> l) { this.q = q; this.key = key; this.id = id; add(l); }

        int add(List<Photo> l) {
            int n = 0;
            Set<String> have = new HashSet<>(urls);
            for (Photo p : l) if (have.add(p.thumb)) { Images.original(p); urls.add(p.thumb); titles.add(p.title); n++; }
            return n;
        }

        void show() {
            RecyclerView r = new RecyclerView(MainActivity.this);
            GridLayoutManager g = new GridLayoutManager(MainActivity.this, 3);
            g.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() { @Override public int getSpanSize(int i) { return i == urls.size() ? 3 : 1; } });
            r.setLayoutManager(g);
            r.setPadding(dp(12), dp(10), dp(12), dp(20)); r.setClipToPadding(false);
            r.setItemAnimator(null);
            r.setAdapter(this);
            body.removeAllViews();
            FrameLayout holder = body;
            holder.addView(r, new FrameLayout.LayoutParams(-1, -1));
            int before = Images.arrived;
            Images.trouble = "";
            holder.postDelayed(() -> {
                if (id != runs[2] || isDestroyed() || Images.arrived > before) return;
                FrameLayout shown = body;
                body = holder;
                message("התמונות לא נטענו", "החיפוש מצא " + urls.size() + " תמונות, אבל הן לא הגיעו לטלפון.\n\n" + (Images.trouble.isEmpty() ? "אין תשובה מהשרת" : Images.trouble), "נסה שוב", v -> show());
                body = shown;
            }, 20000);
        }

        void loadMore() {
            if (busy) return;
            busy = true; more = "טוען…"; notifyItemChanged(urls.size());
            pool.execute(() -> {
                try {
                    List<Photo> l = Search.photos(q, page + 1, safe(), key);
                    ui(2, id, () -> {
                        int at = urls.size(), n = add(l);
                        busy = false; more = "עוד תמונות"; page++;
                        if (n == 0) { end = true; notifyItemRemoved(at); return; }
                        notifyItemRangeInserted(at, n); notifyItemChanged(urls.size());
                    });
                } catch (Exception e) {
                    ui(2, id, () -> { busy = false; more = e instanceof Search.QuotaException ? "נגמרה המכסה" : "לא הצליח, נסה שוב"; notifyItemChanged(urls.size()); });
                }
            });
        }

        @Override public int getItemCount() { return urls.size() + (end ? 0 : 1); }
        @Override public int getItemViewType(int i) { return i == urls.size() ? 1 : 0; }

        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup p, int type) {
            View v;
            RecyclerView.LayoutParams lp;
            if (type == 1) {
                v = Ui.button(MainActivity.this, "", false, x -> loadMore());
                lp = new RecyclerView.LayoutParams(-1, -2);
                lp.setMargins(dp(4), dp(12), dp(4), dp(4));
            } else {
                ImageView i = new ImageView(MainActivity.this);
                i.setScaleType(ImageView.ScaleType.CENTER_CROP);
                i.setBackground(Ui.shape(MainActivity.this, 0xFFE8EAED, 12));
                i.setClipToOutline(true);
                v = i;
                lp = new RecyclerView.LayoutParams(-1, (getResources().getDisplayMetrics().widthPixels - dp(24)) / 3 - dp(8));
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            }
            v.setLayoutParams(lp);
            return new RecyclerView.ViewHolder(v) { };
        }

        @Override public void onBindViewHolder(RecyclerView.ViewHolder h, int i) {
            if (i == urls.size()) { ((TextView) h.itemView).setText(more); return; }
            h.itemView.setContentDescription(titles.get(i));
            h.itemView.setOnClickListener(v -> viewer(new ArrayList<>(urls), i));
            Images.load((ImageView) h.itemView, urls.get(i));
        }
    }

    /** One picture over the whole screen; swipe for the next, button to keep it. */
    private void viewer(List<String> urls, int start) {
        Dialog d = new Dialog(this, android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setBackgroundColor(Ui.WHITE);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(8), dp(6), dp(20), dp(6));
        ImageView x = new ImageView(this);
        x.setImageResource(R.drawable.close); x.setScaleType(ImageView.ScaleType.CENTER);
        x.setContentDescription("סגור"); x.setOnClickListener(v -> d.dismiss());
        top.addView(x, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView count = Ui.text(this, (start + 1) + " מתוך " + urls.size(), 17, Ui.TEXT, true);
        top.addView(count);
        l.addView(top, new LinearLayout.LayoutParams(-1, -2));
        RecyclerView pages = new RecyclerView(this);
        LinearLayoutManager lm = new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false);
        pages.setLayoutManager(lm);
        pages.setItemAnimator(null);
        new PagerSnapHelper().attachToRecyclerView(pages);
        pages.setAdapter(new Pictures(urls, "תמונה"));
        pages.scrollToPosition(start);
        int[] at = {start};
        pages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(RecyclerView r, int state) {
                int i = lm.findFirstCompletelyVisibleItemPosition();
                if (state == RecyclerView.SCROLL_STATE_IDLE && i >= 0) { at[0] = i; count.setText((i + 1) + " מתוך " + urls.size()); }
            }
        });
        l.addView(pages, new LinearLayout.LayoutParams(-1, 0, 1));
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            TextView[] b = new TextView[1];
            b[0] = Ui.button(this, "שמירה לגלריה", true, v -> {
                b[0].setEnabled(false); b[0].setText("שומר…");
                String url = urls.get(at[0]);
                pool.execute(() -> {
                    int ok = Images.save(getApplicationContext(), url);
                    runOnUiThread(() -> {
                        b[0].setEnabled(true); b[0].setText("שמירה לגלריה");
                        android.widget.Toast.makeText(this, ok == 2 ? "התמונה נשמרה בגלריה" : ok == 1 ? "נשמרה תמונה קטנה, הגדולה לא הייתה זמינה" : "השמירה לא הצליחה", android.widget.Toast.LENGTH_LONG).show();
                    });
                });
            });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
            bp.setMargins(dp(20), dp(12), dp(20), dp(20));
            l.addView(b[0], bp);
        }
        d.setContentView(l);
        d.getWindow().setStatusBarColor(Ui.WHITE);
        d.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        d.show();
    }

    // ---- products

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
