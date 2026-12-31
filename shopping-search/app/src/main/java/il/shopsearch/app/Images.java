package il.shopsearch.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class Images {
    private static final ExecutorService POOL = Executors.newFixedThreadPool(6);
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 6)) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    static void load(ImageView v, String url) {
        v.setTag(url);
        Bitmap hit = CACHE.get(url);
        v.setImageBitmap(hit);
        if (hit != null) return;
        POOL.execute(() -> {
            if (!url.equals(v.getTag())) return;
            try {
                Bitmap b = fetch(url, 600);
                if (b == null) return;
                CACHE.put(url, b);
                UI.post(() -> { if (url.equals(v.getTag())) v.setImageBitmap(b); });
            } catch (Exception ignored) { }
        });
    }

    private static Bitmap fetch(String url, int size) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(20000);
        byte[] d = Search.read(c.getInputStream());
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(d, 0, d.length, o);
        o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, Math.max(o.outWidth, o.outHeight) / size)));
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeByteArray(d, 0, d.length, o);
    }

    /** The shops serve the same picture in larger sizes under a slightly different name. */
    static String large(String url) {
        if (url.contains("ebayimg.com")) return url.replaceAll("s-l\\d+\\.", "s-l1600.");
        if (url.contains("media-amazon.com")) return url.replaceAll("\\._[^/]*_\\.", "._AC_SL1500_.");
        return url;
    }

    static void open(ZoomView v, String url) {
        Bitmap small = CACHE.get(url);
        if (small != null) v.show(small);
        POOL.execute(() -> {
            Bitmap b = null;
            try { b = fetch(large(url), 1600); } catch (Exception ignored) { }
            if (b == null && small == null) try { b = fetch(url, 1600); } catch (Exception ignored) { }
            Bitmap r = b;
            if (r != null && (small == null || r.getWidth() > small.getWidth())) UI.post(() -> v.show(r));
        });
    }
}
