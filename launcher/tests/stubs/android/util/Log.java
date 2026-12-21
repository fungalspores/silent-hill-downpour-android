package android.util;
/** Test double for the JVM: android.jar only has throwing stubs. */
public final class Log {
    public static int i(String tag, String msg) { System.out.println("I/" + tag + ": " + msg); return 0; }
    public static int d(String tag, String msg) { return 0; }
    public static int e(String tag, String msg, Throwable t) { System.out.println("E/" + tag + ": " + msg); return 0; }
}
