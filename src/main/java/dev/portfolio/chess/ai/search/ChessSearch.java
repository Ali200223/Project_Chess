package dev.portfolio.chess.ai.search;

import dev.portfolio.chess.ai.eval.PositionEvaluator;
import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.GameOutcome;
import dev.portfolio.chess.engine.IllegalMoveException;
import dev.portfolio.chess.engine.Move;

import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.ToIntFunction;

public final class ChessSearch {
    public static final int MATE = 30_000;
    private static final int INF = 40_000;

    private final PositionEvaluator evaluator;
    private final LongSupplier time;

    public ChessSearch(PositionEvaluator evaluator, LongSupplier time) {
        this.evaluator = evaluator;
        this.time = time;
    }

    public SearchResult search(ChessBoard position, SearchConfig config) throws IllegalMoveException {
        return search(position, config, Long.MAX_VALUE, () -> false, null);
    }

    public SearchResult search(ChessBoard position, SearchConfig config, long clockBudgetNanos,
                        BooleanSupplier cancelled, ToIntFunction<Move> rootPreference) throws IllegalMoveException {
        SearchBudget budget = new SearchBudget(config, clockBudgetNanos, time, cancelled);
        return new Run(config, budget).root(position.deepCopy(), rootPreference);
    }

    private record Claim(Move intended) {}
    private record Choice(Move move, boolean drawClaim, int score) {}

    private final class Run {
        private final SearchConfig config;
        private final SearchBudget budget;
        private long nodes;
        private long evaluatedLeaves;
        private long cutoffs;

        Run(SearchConfig config, SearchBudget budget) {
            this.config = config;
            this.budget = budget;
        }

        SearchResult root(ChessBoard board, ToIntFunction<Move> preference) throws IllegalMoveException {
            ChessBoard.Analysis analysis = board.analyze();
            List<Move> moves = analysis.legalMoves();
            GameOutcome outcome = analysis.outcome();
            if (outcome != null) {
                nodes++;
                evaluatedLeaves++;
                return result(new Choice(null, false, terminal(board, outcome, 0)), 0, false);
            }
            Choice completed = new Choice(moves.getFirst(), false, 0);
            int completedDepth = 0;
            try {
                for (int depth = config.iterative() ? 1 : config.depth(); depth <= config.depth(); depth++) {
                    visit();
                    Claim claim = drawClaim(board, moves);
                    Choice best = claim == null ? new Choice(null, false, -INF)
                        : new Choice(claim.intended(), true, 0);
                    Move preferred = completedDepth == 0 || completed.drawClaim() ? null : completed.move();
                    Random rootSeed = config.randomizeRootTies() ? new Random(config.seed()) : null;
                    for (Move move : MoveOrdering.sorted(board, moves, preferred, config.ordering(), rootSeed, preference)) {
                        budget.checkTime();
                        int beta = config.alphaBeta() ? -best.score() : INF;
                        int score = -negamax(board.afterSearchMove(move), depth - 1, 1, -INF, beta,
                            config.quiescenceDepth());
                        if (score > best.score()) best = new Choice(move, false, score);
                    }
                    budget.checkTime();
                    completed = best;
                    completedDepth = depth;
                }
                return result(completed, completedDepth, false);
            } catch (SearchBudget.Stopped ex) {
                return result(completed, completedDepth, true);
            }
        }

        private int negamax(ChessBoard board, int depth, int ply, int alpha, int beta, int qRemaining)
            throws IllegalMoveException {
            visit();
            ChessBoard.Analysis analysis = board.analyze();
            List<Move> moves = analysis.legalMoves();
            GameOutcome outcome = analysis.outcome();
            if (outcome != null) {
                evaluatedLeaves++;
                return terminal(board, outcome, ply);
            }

            Claim claim = drawClaim(board, moves);
            int best = claim == null ? -INF : 0;
            boolean quiescing = depth == 0;
            boolean inCheck = quiescing && config.quiescenceDepth() > 0 && board.isKingInCheck(board.isWhiteToMove());
            if (quiescing && !inCheck) {
                best = Math.max(best, staticScore(board));
                if (qRemaining == 0) return best;
            }
            if (config.alphaBeta() && best >= beta) {
                cutoffs++;
                return best;
            }
            alpha = Math.max(alpha, best);
            if (quiescing && !inCheck) {
                moves = moves.stream().filter(move -> move.getCaptured() != null || move.isPromotion()).toList();
            }
            for (Move move : MoveOrdering.sorted(board, moves, null, config.ordering(), null, null)) {
                budget.checkTime();
                ChessBoard child = board.afterSearchMove(move);
                int score;
                if (quiescing && qRemaining == 0) {
                    // In check at the hard frontier: examine every legal evasion rather than stand pat.
                    score = -frontier(child, ply + 1);
                } else {
                    score = -negamax(child, quiescing ? 0 : depth - 1, ply + 1,
                        config.alphaBeta() ? -beta : -INF, config.alphaBeta() ? -alpha : INF,
                        quiescing ? qRemaining - 1 : qRemaining);
                }
                best = Math.max(best, score);
                if (config.alphaBeta() && best >= beta) {
                    cutoffs++;
                    break;
                }
                alpha = Math.max(alpha, best);
            }
            return best;
        }

        private int frontier(ChessBoard board, int ply) throws IllegalMoveException {
            visit();
            ChessBoard.Analysis analysis = board.analyze();
            List<Move> moves = analysis.legalMoves();
            GameOutcome outcome = analysis.outcome();
            if (outcome != null) {
                evaluatedLeaves++;
                return terminal(board, outcome, ply);
            }
            if (board.isKingInCheck(board.isWhiteToMove())) {
                // A checking evasion can leave a new unresolved check beyond the hard budget.
                evaluatedLeaves++;
                return 0;
            }
            int score = staticScore(board);
            return score < 0 && drawClaim(board, moves) != null ? 0 : score;
        }

        private Claim drawClaim(ChessBoard board, List<Move> moves) throws IllegalMoveException {
            if (board.canClaimDrawNow()) return new Claim(null);
            if (board.mightClaimWithMove()) {
                for (Move move : moves) {
                    budget.checkTime();
                    if (board.afterSearchMove(move).canClaimDrawNow()) return new Claim(move);
                }
            }
            return null;
        }

        private int staticScore(ChessBoard board) {
            evaluatedLeaves++;
            int whiteScore = Math.clamp(evaluator.evaluate(board), -MATE / 2, MATE / 2);
            return board.isWhiteToMove() ? whiteScore : -whiteScore;
        }

        private void visit() {
            budget.check(nodes);
            nodes++;
        }

        private SearchResult result(Choice choice, int depth, boolean stopped) {
            return new SearchResult(choice.move(), choice.drawClaim(), choice.score(), depth, nodes,
                evaluatedLeaves, cutoffs, budget.elapsed(), stopped);
        }
    }

    private static int terminal(ChessBoard board, GameOutcome outcome, int ply) {
        if (outcome.whiteWinner() == null) return 0;
        return outcome.whiteWinner() == board.isWhiteToMove() ? MATE - ply : -MATE + ply;
    }
}
