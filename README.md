# Dots and Boxes

A Java Swing implementation of [Dots and Boxes](https://en.wikipedia.org/wiki/Dots_and_Boxes)
with an AI that plays **perfectly**: on every supported board it computes the exact
game-theoretic value of the position and plays a move that achieves it.

You are **Blue**, the AI is **Red**. Draw a line by clicking two adjacent dots (click the
first dot again to cancel). Completing the fourth side of a box claims it and you move
again. Nobody is ever forced to take a box. Most boxes wins.

## Demo

[![Two games on the 4 × 4 dot board (click to play the video)](docs/demo-thumbnail.png)](docs/demo.mp4)

[Watch the demo](docs/demo.mp4) (90 s). It shows two games on the 4 × 4 dot board:
- **You start:** the AI wins 7–2.
- **The AI starts:** you win 5–4. On this board the first player loses with perfect play.
  Once the status line said "you win by 1", the AI couldn't do better than that.

## Running

Requires a JDK 17 or newer.

```bash
# build
javac --release 17 -d bin $(find src -name '*.java')
# run
java -cp bin Driver
```

On launch you pick a board and who moves first. While the AI thinks, the window stays
responsive. After each AI decision the status line shows what perfect play guarantees from
there, e.g. "With best play from here, AI wins by 2".

## Supported boards

Every board below is solved exactly. "Value" is the first player's final margin when both
sides play perfectly.

| Board (dots) | Boxes | Edges | Value for the first player |
|---|---|---|---|
| 3 × 3 | 2 × 2 | 12 | +2 (wins 3–1) |
| 3 × 4 | 2 × 3 | 17 | −2 (loses 2–4) |
| 4 × 3 | 3 × 2 | 17 | −2 |
| 3 × 5 | 2 × 4 | 22 | +2 (wins 5–3) |
| 5 × 3 | 4 × 2 | 22 | +2 |
| 4 × 4 | 3 × 3 | 24 | −3 (loses 3–6) |
| 4 × 5 | 3 × 4 | 31 | 0 (draw 6–6) |
| 5 × 4 | 4 × 3 | 31 | 0 |

## How the AI works

All AI code is in `src/engine`; the GUI only draws, takes clicks and runs the AI on a
background thread.

- **Exact search.** `value(S)` = boxes the player to move will still take minus boxes the
  opponent will still take, from edge set `S`. It doesn't depend on the score or on who is
  to move, so the solver (`Solver`) is a plain negamax alpha–beta over bitboards with no
  depth limit and no evaluation function. A move that completes `k` boxes is worth
  `k + value(child)` (same player again), any other move `−value(child)`. Root values are
  found with MTD(f) null-window searches.
- **Transposition table.** Two-bound entries keyed by the canonical position under the
  board's mirror (and, on square boards, transpose) symmetries. Because values depend only
  on the position, the table stays valid across moves and across games.
- **Capture rule.** From each box with 3 sides drawn the solver follows the run of forced
  captures. A free box is always taken first. The only real choices are at the end of a
  half-open run of exactly 2 boxes (take both, or decline and hand them back) and a closed
  run of exactly 4 (take all, or leave two dominoes). The search decides whether keeping
  control is worth it. Nothing is assumed.
- **Quiet moves.** Safe moves first (centre-out), then sacrifices. Sacrifices are always
  searched. Two border edges of the same box are equivalent, so only one is generated.
- **Simple endgames.** When every unfinished box has exactly 2 sides undrawn, the position
  is a set of independent chains and loops, and its value comes from Allcock's exact
  formula (`EndgameSolver`) instead of search.
- **Opening table.** On 3 × 4 / 4 × 3 boxes the first few positions are the slowest to
  solve, so every AI-to-move position with at most 3 edges drawn is precomputed
  (`OpeningData`, 246 entries per orientation).
- **Decisions** (`AiPlayer`): a single candidate move is played at once (FORCED); otherwise
  the opening table (BOOK) or an exact solve (SOLVED). A 15 s hard cap exists only as a
  safety net. If it is ever hit the AI plays a legal but unproven move (FALLBACK) and
  says so in the status line. Tests assert this never happens on the supported boards.

Because the AI plays a value-preserving move every turn, its guaranteed margin can only stay
the same or grow when you make a mistake.

## Tests

```bash
javac --release 17 -d bin $(find src -name '*.java')
javac --release 17 -cp bin -d testbin $(find test -name '*.java')
# fast suite
java -ea -cp bin:testbin engine.TestMain
# slow suite (3x4 root values, table re-verification and rebuild, more self-play, timings)
java -ea -cp bin:testbin engine.TestMain --slow
```

The tests check the solver against a brute-force oracle on 44,000 random positions per run
(every board up to 3 × 3 boxes, endgame shortcut on and off). They also cover the endgame
formula, the capture rule, abort safety, regression positions for the old AI's bugs, the
opening table, and full games of AI vs AI, AI vs random and AI vs greedy.

## Regenerating the opening table

Only needed if the solver or the edge numbering changes (takes about 30 s):

```bash
java -cp bin engine.BookBuilder > src/engine/OpeningData.java
```

## Project layout

| File | Role |
|------|------|
| `Driver.java` | Entry point; board and first-player pickers |
| `DotsAndBoxes.java` | Top-level window; restarts a game in place |
| `GamePanel.java` | Rendering, mouse input, AI background thread |
| `Dot.java` | A grid point and its pixel position |
| `engine/Board.java` | Geometry, edge numbering, rule helpers |
| `engine/Symmetry.java` | Board symmetries and canonical positions |
| `engine/TranspositionTable.java` | Two-bound table of solved values |
| `engine/Solver.java` | Capture runs, move generation, alpha–beta, MTD(f), best move |
| `engine/EndgameSolver.java` | Exact values of chain/loop endgames |
| `engine/OpeningBook.java`, `OpeningData.java`, `BookBuilder.java` | Opening table and its generator |
| `engine/AiPlayer.java`, `Decision.java` | One AI decision: FORCED / BOOK / SOLVED / FALLBACK |
| `engine/GameState.java` | The authoritative game model |
| `test/engine/` | Test suite (`TestMain`), brute-force oracle, position parser, match runner |

## References

- E. Berlekamp, *The Dots-and-Boxes Game: Sophisticated Child's Play* (2000).
- D. Allcock, "Best play in Dots and Boxes endgames", *Int. J. Game Theory* (2021).
- J. Barker & R. Korf, "Solving Dots-And-Boxes", AAAI 2012.
- A. Sierra Ballarín, *Combinatorial Game Theory: The Dots-and-Boxes Game*, UPC (2015).
