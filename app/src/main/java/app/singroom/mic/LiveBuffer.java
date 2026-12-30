package app.singroom.mic;

// Mono PCM frames. Keep a small cushion for Bluetooth mixer bursts, even before
// calibration. Shorter 10–20 ms Bluetooth queues starved on the POCO.
final class LiveBuffer {
    static final int DEFAULT = 0;
    static final int BLUETOOTH = 60;
    static final int TIGHT = 40;
    static final int WIRED = 15;

    static int initial(DelayTest.Reading calibration, boolean wired) {
        if (calibration != null) return calibration.queueMs;
        return wired ? WIRED : BLUETOOTH;
    }

    static int target(int rate, int original, int queueMs) {
        return queueMs == DEFAULT ? original : Math.min(original, rate * queueMs / 1000);
    }

    // A blocked speaker write can leave old syllables waiting in AudioRecord.
    // Keep normal mixer bursts intact. After a stall keep the newest 20 ms.
    static int firstFrame(int available, int rate) {
        if (available <= rate / 25) return 0;
        return available - rate / 50;
    }

    private int offset;
    private int end;
    private short last;
    private final int rate;
    private final short[] pending;

    LiveBuffer(int rate, int capacity) {
        this.rate = rate;
        pending = new short[Math.max(rate / 20, capacity)];
    }

    interface Source {
        int read(short[] target, int start, int count, boolean blocking);
    }

    int read(Source mic, short[] block) {
        boolean trimmed = false;
        if (offset == end) {
            int count = mic.read(pending, 0, block.length, true);
            if (count <= 0) return count;
            int available = mic.read(pending, count, pending.length - count, false);
            if (available < 0) return available;
            end = count + available;
            offset = firstFrame(end, rate);
            trimmed = offset > 0;
        }
        int count = Math.min(block.length, end - offset);
        System.arraycopy(pending, offset, block, 0, count);
        offset += count;
        if (trimmed) {
            // Smooth the join for 1 ms without waiting for more input.
            int ramp = Math.min(count, rate / 1000);
            for (int i = 0; i < ramp; i++) {
                block[i] = (short) (last + (block[i] - last) * (i + 1) / ramp);
            }
        }
        last = block[count - 1];
        return count;
    }
}
