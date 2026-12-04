package dev.portfolio.chess.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.portfolio.chess.ai.adapt.AdaptiveWeights;
import dev.portfolio.chess.ai.eval.PositionEvaluator;
import dev.portfolio.chess.ai.search.ChessSearch;
import dev.portfolio.chess.ai.search.SearchConfig;
import dev.portfolio.chess.ai.search.SearchResult;
import dev.portfolio.chess.config.GameConfig;
import dev.portfolio.chess.console.HumanPlayer;
import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.GameOutcome;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.engine.piece.Pawn;
import dev.portfolio.chess.engine.piece.Queen;
import dev.portfolio.chess.fixtures.BenchmarkPositions;
import dev.portfolio.chess.player.AdvancedPlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

final class SearchRegressionTest {
    private static final PositionEvaluator MATERIAL = new PositionEvaluator(PositionEvaluator.Weights.MATERIAL);
    private static final PositionEvaluator POSITIONAL = new PositionEvaluator(PositionEvaluator.Weights.POSITIONAL);
    private static final ChessSearch SEARCH = new ChessSearch(MATERIAL, System::nanoTime);

    private static void check(boolean condition, String reason) {
        assertTrue(condition, reason);
    }

    private static SearchConfig config(int depth, boolean pruning, boolean ordering, int q) {
        return new SearchConfig(depth, 10_000, 1_000_000, pruning, ordering, false, q, 42, false);
    }

    private static ChessBoard fen(String value) {
        return ChessBoard.fromFen(value);
    }

    @Test
    void evaluation() {
        ChessBoard white = fen("7k/8/8/3N4/3P4/8/8/4K3 w - - 0 1");
        ChessBoard black = fen("4k3/8/8/3p4/3n4/8/8/7K b - - 0 1");
        check(MATERIAL.evaluate(white) == 420 && MATERIAL.evaluate(black) == -420, "Material and colour");
        check(POSITIONAL.evaluate(white) == -POSITIONAL.evaluate(black), "Mirrored positional evaluation");
        ChessBoard edge = fen("7k/8/8/N7/3P4/8/8/4K3 w - - 0 1");
        check(MATERIAL.evaluate(white) == MATERIAL.evaluate(edge) && POSITIONAL.evaluate(white) > POSITIONAL.evaluate(edge),
            "Developed central knight gets a positional bonus");
        ChessBoard doubled = fen("7k/8/8/3P4/3P4/8/8/4K3 w - - 0 1");
        ChessBoard paired = fen("7k/8/8/3PP3/8/8/8/4K3 w - - 0 1");
        check(POSITIONAL.evaluate(paired) > POSITIONAL.evaluate(doubled), "Connected pawns outrank isolated doubled pawns");
    }

    @Test
    void scoresAndTactics() throws Exception {
        for (var fixture : BenchmarkPositions.performance()) {
            ChessBoard position = fixture.board();
            String key = position.positionKey();
            int halfmoves = position.halfmoveClock(), fullmoves = position.fullmoveNumber();
            int occurrences = position.repetitionCount();
            SearchResult plain = SEARCH.search(position, config(3, false, false, 0));
            SearchResult alpha = SEARCH.search(position, config(3, true, false, 0));
            SearchResult ordered = SEARCH.search(position, config(3, true, true, 0));
            SearchResult repeated = SEARCH.search(position, config(3, true, true, 0));
            check(plain.depth() == 3 && alpha.depth() == 3 && ordered.depth() == 3, "Full depth " + fixture.name());
            check(plain.score() == alpha.score() && alpha.score() == ordered.score(), "Equal score " + fixture.name());
            check(repeated.action().equals(ordered.action()) && repeated.nodes() == ordered.nodes(), "Determinism");
            check(position.generateLegalMoves().stream().anyMatch(ordered.move()::matches), "Selected legal move");
            check(key.equals(position.positionKey()) && occurrences == position.repetitionCount()
                && fullmoves == position.fullmoveNumber() && halfmoves == position.halfmoveClock()
                && position.outcome() == null, "Live position unchanged");
        }
        check(SEARCH.search(BenchmarkPositions.MATE_IN_ONE.board(), config(3, true, true, 0)).score()
            == ChessSearch.MATE - 1, "Prefer mate in one");
        check(SEARCH.search(BenchmarkPositions.MATE_IN_TWO.board(), config(3, true, true, 0)).score()
            == ChessSearch.MATE - 3, "Find forced mate in two");
        ChessBoard blackMate = fen("8/8/8/8/8/1qk5/8/K7 b - - 0 1");
        SearchResult black = SEARCH.search(blackMate, config(3, true, true, 0));
        check(black.score() == ChessSearch.MATE - 1 && black.action().equals("b3b2"), "Black sees its own win as positive");
        check(SEARCH.search(blackMate.afterSearchMove(black.move()), config(1, true, true, 2)).score()
            == -ChessSearch.MATE, "Checkmated side receives loss");
        check(SEARCH.search(fen("k7/8/1QK5/8/8/8/8/8 b - - 0 1"), config(1, true, true, 2)).score() == 0,
            "Stalemate draws");
        ChessBoard promotion = BenchmarkPositions.PROMOTION.board();
        check(SEARCH.search(promotion, config(1, true, true, 2)).action().equals("a7a8q"), "Search evaluates promotions");
        check(promotion.generateLegalMoves().stream().filter(Move::isPromotion).count() == 4, "All promotions remain legal");
        ChessBoard tactic = BenchmarkPositions.RECAPTURE.board();
        check(SEARCH.search(tactic, config(1, true, true, 0)).action().equals("d8d5"), "Fixed horizon takes poisoned rook");
        SearchResult quiet = SEARCH.search(tactic, config(1, true, true, 3));
        check(!quiet.action().equals("d8d5") && quiet.depth() == 1, "Quiescence sees pawn recapture");
        check(quiet.score() == SEARCH.search(tactic, config(1, false, true, 3)).score(),
            "Alpha-beta and unpruned quiescence scores agree");
        check(SEARCH.search(BenchmarkPositions.DEFENCE.board(), config(1, true, true, 1)).action().equals("h1h2"),
            "Search answers check with the sole evasion");
    }

