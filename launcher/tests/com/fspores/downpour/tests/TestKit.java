package com.fspores.downpour.tests;

/** Minimal check harness: every test is a static method run through {@link #run}. */
public final class TestKit {
    private static int failures = 0;
    private TestKit() {}

    public static void check(boolean cond, String what) {
        if (!cond) throw new AssertionError(what);
    }

    public static void checkEquals(Object expected, Object actual, String what) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(what + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    public interface Body {
        void run() throws Exception;
    }

    public static void run(String name, Body body) {
        try {
            body.run();
            System.out.println("ok   " + name);
        } catch (Throwable t) {
            failures++;
            System.out.println("FAIL " + name + ": " + t);
        }
    }

    public static int exit() {
        System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
        return failures == 0 ? 0 : 1;
    }
}
