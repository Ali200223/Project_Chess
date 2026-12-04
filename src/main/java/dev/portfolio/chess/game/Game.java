package dev.portfolio.chess.game;

import dev.portfolio.chess.ai.adapt.AdaptiveWeights;
import dev.portfolio.chess.ai.eval.PositionEvaluator;
import dev.portfolio.chess.ai.search.ChessSearch;
import dev.portfolio.chess.ai.search.SearchConfig;
import dev.portfolio.chess.ai.search.SearchResult;
import dev.portfolio.chess.config.GameConfig;
import dev.portfolio.chess.console.BoardRenderer;
import dev.portfolio.chess.console.HumanPlayer;
import dev.portfolio.chess.console.RuleEditor;
import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.GameOutcome;
import dev.portfolio.chess.engine.IllegalMoveException;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.engine.Piece;
import dev.portfolio.chess.engine.piece.Bishop;
import dev.portfolio.chess.engine.piece.Knight;
import dev.portfolio.chess.engine.piece.Pawn;
import dev.portfolio.chess.engine.piece.Queen;
import dev.portfolio.chess.engine.piece.Rook;
import dev.portfolio.chess.player.AdvancedPlayer;
import dev.portfolio.chess.player.ComputerAI;
import dev.portfolio.chess.player.PlayerInterface;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;

public class Game {
    private final Scanner scanner;
    private final LongSupplier nanoTime;
    private ChessBoard board;
    private PlayerInterface whitePlayer;
    private PlayerInterface blackPlayer;
    private BlitzClock clock;
    private int whiteScore;
    private int blackScore;
    private boolean offerOnMove;
    private boolean offerPending;

    public Game() {
        this(new Scanner(System.in), System::nanoTime);
    }

    Game(Scanner scanner, LongSupplier nanoTime) {
        this.scanner = scanner;
        this.nanoTime = nanoTime;
    }

    public void start() {
        String mode = RuleEditor.readChoice(scanner,
            "Select game mode:\n1. Human vs Legacy Computer\n2. Human vs Human"
                + "\n3. Human White vs Advanced Computer\n4. Human Black vs Advanced Computer",
            null, "1", "2", "3", "4");
        if (mode == null || !RuleEditor.configure(scanner, !mode.equals("2"))) {
            System.out.println("Game ended.");
            return;
        }

        boolean vsAI = !mode.equals("2");
        board = ChessBoard.configured(GameConfig.isCastlingEnabled(), GameConfig.isCaptureQueenWins());
        whitePlayer = new HumanPlayer(true, scanner);
        blackPlayer = new HumanPlayer(false, scanner);
        switch (mode) {
            case "1" -> blackPlayer = new ComputerAI(false, weightsPath(), GameConfig.getAIDifficulty());
            case "3" -> blackPlayer = advancedPlayer(false);
            case "4" -> whitePlayer = advancedPlayer(true);
            default -> { }
        }
        if (GameConfig.getGameMode() == GameConfig.GameMode.BLITZ) {
            clock = new BlitzClock(GameConfig.getBlitzTimeMs(), nanoTime);
        }

        System.out.println("=== Simple OOP Chess ===");
        System.out.println("Mode: " + (vsAI ? "Human vs Computer" : "Human vs Human"));
        System.out.println("Commands: quit, resign, claim [move]" + (vsAI ? "." : ", offer, accept."));
        BoardRenderer.print(board, true);
        play();
    }

    // Same turn loop for interactive sessions and targeted position fixtures.
    void play(ChessBoard position, PlayerInterface white, PlayerInterface black, BlitzClock timer) {
        board = position;
        whitePlayer = white;
        blackPlayer = black;
        clock = timer;
        play();
    }

    private void play() {
        while (board.outcome() == null) {
            boolean white = board.isWhiteToMove();
            PlayerInterface player = white ? whitePlayer : blackPlayer;
            List<Move> legalMoves = board.generateLegalMoves();
            System.out.println(color(white) + "'s turn.");
            if (clock != null) {
                clock.startTurn(white);
                printTime();
            }
            takeTurn(player, white, legalMoves);
        }
        GameOutcome result = board.outcome();
        report(result);
        if (result.reason() != GameOutcome.Reason.ABANDONED) {
            reward(whitePlayer, result);
            reward(blackPlayer, result);
        }
        System.out.println("Game ended.");
    }

