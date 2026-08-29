import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.ArrayList;
import java.util.Timer;

import javax.swing.JOptionPane;
import javax.swing.JPanel;

class GamePanel extends JPanel implements MouseListener {
	int rows, cols;

	// One AI decision (one Line placement) gets this many milliseconds to think,
	// no matter how big the board is. This - not a guessed depth - is what
	// actually guarantees the AI can never hang. Not final so a headless test
	// can turn it down for speed.
	long aiBudgetMs = 750;

	// Test seam. When true, aiTurn()/performAIMove() apply their state changes
	// synchronously instead of via Swing timers, and checkGameOver() just sets
	// `gameOver` instead of popping a dialog and calling System.exit. Lets a
	// headless harness drive a whole game on one thread. Never set in normal play.
	static boolean HEADLESS_TEST = false;
	boolean gameOver = false;
	int spacing = 100; // all this stuff was gonna be modular but I realized we dont need it to be
	int margin = 50;
	int startX = 50;
	int startY = 80;
	int dotSize = 10;
	int prefered = 1;
	int numClicked = 0;
	Dot tempD;
	Box[][] boxes;
	Dot[][] dots;
	boolean isAiPlayerOne = false;
	ArrayList<Line> lines = new ArrayList<>();
	ArrayList<Line> possibleLines = new ArrayList<>();

	private int currentPlayer = 1;
	private int[] scores = { 0, 0 };

	public GamePanel(int row, int col, boolean isAIStarting) {
		addMouseListener(this);
		setBackground(Color.WHITE); // set once here, NOT inside paintComponent (that can loop repaints)
		this.rows = row;
		this.cols = col;
		boxes = new Box[rows - 1][cols - 1];
		dots = new Dot[rows][cols];
		this.isAiPlayerOne = isAIStarting;
		this.currentPlayer = isAIStarting ? 2 : 1;
		// Search depth is no longer a guess from board size - makeAIMove() picks it
		// dynamically each turn from how many moves are actually left, and the time
		// budget below caps the real cost regardless of board size.
		// This makes the box array by using the bottom left dot. It also makes the dot
		// array with proper spacing
		for (int r = 0; r < rows; r++) {
			for (int c = 0; c < cols; c++) {
				dots[r][c] = new Dot(startX + c * spacing - dotSize / 2, startY + r * spacing - dotSize / 2, dotSize);
				if (r > 0 && c > 0)
					boxes[r - 1][c - 1] = new Box(dots[r - 1][c - 1], dots[r - 1][c], dots[r][c], dots[r][c - 1]);
			}
		}
		if (isAIStarting) {
			aiTurn(); // kicks the game off if ai first
		}

	}

	public void paintComponent(Graphics g) {
		super.paintComponent(g);

		g.setColor(Color.BLACK);
		for (int r = 0; r < rows; r++)
			for (int c = 0; c < cols; c++)
				dots[r][c].draw(g);

		// Draw from a snapshot, not the live list. The AI search mutates `lines`
		// heavily (thousands of add/undo calls per turn); a for-each straight over
		// `lines` throws ConcurrentModificationException the instant a repaint
		// lands mid-search. toArray() can't throw here - at worst it yields a
		// stale entry or a trailing null for one frame, both harmless.
		Object[] lineSnapshot;
		try {
			lineSnapshot = lines.toArray();
		} catch (RuntimeException concurrentGrow) {
			lineSnapshot = new Object[0];
		}
		for (Object o : lineSnapshot) {
			if (o != null)
				((Line) o).draw(g);
		}
//draws the filled boxes
		for (int r = 0; r < boxes.length; r++) {
			for (int c = 0; c < boxes[0].length; c++) {
				if (boxes[r][c].owner > 0) {
					g.setColor(boxes[r][c].owner == 1 ? new Color(173, 216, 230) : new Color(255, 182, 193));
					g.fillRect(startX + c * spacing, startY + r * spacing, spacing - dotSize, spacing - dotSize);
				}
			}
		}
//Score stuff on top
		g.setColor(Color.BLACK);
		g.setFont(new Font("Arial", Font.BOLD, 18));
		g.drawString("Player (Blue): " + scores[0], 20, 30);
		g.drawString("AI (Red): " + scores[1], 350, 30);
		g.setColor(currentPlayer == 1 ? Color.BLUE : Color.RED);
		g.drawString("Turn: " + (currentPlayer == 1 ? "Player" : "AI"), 200, 30);
	}

