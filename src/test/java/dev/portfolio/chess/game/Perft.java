package dev.portfolio.chess.game;

import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.IllegalMoveException;
import dev.portfolio.chess.engine.Move;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Perft {
    static long count(ChessBoard position, int depth) throws IllegalMoveException {
        if (depth < 0) throw new IllegalArgumentException("Depth must be non-negative");
        if (depth == 0) return 1;
        List<Move> moves = position.generateLegalMoves();
        if (depth == 1) return moves.size();
        long nodes = 0;
        for (Move move : moves) nodes += count(position.afterMove(move), depth - 1);
        return nodes;
    }

    static Map<String, Long> divide(ChessBoard position, int depth) throws IllegalMoveException {
        if (depth < 1) throw new IllegalArgumentException("Divide requires a positive depth");
        Map<String, Long> totals = new LinkedHashMap<>();
        for (Move move : position.generateLegalMoves()) {
            totals.put(move.coordinates(), count(position.afterMove(move), depth - 1));
        }
        return totals;
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2 || !args[0].equals("--divide")) {
            throw new IllegalArgumentException("Usage: Perft --divide <depth> [FEN]");
        }
        int depth = Integer.parseInt(args[1]);
        ChessBoard position = args.length == 2 ? new ChessBoard() : ChessBoard.fromFen(args[2]);
        Map<String, Long> totals = divide(position, depth);
        totals.forEach((move, count) -> System.out.println(move + " " + count));
        System.out.println("Total " + totals.values().stream().mapToLong(Long::longValue).sum());
    }
}
