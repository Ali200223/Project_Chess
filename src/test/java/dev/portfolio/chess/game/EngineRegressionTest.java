package dev.portfolio.chess.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.portfolio.chess.config.GameConfig;
import dev.portfolio.chess.console.HumanPlayer;
import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.GameOutcome;
import dev.portfolio.chess.engine.IllegalMoveException;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.engine.Piece;
import dev.portfolio.chess.engine.piece.King;
import dev.portfolio.chess.engine.piece.Knight;
import dev.portfolio.chess.engine.piece.Pawn;
import dev.portfolio.chess.engine.piece.Queen;
import dev.portfolio.chess.engine.piece.Rook;
import dev.portfolio.chess.player.ComputerAI;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import java.util.Scanner;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public final class EngineRegressionTest {

    private static void check(boolean condition, String label) {
        assertTrue(condition, label);
    }

    private static ChessBoard fen(String position) {
        return ChessBoard.fromFen(position);
    }

    private static void play(ChessBoard position, String moves) throws Exception {
        for (String move : moves.split(" ")) position.move(move);
    }

    private static Move legal(ChessBoard position, String coordinates) throws Exception {
        return HumanPlayer.legalSelection(Move.parse(coordinates), position.generateLegalMoves());
    }

    private static void rejects(ChessBoard position, String input) throws Exception {
        String key = position.positionKey();
        try {
            position.move(input);
            throw new AssertionError("Unexpectedly accepted " + input);
        } catch (IllegalMoveException expected) {
            check(position.positionKey().equals(key), "Rejected move changed the position: " + input);
        }
    }

    private static void outcome(ChessBoard board, GameOutcome.Reason reason, Boolean winner) {
        check(new GameOutcome(reason, winner).equals(board.outcome()), "Expected " + reason + ", got " + board.outcome());
    }

    @Test
    void legalityAndCheck() throws Exception {
        ChessBoard start = new ChessBoard();
        check(start.fullmoveNumber() == 1 && start.halfmoveClock() == 0 && start.isWhiteToMove(), "Start counters");
        rejects(start, "e7e5");
        rejects(start, "e1e2");
        rejects(start, "a1a3");
        rejects(start, "e2e5");
        rejects(start, "e2e4n");
        rejects(start, "i3e4");
        ChessBoard pin = fen("k3r3/8/8/8/8/8/4R3/4K3 w - - 0 1");
        rejects(pin, "e2d2");
        check(legal(pin, "e2e3") != null, "Pinned rook may move along pin");
        ChessBoard doubleCheck = fen("k3r3/8/8/8/1b6/8/R7/4K3 w - - 0 1");
        check(doubleCheck.isKingInCheck(true) && !doubleCheck.generateLegalMoves().isEmpty()
            && doubleCheck.generateLegalMoves().stream().allMatch(m -> m.getFromR() == 7 && m.getFromC() == 4),
            "Only king moves answer double check");
        rejects(doubleCheck, "e1d2");
        rejects(doubleCheck, "a2e2");
        ChessBoard discovered = fen("4k3/8/8/8/8/8/4N3/K3R3 w - - 0 1");
        check(!discovered.isKingInCheck(false), "Line is initially blocked");
        discovered.move("e2g3");
        check(discovered.isKingInCheck(false), "Knight move discovers rook check");

        ChessBoard kingCapture = fen("4k3/4R3/8/8/8/8/8/K7 w - - 0 1");
        rejects(kingCapture, "e7e8");
        ChessBoard kings = fen("8/8/8/4k3/8/4K3/8/R7 w - - 0 1");
        rejects(kings, "e3e4");
        play(start, "f2f3 e7e5 g2g4 d8h4");
        outcome(start, GameOutcome.Reason.CHECKMATE, false);
        rejects(start, "g4g5");
    }

    @Test
    void castling() throws Exception {
        for (boolean white : new boolean[]{true, false}) {
            for (boolean kingSide : new boolean[]{true, false}) {
                int row = white ? 7 : 0;
                String rank = white ? "1" : "8";
                ChessBoard board = fen("r3k2r/8/8/8/8/8/8/R3K2R " + (white ? "w" : "b") + " KQkq - 0 1");
                board.move("e" + rank + (kingSide ? "g" : "c") + rank);
                check(board.getPiece(row, kingSide ? 6 : 2) instanceof King
                    && board.getPiece(row, kingSide ? 5 : 3) instanceof Rook
                    && board.getPiece(row, kingSide ? 7 : 0) == null, "Castle relocates both pieces");
            }
        }
        rejects(fen("k7/8/8/8/8/8/4p3/4K2R w K - 0 1"), "e1g1");
        rejects(fen("k3r3/8/8/8/8/8/8/4K2R w K - 0 1"), "e1g1");
        rejects(fen("k5r1/8/8/8/8/8/8/4K2R w K - 0 1"), "e1g1");
        rejects(fen("k7/8/8/8/8/8/8/RN2K3 w Q - 0 1"), "e1c1");
        rejects(fen("k7/8/8/8/8/8/8/4K2r w K - 0 1"), "e1g1");
        rejects(fen("k7/8/8/8/8/8/4K3/7R w K - 0 1"), "e2g2");

        ChessBoard rookMoved = fen("1k6/8/8/8/8/8/8/4K2R w K - 0 1");
        play(rookMoved, "h1h2 b8a8 h2h1 a8b8");
        rejects(rookMoved, "e1g1");
        ChessBoard copy = rookMoved.deepCopy();
        rejects(copy, "e1g1");
        check(copy.getPiece(7, 7).hasMoved(), "Copied rook has moved");
        ChessBoard kingMoved = fen("1k6/8/8/8/8/8/8/4K2R w K - 0 1");
        play(kingMoved, "e1f1 b8a8 f1e1 a8b8");
        rejects(kingMoved.deepCopy(), "e1g1");
        ChessBoard capturedRook = fen("r3k3/8/8/8/8/8/8/R3K3 w q - 0 1");
        capturedRook.move("a1a8");
        check(capturedRook.positionKey().endsWith("b0"), "Home rook capture revokes right");

        GameConfig.setCastlingEnabled(false);
        try {
            ChessBoard custom = ChessBoard.configured(false, false);
            play(custom, "g1f3 a7a6 e2e4 a6a5 f1e2 b7b6");
            rejects(custom.deepCopy(), "e1g1");
        } finally {
            GameConfig.reset();
        }
    }

    @Test
    void enPassantAndCopy() throws Exception {
        ChessBoard board = new ChessBoard();
        play(board, "e2e4 a7a6 e4e5 d7d5");
        Move request = Move.parse("e5d6");
        String before = board.positionKey();
        ChessBoard copy = board.afterMove(request);
        check(board.positionKey().equals(before) && board.isWhiteToMove() && board.fullmoveNumber() == 3
            && board.halfmoveClock() == 0 && request.getCaptured() == null, "Simulation preserves parent and request");
        check(copy.getPiece(2, 3) instanceof Pawn && copy.getPiece(3, 3) == null && !copy.isWhiteToMove()
            && copy.fullmoveNumber() == 3, "White en passant on child");
        Move generated = legal(board, "e5d6");
        Piece originalCapture = generated.getCaptured();
        board.afterMove(generated);
        check(originalCapture instanceof Pawn && originalCapture == generated.getCaptured(), "Generated move metadata stable");
        Move result = board.makeMove(request);
        check(result.getCaptured() instanceof Pawn && request.getCaptured() == null && board.getPiece(3, 3) == null,
            "White en passant result retains captured pawn");

        ChessBoard black = fen("4k3/8/8/8/3p4/8/4P3/4K3 w - - 0 1");
        black.move("e2e4");
        check(black.move("d4e3").getCaptured() instanceof Pawn && black.getPiece(4, 4) == null
            && black.getPiece(5, 4) instanceof Pawn && black.fullmoveNumber() == 2, "Black en passant");
        ChessBoard expired = fen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2");
        play(expired, "e1f1 e8f8");
        rejects(expired, "e5d6");
        ChessBoard pinned = fen("k3r3/8/8/3pP3/8/8/8/4K3 w - d6 0 2");
        rejects(pinned, "e5d6");
        check(pinned.positionKey().equals(fen("k3r3/8/8/3pP3/8/8/8/4K3 w - - 0 2").positionKey()),
            "Pinned en passant target does not change repetition identity");
        ChessBoard horizontal = fen("k7/8/8/r4pPK/8/8/8/8 w - f6 0 1");
        rejects(horizontal, "g5f6");
        check(!fen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2").positionKey()
            .equals(fen("4k3/8/8/3pP3/8/8/8/4K3 w - - 0 2").positionKey()), "Legal target distinguishes repetition");
    }

    @Test
    void promotion() throws Exception {
        for (boolean white : new boolean[]{true, false}) {
            for (boolean capture : new boolean[]{true, false}) {
                for (String suffix : List.of("q", "r", "b", "n")) {
                    ChessBoard position = white
                        ? fen("1r5k/P7/8/8/8/8/8/4K3 w - - 0 1")
                        : fen("4k3/8/8/8/8/8/p7/1R5K b - - 0 1");
                    String coordinates = (white ? "a7" : "a2") + (capture ? "b" : "a")
                        + (white ? "8" : "1") + suffix;
                    Move result = position.move(coordinates);
                    Piece promoted = position.getPiece(white ? 0 : 7, capture ? 1 : 0);
                    check(result.isPromotion() && promoted.isWhite() == white
                        && Character.toLowerCase(promoted.getSymbol()) == suffix.charAt(0)
                        && (result.getCaptured() instanceof Rook) == capture, "Promotion " + coordinates);
                }
            }
        }
        ChessBoard position = fen("7k/P7/8/8/8/8/8/4K3 w - - 0 1");
        check(position.generateLegalMoves().stream().filter(Move::isPromotion).count() == 4,
            "Search generates all promotions");
        position.move("a7a8");
        check(position.getPiece(0, 0) instanceof Queen, "Four-character queen shortcut");
    }

    @Test
    void draws() throws Exception {
        String cycle = "g1f3 g8f6 f3g1 f6g8";
        ChessBoard current = new ChessBoard();
        check(!current.claimDraw(null), "Initial position is not claimable");
        play(current, cycle + " " + cycle);
        check(current.repetitionCount() == 3 && current.claimDraw(null), "Current threefold claim");
        outcome(current, GameOutcome.Reason.THREEFOLD_CLAIM, null);
        ChessBoard prospective = new ChessBoard();
        play(prospective, cycle + " g1f3 g8f6 f3g1");
        String key = prospective.positionKey();
        check(prospective.claimDraw(Move.parse("f6g8")) && key.equals(prospective.positionKey())
            && !prospective.isWhiteToMove(), "Intended threefold claim does not play the move");
        outcome(prospective, GameOutcome.Reason.THREEFOLD_CLAIM, null);
        ChessBoard auto = new ChessBoard();
        play(auto, (cycle + " ").repeat(4).trim());
        outcome(auto, GameOutcome.Reason.FIVEFOLD, null);
        rejects(auto, "e2e4");
        check(Perft.count(auto, 2) == 400 && Perft.divide(auto, 2).get("e2e4") == 20,
            "Perft ignores repetition outcome and divide counts individual root move");

        ChessBoard rights = fen("1k6/8/8/8/8/8/8/4K2R w K - 0 1");
        String initial = rights.positionKey();
        play(rights, "h1h2 b8a8 h2h1 a8b8");
        check(rights.repetitionCount() == 1 && !initial.equals(rights.positionKey()), "Castling rights distinguish repetition");
        check(!fen("1k6/8/8/8/8/8/8/4K2R w - - 0 1").positionKey()
            .equals(fen("1k6/8/8/8/8/8/8/4K2R b - - 0 1").positionKey()), "Turn distinguishes repetition");

        ChessBoard fifty = fen("7k/8/8/8/8/8/8/R3K3 w - - 100 51");
        check(fifty.claimDraw(null), "Claim after fifty moves");
        outcome(fifty, GameOutcome.Reason.FIFTY_MOVE_CLAIM, null);
        ChessBoard intended = fen("7k/8/8/8/8/8/8/R3K3 w - - 99 50");
        check(!intended.claimDraw(null) && intended.claimDraw(Move.parse("a1a2"))
            && intended.halfmoveClock() == 99 && intended.getPiece(7, 0) instanceof Rook, "Intended fifty-move claim");
        ChessBoard seventyFive = fen("7k/8/8/8/8/8/8/R3K3 w - - 149 75");
        seventyFive.move("a1a2");
        outcome(seventyFive, GameOutcome.Reason.SEVENTY_FIVE_MOVES, null);
        check(Perft.count(seventyFive, 2) > 0, "Perft ignores move-count outcome");
        ChessBoard pawn = fen("7k/8/8/8/8/8/4P3/4K3 w - - 99 50");
        check(!pawn.claimDraw(Move.parse("e2e4")), "Pawn move cannot complete fifty-move claim");
        pawn.move("e2e4");
        check(pawn.halfmoveClock() == 0, "Pawn resets counter");
        ChessBoard capture = fen("7k/8/8/8/8/8/p7/R3K3 w - - 149 75");
        capture.move("a1a2");
        check(capture.halfmoveClock() == 0 && capture.outcome() == null, "Capture resets counter");

        ChessBoard mate = fen("k7/8/1QK5/8/8/8/8/8 w - - 149 75");
        mate.move("b6b7");
        outcome(mate, GameOutcome.Reason.CHECKMATE, true);
        outcome(fen("k7/8/1QK5/8/8/8/8/8 b - - 0 1"), GameOutcome.Reason.STALEMATE, null);
        for (String material : List.of("7k/8/8/8/8/8/8/4K3", "7k/8/8/8/8/8/8/2B1K3",
            "7k/8/8/8/8/8/8/1N2K3", "5b1k/8/8/8/8/8/8/2B1K3")) {
            outcome(fen(material + " w - - 0 1"), GameOutcome.Reason.DEAD_POSITION, null);
        }
        check(fen("6bk/8/8/8/8/8/8/2B1K3 w - - 0 1").outcome() == null, "Opposite-colour bishops may mate");
        check(fen("7k/8/8/8/8/8/8/NN2K3 w - - 0 1").outcome() == null, "Two knights may mate");
    }

    private static String timedGame(ChessBoard board, List<String> lines, long... elapsedMs) {
        AtomicLong time = new AtomicLong();
        Readable input = new Readable() {
            private int index;

            @Override
            public int read(CharBuffer buffer) {
                if (index == lines.size()) return -1;
                time.addAndGet(TimeUnit.MILLISECONDS.toNanos(elapsedMs[index]));
                String line = lines.get(index++) + "\n";
                buffer.put(line);
                return line.length();
            }
        };
        try (Scanner scanner = new Scanner(input)) {
            Game game = new Game(scanner, time::get);
            PrintStream original = System.out;
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
                System.setOut(output);
                game.play(board, new HumanPlayer(true, scanner), new HumanPlayer(false, scanner),
                    new BlitzClock(1000, time::get));
            } finally {
                System.setOut(original);
            }
            return bytes.toString(StandardCharsets.UTF_8);
        }
    }

    @Test
    void clockAndCommands() throws Exception {
        ChessBoard late = new ChessBoard();
        String output = timedGame(late, List.of("bad", "e2e4"), 700, 300);
        check(output.contains("Illegal move:") && late.getPiece(6, 4) instanceof Pawn
            && late.isWhiteToMove(), "Illegal retry consumed time; move at deadline rejected before mutation");
        outcome(late, GameOutcome.Reason.TIMEOUT, false);
        ChessBoard drawOnTime = fen("7k/8/8/8/8/8/8/R3K3 w - - 0 1");
        timedGame(drawOnTime, List.of("a1a2"), 1001);
        outcome(drawOnTime, GameOutcome.Reason.TIMEOUT_DRAW, null);
        ChessBoard drawSameBishops = fen("7k/8/8/8/8/8/8/2B1KB2 b - - 0 1");
        check(drawSameBishops.canPossiblyMate(true), "Bishops on both colours can mate");
        ChessBoard agreement = new ChessBoard();
        timedGame(agreement, List.of("offer", "e2e4", "accept"), 10, 10, 10);
        outcome(agreement, GameOutcome.Reason.AGREEMENT, null);
        rejects(agreement, "e7e5");
        ChessBoard resign = new ChessBoard();
        timedGame(resign, List.of("resign"), 10);
        outcome(resign, GameOutcome.Reason.RESIGNATION, false);
        ChessBoard quit = new ChessBoard();
        timedGame(quit, List.of("quit"), 10);
        outcome(quit, GameOutcome.Reason.ABANDONED, null);
        rejects(quit, "e2e4");
    }

    @Test
    void computerCompatibility() throws Exception {
        Path directory = Files.createTempDirectory("chess-ai-regression-");
        try {
            for (GameConfig.AIDifficulty difficulty : GameConfig.AIDifficulty.values()) {
                ChessBoard board = fen("3qk3/8/8/3R4/2P5/8/8/4K3 b - - 0 1");
                Path weights = directory.resolve(difficulty + ".properties");
                ComputerAI ai = new ComputerAI(false, weights.toString(), difficulty);
                var random = ComputerAI.class.getDeclaredField("rnd");
                random.setAccessible(true);
                random.set(ai, new Random() {
                    @Override public double nextDouble() { return 0.99; }
                    @Override public double nextGaussian() { return 0; }
                });
                Move selected = ai.selectMove(board, board.generateLegalMoves());
                boolean hard = difficulty == GameConfig.AIDifficulty.HARD;
                check((hard ? "d8c8" : "d8d5").equals(selected.coordinates()),
                    difficulty + " preserves expected lookahead in the P0 fixture");
                Piece moving = board.getPiece(selected.getFromR(), selected.getFromC());
                ai.recordPlayedMove(board.makeMove(selected), moving);
                ai.gameOver(1);
                Properties saved = new Properties();
                try (var reader = Files.newBufferedReader(weights)) {
                    saved.load(reader);
                }
                check(saved.size() == 1 && Double.parseDouble(saved.getProperty(selected.toKey(moving)))
                    == (hard ? 0.7 : difficulty == GameConfig.AIDifficulty.EASY ? 0.3 : 0.5),
                    difficulty + " preserves its outcome update");
            }
        } finally {
            for (GameConfig.AIDifficulty difficulty : GameConfig.AIDifficulty.values()) {
                Files.deleteIfExists(directory.resolve(difficulty + ".properties"));
            }
            Files.delete(directory);
        }
    }

}