	@Override
	public void mouseClicked(MouseEvent e) {
		if (currentPlayer != 1)
			return;

		int mx = e.getX(), my = e.getY();
		for (int r = 0; r < rows; r++) {
			for (int c = 0; c < cols; c++) {
				if (dots[r][c].isClicked(mx, my)) { // checks to see if a dot was clicked
					numClicked++;
					if (numClicked == 1) {
						tempD = dots[r][c]; // makes the first dots clicked red
						dots[r][c].c = Color.red;
					} else {
						if (dots[r][c].equals(tempD)) { // undoes a dot click if the dot was alr clicked first
							tempD = null;
							dots[r][c].c = Color.black;
							numClicked = 0;
							repaint();
							break;
						}
						if (dots[r][c].canMakeLine(tempD)) {
							numClicked = 0;
							Line l1 = new Line(tempD, dots[r][c], currentPlayer); // draws a line between first and
																					// second dot if possible
							l1.c = Color.blue;
							if (!lines.contains(l1)) {
								lines.add(l1);
								boolean scored = updateBoxes(l1); // updates the boxes to include the lines
								checkGameOver();
								tempD.c = Color.black;
								repaint();
								if (!scored) {
									currentPlayer = 2;
									aiTurn();
								}
							} else {
								// edge is already drawn - without this, tempD stays stuck red forever
								tempD.c = Color.black;
							}
						} else {
							// Second dot isn't adjacent - cancel the selection instead
							// of leaving the first dot stuck red.
							tempD.c = Color.black;
							tempD = null;
							numClicked = 0;
							break;
						}
					}

					repaint();
					break;
				}
			}
		}
	}

	public boolean updateBoxes(Line l) {
		boolean scored = false;
		for (Box[] row : boxes) {
			for (Box box : row) {
				if (box.addLine(l) && box.boxLines.size() == 4) { // does stuff if box was scored
					box.owner = currentPlayer;
					box.isComplete = true;
					scores[currentPlayer - 1]++;
					scored = true;
				}
			}
		}
		return scored;
	}

	// Separate from updateBoxes on purpose: updateBoxes is also called for
	// HYPOTHETICAL trial moves (makeAIMove's candidate testing, traceChainMoves)
	// that get undone right after. If the game-over popup lived inside updateBoxes,
	// a trial move that happened to be the game-ending one would pop a real modal
	// dialog and System.exit() the whole program over a move that was never
	// actually played. Call this ONLY after a move that's really being committed.
	private void checkGameOver() {
		if (scores[0] + scores[1] == (rows - 1) * (cols - 1)) {
			gameOver = true;
			if (HEADLESS_TEST)
				return;
			repaint();
			String msg = scores[0] > scores[1] ? "Player wins!" : scores[1] > scores[0] ? "AI wins!" : "It's a tie!";
			JOptionPane.showMessageDialog(this, msg);
			System.exit(0);
		}
	}

	public boolean wouldBeThirdLine(Line line) { // true if drawing `line` gives some box its 3rd side (dangerous)
		for (Box[] row : boxes) {
			for (Box box : row) {
				if (box.isBorderOf(line) && box.boxLines.size() == 2) {
					return true;
				}
			}
		}
		return false;
	}

	// Every box that's already 3 sides drawn -> its missing 4th line is a free capture.
	// Reads Box's own bookkeeping directly instead of rebuilding 4 Line objects per
	// box from coordinates (also drops the List.of() usage, which needs Java 9+).
	public ArrayList<Line> getScoringMoves() {
		ArrayList<Line> scoringMoves = new ArrayList<>();
		for (Box[] row : boxes) {
			for (Box box : row) {
				if (box.boxLines.size() == 3) {
					for (Line edge : box.borderLines()) {
						if (!box.boxLines.contains(edge) && !scoringMoves.contains(edge)) {
							scoringMoves.add(edge);
						}
					}
				}
			}
		}
		return scoringMoves;
	}

