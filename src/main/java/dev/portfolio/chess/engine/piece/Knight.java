package dev.portfolio.chess.engine.piece;

import dev.portfolio.chess.engine.BoardView;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.engine.Piece;

import java.util.ArrayList;
import java.util.List;

public class Knight extends Piece {

    public Knight(boolean white) {
        super(white);
    }

    @Override
    public char getSymbol() {
        return isWhite() ? 'N' : 'n';
    }

    @Override
    public List<Move> getPseudoLegalMoves(BoardView board, int r, int c) {

        List<Move> moves = new ArrayList<>();

        int[][] offs = {{2,1},{2,-1},{-2,1},{-2,-1},{1,2},{1,-2},{-1,2},{-1,-2}};

        for (int[] o : offs) {

            int nr = r + o[0], nc = c + o[1];
            if (!board.inBounds(nr, nc)) continue;
            Piece p = board.getPiece(nr, nc);
            if (p == null || p.isWhite() != this.isWhite()) moves.add(new Move(r,c,nr,nc));
        }
        return moves;
    }
}
