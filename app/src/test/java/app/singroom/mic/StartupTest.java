package app.singroom.mic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.AlertDialog;
import android.view.View;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class StartupTest {
    @Test public void loadsAndRemovesVideoWithoutChangingMicGain() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)) {
            controller.setup();
            MainActivity activity = controller.get();
            SeekBar mic = activity.findViewById(R.id.volume);
            mic.setProgress(60);
            activity.findViewById(R.id.add_song).performClick();
            AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
            EditText input = dialog.findViewById(R.id.video_link);
            input.setText("https://example.com/invalid");
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertTrue(dialog.isShowing());
            input.setText("https://youtu.be/123456_-abc");
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertEquals(View.VISIBLE, activity.findViewById(R.id.video_panel).getVisibility());
            SeekBar song = activity.findViewById(R.id.song_volume);
            song.setProgress(12);
            assertEquals(60, mic.getProgress());
            activity.findViewById(R.id.close_song).performClick();
            assertEquals(View.GONE, activity.findViewById(R.id.video_panel).getVisibility());
        }
    }

    private void addSong(MainActivity activity, String id, String singer) {
        activity.findViewById(R.id.add_song).performClick();
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        EditText link = dialog.findViewById(R.id.video_link);
        link.setText("https://youtu.be/" + id);
        if (singer != null) {
            EditText name = dialog.findViewById(R.id.song_label);
            name.setText(singer);
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        assertTrue(!dialog.isShowing());
    }

    @Test public void keepsPlayerDuringQueueingAndFullScreenAndAdvancesOnNext() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)) {
            controller.setup();
            MainActivity activity = controller.get();
            addSong(activity, "123456_-abc", null);
            android.widget.FrameLayout frame = activity.findViewById(R.id.player);
            View original = frame.getChildAt(0);
            assertTrue(original instanceof android.webkit.WebView);
            addSong(activity, "123456_-xyz", "Sam");
            TextView queue = activity.findViewById(R.id.queue);
            assertEquals(activity.getString(R.string.queue_count, 1), queue.getText().toString());
            activity.findViewById(R.id.expand).performClick();
            assertEquals(View.GONE, activity.findViewById(R.id.mic_panel).getVisibility());
            assertEquals(View.VISIBLE, activity.findViewById(R.id.quick_mic).getVisibility());
            assertTrue(original == frame.getChildAt(0));
            activity.findViewById(R.id.next_song).performClick();
            assertEquals(1, frame.getChildCount());
            assertTrue(original == frame.getChildAt(0));
            android.webkit.WebView view = (android.webkit.WebView) original;
            android.webkit.WebChromeClient client = view.getWebChromeClient();
            client.onReceivedTitle(view, "song-cued:123456_-abc");
            assertEquals(activity.getString(R.string.queue_count, 1), queue.getText().toString());
            client.onReceivedTitle(view, "song-cued:123456_-xyz");
            assertEquals(activity.getString(R.string.queue_count, 0), queue.getText().toString());
            activity.onBackPressed();
            assertEquals(View.VISIBLE, activity.findViewById(R.id.mic_panel).getVisibility());
        }
    }

    @Test public void onlyTheActivePlayerCanAdvanceTheQueueWhenItsSongEnds() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)) {
            controller.setup();
            MainActivity activity = controller.get();
            addSong(activity, "123456_-abc", null);
            addSong(activity, "123456_-xyz", "Sam");
            addSong(activity, "123456_-def", "Kai");
            android.widget.FrameLayout player = activity.findViewById(R.id.player);
            android.webkit.WebView first = (android.webkit.WebView) player.getChildAt(0);
            android.webkit.WebChromeClient chrome = first.getWebChromeClient();
            chrome.onReceivedTitle(first, "song-ended");
            chrome.onReceivedTitle(first, "song-ended");
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            TextView queue = activity.findViewById(R.id.queue);
            assertEquals(activity.getString(R.string.queue_count, 2), queue.getText().toString());
            assertTrue(first == player.getChildAt(0));
            chrome.onReceivedTitle(first, "song-cued:123456_-xyz");
            chrome.onReceivedTitle(first, "song-cued:123456_-xyz");
            assertEquals(activity.getString(R.string.queue_count, 1), queue.getText().toString());
            activity.findViewById(R.id.queue).performClick();
            AlertDialog list = ShadowAlertDialog.getLatestAlertDialog();
            assertEquals(activity.getString(R.string.queued_entry, 1, "Kai"),
                    list.getListView().getAdapter().getItem(0).toString());
            list.dismiss();
        }
    }

    @Test public void unavailableVideoStaysInQueueForRetry() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)) {
            controller.setup();
            MainActivity activity = controller.get();
            addSong(activity, "123456_-abc", null);
            addSong(activity, "123456_-xyz", "Sam");
            android.widget.FrameLayout frame = activity.findViewById(R.id.player);
            android.webkit.WebView view = (android.webkit.WebView) frame.getChildAt(0);
            activity.findViewById(R.id.next_song).performClick();
            view.getWebChromeClient().onReceivedTitle(view, "video-unavailable");
            TextView queue = activity.findViewById(R.id.queue);
            assertTrue(queue.isEnabled());
            assertTrue(activity.findViewById(R.id.next_song).isEnabled());
            assertEquals(activity.getString(R.string.queue_count, 1), queue.getText().toString());
        }
    }

    @Test public void queueKeepsOrderAndLabelsAcrossRecreation() {
        SongQueue queue = new SongQueue(null);
        queue.add("123456_-abc", "  First singer  ");
        queue.add("123456_-def", "");
        queue.add("123456_-xyz", "Last singer");
        queue.moveFirst(2);
        android.os.Bundle saved = new android.os.Bundle();
        queue.save(saved);
        SongQueue restored = new SongQueue(saved);
        assertEquals("Last singer", restored.label(0));
        assertEquals("First singer", restored.label(1));
        assertEquals("123456_-def", restored.label(2));
        assertEquals("123456_-abc", restored.take(1));
        assertEquals("123456_-xyz", restored.take(0));
        assertEquals("123456_-def", restored.take(0));
        assertEquals(0, restored.size());
        assertEquals(3, queue.size());
    }

    @Test public void launchesWithMicOffAndRestoresControlsAfterRecreation() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class)) {
            controller.setup();
            MainActivity activity = controller.get();
            assertTrue(activity.findViewById(R.id.mic) instanceof MicButton);
            TextView state = activity.findViewById(R.id.state);
            assertEquals(activity.getString(R.string.idle), state.getText().toString());
            SeekBar volume = activity.findViewById(R.id.volume);
            volume.setProgress(38);
            controller.recreate();
            TextView percent = controller.get().findViewById(R.id.percent);
            assertEquals(activity.getString(R.string.boost, 38, Voice.gain(38)), percent.getText().toString());
        }
    }
}
