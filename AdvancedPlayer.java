import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

final class AdvancedPlayer extends Player {
    private final ChessSearch search;
    private final SearchConfig config;
    private final AdaptiveWeights adaptation;
    private final List<String> playedMoves = new ArrayList<>();

    AdvancedPlayer(boolean white, ChessSearch search, SearchConfig config, AdaptiveWeights adaptation) {
        super(white);
        this.search = search;
        this.config = config;
        this.adaptation = adaptation;
    }

    SearchResult choose(ChessBoard board, long remainingNanos) throws IllegalMoveException {
        if (board.isWhiteToMove() != isWhite()) throw new IllegalMoveException("Wrong side for computer player");
        ToIntFunction<Move> preferences = null;
        if (adaptation != null) {
            String position = board.positionKey();
            preferences = move -> adaptation.preference(AdaptiveWeights.key(position, move));
        }
        // Leave time for returning the choice and committing it in the game loop.
        long reserve = Math.min(10_000_000L, remainingNanos / 8);
        return search.search(board, config, remainingNanos - reserve, () -> false, preferences);
    }

    @Override
    public Move selectMove(ChessBoard board, List<Move> legalMoves) throws IllegalMoveException {
        SearchResult result = choose(board, Long.MAX_VALUE);
        // The richer game loop uses choose() to dispatch a claim as an action.
        return result.drawClaim() ? legalMoves.getFirst() : result.move();
    }

    boolean adapts() {
        return adaptation != null;
    }

    void recordPlayedMove(String before, Move played) {
        if (adaptation != null) playedMoves.add(AdaptiveWeights.key(before, played));
    }

    void gameOver(GameOutcome outcome) {
        if (adaptation == null) return;
        Boolean winner = outcome.whiteWinner();
        int reward = winner == null ? 0 : winner == isWhite() ? 1 : -1;
        for (String key : playedMoves) adaptation.update(key, reward);
        playedMoves.clear();
        try {
            adaptation.save();
        } catch (IOException ex) {
            System.err.println("Advanced AI: couldn't save preferences: " + ex.getMessage());
        }
    }
}
