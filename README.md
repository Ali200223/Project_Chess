# Java Chess

A Java 21 terminal chess game with human-vs-human, a legacy computer opponent, and an advanced computer opponent that can play either colour. Classic and Blitz modes support optional rules for disabling castling or ending the game on a queen capture.

## Build, test, and play

Use a Java 21 JDK. Maven Wrapper 3.3.4 downloads the pinned Maven 3.9.16 distribution and verifies its checksum. The first build also downloads the test and build dependencies.

```sh
./mvnw --batch-mode clean verify
java -jar target/project-chess-1.0.0-SNAPSHOT.jar
```

On Windows use `mvnw.cmd --batch-mode clean verify`. The JAR can be copied to another directory and launched there with Java 21. Use `./mvnw test` for JUnit and perft without the packaged-JAR integration suite. `verify` also runs all packaged CLI scenarios and writes the JaCoCo report to `target/site/jacoco/index.html`. The build uses JUnit Jupiter 5.13.4 and JaCoCo 0.8.14. The application has no external runtime dependencies.

In the first menu choose `1` for the legacy opponent, `2` for human vs human, `3` to play White against the advanced opponent, or `4` to play Black against it. Enter coordinates such as `e2e4` or `a7a8n`. For promotion, append `q`, `r`, `b`, or `n`. Omitting the suffix selects a queen. Use `resign` to concede or `quit` to leave. EOF also ends the session.

Type `claim` for a current threefold or fifty-move draw claim, or `claim <move>` if an intended legal move would meet either condition. A successful intended-move claim ends the game at the current position. In human-vs-human mode, type `offer` before your move. The opponent can type `accept` or play on.

The JAR bundles the immutable legacy weight seed. It copies it into `.chess-runtime/ai_weights.properties` in the run directory if no runtime file exists. To use an existing legacy-format file, start Java with `-Dchess.weights=/path/to/runtime-weights.properties` before `-jar`.

## AI and engine architecture

| Package | Responsibility |
|---|---|
| `dev.portfolio.chess` | `Main`, the JAR entry point |
| `game`, `config`, `console` | Turn loop and monotonic Blitz clock, game options, input, and board rendering |
| `engine`, `engine.piece` | Position and rule enforcement, immutable moves, pieces, and game outcomes |
| `player` | Player contract, legacy computer, and advanced computer |
| `ai.search`, `ai.eval`, `ai.adapt` | Search and statistics, configurable evaluation, and optional weight persistence |

The engine validates submitted moves and keeps unchecked application private. Piece movement uses a read-only board interface. Search works on copies, with an engine-owned analysis result containing legal moves and the corresponding outcome. Console code handles rendering and input.

Legacy Easy and Normal evaluate one ply, and legacy Hard searches up to two plies. The advanced AI uses Negamax and alpha-beta pruning, capture and promotion ordering, iterative deepening, and bounded quiescence. It evaluates material, piece activity, pawn structure, king safety, and endgame features in centipawns. Draws score zero. Mate-distance scores favour faster wins and delay forced losses. When interrupted, the advanced AI uses its last completed search or a legal fallback. The game loop checks the clock before applying it.

| Advanced profile | Maximum depth | Time per move | Visited-node cap | Quiescence depth |
|---|---:|---:|---:|---:|
| Easy | 2 | 120 ms | 15,000 | 1 |
| Normal | 4 | 750 ms | 90,000 | 2 |
| Hard | 8 | 1,500 ms | 300,000 | 3 |

Set JVM options before `-jar` to tune search. Supported options include `-Dchess.depth=4`, `-Dchess.time.ms=500`, `-Dchess.nodes=30000`, `-Dchess.qdepth=0`, `-Dchess.evaluation=material`, and `-Dchess.seed=42`. The seed controls tied root move ordering. Time limits can still affect completed depth.

Enable optional advanced adaptation with `-Dchess.adapt.rate=0.2`, with valid rates in `(0, 1]`. It stores position-specific preferences in `.chess-runtime/advanced-preferences.properties`, or in the directory set by `-Dchess.adapt.dir`. Preferences stay within ±25 and can affect selection among equal-scoring moves. Legacy and advanced preferences use separate files.

## Benchmarks and perft

The benchmark profile adds test-only benchmark sources without running them during normal builds. Run the fixed-position search suite, tactical tests, paired games, and adaptation experiment with:

```sh
./mvnw -Pbenchmarks test-compile
java -Xms64m -Xmx256m -cp "target/classes:target/test-classes" \
  dev.portfolio.chess.benchmark.SearchBenchmark all
java -Xms64m -Xmx256m -cp "target/classes:target/test-classes" \
  dev.portfolio.chess.benchmark.LegacyBenchmark src/main/resources/ai_weights.properties
java -cp "target/classes:target/test-classes" dev.portfolio.chess.game.Perft --divide 3
```

Use `;` in the classpath on Windows. The search benchmark also accepts `search`, `paired`, and `adaptation`. Perft's divide accepts an optional six-field FEN. The automated perft suite checks the published reference positions and the starting position through depth 5. It counts legal leaves independently of game-level repetition, move-count, and material draws. [Benchmark results and method](benchmarks/RESULTS.md), [Perft fixtures](src/test/java/dev/portfolio/chess/game/PerftTest.java)

## Limitations

Complex dead positions and corresponding timeout draws still require reachability analysis beyond the implemented common material cases. Blocking human input delays timeout notification until a line or EOF arrives. At the hard quiescence frontier, a subsequent unresolved check is scored neutral. The playing-strength sample is small, and adaptation experiments have yet to establish a strength gain.

The local `baseline/` directory holds preserved versions for recovery and comparison and is excluded from Git. Hosted CI is configured for Linux, macOS, and Windows. Verification of hosted runners is pending.
