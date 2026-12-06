package dev.portfolio.chess.console;

import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(30)
final class PackagedCliIT {
    private static final String PROMPT = "Enter your move (e.g. e2e4):";
    private static final Pattern ANSI = Pattern.compile("\\x1b\\[[0-9;]*m");
    private static final Pattern LEGACY_MOVE = Pattern.compile("AI (?:\\(random\\) )?chooses:? ([a-h][1-8])-([a-h][1-8])");
    private static final String ADVANCED_MOVE = "Advanced AI: [a-h][1-8][a-h][1-8], depth ";
    private static final String CLASSIC = "2\n\n\n\n";
    private static final String CASTLE = "g1f3\na7a6\ne2e4\na6a5\nf1e2\nb7b6\ne1g1\n";

    @TempDir
    Path workingDirectory;

    record Delay(int promptCount, long milliseconds, String input) {}
    record Scenario(String name, String input, List<String> expected, Delay delay, List<String> vmOptions) {
        @Override public String toString() { return name; }
    }

    private static Scenario usual(String name, String input, String... expected) {
        return new Scenario(name, input, List.of(expected), null, List.of());
    }

    static Stream<Scenario> scenarios() {
        List<Scenario> cases = new ArrayList<>(List.of(
            usual("mate", CLASSIC + "junk\ne2e5\nf2f3\ne7e5\ng2g4\nd8h4\n", "Mode: Human vs Human",
                "(?m)^8 {3}♜ {5}♞ {5}♝ {5}♛ {5}♚ {5}♝ {5}♞ {5}♜ {3}$",
                "(?m)^7 {3}♟\uFE0E(?: {5}♟\uFE0E){7} {3}$", "(?m)^2 {3}♙(?: {5}♙){7} {3}$",
                "(?m)^1 {3}♖ {5}♘ {5}♗ {5}♕ {5}♔ {5}♗ {5}♘ {5}♖ {3}$", "Illegal move:.*Illegal move:",
                "White is in check", "Black wins by checkmate"),
            usual("pawn-capture", CLASSIC + "e2e4\nd7d5\ne4d5\n", "White score: 1 \\| Black score: 0", "Game abandoned"),
            usual("castle-on", CLASSIC + CASTLE, "Castling: ON", "(?m)^1 {3}♖ {5}♘ {5}♗ {5}♕ {11}♖ {5}♔ {9}$"),
            usual("castle-off", "2\nN\n\n\n" + CASTLE, "Castling: OFF", "Illegal move: Move not legal"),
            usual("queen-variant", "2\n\nY\n\ne2e4\ne7e5\nd1h5\nd8h4\nh5h4\n", "Capture-Queen-Wins: ON",
                "White score: 9", "White wins by capturing the queen!"),
            usual("menu-text", "banana\n" + CLASSIC, "Invalid selection.*Mode: Human vs Human", "Game abandoned"),
            usual("menu-out-of-range", "9\n" + CLASSIC, "Invalid selection.*Mode: Human vs Human", "Game abandoned"),
            new Scenario("blitz-late", "2\n\n\n2\n1\n", List.of("Time Left.*White's time is up! Black wins!"),
                new Delay(1, 1200, "e2e4\n"), List.of()),
            new Scenario("blitz-retry", "2\n\n\n2\n1\nzzz\n", List.of("Illegal move:.*White's time is up! Black wins!"),
                new Delay(2, 1200, "e2e4\n"), List.of()),
            usual("blitz-zero", "2\n\n\n2\n0\n-2\n1\nquit\n", "Enter a positive.*Enter a positive", "Game abandoned"),
            usual("fivefold", CLASSIC + "g1f3\ng8f6\nf3g1\nf6g8\n".repeat(4) + "e2e4\n", "Fivefold repetition. Draw."),
            usual("agreement", CLASSIC + "offer\ne2e4\naccept\n", "White offers a draw", "Draw by agreement"),
            usual("intended-claim", CLASSIC + "g1f3\ng8f6\nf3g1\nf6g8\ng1f3\ng8f6\nf3g1\nclaim f6g8\n",
                "Draw claimed by threefold repetition"),
            new Scenario("advanced-white-adapts", "4\n\n\n\n1\nresign\n",
                List.of("White's turn.*" + ADVANCED_MOVE + ".*Black's turn.*White wins by resignation"),
                null, List.of("-Dchess.adapt.rate=0.2")),
            usual("advanced-blitz", "3\n\n\n2\n2\n3\ne2e4\nquit\n",
                "Game Mode: BLITZ", ADVANCED_MOVE + "[0-8]", "Game abandoned"),
            new Scenario("advanced-overrides", "3\n\n\n\n3\ne2e4\nquit\n",
                List.of(ADVANCED_MOVE + "1,", "Game abandoned"),
                null, List.of("-Dchess.depth=1", "-Dchess.evaluation=material", "-Dchess.qdepth=0"))
        ));
        String[] levels = {"EASY", "NORMAL", "HARD"};
        for (int i = 0; i < levels.length; i++) {
            String difficulty = Integer.toString(i + 1);
            String level = levels[i];
            cases.add(new Scenario("legacy-" + level, "1\n\n\n2\n2\n" + difficulty + "\ne2e4\n",
                List.of("AI Difficulty: " + level, "AI: loaded weights=25", "AI (?:\\(random\\) )?chooses",
                    "White's time is up! Black wins!", "AI: saved weights=2[56]"),
                new Delay(2, 2200, "g1f3\n"), List.of()));
            cases.add(usual("advanced-" + level, "3\nN\nY\n\n" + difficulty + "\ne2e4\nquit\n",
                "AI Difficulty: " + level, "Castling: OFF", "Capture-Queen-Wins: ON", ADVANCED_MOVE + "[0-8],",
                "Game abandoned"));
        }
        return cases.stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenarios")
    void startsPackagedApplicationOutsideSourceDirectory(Scenario scenario) throws Exception {
        Path jar = Path.of(System.getProperty("chess.test.jar")).toAbsolutePath();
        byte[] packagedSeed = bundledSeed(jar);
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        List<String> command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", executable).toString(),
            "-Xmx192m", "-Duser.language=en", "-Duser.country=US", "-Dchess.seed=42",
            "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8"));
        // Include code exercised by the packaged child process in the same local coverage report.
        java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
            .filter(argument -> argument.startsWith("-javaagent:") && argument.contains("org.jacoco"))
            .forEach(command::add);
        command.addAll(scenario.vmOptions());
        command.add("-jar");
        command.add(jar.toString());

