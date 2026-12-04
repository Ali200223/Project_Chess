package dev.portfolio.chess.benchmark;

import dev.portfolio.chess.config.GameConfig;
import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.player.ComputerAI;

import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.Random;

// Compile with either the unchanged P0 sources or the current P1-compatible legacy opponent.
final class LegacyBenchmark {
    private static Move sample(Path weights) throws Exception {
        ChessBoard board = new ChessBoard();
        board.initialize();
        board.move("e2e4");
        ComputerAI ai = new ComputerAI(false, weights.toString(), GameConfig.AIDifficulty.HARD);
        Field random = ComputerAI.class.getDeclaredField("rnd");
        random.setAccessible(true);
        random.set(ai, new Random(42));
        return ai.selectMove(board, board.generateLegalMoves(false));
    }

    public static void main(String[] args) throws Exception {
        Path weights = Path.of(args[0]);
        PrintStream console = System.out;
        double[] milliseconds = new double[5];
        Move move = null;
        try (PrintStream sink = new PrintStream(OutputStream.nullOutputStream())) {
            System.setOut(sink);
            for (int i = 0; i < 3; i++) sample(weights);
            for (int i = 0; i < milliseconds.length; i++) {
                long time = System.nanoTime();
                move = sample(weights);
                milliseconds[i] = (System.nanoTime() - time) / 1e6;
            }
        } finally {
            System.setOut(console);
        }
        java.util.Arrays.sort(milliseconds);
        System.out.printf("Legacy HARD after e2e4: %s, median %.3f ms (3 warm-ups, 5 measurements, seed 42)%n",
            move, milliseconds[2]);
    }
}
