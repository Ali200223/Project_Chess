package dev.portfolio.chess.engine;

public record GameOutcome(Reason reason, Boolean whiteWinner) {
    public enum Reason {
        CHECKMATE, STALEMATE, DEAD_POSITION, FIVEFOLD, SEVENTY_FIVE_MOVES,
        THREEFOLD_CLAIM, FIFTY_MOVE_CLAIM, AGREEMENT, QUEEN_CAPTURE, TIMEOUT,
        TIMEOUT_DRAW, RESIGNATION, ABANDONED
    }
}
