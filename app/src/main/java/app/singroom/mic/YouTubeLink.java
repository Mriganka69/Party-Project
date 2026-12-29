package app.singroom.mic;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

final class YouTubeLink {
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{11}");

    // Only pass an ID to the player. Never load a pasted URL into the WebView.
    static String videoId(String input) {
        String link = input.trim();
        if (!link.contains("://")) link = "https://" + link;
        try {
            URI uri = URI.create(link);
            if (uri.getHost() == null || uri.getUserInfo() != null ||
                    !("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))) {
                return null;
            }
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            String path = uri.getPath();
            if (host.equals("youtu.be")) return path.isEmpty() ? null : valid(path.substring(1));
            if (!host.equals("youtube.com") && !host.endsWith(".youtube.com")) return null;
            if (path.equals("/watch") && uri.getRawQuery() != null) {
                for (String part : uri.getRawQuery().split("&")) {
                    if (part.startsWith("v=")) return valid(part.substring(2));
                }
            }
            for (String prefix : new String[]{"/shorts/", "/embed/", "/live/"}) {
                if (path.startsWith(prefix)) return valid(path.substring(prefix.length()));
            }
        } catch (IllegalArgumentException ignored) {
            // A malformed paste is handled by the same inline hint as an unsupported link.
        }
        return null;
    }

    private static String valid(String value) {
        return ID.matcher(value).matches() ? value : null;
    }
}
