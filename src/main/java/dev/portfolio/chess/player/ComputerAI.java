package dev.portfolio.chess.player;

import dev.portfolio.chess.config.GameConfig;
import dev.portfolio.chess.engine.ChessBoard;
import dev.portfolio.chess.engine.IllegalMoveException;
import dev.portfolio.chess.engine.Move;
import dev.portfolio.chess.engine.Piece;
import dev.portfolio.chess.engine.piece.Bishop;
import dev.portfolio.chess.engine.piece.King;
import dev.portfolio.chess.engine.piece.Knight;
import dev.portfolio.chess.engine.piece.Pawn;
import dev.portfolio.chess.engine.piece.Queen;
import dev.portfolio.chess.engine.piece.Rook;

import java.io.*;
import java.util.*;

public class ComputerAI extends Player {

    private Map<String, Double> weights = new HashMap<>();
    private List<String> moveHistory = new ArrayList<>();
    private final String weightsFile;
    // Keep an unreadable or malformed runtime file intact for recovery.
    private final boolean saveWeightsAfterGame;
    private double learningRate = 0.5;
    private Random rnd;

    private GameConfig.AIDifficulty difficulty = GameConfig.AIDifficulty.NORMAL;

    public ComputerAI(boolean isWhite, String weightsFile, GameConfig.AIDifficulty difficulty) {
        this(isWhite, weightsFile, difficulty, new Random());
    }

    public ComputerAI(boolean isWhite, String weightsFile, GameConfig.AIDifficulty difficulty, Random random) {
        super(isWhite);
        this.rnd = random;
        this.weightsFile = weightsFile;
        this.difficulty = difficulty;

        if(difficulty == GameConfig.AIDifficulty.EASY) {
            this.learningRate = 0.3;
        }
        else if (difficulty == GameConfig.AIDifficulty.NORMAL) {
            this.learningRate = 0.5;
        }
        else if (difficulty == GameConfig.AIDifficulty.HARD) {
            this.learningRate = 0.7;
        }

        saveWeightsAfterGame = loadWeights();
    }

    @Override
    public Move selectMove(ChessBoard board, List<Move> legalMoves) throws IllegalMoveException {

        if (legalMoves.isEmpty()) throw new IllegalMoveException("No legal moves for AI");

        double epsilon;
        double noiseSigma;

        if(difficulty == GameConfig.AIDifficulty.EASY) {
            epsilon = 0.25;
            noiseSigma = 0.05;
        }
        else if(difficulty == GameConfig.AIDifficulty.NORMAL) {
            epsilon = 0.10;
            noiseSigma = 0.02;
        }
        else {
            epsilon = 0.02;
            noiseSigma = 0.005;
        }

        if (rnd.nextDouble() < epsilon) {
            Move randMove = legalMoves.get(rnd.nextInt(legalMoves.size()));
            System.out.println("AI (random) chooses: " + randMove.toString());
            return randMove;
        }

        double bestScore = Double.NEGATIVE_INFINITY;
        Move bestMove = null;

        for(Move m : legalMoves) {

            try {
                Piece moved = board.getPiece(m.getFromR(), m.getFromC());
                ChessBoard copy = board.afterMove(m);

                double positionScore;

                if(difficulty == GameConfig.AIDifficulty.HARD) {

                    List<Move> oppMoves  = copy.generateLegalMoves(!isWhite());

                    if(oppMoves.isEmpty()) {
                        positionScore = evaluateBoard(copy);
                    }
                    else {
                        double worstForUs = Double.POSITIVE_INFINITY;

                        for(Move opp : oppMoves) {
                            try {
                                ChessBoard copy2 = copy.afterMove(opp);
                                double val = evaluateBoard(copy2);
                                if(val < worstForUs) {
                                    worstForUs = val;
                                }
                            }
                            catch (IllegalMoveException ignored) {
                            }
                        }
                        positionScore = (worstForUs == Double.POSITIVE_INFINITY) ? evaluateBoard(copy) : worstForUs;
                    }
                }
                else {
                    positionScore = evaluateBoard(copy);
                }

                double score = positionScore + getWeight(m, moved);

                score += rnd.nextGaussian() * noiseSigma;

                if(score > bestScore) {
                    bestScore = score;
                    bestMove = m;
                }
            }
            catch (IllegalMoveException ignored) {
            }
        }

        if (bestMove == null) {
            bestMove = legalMoves.get(0);
        }

        System.out.println("AI chooses " + bestMove.toString());

        return bestMove;
    }

    private double evaluateBoard(ChessBoard b) {

        double sum = 0;

        for (int r=0;r<8;r++) {
            for (int c=0;c<8;c++) {

                Piece p = b.getPiece(r,c);

                if (p==null) continue;

                double v = pieceValue(p);

                sum += p.isWhite() ? v : -v;
            }
        }

        return -sum;
    }

    private double pieceValue(Piece p) {
        if (p instanceof Pawn)
            return 1;
        if (p instanceof Knight)
            return 3;
        if (p instanceof Bishop)
            return 3;
        if (p instanceof Rook)
            return 5;
        if (p instanceof Queen)
            return 9;
        if (p instanceof King)
            return 1000;
        return 0;
    }

    private double getWeight(Move m, Piece moved) {
        String key = m.toKey(moved);
        return weights.getOrDefault(key, 0.0);
    }

    public void recordPlayedMove(Move move, Piece piece) {
        moveHistory.add(move.toKey(piece));
    }

    public void gameOver(int reward) {

        double r = reward;

        for (String key : moveHistory) {
            double old = weights.getOrDefault(key, 0.0);
            double update = learningRate * r;
            double nw = old + update;
            weights.put(key, nw);
        }

        moveHistory.clear();
        if (saveWeightsAfterGame) saveWeights();
    }

    private boolean loadWeights() {
        File file = new File(weightsFile);
        if (!file.exists()) return true;

        Properties stored = new Properties();
        try (FileReader reader = new FileReader(file)) {
            stored.load(reader);
        } catch (IOException | IllegalArgumentException ex) {
            System.out.println("AI: using zero move weights for this game: " + ex.getMessage());
            return false;
        }

        for (String key : stored.stringPropertyNames()) {
            try {
                double weight = Double.parseDouble(stored.getProperty(key));
                if (Double.isFinite(weight)) weights.put(key, weight);
            } catch (NumberFormatException ignored) {
                // A bad value can be skipped while preserving the other stored weights.
            }
        }
        System.out.println("AI: loaded weights=" + weights.size());
        return true;
    }

    private void saveWeights() {

        try (FileWriter fw = new FileWriter(weightsFile)) {

            Properties p = new Properties();

            for (Map.Entry<String, Double> e : weights.entrySet()) {

                p.setProperty(e.getKey(), e.getValue().toString());
            }

            p.store(fw, "AI move weights");
            System.out.println("AI: saved weights=" + weights.size());

        } catch (IOException e) {
            System.out.println("AI: couldn't save weights: " + e.getMessage());
        }
    }
}
