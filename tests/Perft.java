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

    private static void check(String name, ChessBoard board, int depth, long expected) throws Exception {
        long start = System.nanoTime();
        long actual = count(board, depth);
        double seconds = (System.nanoTime() - start) / 1e9;
        System.out.printf("%s depth %d: %,d nodes (expected %,d), %.3f s%n",
            name, depth, actual, expected, seconds);
        if (actual != expected) {
            System.out.println(divide(board, depth));
            throw new AssertionError("Perft mismatch for " + name);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--divide")) {
            int depth = Integer.parseInt(args[1]);
            ChessBoard position = args.length == 2 ? new ChessBoard() : ChessBoard.fromFen(args[2]);
            Map<String, Long> totals = divide(position, depth);
            totals.forEach((move, count) -> System.out.println(move + " " + count));
            System.out.println("Total " + totals.values().stream().mapToLong(Long::longValue).sum());
            return;
        }

        long[] starting = {20, 400, 8_902, 197_281, 4_865_609};
        int depth = args.length == 0 ? 5 : Integer.parseInt(args[0]);
        for (int i = 1; i <= depth; i++) check("Start", new ChessBoard(), i, starting[i - 1]);

        // Chess Programming Wiki, Perft Results, positions 2–6.
        check("Position 2 / Kiwipete", ChessBoard.fromFen(
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"), 3, 97_862);
        check("Position 3", ChessBoard.fromFen(
            "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1"), 4, 43_238);
        check("Position 4", ChessBoard.fromFen(
            "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1"), 3, 9_467);
        check("Position 5", ChessBoard.fromFen(
            "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8"), 3, 62_379);
        check("Position 6", ChessBoard.fromFen(
            "r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10"), 3, 89_890);
    }
}
