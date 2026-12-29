package app.singroom.mic;

final class Voice {
    // 25% is unity. Above that, increase evenly in decibels up to 16x.
    static float gain(int volume) {
        if (volume <= 25) return volume / 25f;
        return (float) Math.pow(16, (volume - 25) / 75.0);
    }

    // Meter the input even when the output slider is muted.
    static float process(short[] pcm, int length, int volume) {
        float gain = gain(volume);
        int peak = 0;
        for (int i = 0; i < length; i++) {
            peak = Math.max(peak, Math.abs((int) pcm[i]));
            float sample = pcm[i] * gain;
            // Keep soft passages linear. Round peaks above 75% toward full scale.
            float excess = Math.abs(sample) - 24576;
            if (excess > 0) {
                sample = Math.copySign(24576 + 8191 * excess / (8191 + excess), sample);
            }
            pcm[i] = (short) Math.round(sample);
        }
        return peak / 32768f;
    }
}
