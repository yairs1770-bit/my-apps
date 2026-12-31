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
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(15000); c.setReadTimeout(20000);
                byte[] d = Search.read(c.getInputStream());
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(d, 0, d.length, o);
                o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, Math.max(o.outWidth, o.outHeight) / 600)));
                o.inJustDecodeBounds = false;
                Bitmap b = BitmapFactory.decodeByteArray(d, 0, d.length, o);
                if (b == null) return;
                CACHE.put(url, b);
                UI.post(() -> { if (url.equals(v.getTag())) v.setImageBitmap(b); });
            } catch (Exception ignored) { }
        });
    }
}
