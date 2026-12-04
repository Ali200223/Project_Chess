package dev.portfolio.chess.game;

import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

final class BlitzClock {
    private final LongSupplier nanoTime;
    private final long[] remaining = new long[2];
    private long turnStarted;
    private int active = -1;

    BlitzClock(long milliseconds, LongSupplier nanoTime) {
        if (milliseconds <= 0) throw new IllegalArgumentException("Clock time must be positive.");
        this.nanoTime = nanoTime;
        remaining[0] = remaining[1] = TimeUnit.MILLISECONDS.toNanos(milliseconds);
    }

    void startTurn(boolean white) {
        active = white ? 0 : 1;
        turnStarted = nanoTime.getAsLong();
    }

    long timeLeft(boolean white) {
        int side = white ? 0 : 1;
        return side == active ? Math.max(0, remaining[side] - (nanoTime.getAsLong() - turnStarted))
            : remaining[side];
    }

    boolean expired(boolean white) {
        return timeLeft(white) == 0;
    }

    boolean completeTurn(boolean white) {
        int side = white ? 0 : 1;
        remaining[side] = timeLeft(white);
        active = -1;
        return remaining[side] > 0;
    }
}
