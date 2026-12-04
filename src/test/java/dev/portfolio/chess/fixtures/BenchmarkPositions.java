package dev.portfolio.chess.fixtures;

import dev.portfolio.chess.engine.ChessBoard;

import java.util.List;

public final class BenchmarkPositions {
    public record Position(String name, String fen) {
        public ChessBoard board() {
            return fen == null ? new ChessBoard() : ChessBoard.fromFen(fen);
        }
    }

    public static final Position START = new Position("start", null);
    public static final Position KIWIPETE = new Position("kiwipete",
        "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
    public static final Position MATE_IN_ONE = new Position("mate1", "k7/8/1QK5/8/8/8/8/8 w - - 0 1");
    public static final Position MATE_IN_TWO = new Position("mate2", "k7/8/2K5/2Q5/8/8/8/8 w - - 0 1");
    public static final Position RECAPTURE = new Position("recapture", "3qk3/8/8/3R4/2P5/8/8/4K3 b - - 0 1");
    public static final Position DEFENCE = new Position("defence", "4k3/8/8/8/8/6r1/7r/7K w - - 0 1");
    public static final Position PROMOTION = new Position("promotion", "7k/P7/8/8/8/8/8/4K3 w - - 0 1");
    public static final Position ENDGAME = new Position("endgame", "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1");

    public static List<Position> performance() {
        return List.of(START, KIWIPETE, RECAPTURE, ENDGAME);
    }
}
