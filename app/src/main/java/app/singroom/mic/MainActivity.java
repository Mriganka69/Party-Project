package app.singroom.mic;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public final class MainActivity extends Activity {
    private final List<AudioDeviceInfo> outputs = new ArrayList<>();
    private AudioManager audio;
    private AudioDeviceInfo selected;
    private Monitor session;
    private MicButton button;
    private TextView state, detail, speaker, percent;
    private SeekBar volume;
    private SongPlayer song;
    private boolean awaitingPermission;
    private boolean testing;
    private DelayTest.Reading calibration;
    private TextView measurement;
    private boolean testRequested;
    private boolean testWithSong;
    private boolean resumed;

    private final AudioDeviceCallback devices = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) {
            refresh();
        }

        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) {
            refresh();
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);
        song = new SongPlayer(this, savedInstanceState);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        audio = getSystemService(AudioManager.class);
        View screen = findViewById(R.id.screen);
        screen.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        button = findViewById(R.id.mic);
        state = findViewById(R.id.state);
        detail = findViewById(R.id.detail);
        speaker = findViewById(R.id.speaker);
        volume = findViewById(R.id.volume);
        percent = findViewById(R.id.percent);
        findViewById(R.id.bluetooth).setOnClickListener(v -> openBluetooth());
        speaker.setOnClickListener(v -> chooseOutput());
        measurement = findViewById(R.id.measurement);
        findViewById(R.id.test_delay).setOnClickListener(v -> confirmTest());
        button.setOnClickListener(v -> toggleMic());
        findViewById(R.id.quick_mic).setOnClickListener(v -> toggleMic());
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean user) {
                showGain(value);
                if (session != null) session.volume = value;
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        volume.setProgress(25);
        showGain(volume.getProgress());
        if (savedInstanceState != null && savedInstanceState.containsKey("echoDevice")) {
            refresh();
            for (AudioDeviceInfo output : outputs) {
                if (output.getId() != savedInstanceState.getInt("echoDevice")) continue;
                selected = output;
                calibration = new DelayTest.Reading(savedInstanceState.getInt("delay"),
                        savedInstanceState.getFloat("spill"), savedInstanceState.getInt("queueMs"));
                volume.setMax(calibration.gainLimit());
                measurement.setText(savedInstanceState.getString("measurementText"));
                break;
            }
        }
    }

    private void toggleMic() {
        if (session != null) stopMic(null);
        else if (selected == null) openBluetooth();
        else requestAudio(false, false);
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        song.resize();
    }

    @Override public void onBackPressed() {
        if (!song.exitFullScreen()) super.onBackPressed();
    }

    private void confirmTest() {
        if (session != null) {
            detail.setText(testing ? R.string.quiet : R.string.test_busy);
        } else if (selected == null) {
            openBluetooth();
        } else {
            AlertDialog.Builder prompt = new AlertDialog.Builder(this).setTitle(R.string.test_delay)
                    .setNegativeButton(android.R.string.cancel, null);
            if (song.playing()) {
                prompt.setMessage(R.string.song_test_intro)
                        .setPositiveButton(R.string.with_song, (dialog, which) -> requestAudio(true, true))
                        .setNeutralButton(R.string.quiet_test, (dialog, which) -> requestAudio(true, false));
            } else {
                prompt.setMessage(R.string.test_intro)
                        .setPositiveButton(R.string.begin_test, (dialog, which) -> requestAudio(true, false));
            }
            prompt.show();
        }
    }

    private void requestAudio(boolean test, boolean withSong) {
        if (selected == null) {
            openBluetooth();
            return;
        }
        testRequested = test;
        testWithSong = withSong;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        } else startMic();
    }

    private void clearCalibration() {
        calibration = null;
        volume.setMax(100);
        measurement.setText(R.string.test_hint);
    }

    private String timing(DelayTest.Reading reading) {
        return reading == null ? getString(R.string.uncertain) : getString(R.string.millis, reading.millis);
    }

    private void showGain(int value) {
        percent.setText(getString(R.string.boost, value, Voice.gain(value)));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        if (calibration != null && selected != null) {
            out.putInt("echoDevice", selected.getId());
            out.putInt("delay", calibration.millis);
            out.putFloat("spill", calibration.leakage);
            out.putInt("queueMs", calibration.queueMs);
            out.putString("measurementText", measurement.getText().toString());
        }
        song.save(out);
        super.onSaveInstanceState(out);
    }

    @Override protected void onDestroy() {
        song.close();
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        song.resume();
        refresh();
        audio.registerAudioDeviceCallback(devices, null);
        if (awaitingPermission) startMic();
    }

    @Override protected void onPause() {
        resumed = false;
        song.pause();
        audio.unregisterAudioDeviceCallback(devices);
        stopMic(null);
        super.onPause();
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            awaitingPermission = true;
            if (resumed) startMic();
        } else {
            new AlertDialog.Builder(this).setTitle("Microphone access")
                    .setMessage("Allow microphone access to hear your voice through the speaker.")
                    .setPositiveButton("App settings", (dialog, which) -> startActivity(new Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))))
                    .setNegativeButton("Cancel", null).show();
        }
    }

    private void openBluetooth() {
        Intent settings = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
        try {
            startActivity(settings);
        } catch (android.content.ActivityNotFoundException e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void chooseOutput() {
        if (outputs.size() == 1 && Monitor.isWired(outputs.get(0).getType())) return;
        if (outputs.size() < 2) {
            openBluetooth();
            return;
        }
        List<AudioDeviceInfo> choices = new ArrayList<>(outputs);
        String[] names = new String[choices.size()];
        for (int i = 0; i < names.length; i++) names[i] = choices.get(i).getProductName().toString();
        new AlertDialog.Builder(this).setTitle("Choose a speaker").setItems(names, (dialog, which) -> {
            clearCalibration();
            selected = choices.get(which);
            refresh();
        }).show();
    }

    private void refresh() {
        outputs.clear();
        AudioDeviceInfo previous = selected;
        selected = null;
        for (AudioDeviceInfo device : audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int type = device.getType();
            if (Monitor.isWired(type) || type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                    || type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_BROADCAST) {
                outputs.add(device);
                if (previous != null && previous.getId() == device.getId()) selected = device;
            }
        }
        if (selected == null && previous != null) clearCalibration();
        if (selected == null && session != null) stopMic("Speaker disconnected. Tap to retry.");
        if (selected == null && !outputs.isEmpty()) {
            selected = outputs.get(0);
            for (AudioDeviceInfo device : outputs) {
                if (Monitor.isWired(device.getType())) {
                    selected = device;
                    break;
                }
            }
        }
        String label = selected == null ? "Connect a speaker" : selected.getProductName().toString();
        boolean cable = selected != null && Monitor.isWired(selected.getType());
        if (cable) label = getString(R.string.wired, label);
        speaker.setText(outputs.size() > 1 ? getString(R.string.choose, label)
                : cable ? label : getString(R.string.settings, label));
        if (session == null) showIdle();
    }

    private void showIdle() {
        state.setText(R.string.idle);
        detail.setText(selected == null ? R.string.connect : R.string.ready);
        button.setContentDescription(selected == null ? "Connect Bluetooth speaker" : "Start microphone");
    }

    private void startMic() {
        awaitingPermission = false;
        if (selected == null || session != null || !resumed) return;
        if (audio.isMicrophoneMute()) {
            detail.setText(R.string.muted);
            return;
        }
        if (testRequested && testWithSong && !song.playing()) {
            detail.setText(R.string.song_interrupted);
            return;
        }
        testing = testRequested;
        if (testing) {
            volume.setProgress(25);
            song.beginTest(testWithSong ? () -> stopMic(getString(R.string.song_interrupted)) : null);
            volume.setEnabled(false);
        }
        state.setText(testing ? R.string.measuring : R.string.starting);
        detail.setText(testing ? R.string.quiet : R.string.checking);
        speaker.setEnabled(false);
        ((TextView) findViewById(R.id.quick_mic)).setText(R.string.mute_voice);
        button.setActive(true);
        if (testing) button.setContentDescription(getString(R.string.quiet));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        class Callbacks implements Monitor.Listener {
            Monitor owner;
            @Override public void onLive() {
                runOnUiThread(() -> {
                    if (session != owner) return;
                    state.setText(R.string.live);
                    detail.setText(calibration == null ? R.string.fast_live : R.string.guard_live);
                    animateMeter(owner);
                });
            }

            @Override public void onBufferExpanded() {
                runOnUiThread(() -> {
                    if (session != owner) return;
                    clearCalibration();
                    detail.setText(R.string.expanded_queue);
                });
            }

            @Override public void onMeasured(DelayTest.Reading original, DelayTest.Reading compact, DelayTest.Reading tight) {
                runOnUiThread(() -> {
                    if (session != owner) return;
                    stopMic(null);
                    if (testWithSong && !song.playing()) {
                        detail.setText(R.string.song_interrupted);
                        return;
                    }
                    DelayTest.Reading best = DelayTest.choose(original, compact, tight);
                    String summary;
                    if (best == null) {
                        summary = getString(testWithSong ? R.string.song_unclear : R.string.unclear);
                        if (calibration == null) measurement.setText(summary);
                    } else {
                        calibration = best;
                        volume.setMax(calibration.gainLimit());
                        volume.setProgress(Math.min(25, volume.getMax()));
                        String result;
                        if (original == null || compact == null) {
                            result = getString(R.string.only_one, calibration.millis);
                        } else if (best == original) {
                            result = getString(R.string.unchanged);
                        } else {
                            result = getString(R.string.reduction, original.millis - best.millis);
                        }
                        String mode = getString(testWithSong ? R.string.with_song : R.string.quiet_test);
                        String buffers = getString(R.string.buffers, timing(original), timing(compact));
                        if (tight != null) buffers += getString(R.string.tight_result, timing(tight));
                        summary = getString(R.string.results, mode, best.millis, buffers, result, volume.getMax());
                        if (calibration.millis >= 100 && !Monitor.isWired(selected.getType())) {
                            summary += "\n\n" + getString(R.string.timing_tip);
                        }
                        measurement.setText(summary);
                    }
                    new AlertDialog.Builder(MainActivity.this).setTitle(R.string.test_delay)
                            .setMessage(summary).setPositiveButton(android.R.string.ok, null).show();
                });
            }

            @Override public void onFailure(String message) {
                runOnUiThread(() -> {
                    if (session == owner) stopMic(message);
                });
            }

        }
        Callbacks callbacks = new Callbacks();
        session = new Monitor(audio, selected, volume.getProgress(), calibration, callbacks);
        callbacks.owner = session;
        session.start(testing);
    }

    private void animateMeter(Monitor owner) {
        if (session != owner) return;
        button.update(session.level);
        button.postDelayed(() -> animateMeter(owner), 40);
    }

    private void stopMic(String message) {
        if (session != null) session.stop();
        session = null;
        if (testing) {
            testing = false;
            volume.setEnabled(true);
            song.endTest(resumed);
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        speaker.setEnabled(true);
        ((TextView) findViewById(R.id.quick_mic)).setText(R.string.start_voice);
        button.setActive(false);
        showIdle();
        if (message != null) {
            detail.setText(message);
            song.exitFullScreen();
        }
    }
}
