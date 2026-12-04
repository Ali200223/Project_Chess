# P2 benchmark results

Measured on 2026-12-03 on macOS ARM64 with Temurin 21.0.12.1. The full harness completed in 17.310 s with a 256 MiB JVM heap cap. Peak used memory reported separately by the JVM was 37.0 MiB in G1 Eden, 2.3 MiB in Old Gen, and 0.6 MiB in Survivor. Those are independent pool peaks. Process RSS was unavailable in the execution environment.

## Fixed-depth search

Each fixture and strategy used three JVM warm-up searches and five measured searches at depth 3. Times are medians. Moves, scores, and visited-node counts were identical across repetitions for each configuration. The three material-only search variants returned the same score on every fixture.

| Position | Score (cp) | Unpruned nodes / ms | Alpha-beta nodes / ms | + ordering nodes / ms |
|---|---:|---:|---:|---:|
| Initial | 0 | 9,323 / 36.570 | 524 / 1.893 | 524 / 2.939 |
| Kiwipete | +330 | 99,950 / 510.938 | 23,894 / 125.030 | 2,475 / 13.716 |
| Capture and recapture | +400 | 5,502 / 18.713 | 773 / 2.443 | 358 / 1.194 |
| Rook and pawn endgame | +100 | 3,018 / 10.340 | 458 / 1.381 | 333 / 1.011 |

In Kiwipete, the three configurations evaluated 97,862, 22,966 and 2,341 positions and cut off 0, 833 and 82 branches respectively. All selected `e2a6`. Move ordering added overhead in the initial position, where it could not decrease the node count. It reduced visits by 89.6% in Kiwipete relative to unordered alpha-beta.

Under the same depth and ordering, Kiwipete's positional evaluator took 18.876 ms with 2,475 nodes. Iterative positional search took 21.029 ms with 2,694 total nodes, including earlier depths. Adding quiescence at two plies took 43.588 ms with 5,009 nodes and selected `d5e6`. These configurations use different evaluation horizons and may return different scores.

The separately compiled P0 and P1-compatible legacy Hard engines both played `g8h6` after `e2e4` with seed 42. The median for P0 was 4.679 ms and the median for the P1-compatible engine was 3.456 ms. Those five samples per engine include board and player setup and seed loading. The P0 opening probe exercises a position in which both engines can use the same move sequence, even though P0 has known rules defects.

## Tactical fixtures and gameplay profiles

The five fixtures comprise mate in one, mate in two, a poisoned capture, a forced defensive evasion, and promotion. The mate-in-two fixture was searched at depth 3 and the others at depth 1. Material-only and positional search without quiescence each solved **4/5**. Two-ply quiescence solved **5/5** by choosing `d8h4` and avoiding the pawn recapture after `d8d5`. The tactical positions are local synthetic fixtures. Kiwipete and the rook and pawn endgame are positions 2 and 3 from the published perft dataset. [Exact fixture positions](../src/test/java/dev/portfolio/chess/fixtures/BenchmarkPositions.java), [Perft dataset](https://chessprogramming.org/Perft_Results)

With seed 42, Easy reached depth 2 in 0.78 ms from the initial position and 6.63 ms from Kiwipete. Normal reached depth 4 in 24.74 ms and 260.29 ms. Hard reached depths 5 and 4 by its 1,500 ms deadline. Those are achieved depths for two sampled positions, with machine load and position complexity affecting results.

## Colour-swapped games

Two opening sequences were played with the candidate on each side. Both players had a 1,500 visited-node budget per move and a 1,500 ms backstop. No game used the wall-clock backstop. A cap of 72 additional plies kept game length bounded. Capped games are recorded separately.

| Candidate against control | Games | Wins | Losses | Rule draws | Capped |
|---|---:|---:|---:|---:|---:|
| Positional evaluation against material only | 4 | 2 | 0 | 0 | 2 |
| Quiescence against matching positional search | 4 | 1 | 1 | 0 | 2 |

The sample is too small to estimate general playing strength. A fixed visited-node budget also allows a different amount of computation per visit across configurations.

## Outcome-based preferences

In a controlled test, 20 scripted Black wins credited `g8h6` after `e2e4`. The held-out position begins with `d2d4`. The advanced search used the same depth-one material evaluation with bounded adaptation enabled or disabled.

| Configuration | After `e2e4` | Held-out `d2d4` | Observed weight |
|---|---|---|---|
| Advanced adaptation disabled | `b8c6` | `b8c6` | None |
| Original adaptation on legacy Hard | `g8h6` | `g8h6` | Shared weight grew from 2 to about 16 |
| Advanced bounded adaptation | `g8h6` | `b8c6` | 25 in training position, zero in held-out position |

The experiment demonstrates persistence, scope and influence, and isolates one way an outcome-only reward can favour a move without evaluating its contribution. Scripted rewards and a single held-out position supply no evidence of improved playing strength.

## P3 package migration verification

On 2026-12-04, a fresh run from the checksummed P2 checkpoint and a P3 run on Java 21 ARM64 matched the recorded P2 results across all 24 fixed-depth rows. Depth, selected move, root score, visits, evaluations, and cutoffs matched in every row. The full P3 suite also reproduced tactical totals of 4/5, 4/5, and 5/5, both paired-game outcomes, and the original and bounded adaptation observations.

| Kiwipete, depth 3 | Fresh P2 median | P3 median |
|---|---:|---:|
| Unpruned material | 616.215 ms | 536.803 ms |
| Unordered alpha-beta | 138.198 ms | 134.095 ms |
| Ordered alpha-beta | 14.253 ms | 14.349 ms |

These are single-session timings. The equal node counts and scores verify behavioural parity. Additional controlled measurements would be needed to attribute timing differences to the packaging changes.
