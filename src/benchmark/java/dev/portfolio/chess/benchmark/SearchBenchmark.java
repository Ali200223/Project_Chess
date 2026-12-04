package dev.portfolio.chess.benchmark;

import dev.portfolio.chess.ai.adapt.AdaptiveWeights;
import dev.portfolio.chess.ai.eval.PositionEvaluator;
import dev.portfolio.chess.ai.search.ChessSearch;
import dev.portfolio.chess.ai.search.SearchConfig;
import dev.portfolio.chess.ai.search.SearchResult;
import dev.portfolio.chess.config.GameConfig;
import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.GameOutcome;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.fixtures.BenchmarkPositions;
import dev.portfolio.chess.player.AdvancedPlayer;
import dev.portfolio.chess.player.ComputerAI;

import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

final class SearchBenchmark {
    private static final long SEED = 42;
    private static final int RUNS = 5;
    private static final int WARMUP = 3;
    private static final int GAME_NODE_LIMIT = 1_500;
    private static final int GAME_PLIES = 72;
    private static final PositionEvaluator MATERIAL = new PositionEvaluator(PositionEvaluator.Weights.MATERIAL);
    private static final PositionEvaluator POSITIONAL = new PositionEvaluator(PositionEvaluator.Weights.POSITIONAL);

    private record Strategy(String name, boolean pruning, boolean ordering, boolean iterative,
                            int quiescence, PositionEvaluator evaluator) {
        SearchConfig settings(int depth, long time, long nodes) {
            return new SearchConfig(depth, time, nodes, pruning, ordering, iterative, quiescence, SEED, false);
        }

        ChessSearch engine() {
            return new ChessSearch(evaluator, System::nanoTime);
        }
    }

    private static final Strategy PLAIN = new Strategy("unpruned-material", false, false, false, 0, MATERIAL);
    private static final Strategy ALPHA = new Strategy("alpha-material", true, false, false, 0, MATERIAL);
    private static final Strategy ORDERED = new Strategy("ordered-material", true, true, false, 0, MATERIAL);
    private static final Strategy ENHANCED = new Strategy("ordered-positional", true, true, false, 0, POSITIONAL);
    private static final Strategy ITERATIVE = new Strategy("iterative-positional", true, true, true, 0, POSITIONAL);
    private static final Strategy QUIESCENCE = new Strategy("iterative-positional-q2", true, true, true, 2, POSITIONAL);
    private static final Strategy ITERATIVE_MATERIAL = new Strategy("iterative-material", true, true, true, 0, MATERIAL);

    private static void searchBenchmarks() throws Exception {
        var strategies = List.of(PLAIN, ALPHA, ORDERED, ENHANCED, ITERATIVE, QUIESCENCE);
        System.out.printf("SEARCH: depth 3, %d warm-ups, %d measured runs per fixture/strategy%n", WARMUP, RUNS);
        System.out.println("position,strategy,depth,action,score,nodes,evaluations,cutoffs,median_ms,median_nodes_per_s");
        for (var position : BenchmarkPositions.performance()) {
            Integer standardScore = null;
            for (Strategy strategy : strategies) {
                ChessSearch search = strategy.engine();
                SearchConfig config = strategy.settings(3, 5_000, 1_000_000);
                for (int i = 0; i < WARMUP; i++) search.search(position.board(), config);
                SearchResult stats = null;
                long[] nanos = new long[RUNS];
                for (int i = 0; i < RUNS; i++) {
                    SearchResult result = search.search(position.board(), config);
                    if (result.depth() != 3 || result.interrupted()) throw new AssertionError("Search exceeded benchmark budget");
                    if (stats != null && (result.nodes() != stats.nodes() || result.score() != stats.score()
                        || !result.action().equals(stats.action()))) throw new AssertionError("Non-deterministic fixed-depth sample");
                    stats = result;
                    nanos[i] = result.elapsedNanos();
                }
                if (strategy == PLAIN) standardScore = stats.score();
                if ((strategy == ALPHA || strategy == ORDERED) && standardScore != stats.score()) {
                    throw new AssertionError("Equivalent search algorithms disagreed");
                }
                Arrays.sort(nanos);
                double median = nanos[RUNS / 2];
                System.out.printf("%s,%s,%d,%s,%d,%d,%d,%d,%.3f,%.0f%n",
                    position.name(), strategy.name(), stats.depth(), stats.action(), stats.score(), stats.nodes(),
                    stats.evaluatedLeaves(), stats.cutoffs(), median / 1e6, stats.nodes() * 1e9 / median);
            }
        }
    }

