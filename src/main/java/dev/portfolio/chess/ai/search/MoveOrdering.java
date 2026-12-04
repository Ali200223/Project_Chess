package dev.portfolio.chess.ai.search;

import dev.portfolio.chess.ai.eval.PositionEvaluator;
import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.engine.Piece;
import dev.portfolio.chess.engine.piece.King;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.ToIntFunction;

final class MoveOrdering {
    static List<Move> sorted(ChessBoard board, List<Move> moves, Move preferred,
                             boolean tactical, Random tieSeed, ToIntFunction<Move> preference) {
        if (!tactical && tieSeed == null && preference == null) return moves;
        List<Move> ordered = new ArrayList<>(moves);
        if (tieSeed != null) Collections.shuffle(ordered, tieSeed);
        // List.sort is stable, preserving the original or seeded order among ties.
        ordered.sort(Comparator.comparingInt((Move move) -> preferred != null && preferred.matches(move) ? 1 : 0)
            .thenComparingInt(move -> tactical ? tacticalPriority(board, move) : 0)
            .thenComparingInt(move -> preference == null ? 0 : preference.applyAsInt(move)).reversed());
        return ordered;
    }

    private static int tacticalPriority(ChessBoard board, Move move) {
        int score = 0;
        if (move.getCaptured() != null) {
            Piece attacker = board.getPiece(move.getFromR(), move.getFromC());
            int attackerValue = attacker instanceof King ? 2_000 : PositionEvaluator.value(attacker);
            score += 10_000 + 16 * PositionEvaluator.value(move.getCaptured()) - attackerValue;
        }
        if (move.isPromotion()) score += 20_000 + PositionEvaluator.value(move.getPromotionPiece());
        return score;
    }
}
