package dev.portfolio.chess.engine.piece;

import dev.portfolio.chess.engine.BoardView;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.engine.Piece;

import java.util.ArrayList;
import java.util.List;

public class King extends Piece {

    public King(boolean white) {
        super(white);
    }

    @Override
    public char getSymbol() {
        return isWhite() ? 'K' : 'k';
    }

    @Override
    public List<Move> getPseudoLegalMoves(BoardView board, int r, int c) {

        List<Move> moves = new ArrayList<>();

        for (int dr=-1; dr<=1; dr++) {
            
            for (int dc=-1; dc<=1; dc++) {
            
                if (dr==0 && dc==0) continue;
            
                int nr = r + dr, nc = c + dc;
            
                if (!board.inBounds(nr, nc)) continue;
            
                Piece p = board.getPiece(nr, nc);
                
                if (p == null || p.isWhite() != this.isWhite()) {
                    moves.add(new Move(r,c,nr,nc));
                }
            }
        }

        return moves;
    }
}
