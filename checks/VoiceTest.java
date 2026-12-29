package app.singroom.mic;

import java.util.Arrays;

public class VoiceTest {
    public static void main(String[] args) {
        short[] input = {-32768, -1234, 0, 1100, 32767};
        for (int volume = 0; volume <= 100; volume++) {
            assert Voice.gain(volume) >= 0 && Voice.gain(volume) <= 16;
            if (volume > 0) assert Voice.gain(volume) > Voice.gain(volume - 1);
            short[] audio = input.clone();
            float level = Voice.process(audio, 4, volume);
            assert level == 1f;
            assert audio[4] == input[4];
            for (int i = 0; i < 4; i++) {
                float expected = input[i] * Voice.gain(volume);
                if (Math.abs(expected) <= 24576) {
                    assert Math.abs(audio[i] - expected) <= 1;
                } else {
                    assert Math.signum(audio[i]) == Math.signum(expected);
                    assert Math.abs((int) audio[i]) >= 24576 && Math.abs((int) audio[i]) < 32768;
                }
            }
        }
        short[] peaks = {-32768, 32767};
        Voice.process(peaks, 2, 100);
        assert peaks[0] < -32000 && peaks[1] > 32000;
        short[] quiet = {-1000, 1000};
        Voice.process(quiet, 2, 100);
        assert quiet[0] == -16000 && quiet[1] == 16000;
        assert Voice.gain(25) == 1 && Voice.gain(100) == 16;
        Voice.process(peaks, 2, 0);
        assert Arrays.equals(peaks, new short[2]);
        assert Voice.process(peaks, 2, 50) == 0;
        System.out.println("PASS: gain, mute, saturation, peak meter, partial buffers");
    }
}
