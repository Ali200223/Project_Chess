package dev.portfolio.chess.ai.search;

import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

final class SearchBudget {
    static final class Stopped extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Stopped() {
            super(null, null, false, false);
        }
    }

    private final LongSupplier time;
    private final BooleanSupplier cancelled;
    private final long started;
    private final long availableNanos;
    private final long nodeLimit;

    SearchBudget(SearchConfig config, long clockBudgetNanos, LongSupplier time, BooleanSupplier cancelled) {
        this.time = time;
        this.cancelled = cancelled;
        started = time.getAsLong();
        availableNanos = Math.min(TimeUnit.MILLISECONDS.toNanos(config.timeMillis()), clockBudgetNanos);
        nodeLimit = config.nodeLimit();
    }

    long elapsed() {
        return Math.max(0, time.getAsLong() - started);
    }

    void check(long visitedNodes) {
        if (visitedNodes >= nodeLimit) throw new Stopped();
        checkTime();
    }

    void checkTime() {
        if (elapsed() >= availableNanos || cancelled.getAsBoolean()
            || Thread.currentThread().isInterrupted()) throw new Stopped();
    }
}
