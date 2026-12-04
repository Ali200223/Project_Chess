package dev.portfolio.chess.console;

import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.Piece;

public final class BoardRenderer {
    private BoardRenderer() {}

    public static void print(ChessBoard position, boolean colored) {
        System.out.println();
        for (int r = 0; r < 8; r++) {
            System.out.print((8 - r) + " ");
            for (int c = 0; c < 8; c++) {
                Piece piece = position.getPiece(r, c);
                if (!colored) {
                    System.out.print((piece == null ? "." : piece.getSymbol()) + " ");
                    continue;
                }
                String background = (r + c) % 2 == 0 ? ConsoleColors.BG_WHITE : ConsoleColors.BG_GRAY;
                String symbol = piece == null ? " "
                    : (piece.isWhite() ? ConsoleColors.PURPLE : ConsoleColors.CYAN) + piece.getSymbol();
                System.out.print(background + " " + symbol + " " + ConsoleColors.RESET);
            }
            System.out.println();
        }
        System.out.println(colored ? "   a  b  c  d  e  f  g  h\n" : "  a b c d e f g h\n");
    }

}
