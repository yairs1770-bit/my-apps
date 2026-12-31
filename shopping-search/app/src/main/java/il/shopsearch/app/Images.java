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
    /** Preview address to full-size address, for web pictures. */
    private static final java.util.Map<String, String> ORIGINAL = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 6)) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    /** Count of pictures that arrived, and why the last one did not, for an explanation on screen. */
    static volatile int arrived;
    static volatile String trouble = "";

    static void load(ImageView v, String url) {
        v.setTag(url);
        Bitmap hit = CACHE.get(url);
        v.setImageBitmap(hit);
        if (hit != null) return;
        POOL.execute(() -> {
            if (!url.equals(v.getTag())) return;
            try {
                Bitmap b;
                try { b = fetch(url, 600); if (b == null) throw new java.io.IOException("קוד 1"); }
                catch (Exception e) {
                    String why = e.getMessage() != null && e.getMessage().startsWith("קוד") ? e.getMessage() : e.getClass().getSimpleName();
                    trouble = android.net.Uri.parse(url).getHost() + ", " + why;
                    // No preview: use the full picture, scaled down.
                    if (!ORIGINAL.containsKey(url) || !url.equals(v.getTag())) return;
                    b = fetch(ORIGINAL.get(url), 400);
                    if (b == null) return;
                }
                arrived++;
                Bitmap r = b;
                CACHE.put(url, b);
                UI.post(() -> { if (url.equals(v.getTag())) v.setImageBitmap(r); });
            } catch (Exception ignored) { }
        });
    }

    /** Search results carry only a tiny preview, so a sharp picture is taken from the video's own page. */
    static void poster(ImageView v, Video t) {
        String id = "poster:" + t.link;
        v.setTag(id);
        Bitmap hit = CACHE.get(id);
        if (hit != null) { put(v, id, hit); return; }
        v.setImageBitmap(null);
        POOL.execute(() -> {
            if (!id.equals(v.getTag())) return;
            Bitmap b = null;
            String y = Video.youtube(t.link);
            if (y != null) b = quiet("https://i.ytimg.com/vi/" + y + "/hq720.jpg");
            if (b == null && t.thumb.startsWith("http")) {
                b = quiet(t.thumb);
                Bitmap small = b;
                if (small != null) UI.post(() -> put(v, id, small));
            }
            if (y == null && (b == null || b.getWidth() < 480)) {
                String big = pagePicture(t.link);
                Bitmap s = big == null ? null : quiet(big);
                if (s != null && (b == null || s.getWidth() > b.getWidth())) b = s;
            }
            if (b == null) return;
            CACHE.put(id, b);
            Bitmap r = b;
            UI.post(() -> put(v, id, r));
        });
    }

    private static void put(ImageView v, String id, Bitmap b) {
        if (!id.equals(v.getTag())) return;
        // Always fills the card, even when only a small, soft picture exists: his choice.
        v.setImageBitmap(b);
    }

    private static Bitmap quiet(String url) { try { return fetch(url, 1000); } catch (Exception e) { return null; } }

    private static String pagePicture(String link) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(link).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Mobile Safari/537.36");
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            try (java.io.InputStream in = c.getInputStream()) {
                byte[] b = new byte[16384];
                for (int n; o.size() < 400000 && (n = in.read(b)) > 0; ) o.write(b, 0, n);
            } finally { c.disconnect(); }
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("<meta[^>]+(?:og:image|twitter:image)[^>]*>", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(o.toString("UTF-8"));
            while (m.find()) {
                java.util.regex.Matcher u = java.util.regex.Pattern.compile("content\\s*=\\s*[\"']([^\"']+)").matcher(m.group());
                if (u.find()) {
                    String s = new URL(new URL(link), u.group(1).replace("&amp;", "&")).toString();
                    if (s.matches("(?i)https?://.*")) return BuildConfig.DEBUG ? s : s.replaceFirst("(?i)^http:", "https:");
                }
            }
        } catch (Exception ignored) { }
        return null;
    }

    static void original(Photo p) {
        if (p.original.startsWith("http") && !p.original.equals(p.thumb))
            ORIGINAL.put(p.thumb, BuildConfig.DEBUG ? p.original : p.original.replaceFirst("^http:", "https:"));
    }

    /** Saves to the phone's gallery. Returns 2 for the full picture, 1 when only the small one was available, 0 on failure. */
    static int save(android.content.Context c, String url) {
        String big = large(url);
        if (store(c, big)) return 2;
        return !big.equals(url) && store(c, url) ? 1 : 0;
    }

    private static boolean store(android.content.Context c, String url) {
        android.net.Uri row = null;
        android.content.ContentResolver r = c.getContentResolver();
        try {
            byte[] d = Search.read(connect(url).getInputStream());
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(d, 0, d.length, o);
            if (o.outMimeType == null) return false;
            android.content.ContentValues v = new android.content.ContentValues();
            v.put("_display_name", "image-" + System.currentTimeMillis());
            v.put("mime_type", o.outMimeType);
            v.put("relative_path", "Pictures/Search");
            v.put("is_pending", 1);
            row = r.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            try (java.io.OutputStream out = r.openOutputStream(row)) { out.write(d); }
            v.clear(); v.put("is_pending", 0);
            r.update(row, v, null, null);
            return true;
        } catch (Exception e) {
            if (row != null) try { r.delete(row, null, null); } catch (Exception ignored) { }
            return false;
        }
    }

    private static HttpURLConnection connect(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(20000);
        int code = c.getResponseCode();
        if (code >= 400) throw new java.io.IOException("קוד " + code);
        return c;
    }

    private static Bitmap fetch(String url, int size) throws Exception {
        byte[] d = Search.read(connect(url).getInputStream());
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(d, 0, d.length, o);
        o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, Math.max(o.outWidth, o.outHeight) / size)));
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeByteArray(d, 0, d.length, o);
    }

    /** The shops serve the same picture in larger sizes under a slightly different name. */
    static String large(String url) {
        String o = ORIGINAL.get(url);
        if (o != null) return o;
        if (url.contains("ebayimg.com")) return url.replace("/thumbs/", "/").replaceAll("s-l\\d+\\.", "s-l1600.");
        if (url.contains("media-amazon.com")) return url.replaceAll("\\._[^/]*_\\.", "._AC_SL1500_.");
        return url;
    }

    /** The same picture has one identity in every size. */
    static String identity(String url) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/(?:g|I)/([^/.]+)").matcher(url);
        return m.find() ? m.group(1) : url;
    }

    static void open(ZoomView v, String url) {
        v.setTag(url);
        Bitmap small = CACHE.get(url);
        v.reset(small);
        POOL.execute(() -> {
            Bitmap s = small;
            if (s == null) try { s = fetch(url, 600); if (s != null) { CACHE.put(url, s); show(v, url, s); } } catch (Exception ignored) { }
            if (!url.equals(v.getTag())) return;
            try {
                Bitmap b = fetch(large(url), 1600);
                if (b != null && (s == null || b.getWidth() > s.getWidth())) show(v, url, b);
            } catch (Exception ignored) { }
        });
    }

    private static void show(ZoomView v, String url, Bitmap b) { UI.post(() -> { if (url.equals(v.getTag())) v.show(b); }); }
}
