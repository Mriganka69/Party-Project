package app.singroom.mic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class YouTubeLinkTest {
    @Test public void acceptsWatchShareAndMobileLinks() {
        for (String link : new String[]{"https://youtu.be/123456_-abc?si=test",
                "https://www.youtube.com/watch?list=sample&v=123456_-abc&t=30",
                "music.youtube.com/watch?v=123456_-abc", "m.youtube.com/shorts/123456_-abc",
                "youtube.com/live/123456_-abc", "youtube.com/embed/123456_-abc"}) {
            assertEquals("123456_-abc", YouTubeLink.videoId(link));
        }
    }

    @Test public void rejectsUnrelatedHostsAndMalformedIds() {
        for (String link : new String[]{"", "https://notyoutube.com/watch?v=123456_-abc",
                "https://youtube.com@other.example/watch?v=123456_-abc", "https://youtu.be/",
                "youtube.com/watch?v=123456_-abc'", "youtube.com/playlist?list=123456_-abc",
                "https://youtu.be/short", "file://youtube.com/embed/123456_-abc"}) {
            assertNull(YouTubeLink.videoId(link));
        }
    }
}