	public ArrayList<Line> getPossibleLines() {
		// If any scoring moves exist, always return them
		ArrayList<Line> scoringMoves = getScoringMoves();
		if (!scoringMoves.isEmpty())
			return scoringMoves;

		ArrayList<Line> safeMoves = new ArrayList<>(); // just a solid move that doesnt let me score but also doesnt
														// score
		ArrayList<Line> riskyMoves = new ArrayList<>(); // moves that let me score

		// Otherwise, sort remaining lines into safe vs risky
		for (int r = 0; r < rows; r++) {
			for (int c = 0; c < cols; c++) {
				if (c < cols - 1) {
					Line tempL = new Line(dots[r][c], dots[r][c + 1], 0);
					if (!lines.contains(tempL)) {
						if (wouldBeThirdLine(tempL))
							riskyMoves.add(tempL);
						else
							safeMoves.add(tempL);
					}
				}
				if (r < rows - 1) {
					Line tempL = new Line(dots[r][c], dots[r + 1][c], 0);
					if (!lines.contains(tempL)) {
						if (wouldBeThirdLine(tempL))
							riskyMoves.add(tempL);
						else
							safeMoves.add(tempL);
					}
				}
			}
		}

		if (!safeMoves.isEmpty())
			return safeMoves;
		return riskyMoves;
	}

	public void aiTurn() {
		currentPlayer = 2;
		repaint();

		if (HEADLESS_TEST) {
			makeAIMove();
			return;
		}

		// Delay so the "AI Turn" text shows before calculation
		new javax.swing.Timer(300, e -> {
			((javax.swing.Timer) e.getSource()).stop();
			makeAIMove();
		}).start();
	}

	public void makeAIMove() {
		// Once the board is carved into chains and every move is a sacrifice, the
		// result is decided purely by chain control, and "grab every box offered"
		// loses. endgameMove() plays that phase by the book: take whole last
		// region, but on earlier chains take all-but-two (all-but-four for loops)
		// and hand the rest back so the opponent is forced to open the next one.
		Line forced = endgameMove();
		if (forced != null) {
			performAIMove(forced);
			return;
		}

		ArrayList<Line> candidates = getPossibleLines();
		if (candidates.isEmpty()) {
			return;
		}

		long deadline = System.currentTimeMillis() + aiBudgetMs;
		int maxDepth = totalEdgeCount() - lines.size(); // never search past the game actually ending
		Line bestMove = candidates.get(0); // fallback in case even depth 1 can't finish in time

		// Iterative deepening: search depth 1, then 2, then 3... keeping whichever
		// move the last FULLY completed depth preferred. A depth that runs out of
		// time partway through only compared some of the candidates, so its result
		// isn't trustworthy and gets thrown away instead of used.
		for (int depth = 1; depth <= maxDepth && System.currentTimeMillis() < deadline; depth++) {
			Line roundBest = null;
			int bestScore = Integer.MIN_VALUE;
			boolean roundComplete = true;

			for (Line move : candidates) {
				if (System.currentTimeMillis() >= deadline) {
					roundComplete = false;
					break;
				}
				lines.add(move);
				int[] tempScores = scores.clone();
				boolean gotBox = updateBoxes(move);
				int eval = minimax(depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, !gotBox, deadline);
				undoLine(move);
				scores = tempScores;

				if (eval > bestScore) {
					bestScore = eval;
					roundBest = move;
				}
			}

			if (roundComplete && roundBest != null) {
				bestMove = roundBest;
				// Move ordering: try last round's best move FIRST next round.
				// Alpha-beta prunes harder once a strong move is found early, so
				// this lets deeper iterations reach further in the same time budget.
				candidates.remove(roundBest);
				candidates.add(0, roundBest);
			}
		}

		performAIMove(bestMove);
	}

	// Total number of edges the finished board will have - used to cap how deep
	// iterative deepening ever tries to go (searching past the last move is pointless).
	private int totalEdgeCount() {
		return rows * (cols - 1) + (rows - 1) * cols;
	}

	// Side-channel result of the most recent traceChainMoves() call: how many
	// boxes that chain actually contains. Counted from the score delta, not from
	// the number of moves, so a loop (whose final move captures two boxes at
	// once) is reported correctly.
	private int lastChainBoxCount;

