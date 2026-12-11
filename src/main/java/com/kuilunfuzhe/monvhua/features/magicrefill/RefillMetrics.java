package com.kuilunfuzhe.monvhua.features.magicrefill;

import java.util.Arrays;

final class RefillMetrics {
    private static final int TO_15_MINUTES = 18000;

    private final long[] processor = new long[TO_15_MINUTES];
    private final long[] grantDelay = new long[TO_15_MINUTES];
    private final long[] dialogDelay = new long[TO_15_MINUTES];
    private long tickCount;
    private long grantCount;
    private long deliveryCount;
    private long dialogTime;
    private long dirtyWait;
    private long fallbackWait;
    private long fallbackCorrections;
    private int maxQueueDepth;

    void tick(long elapsed) {
        record(processor, tickCount++, elapsed + dialogTime);
        dialogTime = 0;
    }

    void dialog(long elapsed) {
        dialogTime += elapsed;
    }

    void deliveryDelay(long ticks) {
        record(dialogDelay, deliveryCount++, ticks);
    }

    void grantWait(long ticks) {
        record(grantDelay, grantCount++, ticks);
    }

    void dirtyWait(long ticks) {
        dirtyWait = Math.max(dirtyWait, ticks);
    }

    void fallbackWait(long ticks) {
        fallbackWait = Math.max(fallbackWait, ticks);
    }

    void fallbackCorrection() {
        fallbackCorrections++;
    }

    void queueDepth(int depth) {
        maxQueueDepth = Math.max(maxQueueDepth, depth);
    }

    private static void record(long[] samples, long count, long value) {
        samples[(int) (count % samples.length)] = value;
    }

    private static long[] sorted(long[] samples, long count) {
        var window = Arrays.copyOf(samples, (int) Math.min(samples.length, count));
        Arrays.sort(window);
        return window;
    }

    private static long percentile(long[] sorted, double percentile) {
        return sorted.length == 0 ? -1 : sorted[(int) Math.ceil(sorted.length * percentile) - 1];
    }

    String report(long ticks, int players) {
        var timings = sorted(processor, tickCount);
        return "ticks=%d players=%d processor_p50_ns=%d processor_p95_ns=%d processor_p99_ns=%d "
                .formatted(ticks, players, percentile(timings, 0.50), percentile(timings, 0.95),
                        percentile(timings, 0.99))
                + "grants=%d grant_delay_p95_ticks=%d dialog_deliveries=%d dialog_delay_p95_ticks=%d "
                .formatted(grantCount, percentile(sorted(grantDelay, grantCount), 0.95),
                        deliveryCount, percentile(sorted(dialogDelay, deliveryCount), 0.95))
                + "max_dirty_depth=%d max_dirty_wait_ticks=%d max_fallback_wait_ticks=%d fallback_corrections=%d"
                .formatted(maxQueueDepth, dirtyWait, fallbackWait, fallbackCorrections);
    }
}
