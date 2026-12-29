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
        button.setOnClickListener(v -> {
            if (session != null) stopMic(null);
            else if (selected == null) openBluetooth();
            else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            } else startMic();
        });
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
    }

    private void showGain(int value) {
        percent.setText(getString(R.string.boost, value, Voice.gain(value)));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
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
        if (outputs.size() < 2) {
            openBluetooth();
            return;
        }
        List<AudioDeviceInfo> choices = new ArrayList<>(outputs);
        String[] names = new String[choices.size()];
        for (int i = 0; i < names.length; i++) names[i] = choices.get(i).getProductName().toString();
        new AlertDialog.Builder(this).setTitle("Choose a speaker").setItems(names, (dialog, which) -> {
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
            if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                    || type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_BROADCAST) {
                outputs.add(device);
                if (previous != null && previous.getId() == device.getId()) selected = device;
            }
        }
        if (selected == null && session != null) stopMic("Speaker disconnected. Tap to retry.");
        if (selected == null && !outputs.isEmpty()) selected = outputs.get(0);
        String label = selected == null ? "Connect a speaker" : selected.getProductName().toString();
        speaker.setText(getString(outputs.size() > 1 ? R.string.choose : R.string.settings, label));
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
        state.setText(R.string.starting);
        detail.setText(R.string.checking);
        speaker.setEnabled(false);
        button.setActive(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        class Callbacks implements Monitor.Listener {
            Monitor owner;
            @Override public void onLive() {
                runOnUiThread(() -> {
                    if (session != owner) return;
                    state.setText(R.string.live);
                    detail.setText(R.string.stop);
                    animateMeter(owner);
                });
            }

            @Override public void onFailure(String message) {
                runOnUiThread(() -> {
                    if (session == owner) stopMic(message);
                });
            }

        }
        Callbacks callbacks = new Callbacks();
        session = new Monitor(audio, selected, volume.getProgress(), callbacks);
        callbacks.owner = session;
        session.start();
    }

    private void animateMeter(Monitor owner) {
        if (session != owner) return;
        button.update(session.level);
        button.postDelayed(() -> animateMeter(owner), 40);
    }

    private void stopMic(String message) {
        if (session != null) session.stop();
        session = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        speaker.setEnabled(true);
        button.setActive(false);
        showIdle();
        if (message != null) detail.setText(message);
    }
}
