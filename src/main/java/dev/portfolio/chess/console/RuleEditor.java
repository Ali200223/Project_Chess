package dev.portfolio.chess.console;

import dev.portfolio.chess.config.GameConfig;
import dev.portfolio.chess.engine.piece.Queen;
import dev.portfolio.chess.game.Game;

import java.util.Scanner;

public class RuleEditor {
    public static boolean configure(Scanner scanner, boolean vsAI) {
        GameConfig.reset();
        System.out.println("=== Game Customization Menu ===");
        String castling = readChoice(scanner, "Enable castling? (Y/N) [default: Y]", "Y", "Y", "N");
        if (castling == null) return false;
        GameConfig.setCastlingEnabled(castling.equals("Y"));

        String queenWin = readChoice(scanner, "End the game on a queen capture? (Y/N) [default: N]", "N", "Y", "N");
        if (queenWin == null) return false;
        GameConfig.setCaptureQueenWins(queenWin.equals("Y"));

        String mode = readChoice(scanner, "Choose game mode: 1) Classic 2) Blitz [default: 1]", "1", "1", "2");
        if (mode == null) return false;
        if (mode.equals("2")) {
            GameConfig.setGameMode(GameConfig.GameMode.BLITZ);
            while (true) {
                System.out.println("Blitz time per player in seconds [default: 60]:");
                if (!scanner.hasNextLine()) return false;
                String input = scanner.nextLine().trim();
                if (input.isEmpty()) break;
                try {
                    GameConfig.setBlitzTimeMs(Integer.parseInt(input));
                    break;
                } catch (IllegalArgumentException ex) {
                    System.out.println("Enter a positive whole number of seconds.");
                }
            }
        }
        if (vsAI) {
            String difficulty = readChoice(scanner, "AI difficulty: 1) Easy 2) Normal 3) Hard [default: 2]",
                "2", "1", "2", "3");
            if (difficulty == null) return false;
            GameConfig.setAIDifficulty(GameConfig.AIDifficulty.values()[Integer.parseInt(difficulty) - 1]);
            System.out.println("AI Difficulty: " + GameConfig.getAIDifficulty());
        }
        System.out.println("Castling: " + (GameConfig.isCastlingEnabled() ? "ON" : "OFF"));
        System.out.println("Capture-Queen-Wins: " + (GameConfig.isCaptureQueenWins() ? "ON" : "OFF"));
        System.out.println("Game Mode: " + GameConfig.getGameMode());
        return true;
    }

    public static String readChoice(Scanner scanner, String prompt, String defaultValue, String... options) {
        while (true) {
            System.out.println(prompt);
            if (!scanner.hasNextLine()) return null;
            String answer = scanner.nextLine().trim();
            if (answer.equalsIgnoreCase("quit")) return null;
            if (answer.isEmpty() && defaultValue != null) return defaultValue;
            for (String option : options) {
                if (option.equalsIgnoreCase(answer)) return option;
            }
            System.out.println("Invalid selection. Choose " + String.join(" or ", options) + ".");
        }
    }
}
