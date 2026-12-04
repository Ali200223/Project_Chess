package dev.portfolio.chess.ai.search;

import dev.portfolio.chess.config.GameConfig;

public record SearchConfig(int depth, long timeMillis, long nodeLimit, boolean alphaBeta,
                    boolean ordering, boolean iterative, int quiescenceDepth,
                    long seed, boolean randomizeRootTies) {
    public SearchConfig {
        if (depth < 1 || depth > 12 || quiescenceDepth < 0 || quiescenceDepth > 8
            || timeMillis < 1 || timeMillis > 60_000 || nodeLimit < 1) {
            throw new IllegalArgumentException("Invalid search limits");
        }
    }

    public static SearchConfig gameplay(GameConfig.AIDifficulty difficulty, long seed) {
        return switch (difficulty) {
            case EASY -> new SearchConfig(2, 120, 15_000, true, true, true, 1, seed, true);
            case NORMAL -> new SearchConfig(4, 750, 90_000, true, true, true, 2, seed, true);
            case HARD -> new SearchConfig(8, 1_500, 300_000, true, true, true, 3, seed, true);
        };
    }
}
