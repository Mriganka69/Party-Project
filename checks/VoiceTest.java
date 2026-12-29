package app.singroom.mic;

import java.util.Arrays;

public class VoiceTest {
    public static void main(String[] args) {
        short[] input = {-32768, -1234, 0, 1100, 32767};
        for (int volume = 0; volume <= 100; volume++) {
            short[] audio = input.clone();
            float level = Voice.process(audio, 4, volume);
            assert level == 1f;
            assert audio[4] == input[4];
            for (int i = 0; i < 4; i++) {
                int expected = Math.max(-32768, Math.min(32767, Math.round(input[i] * volume / 50.0f)));
                assert Math.abs(audio[i] - expected) <= 1;
            }
        }
        short[] peaks = {-32768, 32767};
        Voice.process(peaks, 2, 100);
        assert peaks[0] == -32768 && peaks[1] == 32767;
        Voice.process(peaks, 2, 0);
        assert Arrays.equals(peaks, new short[2]);
        assert Voice.process(peaks, 2, 50) == 0;
        System.out.println("PASS: gain, mute, saturation, peak meter, partial buffers");
    }
}
