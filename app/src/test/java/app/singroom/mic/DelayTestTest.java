package app.singroom.mic;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

public class DelayTestTest {
    private DelayTest.Reading simulate(int rate, int[] delays, float leakage, boolean fast) {
        DelayTest test = new DelayTest(rate);
        Random noise = new Random(12);
        short[] output = new short[test.capture.length];
        short[] chunk = new short[rate / (fast ? 400 : 200)];
        for (int pos = 0; pos < output.length; pos += chunk.length) {
            int count = Math.min(chunk.length, output.length - pos);
            for (int i = 0; i < count; i++) {
                int time = pos + i;
                int pulse = Math.max(0, Math.min(2, (time - test.first) / rate));
                int past = time - delays[pulse] * rate / 1000;
                float signal = past < 0 ? 0 : leakage * output[past];
                if (past >= rate / 40) signal += leakage * 0.25f * output[past - rate / 40];
                chunk[i] = (short) (signal + noise.nextInt(61) - 30);
            }
            boolean done = test.exchange(chunk, count);
            assertEquals(pos + count == output.length, done);
            System.arraycopy(chunk, 0, output, pos, count);
        }
        return test.measure(fast);
    }

    @Test public void measuresDelayedReturnsWithRoomReflectionAndNoise() {
        for (int rate : new int[]{16000, 32000, 44100, 48000}) {
            DelayTest.Reading normal = simulate(rate, new int[]{242, 240, 239}, .12f, false);
            DelayTest.Reading fast = simulate(rate, new int[]{220, 221, 219}, .12f, true);
            assertNotNull(normal);
            assertNotNull(fast);
            assertEquals(240, normal.millis, 1);
            assertEquals(220, fast.millis, 1);
            assertEquals(.12, fast.leakage, .015);
            assertSame(fast, DelayTest.choose(normal, fast));
            assertSame(normal, DelayTest.choose(normal, null));
            assertSame(normal, DelayTest.choose(normal, new DelayTest.Reading(260, .1f, true)));
        }
    }

    @Test public void acceptsTwoClearReturnsButRejectsAnAmbiguousCluster() {
        assertEquals(222, simulate(48000, new int[]{415, 220, 224}, .08f, false).millis, 1);
        assertEquals(211, simulate(48000, new int[]{210, 300, 212}, .08f, true).millis, 1);
        assertNull(simulate(48000, new int[]{200, 215, 230}, .08f, false));
    }

    @Test public void rejectsNoiseAndInconsistentTiming() {
        assertNull(simulate(48000, new int[]{180, 180, 180}, 0, false));
        assertNull(simulate(48000, new int[]{140, 240, 300}, .1f, true));
        assertNull(DelayTest.choose(null, null));
    }

    @Test public void avoidsRunawayGainAndPreservesContinuousCloseVocals() {
        DelayTest.Reading path = new DelayTest.Reading(180, .25f, true);
        assertTrue(Voice.gain(path.gainLimit()) * path.leakage <= .60f);
        assertEquals(100, new DelayTest.Reading(200, .01f, false).gainLimit());
        EchoGuard guard = new EchoGuard(48000, path);
        short[] pcm = new short[120];
        for (int block = 0; block < 1000; block++) {
            Arrays.fill(pcm, (short) 1000);
            guard.process(pcm, pcm.length, 100);
            assertEquals(Math.round(1000 * Voice.gain(path.gainLimit())), pcm[pcm.length - 1]);
        }
    }

    @Test public void quietsMultipleReturnsAndLetsLouderNewSingingThrough() {
        int rate = 48000;
        DelayTest.Reading path = new DelayTest.Reading(200, .25f, true);
        EchoGuard guard = new EchoGuard(rate, path);
        short[] pcm = new short[120];
        short[] played = new short[rate];
        long first = 0, repeats = 0;
        for (int pos = 0; pos < rate; pos += pcm.length) {
            for (int i = 0; i < pcm.length; i++) {
                int past = pos + i - rate / 5;
                pcm[i] = (short) (pos < rate / 20 ? 1000 : past >= 0 ? played[past] / 4 : 0);
            }
            guard.process(pcm, pcm.length, 70);
            System.arraycopy(pcm, 0, played, pos, pcm.length);
            for (short sample : pcm) {
                if (pos < rate / 20) first += Math.abs((int) sample);
                else repeats += Math.abs((int) sample);
            }
        }
        assertTrue(first > 0);
        assertTrue(repeats < first / 8);
        Arrays.fill(pcm, (short) 1200);
        guard.process(pcm, pcm.length, 25);
        assertEquals(1200, pcm[pcm.length - 1]);
    }
}