    private static boolean solved(String puzzle, SearchResult result) {
        return switch (puzzle) {
            case "mate1" -> result.score() == ChessSearch.MATE - 1;
            case "mate2" -> result.score() == ChessSearch.MATE - 3;
            case "recapture" -> !result.action().equals("d8d5");
            case "defence" -> result.action().equals("h1h2");
            case "promotion" -> result.action().equals("a7a8q");
            default -> throw new IllegalArgumentException("Unscored puzzle");
        };
    }

    private static void tactics() throws Exception {
        var fixtures = List.of(BenchmarkPositions.MATE_IN_ONE, BenchmarkPositions.MATE_IN_TWO,
            BenchmarkPositions.RECAPTURE, BenchmarkPositions.DEFENCE, BenchmarkPositions.PROMOTION);
        System.out.println("TACTICS: synthetic fixtures, horizons mate1=1 mate2=3 others=1");
        for (Strategy strategy : List.of(ORDERED, ENHANCED, QUIESCENCE)) {
            int solvedCount = 0;
            for (var fixture : fixtures) {
                int depth = fixture == BenchmarkPositions.MATE_IN_TWO ? 3 : 1;
                SearchResult result = strategy.engine().search(fixture.board(), strategy.settings(depth, 5_000, 200_000));
                boolean solved = solved(fixture.name(), result);
                if (solved) solvedCount++;
                System.out.printf("%s %s: %s score=%d nodes=%d %s%n", strategy.name(), fixture.name(), result.action(),
                    result.score(), result.nodes(), solved ? "pass" : "miss");
            }
            System.out.printf("%s total=%d/%d%n", strategy.name(), solvedCount, fixtures.size());
        }
    }

    private static void gameplayProfiles() throws Exception {
        System.out.println("GAMEPLAY PROFILES: same positions and seed as search comparison");
        for (var difficulty : GameConfig.AIDifficulty.values()) {
            SearchConfig config = SearchConfig.gameplay(difficulty, SEED);
            for (var position : List.of(BenchmarkPositions.START, BenchmarkPositions.KIWIPETE)) {
                SearchResult result = QUIESCENCE.engine().search(position.board(), config);
                System.out.printf("%s %s: %s depth=%d nodes=%d ms=%.2f stopped=%s%n",
                    difficulty, position.name(), result.action(), result.depth(), result.nodes(),
                    result.elapsedNanos() / 1e6, result.interrupted());
            }
        }
    }

    private static void paired(Strategy candidate, Strategy control) throws Exception {
        String[] openings = {"e2e4 e7e5 g1f3 b8c6", "d2d4 d7d5 c2c4 e7e6"};
        int wins = 0, losses = 0, draws = 0, capped = 0, wallStops = 0;
        System.out.printf("PAIRED %s vs %s: %d nodes per move, 1500 ms safety cap, %d additional plies per game%n",
            candidate.name(), control.name(), GAME_NODE_LIMIT, GAME_PLIES);
        for (int i = 0; i < openings.length; i++) {
            for (boolean candidateWhite : new boolean[]{true, false}) {
                ChessBoard board = new ChessBoard();
                for (String move : openings[i].split(" ")) board.move(move);
                int plies = 0;
                for (; plies < GAME_PLIES && board.outcome() == null; plies++) {
                    boolean white = board.isWhiteToMove();
                    Strategy strategy = white == candidateWhite ? candidate : control;
                    SearchResult result = strategy.engine().search(board, strategy.settings(8, 1_500, GAME_NODE_LIMIT));
                    if (result.interrupted() && result.nodes() < GAME_NODE_LIMIT) wallStops++;
                    if (result.drawClaim()) {
                        if (!board.claimDraw(result.move())) throw new AssertionError("Invalid benchmark draw claim");
                    } else {
                        board.makeMove(result.move());
                    }
                }
                GameOutcome outcome = board.outcome();
                if (outcome == null) capped++;
                else if (outcome.whiteWinner() == null) draws++;
                else if (outcome.whiteWinner() == candidateWhite) wins++;
                else losses++;
                System.out.printf("opening=%d candidate=%s plies=%d result=%s%n", i + 1,
                    candidateWhite ? "white" : "black", plies, outcome == null ? "ply cap" : outcome);
            }
        }
        System.out.printf("wins=%d losses=%d draws=%d capped=%d wall-stops=%d games=%d%n",
            wins, losses, draws, capped, wallStops, openings.length * 2);
    }

