package il.shopsearch.app;

import android.net.Uri;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Video {
    private static final Pattern YT = Pattern.compile("(?:youtube\\.com/(?:watch\\?(?:.*&)?v=|shorts/|embed/|live/)|youtu\\.be/)([\\w-]{11})"),
        VIMEO = Pattern.compile("vimeo\\.com/(\\d+)"),
        DAILY = Pattern.compile("dailymotion\\.com/video/(\\w+)"), TIKTOK = Pattern.compile("tiktok\\.com/.*/video/(\\d+)");
    String title, link, thumb, duration, site;

    static String youtube(String link) { Matcher m = YT.matcher(link); return m.find() ? m.group(1) : null; }

    /** Address of a bare player without the site around it, or null when the site has none. */
    static String player(String link) {
        String y = youtube(link);
        if (y != null) return "https://www.youtube.com/embed/" + y + "?autoplay=1&playsinline=1&rel=0&hl=iw";
        Matcher m = VIMEO.matcher(link);
        if (m.find()) return "https://player.vimeo.com/video/" + m.group(1) + "?autoplay=1";
        m = DAILY.matcher(link);
        if (m.find()) return "https://geo.dailymotion.com/player.html?video=" + m.group(1);
        m = TIKTOK.matcher(link);
        if (m.find()) return "https://www.tiktok.com/player/v1/" + m.group(1) + "?autoplay=1";
        if (link.matches("https?://(www\\.|m\\.)?facebook\\.com/.*")) return "https://www.facebook.com/plugins/video.php?autoplay=1&href=" + Uri.encode(link);
        return null;
    }

    /** Google sometimes wraps the video's address in one of its own. */
    static String target(String link) {
        if (!link.startsWith("http")) return link;
        Uri u = Uri.parse(link);
        if (!google(u) || !"/url".equals(u.getPath())) return link;
        String t = u.getQueryParameter("url");
        if (t == null) t = u.getQueryParameter("q");
        return t != null && t.startsWith("http") ? t : link;
    }

    /** A search page is not a video, so it does not belong in the list. */
    static boolean isGoogleSearch(String link) {
        Uri u = Uri.parse(link);
        return google(u) && ("/search".equals(u.getPath()) || "/url".equals(u.getPath()));
    }

    private static boolean google(Uri u) { return u.getHost() != null && u.getHost().matches("(www\\.)?google\\.(com|co\\.il)"); }

    static String site(String link) {
        String h = Uri.parse(link).getHost();
        if (h == null) return "";
        h = h.replaceFirst("^(www|m)\\.", "");
        switch (h) {
            case "youtube.com": case "youtu.be": return "יוטיוב";
            case "vimeo.com": return "וימאו";
            case "dailymotion.com": return "דיילימושן";
            default: return h;
        }
    }
}
