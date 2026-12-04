package dev.portfolio.chess.ai.search;

import dev.portfolio.chess.engine.Move;

public record SearchResult(Move move, boolean drawClaim, int score, int depth,
                    long nodes, long evaluatedLeaves, long cutoffs,
                    long elapsedNanos, boolean interrupted) {
    public double nodesPerSecond() {
        return elapsedNanos <= 0 ? 0 : nodes * 1e9 / elapsedNanos;
    }

    public String action() {
        if (drawClaim) return move == null ? "claim" : "claim " + move.coordinates();
        return move == null ? "-" : move.coordinates();
    }
}
