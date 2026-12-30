package app.singroom.mic;

import static org.junit.Assert.*;

import java.util.Arrays;
import org.junit.Test;

public class LiveBufferTest {
    @Test public void startsShortEvenWithoutCalibrationAndHonorsTheMeasuredWinner() {
        assertEquals(60, LiveBuffer.initial(null, false));
        assertEquals(15, LiveBuffer.initial(null, true));
        assertEquals(0, LiveBuffer.initial(new DelayTest.Reading(500, .03f, 0), false));
        assertEquals(40, LiveBuffer.initial(new DelayTest.Reading(320, .03f, 40), false));
        assertEquals(2880, LiveBuffer.target(48000, 10311, LiveBuffer.BLUETOOTH));
        assertEquals(1920, LiveBuffer.target(48000, 10311, LiveBuffer.TIGHT));
        assertEquals(720, LiveBuffer.target(48000, 10311, LiveBuffer.WIRED));
        assertEquals(512, LiveBuffer.target(48000, 512, LiveBuffer.BLUETOOTH));
    }

    @Test public void tighterQueueMustMeasureFasterAndBeStable() {
        DelayTest.Reading normal = new DelayTest.Reading(512, .02f, 0);
        DelayTest.Reading shortQueue = new DelayTest.Reading(349, .02f, 60);
        DelayTest.Reading tighter = new DelayTest.Reading(330, .02f, 40);
        assertSame(tighter, DelayTest.choose(normal, shortQueue, tighter));
        assertSame(shortQueue, DelayTest.choose(normal, shortQueue, null));
        assertSame(shortQueue, DelayTest.choose(normal, shortQueue, new DelayTest.Reading(348, .02f, 40)));
    }

    @Test public void passesNormalMixerBurstsUnchangedAtEverySupportedRate() {
        for (int rate : new int[]{16000, 32000, 44100, 48000}) {
            LiveBuffer reader = new LiveBuffer(rate, rate / 10);
            short[] block = new short[rate / 200];
            int[] cursor = {0};
            LiveBuffer.Source source = (pcm, offset, length, blocking) -> {
                int n = blocking ? block.length : block.length * 3;
                for (int i = 0; i < n; i++) pcm[offset + i] = (short) cursor[0]++;
                return n;
            };
            int expected = 0;
            for (int i = 0; i < 20; i++) {
                assertEquals(block.length, reader.read(source, block));
                for (short sample : block) assertEquals(expected++, sample);
            }
        }
    }

    @Test public void skipsStaleVocalsAfterAPlaybackStallAndSmoothsTheBoundary() {
        LiveBuffer reader = new LiveBuffer(48000, 4800);
        short[] pcm = new short[240];
        LiveBuffer.Source delayed = (target, offset, length, blocking) -> {
            Arrays.fill(target, offset, offset + length, (short) -8000);
            if (!blocking) Arrays.fill(target, target.length - 960, target.length, (short) 9600);
            return length;
        };
        assertEquals(240, reader.read(delayed, pcm));
        assertEquals(200, pcm[0]);
        assertEquals(9600, pcm[47]);
        for (int i = 0; i < 3; i++) {
            assertEquals(240, reader.read(delayed, pcm));
            assertEquals(9600, pcm[0]);
        }
    }

    @Test public void propagatesRecorderErrorsAndDoesNotReprocessOldSamples() {
        LiveBuffer reader = new LiveBuffer(48000, 4800);
        short[] block = new short[240];
        assertEquals(-6, reader.read((p, start, n, blocking) -> blocking ? n : -6, block));
        assertEquals(0, reader.read((p, start, n, blocking) -> 0, block));
    }
}
