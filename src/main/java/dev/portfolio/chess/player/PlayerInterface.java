package dev.portfolio.chess.player;

import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.Move;

import java.util.List;

public interface PlayerInterface {
    Move selectMove(ChessBoard board, List<Move> legalMoves) throws Exception;

    boolean isWhite();

}