    private void takeTurn(PlayerInterface player, boolean white, List<Move> legalMoves) {
        while (board.outcome() == null && !flagFell(white)) {
            try {
                Move chosen;
                if (player instanceof HumanPlayer human) {
                    String input = human.readInput();
                    if (flagFell(white)) return;
                    if (input == null || input.equalsIgnoreCase("quit")) {
                        board.abandon();
                        return;
                    }
                    if (handleCommand(input)) continue;
                    chosen = Move.parse(input);
                } else if (player instanceof AdvancedPlayer advanced) {
                    SearchResult result = advanced.choose(board, clock == null ? Long.MAX_VALUE : clock.timeLeft(white));
                    if (flagFell(white)) return;
                    System.out.printf("Advanced AI: %s, depth %d, score %d, %,d nodes%n",
                        result.action(), result.depth(), result.score(), result.nodes());
                    if (result.drawClaim()) {
                        if (flagFell(white)) return;
                        if (!board.claimDraw(result.move())) throw new IllegalStateException("Search returned an invalid draw claim");
                        return;
                    }
                    chosen = result.move();
                } else {
                    chosen = player.selectMove(board, legalMoves);
                    if (flagFell(white)) return;
                    if (chosen == null) {
                        board.abandon();
                        return;
                    }
                }
                chosen = HumanPlayer.legalSelection(chosen, legalMoves);
                if (clock != null && !clock.completeTurn(white)) {
                    board.flagFall();
                    return;
                }
                Piece moving = board.getPiece(chosen.getFromR(), chosen.getFromC());
                AdvancedPlayer advanced = player instanceof AdvancedPlayer ai && ai.adapts() ? ai : null;
                String before = advanced == null ? null : board.positionKey();
                Move played = board.makeMove(chosen);
                if (player instanceof ComputerAI ai) ai.recordPlayedMove(played, moving);
                if (advanced != null) advanced.recordPlayedMove(before, played);
                if (played.getCaptured() != null) {
                    int points = pieceValue(played.getCaptured());
                    if (white) whiteScore += points;
                    else blackScore += points;
                }
                offerPending = offerOnMove;
                offerOnMove = false;
                if (offerPending && board.outcome() == null) {
                    System.out.println(color(white) + " offers a draw. Type accept or play a move.");
                }
                BoardRenderer.print(board, true);
                System.out.println("White score: " + whiteScore + " | Black score: " + blackScore);
                if (board.isKingInCheck(!white)) System.out.println(color(!white) + " is in check.");
                return;
            } catch (IllegalMoveException ex) {
                if (flagFell(white)) return;
                System.out.println("Illegal move: " + ex.getMessage());
                if (clock != null) printTime();
            } catch (Exception ex) {
                System.out.println("Game interrupted: " + ex.getMessage());
                board.abandon();
            }
        }
    }

    private boolean handleCommand(String input) throws IllegalMoveException {
        String[] parts = input.toLowerCase(Locale.ROOT).split("\\s+", 2);
        switch (parts[0]) {
            case "resign" -> board.resign();
            case "claim" -> {
                Move intended = parts.length == 2 ? Move.parse(parts[1]) : null;
                if (!board.claimDraw(intended)) System.out.println("No valid draw claim.");
            }
            case "offer" -> {
                if (whitePlayer instanceof HumanPlayer && blackPlayer instanceof HumanPlayer) {
                    offerOnMove = true;
                    System.out.println("The draw offer will accompany your next legal move.");
                } else {
                    System.out.println("Draw offers are available in human vs human mode.");
                }
            }
            case "accept" -> {
                if (offerPending) board.agreeDraw();
                else System.out.println("There is no draw offer to accept.");
            }
            default -> { return false; }
        }
        return true;
    }

    private boolean flagFell(boolean white) {
        if (clock == null || !clock.expired(white)) return false;
        board.flagFall();
        return true;
    }

    private void printTime() {
        System.out.printf("Time Left => White: %.3fs Black: %.3fs%n",
            clock.timeLeft(true) / 1e9, clock.timeLeft(false) / 1e9);
    }

