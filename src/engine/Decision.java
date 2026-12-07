package engine;

/** One AI decision. value is the exact value of the position before the move (null = not computed). */
public record Decision(int edge, Integer value, boolean proven, Source source, long millis, long nodes) {
    public enum Source { FORCED, BOOK, SOLVED, FALLBACK }
}
