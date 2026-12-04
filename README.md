# Java Chess

I used an existing Java terminal chess game as a starting point to explore how a computer chooses a move. The original opponent looked ahead one or two plies (individual turns) and scored positions mainly by material. I wanted to see how much difference it makes to look deeper, try promising moves first, or score a position differently.

## What I explored

The engine asks each piece for possible moves, then checks whether each move leaves its own king safe. I used perft, which counts legal move sequences to a fixed depth, to check that logic against reference positions.

The advanced opponent uses Negamax to look ahead through alternating turns. Alpha-beta pruning skips lines that cannot affect the choice, and move ordering helps find those cutoffs earlier. Iterative deepening keeps the best move from the last completed depth. Quiescence looks a little further when a capture or check could make the position misleading at the usual search limit.

On the Kiwipete test position at depth 3, unpruned search visited **99,950** nodes. Alpha-beta with move ordering visited **2,475** and returned the same score. That shows how much search work pruning and ordering saved on one position. The playing-strength and adaptive-weighting experiments are exploratory. [Benchmark results](benchmarks/RESULTS.md)

## Build and play

Use Java 21. The first run of the Maven Wrapper downloads Maven and the build dependencies.

```sh
./mvnw clean verify
java -jar target/project-chess-1.0.0-SNAPSHOT.jar
```

On Windows use `mvnw.cmd clean verify`. The menu offers two-player chess or a game against the legacy or advanced computer. Enter moves like `e2e4` or `a7a8n` for promotion. Type `quit` to leave. Mutable AI weights live in `.chess-runtime/` by default, separate from the seed bundled in the JAR.

To reproduce the search benchmark:

```sh
./mvnw -Pbenchmarks test-compile
java -Xms64m -Xmx256m -cp "target/classes:target/test-classes" \
  dev.portfolio.chess.benchmark.SearchBenchmark search
```

Use `;` in the classpath on Windows. The benchmark also accepts `all` for the tactical, paired-game, and adaptation experiments.

## Limitations

The engine covers common dead positions and timeout draws. In Blitz, the terminal reports an expired clock when the player next submits input. At the hard quiescence limit, an unresolved check can score zero. The benchmark results describe the tested positions and do not establish a general playing-strength gain.
