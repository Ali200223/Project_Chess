# Java Chess

A Java 21 terminal chess game with human-vs-human and human-vs-computer play. The game supports Classic and Blitz modes, three difficulty levels for each computer opponent, and optional rules for disabling castling or ending the game on a queen capture.

## Build and play

Run from the project directory with a Java 21 JDK.

```sh
classes=$(mktemp -d)
javac --release 21 -encoding UTF-8 -Xlint:all -d "$classes" ./*.java
java -cp "$classes" Main
```

At the first menu, choose `1` for the legacy opponent, `2` for human vs human, `3` to play White against the advanced opponent, or `4` to play Black against it.

Enter moves as `e2e4`. Enter a promotion as `a7a8q`, `a7a8r`, `a7a8b`, or `a7a8n`. Four-character promotion input selects a queen. Use `resign` to concede or `quit` to leave the game. EOF also exits cleanly.

Use `claim` to claim an already reached threefold repetition or fifty-move draw. Use `claim <move>` if an intended legal move would meet either condition. A successful claim based on an intended move ends the game at the current position. An unsuccessful claim leaves the turn running. In human-vs-human games, type `offer` before your move to send a draw offer with it. The opponent can type `accept` or play a move to decline.

Blitz uses monotonic elapsed time. The console waits for the current input line or EOF before reporting that a player ran out of time. A late move cannot change the board, and invalid input continues to consume time. Dead-position adjudication covers bare kings, a king and one minor against a king, and positions with bishops confined to one square colour as the only non-king pieces. Timeout draws also cover an opponent with a bare king or supported insufficient material against a bare king. Other positions that require reachability analysis can still be scored as wins on time.

The unmodified weight seed is `ai_weights.properties`. AI games use `.chess-runtime/ai_weights.properties` by default, copying the seed on first use when launched from the project directory. To use a different file, start Java with `-Dchess.weights=/path/to/runtime-weights.properties`. The legacy opponent uses one-ply material scoring on Easy and Normal and up to two plies on Hard. It persists move preferences updated from game outcomes.

## Advanced opponent

Recursive Negamax evaluates the position for the side to move. The evaluator reports centipawns from White's perspective, and search flips the sign for Black. Draws score zero. A terminal win or loss scores near ±30,000, adjusted by distance so the engine favours faster wins and delays forced losses. An optional draw claim is a zero-score choice and can be passed over for a winning continuation.

Alpha-beta pruning, capture and promotion ordering, and the previous completed iteration's preferred move guide iterative deepening. Quiescence tries captures, promotions, and legal evasions when in check. At its hard frontier it tries an evasion and treats a subsequent unresolved check as neutral. Search retains the last completed iteration and supplies a legal fallback if interrupted before depth one. The game loop checks the clock again before applying the move.

| Profile | Maximum depth | Time per move | Visited-node cap | Quiescence depth |
|---|---:|---:|---:|---:|
| Easy | 2 | 120 ms | 15,000 | 1 |
| Normal | 4 | 750 ms | 90,000 | 2 |
| Hard | 8 | 1,500 ms | 300,000 | 3 |

The advanced defaults use material, piece-square tables, mobility, centre control, king safety, pawn structure, development, and phase-dependent endgame scoring. JVM options before `-cp` can override depth, time, node count, quiescence, evaluation, and seed. For example, `-Dchess.depth=4 -Dchess.time.ms=500 -Dchess.nodes=30000 -Dchess.qdepth=0 -Dchess.evaluation=material -Dchess.seed=42`. An explicit seed fixes the ordering of otherwise tied root choices, although a wall-clock stop can still change completed depth.

Optional bounded adaptation is enabled with `-Dchess.adapt.rate=0.2`, with valid rates in `(0, 1]`. It stores position-specific preferences in `.chess-runtime/advanced-preferences.properties`, or under the directory passed to `-Dchess.adapt.dir`. Preferences stay within ±25 and can affect selection among equal-scoring moves through ordering. Game outcome supplies the update for the moves that were played. The original seed and legacy runtime file are separate.

## Regression tests and perft

```sh
javac --release 21 -encoding UTF-8 -Xlint:all -d "$classes" ./*.java tests/*.java benchmarks/*.java
java -cp "$classes" P0Regression
java -cp "$classes" EngineRegression
java -Xmx256m -cp "$classes" SearchRegression
java -Xmx256m -cp "$classes" Perft
java -Xmx256m -cp "$classes" Perft --divide 3
```

`Perft --divide <depth> '<FEN>'` accepts a six-field FEN for a custom position. A FEN fixture starts its repetition history at the supplied position. Perft counts legal leaves regardless of game-level repetition, move-count, or material draws. The exact initial and reference positions and expected counts are in [tests/Perft.java](tests/Perft.java), based on the [published perft results](https://chessprogramming.org/Perft_Results). For the standard rules, see the [FIDE Laws of Chess](https://handbook.fide.com/chapter/E012023).

## Benchmarks

Run from the project directory after compiling the tests and benchmark sources.

```sh
java -Xms64m -Xmx256m -cp "$classes" SearchBenchmark all
java -Xms64m -Xmx256m -cp "$classes" LegacyBenchmark ai_weights.properties
p0_classes=$(mktemp -d)
javac --release 21 -encoding UTF-8 -d "$p0_classes" baseline/p0/*.java benchmarks/LegacyBenchmark.java
java -Xms64m -Xmx256m -cp "$p0_classes" LegacyBenchmark baseline/p0/ai_weights.properties
```

`SearchBenchmark` also accepts `search`, `paired`, and `adaptation` to run a subset. See [benchmark findings](benchmarks/RESULTS.md) for positions, methods, and measurements.

## Preserved baselines

`baseline/p0/` contains the 19 original Java sources, the original weights, and the original board notes. Compile it separately from the current application because both use the same class names. When running P0, use a separate runtime directory with its own copy of the seed so the baseline weights stay intact.

`baseline/p1/` contains the exact pre-P2 working sources, tests, and supporting files. Verify it from the project directory with `(cd baseline/p1 && shasum -a 256 -c SHA256SUMS)`. Compile either checkpoint separately from the active sources.
