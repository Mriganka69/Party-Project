package app.singroom.mic;

final class Voice {
    // Meter the input even when the output slider is muted.
    static float process(short[] pcm, int length, int volume) {
        float gain = volume / 50f;
        int peak = 0;
        for (int i = 0; i < length; i++) {
            peak = Math.max(peak, Math.abs((int) pcm[i]));
            int sample = Math.round(pcm[i] * gain);
            pcm[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, sample));
        }
        return peak / 32768f;
    }
}
