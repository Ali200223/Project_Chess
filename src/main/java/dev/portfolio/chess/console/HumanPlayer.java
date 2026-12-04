package dev.portfolio.chess.console;

import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.IllegalMoveException;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.player.Player;

import java.util.List;
import java.util.Scanner;

public class HumanPlayer extends Player {
    private final Scanner scanner;

    public HumanPlayer(boolean white, Scanner scanner) {
        super(white);
        this.scanner = scanner;
    }

    public String readInput() {
        System.out.println("Enter your move (e.g. e2e4):");
        return scanner.hasNextLine() ? scanner.nextLine().trim() : null;
    }

    @Override
    public Move selectMove(ChessBoard board, List<Move> legalMoves) throws IllegalMoveException {
        String input = readInput();
        return input == null ? null : legalSelection(Move.parse(input), legalMoves);
    }

    public static Move legalSelection(Move requested, List<Move> legalMoves) throws IllegalMoveException {
        for (Move legal : legalMoves) {
            if (requested.matches(legal)) return legal;
        }
        throw new IllegalMoveException("Move not legal for the side to move.");
    }
}