    @Test
    void drawsAndVariant() throws Exception {
        ChessBoard current = fen("7k/8/8/8/8/8/8/R3K3 b - - 100 51");
        SearchResult currentClaim = SEARCH.search(current, config(2, true, true, 0));
        check(currentClaim.drawClaim() && currentClaim.move() == null && currentClaim.score() == 0,
            "Losing side can claim existing draw");
        ChessBoard intended = fen("7k/8/8/8/8/8/8/R3K3 b - - 99 50");
        SearchResult intendedClaim = SEARCH.search(intended, config(2, true, true, 0));
        check(intendedClaim.drawClaim() && intendedClaim.move() != null
            && intended.deepCopy().claimDraw(intendedClaim.move()), "Search claims with intended fifty-move move");
        ChessBoard winning = fen("k7/8/1QK5/8/8/8/8/8 w - - 100 51");
        SearchResult preferWin = SEARCH.search(winning, config(1, true, true, 0));
        check(!preferWin.drawClaim() && preferWin.score() == ChessSearch.MATE - 1, "Claim does not suppress a win");
        ChessBoard repetition = new ChessBoard();
        for (String move : "g1f3 g8f6 f3g1 f6g8 g1f3 g8f6 f3g1".split(" ")) repetition.move(move);
        SearchResult repetitionClaim = SEARCH.search(repetition, config(1, true, true, 0));
        check(repetitionClaim.drawClaim() && repetitionClaim.action().equals("claim f6g8"), "Intended repetition claim");
        check(SEARCH.search(fen("7k/8/8/8/8/8/8/R3K3 w - - 150 76"), config(2, true, true, 0)).move() == null,
            "Automatic move-count draw is terminal");
        ChessBoard fivefold = new ChessBoard();
        for (String move : "g1f3 g8f6 f3g1 f6g8 ".repeat(4).trim().split(" ")) fivefold.move(move);
        check(SEARCH.search(fivefold, config(2, true, true, 0)).move() == null, "Automatic repetition is terminal");

        GameConfig.setCaptureQueenWins(true);
        try {
            ChessBoard variant = ChessBoard.configured(true, true);
            for (String move : "e2e4 e7e5 d1h5 d8h4".split(" ")) variant.move(move);
            SearchResult win = SEARCH.search(variant, config(1, true, true, 0));
            check(win.action().equals("h5h4") && win.score() == ChessSearch.MATE - 1, "Queen-capture variant search");
        } finally {
            GameConfig.reset();
        }
    }

