package dev.portfolio.chess.ai.eval;

import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.Piece;
import dev.portfolio.chess.engine.piece.Pawn;

public final class PositionEvaluator {
    public record Weights(int pieceSquares, int mobility, int centre, int kingSafety,
                   int doubled, int isolated, int passed, int development) {
        public static final Weights MATERIAL = new Weights(0, 0, 0, 0, 0, 0, 0, 0);
        public static final Weights POSITIONAL = new Weights(1, 2, 8, 10, 14, 12, 12, 12);
    }

    private static final String TYPES = "pnbrqk";
    private static final int[] MATERIAL = {100, 320, 330, 500, 900, 0};
    private static final int[][] SQUARES = new int[6][64];
    private static final int[] ENDGAME_KING = new int[64];

    static {
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                int i = r * 8 + c;
                int centre = 7 - Math.abs(2 * r - 7) - Math.abs(2 * c - 7);
                SQUARES[0][i] = (6 - r) * 5 + centre * 2;
                SQUARES[1][i] = centre * 7;
                SQUARES[2][i] = centre * 4;
                SQUARES[3][i] = (r == 1 ? 18 : 0) + centre;
                SQUARES[4][i] = centre * 2;
                SQUARES[5][i] = -centre * 4 + (r == 7 && (c <= 2 || c >= 6) ? 18 : 0);
                ENDGAME_KING[i] = centre * 6;
            }
        }
    }

    private final Weights weights;

    public PositionEvaluator(Weights weights) {
        this.weights = weights;
    }

    public static int value(Piece piece) {
        return MATERIAL[type(piece)];
    }

    private static int type(Piece piece) {
        return TYPES.indexOf(Character.toLowerCase(piece.getSymbol()));
    }

    // Positive scores favour White. Search converts this to the side-to-move perspective.
    public int evaluate(ChessBoard board) {
        int score = 0;
        int phase = 0;
        int[][] pawns = weights.equals(Weights.MATERIAL) ? null : new int[2][8];
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece piece = board.getPiece(r, c);
                if (piece == null) continue;
                int type = type(piece);
                score += (piece.isWhite() ? 1 : -1) * MATERIAL[type];
                if (pawns == null) continue;
                if (type == 0) pawns[piece.isWhite() ? 0 : 1][c]++;
                else if (type < 5) phase += type == 4 ? 4 : type == 3 ? 2 : 1;
            }
        }
        if (pawns == null) return score;
        phase = Math.min(24, phase);
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece piece = board.getPiece(r, c);
                if (piece == null) continue;
                boolean white = piece.isWhite();
                int type = type(piece);
                int relativeRow = white ? r : 7 - r;
                int square = relativeRow * 8 + c;
                int squareScore = type == 5
                    ? (SQUARES[type][square] * phase + ENDGAME_KING[square] * (24 - phase)) / 24
                    : SQUARES[type][square];
                int local = weights.pieceSquares() * squareScore;
                if (type > 0 && type < 5 && weights.mobility() != 0) {
                    local += weights.mobility() * piece.getPseudoLegalMoves(board, r, c).size();
                }
                if ((type == 1 || type == 2) && relativeRow == 7) {
                    local -= weights.development() * phase / 24;
                }
                if (type == 0) {
                    int[] files = pawns[white ? 0 : 1];
                    if ((c == 0 || files[c - 1] == 0) && (c == 7 || files[c + 1] == 0)) {
                        local -= weights.isolated();
                    }
                    if (weights.passed() != 0 && isPassed(board, r, c, white)) {
                        local += weights.passed() * Math.max(0, 6 - relativeRow) * (48 - phase) / 24;
                    }
                }
                if (type == 5 && weights.kingSafety() != 0 && phase != 0) {
                    local += weights.kingSafety() * kingSafety(board, r, c, white) * phase / 24;
                }
                score += white ? local : -local;
            }
        }
        for (int c = 0; c < 8; c++) {
            score -= weights.doubled() * (Math.max(0, pawns[0][c] - 1) - Math.max(0, pawns[1][c] - 1));
        }
        if (weights.centre() != 0) {
            for (int r = 3; r <= 4; r++) {
                for (int c = 3; c <= 4; c++) {
                    if (board.isSquareAttacked(r, c, true)) score += weights.centre();
                    if (board.isSquareAttacked(r, c, false)) score -= weights.centre();
                }
            }
        }
        return score;
    }

    private static boolean isPassed(ChessBoard board, int r, int c, boolean white) {
        int step = white ? -1 : 1;
        for (int row = r + step; row >= 0 && row < 8; row += step) {
            for (int file = c - 1; file <= c + 1; file++) {
                Piece piece = board.getPiece(row, file);
                if (piece instanceof Pawn && piece.isWhite() != white) return false;
            }
        }
        return true;
    }

    private static int kingSafety(ChessBoard board, int r, int c, boolean white) {
        int score = 0;
        int forward = white ? -1 : 1;
        for (int file = c - 1; file <= c + 1; file++) {
            Piece piece = board.getPiece(r + forward, file);
            if (piece instanceof Pawn && piece.isWhite() == white) score++;
            if (board.isSquareAttacked(r + forward, file, !white)) score--;
            if (file != c && board.isSquareAttacked(r, file, !white)) score--;
        }
        return score;
    }
}
