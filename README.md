# Dots and Boxes

A Java Swing implementation of [Dots and Boxes](https://en.wikipedia.org/wiki/Dots_and_Boxes)
with a minimax AI opponent that plays real endgame chain strategy.

You are **Blue**, the AI is **Red**. Draw a line by clicking two adjacent dots.
Completing the fourth side of a box claims it and gives you another turn. Most
boxes wins.

## Running

Requires a JDK (17+; developed on 25).

```bash
javac -d bin src/*.java
java -cp bin Driver
```

On launch you pick the board size (3–8 dots per side) and who moves first.

## How the AI works

All of the AI lives in `GamePanel`.

- **Search** — minimax with alpha–beta pruning and *iterative deepening*: it
  searches depth 1, then 2, then 3… and keeps the best move from the last fully
  completed depth. A hard **per-move time budget** (`aiBudgetMs`, 750 ms) caps
  the cost on any board size, so the AI can never hang.
- **Move generation** — if any box can be completed, only completing moves are
  considered. Otherwise moves are split into *safe* (don't give a box a third
  side) and *sacrificial*, and safe moves are preferred.
- **Evaluation** — box difference plus the **long chain rule**: the player who
  moves first wants `(total dots + number of long chains)` to be even, the
  second player wants it odd. Whoever hits their target has *control*, which is
  worth roughly two boxes per remaining chain.
- **Endgame play** (`endgameMove`) — once every move is a sacrifice, greedy
  capture loses, so this takes over:
  - take the **last** region on the board whole,
  - on any earlier chain take all boxes **but two** and hand back a domino
    (the double-cross), forcing the opponent to open the next region,
  - for a **loop**, leave **four** — a loop's last move always double-captures,
    so it can't be trimmed to two.

Known limitations: branching ("Y") regions are treated like loops, and
multi-loop parity isn't modelled.

## Project layout

| File | Role |
|------|------|
| `Driver.java` | Entry point; board-size / first-player dialogs |
| `DotsAndBoxes.java` | Top-level `JFrame` |
| `GamePanel.java` | Rendering, mouse input, game state, and the entire AI |
| `Box.java` | One box: its four corner dots and drawn edges |
| `Line.java` | An edge between two dots |
| `Dot.java` | A grid point |

`GamePanel` also carries a small test seam (`HEADLESS_TEST`, `aiBudgetMs`,
`gameOver`) used by an out-of-tree headless harness that plays full games and
checks board-state invariants after every move.