    @Test
    void deadlines() throws Exception {
        ChessBoard start = new ChessBoard();
        AtomicLong time = new AtomicLong();
        ChessSearch timed = new ChessSearch(MATERIAL, () -> time.getAndAdd(1_000_000));
        SearchResult immediate = timed.search(start, config(4, true, true, 2), 1, () -> false, null);
        check(immediate.depth() == 0 && immediate.move() != null && immediate.interrupted(), "Expired budget legal fallback");
        SearchResult cancelled = SEARCH.search(start, config(4, true, true, 2), Long.MAX_VALUE, () -> true, null);
        check(cancelled.depth() == 0 && cancelled.nodes() == 0 && cancelled.move() != null, "Cancellation checked before visits");
        SearchConfig iterative = new SearchConfig(5, 10_000, 30, true, true, true, 0, 42, false);
        SearchResult budgeted = SEARCH.search(start, iterative);
        SearchResult depthOne = SEARCH.search(start, config(1, true, true, 0));
        check(budgeted.depth() == 1 && budgeted.nodes() == 30 && budgeted.action().equals(depthOne.action()),
            "Node budget returns last completed iteration");
        time.set(0);
        SearchResult deadline = timed.search(start, iterative, TimeUnit.MILLISECONDS.toNanos(10), () -> false, null);
        check(deadline.interrupted() && deadline.depth() == 0
            && start.generateLegalMoves().stream().anyMatch(deadline.move()::matches), "Clock budget interrupts mid-depth");
        AtomicLong gameTime = new AtomicLong();
        ChessSearch jumping = new ChessSearch(MATERIAL, () -> gameTime.getAndAdd(2_000_000_000L));
        try (Scanner input = new Scanner("")) {
            Game game = new Game(input, gameTime::get);
            game.play(start, new AdvancedPlayer(true, jumping, config(3, true, true, 0), null),
                new HumanPlayer(false, input), new BlitzClock(1_000, gameTime::get));
        }
        check(start.isWhiteToMove() && start.getPiece(6, 0) instanceof Pawn
            && start.outcome().equals(new GameOutcome(GameOutcome.Reason.TIMEOUT, false)),
            "Game loop rejects AI fallback after real clock flag");
    }

    @Test
    void adaptation() throws Exception {
        Path directory = Files.createTempDirectory("bounded-chess-test-");
        Path file = directory.resolve("preferences.properties");
        try {
            Files.writeString(file, "bad=NaN\nunparseable=oops\nlegacy=900\n");
            AdaptiveWeights weights = new AdaptiveWeights(file, 0.4);
            check(weights.preference("bad") == 0 && weights.preference("unparseable") == 0
                && weights.preference("legacy") == 25, "Invalid values ignored and stored bounds enforced");
            ChessBoard board = new ChessBoard();
            Move learned = Move.parse("e2e4");
            String key = AdaptiveWeights.key(board.positionKey(), learned);
            for (int i = 0; i < 10; i++) weights.update(key, 1);
            weights.save();
            AdaptiveWeights reloaded = new AdaptiveWeights(file, 0.4);
            check(reloaded.preference(key) == 25, "Positive cap survives atomic round trip");
            ChessBoard other = new ChessBoard();
            for (String move : "a2a3 a7a6".split(" ")) other.move(move);
            check(reloaded.preference(AdaptiveWeights.key(other.positionKey(), learned)) == 0, "Preferences are position-specific");
            AdvancedPlayer preferred = new AdvancedPlayer(true, SEARCH, config(1, true, false, 0), reloaded);
            SearchResult result = preferred.choose(board, Long.MAX_VALUE);
            check(result.action().equals("e2e4") && result.score() == 0, "Preference breaks a score tie");
            preferred.recordPlayedMove(board.positionKey(), board.move("e2e4"));
            preferred.gameOver(new GameOutcome(GameOutcome.Reason.CHECKMATE, false));
            check(new AdaptiveWeights(file, 0.4).preference(key) == 15, "White loss applies negative reward");

            ChessBoard blackTurn = new ChessBoard();
            blackTurn.move("e2e4");
            String before = blackTurn.positionKey();
            AdvancedPlayer black = new AdvancedPlayer(false, SEARCH, config(1, true, false, 0), reloaded);
            Move played = blackTurn.move("e7e5");
            black.recordPlayedMove(before, played);
            black.gameOver(new GameOutcome(GameOutcome.Reason.CHECKMATE, false));
            check(new AdaptiveWeights(file, 0.4).preference(AdaptiveWeights.key(before, played)) == 10,
                "Black win applies positive reward");
            try (var files = Files.list(directory)) {
                check(files.count() == 1, "Atomic write leaves no staging file");
            }
        } finally {
            Files.deleteIfExists(file);
            Files.delete(directory);
        }
    }

}
