package dev.portfolio.chess.engine;

import dev.portfolio.chess.engine.piece.Bishop;
import dev.portfolio.chess.engine.piece.Knight;
import dev.portfolio.chess.engine.piece.Queen;
import dev.portfolio.chess.engine.piece.Rook;

import java.util.Locale;

public final class Move {
    public enum Promotion {
        QUEEN('q'), ROOK('r'), BISHOP('b'), KNIGHT('n');

        private final char symbol;

        Promotion(char symbol) {
            this.symbol = symbol;
        }

        Piece createPiece(boolean white) {
            return switch (this) {
                case QUEEN -> new Queen(white);
                case ROOK -> new Rook(white);
                case BISHOP -> new Bishop(white);
                case KNIGHT -> new Knight(white);
            };
        }
    }

    private final int fromR, fromC, toR, toC;
    private final Promotion promotion;
    private final Piece captured;

    public Move(int fromR, int fromC, int toR, int toC) {
        this(fromR, fromC, toR, toC, null);
    }

    public Move(int fromR, int fromC, int toR, int toC, Promotion promotion) {
        this(fromR, fromC, toR, toC, promotion, null);
    }

    private Move(int fromR, int fromC, int toR, int toC, Promotion promotion, Piece captured) {
        this.fromR = fromR;
        this.fromC = fromC;
        this.toR = toR;
        this.toC = toC;
        this.promotion = promotion;
        this.captured = captured;
    }

    public static Move parse(String input) throws IllegalMoveException {
        String coordinate = input.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        if (!coordinate.matches("[a-h][1-8][a-h][1-8][qrbn]?")) {
            throw new IllegalMoveException("Use coordinates such as e2e4 or a7a8n.");
        }
        Promotion choice = null;
        if (coordinate.length() == 5) {
            for (Promotion candidate : Promotion.values()) {
                if (candidate.symbol == coordinate.charAt(4)) choice = candidate;
            }
        }
        return new Move('8' - coordinate.charAt(1), coordinate.charAt(0) - 'a',
                        '8' - coordinate.charAt(3), coordinate.charAt(2) - 'a', choice);
    }

    public int getFromR() { return fromR; }
    public int getFromC() { return fromC; }
    public int getToR() { return toR; }
    public int getToC() { return toC; }
    public boolean isPromotion() { return promotion != null; }
    public Promotion getPromotion() { return promotion; }
    public Piece getCaptured() { return captured; }

    public Piece getPromotionPiece() {
        return promotion == null ? null : promotion.createPiece(toR == 0);
    }

    Move withCapture(Piece piece) {
        return new Move(fromR, fromC, toR, toC, promotion, piece);
    }

    public boolean matches(Move candidate) {
        return fromR == candidate.fromR && fromC == candidate.fromC
            && toR == candidate.toR && toC == candidate.toC
            && (promotion == candidate.promotion
                || promotion == null && candidate.promotion == Promotion.QUEEN);
    }

    public String coordinates() {
        return coordToAlgebraic(fromR, fromC) + coordToAlgebraic(toR, toC)
            + (promotion == null ? "" : String.valueOf(promotion.symbol));
    }

    @Override
    public String toString() {
        return coordToAlgebraic(fromR, fromC) + "-" + coordToAlgebraic(toR, toC)
            + (promotion == null ? "" : "=" + Character.toUpperCase(promotion.symbol));
    }

    public static String coordToAlgebraic(int r, int c) {
        return "" + (char) ('a' + c) + (8 - r);
    }

    public String toKey(Piece moved) {
        // Keep the existing keys for ordinary moves and the original queen promotion.
        String suffix = promotion == null || promotion == Promotion.QUEEN
            ? "" : String.valueOf(promotion.symbol);
        return coordToAlgebraic(fromR, fromC) + coordToAlgebraic(toR, toC) + suffix
            + "_" + moved.getClass().getSimpleName() + "_" + (moved.isWhite() ? "W" : "B");
    }
}