    private static void report(GameOutcome result) {
        Boolean winner = result.whiteWinner();
        String winnerName = winner == null ? "" : color(winner);
        String message = switch (result.reason()) {
            case CHECKMATE -> winnerName + " wins by checkmate.";
            case STALEMATE -> "Stalemate.";
            case DEAD_POSITION -> "Draw by dead position.";
            case FIVEFOLD -> "Fivefold repetition. Draw.";
            case SEVENTY_FIVE_MOVES -> "Draw by the seventy-five-move rule.";
            case THREEFOLD_CLAIM -> "Draw claimed by threefold repetition.";
            case FIFTY_MOVE_CLAIM -> "Draw claimed by the fifty-move rule.";
            case AGREEMENT -> "Draw by agreement.";
            case QUEEN_CAPTURE -> winnerName + " wins by capturing the queen!";
            case TIMEOUT -> color(!winner) + "'s time is up! " + winnerName + " wins!";
            case TIMEOUT_DRAW -> "Draw on timeout because the opponent cannot mate.";
            case RESIGNATION -> winnerName + " wins by resignation.";
            case ABANDONED -> "Game abandoned.";
        };
        System.out.println(message);
    }

    private static String color(boolean white) {
        return white ? "White" : "Black";
    }

    private static int pieceValue(Piece piece) {
        if (piece instanceof Pawn) return 1;
        if (piece instanceof Knight || piece instanceof Bishop) return 3;
        if (piece instanceof Rook) return 5;
        if (piece instanceof Queen) return 9;
        return 0;
    }

    private AdvancedPlayer advancedPlayer(boolean white) {
        long seed = Long.getLong("chess.seed", ThreadLocalRandom.current().nextLong());
        AdaptiveWeights adaptation = null;
        String rate = System.getProperty("chess.adapt.rate");
        if (rate != null) {
            try {
                Path directory = Path.of(System.getProperty("chess.adapt.dir", ".chess-runtime"));
                adaptation = new AdaptiveWeights(directory.resolve("advanced-preferences.properties"),
                    Double.parseDouble(rate));
            } catch (IllegalArgumentException ex) {
                System.out.println("Advanced AI: adaptation disabled: " + ex.getMessage());
            }
        }
        SearchConfig defaults = SearchConfig.gameplay(GameConfig.getAIDifficulty(), seed);
        SearchConfig config;
        try {
            config = new SearchConfig(
                Integer.parseInt(System.getProperty("chess.depth", Integer.toString(defaults.depth()))),
                Long.parseLong(System.getProperty("chess.time.ms", Long.toString(defaults.timeMillis()))),
                Long.parseLong(System.getProperty("chess.nodes", Long.toString(defaults.nodeLimit()))),
                true, true, true,
                Integer.parseInt(System.getProperty("chess.qdepth", Integer.toString(defaults.quiescenceDepth()))),
                seed, true);
        } catch (IllegalArgumentException ex) {
            System.out.println("Advanced AI: using default search limits: " + ex.getMessage());
            config = defaults;
        }
        var weights = "material".equalsIgnoreCase(System.getProperty("chess.evaluation"))
            ? PositionEvaluator.Weights.MATERIAL : PositionEvaluator.Weights.POSITIONAL;
        return new AdvancedPlayer(white, new ChessSearch(new PositionEvaluator(weights), nanoTime), config, adaptation);
    }

    private static void reward(PlayerInterface player, GameOutcome result) {
        if (player instanceof ComputerAI ai) {
            Boolean winner = result.whiteWinner();
            ai.gameOver(winner == null ? 0 : winner == ai.isWhite() ? 1 : -1);
        } else if (player instanceof AdvancedPlayer advanced) {
            advanced.gameOver(result);
        }
    }

    private static String weightsPath() {
        String override = System.getProperty("chess.weights");
        if (override != null) return override;
        Path destination = Path.of(".chess-runtime", "ai_weights.properties");
        try {
            Files.createDirectories(destination.getParent());
            if (Files.notExists(destination)) {
                try (InputStream seed = Game.class.getResourceAsStream("/ai_weights.properties")) {
                    if (seed == null) throw new IOException("Bundled AI weights are missing");
                    Files.copy(seed, destination);
                } catch (FileAlreadyExistsException ignored) {
                    // Another instance seeded the runtime file first.
                }
            }
        } catch (IOException ex) {
            System.out.println("AI: couldn't prepare weights: " + ex.getMessage());
        }
        return destination.toString();
    }
}
