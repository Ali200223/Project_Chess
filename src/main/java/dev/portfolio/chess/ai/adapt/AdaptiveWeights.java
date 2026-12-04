package dev.portfolio.chess.ai.adapt;

import dev.portfolio.chess.engine.Move;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

public final class AdaptiveWeights {
    static final double LIMIT = 25.0;

    private final Path file;
    private final double learningRate;
    private final Map<String, Double> weights = new HashMap<>();

    public AdaptiveWeights(Path file, double learningRate) {
        if (!Double.isFinite(learningRate) || learningRate <= 0 || learningRate > 1) {
            throw new IllegalArgumentException("Adaptation rate must be in (0, 1]");
        }
        this.file = file.toAbsolutePath();
        this.learningRate = learningRate;
        load();
    }

    public static String key(String position, Move move) {
        return position + "|" + move.coordinates();
    }

    public int preference(String key) {
        return (int) Math.round(weights.getOrDefault(key, 0.0));
    }

    public void update(String key, int reward) {
        if (reward < -1 || reward > 1) throw new IllegalArgumentException("Invalid outcome reward");
        if (reward != 0) {
            weights.compute(key, (k, old) -> Math.clamp((old == null ? 0 : old) + reward * learningRate * LIMIT,
                -LIMIT, LIMIT));
        }
    }

    private void load() {
        if (!Files.isRegularFile(file)) return;
        try (Reader reader = Files.newBufferedReader(file)) {
            Properties properties = new Properties();
            properties.load(reader);
            for (String key : properties.stringPropertyNames()) {
                try {
                    double value = Double.parseDouble(properties.getProperty(key));
                    if (Double.isFinite(value)) weights.put(key, Math.clamp(value, -LIMIT, LIMIT));
                } catch (NumberFormatException ignored) {
                    // An invalid entry does not prevent loading the remaining preferences.
                }
            }
        } catch (IOException | IllegalArgumentException ex) {
            System.err.println("Advanced AI: couldn't load preferences: " + ex.getMessage());
        }
    }

    public void save() throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), ".chess-preferences-", ".tmp");
        try {
            Properties properties = new Properties();
            weights.forEach((key, value) -> properties.setProperty(key, value.toString()));
            try (Writer writer = Files.newBufferedWriter(temporary)) {
                properties.store(writer, "Bounded chess move preferences");
            }
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
