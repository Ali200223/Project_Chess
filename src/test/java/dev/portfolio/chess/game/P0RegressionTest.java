package dev.portfolio.chess.game;

import dev.portfolio.chess.Main;
import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.IllegalMoveException;
import dev.portfolio.chess.engine.piece.King;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class P0RegressionTest {
    private static final String SETUP = "2\n\n\n\n";

    private static String play(String input) {
        InputStream originalIn = System.in;
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
            System.setOut(output);
            System.setErr(output);
            Main.main(new String[0]);
        } finally {
            System.setIn(originalIn);
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    void rejectsMovingOntoFriendlyPawn() {
        ChessBoard fresh = new ChessBoard();
        assertThrows(IllegalMoveException.class, () -> fresh.move("e1e2"));
        assertInstanceOf(King.class, fresh.getPiece(7, 4));
    }

    @Test
    void pawnAttacksEmptyDiagonalButNotForwardSquare() {
        ChessBoard fresh = ChessBoard.fromFen("4k3/p7/8/8/8/8/8/4K3 w - - 0 1");
        assertTrue(fresh.isSquareAttacked(2, 1, false));
        assertFalse(fresh.isSquareAttacked(2, 0, false));
    }

    @Test
    void generatesImmediateEnPassant() throws Exception {
        ChessBoard fresh = new ChessBoard();
        for (String move : new String[]{"e2e4", "a7a6", "e4e5", "d7d5"}) fresh.move(move);
        assertTrue(fresh.generateLegalMoves(true).stream().anyMatch(move -> move.getFromR() == 3
            && move.getFromC() == 4 && move.getToR() == 2 && move.getToC() == 3));
    }

    @Test
    void copyPreservesRookMovementHistory() throws Exception {
        ChessBoard fresh = new ChessBoard();
        for (String move : new String[]{"h2h3", "a7a6", "h1h2", "a6a5", "h2h1"}) fresh.move(move);
        assertTrue(fresh.deepCopy().getPiece(7, 7).hasMoved());
    }

    @Test
    void malformedMenuRecoversToValidSelection() {
        assertTrue(play("banana\n" + SETUP).contains("Mode: Human vs Human"));
    }

    @Test
    void eofExitsWithoutStackTrace() {
        assertFalse(play(SETUP).contains("Exception"));
    }

    @Test
    void fifthRepetitionEndsPlayAutomatically() {
        assertTrue(play(SETUP + "g1f3\ng8f6\nf3g1\nf6g8\n".repeat(4)).contains("Fivefold repetition"));
    }
}
