package dev.portfolio.chess.game;

import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.fixtures.BenchmarkPositions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Timeout(60)
final class PerftTest {
    static Stream<Arguments> references() {
        return Stream.of(
            Arguments.of("Start", null, 1, 20L),
            Arguments.of("Start", null, 2, 400L),
            Arguments.of("Start", null, 3, 8_902L),
            Arguments.of("Start", null, 4, 197_281L),
            Arguments.of("Start", null, 5, 4_865_609L),
            Arguments.of("Position 2 / Kiwipete", BenchmarkPositions.KIWIPETE.fen(), 3, 97_862L),
            Arguments.of("Position 3", BenchmarkPositions.ENDGAME.fen(), 4, 43_238L),
            Arguments.of("Position 4", "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1", 3, 9_467L),
            Arguments.of("Position 5", "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8", 3, 62_379L),
            Arguments.of("Position 6", "r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10", 3, 89_890L));
    }

    @ParameterizedTest(name = "{0}, depth {2}")
    @MethodSource("references")
    void matchesReference(String name, String fen, int depth, long expected) throws Exception {
        ChessBoard board = fen == null ? new ChessBoard() : ChessBoard.fromFen(fen);
        long start = System.nanoTime();
        long actual = Perft.count(board, depth);
        System.out.printf("%s depth %d: %,d nodes, %.3f s%n", name, depth, actual, (System.nanoTime() - start) / 1e9);
        if (actual != expected) System.out.println(Perft.divide(board, depth));
        assertEquals(expected, actual);
    }

    @Test
    void divideSumsStartingMoves() throws Exception {
        var divide = Perft.divide(new ChessBoard(), 3);
        assertEquals(20, divide.size());
        assertEquals(600L, divide.get("e2e4"));
        assertEquals(8_902L, divide.values().stream().mapToLong(Long::longValue).sum());
    }
}
