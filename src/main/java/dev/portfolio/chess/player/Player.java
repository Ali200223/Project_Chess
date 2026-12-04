package dev.portfolio.chess.player;

import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.IllegalMoveException;
import dev.portfolio.chess.engine.Move;

import java.util.List;

public abstract class Player implements PlayerInterface {

    private boolean isWhite;

    public Player(boolean isWhite) {
        this.isWhite = isWhite;
    }

    @Override
    public boolean isWhite() {
        return isWhite;
    }
    @Override
    public abstract Move selectMove(ChessBoard board, List<Move> legalMoves) throws IllegalMoveException;
}