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