    private static void adaptation(Path seedFile) throws Exception {
        Path directory = Files.createTempDirectory("chess-adaptation-experiment-");
        Path legacyFile = directory.resolve("legacy.properties");
        Path boundedFile = directory.resolve("bounded.properties");
        PrintStream console = System.out;
        List<String> report = new ArrayList<>();
        try (PrintStream sink = new PrintStream(OutputStream.nullOutputStream())) {
            System.setOut(sink);
            Files.copy(seedFile, legacyFile);
            ChessBoard training = new ChessBoard();
            training.move("e2e4");
            ChessBoard heldOut = new ChessBoard();
            heldOut.move("d2d4");
            Move preferred = Move.parse("g8h6");
            SearchConfig config = ORDERED.settings(1, 5_000, 100_000);
            AdvancedPlayer disabled = new AdvancedPlayer(false, ORDERED.engine(), config, null);
            AdaptiveWeights bounded = new AdaptiveWeights(boundedFile, 0.2);
            AdvancedPlayer boundedPlayer = new AdvancedPlayer(false, ORDERED.engine(), config, bounded);
            var baseline = new ComputerAI(false, legacyFile.toString(), GameConfig.AIDifficulty.HARD, new Random(SEED));
            report.add("ADAPTATION: train on e2e4, hold out d2d4; 20 scripted black wins credit g8h6");
            report.add("disabled training=" + disabled.choose(training, Long.MAX_VALUE).action()
                + " held-out=" + disabled.choose(heldOut, Long.MAX_VALUE).action());
            report.add("bounded before training=" + boundedPlayer.choose(training, Long.MAX_VALUE).action());
            report.add("legacy seed choice=" + baseline.selectMove(training, training.generateLegalMoves()).coordinates());
            for (int i = 0; i < 20; i++) {
                baseline.recordPlayedMove(preferred, training.getPiece(0, 6));
                baseline.gameOver(1);
                boundedPlayer.recordPlayedMove(training.positionKey(), preferred);
                boundedPlayer.gameOver(new GameOutcome(GameOutcome.Reason.CHECKMATE, false));
            }
            ComputerAI legacyReloaded = new ComputerAI(false, legacyFile.toString(), GameConfig.AIDifficulty.HARD, new Random(SEED));
            AdaptiveWeights boundedReloaded = new AdaptiveWeights(boundedFile, 0.2);
            AdvancedPlayer reloaded = new AdvancedPlayer(false, ORDERED.engine(), config, boundedReloaded);
            java.util.Properties legacySaved = new java.util.Properties();
            try (var reader = Files.newBufferedReader(legacyFile)) {
                legacySaved.load(reader);
            }
            report.add("legacy reloaded training=" + legacyReloaded.selectMove(training, training.generateLegalMoves()).coordinates()
                + " held-out=" + legacyReloaded.selectMove(heldOut, heldOut.generateLegalMoves()).coordinates()
                + " shared-weight=" + legacySaved.getProperty("g8h6_Knight_B"));
            report.add("bounded reloaded training=" + reloaded.choose(training, Long.MAX_VALUE).action()
                + " held-out=" + reloaded.choose(heldOut, Long.MAX_VALUE).action()
                + " weights=" + boundedReloaded.preference(AdaptiveWeights.key(training.positionKey(), preferred))
                + "/" + boundedReloaded.preference(AdaptiveWeights.key(heldOut.positionKey(), preferred)));
        } finally {
            System.setOut(console);
            Files.deleteIfExists(legacyFile);
            Files.deleteIfExists(boundedFile);
            Files.delete(directory);
        }
        report.forEach(System.out::println);
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        String mode = args.length == 0 ? "all" : args[0];
        switch (mode) {
            case "all" -> {
                searchBenchmarks();
                tactics();
                gameplayProfiles();
                paired(ITERATIVE, ITERATIVE_MATERIAL);
                paired(QUIESCENCE, ITERATIVE);
                adaptation(Path.of(args.length > 1 ? args[1] : "src/main/resources/ai_weights.properties"));
            }
            case "search" -> { searchBenchmarks(); tactics(); gameplayProfiles(); }
            case "paired" -> { paired(ITERATIVE, ITERATIVE_MATERIAL); paired(QUIESCENCE, ITERATIVE); }
            case "adaptation" -> adaptation(Path.of(args.length > 1 ? args[1] : "src/main/resources/ai_weights.properties"));
            default -> throw new IllegalArgumentException("Use all, search, paired or adaptation");
        }
        for (var pool : ManagementFactory.getMemoryPoolMXBeans()) {
            if (pool.getType() == MemoryType.HEAP) {
                System.out.printf("Heap pool peak %s: %.1f MiB%n",
                    pool.getName(), pool.getPeakUsage().getUsed() / (1024.0 * 1024));
            }
        }
    }
}
