package dev.portfolio.chess.config;

public class GameConfig {
    public enum GameMode { CLASSIC, BLITZ }
    public enum AIDifficulty { EASY, NORMAL, HARD }

    private static boolean castlingEnabled = true;
    private static boolean captureQueenWins;
    private static GameMode gameMode = GameMode.CLASSIC;
    private static AIDifficulty aiDifficulty = AIDifficulty.NORMAL;
    private static long blitzTimeMs = 60_000;

    public static void reset() {
        castlingEnabled = true;
        captureQueenWins = false;
        gameMode = GameMode.CLASSIC;
        aiDifficulty = AIDifficulty.NORMAL;
        blitzTimeMs = 60_000;
    }

    public static boolean isCastlingEnabled() { return castlingEnabled; }
    public static void setCastlingEnabled(boolean value) { castlingEnabled = value; }
    public static boolean isCaptureQueenWins() { return captureQueenWins; }
    public static void setCaptureQueenWins(boolean value) { captureQueenWins = value; }
    public static GameMode getGameMode() { return gameMode; }
    public static void setGameMode(GameMode mode) { gameMode = mode; }
    public static AIDifficulty getAIDifficulty() { return aiDifficulty; }
    public static void setAIDifficulty(AIDifficulty difficulty) { aiDifficulty = difficulty; }
    public static long getBlitzTimeMs() { return blitzTimeMs; }

    public static void setBlitzTimeMs(int seconds) {
        if (seconds <= 0) throw new IllegalArgumentException("Time must be a positive number of seconds.");
        blitzTimeMs = seconds * 1000L;
    }
}