	/**
	 * Starting from a box that's already capturable (3 sides drawn), walks the
	 * chain forward: each capture opens exactly one more box, so we keep playing
	 * moves (for real, on the actual board) until the chain runs dry - either its
	 * true end, a loop that closes on itself, or a branch we don't specially
	 * trace. Sets lastChainBoxCount as a side effect. Always restores the board
	 * to exactly how it found it before returning.
	 */
	private ArrayList<Line> traceChainMoves(Line entryMove) {
		ArrayList<Line> chainMoves = new ArrayList<>();
		int[] savedScores = scores.clone();
		int capturedBefore = scores[0] + scores[1];

		Line current = entryMove;
		while (current != null) {
			chainMoves.add(current);
			lines.add(current);
			updateBoxes(current);
			// Follow only a capture that shares a box with the move we just made -
			// i.e. the next box along THIS corridor. Without this the trace could
			// hop to a capturable box in a completely disjoint region (whenever
			// two regions happen to be open at once) and miscount the chain.
			current = connectedCapture(current, getScoringMoves());
		}
		lastChainBoxCount = (scores[0] + scores[1]) - capturedBefore;

		for (int i = chainMoves.size() - 1; i >= 0; i--) {
			undoLine(chainMoves.get(i));
		}
		scores = savedScores;
		return chainMoves;
	}

	// From `candidates` (all currently-available captures), the one that borders a
	// box also bordered by `prev` - the next box down the same corridor. null if
	// the chain ends here (no capture continues from this move).
	private Line connectedCapture(Line prev, ArrayList<Line> candidates) {
		for (Line cand : candidates) {
			for (Box[] row : boxes) {
				for (Box box : row) {
					if (box.isBorderOf(prev) && box.isBorderOf(cand)) {
						return cand;
					}
				}
			}
		}
		return null;
	}

	/**
	 * Forced-endgame chain play. Kicks in only once every remaining move is a
	 * sacrifice (no safe move left anywhere) - before that, taking offered boxes
	 * is fine and this returns null so makeAIMove() runs the normal search.
	 *
	 * Once it is a forced endgame:
	 *   - last region on the board          -> take the whole thing (control is moot)
	 *   - open chain, 3+ boxes still in it   -> take one box, re-decide next turn
	 *   - open chain, exactly 2 boxes left   -> DECLINE: play the far edge, handing
	 *     the opponent a 2-box domino and forcing them to open the next region
	 *   - loop with more than 4 boxes        -> take one box, work down toward 4
	 *   - loop with exactly 4 boxes left     -> DECLINE all 4 (a loop can't be
	 *     trimmed to 2 - its last move always double-captures)
	 *
	 * Known gap: branching regions ("Y" junctions) get lumped in with loops, and
	 * multi-loop parity isn't modelled - the same limitations evaluateBoard() has.
	 */
	private Line endgameMove() {
		ArrayList<Line> scoringMoves = getScoringMoves();
		if (scoringMoves.isEmpty())
			return null; // nothing capturable - nothing to decide here
		if (hasSafeMove())
			return null; // not a forced endgame yet - let normal play take the box

		Line entry = scoringMoves.get(0);
		ArrayList<Line> chain = traceChainMoves(entry); // also sets lastChainBoxCount
		int chainBoxes = lastChainBoxCount;
		int boxesLeft = (rows - 1) * (cols - 1) - scores[0] - scores[1];

		// Last region on the board - no future control to protect, take it all.
		// Measured by flood-fill from entry's box (robust even if two chains are
		// open at once), not by chainBoxes, which can wander across both.
		if (regionSize(entry) >= boxesLeft)
			return entry;

		// A loop's final move captures two boxes at once, so chain.size() comes
		// up one short of the box count exactly when the region is a loop.
		boolean isLoop = chainBoxes >= 4 && chainBoxes > chain.size();

		if (isLoop) {
			if (chainBoxes > 4)
				return entry; // eat one, revisit as the loop shrinks toward 4
			Line decline = nonCapturingEdgeInRegion(entry);
			return decline != null ? decline : entry; // leave all 4 if we can
		}

		if (chainBoxes > 2)
			return entry; // open chain - keep eating until 2 boxes remain

		if (chainBoxes == 2)
			// The double-cross. chain's last move is the far box's outer edge:
			// playing it completes nothing, ends our turn, and leaves both boxes
			// as a domino the opponent must take before opening the next region.
			return chain.get(chain.size() - 1);

		return entry; // a single lone box - just take it
	}

	// True if some undrawn edge is genuinely safe - it neither completes a box
	// nor gives one a 3rd side (a free gift to the opponent). While any such move
	// exists we are not yet in a forced endgame.
	private boolean hasSafeMove() {
		ArrayList<Line> scoring = getScoringMoves();
		for (int r = 0; r < rows; r++) {
			for (int c = 0; c < cols; c++) {
				if (c < cols - 1) {
					Line e = new Line(dots[r][c], dots[r][c + 1], 0);
					if (!lines.contains(e) && !scoring.contains(e) && !wouldBeThirdLine(e))
						return true;
				}
				if (r < rows - 1) {
					Line e = new Line(dots[r][c], dots[r + 1][c], 0);
					if (!lines.contains(e) && !scoring.contains(e) && !wouldBeThirdLine(e))
						return true;
				}
			}
		}
		return false;
	}

