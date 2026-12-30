package app.singroom.mic;

import java.util.Arrays;

// The probe replaces the live signal, so no microphone audio is replayed during a test.
final class DelayTest {
    static final class Reading {
        final int millis;
        final float leakage;
        final int queueMs;

        Reading(int millis, float leakage, int queueMs) {
            this.millis = millis;
            this.leakage = leakage;
            this.queueMs = queueMs;
        }

        // Leave headroom for changes in room reflections and Bluetooth volume.
        int gainLimit() {
            int percent = 100;
            while (percent > 1 && Voice.gain(percent) * leakage > 0.60f) percent--;
            return percent;
        }
    }

    static Reading choose(Reading... readings) {
        Reading best = null;
        for (Reading candidate : readings) {
            if (candidate == null) continue;
            // Prefer more breathing room for the mixer when timings are close.
            if (best == null || best.millis - candidate.millis >= 3) best = candidate;
        }
        return best;
    }

    final int rate;
    final short[] capture;
    final short[] pulse;
    final int first;
    private int cursor;
    final StringBuilder diagnostics = new StringBuilder();

    DelayTest(int rate) {
        this.rate = rate;
        first = rate / 2;
        capture = new short[first + 3 * rate];
        pulse = new short[rate * 15 / 100];
        // A 150 ms sweep with soft ends. Broadband sound has a distinct correlation peak.
        for (int i = 0; i < pulse.length; i++) {
            double t = (double) i / rate;
            double window = Math.sin(Math.PI * i / pulse.length);
            pulse[i] = (short) (8500 * window * window * Math.sin(2 * Math.PI * (600 * t + 9000 * t * t)));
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
    Reading measure(int queueMs) {
        int step = Math.max(1, rate / 12000);
        int[] delays = new int[3];
        float[] returns = new float[3];
        int found = 0;
        double energy = 0;
        for (int i = 0; i < pulse.length; i += step) energy += (double) pulse[i] * pulse[i];
        for (int n = 0; n < 3; n++) {
            int start = first + n * rate;
            double best = 0;
            double noisePower = 0;
            int candidates = 0;
            int delay = 0;
            for (int lag = rate / 100; lag < rate * 85 / 100; lag += step) {
                double dot = 0;
                for (int i = 0; i < pulse.length; i += step) {
                    dot += (double) pulse[i] * capture[start + lag + i];
                }
                noisePower += dot * dot;
                candidates++;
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
            double quality = received == 0 ? 0 : best / Math.sqrt(energy * received);
            int millis = Math.round(1000f * delay / rate);
            float spill = (float) Math.sqrt(received / energy);
            // A loud background can lower the normalized match. Require the peak to
            // stand clearly above other lags before accepting a weak match.
            double contrast = noisePower == 0 ? 0 : best / Math.sqrt(noisePower / candidates);
            diagnostics.append(millis).append("ms match=").append(Math.round(quality * 100))
                    .append("% contrast=").append(Math.round(contrast)).append(" return=").append(Math.round(spill * 10000)).append("/10000; ");
            if (best < energy * 0.0003 || (quality < 0.18 && (quality < 0.085 || contrast < 7))) continue;
            delays[found] = millis;
            returns[found] = spill;
            found++;
        }
        if (found < 2) return null;
        // Bluetooth startup can disturb one tone. Only accept an unambiguous cluster.
        int pairs = 0;
        Reading pair = null;
        for (int a = 0; a < found; a++) {
            for (int b = a + 1; b < found; b++) {
                if (Math.abs(delays[a] - delays[b]) > 20) continue;
                pairs++;
                pair = new Reading((delays[a] + delays[b]) / 2,
                        Math.max(returns[a], returns[b]), queueMs);
            }
        }
        if (pairs == 1) return pair;
        if (pairs != 3) return null;
        Arrays.sort(delays);
        Arrays.sort(returns);
        return new Reading(delays[1], returns[1], queueMs);
    }
}
