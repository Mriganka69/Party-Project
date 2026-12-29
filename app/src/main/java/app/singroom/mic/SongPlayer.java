package app.singroom.mic;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.util.Scanner;

final class SongPlayer {
    private final Activity activity;
    private final FrameLayout frame;
    private final View panel;
    private final Button add;
    private final SeekBar volume;
    private WebView browser;
    private String videoId;

    SongPlayer(Activity activity, Bundle saved) {
        this.activity = activity;
        frame = activity.findViewById(R.id.player);
        panel = activity.findViewById(R.id.video_panel);
        add = activity.findViewById(R.id.add_song);
        volume = activity.findViewById(R.id.song_volume);
        TextView percent = activity.findViewById(R.id.song_percent);
        add.setOnClickListener(v -> prompt());
        activity.findViewById(R.id.close_song).setOnClickListener(v -> close());
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                percent.setText(activity.getString(R.string.percent, value));
                if (browser != null) browser.evaluateJavascript("window.changeVolume && changeVolume(" + value + ")", null);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        percent.setText(activity.getString(R.string.percent, volume.getProgress()));
        if (saved != null && saved.getString("video") != null) {
            volume.setProgress(saved.getInt("songVolume", 35));
            load(saved.getString("video"));
        }
    }

    private void prompt() {
        EditText field = new EditText(activity);
        field.setId(R.id.video_link);
        field.setSingleLine();
        field.setHint(R.string.link_hint);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        int inset = Math.round(22 * activity.getResources().getDisplayMetrics().density);
        FrameLayout input = new FrameLayout(activity);
        input.setPadding(inset, 0, inset, 0);
        input.addView(field, FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.video_title)
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.load_video, null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String id = YouTubeLink.videoId(field.getText().toString());
            if (id == null) {
                field.setError(activity.getString(R.string.invalid_link));
                return;
            }
            dialog.dismiss();
            load(id);
        });
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void load(String id) {
        close();
        try (InputStream page = activity.getAssets().open("player.html");
             Scanner scanner = new Scanner(page, "UTF-8")) {
            String html = scanner.useDelimiter("\\A").next().replace("VIDEO_ID", id)
                    .replace("INITIAL_VOLUME", Integer.toString(volume.getProgress()));
            browser = new WebView(activity);
            browser.getSettings().setJavaScriptEnabled(true);
            browser.getSettings().setDomStorageEnabled(true);
            browser.getSettings().setAllowFileAccess(false);
            browser.getSettings().setAllowContentAccess(false);
            browser.setWebViewClient(new WebViewClient() {
                @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    return request.isForMainFrame();
                }

                @Override public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail reason) {
                    if (view == browser) unavailable();
                    return true;
                }
            });
            browser.setWebChromeClient(new WebChromeClient() {
                @Override public void onReceivedTitle(WebView view, String title) {
                    if (view == browser && "video-unavailable".equals(title)) {
                        Toast.makeText(activity, R.string.video_error, Toast.LENGTH_LONG).show();
                    }
                }
            });
            videoId = id;
            frame.addView(browser);
            panel.setVisibility(View.VISIBLE);
            add.setText(R.string.change_song);
            // Use the Android package identity for the embedded player's Referer.
            browser.loadDataWithBaseURL("https://" + activity.getPackageName() + "/",
                    html, "text/html", "UTF-8", null);
        } catch (IOException | RuntimeException e) {
            unavailable();
        }
    }

    private void unavailable() {
        close();
        Toast.makeText(activity, R.string.player_error, Toast.LENGTH_LONG).show();
    }

    void save(Bundle out) {
        out.putString("video", videoId);
        out.putInt("songVolume", volume.getProgress());
    }

    void beginTest() {
        pause();
        panel.setVisibility(View.GONE);
        add.setEnabled(false);
    }

    void endTest(boolean resumed) {
        add.setEnabled(true);
        if (browser != null) {
            panel.setVisibility(View.VISIBLE);
            if (resumed) resume();
        }
    }

    void resume() {
        if (browser != null) browser.onResume();
    }

    void pause() {
        if (browser == null) return;
        browser.evaluateJavascript("window.pauseSong && pauseSong()", null);
        browser.onPause();
    }

    void close() {
        if (browser != null) {
            frame.removeView(browser);
            browser.destroy();
            browser = null;
        }
        videoId = null;
        panel.setVisibility(View.GONE);
        add.setText(R.string.add_song);
    }
}