	// Flood-fill mask of the connected region (boxes linked through undrawn
	// walls) containing the box `entry` would complete, or null if not found.
	private boolean[][] regionMask(Line entry) {
		for (int r = 0; r < boxes.length; r++) {
			for (int c = 0; c < boxes[0].length; c++) {
				if (boxes[r][c].isBorderOf(entry) && boxes[r][c].boxLines.size() == 3) {
					boolean[][] in = new boolean[boxes.length][boxes[0].length];
					collectRegion(r, c, in);
					return in;
				}
			}
		}
		return null;
	}

	// How many not-yet-captured boxes are in that region.
	private int regionSize(Line entry) {
		boolean[][] in = regionMask(entry);
		if (in == null)
			return 0;
		int n = 0;
		for (boolean[] row : in)
			for (boolean b : row)
				if (b)
					n++;
		return n;
	}

	// For a loop we've decided to decline: an undrawn edge inside that same
	// region that completes no box. Playing it turns the loop's boxes into
	// 3-sided ones without scoring, ending our turn and leaving the whole loop
	// for the opponent. Restricted to the region's own boxes so we can never
	// accidentally open a different region instead.
	private Line nonCapturingEdgeInRegion(Line entry) {
		boolean[][] in = regionMask(entry);
		if (in == null)
			return null;

		ArrayList<Line> scoring = getScoringMoves();
		for (int r = 0; r < boxes.length; r++) {
			for (int c = 0; c < boxes[0].length; c++) {
				if (!in[r][c])
					continue;
				for (Line e : boxes[r][c].borderLines()) {
					if (!lines.contains(e) && !scoring.contains(e))
						return e;
				}
			}
		}
		return null;
	}

	private void collectRegion(int r, int c, boolean[][] in) {
		if (r < 0 || c < 0 || r >= boxes.length || c >= boxes[0].length)
			return;
		if (in[r][c] || boxes[r][c].boxLines.size() >= 4)
			return;
		in[r][c] = true;
		if (!wallBetween(r, c, r - 1, c))
			collectRegion(r - 1, c, in);
		if (!wallBetween(r, c, r + 1, c))
			collectRegion(r + 1, c, in);
		if (!wallBetween(r, c, r, c - 1))
			collectRegion(r, c - 1, in);
		if (!wallBetween(r, c, r, c + 1))
			collectRegion(r, c + 1, in);
	}

	public void performAIMove(Line move) {
		move.player = 2;
		move.c = Color.red;
		lines.add(move);
		boolean scored = updateBoxes(move);
		checkGameOver();
		repaint();

		if (HEADLESS_TEST) {
			if (scored && !gameOver)
				makeAIMove(); // continue the AI's turn
			else
				currentPlayer = 1;
			return;
		}

		if (scored) {
			// Delay the next AI move so user can see each move
			new javax.swing.Timer(500, e -> {
				((javax.swing.Timer) e.getSource()).stop();
				makeAIMove(); // Continue AI turn
			}).start();
		} else {
			// End AI turn and switch to player after short pause
			new javax.swing.Timer(500, e -> {
				((javax.swing.Timer) e.getSource()).stop();
				currentPlayer = 1;
				repaint();
			}).start();
		}
	}

