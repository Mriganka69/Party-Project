package app.singroom.mic;

import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Process;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class Monitor {
    interface Listener {
        void onLive();
        void onMeasured(DelayTest.Reading original, DelayTest.Reading compact);
        void onFailure(String message);
    }

    // Serialize teardown and restart so two sessions never share the mic.
    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AudioManager manager;
    private final AudioDeviceInfo speaker;
    private final Listener listener;
    private final DelayTest.Reading calibration;
    private volatile boolean stopped;
    volatile int volume;
    volatile float level;

    Monitor(AudioManager manager, AudioDeviceInfo speaker, int volume, DelayTest.Reading calibration, Listener listener) {
        this.manager = manager;
        this.speaker = speaker;
        this.volume = volume;
        this.listener = listener;
        this.calibration = calibration;
    }

    void start(boolean testing) {
        worker.execute(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
            for (int rate : new int[]{48000, 44100, 32000, 16000}) {
                if (stopped) return;
                try {
                    if (testing) {
                        DelayTest.Reading original = stream(rate, true, false);
                        if (stopped) return;
                        DelayTest.Reading compact = stream(rate, true, true);
                        if (!stopped) listener.onMeasured(original, compact);
                    } else {
                        stream(rate, false, calibration != null && calibration.fast);
                    }
                    return;
                } catch (IllegalArgumentException | IllegalStateException e) {
                    // Some devices accept only a subset of the standard PCM rates.
                } catch (SecurityException e) {
                    listener.onFailure("Allow microphone access in app settings.");
                    return;
                } catch (RuntimeException e) {
                    break;
                }
            }
            if (!stopped) listener.onFailure("Audio unavailable. Close other mic apps and retry.");
        });
    }

    void stop() {
        stopped = true;
    }

    private static AudioFormat format(int rate, int channels) {
        return new AudioFormat.Builder().setSampleRate(rate).setChannelMask(channels)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build();
    }

    private DelayTest.Reading stream(int rate, boolean testing, boolean fast) throws SecurityException {
        DelayTest probe = testing ? new DelayTest(rate) : null;
        EchoGuard guard = calibration == null || testing ? null : new EchoGuard(rate, calibration);
        int in = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT);
        int out = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT);
        if (in <= 0 || out <= 0) throw new IllegalArgumentException();

        short[] samples = new short[rate / 200];
        AudioRecord mic = new AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                .setAudioFormat(format(rate, AudioFormat.CHANNEL_IN_MONO))
                .setBufferSizeInBytes(Math.max(in, samples.length * 4)).build();
        AudioTrack output = null;
        try {
            for (AudioDeviceInfo device : manager.getDevices(AudioManager.GET_DEVICES_INPUTS)) {
                if (device.getType() == AudioDeviceInfo.TYPE_BUILTIN_MIC) {
                    mic.setPreferredDevice(device);
                    break;
                }
            }
            AudioTrack.Builder builder = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(format(rate, AudioFormat.CHANNEL_OUT_MONO))
                    .setBufferSizeInBytes(Math.max(out, samples.length * 4));
            if (Build.VERSION.SDK_INT >= 26) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY);
            }
            output = builder.build();
            output.setPreferredDevice(speaker);
            // Android may clamp the requested queue to the route's hardware minimum.
            int originalSize = output.getBufferSizeInFrames();
            // Leave space for three 20 ms mixer bursts on Bluetooth routes.
            // The 10 and 20 ms queues repeatedly starved during device tests.
            if (fast) output.setBufferSizeInFrames(Math.min(originalSize, rate * 60 / 1000));
            if (testing) {
                android.util.Log.i("SingroomTest", "Queue frames=" + output.getBufferSizeInFrames()
                        + " default=" + originalSize + " rate=" + rate);
            }
            output.play();
            mic.startRecording();
            if (mic.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                throw new IllegalStateException();
            }

            // Clock the output with silence until Android reports both active routes.
            int frames = 0;
            boolean live = false;
            int underruns = 0;
            while (!stopped) {
                int count = mic.read(samples, 0, samples.length);
                if (count <= 0) throw new IllegalStateException();
                if (frames < rate / 10) {
                    java.util.Arrays.fill(samples, (short) 0);
                } else {
                    AudioDeviceInfo source = mic.getRoutedDevice();
                    AudioDeviceInfo sink = output.getRoutedDevice();
                    if (sink == null || sink.getId() != speaker.getId()) {
                        listener.onFailure("Choose this speaker as your media output and retry.");
                        return null;
                    }
                    if (source == null || source.getType() != AudioDeviceInfo.TYPE_BUILTIN_MIC) {
                        listener.onFailure("Phone mic unavailable. Disconnect other microphones.");
                        return null;
                    }
                    if (!live) {
                        live = true;
                        underruns = output.getUnderrunCount();
                        if (!testing) listener.onLive();
                    }
                    if (fast && frames < rate / 2) underruns = output.getUnderrunCount();
                    if (fast && frames >= rate / 2 && output.getUnderrunCount() > underruns + 1) {
                        if (testing) {
                            android.util.Log.i("SingroomTest", "Short buffer skipped due to underruns");
                            return null;
                        }
                        output.setBufferSizeInFrames(originalSize);
                        if (calibration != null) {
                            listener.onFailure("Short buffer was unstable. Run the delay test again.");
                            return null;
                        }
                        fast = false;
                    }
                    if (testing) {
                        if (probe.exchange(samples, count)) break;
                    } else {
                        level = guard == null ? Voice.process(samples, count, volume)
                                : guard.process(samples, count, volume);
                    }
                }
                frames += count;
                int sent = 0;
                while (sent < count && !stopped) {
                    int written = output.write(samples, sent, count - sent);
                    if (written <= 0) throw new IllegalStateException();
                    sent += written;
                }
            }
        } finally {
            mic.release();
            if (output != null) {
                output.pause();
                output.flush();
                output.release();
            }
        }
        if (stopped || probe == null) return null;
        DelayTest.Reading result = probe.measure(fast);
        android.util.Log.i("SingroomTest", (fast ? "Short" : "Original") + " " + rate + " Hz: "
                + probe.diagnostics + (result == null ? "unclear" : result.millis + " ms"));
        return result;
    }
}
