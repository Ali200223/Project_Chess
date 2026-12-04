package dev.portfolio.chess.engine;

import java.util.List;

public abstract class Piece implements Cloneable {
    private final boolean white;
    private boolean moved;

    protected Piece(boolean white) {
        this.white = white;
    }

    public final boolean isWhite() {
        return white;
    }

    public final boolean hasMoved() {
        return moved;
    }

    // Pieces already on the board stay unchanged, including in position copies.
    final Piece afterMoving() {
        if (moved) return this;
        try {
            Piece copy = (Piece) super.clone();
            copy.moved = true;
            return copy;
        } catch (CloneNotSupportedException impossible) {
            throw new AssertionError(impossible);
        }
    }

    public abstract char getSymbol();

    public abstract List<Move> getPseudoLegalMoves(BoardView board, int r, int c);
}
