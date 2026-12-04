package dev.portfolio.chess.engine;

public interface BoardView {
    Piece getPiece(int row, int column);

    boolean inBounds(int row, int column);
}
