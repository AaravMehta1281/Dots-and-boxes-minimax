package engine;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Runs every static void test*() method of the classes below. Methods annotated @Slow run only
 * with --slow. Exits with code 1 if anything failed. Optional extra arguments filter test
 * classes by simple name (e.g. "OracleTest").
 */
public final class TestMain {
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface Slow {}

    static boolean slow;

    static final Class<?>[] CLASSES = {
            GeometryTest.class, CaptureRuleTest.class, EndgameTest.class, OracleTest.class, RootValueTest.class,
            AbortSafetyTest.class, RegressionTest.class, BookTest.class, GameStateTest.class, SelfPlayTest.class,
            TimingTest.class,
    };

    public static void main(String[] args) throws Exception {
        List<String> filter = new ArrayList<>();
        for (String a : args) {
            if (a.equals("--slow")) slow = true;
            else filter.add(a);
        }
        int pass = 0, fail = 0, skipped = 0;
        List<String> failures = new ArrayList<>();
        long t0 = System.nanoTime();
        for (Class<?> c : CLASSES) {
            if (!filter.isEmpty() && !filter.contains(c.getSimpleName())) continue;
            Method[] ms = c.getDeclaredMethods();
            Arrays.sort(ms, Comparator.comparing(Method::getName));
            for (Method m : ms) {
                if (!m.getName().startsWith("test") || !Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 0)
                    continue;
                String name = c.getSimpleName() + "." + m.getName();
                if (m.isAnnotationPresent(Slow.class) && !slow) {
                    skipped++;
                    continue;
                }
                long t1 = System.nanoTime();
                try {
                    m.setAccessible(true);
                    m.invoke(null);
                    pass++;
                    System.out.printf("PASS  %-55s %8.2f s%n", name, (System.nanoTime() - t1) / 1e9);
                } catch (InvocationTargetException ex) {
                    fail++;
                    failures.add(name);
                    System.out.printf("FAIL  %-55s %8.2f s%n", name, (System.nanoTime() - t1) / 1e9);
                    ex.getCause().printStackTrace(System.out);
                }
            }
        }
        System.out.printf("%n%d passed, %d failed, %d slow tests skipped, %.1f s total%n", pass, fail, skipped,
                (System.nanoTime() - t0) / 1e9);
        for (String f : failures) System.out.println("  FAILED: " + f);
        System.exit(fail == 0 ? 0 : 1);
    }

    static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    static void eq(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual))
            throw new AssertionError(msg + ": expected " + expected + " but was " + actual);
    }
}
