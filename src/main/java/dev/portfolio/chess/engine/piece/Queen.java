package dev.portfolio.chess.engine.piece;

import dev.portfolio.chess.engine.BoardView;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.engine.Piece;

import java.util.ArrayList;
import java.util.List;

public class Queen extends Piece {

    public Queen(boolean white) {
        super(white);
    }

    @Override
    public char getSymbol() {
        return isWhite() ? 'Q' : 'q';
    }

    @Override
    public List<Move> getPseudoLegalMoves(BoardView board, int r, int c) {

        List<Move> moves = new ArrayList<>();

        int[][] dirs = {{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};

        for (int[] d : dirs) {

            int nr = r + d[0], nc = c + d[1];

            while (board.inBounds(nr, nc)) {

                Piece p = board.getPiece(nr, nc);

                if (p == null) {
                    moves.add(new Move(r,c,nr,nc));
                } else {
                    if (p.isWhite() != this.isWhite()) {
                        moves.add(new Move(r,c,nr,nc));
                    }
                    break;
                }
                nr += d[0];
                nc += d[1];
            }
        }

        return moves;
    }
}