	private int minimax(int depth, int alpha, int beta, boolean isPlayerTurn, long deadline) {
		// Time check comes first and before any mutation, so bailing out here is
		// always safe - it just treats this node as a leaf, same as depth == 0.
		if (depth == 0 || System.currentTimeMillis() >= deadline) {
			return evaluateBoard();
		}

		ArrayList<Line> moves = getPossibleLines(); // was called twice per node before; now just once
		if (moves.isEmpty()) {
			// Terminal node - the game ends here. Return a value that dwarfs every
			// heuristic term so the search never trades a real win for a position
			// that merely scores better in evaluateBoard().
			return (scores[1] - scores[0]) * 10000;
		}

		if (!isPlayerTurn) { // AI's turn (maximizing)
			int maxEval = Integer.MIN_VALUE;
			for (Line move : moves) {
				lines.add(move);
				int[] tempScores = scores.clone();

				// touchedBoxes = every box that had `move` added to its boxLines (an edge
				// usually borders 2 boxes). completedBoxes = the subset that actually
				// reached 4 sides and got scored. These must be undone separately - a
				// box that went from e.g. 1 to 2 sides is still "touched" even though
				// it was never "completed", and its boxLines entry has to come back out.
				ArrayList<Box> touchedBoxes = new ArrayList<>();
				ArrayList<Box> completedBoxes = new ArrayList<>();
				for (Box[] row : boxes) {
					for (Box box : row) {
						if (box.isBorderOf(move) && !box.boxLines.contains(move)) {
							box.boxLines.add(move);
							touchedBoxes.add(box);
							if (box.boxLines.size() == 4) {
								box.owner = 2;
								box.isComplete = true;
								scores[1]++;
								completedBoxes.add(box);
							}
						}
					}
				}

				boolean gotBox = !completedBoxes.isEmpty();
				int eval = minimax(depth - 1, alpha, beta, gotBox ? isPlayerTurn : !isPlayerTurn, deadline);

				// Undo move
				lines.remove(move);
				for (Box b : touchedBoxes) {
					b.boxLines.remove(move);
				}
				for (Box b : completedBoxes) {
					b.owner = 0;
					b.isComplete = false;
				}
				scores = tempScores;

				maxEval = Math.max(maxEval, eval);
				alpha = Math.max(alpha, eval);
				if (beta <= alpha)
					break; // alpha beta kick outs
			}
			return maxEval;
		} else { // Human turn (minimizing)
			int minEval = Integer.MAX_VALUE;
			for (Line move : moves) {
				lines.add(move);
				int[] tempScores = scores.clone();

				ArrayList<Box> touchedBoxes = new ArrayList<>();
				ArrayList<Box> completedBoxes = new ArrayList<>();
				for (Box[] row : boxes) {
					for (Box box : row) {
						if (box.isBorderOf(move) && !box.boxLines.contains(move)) {
							box.boxLines.add(move);
							touchedBoxes.add(box);
							if (box.boxLines.size() == 4) {
								box.owner = 1;
								box.isComplete = true;
								scores[0]++;
								completedBoxes.add(box);
							}
						}
					}
				}

				boolean gotBox = !completedBoxes.isEmpty();
				int eval = minimax(depth - 1, alpha, beta, gotBox ? isPlayerTurn : !isPlayerTurn, deadline);

				// Undo move
				lines.remove(move);
				for (Box b : touchedBoxes) {
					b.boxLines.remove(move);
				}
				for (Box b : completedBoxes) {
					b.owner = 0;
					b.isComplete = false;
				}
				scores = tempScores;

				minEval = Math.min(minEval, eval);
				beta = Math.min(beta, eval);
				if (beta <= alpha)
					break;
			}
			return minEval;
		}
	}
	// First attempt at a chain finder. I think this works pretty much just as well
	// as the other so I kept it.
	/*
	 * public int countBoxStates() {
	 * 
	 * int chainCount = 1; int finChainCount = 0; int tempC=0, tempR=0;
	 * ArrayList<String> partOfChain = new ArrayList<>(); //int i = 0; for(int r=0;
	 * r<boxes.length; r++) { for(int c=0; c<boxes[0].length; c++) { Box tempB =
	 * boxes[r][c]; if(tempB.boxLines.size()==2 &&
	 * !partOfChain.contains(""+r+","+c)) { //potential chain
	 * partOfChain.add(""+r+","+c); tempC=c+1; tempR=r+1; chainCount = 1;
	 * while(tempC<boxes[0].length) { //check horizontsl if
	 * (boxes[r][tempC].boxLines.size()==2) { //need to check if its not connecter
	 * but will do later tempC++; chainCount++; partOfChain.add(""+r+","+tempC);
	 * }else { break; } } while(tempR<boxes.length) { //check veritical if
	 * (boxes[tempR][c].boxLines.size()==2) { //need to check if its not connecter
	 * but will do later tempR++; chainCount++; partOfChain.add(""+tempR+","+c);
	 * }else { break; } } if(chainCount==1) partOfChain.remove(""+r+","+c); else {
	 * finChainCount++; } } } } return finChainCount;
	 * 
	 * 
	 * }
	 */

	// Second attempt at a chain finder, now corrected. The old version connected
	// any two orthogonally-adjacent 2-sided boxes into the same chain - but if
	// the wall between them is already drawn they belong to DIFFERENT chains, so
	// it merged separate chains and undercounted. wallBetween() fixes that.

