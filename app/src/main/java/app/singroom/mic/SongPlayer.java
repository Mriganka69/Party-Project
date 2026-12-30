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
import android.widget.LinearLayout;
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
    private final SongQueue queue;
    private final Button queueButton, next;
    private final StageView stage;
    private boolean resumed;
    private Runnable interruptedTest;
    private AlertDialog queueDialog;
    private WebView browser;
    private String videoId;
    private int pendingIndex = -1;
    private final Runnable cueTimeout = this::cueTimedOut;

    private void cueTimedOut() {
        if (pendingIndex >= 0) {
            resetPending();
            Toast.makeText(activity, R.string.video_error, Toast.LENGTH_LONG).show();
        }
    }

    SongPlayer(Activity activity, Bundle saved) {
        this.activity = activity;
        frame = activity.findViewById(R.id.player);
        panel = activity.findViewById(R.id.video_panel);
        add = activity.findViewById(R.id.add_song);
        stage = new StageView(activity);
        queue = new SongQueue(saved);
        queueButton = activity.findViewById(R.id.queue);
        next = activity.findViewById(R.id.next_song);
        next.setOnClickListener(v -> advance());
        queueButton.setOnClickListener(v -> showQueue());
        refreshQueue();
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
            if (browser != null && saved.getBoolean("expanded")) stage.expand(true);
        }
    }

    private void prompt() {
        EditText field = new EditText(activity);
        field.setId(R.id.video_link);
        field.setSingleLine();
        field.setHint(R.string.link_hint);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        int inset = Math.round(22 * activity.getResources().getDisplayMetrics().density);
        LinearLayout input = new LinearLayout(activity);
        input.setOrientation(LinearLayout.VERTICAL);
        input.setPadding(inset, 0, inset, 0);
        input.addView(field);
        EditText name = new EditText(activity);
        name.setId(R.id.song_label);
        name.setSingleLine();
        name.setHint(R.string.label_hint);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(80)});
        if (videoId != null) input.addView(name);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.video_title)
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(videoId == null ? R.string.load_video : R.string.enqueue, null)
                .create();
        if (videoId != null) dialog.setButton(AlertDialog.BUTTON_NEUTRAL,
                activity.getString(R.string.play_now), (android.content.DialogInterface.OnClickListener) null);
        dialog.show();
        View.OnClickListener submit = v -> {
            String id = YouTubeLink.videoId(field.getText().toString());
            if (id == null) {
                field.setError(activity.getString(R.string.invalid_link));
                return;
            }
            if (videoId != null && v == dialog.getButton(AlertDialog.BUTTON_POSITIVE)) {
                if (queue.size() >= 50) {
                    field.setError(activity.getString(R.string.queue_full));
                    return;
                }
                queue.add(id, name.getText().toString());
                refreshQueue();
                Toast.makeText(activity, activity.getString(R.string.song_added,
                        queue.label(queue.size() - 1)), Toast.LENGTH_SHORT).show();
            } else {
                load(id);
            }
            dialog.dismiss();
        };
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(submit);
        if (videoId != null) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(submit);
    }

    private void refreshQueue() {
        queueButton.setText(activity.getString(R.string.queue_count, queue.size()));
        next.setVisibility(queue.size() == 0 ? View.GONE : View.VISIBLE);
    }

    private void showQueue() {
        AlertDialog.Builder list = new AlertDialog.Builder(activity).setTitle(R.string.queue_title)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.add_song, (dialog, which) -> prompt());
        if (queue.size() == 0) {
            list.setMessage(R.string.empty_queue);
        } else {
            String[] labels = new String[queue.size()];
            for (int i = 0; i < labels.length; i++) {
                labels[i] = activity.getString(R.string.queued_entry, i + 1, queue.label(i));
            }
            list.setItems(labels, (dialog, index) -> editEntry(index));
        }
        queueDialog = list.show();
    }

    private void editEntry(int index) {
        CharSequence[] actions = {activity.getText(R.string.play_now), activity.getText(R.string.move_first),
                activity.getText(R.string.remove_queued)};
        queueDialog = new AlertDialog.Builder(activity).setTitle(queue.label(index))
                .setItems(actions, (dialog, action) -> {
                    if (action == 0) cue(index);
                    else if (action == 1) queue.moveFirst(index);
                    else queue.take(index);
                    refreshQueue();
                    if (action != 0) showQueue();
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void advance() {
        if (queue.size() == 0 || pendingIndex >= 0) return;
        if (queueDialog != null) queueDialog.dismiss();
        cue(0);
    }

    private void cue(int index) {
        String id = queue.videoAt(index);
        if (browser == null) {
            load(id);
            if (browser != null) queue.take(index);
            refreshQueue();
            return;
        }
        pendingIndex = index;
        queueButton.setEnabled(false);
        next.setEnabled(false);
        frame.postDelayed(cueTimeout, 15000);
        // Reuse the active iframe. Only remove the entry once it confirms the requested ID.
        WebView current = browser;
        String request = "window.cueSong && cueSong(" + org.json.JSONObject.quote(id) + ")";
        current.evaluateJavascript(request, result -> {
            if (current == browser && pendingIndex == index && !"true".equals(result)) cueTimedOut();
        });
    }

    private void resetPending() {
        frame.removeCallbacks(cueTimeout);
        pendingIndex = -1;
        queueButton.setEnabled(add.isEnabled());
        next.setEnabled(true);
    }

    void resize() {
        stage.resize();
    }

    boolean exitFullScreen() {
        if (!stage.expanded) return false;
        stage.expand(false);
        return true;
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void load(String id) {
        releaseVideo();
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
                    if (view != browser) return;
                    if (interruptedTest != null && ("song-ended".equals(title) || "song-waiting".equals(title)
                            || "video-unavailable".equals(title))) {
                        interruptedTest.run();
                    }
                    if (pendingIndex >= 0 && ("song-cued:" + queue.videoAt(pendingIndex)).equals(title)) {
                        videoId = queue.take(pendingIndex);
                        resetPending();
                        refreshQueue();
                    } else if ("song-ended".equals(title) && pendingIndex < 0 && resumed && panel.isShown()) {
                        // Never destroy a WebView while dispatching its own callback.
                        frame.post(() -> {
                            if (view == browser && pendingIndex < 0 && resumed && panel.isShown()) advance();
                        });
                    } else if ("video-unavailable".equals(title)) {
                        resetPending();
                        Toast.makeText(activity, R.string.video_error, Toast.LENGTH_LONG).show();
                    }
                }
            });
            videoId = id;
            frame.addView(browser);
            panel.setVisibility(View.VISIBLE);
            frame.setKeepScreenOn(true);
            // Use the Android package identity for the embedded player's Referer.
            browser.loadDataWithBaseURL("https://" + activity.getPackageName() + "/",
                    html, "text/html", "UTF-8", null);
        } catch (IOException | RuntimeException e) {
            unavailable();
        }
    }

    private void unavailable() {
        if (interruptedTest != null) interruptedTest.run();
        close();
        Toast.makeText(activity, R.string.player_error, Toast.LENGTH_LONG).show();
    }

    void save(Bundle out) {
        queue.save(out);
        out.putBoolean("expanded", stage.expanded);
        out.putString("video", videoId);
        out.putInt("songVolume", volume.getProgress());
    }

    boolean playing() {
        return browser != null && pendingIndex < 0 && volume.getProgress() > 0
                && "song-playing".equals(browser.getTitle());
    }

    void beginTest(Runnable onPlaybackInterrupted) {
        interruptedTest = onPlaybackInterrupted;
        if (onPlaybackInterrupted == null) {
            pause();
            panel.setVisibility(View.GONE);
        } else {
            // Keep the actual media stream and Bluetooth mixer running for both passes.
            volume.setEnabled(false);
            activity.findViewById(R.id.close_song).setEnabled(false);
            activity.findViewById(R.id.expand).setEnabled(false);
            next.setEnabled(false);
        }
        add.setEnabled(false);
        queueButton.setEnabled(false);
    }

    void endTest(boolean resumed) {
        boolean pausedForTest = interruptedTest == null;
        interruptedTest = null;
        volume.setEnabled(true);
        activity.findViewById(R.id.close_song).setEnabled(true);
        activity.findViewById(R.id.expand).setEnabled(true);
        next.setEnabled(pendingIndex < 0);
        add.setEnabled(true);
        queueButton.setEnabled(pendingIndex < 0);
        if (browser != null) {
            panel.setVisibility(View.VISIBLE);
            if (resumed && pausedForTest) resume();
        }
    }

    void resume() {
        resumed = true;
        if (browser != null) browser.onResume();
    }

    void pause() {
        resumed = false;
        if (browser == null) return;
        browser.evaluateJavascript("window.pauseSong && pauseSong()", null);
        browser.onPause();
    }

    private void releaseVideo() {
        resetPending();
        if (browser != null) {
            frame.removeView(browser);
            browser.destroy();
            browser = null;
        }
        videoId = null;
    }

    void close() {
        exitFullScreen();
        releaseVideo();
        frame.setKeepScreenOn(false);
        panel.setVisibility(View.GONE);
        add.setText(R.string.add_song);
    }
}
