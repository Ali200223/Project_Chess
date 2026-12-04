package dev.portfolio.chess.engine.piece;

import dev.portfolio.chess.engine.BoardView;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.engine.Piece;

import java.util.ArrayList;
import java.util.List;

public class Pawn extends Piece {

    public Pawn(boolean white) {
        super(white);
    }

    @Override
    public char getSymbol() {
        return isWhite() ? 'P' : 'p';
    }

    @Override
    public List<Move> getPseudoLegalMoves(BoardView board, int r, int c) {

        List<Move> moves = new ArrayList<>();
        int dir = isWhite() ? -1 : 1;
        int startRow = isWhite() ? 6 : 1;

        if (board.inBounds(r + dir, c) && board.getPiece(r + dir, c) == null) {
            moves.add(new Move(r, c, r + dir, c));

            if (r == startRow && board.getPiece(r + 2 * dir, c) == null) {
                moves.add(new Move(r, c, r + 2 * dir, c));
            }
        }

        for (int dc : new int[]{-1, 1}) {
            int nc = c + dc;
            int nr = r + dir;
            if (board.inBounds(nr, nc)) {
                Piece target = board.getPiece(nr, nc);
                if (target != null && target.isWhite() != this.isWhite()) {
                    moves.add(new Move(r, c, nr, nc));
                }
            }
        }
        return moves;
    }
}
