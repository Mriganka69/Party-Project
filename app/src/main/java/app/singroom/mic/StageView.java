package app.singroom.mic;

import android.app.Activity;
import android.content.res.Configuration;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.LinearLayout;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

// Resize the existing player in place so a rotation or full-screen toggle keeps the song running.
final class StageView {
    private final Activity activity;
    private final Button expand;
    private final LinearLayout mix;
    private final View video, player, mic;
    boolean expanded;

    StageView(Activity activity) {
        this.activity = activity;
        expand = activity.findViewById(R.id.expand);
        mix = activity.findViewById(R.id.mix);
        video = activity.findViewById(R.id.video_panel);
        player = activity.findViewById(R.id.player);
        mic = activity.findViewById(R.id.mic_panel);
        expand.setOnClickListener(v -> expand(!expanded));
    }

    void expand(boolean enabled) {
        expanded = enabled;
        int visibility = enabled ? View.GONE : View.VISIBLE;
        activity.findViewById(R.id.header).setVisibility(visibility);
        activity.findViewById(R.id.song_controls).setVisibility(visibility);
        mic.setVisibility(visibility);
        expand.setText(enabled ? R.string.shrink_video : R.string.expand_video);
        resize();
        bars(enabled);
    }

    void resize() {
        boolean landscape = activity.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        mix.setOrientation(landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (expanded) {
            video.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        } else if (landscape) {
            video.setLayoutParams(new LinearLayout.LayoutParams(0, MATCH_PARENT, 1.5f));
            mic.setLayoutParams(new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        } else {
            video.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
            mic.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        }
        if (expanded || landscape) {
            player.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        } else {
            int height = Math.round(210 * activity.getResources().getDisplayMetrics().density);
            player.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, height));
        }
    }

    @SuppressWarnings("deprecation")
    private void bars(boolean hide) {
        View decor = activity.getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = decor.getWindowInsetsController();
            if (controller == null) return;
            if (hide) {
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            } else {
                controller.show(WindowInsets.Type.systemBars());
            }
        } else {
            decor.setSystemUiVisibility(hide ? View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
        }
    }
}
