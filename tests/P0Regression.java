import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Field;

public class P0Regression {
    private static int failed;

    private static void verify(String name, boolean correct) {
        System.out.println((correct ? "PASS " : "FAIL ") + name);
        if (!correct) failed++;
    }

    private static String play(String input) {
        InputStream originalIn = System.in;
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
            System.setOut(output);
            System.setErr(output);
            try {
                Main.main(new String[0]);
            } catch (RuntimeException ex) {
                ex.printStackTrace(output);
            }
        } finally {
            System.setIn(originalIn);
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        ChessBoard fresh = new ChessBoard();
        fresh.initialize();
        boolean rejected = false;
        try {
            fresh.move("e1e2");
        } catch (IllegalMoveException expected) {
            rejected = true;
        }
        verify("board rejects moving onto friendly pawn", rejected && fresh.getPiece(7, 4) instanceof King);

        fresh.initialize();
        // Both versions use this array. Isolate the pawn so another piece cannot attack the test squares.
        Field cells = ChessBoard.class.getDeclaredField("board");
        cells.setAccessible(true);
        Piece[][] grid = (Piece[][]) cells.get(fresh);
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (!(grid[r][c] instanceof King) && (r != 1 || c != 0)) grid[r][c] = null;
            }
        }
        verify("black pawn attacks empty diagonal but not its empty forward square",
            fresh.isSquareAttacked(2, 1, false) && !fresh.isSquareAttacked(2, 0, false));

        fresh.initialize();
        for (String move : new String[]{"e2e4", "a7a6", "e4e5", "d7d5"}) fresh.move(move);
        verify("immediate en passant is generated", fresh.generateLegalMoves(true).stream()
            .anyMatch(move -> move.getFromR() == 3 && move.getFromC() == 4
                && move.getToR() == 2 && move.getToC() == 3));

        fresh.initialize();
        for (String move : new String[]{"h2h3", "a7a6", "h1h2", "a6a5", "h2h1"}) fresh.move(move);
        verify("copy preserves rook movement history", fresh.deepCopy().getPiece(7, 7).hasMoved());

        String setup = "2\n\n\n\n";
        verify("malformed menu recovers to a valid selection",
            play("banana\n" + setup).contains("Mode: Human vs Human"));
        verify("EOF exits without a stack trace", !play(setup).contains("Exception"));
        verify("fivefold repetition ends play automatically",
            play(setup + "g1f3\ng8f6\nf3g1\nf6g8\n".repeat(4)).contains("Fivefold repetition"));
        if (failed > 0) throw new AssertionError(failed + " regression failures");
    }
}
