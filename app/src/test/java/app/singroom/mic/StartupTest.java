package app.singroom.mic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.widget.SeekBar;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class StartupTest {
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
            assertEquals(activity.getString(R.string.percent, 38), percent.getText().toString());
        }
    }
}
