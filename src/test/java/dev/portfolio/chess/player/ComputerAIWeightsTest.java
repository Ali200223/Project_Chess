package dev.portfolio.chess.player;

import dev.portfolio.chess.config.GameConfig;
import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.Move;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComputerAIWeightsTest {
    @TempDir
    Path directory;

    @Test
    void malformedFileFallsBackWithoutOverwritingIt() throws Exception {
        Path file = directory.resolve("broken.properties");
        String malformed = "g8h6_Knight_B=100\nbad=" + '\\' + "uZZZZ\n";
        Files.writeString(file, malformed);

        assertFallback(file);

        assertEquals(malformed, Files.readString(file));
    }

    @Test
    void unreadableWeightPathFallsBackWithoutReplacingIt() throws Exception {
        Path file = Files.createDirectory(directory.resolve("weights.properties"));

        assertFallback(file);

        assertTrue(Files.isDirectory(file));
        try (var entries = Files.list(file)) {
            assertEquals(0, entries.count());
        }
    }

    @Test
    void ignoresInvalidEntriesAndLoadsFiniteWeights() throws Exception {
        Path file = directory.resolve("mixed.properties");
        Files.writeString(file, "b8c6_Knight_B=Infinity\nb8a6_Knight_B=bad\n"
            + "g8f6_Knight_B=NaN\ng8h6_Knight_B=5\n");
        ChessBoard board = blackToMove();

        assertEquals("g8h6", opponent(file).selectMove(board, board.generateLegalMoves()).coordinates());
    }

    private void assertFallback(Path invalidFile) throws Exception {
        ChessBoard board = blackToMove();
        ComputerAI baseline = opponent(directory.resolve("missing.properties"));
        ComputerAI degraded = opponent(invalidFile);
        var legalMoves = board.generateLegalMoves();
        Move expected = baseline.selectMove(board, legalMoves);
        Move chosen = degraded.selectMove(board, legalMoves);
        assertEquals(expected.coordinates(), chosen.coordinates());

        degraded.recordPlayedMove(chosen, board.getPiece(chosen.getFromR(), chosen.getFromC()));
        degraded.gameOver(1);
    }

    private static ChessBoard blackToMove() throws Exception {
        ChessBoard board = new ChessBoard();
        board.move("e2e4");
        return board;
    }

    private static ComputerAI opponent(Path file) {
        Random deterministic = new Random(42) {
            @Override
            public double nextDouble() {
                return 0.99;
            }

            @Override
            public double nextGaussian() {
                return 0;
            }
        };
        return new ComputerAI(false, file.toString(), GameConfig.AIDifficulty.NORMAL, deterministic);
    }
}