        Path transcript = workingDirectory.resolve("console.txt");
        Process process = new ProcessBuilder(command).directory(workingDirectory.toFile())
            .redirectErrorStream(true).redirectOutput(transcript.toFile()).start();
        try {
            try (BufferedWriter input = new BufferedWriter(new OutputStreamWriter(
                    process.getOutputStream(), StandardCharsets.UTF_8))) {
                input.write(scenario.input());
                input.flush();
                if (scenario.delay() != null) {
                    waitForPrompt(process, transcript, scenario.delay().promptCount());
                    Thread.sleep(scenario.delay().milliseconds());
                    assertTrue(process.isAlive(), () -> read(transcript));
                    input.write(scenario.delay().input());
                    input.flush();
                }
            }
            assertTrue(process.waitFor(12, TimeUnit.SECONDS), () -> "CLI did not exit: " + read(transcript));
            String output = ANSI.matcher(read(transcript)).replaceAll("");
            assertEquals(0, process.exitValue(), output);
            assertFalse(output.contains("Exception"), output);
            for (String pattern : scenario.expected()) {
                assertTrue(Pattern.compile(pattern, Pattern.DOTALL).matcher(output).find(), () -> pattern + "\n" + output);
            }
            if (scenario.name().equals("blitz-late") || scenario.name().equals("blitz-retry")) {
                assertFalse(output.contains("White score:"), output);
            }
            if (scenario.name().startsWith("legacy-")) {
                verifyLegacyWeightUpdate(scenario.name(), output, packagedSeed);
            }
            if (scenario.name().equals("advanced-white-adapts")) {
                Map<String, Double> saved = fromFile(workingDirectory.resolve(".chess-runtime/advanced-preferences.properties"));
                assertEquals(1, saved.size());
                assertEquals(5.0, saved.values().iterator().next());
                try (var files = Files.list(workingDirectory.resolve(".chess-runtime"))) {
                    assertEquals(1, files.count());
                }
            }
            org.junit.jupiter.api.Assertions.assertArrayEquals(packagedSeed, bundledSeed(jar));
            assertFalse(Files.exists(workingDirectory.resolve("ai_weights.properties")));
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    private void verifyLegacyWeightUpdate(String scenario, String output, byte[] seed) throws IOException {
        Map<String, Double> original;
        try (InputStream input = new java.io.ByteArrayInputStream(seed)) {
            original = properties(input);
        }
        Map<String, Double> persisted = fromFile(workingDirectory.resolve(".chess-runtime/ai_weights.properties"));
        var changed = persisted.entrySet().stream()
            .filter(entry -> !entry.getValue().equals(original.get(entry.getKey()))).toList();
        var chosen = LEGACY_MOVE.matcher(output);
        assertTrue(chosen.find(), output);
        assertEquals(1, changed.size(), output);
        var entry = changed.getFirst();
        assertTrue(entry.getKey().startsWith(chosen.group(1) + chosen.group(2)) && entry.getKey().endsWith("_B"), output);
        double rate = switch (scenario) {
            case "legacy-EASY" -> 0.3;
            case "legacy-NORMAL" -> 0.5;
            case "legacy-HARD" -> 0.7;
            default -> throw new IllegalArgumentException(scenario);
        };
        assertEquals(rate, entry.getValue() - original.getOrDefault(entry.getKey(), 0.0), 1e-10);
        assertTrue(persisted.keySet().containsAll(original.keySet()));
    }

    private static Map<String, Double> fromFile(Path file) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            return properties(input);
        }
    }

    private static Map<String, Double> properties(InputStream input) throws IOException {
        Properties data = new Properties();
        data.load(input);
        Map<String, Double> values = new HashMap<>();
        data.forEach((key, value) -> values.put(key.toString(), Double.parseDouble(value.toString())));
        return values;
    }

    private static byte[] bundledSeed(Path jar) throws IOException {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            var seed = zip.getEntry("ai_weights.properties");
            assertNotNull(seed, "Executable JAR must contain the immutable seed");
            try (InputStream input = zip.getInputStream(seed)) {
                return input.readAllBytes();
            }
        }
    }

    private static void waitForPrompt(Process process, Path transcript, int promptCount) throws InterruptedException {
        long start = System.nanoTime();
        while (process.isAlive() && System.nanoTime() - start < TimeUnit.SECONDS.toNanos(12)) {
            if (read(transcript).split(Pattern.quote(PROMPT), -1).length > promptCount) return;
            Thread.sleep(25);
        }
        throw new AssertionError("Expected move prompt " + promptCount + "\n" + read(transcript));
    }

    private static String read(Path transcript) {
        try {
            return Files.readString(transcript, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }
}
