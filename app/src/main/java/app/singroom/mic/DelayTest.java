package app.singroom.mic;

import java.util.Arrays;

// The probe replaces the live signal, so no microphone audio is replayed during a test.
final class DelayTest {
    static final class Reading {
        final int millis;
        final float leakage;
        final boolean fast;

        Reading(int millis, float leakage, boolean fast) {
            this.millis = millis;
            this.leakage = leakage;
            this.fast = fast;
        }

        // Leave headroom for changes in room reflections and Bluetooth volume.
        int gainLimit() {
            int percent = 100;
            while (percent > 1 && Voice.gain(percent) * leakage > 0.60f) percent--;
            return percent;
        }
    }

    static Reading choose(Reading original, Reading compact) {
        if (original == null) return compact;
        if (compact == null || original.millis - compact.millis < 3) return original;
        return compact;
    }

    final int rate;
    final short[] capture;
    final short[] pulse;
    final int first;
    private int cursor;

    DelayTest(int rate) {
        this.rate = rate;
        first = rate / 2;
        capture = new short[first + 3 * rate];
        pulse = new short[rate / 20];
        // A 50 ms sweep with soft ends. Broadband sound has a distinct correlation peak.
        for (int i = 0; i < pulse.length; i++) {
            double t = (double) i / rate;
            double window = Math.sin(Math.PI * i / pulse.length);
            pulse[i] = (short) (6500 * window * window * Math.sin(2 * Math.PI * (600 * t + 28000 * t * t)));
        }
    }

    boolean exchange(short[] block, int count) {
        int length = Math.min(count, capture.length - cursor);
        System.arraycopy(block, 0, capture, cursor, length);
        Arrays.fill(block, (short) 0);
        for (int i = 0; i < length; i++) {
            if (cursor + i < first) continue;
            int index = (cursor + i - first) % rate;
            if (index < pulse.length) block[i] = pulse[index];
        }
        cursor += length;
        return cursor == capture.length;
    }

    // Run after releasing the audio streams. Compare each pulse to up to 850 ms
    // of subsequent mic input, at about 12 kHz to bound the cost on older phones.
    Reading measure(boolean fast) {
        int step = Math.max(1, rate / 12000);
        int[] delays = new int[3];
        float[] returns = new float[3];
        int found = 0;
        double energy = 0;
        for (int i = 0; i < pulse.length; i += step) energy += (double) pulse[i] * pulse[i];
        for (int n = 0; n < 3; n++) {
            int start = first + n * rate;
            double best = 0;
            int delay = 0;
            for (int lag = rate / 100; lag < rate * 85 / 100; lag += step) {
                double dot = 0;
                for (int i = 0; i < pulse.length; i += step) {
                    dot += (double) pulse[i] * capture[start + lag + i];
                }
                if (Math.abs(dot) > best) {
                    best = Math.abs(dot);
                    delay = lag;
                }
            }
            double received = 0;
            for (int i = 0; i < pulse.length; i += step) {
                int sample = capture[start + delay + i];
                received += (double) sample * sample;
            }
            if (best < energy * 0.001 || best < 0.18 * Math.sqrt(energy * received)) continue;
            delays[found] = Math.round(1000f * delay / rate);
            returns[found] = (float) Math.sqrt(received / energy);
            found++;
        }
        if (found < 2) return null;
        Arrays.sort(delays, 0, found);
        Arrays.sort(returns, 0, found);
        if (delays[found - 1] - delays[0] > 20) return null;
        int median = (delays[(found - 1) / 2] + delays[found / 2]) / 2;
        return new Reading(median, returns[found / 2], fast);
    }
}
