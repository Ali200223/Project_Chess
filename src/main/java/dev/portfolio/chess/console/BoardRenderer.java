package dev.portfolio.chess.console;

import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.Piece;

public final class BoardRenderer {
    // A terminal column is usually about half a line tall.
    private static final int SQUARE_WIDTH = 6;
    private static final int SQUARE_HEIGHT = 3;
    private static final String LEFT_PAD = " ".repeat((SQUARE_WIDTH - 1) / 2);
    private static final String RIGHT_PAD = " ".repeat(SQUARE_WIDTH - LEFT_PAD.length() - 1);
    private static final String EMPTY_SQUARE = " ".repeat(SQUARE_WIDTH);

    private BoardRenderer() {}

    public static void print(ChessBoard position, boolean colored) {
        if (!colored || Boolean.getBoolean("chess.board.ascii")) {
            printAscii(position);
            return;
        }

        System.out.println();
        for (int row = 0; row < 8; row++) {
            for (int line = 0; line < SQUARE_HEIGHT; line++) {
                boolean middle = line == SQUARE_HEIGHT / 2;
                StringBuilder output = new StringBuilder(middle ? (8 - row) + " " : "  ");
                for (int file = 0; file < 8; file++) {
                    output.append((row + file) % 2 == 0 ? ConsoleColors.BOARD_CREAM : ConsoleColors.BOARD_GREEN);
                    Piece piece = position.getPiece(row, file);
                    if (middle && piece != null) {
                        output.append(LEFT_PAD)
                            .append(piece.isWhite() ? ConsoleColors.WHITE_PIECE : ConsoleColors.BLACK_PIECE)
                            .append(symbol(piece))
                            .append(RIGHT_PAD);
                    } else {
                        output.append(EMPTY_SQUARE);
                    }
                }
                System.out.println(output.append(ConsoleColors.RESET));
            }
        }

        StringBuilder labels = new StringBuilder("  ");
        for (char file = 'a'; file <= 'h'; file++) {
            labels.append(LEFT_PAD).append(file).append(RIGHT_PAD);
        }
        System.out.println(labels);
        System.out.println();
    }

    private static void printAscii(ChessBoard position) {
        System.out.println();
        for (int row = 0; row < 8; row++) {
            System.out.print((8 - row) + " ");
            for (int file = 0; file < 8; file++) {
                Piece piece = position.getPiece(row, file);
                System.out.print((piece == null ? "." : piece.getSymbol()) + " ");
            }
            System.out.println();
        }
        System.out.println("  a b c d e f g h\n");
    }

    private static String symbol(Piece piece) {
        return switch (piece.getSymbol()) {
            case 'K' -> "♔";
            case 'Q' -> "♕";
            case 'R' -> "♖";
            case 'B' -> "♗";
            case 'N' -> "♘";
            case 'P' -> "♙";
            case 'k' -> "♚";
            case 'q' -> "♛";
            case 'r' -> "♜";
            case 'b' -> "♝";
            case 'n' -> "♞";
            case 'p' -> "♟\uFE0E"; // Request the text glyph rather than emoji presentation.
            default -> String.valueOf(piece.getSymbol());
        };
    }
}
