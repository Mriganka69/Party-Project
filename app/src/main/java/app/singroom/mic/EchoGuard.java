package app.singroom.mic;

// Estimate speaker spill from past output levels. Keep only an envelope history,
// so this adds no look-ahead delay and never plays a delayed recording.
final class EchoGuard {
    private final int delay;
    private final int rate;
    private final float leakage;
    private final int limit;
    private final float[] history = new float[1024];
    private long frames;
    private float attenuation = 1;

    EchoGuard(int rate, DelayTest.Reading reading) {
        this.rate = rate;
        delay = reading.millis;
        leakage = reading.leakage;
        limit = reading.gainLimit();
    }

    private static float rms(short[] pcm, int count) {
        long power = 0;
        for (int i = 0; i < count; i++) power += (long) pcm[i] * pcm[i];
        return (float) Math.sqrt((double) power / count);
    }

    float process(short[] pcm, int count, int volume) {
        int now = (int) (frames * 1000 / rate);
        // Include some route jitter and the quieter reflections following the direct path.
        float expected = 0;
        for (int lag = Math.max(1, delay - 20); lag <= delay + 120; lag++) {
            float tail = Math.max(0.15f, 1 - Math.max(0, lag - delay - 20) * 0.009f);
            expected = Math.max(expected, history[(now - lag) & 1023] * tail);
        }
        expected *= leakage;
        float input = rms(pcm, count);
        // Suppress a return near its predicted level. Let a stronger nearby voice through.
        float target = 1;
        if (expected > 1) {
            float ratio = input / expected;
            target = Math.max(0.02f, Math.min(1, (ratio - 1.13f) / 0.50f));
        }
        float meter = Voice.process(pcm, count, Math.min(volume, limit));
        float step = (target - attenuation) / count;
        for (int i = 0; i < count; i++) {
            attenuation += step;
            pcm[i] = (short) Math.round(pcm[i] * attenuation);
        }
        attenuation = target;
        frames += count;
        float played = rms(pcm, count);
        int end = (int) (frames * 1000 / rate);
        for (int ms = now; ms < end; ms++) history[ms & 1023] = played;
        return meter;
    }
}
