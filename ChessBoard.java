import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ChessBoard {
    private static final String INITIAL_FEN =
        "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    private static final int WHITE_KING_SIDE = 1;
    private static final int WHITE_QUEEN_SIDE = 2;
    private static final int BLACK_KING_SIDE = 4;
    private static final int BLACK_QUEEN_SIDE = 8;
    private static final int[][] RAYS = {
        {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };
    private static final int[][] KNIGHT_JUMPS = {
        {2, 1}, {2, -1}, {-2, 1}, {-2, -1}, {1, 2}, {1, -2}, {-1, 2}, {-1, -2}
    };
    private static final Move.Promotion[] PROMOTIONS = Move.Promotion.values();

    private Piece[][] board;
    private final boolean castlingEnabled;
    private final boolean captureQueenWins;
    private boolean whiteToMove;
    private int castlingRights;
    private int enPassantRow;
    private int enPassantCol;
    private int halfmoveClock;
    private int fullmoveNumber;
    private Map<String, Integer> positionHistory;
    private String currentKey;
    private boolean hasRepeatedPosition;
    private GameOutcome outcome;

    public ChessBoard() {
        this(GameConfig.isCastlingEnabled(), GameConfig.isCaptureQueenWins());
        loadFen(INITIAL_FEN);
    }

    private ChessBoard(boolean castlingEnabled, boolean captureQueenWins) {
        this.castlingEnabled = castlingEnabled;
        this.captureQueenWins = captureQueenWins;
    }

    public void initialize() {
        loadFen(INITIAL_FEN);
    }

    static ChessBoard fromFen(String fen) {
        ChessBoard position = new ChessBoard(true, false);
        position.loadFen(fen);
        return position;
    }

    private void loadFen(String fen) {
        String[] fields = fen.trim().split("\\s+");
        if (fields.length != 6) throw new IllegalArgumentException("Expected six FEN fields");
        board = new Piece[8][8];
        String[] ranks = fields[0].split("/", -1);
        if (ranks.length != 8) throw new IllegalArgumentException("Expected eight ranks");
        int whiteKings = 0;
        int blackKings = 0;
        for (int r = 0; r < 8; r++) {
            int c = 0;
            for (char symbol : ranks[r].toCharArray()) {
                if (symbol >= '1' && symbol <= '8') {
                    c += symbol - '0';
                } else {
                    if (c >= 8) throw new IllegalArgumentException("Rank exceeds eight squares");
                    Piece piece = pieceFor(symbol);
                    if (piece instanceof King) {
                        if (piece.isWhite()) whiteKings++;
                        else blackKings++;
                    }
                    board[r][c++] = piece;
                }
            }
            if (c != 8) throw new IllegalArgumentException("Rank must have eight squares");
        }
        if (whiteKings != 1 || blackKings != 1) throw new IllegalArgumentException("Expected one king per side");
        whiteToMove = switch (fields[1]) {
            case "w" -> true;
            case "b" -> false;
            default -> throw new IllegalArgumentException("Invalid side to move");
        };
        if (!fields[2].matches("-|K?Q?k?q?")) throw new IllegalArgumentException("Invalid castling rights");
        castlingRights = 0;
        if (castlingEnabled) {
            if (fields[2].contains("K")) castlingRights |= WHITE_KING_SIDE;
            if (fields[2].contains("Q")) castlingRights |= WHITE_QUEEN_SIDE;
            if (fields[2].contains("k")) castlingRights |= BLACK_KING_SIDE;
            if (fields[2].contains("q")) castlingRights |= BLACK_QUEEN_SIDE;
            retainValidCastlingRights();
        }
        enPassantRow = enPassantCol = -1;
        if (!fields[3].equals("-")) {
            if (!fields[3].matches(whiteToMove ? "[a-h]6" : "[a-h]3")) {
                throw new IllegalArgumentException("Invalid en passant target");
            }
            enPassantRow = '8' - fields[3].charAt(1);
            enPassantCol = fields[3].charAt(0) - 'a';
        }
        halfmoveClock = Integer.parseInt(fields[4]);
        fullmoveNumber = Integer.parseInt(fields[5]);
        if (halfmoveClock < 0 || fullmoveNumber < 1) throw new IllegalArgumentException("Invalid move counters");
        outcome = null;
        positionHistory = new HashMap<>();
        hasRepeatedPosition = false;
        recordPosition();
    }

    private static Piece pieceFor(char symbol) {
        boolean white = Character.isUpperCase(symbol);
        return switch (Character.toLowerCase(symbol)) {
            case 'p' -> new Pawn(white);
            case 'n' -> new Knight(white);
            case 'b' -> new Bishop(white);
            case 'r' -> new Rook(white);
            case 'q' -> new Queen(white);
            case 'k' -> new King(white);
            default -> throw new IllegalArgumentException("Invalid piece: " + symbol);
        };
    }

    public Piece getPiece(int r, int c) {
        return inBounds(r, c) ? board[r][c] : null;
    }

    public boolean inBounds(int r, int c) {
        return r >= 0 && r < 8 && c >= 0 && c < 8;
    }

    boolean isWhiteToMove() { return whiteToMove; }
    int halfmoveClock() { return halfmoveClock; }
    int fullmoveNumber() { return fullmoveNumber; }

    public void printBoard(boolean colored) {
        System.out.println();
        for (int r = 0; r < 8; r++) {
            System.out.print((8 - r) + " ");
            for (int c = 0; c < 8; c++) {
                Piece piece = board[r][c];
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

    public void printBoard() {
        printBoard(true);
    }

    public Move move(String coordinates) throws IllegalMoveException {
        return makeMove(Move.parse(coordinates));
    }

    public Move makeMove(Move requested) throws IllegalMoveException {
        if (outcome() != null) throw new IllegalMoveException("The game has ended.");
        Move legal = requireLegalMove(requested);
        Move played = applyLegalMove(legal);
        adjudicateQueenCapture(played);
        return played;
    }

    private Move requireLegalMove(Move requested) throws IllegalMoveException {
        Piece piece = getPiece(requested.getFromR(), requested.getFromC());
        if (piece != null && piece.isWhite() == whiteToMove) {
            ChessBoard scratch = placementCopy();
            for (Move candidate : candidates(piece, requested.getFromR(), requested.getFromC())) {
                if (requested.matches(candidate) && isSafe(scratch, candidate, whiteToMove)) return candidate;
            }
        }
        throw new IllegalMoveException("Move not legal for the side to move.");
    }

    // Analysis branches use the same move validation. Automatic draws and game outcomes
    // do not truncate the legal move tree used by perft or the existing AI.
    ChessBoard afterMove(Move requested) throws IllegalMoveException {
        return branch(requested, false);
    }

    ChessBoard afterSearchMove(Move requested) throws IllegalMoveException {
        return branch(requested, true);
    }

    private ChessBoard branch(Move requested, boolean adjudicateVariant) throws IllegalMoveException {
        Move legal = requireLegalMove(requested);
        ChessBoard child = deepCopy();
        child.outcome = null;
        Move played = child.applyLegalMove(legal);
        if (adjudicateVariant) child.adjudicateQueenCapture(played);
        return child;
    }

    private void adjudicateQueenCapture(Move move) {
        if (captureQueenWins && move.getCaptured() instanceof Queen) {
            outcome = new GameOutcome(GameOutcome.Reason.QUEEN_CAPTURE, !whiteToMove);
        }
    }

    private Move applyLegalMove(Move move) {
        int fr = move.getFromR(), fc = move.getFromC(), tr = move.getToR(), tc = move.getToC();
        Piece moving = board[fr][fc];
        int captureRow = captureRow(move, moving);
        Piece captured = board[captureRow][tc];
        if (moving instanceof King) {
            castlingRights &= ~(right(moving.isWhite(), true) | right(moving.isWhite(), false));
            if (Math.abs(tc - fc) == 2) {
                int rookFrom = tc > fc ? 7 : 0;
                int rookTo = (fc + tc) / 2;
                board[fr][rookTo] = board[fr][rookFrom].afterMoving();
                board[fr][rookFrom] = null;
            }
        }
        if (moving instanceof Rook) removeRookRight(moving.isWhite(), fr, fc);
        if (captured instanceof Rook) removeRookRight(captured.isWhite(), captureRow, tc);

        board[captureRow][tc] = null;
        board[fr][fc] = null;
        board[tr][tc] = move.isPromotion()
            ? move.getPromotion().createPiece(moving.isWhite()).afterMoving() : moving.afterMoving();
        boolean doubleAdvance = moving instanceof Pawn && Math.abs(tr - fr) == 2;
        enPassantRow = doubleAdvance ? (fr + tr) / 2 : -1;
        enPassantCol = doubleAdvance ? fc : -1;
        halfmoveClock = moving instanceof Pawn || captured != null ? 0 : halfmoveClock + 1;
        if (!whiteToMove) fullmoveNumber++;
        whiteToMove = !whiteToMove;
        recordPosition();
        return move.withCapture(captured);
    }

    public List<Move> generateLegalMoves() {
        return generateLegalMoves(whiteToMove);
    }

    public List<Move> generateLegalMoves(boolean white) {
        List<Move> legal = new ArrayList<>();
        ChessBoard scratch = placementCopy();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece piece = board[r][c];
                if (piece == null || piece.isWhite() != white) continue;
                for (Move candidate : candidates(piece, r, c)) {
                    if (isSafe(scratch, candidate, white)) {
                        Piece captured = board[captureRow(candidate, piece)][candidate.getToC()];
                        legal.add(captured == null ? candidate : candidate.withCapture(captured));
                    }
                }
            }
        }
        return legal;
    }

    private List<Move> candidates(Piece piece, int r, int c) {
        List<Move> moves = piece.getPseudoLegalMoves(this, r, c);
        if (piece instanceof King) {
            if (canCastle(piece.isWhite(), r, c, true)) moves.add(new Move(r, c, r, 6));
            if (canCastle(piece.isWhite(), r, c, false)) moves.add(new Move(r, c, r, 2));
        }
        if (!(piece instanceof Pawn)) return moves;
        boolean white = piece.isWhite();
        if (canCaptureEnPassant(r, c, white)) moves.add(new Move(r, c, enPassantRow, enPassantCol));
        if (r != (white ? 1 : 6)) return moves;
        List<Move> promotions = new ArrayList<>();
        for (Move move : moves) {
            for (Move.Promotion choice : PROMOTIONS) {
                promotions.add(new Move(r, c, move.getToR(), move.getToC(), choice));
            }
        }
        return promotions;
    }

    private boolean canCaptureEnPassant(int r, int c, boolean white) {
        if (white != whiteToMove || enPassantRow != r + (white ? -1 : 1)
            || Math.abs(c - enPassantCol) != 1 || !inBounds(enPassantRow, enPassantCol)
            || board[enPassantRow][enPassantCol] != null) return false;
        Piece neighbor = board[r][enPassantCol];
        return neighbor instanceof Pawn && neighbor.isWhite() != white;
    }

    private int captureRow(Move move, Piece piece) {
        if (piece instanceof Pawn && move.getFromC() != move.getToC()
            && board[move.getToR()][move.getToC()] == null) return move.getFromR();
        return move.getToR();
    }

    private boolean isSafe(ChessBoard scratch, Move move, boolean white) {
        int fr = move.getFromR(), fc = move.getFromC(), tr = move.getToR(), tc = move.getToC();
        Piece moving = board[fr][fc];
        Piece target = board[tr][tc];
        if (target instanceof King || target != null && target.isWhite() == white) return false;
        int capturedRow = captureRow(move, moving);
        boolean castle = moving instanceof King && Math.abs(tc - fc) == 2;
        int rookFrom = tc > fc ? 7 : 0;
        int rookTo = (fc + tc) / 2;

        scratch.board[capturedRow][tc] = null;
        scratch.board[fr][fc] = null;
        scratch.board[tr][tc] = moving;
        if (castle) {
            scratch.board[fr][rookTo] = scratch.board[fr][rookFrom];
            scratch.board[fr][rookFrom] = null;
        }
        boolean safe = !scratch.isKingInCheck(white);
        if (castle) {
            scratch.board[fr][rookFrom] = board[fr][rookFrom];
            scratch.board[fr][rookTo] = board[fr][rookTo];
        }
        scratch.board[tr][tc] = target;
        scratch.board[capturedRow][tc] = board[capturedRow][tc];
        scratch.board[fr][fc] = moving;
        return safe;
    }

    public boolean isKingInCheck(boolean white) {
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece piece = board[r][c];
                if (piece instanceof King && piece.isWhite() == white) return isSquareAttacked(r, c, !white);
            }
        }
        throw new IllegalStateException("Position is missing a king");
    }

    public boolean isSquareAttacked(int r, int c, boolean byWhite) {
        if (!inBounds(r, c)) return false;
        int pawnRow = r + (byWhite ? 1 : -1);
        for (int dc = -1; dc <= 1; dc += 2) {
            Piece piece = getPiece(pawnRow, c + dc);
            if (piece instanceof Pawn && piece.isWhite() == byWhite) return true;
        }
        for (int[] jump : KNIGHT_JUMPS) {
            Piece piece = getPiece(r + jump[0], c + jump[1]);
            if (piece instanceof Knight && piece.isWhite() == byWhite) return true;
        }
        for (int i = 0; i < RAYS.length; i++) {
            int dr = RAYS[i][0], dc = RAYS[i][1];
            for (int rr = r + dr, cc = c + dc; inBounds(rr, cc); rr += dr, cc += dc) {
                Piece piece = board[rr][cc];
                if (piece == null) continue;
                if (piece.isWhite() == byWhite
                    && (piece instanceof Queen || (i < 4 ? piece instanceof Rook : piece instanceof Bishop)
                        || piece instanceof King && rr == r + dr && cc == c + dc)) return true;
                break;
            }
        }
        return false;
    }

    private boolean canCastle(boolean white, int r, int c, boolean kingSide) {
        if (r != homeRow(white) || c != 4 || (castlingRights & right(white, kingSide)) == 0) return false;
        int rookCol = kingSide ? 7 : 0;
        if (!homeRook(white, rookCol)) return false;
        int step = kingSide ? 1 : -1;
        for (int file = c + step; file != rookCol; file += step) {
            if (board[r][file] != null) return false;
        }
        if (isSquareAttacked(r, c, !white)) return false;
        // Test the transit square with the king off its original square.
        return isSafe(placementCopy(), new Move(r, c, r, c + step), white);
    }

    private boolean homeRook(boolean white, int col) {
        Piece rook = board[homeRow(white)][col];
        return rook instanceof Rook && rook.isWhite() == white;
    }

    private void retainValidCastlingRights() {
        for (boolean white : new boolean[]{true, false}) {
            Piece king = board[homeRow(white)][4];
            boolean homeKing = king instanceof King && king.isWhite() == white;
            if (!homeKing || !homeRook(white, 7)) castlingRights &= ~right(white, true);
            if (!homeKing || !homeRook(white, 0)) castlingRights &= ~right(white, false);
        }
    }

    private static int homeRow(boolean white) {
        return white ? 7 : 0;
    }

    private static int right(boolean white, boolean kingSide) {
        if (white) return kingSide ? WHITE_KING_SIDE : WHITE_QUEEN_SIDE;
        return kingSide ? BLACK_KING_SIDE : BLACK_QUEEN_SIDE;
    }

    private void removeRookRight(boolean white, int row, int col) {
        if (row == homeRow(white) && (col == 0 || col == 7)) castlingRights &= ~right(white, col == 7);
    }

    private ChessBoard placementCopy() {
        ChessBoard copy = new ChessBoard(castlingEnabled, captureQueenWins);
        copy.board = board.clone();
        for (int r = 0; r < 8; r++) copy.board[r] = board[r].clone();
        return copy;
    }

    public ChessBoard deepCopy() {
        ChessBoard copy = placementCopy();
        copy.whiteToMove = whiteToMove;
        copy.castlingRights = castlingRights;
        copy.enPassantRow = enPassantRow;
        copy.enPassantCol = enPassantCol;
        copy.halfmoveClock = halfmoveClock;
        copy.fullmoveNumber = fullmoveNumber;
        copy.positionHistory = new HashMap<>(positionHistory);
        copy.currentKey = currentKey;
        copy.hasRepeatedPosition = hasRepeatedPosition;
        copy.outcome = outcome;
        return copy;
    }

    String positionKey() {
        return currentKey;
    }

    private String computePositionKey() {
        StringBuilder key = new StringBuilder(70);
        for (Piece[] rank : board) {
            for (Piece piece : rank) key.append(piece == null ? '.' : piece.getSymbol());
        }
        key.append(whiteToMove ? 'w' : 'b').append(castlingRights);
        if (hasLegalEnPassant()) key.append(Move.coordToAlgebraic(enPassantRow, enPassantCol));
        return key.toString();
    }

    private boolean hasLegalEnPassant() {
        if (enPassantRow < 0) return false;
        int r = enPassantRow + (whiteToMove ? 1 : -1);
        for (int dc = -1; dc <= 1; dc += 2) {
            int c = enPassantCol + dc;
            Piece piece = getPiece(r, c);
            if (piece instanceof Pawn && piece.isWhite() == whiteToMove
                && canCaptureEnPassant(r, c, whiteToMove)
                && isSafe(placementCopy(), new Move(r, c, enPassantRow, enPassantCol), whiteToMove)) return true;
        }
        return false;
    }

    private void recordPosition() {
        currentKey = computePositionKey();
        if (positionHistory.merge(currentKey, 1, Integer::sum) == 2) hasRepeatedPosition = true;
    }

    int repetitionCount() {
        return positionHistory.getOrDefault(positionKey(), 0);
    }

    GameOutcome outcome() {
        if (outcome != null) return outcome;
        return outcome(generateLegalMoves());
    }

    GameOutcome outcome(List<Move> legalMoves) {
        if (outcome != null) return outcome;
        if (legalMoves.isEmpty()) {
            outcome = isKingInCheck(whiteToMove)
                ? new GameOutcome(GameOutcome.Reason.CHECKMATE, !whiteToMove)
                : new GameOutcome(GameOutcome.Reason.STALEMATE, null);
        } else if (isDeadPosition()) {
            outcome = new GameOutcome(GameOutcome.Reason.DEAD_POSITION, null);
        } else if (repetitionCount() >= 5) {
            outcome = new GameOutcome(GameOutcome.Reason.FIVEFOLD, null);
        } else if (halfmoveClock >= 150) {
            outcome = new GameOutcome(GameOutcome.Reason.SEVENTY_FIVE_MOVES, null);
        }
        return outcome;
    }

    boolean canClaimDrawNow() {
        return halfmoveClock >= 100 || repetitionCount() >= 3;
    }

    boolean mightClaimWithMove() {
        return halfmoveClock >= 99 || hasRepeatedPosition;
    }

    boolean claimDraw(Move intended) throws IllegalMoveException {
        if (outcome() != null) return false;
        ChessBoard position = intended == null ? this : afterMove(intended);
        if (position.repetitionCount() >= 3) {
            finish(GameOutcome.Reason.THREEFOLD_CLAIM, null);
        } else if (position.halfmoveClock >= 100) {
            finish(GameOutcome.Reason.FIFTY_MOVE_CLAIM, null);
        }
        return outcome != null;
    }

    void finish(GameOutcome.Reason reason, Boolean winner) {
        if (outcome == null) outcome = new GameOutcome(reason, winner);
    }

    private boolean isDeadPosition() {
        int knights = 0;
        int bishops = 0;
        int bishopColor = -1;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece piece = board[r][c];
                if (piece instanceof Knight) {
                    knights++;
                } else if (piece instanceof Bishop) {
                    int color = (r + c) % 2;
                    if (bishopColor >= 0 && bishopColor != color) return false;
                    bishopColor = color;
                    bishops++;
                } else if (piece != null && !(piece instanceof King)) {
                    return false;
                }
            }
        }
        return knights + bishops <= 1 || knights == 0;
    }

    boolean canPossiblyMate(boolean white) {
        if (isDeadPosition()) return false;
        int knights = 0;
        int bishopSquares = 0;
        boolean opponentHasNonKing = false;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece piece = board[r][c];
                if (piece == null || piece instanceof King) continue;
                if (piece.isWhite() != white) {
                    opponentHasNonKing = true;
                } else if (piece instanceof Knight) {
                    knights++;
                } else if (piece instanceof Bishop) {
                    bishopSquares |= 1 << ((r + c) % 2);
                } else {
                    return true;
                }
            }
        }
        int matingMaterial = knights + Integer.bitCount(bishopSquares);
        return matingMaterial >= 2 || matingMaterial == 1 && opponentHasNonKing;
    }
}