	// Is the wall between two orthogonally-adjacent boxes already drawn? An
	// off-board "neighbour" counts as walled off. Two boxes are only in the same
	// chain when the wall between them is still open.
	private boolean wallBetween(int r1, int c1, int r2, int c2) {
		if (r2 < 0 || c2 < 0 || r2 >= boxes.length || c2 >= boxes[0].length)
			return true;
		Dot a, b;
		if (r1 == r2) { // side by side - shared wall is the vertical edge between them
			int cc = Math.max(c1, c2);
			a = dots[r1][cc];
			b = dots[r1 + 1][cc];
		} else { // stacked - shared wall is the horizontal edge between them
			int rr = Math.max(r1, r2);
			a = dots[rr][c1];
			b = dots[rr][c1 + 1];
		}
		// Check box (r1,c1)'s own edge list (<= 4 entries) rather than scanning
		// every drawn line - this runs inside the minimax eval, a lot.
		return boxes[r1][c1].boxLines.contains(new Line(a, b, 0));
	}

	// Size of every current chain: a maximal group of 2-sided boxes joined to
	// each other only through walls that haven't been drawn yet.
	private ArrayList<Integer> chainLengths() {
		boolean[][] seen = new boolean[boxes.length][boxes[0].length];
		ArrayList<Integer> lengths = new ArrayList<>();
		for (int r = 0; r < boxes.length; r++) {
			for (int c = 0; c < boxes[0].length; c++) {
				if (!seen[r][c] && boxes[r][c].boxLines.size() == 2) {
					lengths.add(floodChain(r, c, seen));
				}
			}
		}
		return lengths;
	}

	private int floodChain(int r, int c, boolean[][] seen) {
		if (r < 0 || c < 0 || r >= boxes.length || c >= boxes[0].length)
			return 0;
		if (seen[r][c] || boxes[r][c].boxLines.size() != 2)
			return 0;
		seen[r][c] = true;
		int size = 1;
		if (!wallBetween(r, c, r - 1, c))
			size += floodChain(r - 1, c, seen);
		if (!wallBetween(r, c, r + 1, c))
			size += floodChain(r + 1, c, seen);
		if (!wallBetween(r, c, r, c - 1))
			size += floodChain(r, c - 1, seen);
		if (!wallBetween(r, c, r, c + 1))
			size += floodChain(r, c + 1, seen);
		return size;
	}

	// Long chains = chains of 3+ boxes. Those are the ones the chain rule counts;
	// 1- and 2-box chains follow different endgame accounting.
	private int countLongChains() {
		int n = 0;
		for (int len : chainLengths())
			if (len >= 3)
				n++;
		return n;
	}

	// Basic evaluation function that factors in score difference and parity of chain count
	//the main thing that is unacounted for is big scuares and donuts but I couldnt figure ut how to do that so whatever
	private int evaluateBoard() {
		int score = (scores[1] - scores[0]) * 100; // dominant term: boxes won

		// The long chain rule (Berlekamp): the player who moves FIRST wants
		// (total dots + number of long chains) to be even; the second player
		// wants it odd. Whoever hits their target has "control" - the opponent
		// is the one forced to open the first long chain, and control is worth
		// roughly two boxes for every long chain still on the board.
		//
		// Only long chains (3+ boxes) count. Short chains and loops follow
		// different accounting - loops in particular are a known gap here, the
		// same limitation the chain tracer has.
		int longChains = countLongChains();
		boolean sumEven = ((rows * cols + longChains) % 2) == 0;
		boolean aiHasControl = (isAiPlayerOne == sumEven);
		score += (aiHasControl ? 1 : -1) * (30 + 15 * longChains);

		return score;
	}

	//undoes a line placement and removes it from the box. Kinda innefeciant
	private void undoLine(Line line) {
		lines.remove(line);
		for (Box[] row : boxes) {
			for (Box box : row) {
				if (box.boxLines.contains(line)) {
					box.boxLines.remove(line);
					box.isComplete = false;
					box.owner = 0;
				}
			}
		}
	}

	public void checkChains() {
	}

	public void mousePressed(MouseEvent e) {
	}

	public void mouseReleased(MouseEvent e) {
	}

	public void mouseEntered(MouseEvent e) {
	}

	public void mouseExited(MouseEvent e) {
	}
}