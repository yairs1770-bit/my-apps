package il.shopsearch.app;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

final class Search {
    static final class KeyException extends IOException {}
    static final class QuotaException extends IOException {}

    static List<Item> ebay(String q, String key) throws Exception {
        return parse(get("engine=ebay&ebay_domain=ebay.com&_nkw=", q, key), "eBay");
    }

    static List<Item> amazon(String q, String key) throws Exception {
        return parse(get("engine=amazon&amazon_domain=amazon.com&k=", q, key), "Amazon");
    }

    /** Videos from the whole web, ten per page. Google SafeSearch is on unless he turned it off with the code. */
    static List<Video> videos(String q, int start, boolean safe, String key) throws Exception {
        JSONArray a = get("engine=google_videos&safe=" + (safe ? "active" : "off") + "&gl=il&hl=iw&start=" + start + "&q=", q, key).optJSONArray("video_results");
        List<Video> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Video v = new Video();
            v.title = o.optString("title"); v.link = Video.target(o.optString("link"));
            if (v.title.isEmpty() || !v.link.startsWith("http") || Video.isGoogleSearch(v.link)) continue;
            String y = Video.youtube(v.link);
            v.thumb = y != null ? "https://i.ytimg.com/vi/" + y + "/hqdefault.jpg" : o.optString("thumbnail");
            v.duration = o.optString("duration"); v.site = Video.site(v.link);
            out.add(v);
        }
        return out;
    }

    /** Pictures from the whole web, about a hundred per page. */
    static List<Photo> photos(String q, int page, boolean safe, String key) throws Exception {
        JSONArray a = get("engine=google_images&safe=" + (safe ? "active" : "off") + "&gl=il&hl=iw&ijn=" + page + "&q=", q, key).optJSONArray("images_results");
        List<Photo> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Photo p = new Photo();
            p.title = o.optString("title"); p.thumb = o.optString("thumbnail"); p.original = o.optString("original");
            if (!p.thumb.startsWith("http")) p.thumb = p.original;
            if (p.thumb.startsWith("http")) out.add(p);
        }
        return out;
    }

    /** All pictures of one product. Costs one search from the monthly quota. */
    static List<String> gallery(Item t, String key) throws Exception {
        List<String> out = new ArrayList<>();
        boolean ebay = "eBay".equals(t.shop);
        JSONObject r = get(ebay ? "engine=ebay_product&ebay_domain=ebay.com&product_id=" : "engine=amazon_product&amazon_domain=amazon.com&asin=", t.id, key)
            .optJSONObject("product_results");
        JSONArray a = r == null ? null : r.optJSONArray(ebay ? "media" : "thumbnails");
        for (int i = 0; a != null && i < a.length(); i++) {
            String u;
            if (ebay) {
                JSONObject m = a.optJSONObject(i);
                JSONArray im = m == null ? null : m.optJSONArray("image");
                JSONObject last = im == null || im.length() == 0 ? null : im.optJSONObject(im.length() - 1);
                u = last == null ? "" : last.optString("link");
            } else u = a.optString(i);
            if (u.startsWith("http")) out.add(u);
        }
        return out;
    }

    private static JSONObject get(String params, String q, String key) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(BuildConfig.ENDPOINT + "/search.json?" + params
            + URLEncoder.encode(q, "UTF-8") + "&api_key=" + URLEncoder.encode(key, "UTF-8")).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(60000);
        try {
            int code = c.getResponseCode();
            if (code == 401 || code == 403) throw new KeyException();
            if (code == 429) throw new QuotaException();
            if (code >= 400) throw new IOException("HTTP " + code);
            return new JSONObject(new String(read(c.getInputStream()), "UTF-8"));
        } finally { c.disconnect(); }
    }

    static byte[] read(InputStream in) throws IOException {
        try (InputStream i = in) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = i.read(b)) > 0; ) o.write(b, 0, n);
            return o.toByteArray();
        }
    }

    private static List<Item> parse(JSONObject j, String shop) {
        List<Item> out = new ArrayList<>();
        JSONArray a = j.optJSONArray("organic_results");
        for (int i = 0; a != null && i < a.length() && out.size() < 24; i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Item t = new Item();
            t.title = o.optString("title"); t.image = o.optString("thumbnail"); t.shop = shop;
            if (t.title.isEmpty() || t.image.isEmpty()) continue;
            t.id = "eBay".equals(shop) ? o.optString("product_id") : o.optString("asin");
            t.price = price(o.opt("price"));
            double r = o.optDouble("rating", 0);
            String cond = o.optString("condition");
            if (cond.startsWith("Brand New") || cond.startsWith("New")) t.note = "חדש";
            else if (cond.startsWith("Pre-Owned") || cond.startsWith("Used")) t.note = "משומש";
            else if (cond.contains("Refurbished")) t.note = "מחודש";
            else if (r > 0) t.note = "דירוג " + r;
            else t.note = "";
            out.add(t);
        }
        return out;
    }

    private static String price(Object p) {
        if (p instanceof String) return (String) p;
        if (!(p instanceof JSONObject)) return "";
        JSONObject o = (JSONObject) p;
        if (o.has("raw")) return o.optString("raw");
        String from = price(o.opt("from")), to = price(o.opt("to"));
        return from.isEmpty() ? to : to.isEmpty() ? from : from + " - " + to;
    }
}
